package com.zappingseb.grandmashelper.settings

import android.Manifest
import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import com.zappingseb.grandmashelper.core.HelpTarget
import com.zappingseb.grandmashelper.actions.Launchers
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.clickable
import com.zappingseb.grandmashelper.core.AppEntry
import com.zappingseb.grandmashelper.core.AppList
import com.zappingseb.grandmashelper.home.AppsActivity
import com.zappingseb.grandmashelper.home.HomeActivity
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.provider.Settings as SystemSettings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zappingseb.grandmashelper.R
import com.zappingseb.grandmashelper.core.MeetLink
import com.zappingseb.grandmashelper.core.NameMatcher
import com.zappingseb.grandmashelper.core.PhoneNumbers
import com.zappingseb.grandmashelper.data.ContactImporter
import com.zappingseb.grandmashelper.data.FamilyContact
import com.zappingseb.grandmashelper.data.Settings
import com.zappingseb.grandmashelper.data.SettingsStore
import com.zappingseb.grandmashelper.navbar.NavBarService
import com.zappingseb.grandmashelper.notifications.WhatsAppNotificationListener
import com.zappingseb.grandmashelper.widget.Avatars
import com.zappingseb.grandmashelper.widget.FamilyWidgetReceiver
import com.zappingseb.grandmashelper.widget.HelpWidgetReceiver
import com.zappingseb.grandmashelper.widget.MessagesWidgetReceiver
import com.zappingseb.grandmashelper.widget.VoiceWidgetReceiver
import com.zappingseb.grandmashelper.widget.WidgetUpdater

private val Purple = Color(0xFF6750A4)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = lightColorScheme(primary = Purple), content = content)
}

/** The app itself: a relative sets up contacts, helper, permissions and widgets here. */
class SettingsActivity : ComponentActivity() {
    private lateinit var store: SettingsStore
    private var settings by mutableStateOf(Settings())

    /** Bumped on resume so permission and widget states are read again. */
    private var refresh by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        store = SettingsStore(this)
        settings = store.load()
        setContent { AppTheme { SettingsScreen() } }
    }

    override fun onResume() {
        super.onResume()
        refresh++
        loadMissingPhotos()
        WidgetUpdater.updateAll(this)
    }

    private fun change(new: Settings) {
        settings = new
        store.save(new)
    }

    private fun granted(permission: String) = checkSelfPermission(permission) == PackageManager.PERMISSION_GRANTED

    /** Photos can only be copied once the contacts permission is there. */
    private fun loadMissingPhotos() {
        if (!granted(Manifest.permission.READ_CONTACTS)) return
        val updated = settings.contacts.map { c ->
            if (c.photoFile == null && c.lookupUri != null) {
                c.copy(photoFile = ContactImporter.copyPhoto(this, Uri.parse(c.lookupUri), c.id))
            } else {
                c
            }
        }
        if (updated != settings.contacts) change(settings.copy(contacts = updated))
    }

    private fun addPicked(uri: Uri?) {
        if (uri == null) return
        val contact = ContactImporter.import(this, uri)
        when {
            contact == null -> toast(R.string.toast_contact_failed)
            settings.contacts.any { PhoneNumbers.sameNumber(it.phone, contact.phone, settings.countryCode) } ->
                {
                    ContactImporter.deletePhoto(this, contact.photoFile)
                    toast(R.string.toast_contact_exists)
                }
            settings.contacts.size < SettingsStore.MAX_CONTACTS -> change(settings.copy(contacts = settings.contacts + contact))
        }
    }

    private fun toast(text: Int) = Toast.makeText(this, text, Toast.LENGTH_LONG).show()

    private fun pin(provider: Class<out AppWidgetProvider>) {
        val manager = AppWidgetManager.getInstance(this)
        if (manager == null || !manager.isRequestPinAppWidgetSupported) {
            toast(R.string.toast_pin_unsupported)
            return
        }
        // Redraw once the launcher has placed the widget.
        val callback = PendingIntent.getBroadcast(
            this,
            0,
            Intent(this, provider).setAction(AppWidgetManager.ACTION_APPWIDGET_UPDATE),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        if (!manager.requestPinAppWidget(ComponentName(this, provider), null, callback)) {
            toast(R.string.toast_pin_unsupported)
        }
    }

    @OptIn(ExperimentalMaterial3Api::class)
    @Composable
    private fun SettingsScreen() {
        @Suppress("UNUSED_VARIABLE", "unused")
        val tick = refresh // read so the screen recomposes after onResume
        Scaffold(topBar = { TopAppBar(title = { Text(stringResource(R.string.settings_title)) }) }) { padding ->
            Column(
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .imePadding() // keeps the focused field above the keyboard
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 8.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Column(modifier = Modifier.widthIn(max = 720.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    FamilySection()
                    HelpSection()
                    WhatsAppSection()
                    PermissionSection(tick)
                    HomeSection(tick)
                    NavSection(tick)
                    WidgetSection(tick)
                }
            }
        }
    }

    @Composable
    private fun Section(title: String, content: @Composable () -> Unit) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(title, style = MaterialTheme.typography.titleLarge)
                content()
            }
        }
    }

    @Composable
    private fun FamilySection() {
        val picker = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) addPicked(result.data?.data)
        }
        val launchPicker = {
            try {
                picker.launch(Intent(Intent.ACTION_PICK, ContactsContract.CommonDataKinds.Phone.CONTENT_URI))
            } catch (e: ActivityNotFoundException) {
                toast(R.string.toast_contact_failed)
            }
        }
        // Ask for the contacts permission first so the photo can be copied; the picker works either way.
        val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            refresh++
            launchPicker()
        }
        Section(stringResource(R.string.settings_family)) {
            Text(
                stringResource(R.string.settings_family_hint, SettingsStore.MAX_CONTACTS),
                style = MaterialTheme.typography.bodyMedium,
            )
            val contacts = settings.contacts
            if (contacts.isEmpty()) Text(stringResource(R.string.settings_no_contacts))
            contacts.forEachIndexed { index, contact ->
                ContactRow(
                    contact = contact,
                    duplicate = contacts.count {
                        NameMatcher.normalize(it.displayName) == NameMatcher.normalize(contact.displayName)
                    } > 1,
                    canMoveUp = index > 0,
                    canMoveDown = index < contacts.lastIndex,
                    onName = { name ->
                        change(settings.copy(contacts = contacts.map { if (it.id == contact.id) it.copy(displayName = name) else it }))
                    },
                    onMove = { delta ->
                        val list = contacts.toMutableList()
                        list.add(index + delta, list.removeAt(index))
                        change(settings.copy(contacts = list))
                    },
                    onRemove = {
                        ContactImporter.deletePhoto(this, contact.photoFile)
                        change(settings.copy(contacts = contacts.filter { it.id != contact.id }))
                    },
                )
            }
            Button(
                enabled = contacts.size < SettingsStore.MAX_CONTACTS,
                onClick = {
                    if (granted(Manifest.permission.READ_CONTACTS)) launchPicker() else permission.launch(Manifest.permission.READ_CONTACTS)
                },
            ) { Text(stringResource(R.string.settings_add_contact)) }
        }
    }

    @Composable
    private fun ContactRow(
        contact: FamilyContact,
        duplicate: Boolean,
        canMoveUp: Boolean,
        canMoveDown: Boolean,
        onName: (String) -> Unit,
        onMove: (Int) -> Unit,
        onRemove: () -> Unit,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val avatar = remember(contact.photoFile, contact.displayName) {
                Avatars.forContact(this@SettingsActivity, contact, 128).asImageBitmap()
            }
            Image(bitmap = avatar, contentDescription = null, modifier = Modifier.size(56.dp))
            Column(modifier = Modifier.weight(1f)) {
                OutlinedTextField(
                    value = contact.displayName,
                    onValueChange = onName,
                    label = { Text(stringResource(R.string.settings_contact_name)) },
                    singleLine = true,
                    isError = duplicate || contact.displayName.isBlank(),
                    supportingText = {
                        Text(
                            if (duplicate) stringResource(R.string.settings_name_duplicate)
                            else listOf(contact.fullName, contact.phone).filter { it.isNotBlank() }.joinToString(" · "),
                        )
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            IconButton(onClick = { onMove(-1) }, enabled = canMoveUp) {
                Icon(Icons.Filled.KeyboardArrowUp, contentDescription = stringResource(R.string.settings_move_up))
            }
            IconButton(onClick = { onMove(1) }, enabled = canMoveDown) {
                Icon(Icons.Filled.KeyboardArrowDown, contentDescription = stringResource(R.string.settings_move_down))
            }
            IconButton(onClick = onRemove) {
                Icon(Icons.Filled.Delete, contentDescription = stringResource(R.string.settings_remove))
            }
        }
    }

    @Composable
    private fun HelpSection() {
        Section(stringResource(R.string.settings_help)) {
            OutlinedTextField(
                value = settings.helperName,
                onValueChange = { change(settings.copy(helperName = it)) },
                label = { Text(stringResource(R.string.settings_helper_name)) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            val link = settings.meetLink
            val invalid = link.isNotBlank() && !MeetLink.isValid(MeetLink.clean(link))
            OutlinedTextField(
                value = link,
                onValueChange = { text ->
                    val cleaned = MeetLink.clean(text)
                    change(settings.copy(meetLink = if (MeetLink.isValid(cleaned)) cleaned else text))
                },
                label = { Text(stringResource(R.string.settings_meet_link)) },
                placeholder = { Text(stringResource(R.string.settings_meet_link_hint)) },
                singleLine = true,
                isError = invalid,
                supportingText = { if (invalid) Text(stringResource(R.string.settings_meet_link_error)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                modifier = Modifier.fillMaxWidth(),
            )
            HelpAppRow()
        }
    }

    /** The text message the help button sends to the helper. */
    @Composable
    private fun HelpSmsRows() {
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
            if (ok) change(settings.copy(helpSms = true))
            else Toast.makeText(this, R.string.settings_help_sms_denied, Toast.LENGTH_LONG).show()
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.settings_help_sms),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(
                checked = settings.helpSms && granted(Manifest.permission.SEND_SMS),
                onCheckedChange = { on ->
                    when {
                        !on -> change(settings.copy(helpSms = false))
                        granted(Manifest.permission.SEND_SMS) -> change(settings.copy(helpSms = true))
                        else -> request.launch(Manifest.permission.SEND_SMS)
                    }
                },
            )
        }
        if (!settings.helpSms) return
        OutlinedTextField(
            value = settings.helpSmsText,
            onValueChange = { change(settings.copy(helpSmsText = it)) },
            label = { Text(stringResource(R.string.settings_help_sms_text)) },
            placeholder = { Text(stringResource(R.string.help_sms_default)) },
            supportingText = { Text(stringResource(R.string.settings_help_sms_hint)) },
            modifier = Modifier.fillMaxWidth(),
        )
    }

    /** The remote-support app the help button opens instead of the Meet link. */
    @Composable
    private fun HelpAppRow() {
        var choosing by remember { mutableStateOf(false) }
        val chosen = settings.helpApp
        val label = when {
            chosen.isEmpty() -> stringResource(R.string.settings_help_app_none)
            chosen == HelpTarget.CALL_ONLY -> stringResource(R.string.settings_help_app_call)
            else -> appLabel(chosen) ?: stringResource(R.string.settings_help_app_missing, chosen)
        }
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(stringResource(R.string.settings_help_app), style = MaterialTheme.typography.bodyLarge)
                Text(label, style = MaterialTheme.typography.bodyMedium)
            }
            FilledTonalButton(onClick = { choosing = true }) { Text(stringResource(R.string.settings_help_app_choose)) }
        }
        Text(stringResource(R.string.settings_help_app_hint), style = MaterialTheme.typography.bodyMedium)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                stringResource(R.string.settings_help_call),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.weight(1f),
            )
            Switch(checked = settings.helpCall, onCheckedChange = { change(settings.copy(helpCall = it)) })
        }
        OutlinedTextField(
            value = settings.helperPhone,
            onValueChange = { change(settings.copy(helperPhone = it)) },
            label = { Text(stringResource(R.string.settings_helper_phone)) },
            supportingText = {
                val number = Launchers.helperNumber(settings)
                Text(
                    if (number == null) stringResource(R.string.settings_helper_phone_missing)
                    else stringResource(R.string.settings_helper_phone_used, number),
                )
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
            modifier = Modifier.fillMaxWidth(),
        )
        HelpSmsRows()
        if (!choosing) return
        val apps = remember { installedApps() }
        AlertDialog(
            onDismissRequest = { choosing = false },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { choosing = false }) { Text(stringResource(R.string.voice_close)) }
            },
            title = { Text(stringResource(R.string.settings_help_app)) },
            text = {
                LazyColumn {
                    item {
                        HelpAppChoice(stringResource(R.string.settings_help_app_none)) {
                            change(settings.copy(helpApp = ""))
                            choosing = false
                        }
                    }
                    item {
                        HelpAppChoice(stringResource(R.string.settings_help_app_call)) {
                            change(settings.copy(helpApp = HelpTarget.CALL_ONLY))
                            choosing = false
                        }
                    }
                    items(apps) { app ->
                        HelpAppChoice(app.label) {
                            change(settings.copy(helpApp = app.packageName))
                            choosing = false
                        }
                    }
                }
            },
        )
    }

    @Composable
    private fun HelpAppChoice(label: String, onClick: () -> Unit) {
        Text(
            label,
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(vertical = 14.dp),
        )
    }

    private fun appLabel(packageName: String): String? = try {
        packageManager.getApplicationLabel(packageManager.getApplicationInfo(packageName, 0)).toString()
    } catch (e: PackageManager.NameNotFoundException) {
        null
    }

    private fun installedApps(): List<AppEntry> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return AppList.sorted(
            packageManager.queryIntentActivities(launcher, 0).map {
                AppEntry(it.loadLabel(packageManager).toString(), it.activityInfo.packageName, it.activityInfo.name)
            },
            ownPackage = packageName,
            locale = resources.configuration.locales[0],
        ).distinctBy { it.packageName }
    }

    @Composable
    private fun WhatsAppSection() {
        Section(stringResource(R.string.settings_whatsapp)) {
            OutlinedTextField(
                value = settings.countryCode,
                onValueChange = { text -> change(settings.copy(countryCode = text.filter { it.isDigit() }.take(4))) },
                label = { Text(stringResource(R.string.settings_country_code)) },
                prefix = { Text("+") },
                singleLine = true,
                isError = settings.countryCode.isBlank(),
                supportingText = { Text(stringResource(R.string.settings_country_code_hint)) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    @Composable
    private fun PermissionSection(@Suppress("UNUSED_PARAMETER") tick: Int) {
        val request = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
            refresh++
            loadMissingPhotos()
        }
        Section(stringResource(R.string.settings_permissions)) {
            listOf(
                R.string.perm_contacts to Manifest.permission.READ_CONTACTS,
                R.string.perm_phone to Manifest.permission.CALL_PHONE,
                R.string.perm_microphone to Manifest.permission.RECORD_AUDIO,
            ).forEach { (label, permission) ->
                val ok = granted(permission)
                StatusRow(
                    label = stringResource(label),
                    ok = ok,
                    button = stringResource(R.string.perm_allow),
                    onClick = {
                        if (shouldShowRequestPermissionRationale(permission) || !ok) request.launch(permission)
                    },
                )
            }
            StatusRow(
                label = stringResource(R.string.perm_notifications),
                ok = WhatsAppNotificationListener.isEnabled(this),
                button = stringResource(R.string.perm_open_settings),
                showButtonWhenOk = true,
                onClick = {
                    try {
                        startActivity(Intent(SystemSettings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
                    } catch (e: ActivityNotFoundException) {
                        startActivity(Intent(SystemSettings.ACTION_SETTINGS))
                    }
                },
            )
            FilledTonalButton(
                onClick = {
                    startActivity(
                        Intent(SystemSettings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)),
                    )
                },
            ) { Text(stringResource(R.string.perm_app_settings)) }
        }
    }

    @Composable
    private fun HomeSection(@Suppress("UNUSED_PARAMETER") tick: Int) {
        Section(stringResource(R.string.settings_home)) {
            Text(stringResource(R.string.settings_home_hint), style = MaterialTheme.typography.bodyMedium)
            StatusRow(
                label = stringResource(R.string.settings_home_default),
                ok = HomeActivity.isDefaultHome(this),
                showButtonWhenOk = true,
                okText = R.string.settings_home_on,
                missingText = R.string.settings_home_off,
                button = stringResource(R.string.settings_home_open),
            ) {
                try {
                    startActivity(Intent(SystemSettings.ACTION_HOME_SETTINGS))
                } catch (e: ActivityNotFoundException) {
                    startActivity(Intent(SystemSettings.ACTION_SETTINGS))
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(stringResource(R.string.settings_all_apps), style = MaterialTheme.typography.bodyLarge)
                    Text(stringResource(R.string.settings_all_apps_hint), style = MaterialTheme.typography.bodyMedium)
                }
                FilledTonalButton(
                    onClick = { startActivity(Intent(this@SettingsActivity, AppsActivity::class.java)) },
                ) {
                    Text(stringResource(R.string.settings_open))
                }
            }
        }
    }

    @Composable
    private fun NavSection(@Suppress("UNUSED_PARAMETER") tick: Int) {
        Section(stringResource(R.string.settings_nav)) {
            Text(
                stringResource(R.string.settings_nav_hint, stringResource(R.string.nav_service_label)),
                style = MaterialTheme.typography.bodyMedium,
            )
            StatusRow(
                label = stringResource(R.string.settings_nav_service),
                ok = NavBarService.isEnabled(this),
                okText = R.string.settings_nav_on,
                missingText = R.string.settings_nav_off,
                button = stringResource(R.string.settings_nav_open),
                showButtonWhenOk = true,
                onClick = {
                    try {
                        startActivity(Intent(SystemSettings.ACTION_ACCESSIBILITY_SETTINGS))
                    } catch (e: ActivityNotFoundException) {
                        startActivity(Intent(SystemSettings.ACTION_SETTINGS))
                    }
                },
            )
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    stringResource(R.string.settings_nav_show),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = settings.navBarEnabled,
                    onCheckedChange = { change(settings.copy(navBarEnabled = it)) },
                )
            }
        }
    }

    @Composable
    private fun StatusRow(
        label: String,
        ok: Boolean,
        button: String,
        showButtonWhenOk: Boolean = false,
        okText: Int = R.string.perm_granted,
        missingText: Int = R.string.perm_missing,
        onClick: () -> Unit,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(modifier = Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(if (ok) okText else missingText),
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (ok) Color(0xFF146C2E) else MaterialTheme.colorScheme.error,
                )
            }
            if (!ok || showButtonWhenOk) FilledTonalButton(onClick = onClick) { Text(button) }
        }
    }

    @Composable
    private fun WidgetSection(@Suppress("UNUSED_PARAMETER") tick: Int) {
        Section(stringResource(R.string.settings_widgets)) {
            Text(stringResource(R.string.settings_widgets_hint), style = MaterialTheme.typography.bodyMedium)
            listOf(
                R.string.widget_voice_label to VoiceWidgetReceiver::class.java,
                R.string.widget_family_label to FamilyWidgetReceiver::class.java,
                R.string.widget_messages_label to MessagesWidgetReceiver::class.java,
                R.string.widget_help_label to HelpWidgetReceiver::class.java,
            ).forEach { (label, provider) ->
                val placed = WidgetUpdater.hasWidget(this, provider)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stringResource(label), style = MaterialTheme.typography.bodyLarge)
                        if (placed) {
                            Text(
                                stringResource(R.string.settings_widget_added),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color(0xFF146C2E),
                            )
                        }
                    }
                    FilledTonalButton(onClick = { pin(provider) }) { Text(stringResource(R.string.settings_add)) }
                }
            }
        }
    }
}
