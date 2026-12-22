package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.UiState
import com.example.model.MarketplaceNotification

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<MarketplaceNotification>>,
    onOpenNotification: (MarketplaceNotification) -> Unit
) {
    val notifications = (notificationsState as? UiState.Success)?.data.orEmpty()
    Column(
        modifier = Modifier.fillMaxSize().background(Color(0xFFFFF8FC)).padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            "الإشعارات",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = Color(0xFFC51C83)
        )
        when (notificationsState) {
            UiState.Loading -> Text("بنحمّل إشعاراتك…")
            is UiState.Error -> Text("تعذر تحميل الإشعارات: ${notificationsState.message}")
            is UiState.Success -> if (notifications.isEmpty()) Text("مفيش إشعارات لحد دلوقتي.")
        }
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(notifications, key = { it.id }) { notification ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable { onOpenNotification(notification) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (notification.read) Color.White else Color(0xFFFCEAF4)
                    )
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(13.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(notification.title.ifBlank { "إشعار جديد" }, fontWeight = FontWeight.Bold)
                        Text(notification.body, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            if (notification.read) "تمت القراءة" else "جديد • اضغط للفتح",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF8C5576)
                        )
                    }
                }
            }
        }
    }
}
