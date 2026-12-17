package com.zappingseb.grandmashelper.home

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.PopupMenu
import android.widget.TextView
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.actions.Launchers
import com.zappingseb.grandmashelper.widget.WidgetUpdater

/**
 * The app as home screen: the four widgets in fixed places and three large app buttons, with
 * nothing a senior could move, delete or swipe away. It draws the same views as the widgets.
 */
class HomeActivity : ComponentActivity() {
    private val slots = listOf(
        R.id.home_voice to WidgetUpdater.Kind.VOICE,
        R.id.home_help to WidgetUpdater.Kind.HELP,
        R.id.home_family to WidgetUpdater.Kind.FAMILY,
        R.id.home_messages to WidgetUpdater.Kind.MESSAGES,
    )
    private val render = Runnable { render() }
    private lateinit var root: View

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)
        root = findViewById(R.id.home_root)
        root.addOnLayoutChangeListener { _, left, top, right, bottom, oldLeft, oldTop, oldRight, oldBottom ->
            if (right - left != oldRight - oldLeft || bottom - top != oldBottom - oldTop) scheduleRender()
        }
        findViewById<View>(R.id.home_settings).apply {
            setOnClickListener { Toast.makeText(context, R.string.home_settings_hint, Toast.LENGTH_LONG).show() }
            setOnLongClickListener {
                showAdminMenu(it)
                true
            }
        }
        // Back does nothing on the home screen.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
    }

    /** For the relative: the way to the settings and to every other app, e.g. the store. */
    private fun showAdminMenu(anchor: View) {
        PopupMenu(this, anchor).apply {
            menu.add(R.string.home_settings).setOnMenuItemClickListener {
                Launchers.openSettings(this@HomeActivity)
                true
            }
            menu.add(R.string.settings_all_apps).setOnMenuItemClickListener {
                startActivity(Intent(this@HomeActivity, AppsActivity::class.java))
                true
            }
            show()
        }
    }

    override fun onStart() {
        super.onStart()
        WidgetUpdater.onChange = { scheduleRender() }
        buildDock()
        scheduleRender()
    }

    override fun onStop() {
        WidgetUpdater.onChange = null
        root.removeCallbacks(render)
        super.onStop()
    }

    /** Changes come in bursts and from other threads; draw once, on the main thread. */
    private fun scheduleRender() {
        root.removeCallbacks(render)
        root.post(render)
    }

    private fun render() {
        val density = resources.displayMetrics.density
        for ((id, kind) in slots) {
            val slot = findViewById<FrameLayout>(id)
            if (slot.width == 0 || slot.height == 0) continue
            val views = WidgetUpdater.build(this, kind, (slot.width / density).toInt(), (slot.height / density).toInt())
            val content = views.apply(applicationContext, slot)
            slot.removeAllViews()
            slot.addView(content)
        }
    }

    // --- dock ---------------------------------------------------------------------------------

    private fun buildDock() {
        val dock = findViewById<ViewGroup>(R.id.home_dock)
        dock.removeAllViews()
        val buttons = listOfNotNull(
            phoneApp()?.let { R.string.home_phone to it },
            messengerApp()?.let { R.string.home_messenger to it },
            photosApp()?.let { R.string.home_photos to it },
        )
        for ((label, intent) in buttons) {
            val button = LayoutInflater.from(this).inflate(R.layout.home_dock_button, dock, false)
            button.findViewById<TextView>(R.id.dock_label).setText(label)
            button.findViewById<ImageView>(R.id.dock_icon).setImageDrawable(
                try {
                    packageManager.getActivityIcon(intent)
                } catch (e: PackageManager.NameNotFoundException) {
                    null
                },
            )
            button.setOnClickListener { open(intent) }
            dock.addView(button)
        }
    }

    private fun open(intent: Intent) {
        try {
            startActivity(Intent(intent).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "The app behind a home button is gone", e)
            buildDock()
        }
    }

    /** The intent with the component that handles it, so the button can show that app's icon. */
    private fun resolved(intent: Intent): Intent? {
        val info = packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
            ?: return null
        if (info.packageName == "android") return null // the system's app chooser, not an app
        return Intent(intent).setComponent(ComponentName(info.packageName, info.name))
    }

    private fun phoneApp(): Intent? = resolved(Intent(Intent.ACTION_DIAL))

    private fun messengerApp(): Intent? =
        Launchers.installedMessenger(this)?.let { launcherOf(it) }

    private fun photosApp(): Intent? =
        resolved(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_GALLERY))
            ?: GALLERY_PACKAGES.firstNotNullOfOrNull { launcherOf(it) }

    private fun launcherOf(packageName: String): Intent? {
        val intent = packageManager.getLaunchIntentForPackage(packageName) ?: return null
        return if (intent.component != null) intent else resolved(intent)
    }

    companion object {
        private const val TAG = "HomeActivity"
        private val GALLERY_PACKAGES = listOf("com.miui.gallery", "com.google.android.apps.photos")

        /** Whether the Home button of the device opens this app. */
        fun isDefaultHome(context: Context): Boolean {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            val info = context.packageManager.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)
            return info?.activityInfo?.packageName == context.packageName
        }
    }
}
