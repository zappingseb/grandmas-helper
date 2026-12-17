package com.zappingseb.wasimulator

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.provider.ContactsContract.CommonDataKinds.Phone
import android.util.Log

data class SimContact(val name: String, val phone: String)

/** Read access to the device contacts that have a phone number. */
object Contacts {
    private const val TAG = "WaSimContacts"

    fun hasPermission(context: Context): Boolean =
        context.checkSelfPermission(Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    /** Contacts with a phone number, sorted by name. Empty without the READ_CONTACTS permission. */
    fun list(context: Context): List<SimContact> {
        if (!hasPermission(context)) return emptyList()
        val result = LinkedHashMap<String, SimContact>()
        try {
            context.contentResolver.query(
                Phone.CONTENT_URI,
                arrayOf(Phone.DISPLAY_NAME, Phone.NUMBER),
                null,
                null,
                Phone.DISPLAY_NAME + " COLLATE LOCALIZED ASC",
            )?.use { c ->
                while (c.moveToNext()) {
                    val name = c.getString(0)?.trim().orEmpty()
                    val number = c.getString(1)?.trim().orEmpty()
                    if (name.isEmpty() || PhoneNumbers.normalize(number).isEmpty()) continue
                    result.putIfAbsent(name + "|" + PhoneNumbers.normalize(number), SimContact(name, number))
                }
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "Contacts are not readable", e)
        }
        return result.values.toList()
    }

    fun nameFor(context: Context, phone: String): String? =
        list(context).firstOrNull { PhoneNumbers.matches(it.phone, phone) }?.name
}
