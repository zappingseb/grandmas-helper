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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FloatingActionButton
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
        enableEdgeToEdge(statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT))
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
                    fontSize = 26.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimColors.DarkGreen)
                        .statusBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(SimColors.Banner)
                        .padding(start = 24.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.banner),
                        color = SimColors.Text,
                        fontSize = 16.sp,
                        modifier = Modifier.weight(1f),
                    )
                    TextButton(onClick = { ChatStore.clear(context) }) {
                        Text(stringResource(R.string.clear_all))
                    }
                }
            }
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = {
                    contacts = Contacts.list(context)
                    showDialog = true
                },
                containerColor = SimColors.DarkGreen,
                contentColor = Color.White,
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.simulate_title))
            }
        },
    ) { padding ->
        if (chats.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), contentAlignment = Alignment.Center) {
                Text(stringResource(R.string.no_chats), fontSize = 20.sp, color = SimColors.Time)
            }
        } else {
            LazyColumn(Modifier.fillMaxSize().padding(padding)) {
                items(chats.sortedByDescending { it.lastTs }, key = { it.key }) { chat ->
                    ChatRow(chat) { context.startActivity(ChatActivity.intent(context, chat.key)) }
                    HorizontalDivider()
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
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 24.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Avatar(chat.name, chat.key, size = 56.dp, fontSize = 26.sp)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(chat.name, fontSize = 22.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                text = last?.text.orEmpty(),
                fontSize = 18.sp,
                color = SimColors.Time,
                fontWeight = if (unread > 0) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (last != null) {
            Spacer(Modifier.width(16.dp))
            Column(horizontalAlignment = Alignment.End) {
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
                    fontSize = 16.sp,
                    color = SimColors.Time,
                )
                if (unread > 0) {
                    Text(unread.toString(), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = SimColors.DarkGreen)
                }
            }
        }
    }
}

@Composable
private fun SimulateDialog(
    contacts: List<SimContact>,
    onDismiss: () -> Unit,
    onReceive: (name: String, phone: String, text: String) -> Unit,
) {
    var name by rememberSaveable { mutableStateOf("") }
    var phone by rememberSaveable { mutableStateOf("") }
    var text by rememberSaveable { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.simulate_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (contacts.isEmpty()) {
                    Text(stringResource(R.string.simulate_no_contacts))
                } else {
                    Text(stringResource(R.string.simulate_contacts), fontWeight = FontWeight.Medium)
                    LazyColumn(Modifier.fillMaxWidth().heightIn(max = 180.dp)) {
                        items(contacts) { contact ->
                            val selected = contact.name == name && contact.phone == phone
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .background(if (selected) SimColors.Outgoing else Color.Transparent)
                                    .clickable {
                                        name = contact.name
                                        phone = contact.phone
                                    }
                                    .padding(horizontal = 8.dp, vertical = 10.dp),
                            ) {
                                Text(contact.name, Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(contact.phone, color = SimColors.Time)
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.simulate_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = phone,
                    onValueChange = { phone = it },
                    label = { Text(stringResource(R.string.simulate_phone)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { text = it },
                    label = { Text(stringResource(R.string.simulate_text)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = text.isNotBlank() && (name.isNotBlank() || phone.isNotBlank()),
                onClick = { onReceive(name.trim().ifEmpty { phone.trim() }, phone.trim(), text.trim()) },
            ) { Text(stringResource(R.string.simulate_receive)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) } },
    )
}
