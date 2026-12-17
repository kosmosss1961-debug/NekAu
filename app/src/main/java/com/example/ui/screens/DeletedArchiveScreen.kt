package com.example.ui.screens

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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.SavedMessageEntity
import com.example.ui.theme.LocalNekoAyuColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeletedArchiveScreen(
    deletedMessages: List<SavedMessageEntity>,
    onBack: () -> Unit,
    onOpenChat: (Long) -> Unit,
    onClearArchive: () -> Unit
) {
    val extended = LocalNekoAyuColors.current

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
                    IconButton(onClick = onBack, modifier = Modifier.testTag("archive_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Назад")
                    }
                },
                title = {
                    Column {
                        Text("Архив удалённых", style = MaterialTheme.typography.titleLarge)
                        Text(
                            text = "Локальная защита AyuGram (${deletedMessages.size})",
                            style = MaterialTheme.typography.labelSmall,
                            color = extended.onHeaderContainer.copy(alpha = 0.8f)
                        )
                    }
                },
                actions = {
                    if (deletedMessages.isNotEmpty()) {
                        IconButton(onClick = onClearArchive, modifier = Modifier.testTag("archive_clear_button")) {
                            Icon(Icons.Outlined.DeleteForever, contentDescription = "Очистить архив")
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        if (deletedMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(32.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.DeleteSweep,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text("Удалённых сообщений пока нет", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = "Когда кто-то удалит сообщение в переписке, NekoAyu автоматически сохранит его здесь.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(deletedMessages, key = { it.compositeKey }) { item ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenChat(item.chatId) }
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(item.senderName.ifBlank { "Чат ${item.chatId}" }, style = MaterialTheme.typography.titleSmall)
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = extended.deletedBadgeBg
                                ) {
                                    Text(
                                        text = "Удалено",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = extended.deletedBadgeFg,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(item.textContent, style = MaterialTheme.typography.bodyMedium)
                            Spacer(Modifier.height(6.dp))
                            val deletedStr = item.deletedAtMillis?.let {
                                SimpleDateFormat("dd.MM HH:mm", Locale.getDefault()).format(Date(it))
                            }.orEmpty()
                            Text(
                                text = "Сохранено: $deletedStr",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
