package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.MarkChatRead
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Translate
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.R
import com.example.data.preferences.NekoAyuSettings
import com.example.data.telegram.ChatMessage
import com.example.data.telegram.ChatSummary
import com.example.data.telegram.SpanKind
import com.example.ui.components.NekoAvatar
import com.example.ui.theme.LocalNekoAyuColors
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val QuickReactions = listOf("❤️", "👍", "🔥", "😂", "😮", "😢", "👏")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    chat: ChatSummary?,
    chatId: Long,
    messages: List<ChatMessage>,
    settings: NekoAyuSettings,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onLoadOlder: (Long, Long) -> Unit,
    onSendText: (Long, String, Long?) -> Unit,
    onSendPhoto: (Long, Uri, String, Long?) -> Unit,
    onTyping: (Long) -> Unit,
    onMarkRead: (Long, LongArray, Boolean) -> Unit,
    onToggleReaction: (Long, Long, String, Boolean) -> Unit,
    onTranslateMessage: (Long, Long) -> Unit,
    onDeleteMessage: (Long, Long, Boolean) -> Unit
) {
    val extended = LocalNekoAyuColors.current
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageForMenu by remember { mutableStateOf<ChatMessage?>(null) }
    var historyMessage by remember { mutableStateOf<ChatMessage?>(null) }
    val revealedSpoilers = remember { mutableStateMapOf<Long, Boolean>() }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendPhoto(chatId, uri, inputText, replyingTo?.id)
            inputText = ""
            replyingTo = null
        }
    }

    LaunchedEffect(chatId) {
        onOpenChat(chatId)
    }

    LaunchedEffect(chatId, messages.firstOrNull()?.id) {
        val newestId = messages.firstOrNull()?.id
        if (newestId != null && !(settings.ghostModeEnabled && settings.ghostDontSendRead)) {
            onMarkRead(chatId, longArrayOf(newestId), false)
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.navigationBars,
        topBar = {
            TopAppBar(
                modifier = Modifier
                    .background(extended.headerContainer)
                    .statusBarsPadding(),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = extended.headerContainer,
                    titleContentColor = extended.onHeaderContainer,
                    navigationIconContentColor = extended.onHeaderContainer,
                    actionIconContentColor = extended.onHeaderContainer
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                        }
                    }
                },
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        NekoAvatar(
                            title = chat?.title ?: "Чат",
                            avatarPath = chat?.avatarPath,
                            size = 40.dp,
                            isOnline = chat?.isOnline == true
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chat?.title ?: "Чат #$chatId",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when {
                                    settings.ghostModeEnabled && settings.ghostDontSendRead -> "Призрак: чтение скрыто"
                                    chat?.isOnline == true -> "в сети"
                                    else -> "${messages.size} сообщений"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (settings.ghostModeEnabled) {
                                    extended.ghostActive
                                } else {
                                    extended.onHeaderContainer.copy(alpha = 0.78f)
                                }
                            )
                        }
                    }
                },
                actions = {
                    if (settings.ghostModeEnabled && settings.ghostDontSendRead && (chat?.unreadCount ?: 0) > 0) {
                        IconButton(
                            onClick = {
                                val newest = messages.firstOrNull()?.id ?: return@IconButton
                                onMarkRead(chatId, longArrayOf(newest), true)
                                Toast.makeText(context, "Чат отмечен прочитанным", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier.testTag("force_mark_read_button")
                        ) {
                            Icon(Icons.Outlined.MarkChatRead, contentDescription = "Отметить прочитанным")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
        ) {
            if (settings.showChatWallpaper) {
                Image(
                    painter = painterResource(id = R.drawable.img_chat_wallpaper_1797496400082),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(if (extended.isDark) 0.55f else 0.12f)
                )
            }

            Column(modifier = Modifier.fillMaxSize()) {
                if (settings.ghostModeEnabled && settings.ghostDontSendRead) {
                    Surface(
                        color = extended.ghostActive.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.VisibilityOff,
                                contentDescription = null,
                                tint = extended.ghostActive,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (settings.ghostReadOnReply) {
                                    "Режим призрака: прочтение только при ответе"
                                } else {
                                    "Режим призрака: галочки прочтения отключены"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                LazyColumn(
                    reverseLayout = true,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag("messages_lazy_list")
                ) {
                    items(
                        items = messages,
                        key = { it.id },
                        contentType = { if (it.isOutgoing) "outgoing" else "incoming" }
                    ) { message ->
                        val replyTarget = remember(message.replyToMessageId, messages) {
                            message.replyToMessageId?.let { id -> messages.firstOrNull { it.id == id } }
                        }
                        MessageBubbleItem(
                            message = message,
                            replyTarget = replyTarget,
                            settings = settings,
                            isSpoilerRevealed = revealedSpoilers[message.id] == true,
                            onRevealSpoiler = { revealedSpoilers[message.id] = !(revealedSpoilers[message.id] ?: false) },
                            onDoubleTap = {
                                val chosen = message.reactions.any { it.emoji == settings.doubleTapReaction && it.isChosen }
                                onToggleReaction(chatId, message.id, settings.doubleTapReaction, chosen)
                            },
                            onLongPress = { selectedMessageForMenu = message },
                            onSwipeReply = { replyingTo = message },
                            onOpenEditHistory = { historyMessage = message },
                            onReactionClick = { emoji, chosen ->
                                onToggleReaction(chatId, message.id, emoji, chosen)
                            }
                        )
                    }

                    if (messages.size >= 30) {
                        item(key = "load_more") {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                TextButton(
                                    onClick = {
                                        messages.lastOrNull()?.let { oldest ->
                                            onLoadOlder(chatId, oldest.id)
                                        }
                                    }
                                ) {
                                    Text("Загрузить ранние сообщения")
                                }
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = replyingTo != null) {
                    replyingTo?.let { reply ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Reply,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Spacer(Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Ответ ${reply.senderName}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = reply.text,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { replyingTo = null }) {
                                    Icon(Icons.Outlined.Close, contentDescription = "Отменить ответ")
                                }
                            }
                        }
                    }
                }

                MessageComposerBar(
                    text = inputText,
                    onTextChange = {
                        inputText = it
                        if (it.isNotEmpty()) onTyping(chatId)
                    },
                    onAttachPhoto = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onSend = {
                        onSendText(chatId, inputText, replyingTo?.id)
                        inputText = ""
                        replyingTo = null
                    }
                )
            }
        }
    }

    selectedMessageForMenu?.let { msg ->
        MessageActionBottomSheet(
            message = msg,
            canBypassCopy = settings.bypassForwardRestriction || msg.canForward,
            onDismiss = { selectedMessageForMenu = null },
            onReaction = { emoji ->
                val chosen = msg.reactions.any { it.emoji == emoji && it.isChosen }
                onToggleReaction(chatId, msg.id, emoji, chosen)
                selectedMessageForMenu = null
            },
            onReply = {
                replyingTo = msg
                selectedMessageForMenu = null
            },
            onCopy = {
                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("NekoAyu", msg.text))
                Toast.makeText(context, "Текст скопирован", Toast.LENGTH_SHORT).show()
                selectedMessageForMenu = null
            },
            onTranslate = {
                onTranslateMessage(chatId, msg.id)
                selectedMessageForMenu = null
            },
            onViewEdits = {
                selectedMessageForMenu = null
                historyMessage = msg
            },
            onDelete = {
                onDeleteMessage(chatId, msg.id, false)
                selectedMessageForMenu = null
            }
        )
    }

    historyMessage?.let { msg ->
        ModalBottomSheet(onDismissRequest = { historyMessage = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Outlined.History, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Text("История изменений (AyuGram)", style = MaterialTheme.typography.titleMedium)
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(12.dp)) {
                        Text("Текущая версия", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                        Spacer(Modifier.height(4.dp))
                        Text(msg.text, style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (msg.editHistory.isEmpty()) {
                    Text(
                        text = "Предыдущие версии появятся здесь после редактирования сообщения.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    msg.editHistory.forEach { snap ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(Modifier.padding(12.dp)) {
                                Text(
                                    text = formatFullTimestamp(snap.editedAtMillis),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(snap.previousText, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun MessageBubbleItem(
    message: ChatMessage,
    replyTarget: ChatMessage?,
    settings: NekoAyuSettings,
    isSpoilerRevealed: Boolean,
    onRevealSpoiler: () -> Unit,
    onDoubleTap: () -> Unit,
    onLongPress: () -> Unit,
    onSwipeReply: () -> Unit,
    onOpenEditHistory: () -> Unit,
    onReactionClick: (String, Boolean) -> Unit
) {
    val extended = LocalNekoAyuColors.current
    var dragOffset by remember { mutableFloatStateOf(0f) }
    var voiceSpeed by remember { mutableStateOf("1x") }
    val context = LocalContext.current

    val bubbleColor = if (message.isOutgoing) extended.outgoingBubble else extended.incomingBubble
    val textColor = if (message.isOutgoing) extended.onOutgoingBubble else extended.onIncomingBubble
    val radius = settings.bubbleRadiusDp.dp
    val shape = if (message.isOutgoing) {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = radius, bottomEnd = 4.dp)
    } else {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomEnd = radius, bottomStart = 4.dp)
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .offset { IntOffset(dragOffset.roundToInt(), 0) }
            .pointerInput(message.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        if (dragOffset < -56f) onSwipeReply()
                        dragOffset = 0f
                    },
                    onDragCancel = { dragOffset = 0f },
                    onHorizontalDrag = { _, dragAmount ->
                        val next = (dragOffset + dragAmount).coerceIn(-80f, 0f)
                        dragOffset = next
                    }
                )
            },
        horizontalArrangement = if (message.isOutgoing) Arrangement.End else Arrangement.Start
    ) {
        Surface(
            shape = shape,
            color = bubbleColor,
            tonalElevation = if (message.isOutgoing) 0.dp else 1.dp,
            modifier = Modifier
                .widthIn(max = 310.dp)
                .then(
                    if (message.isDeletedLocally) {
                        Modifier.border(1.dp, extended.deletedBadgeFg.copy(alpha = 0.65f), shape)
                    } else Modifier
                )
                .clip(shape)
                .combinedClickable(
                    onClick = {
                        if (message.spans.any { it.kind == SpanKind.SPOILER }) {
                            onRevealSpoiler()
                        }
                    },
                    onDoubleClick = onDoubleTap,
                    onLongClick = onLongPress
                )
                .testTag("message_bubble_${message.id}")
        ) {
            Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                if (!message.isOutgoing && message.senderName.isNotBlank()) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (message.isDeletedLocally) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = extended.deletedBadgeBg,
                        modifier = Modifier.padding(bottom = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteSweep,
                                contentDescription = null,
                                tint = extended.deletedBadgeFg,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Удалено (сохранено AyuGram)",
                                style = MaterialTheme.typography.labelSmall,
                                color = extended.deletedBadgeFg
                            )
                        }
                    }
                }

                if (replyTarget != null) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)) {
                            Text(
                                text = replyTarget.senderName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Text(
                                text = replyTarget.text,
                                style = MaterialTheme.typography.bodySmall,
                                color = textColor.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (!message.mediaPath.isNullOrBlank()) {
                    val imgReq = remember(message.mediaPath) {
                        ImageRequest.Builder(context)
                            .data(File(message.mediaPath))
                            .crossfade(true)
                            .build()
                    }
                    AsyncImage(
                        model = imgReq,
                        contentDescription = "Вложение",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(180.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Spacer(Modifier.height(6.dp))
                }

                if (message.mediaType == "VOICE") {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp)
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(36.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.PlayArrow,
                                contentDescription = "Воспроизвести голосовое",
                                tint = Color.White,
                                modifier = Modifier.padding(7.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Голосовое • ${message.voiceDurationSec}с",
                                style = MaterialTheme.typography.labelMedium,
                                color = textColor
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    voiceSpeed = when (voiceSpeed) {
                                        "1x" -> "1.5x"
                                        "1.5x" -> "2x"
                                        else -> "1x"
                                    }
                                }
                        ) {
                            Text(
                                text = voiceSpeed,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }

                val annotated = remember(message.text, message.spans, isSpoilerRevealed) {
                    buildAnnotatedString {
                        append(message.text)
                        message.spans.forEach { span ->
                            val s = span.start.coerceIn(0, message.text.length)
                            val e = span.end.coerceIn(s, message.text.length)
                            if (s < e) {
                                when (span.kind) {
                                    SpanKind.BOLD -> addStyle(SpanStyle(fontWeight = FontWeight.Bold), s, e)
                                    SpanKind.ITALIC -> addStyle(SpanStyle(fontStyle = FontStyle.Italic), s, e)
                                    SpanKind.CODE -> addStyle(
                                        SpanStyle(
                                            fontFamily = FontFamily.Monospace,
                                            background = Color.Black.copy(alpha = 0.16f)
                                        ),
                                        s,
                                        e
                                    )
                                    SpanKind.SPOILER -> if (!isSpoilerRevealed) {
                                        addStyle(
                                            SpanStyle(
                                                color = Color.Transparent,
                                                background = Color.Gray.copy(alpha = 0.55f)
                                            ),
                                            s,
                                            e
                                        )
                                    }
                                    SpanKind.URL -> addStyle(
                                        SpanStyle(color = Color(0xFF4CA6FF)),
                                        s,
                                        e
                                    )
                                }
                            }
                        }
                    }
                }

                Text(
                    text = annotated,
                    color = textColor,
                    fontSize = settings.fontSizeSp.sp,
                    lineHeight = (settings.fontSizeSp + 5).sp
                )

                if (message.isTranslating) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Перевод...",
                            style = MaterialTheme.typography.labelSmall,
                            color = textColor.copy(alpha = 0.7f)
                        )
                    }
                } else if (!message.translatedText.isNullOrBlank()) {
                    Spacer(Modifier.height(6.dp))
                    HorizontalDivider(color = textColor.copy(alpha = 0.15f))
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = message.translatedText,
                        color = textColor.copy(alpha = 0.92f),
                        fontSize = (settings.fontSizeSp - 1).sp
                    )
                }

                if (message.reactions.isNotEmpty()) {
                    Spacer(Modifier.height(6.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        message.reactions.forEach { reaction ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (reaction.isChosen) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surface.copy(alpha = 0.45f)
                                },
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onReactionClick(reaction.emoji, reaction.isChosen) }
                            ) {
                                Text(
                                    text = "${reaction.emoji} ${reaction.count}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (reaction.isChosen) Color.White else textColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (message.editCount > 0 || message.editHistory.isNotEmpty()) {
                        Text(
                            text = "изм.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable(onClick = onOpenEditHistory)
                                .padding(horizontal = 3.dp)
                        )
                    }
                    Text(
                        text = formatMsgTime(message.timestampSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = textColor.copy(alpha = 0.65f)
                    )
                    if (message.isOutgoing) {
                        Icon(
                            imageVector = if (message.isRead) Icons.Filled.DoneAll else Icons.Filled.Check,
                            contentDescription = null,
                            tint = if (message.isRead) MaterialTheme.colorScheme.primary else textColor.copy(alpha = 0.65f),
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageComposerBar(
    text: String,
    onTextChange: (String) -> Unit,
    onAttachPhoto: () -> Unit,
    onSend: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onAttachPhoto,
                modifier = Modifier.testTag("attach_photo_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = "Прикрепить фото",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                if (text.isEmpty()) {
                    Text(
                        text = "Сообщение...",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                BasicTextField(
                    value = text,
                    onValueChange = onTextChange,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(
                        color = MaterialTheme.colorScheme.onSurface
                    ),
                    cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                    maxLines = 5,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("message_composer_input")
                )
            }

            IconButton(
                onClick = onSend,
                enabled = text.isNotBlank(),
                modifier = Modifier.testTag("send_message_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.Send,
                    contentDescription = "Отправить",
                    tint = if (text.isNotBlank()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MessageActionBottomSheet(
    message: ChatMessage,
    canBypassCopy: Boolean,
    onDismiss: () -> Unit,
    onReaction: (String) -> Unit,
    onReply: () -> Unit,
    onCopy: () -> Unit,
    onTranslate: () -> Unit,
    onViewEdits: () -> Unit,
    onDelete: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                QuickReactions.forEach { emoji ->
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .clickable { onReaction(emoji) }
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(text = emoji, fontSize = 20.sp)
                        }
                    }
                }
            }

            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))

            SheetActionItem(Icons.AutoMirrored.Filled.Reply, "Ответить", onReply)
            if (canBypassCopy) {
                SheetActionItem(Icons.Outlined.ContentCopy, "Копировать текст", onCopy)
            }
            SheetActionItem(Icons.Outlined.Translate, "Перевести сообщение (Nekogram)", onTranslate)
            if (message.editCount > 0 || message.editHistory.isNotEmpty()) {
                SheetActionItem(Icons.Outlined.History, "История изменений (AyuGram)", onViewEdits)
            }
            SheetActionItem(Icons.Outlined.Delete, "Удалить сообщение", onDelete)
            Spacer(Modifier.height(8.dp))
        }
    }
}

@Composable
private fun SheetActionItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyLarge)
    }
}

private fun formatMsgTime(epochSec: Int): String {
    if (epochSec <= 0) return ""
    return SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(epochSec * 1000L))
}

private fun formatFullTimestamp(millis: Long): String {
    return SimpleDateFormat("dd.MM.yyyy HH:mm:ss", Locale.getDefault()).format(Date(millis))
}
