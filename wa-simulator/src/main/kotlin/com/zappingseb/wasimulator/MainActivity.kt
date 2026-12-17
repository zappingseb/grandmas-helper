package com.zappingseb.wasimulator

import android.Manifest
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.util.Date

/** Chat list of the simulator, with a dialog to simulate an incoming message. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // Transparent bars: the screen's own colors run behind the status and navigation bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        ChatStore.init(this)
        setContent { SimTheme { ChatListScreen() } }
    }
}

@Composable
private fun ChatListScreen() {
    val context = LocalContext.current
    val chats by ChatStore.chats.collectAsStateWithLifecycle()
    var showDialog by rememberSaveable { mutableStateOf(false) }
    var contacts by remember { mutableStateOf(emptyList<SimContact>()) }

    val permissions = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { contacts = Contacts.list(context) }
    LaunchedEffect(Unit) {
        val wanted = buildList {
            if (!Contacts.hasPermission(context)) add(Manifest.permission.READ_CONTACTS)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) add(Manifest.permission.POST_NOTIFICATIONS)
        }
        contacts = Contacts.list(context)
        if (wanted.isNotEmpty()) permissions.launch(wanted.toTypedArray())
    }

    Scaffold(
        topBar = {
            Column {
                Text(
                    text = stringResource(R.string.app_name),
                    color = Color.White,
                    fontSize = 34.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimColors.DarkGreen)
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 22.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimColors.Banner)
                        .padding(start = 24.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.banner),
                        color = SimColors.Text,
                        fontSize = 20.sp,
                        lineHeight = 28.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Spacer(Modifier.width(12.dp))
                    TextButton(onClick = { ChatStore.clear(context) }, modifier = Modifier.heightIn(min = 64.dp)) {
                        Text(stringResource(R.string.clear_all), fontSize = 22.sp, fontWeight = FontWeight.Medium)
                    }
                }
            }
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    contacts = Contacts.list(context)
                    showDialog = true
                },
                containerColor = SimColors.DarkGreen,
                contentColor = Color.White,
                modifier = Modifier.height(84.dp),
            ) {
                Spacer(Modifier.width(8.dp))
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(40.dp))
                Spacer(Modifier.width(12.dp))
                Text(stringResource(R.string.simulate_button), fontSize = 26.sp, fontWeight = FontWeight.Medium)
                Spacer(Modifier.width(12.dp))
            }
        },
    ) { padding ->
        if (chats.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(
                    stringResource(R.string.no_chats, stringResource(R.string.simulate_button)),
                    fontSize = 28.sp,
                    lineHeight = 38.sp,
                    textAlign = TextAlign.Center,
                    color = SimColors.Time,
                )
            }
        } else {
            // The bottom padding keeps the last chat clear of the button.
            LazyColumn(Modifier.fillMaxSize().padding(padding), contentPadding = PaddingValues(bottom = 124.dp)) {
                items(chats.sortedByDescending { it.lastTs }, key = { it.key }) { chat ->
                    ChatRow(chat) { context.startActivity(ChatActivity.intent(context, chat.key)) }
                    HorizontalDivider(thickness = 2.dp, color = SimColors.Divider)
                }
            }
        }
    }

    if (showDialog) {
        SimulateDialog(
            contacts = contacts,
            onDismiss = { showDialog = false },
            onReceive = { name, phone, text ->
                ChatStore.receive(context, name, phone, text, System.currentTimeMillis())
                showDialog = false
            },
        )
    }
}

@Composable
private fun ChatRow(chat: Chat, onClick: () -> Unit) {
    val context = LocalContext.current
    val last = chat.messages.lastOrNull()
    val unread = chat.unread.size
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 112.dp)
            .clickable(onClick = onClick)
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(chat.name, chat.key, size = 76.dp, fontSize = 36.sp)
        Spacer(Modifier.width(20.dp))
        Column(Modifier.weight(1f)) {
            Text(chat.name, fontSize = 30.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = last?.text.orEmpty(),
                fontSize = 24.sp,
                color = SimColors.Time,
                fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (last != null) {
            Spacer(Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val day = DayLabels.label(
                    ts = last.ts,
                    now = System.currentTimeMillis(),
                    zone = java.time.ZoneId.systemDefault(),
                    locale = LocalConfiguration.current.locales[0],
                    today = "",
                    yesterday = stringResource(R.string.yesterday),
                )
                Text(
                    text = day.ifEmpty { DateFormat.getTimeFormat(context).format(Date(last.ts)) },
                    fontSize = 22.sp,
                    color = SimColors.Time,
                    maxLines = 1,
                )
                if (unread > 0) {
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 40.dp, minHeight = 40.dp)
                            .clip(CircleShape)
                            .background(SimColors.DarkGreen)
                            .padding(horizontal = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(unread.toString(), fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    }
                }
            }
        }
    }
}

private val DialogText = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, color = SimColors.Text)

@Composable
private fun SimulateDialog(
    contacts: List<SimContact>,
    onDismiss: () -> Unit,
    onReceive: (name: String, phone: String, text: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = Color.White,
            modifier = Modifier
                .padding(horizontal = 24.dp, vertical = 24.dp)
                .widthIn(max = 720.dp)
                .fillMaxWidth()
                .imePadding(),
        ) {
            // Title and buttons stay in place; only the part between them scrolls.
            Column(Modifier.padding(28.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    stringResource(R.string.simulate_title),
                    fontSize = 32.sp,
                    lineHeight = 40.sp,
                    fontWeight = FontWeight.Medium,
                    color = SimColors.Text,
                )
                Column(
                    modifier = Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (contacts.isEmpty()) {
                        Text(stringResource(R.string.simulate_no_contacts), style = DialogText)
                    } else {
                        Text(stringResource(R.string.simulate_contacts), style = DialogText, fontWeight = FontWeight.Medium)
                        // A plain column inside the scrolling dialog: every contact is a big row.
                        Column {
                            contacts.forEach { contact ->
                                val selected = contact.name == name && contact.phone == phone
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 80.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(if (selected) SimColors.Outgoing else Color.Transparent)
                                        .selectable(selected = selected, role = Role.RadioButton) {
                                            name = contact.name
                                            phone = contact.phone
                                        }
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Avatar(contact.name, contact.name, size = 56.dp, fontSize = 28.sp)
                                    Spacer(Modifier.width(16.dp))
                                    Column(Modifier.weight(1f)) {
                                        Text(
                                            contact.name,
                                            fontSize = 28.sp,
                                            fontWeight = FontWeight.Medium,
                                            color = SimColors.Text,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(contact.phone, fontSize = 22.sp, color = SimColors.Time, maxLines = 1)
                                    }
                                }
                                HorizontalDivider(color = SimColors.Divider)
                            }
                        }
                    }
                    DialogField(name, { name = it }, R.string.simulate_name, singleLine = true)
                    DialogField(phone, { phone = it }, R.string.simulate_phone, singleLine = true, keyboardType = KeyboardType.Phone)
                    DialogField(text, { text = it }, R.string.simulate_text, singleLine = false)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                    ) { Text(stringResource(R.string.cancel), fontSize = 26.sp, maxLines = 1) }
                    Button(
                        enabled = text.isNotBlank() && (name.isNotBlank() || phone.isNotBlank()),
                        onClick = { onReceive(name.trim().ifEmpty { phone.trim() }, phone.trim(), text.trim()) },
                        modifier = Modifier.weight(1f).heightIn(min = 72.dp),
                    ) { Text(stringResource(R.string.simulate_receive), fontSize = 26.sp, maxLines = 1) }
                }
            }
        }
    }
}

/** A text field with its label above it: a floating label would shrink to a small size. */
@Composable
private fun DialogField(
    value: String,
    onValueChange: (String) -> Unit,
    label: Int,
    singleLine: Boolean,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(stringResource(label), style = DialogText, fontWeight = FontWeight.Medium)
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = DialogText,
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 2,
            keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp),
        )
    }
}
