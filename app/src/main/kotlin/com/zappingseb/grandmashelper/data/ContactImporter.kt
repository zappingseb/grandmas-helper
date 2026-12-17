package com.zappingseb.grandmashelper.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.ContactsContract
import android.util.Log
import com.zappingseb.grandmashelper.core.PhoneNumbers
import java.io.File
import java.io.IOException
import java.util.UUID

/** Reads the picked phone entry from the address book and copies the photo into app storage. */
object ContactImporter {
    private const val TAG = "ContactImporter"
    private const val PHOTO_SIZE = 416

    /** @param phoneUri result of ACTION_PICK on Phone.CONTENT_URI */
    fun import(context: Context, phoneUri: Uri): FamilyContact? {
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.NUMBER,
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.CONTACT_ID,
            ContactsContract.CommonDataKinds.Phone.LOOKUP_KEY,
        )
        try {
            context.contentResolver.query(phoneUri, projection, null, null, null)?.use { c ->
                if (!c.moveToFirst()) return null
                val number = c.getString(0).orEmpty()
                val name = c.getString(1).orEmpty()
                val contactId = c.getLong(2)
                val lookupKey = c.getString(3)
                val phone = PhoneNumbers.normalize(number)
                if (phone.isEmpty()) return null
                val lookupUri = lookupKey?.let { ContactsContract.Contacts.getLookupUri(contactId, it) }
                val id = UUID.randomUUID().toString()
                return FamilyContact(
                    id = id,
                    displayName = name.trim().substringBefore(' ').ifEmpty { name.trim() },
                    fullName = name.trim(),
                    phone = phone,
                    lookupUri = lookupUri?.toString(),
                    photoFile = lookupUri?.let { copyPhoto(context, it, id) },
                )
            }
        } catch (e: SecurityException) {
            Log.w(TAG, "No access to the picked contact", e)
        }
        return null
    }

    /** Needs READ_CONTACTS (or the temporary grant of the picker). Returns the file name or `null`. */
    fun copyPhoto(context: Context, lookupUri: Uri, id: String): String? {
        try {
            val contactUri = ContactsContract.Contacts.lookupContact(context.contentResolver, lookupUri) ?: return null
            val stream = ContactsContract.Contacts.openContactPhotoInputStream(context.contentResolver, contactUri, true)
                ?: return null
            val source = stream.use { BitmapFactory.decodeStream(it) } ?: return null
            val side = minOf(source.width, source.height)
            val square = Bitmap.createBitmap(source, (source.width - side) / 2, (source.height - side) / 2, side, side)
            val scaled = if (side > PHOTO_SIZE) Bitmap.createScaledBitmap(square, PHOTO_SIZE, PHOTO_SIZE, true) else square
            val name = "$id-${System.currentTimeMillis()}.jpg"
            File(SettingsStore(context).photoDir(), name).outputStream().use {
                scaled.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            return name
        } catch (e: SecurityException) {
            Log.i(TAG, "Contact photo needs the contacts permission")
        } catch (e: IOException) {
            Log.w(TAG, "Contact photo cannot be copied", e)
        }
        return null
    }

    fun deletePhoto(context: Context, fileName: String?) {
        if (fileName == null) return
        val file = File(SettingsStore(context).photoDir(), fileName)
        if (file.exists() && !file.delete()) Log.w(TAG, "Photo file could not be deleted")
    }
}
