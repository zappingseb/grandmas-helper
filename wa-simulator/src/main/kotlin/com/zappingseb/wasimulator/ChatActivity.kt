package com.zappingseb.wasimulator

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import android.text.format.DateFormat
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import java.time.ZoneId
import java.util.Date

/**
 * One simulated chat. Opened from the chat list and from notifications (extra [EXTRA_KEY]) and
 * from outside with ACTION_VIEW on "https://wa.me/<digits>" or "whatsapp://send?phone=<digits>".
 */
class ChatActivity : ComponentActivity() {
    private var chatKey by mutableStateOf<String?>(null)
    private var resumed = false

    override fun onCreate(savedInstanceState: Bundle?) {
        // Transparent bars: the screen's own colors run behind the status and navigation bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        ChatStore.init(this)
        chatKey = savedInstanceState?.getString(EXTRA_KEY) ?: resolve(intent)
        if (chatKey == null) {
            Log.w(TAG, "No chat for intent $intent, opening the chat list")
            startActivity(Intent(this, MainActivity::class.java))
            finish()
            return
        }
        setContent {
            SimTheme {
                val chats by ChatStore.chats.collectAsStateWithLifecycle()
                val chat = chats.firstOrNull { it.key == chatKey }
                if (chat == null) {
                    // The chat was removed (CLEAR) while it was open.
                    LaunchedEffect(Unit) { finish() }
                } else {
                    ChatScreen(
                        chat = chat,
                        onBack = { finish() },
                        onSend = { ChatStore.send(this, chat.key, it) },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        val key = resolve(intent) ?: return
        chatKey = key
        if (resumed) activate(key)
    }

    override fun onResume() {
        super.onResume()
        resumed = true
        chatKey?.let { activate(it) }
    }

    override fun onPause() {
        super.onPause()
        resumed = false
        if (ChatStore.activeKey == chatKey) ChatStore.activeKey = null
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(EXTRA_KEY, chatKey)
    }

    /** The chat is on screen: its messages are read, its notification goes away. */
    private fun activate(key: String) {
        ChatStore.activeKey = key
        ChatStore.markRead(this, key)
    }

    /** Finds or creates the chat an intent points to. Returns null if the intent names no chat. */
    private fun resolve(intent: Intent?): String? {
        intent?.getStringExtra(EXTRA_KEY)?.let { key -> ChatStore.get(key)?.let { return it.key } }
        val phone = PhoneNumbers.fromLink(intent?.dataString) ?: return null
        val display = "+$phone"
        val existing = ChatLogic.find(ChatStore.chats.value, null, display)
        if (existing != null) return existing.key
        val name = Contacts.nameFor(this, display) ?: display
        return ChatStore.ensure(this, name, display).key
    }

    companion object {
        private const val TAG = "WaSimChat"
        const val EXTRA_KEY = "com.zappingseb.wasimulator.extra.CHAT_KEY"

        fun intent(context: Context, key: String): Intent =
            Intent(context, ChatActivity::class.java)
                .putExtra(EXTRA_KEY, key)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

private sealed interface ChatItem {
    data class Day(val label: String) : ChatItem
    data class Bubble(val message: Message) : ChatItem
}

@Composable
private fun ChatScreen(chat: Chat, onBack: () -> Unit, onSend: (String) -> Unit) {
    val context = LocalContext.current
    val today = stringResource(R.string.today)
    val yesterday = stringResource(R.string.yesterday)
    val zone = ZoneId.systemDefault()
    val locale = LocalConfiguration.current.locales[0]
    val now = System.currentTimeMillis()
    val items = buildList {
        var previous: Message? = null
        for (m in chat.messages) {
            if (previous == null || DayLabels.day(previous.ts, zone) != DayLabels.day(m.ts, zone)) {
                add(ChatItem.Day(DayLabels.label(m.ts, now, zone, locale, today, yesterday)))
            }
            add(ChatItem.Bubble(m))
            previous = m
        }
    }
    val listState = rememberLazyListState()
    // Newest message at the bottom: on a new message and while the keyboard slides in or out.
    val keyboard = WindowInsets.ime.getBottom(LocalDensity.current)
    LaunchedEffect(items.size, keyboard) {
        if (items.isNotEmpty()) listState.scrollToItem(items.lastIndex)
    }

    Column(Modifier.fillMaxSize().background(SimColors.ChatBackground)) {
        ChatTopBar(chat, onBack)
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            state = listState,
            contentPadding = PaddingValues(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(items.size) { index ->
                when (val item = items[index]) {
                    is ChatItem.Day -> DayChip(item.label)
                    is ChatItem.Bubble -> MessageBubble(item.message)
                }
            }
        }
        ChatBottomBar(onSend)
    }
}

@Composable
private fun ChatTopBar(chat: Chat, onBack: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SimColors.DarkGreen)
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier.size(72.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onBack),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = stringResource(R.string.back),
                tint = Color.White,
                modifier = Modifier.size(44.dp),
            )
        }
        Spacer(Modifier.width(8.dp))
        Avatar(chat.name, chat.key, size = 64.dp, fontSize = 30.sp)
        Spacer(Modifier.width(18.dp))
        Column(Modifier.weight(1f)) {
            Text(
                chat.name,
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(stringResource(R.string.chat_subtitle), color = Color.White.copy(alpha = 0.85f), fontSize = 20.sp)
        }
    }
}

@Composable
private fun DayChip(label: String) {
    Box(Modifier.fillMaxWidth().padding(vertical = 6.dp), contentAlignment = Alignment.Center) {
        Text(
            text = label,
            fontSize = 20.sp,
            color = SimColors.Time,
            modifier = Modifier
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.75f))
                .padding(horizontal = 22.dp, vertical = 8.dp),
        )
    }
}

@Composable
private fun MessageBubble(message: Message) {
    val context = LocalContext.current
    val incoming = message.incoming
    Box(
        modifier = Modifier.fillMaxWidth(),
        contentAlignment = if (incoming) Alignment.CenterStart else Alignment.CenterEnd,
    ) {
        Surface(
            color = if (incoming) Color.White else SimColors.Outgoing,
            shape = if (incoming) RoundedCornerShape(6.dp, 22.dp, 22.dp, 22.dp) else RoundedCornerShape(22.dp, 6.dp, 22.dp, 22.dp),
            shadowElevation = 1.dp,
            modifier = Modifier.widthIn(max = 560.dp),
        ) {
            Column(Modifier.padding(start = 22.dp, end = 22.dp, top = 14.dp, bottom = 10.dp)) {
                Text(message.text, fontSize = 32.sp, lineHeight = 40.sp, color = SimColors.Text)
                Text(
                    text = DateFormat.getTimeFormat(context).format(Date(message.ts)),
                    fontSize = 20.sp,
                    color = SimColors.Time,
                    modifier = Modifier.align(Alignment.End).padding(top = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatBottomBar(onSend: (String) -> Unit) {
    var draft by rememberSaveable { mutableStateOf("") }
    val send = {
        val text = draft.trim()
        if (text.isNotEmpty()) {
            onSend(text)
            draft = ""
        }
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(SimColors.BottomBar)
            .windowInsetsPadding(WindowInsets.ime.union(WindowInsets.navigationBars))
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        BasicTextField(
            value = draft,
            onValueChange = { draft = it },
            textStyle = TextStyle(fontSize = 28.sp, color = SimColors.Text),
            cursorBrush = SolidColor(SimColors.DarkGreen),
            singleLine = true,
            modifier = Modifier.weight(1f).height(84.dp).clip(CircleShape).background(Color.White),
            decorationBox = { inner ->
                Box(Modifier.padding(horizontal = 32.dp), contentAlignment = Alignment.CenterStart) {
                    if (draft.isEmpty()) {
                        Text(stringResource(R.string.write_message), fontSize = 28.sp, color = SimColors.Time, maxLines = 1)
                    }
                    inner()
                }
            },
        )
        Spacer(Modifier.width(16.dp))
        Box(
            modifier = Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(SimColors.DarkGreen)
                .clickable(role = Role.Button, onClick = send),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.AutoMirrored.Filled.Send,
                contentDescription = stringResource(R.string.send),
                tint = Color.White,
                modifier = Modifier.size(38.dp),
            )
        }
    }
}
