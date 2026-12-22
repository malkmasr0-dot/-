package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.weight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.model.MarketplaceConversation
import com.example.model.MarketplaceMessage

@Composable
fun MessagesScreen(
    conversationsState: UiState<List<MarketplaceConversation>>,
    messagesState: UiState<List<MarketplaceMessage>>,
    activeConversationId: String?,
    currentUserId: String,
    onOpenConversation: (String) -> Unit,
    onSendMessage: (String) -> Unit
) {
    var draft by remember(activeConversationId) { mutableStateOf("") }
    val conversations = (conversationsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val activeConversation = conversations.firstOrNull { it.id == activeConversationId }

    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFFFF8FC)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("محادثاتي", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = Color(0xFFC51C83))
        when (conversationsState) {
            UiState.Loading -> Text("بنحمّل محادثاتك…")
            is UiState.Error -> Text("تعذر تحميل المحادثات: ${conversationsState.message}")
            is UiState.Success -> if (conversations.isEmpty()) Text("لسه مفيش محادثات. افتح إعلان واضغط راسل البائع.")
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().weight(if (activeConversation == null) 1f else 0.38f),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            items(conversations, key = { it.id }) { conversation ->
                val otherName = if (conversation.buyerId == currentUserId) conversation.sellerName else conversation.buyerName
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenConversation(conversation.id) },
                    colors = CardDefaults.cardColors(
                        containerColor = if (conversation.id == activeConversationId) Color(0xFFF9DDEC) else Color.White
                    ),
                    shape = RoundedCornerShape(13.dp)
                ) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(conversation.listingTitle, fontWeight = FontWeight.Bold)
                        Text(otherName.ifBlank { "مستخدم مستعملك" }, style = MaterialTheme.typography.labelMedium)
                        Text(conversation.lastMessage.ifBlank { "ابدأ المحادثة" }, style = MaterialTheme.typography.bodySmall, color = Color(0xFF806D7B), maxLines = 1)
                    }
                }
            }
        }
        if (activeConversation != null) {
            Spacer(Modifier.height(2.dp))
            Text("المحادثة: ${activeConversation.listingTitle}", fontWeight = FontWeight.Bold)
            LazyColumn(
                modifier = Modifier.fillMaxWidth().weight(0.62f).background(Color.White, RoundedCornerShape(14.dp)).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(messages, key = { it.id }) { message ->
                    val mine = message.senderId == currentUserId
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                        Card(
                            colors = CardDefaults.cardColors(containerColor = if (mine) Color(0xFFF9DDEC) else Color(0xFFF1EAF0)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text(message.text, Modifier.padding(10.dp))
                        }
                    }
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = draft,
                    onValueChange = { if (it.length <= 2000) draft = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("اكتب رسالتك…") },
                    maxLines = 3
                )
                Button(
                    onClick = {
                        val message = draft.trim()
                        if (message.isNotEmpty()) {
                            onSendMessage(message)
                            draft = ""
                        }
                    },
                    enabled = draft.isNotBlank()
                ) { Text("إرسال") }
            }
        } else {
            Text("اختار محادثة من القائمة، أو ابدأ واحدة من تفاصيل أي إعلان.")
        }
    }
}
