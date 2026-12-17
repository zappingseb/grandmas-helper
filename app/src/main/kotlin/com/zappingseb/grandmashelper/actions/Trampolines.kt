package com.zappingseb.grandmashelper.actions

import android.app.Activity
import android.os.Bundle
import com.zappingseb.grandmashelper.core.MessageLog
import com.zappingseb.grandmashelper.data.MessageStore
import com.zappingseb.grandmashelper.data.SettingsStore

/**
 * Invisible activities the widgets start. They are not exported and only take the id of a
 * configured contact, so nothing outside the app can make them call or message someone else.
 */
class CallActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val id = intent.getStringExtra(EXTRA_CONTACT_ID)
        val contact = SettingsStore(this).load().contacts.firstOrNull { it.id == id }
        if (contact != null) Launchers.call(this, contact) else Launchers.openSettings(this)
        finish()
    }
}

/** Opens the chat of a contact, or just the messenger when no contact id is given. */
class ChatActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val settings = SettingsStore(this).load()
        val id = intent.getStringExtra(EXTRA_CONTACT_ID)
        val contact = settings.contacts.firstOrNull { it.id == id }
        val conversation = intent.getStringExtra(EXTRA_CONVERSATION)
        val app = intent.getStringExtra(EXTRA_APP)
        if (conversation != null) {
            MessageStore.update(this) { MessageLog.markConversationRead(it, app, conversation) }
        }
        if (contact != null) {
            MessageStore.update(this) { list ->
                listOf(contact.displayName, contact.fullName).fold(list) { acc, name ->
                    MessageLog.markConversationRead(acc, null, name)
                }
            }
            Launchers.openChat(this, contact.phone, settings.countryCode)
        } else {
            Launchers.openMessenger(this, app)
        }
        finish()
    }
}

class HelpActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Launchers.openHelp(this, SettingsStore(this).load().meetLink)
        finish()
    }
}

const val EXTRA_CONTACT_ID = "contact_id"
const val EXTRA_CONVERSATION = "conversation"
const val EXTRA_APP = "app"
