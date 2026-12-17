package com.zappingseb.grandmashelper.navbar

import android.accessibilityservice.AccessibilityService
import android.annotation.SuppressLint
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.provider.Settings as SystemSettings
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.ImageView
import android.widget.TextView
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.core.NavBarSizing
import com.zappingseb.grandmashelper.data.SettingsStore
import kotlin.math.roundToInt

/**
 * Draws two large buttons, Back and Home, over the system navigation bar, whose own buttons
 * are too small for a senior and cannot be enlarged. It reads nothing from the screen.
 */
class NavBarService : AccessibilityService() {
    private lateinit var store: SettingsStore
    private var connected = false
    private var bar: View? = null
    private var barHeightPx = 0

    private val settingsListener = SharedPreferences.OnSharedPreferenceChangeListener { _, _ -> refresh() }

    /** The bar is hidden on the lock screen; these broadcasts tell when that changes. */
    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = refresh()
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        store = SettingsStore(this)
        store.registerListener(settingsListener)
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        registerReceiver(screenReceiver, filter)
        connected = true
        refresh()
    }

    override fun onUnbind(intent: Intent?): Boolean {
        release()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        release()
        super.onDestroy()
    }

    private fun release() {
        if (!connected) return
        connected = false
        store.unregisterListener(settingsListener)
        unregisterReceiver(screenReceiver)
        removeBar()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) = Unit // no events are requested

    override fun onInterrupt() = Unit

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        // New language, density or orientation: build the bar again.
        removeBar()
        refresh()
    }

    /** Shows, hides or resizes the bar so it matches the settings and the current screen. */
    private fun refresh() {
        if (!connected) return
        val settings = store.load()
        val locked = getSystemService(KeyguardManager::class.java)?.isKeyguardLocked == true
        if (!settings.navBarEnabled || locked) {
            removeBar()
            return
        }
        val density = resources.displayMetrics.density
        val insetDp = (navigationBarInsetPx() / density).roundToInt()
        val heightDp = NavBarSizing.barHeight(insetDp, settings.navBarFallbackHeight)
        val heightPx = (heightDp * density).roundToInt()
        val manager = getSystemService(WindowManager::class.java) ?: return
        val current = bar
        try {
            if (current == null) {
                val view = createBar(heightDp)
                manager.addView(view, layoutParams(heightPx))
                bar = view
            } else if (heightPx != barHeightPx) {
                applySizes(current, heightDp)
                manager.updateViewLayout(current, layoutParams(heightPx))
            }
            barHeightPx = heightPx
        } catch (e: WindowManager.BadTokenException) {
            Log.w(TAG, "The navigation buttons cannot be shown", e)
            bar = null
        }
    }

    private fun removeBar() {
        val view = bar ?: return
        bar = null
        try {
            getSystemService(WindowManager::class.java)?.removeViewImmediate(view)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "The navigation buttons were already removed", e)
        }
    }

    @SuppressLint("InflateParams") // a window root has no parent
    private fun createBar(heightDp: Int): View {
        val view = LayoutInflater.from(this).inflate(R.layout.nav_bar, null)
        view.findViewById<View>(R.id.nav_back).setOnClickListener { performGlobalAction(GLOBAL_ACTION_BACK) }
        view.findViewById<View>(R.id.nav_home).setOnClickListener { performGlobalAction(GLOBAL_ACTION_HOME) }
        applySizes(view, heightDp)
        // The system bar changes its height, e.g. when the navigation mode is switched.
        view.setOnApplyWindowInsetsListener { v, insets ->
            v.post { refresh() }
            insets
        }
        return view
    }

    /** Sizes are in dp, not sp: the text must fit the bar whatever the system font size is. */
    private fun applySizes(view: View, heightDp: Int) {
        val label = NavBarSizing.labelSize(heightDp).toFloat()
        val iconPx = (NavBarSizing.iconSize(heightDp) * resources.displayMetrics.density).roundToInt()
        listOf(R.id.nav_back_label, R.id.nav_home_label).forEach {
            view.findViewById<TextView>(it).setTextSize(TypedValue.COMPLEX_UNIT_DIP, label)
        }
        listOf(R.id.nav_back_icon, R.id.nav_home_icon).forEach {
            val icon = view.findViewById<ImageView>(it)
            icon.layoutParams = icon.layoutParams.apply {
                width = iconPx
                height = iconPx
            }
        }
    }

    private fun layoutParams(heightPx: Int): WindowManager.LayoutParams {
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            heightPx,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.OPAQUE,
        )
        params.gravity = Gravity.BOTTOM or Gravity.START
        params.title = "GrandmasHelperNavBar"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.fitInsetsTypes = 0 // lie on the system bar, not above it
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        } else {
            params.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        return params
    }

    /** Height of the system navigation bar at the bottom of the screen, 0 if there is none. */
    private fun navigationBarInsetPx(): Int {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val manager = getSystemService(WindowManager::class.java) ?: return 0
            return manager.currentWindowMetrics.windowInsets
                .getInsetsIgnoringVisibility(WindowInsets.Type.navigationBars()).bottom
        }
        return legacyNavigationBarPx()
    }

    /** Android 9 and 10 have no inset query for a service; the platform dimension is the only source. */
    @SuppressLint("DiscouragedApi", "InternalInsetResource")
    private fun legacyNavigationBarPx(): Int {
        val id = resources.getIdentifier("navigation_bar_height", "dimen", "android")
        return if (id != 0) resources.getDimensionPixelSize(id) else 0
    }

    companion object {
        private const val TAG = "NavBarService"

        /** Whether the service is switched on in the system's accessibility settings. */
        fun isEnabled(context: Context): Boolean {
            val enabled = SystemSettings.Secure.getString(
                context.contentResolver,
                SystemSettings.Secure.ENABLED_ACCESSIBILITY_SERVICES,
            ).orEmpty()
            val own = ComponentName(context, NavBarService::class.java)
            return enabled.split(':').any { ComponentName.unflattenFromString(it) == own }
        }
    }
}
