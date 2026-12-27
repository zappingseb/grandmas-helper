package com.zappingseb.grandmashelper.actions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SmsManager
import android.util.Log
import android.widget.Toast
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.core.HelpSms
import com.zappingseb.grandmashelper.core.HelpTarget
import com.zappingseb.grandmashelper.core.HelperPhone
import com.zappingseb.grandmashelper.core.NotificationFilter
import com.zappingseb.grandmashelper.core.PhoneNumbers
import com.zappingseb.grandmashelper.data.FamilyContact
import com.zappingseb.grandmashelper.data.Settings
import com.zappingseb.grandmashelper.settings.SettingsActivity

/** Everything that leaves the app: phone call, WhatsApp chat, Google Meet. */
object Launchers {
    private const val TAG = "Launchers"
    const val MEET_PACKAGE = "com.google.android.apps.tachyon"

    /** Time for the call screen to appear before the remote-support app is put in front of it. */
    private const val HELP_APP_DELAY_MS = 4000L
    private const val STATE_PREFS = "help_state"
    private const val KEY_LAST_SMS = "lastSmsAt"

    fun isInstalled(context: Context, packageName: String): Boolean = try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: PackageManager.NameNotFoundException) {
        false
    }

    /** WhatsApp, WhatsApp Business or the simulator, whichever is installed first. */
    fun installedMessenger(context: Context): String? =
        NotificationFilter.MESSENGER_PACKAGES.firstOrNull { isInstalled(context, it) }

    /** Starts a normal cellular call; opens the dialer when the phone permission is missing. */
    fun call(context: Context, contact: FamilyContact) = call(context, contact.phone)

    fun call(context: Context, phone: String) {
        val uri = Uri.fromParts("tel", phone, null)
        val granted = context.checkSelfPermission(Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED
        if (granted) {
            try {
                context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            } catch (e: SecurityException) {
                Log.w(TAG, "Direct call was refused, opening the dialer", e)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "No app for direct calls, opening the dialer", e)
            }
        }
        try {
            context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No dialer on this device", e)
            Toast.makeText(context, R.string.toast_no_phone_app, Toast.LENGTH_LONG).show()
        }
    }

    /** Opens the chat with this number in the installed messenger. */
    fun openChat(context: Context, phone: String, countryCode: String) {
        val messenger = installedMessenger(context)
        val digits = PhoneNumbers.toWhatsAppDigits(phone, countryCode)
        if (messenger == null || digits == null) {
            Toast.makeText(context, R.string.toast_no_whatsapp, Toast.LENGTH_LONG).show()
            return
        }
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digits"))
            .setPackage(messenger)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        try {
            context.startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "$messenger does not open wa.me links", e)
            openMessenger(context)
        }
    }

    /** Opens the messenger's start screen. */
    fun openMessenger(context: Context, preferred: String? = null) {
        val messenger = preferred?.takeIf { isInstalled(context, it) } ?: installedMessenger(context)
        val intent = messenger?.let { context.packageManager.getLaunchIntentForPackage(it) }
        if (intent == null) {
            Toast.makeText(context, R.string.toast_no_whatsapp, Toast.LENGTH_LONG).show()
            return
        }
        try {
            context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "Messenger cannot be started", e)
            Toast.makeText(context, R.string.toast_no_whatsapp, Toast.LENGTH_LONG).show()
        }
    }

    fun helpTarget(context: Context, settings: Settings): HelpTarget =
        HelpTarget.choose(settings.helpApp, { isInstalled(context, it) }, settings.meetLink, helperNumber(settings))

    /** Opens the remote-support app or the helper's Google Meet link, or the settings when none is set. */
    fun openHelp(context: Context, settings: Settings) {
        val target = helpTarget(context, settings)
        if (target != HelpTarget.None) sendHelpSms(context, settings)
        when (target) {
            is HelpTarget.App -> callThenOpenApp(context, settings, target.packageName)
            is HelpTarget.Meet -> openMeet(context, target.link)
            is HelpTarget.Call -> call(context, target.number)
            HelpTarget.None -> openSettings(context)
        }
    }

    /**
     * Tells the helper by text message that the help button was pressed. It is sent in the
     * background, so it also arrives when the call is not answered.
     */
    private fun sendHelpSms(context: Context, settings: Settings) {
        val number = helperNumber(settings)
        val state = context.getSharedPreferences(STATE_PREFS, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        if (!HelpSms.shouldSend(settings.helpSms, number, now, state.getLong(KEY_LAST_SMS, 0L))) return
        if (number == null) return
        if (context.checkSelfPermission(Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED) {
            Log.w(TAG, "No permission to send the help message")
            Toast.makeText(context, R.string.toast_help_sms_failed, Toast.LENGTH_LONG).show()
            return
        }
        val text = HelpSms.text(settings.helpSmsText, context.getString(R.string.help_sms_default))
        try {
            val sms = smsManager(context) ?: throw IllegalStateException("no SMS service")
            sms.sendMultipartTextMessage(number, null, sms.divideMessage(text), null, null)
            state.edit().putLong(KEY_LAST_SMS, now).apply()
            Toast.makeText(context, R.string.toast_help_sms_sent, Toast.LENGTH_LONG).show()
        } catch (e: RuntimeException) {
            // No SIM, no telephony, or the system refused: the call and the app still start.
            Log.w(TAG, "The help message was not sent", e)
            Toast.makeText(context, R.string.toast_help_sms_failed, Toast.LENGTH_LONG).show()
        }
    }

    @Suppress("DEPRECATION") // SmsManager.getDefault() is the only way before Android 12
    private fun smsManager(context: Context): SmsManager? =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) context.getSystemService(SmsManager::class.java)
        else SmsManager.getDefault()

    /** The number the help button calls first, `null` when that is switched off or no number is known. */
    fun helpCallNumber(settings: Settings): String? = if (settings.helpCall) helperNumber(settings) else null

    /** The helper's phone number, `null` when none is known. */
    fun helperNumber(settings: Settings): String? = HelperPhone.resolve(
        settings.helperPhone,
        settings.helperName,
        settings.contacts.map { it.displayName to it.phone },
    )

    /**
     * Calls the helper so the two can talk, then puts the remote-support app in front of the
     * call screen. During a call the button only opens the app, it does not call again.
     */
    private fun callThenOpenApp(context: Context, settings: Settings, packageName: String) {
        val number = helpCallNumber(settings)
        val audio = context.getSystemService(AudioManager::class.java)
        val inCall = audio?.mode == AudioManager.MODE_IN_CALL || audio?.mode == AudioManager.MODE_IN_COMMUNICATION
        if (number == null || inCall) {
            openApp(context, packageName)
            return
        }
        call(context, number)
        val app = context.applicationContext
        Handler(Looper.getMainLooper()).postDelayed({ openApp(app, packageName) }, HELP_APP_DELAY_MS)
    }

    private fun openApp(context: Context, packageName: String) {
        val intent = context.packageManager.getLaunchIntentForPackage(packageName)
        try {
            if (intent != null) {
                context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                return
            }
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "$packageName cannot be started", e)
        }
        Toast.makeText(context, R.string.toast_no_help_app, Toast.LENGTH_LONG).show()
    }

    private fun openMeet(context: Context, meetLink: String) {
        val view = Intent(Intent.ACTION_VIEW, Uri.parse(meetLink)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (isInstalled(context, MEET_PACKAGE)) {
            try {
                context.startActivity(Intent(view).setPackage(MEET_PACKAGE))
                return
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "Meet app does not open the link, using the browser", e)
            }
        }
        try {
            context.startActivity(view)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "No app opens the Meet link", e)
            Toast.makeText(context, R.string.toast_no_browser, Toast.LENGTH_LONG).show()
        }
    }

    fun openSettings(context: Context) {
        context.startActivity(Intent(context, SettingsActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
