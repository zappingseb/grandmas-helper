package com.zappingseb.grandmashelper.home

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.core.AppEntry
import com.zappingseb.grandmashelper.core.AppList

/**
 * All installed apps as a plain list. It is reached from the settings only: with this app as
 * home screen there is no app drawer, and a relative still needs the system settings or the store.
 */
class AppsActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setTitle(R.string.settings_all_apps)
        setContentView(R.layout.activity_apps)
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val apps = AppList.sorted(
            packageManager.queryIntentActivities(launcher, 0).map {
                AppEntry(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.activityInfo.name)
            },
            ownPackage = packageName,
            locale = resources.configuration.locales[0],
        )
        val list = findViewById<ListView>(R.id.apps_list)
        list.adapter = Adapter(apps)
        list.setOnItemClickListener { _, _, position, _ -> open(apps[position]) }
    }

    private fun open(app: AppEntry) {
        val intent = Intent(Intent.ACTION_MAIN)
            .addCategory(Intent.CATEGORY_LAUNCHER)
            .setComponent(ComponentName(app.packageName, app.activityName))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
        try {
            startActivity(intent)
        } catch (e: ActivityNotFoundException) {
            Log.w(TAG, "${app.packageName} cannot be started", e)
        } catch (e: SecurityException) {
            Log.w(TAG, "${app.packageName} may not be started", e)
        }
    }

    private inner class Adapter(private val apps: List<AppEntry>) : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(position: Int) = apps[position]
        override fun getItemId(position: Int) = position.toLong()

        override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
            val row = convertView ?: layoutInflater.inflate(R.layout.apps_row, parent, false)
            val app = apps[position]
            row.findViewById<TextView>(R.id.app_label).text = app.label
            row.findViewById<ImageView>(R.id.app_icon).setImageDrawable(
                try {
                    packageManager.getActivityIcon(ComponentName(app.packageName, app.activityName))
                } catch (e: PackageManager.NameNotFoundException) {
                    null
                },
            )
            return row
        }
    }

    private companion object {
        const val TAG = "AppsActivity"
    }
}
