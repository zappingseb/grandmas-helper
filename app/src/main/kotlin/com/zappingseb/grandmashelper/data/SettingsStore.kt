package com.zappingseb.grandmashelper.data

import android.content.Context
import android.content.SharedPreferences
import com.zappingseb.grandmashelper.core.NavBarSizing
import com.zappingseb.grandmashelper.core.PhoneNumbers
import com.zappingseb.grandmashelper.widget.WidgetUpdater
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/** A person on a card of the family widget. */
data class FamilyContact(
    val id: String,
    /** Short name on the card; also the name the voice feature listens for. */
    val displayName: String,
    /** Name in the address book; used to recognise the sender of a message. */
    val fullName: String,
    /** Normalized phone number ("+49151…" or national digits). */
    val phone: String,
    val lookupUri: String?,
    /** File name of the copied photo inside the app's files, or `null`. */
    val photoFile: String?,
)

data class Settings(
    val contacts: List<FamilyContact> = emptyList(),
    val helperName: String = "",
    val meetLink: String = "",
    /** Package of the remote-support app the help button opens; empty: the Meet link. */
    val helpApp: String = "",
    /** Call the helper before the remote-support app opens. */
    val helpCall: Boolean = true,
    /** Number for that call; empty: the family card with the helper's name. */
    val helperPhone: String = "",
    /** Send the helper a text message when the help button is pressed. */
    val helpSms: Boolean = false,
    /** Wording of that message; empty: the default text. */
    val helpSmsText: String = "",
    val countryCode: String = PhoneNumbers.DEFAULT_COUNTRY_CODE,
    /** Show the large Back and Home buttons while the accessibility service is on. */
    val navBarEnabled: Boolean = true,
    /** Height in dp of those buttons when the system navigation bar is too small to cover. */
    val navBarFallbackHeight: Int = NavBarSizing.DEFAULT_FALLBACK_HEIGHT,
)

/** Settings live in SharedPreferences so widgets can read them synchronously. */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        contacts = parseContacts(prefs.getString(KEY_CONTACTS, null)),
        helperName = prefs.getString(KEY_HELPER, "").orEmpty(),
        meetLink = prefs.getString(KEY_MEET, "").orEmpty(),
        helpApp = prefs.getString(KEY_HELP_APP, "").orEmpty(),
        helpCall = prefs.getBoolean(KEY_HELP_CALL, true),
        helperPhone = prefs.getString(KEY_HELPER_PHONE, "").orEmpty(),
        helpSms = prefs.getBoolean(KEY_HELP_SMS, false),
        helpSmsText = prefs.getString(KEY_HELP_SMS_TEXT, "").orEmpty(),
        countryCode = prefs.getString(KEY_CC, null) ?: PhoneNumbers.DEFAULT_COUNTRY_CODE,
        navBarEnabled = prefs.getBoolean(KEY_NAV_BAR, true),
        navBarFallbackHeight = prefs.getInt(KEY_NAV_BAR_FALLBACK, NavBarSizing.DEFAULT_FALLBACK_HEIGHT),
    )

    fun save(settings: Settings) {
        val array = JSONArray()
        settings.contacts.take(MAX_CONTACTS).forEach { c ->
            array.put(
                JSONObject()
                    .put("id", c.id)
                    .put("displayName", c.displayName)
                    .put("fullName", c.fullName)
                    .put("phone", c.phone)
                    .put("lookupUri", c.lookupUri ?: JSONObject.NULL)
                    .put("photoFile", c.photoFile ?: JSONObject.NULL),
            )
        }
        prefs.edit()
            .putString(KEY_CONTACTS, array.toString())
            .putString(KEY_HELPER, settings.helperName)
            .putString(KEY_MEET, settings.meetLink)
            .putString(KEY_HELP_APP, settings.helpApp)
            .putBoolean(KEY_HELP_CALL, settings.helpCall)
            .putString(KEY_HELPER_PHONE, settings.helperPhone)
            .putBoolean(KEY_HELP_SMS, settings.helpSms)
            .putString(KEY_HELP_SMS_TEXT, settings.helpSmsText)
            .putString(KEY_CC, settings.countryCode)
            .putBoolean(KEY_NAV_BAR, settings.navBarEnabled)
            .putInt(KEY_NAV_BAR_FALLBACK, settings.navBarFallbackHeight)
            .apply()
        WidgetUpdater.updateAll(appContext)
    }

    /** The listener is called after every [save]; the caller must keep a reference to it. */
    fun registerListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.registerOnSharedPreferenceChangeListener(listener)

    fun unregisterListener(listener: SharedPreferences.OnSharedPreferenceChangeListener) =
        prefs.unregisterOnSharedPreferenceChangeListener(listener)

    fun photoDir(): File = File(appContext.filesDir, "photos").apply { mkdirs() }

    private fun parseContacts(json: String?): List<FamilyContact> {
        if (json.isNullOrEmpty()) return emptyList()
        return try {
            val array = JSONArray(json)
            (0 until array.length()).map { i ->
                val o = array.getJSONObject(i)
                FamilyContact(
                    id = o.getString("id"),
                    displayName = o.optString("displayName"),
                    fullName = o.optString("fullName"),
                    phone = o.optString("phone"),
                    lookupUri = if (o.isNull("lookupUri")) null else o.optString("lookupUri"),
                    photoFile = if (o.isNull("photoFile")) null else o.optString("photoFile"),
                )
            }
        } catch (e: org.json.JSONException) {
            android.util.Log.w("SettingsStore", "Stored contacts are unreadable", e)
            emptyList()
        }
    }

    companion object {
        const val MAX_CONTACTS = 8
        private const val KEY_CONTACTS = "contacts"
        private const val KEY_HELPER = "helperName"
        private const val KEY_MEET = "meetLink"
        private const val KEY_HELP_APP = "helpApp"
        private const val KEY_HELP_CALL = "helpCall"
        private const val KEY_HELPER_PHONE = "helperPhone"
        private const val KEY_HELP_SMS = "helpSms"
        private const val KEY_HELP_SMS_TEXT = "helpSmsText"
        private const val KEY_CC = "countryCode"
        private const val KEY_NAV_BAR = "navBarEnabled"
        private const val KEY_NAV_BAR_FALLBACK = "navBarFallbackHeight"

        /** The configured contact a message sender name belongs to, if any. */
        fun findBySenderName(contacts: List<FamilyContact>, sender: String): FamilyContact? {
            val name = sender.trim()
            if (name.isEmpty()) return null
            return contacts.firstOrNull {
                it.displayName.trim().equals(name, ignoreCase = true) || it.fullName.trim().equals(name, ignoreCase = true)
            }
        }
    }
}
