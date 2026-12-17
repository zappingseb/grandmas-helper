package com.zappingseb.grandmashelper.data

import android.content.Context
import android.content.SharedPreferences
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
    val countryCode: String = PhoneNumbers.DEFAULT_COUNTRY_CODE,
)

/** Settings live in SharedPreferences so widgets can read them synchronously. */
class SettingsStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs: SharedPreferences = appContext.getSharedPreferences("settings", Context.MODE_PRIVATE)

    fun load(): Settings = Settings(
        contacts = parseContacts(prefs.getString(KEY_CONTACTS, null)),
        helperName = prefs.getString(KEY_HELPER, "").orEmpty(),
        meetLink = prefs.getString(KEY_MEET, "").orEmpty(),
        countryCode = prefs.getString(KEY_CC, null) ?: PhoneNumbers.DEFAULT_COUNTRY_CODE,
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
            .putString(KEY_CC, settings.countryCode)
            .apply()
        WidgetUpdater.updateAll(appContext)
    }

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
        const val MAX_CONTACTS = 4
        private const val KEY_CONTACTS = "contacts"
        private const val KEY_HELPER = "helperName"
        private const val KEY_MEET = "meetLink"
        private const val KEY_CC = "countryCode"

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
