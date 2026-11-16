/*
VIEW THÔNG BÁO CÓ DỮ LIỆU VÀ RỖNG
Danh sách notices nhận từ NotificationsViewModel; bấm hàng/Đánh dấu đã đọc gửi callback.
Nếu notices rỗng, hiện minh họa chuông và nút Thêm việc cần làm.
Cài đặt nhắc việc mở luồng xin quyền; Gửi thử thông báo gọi hệ thống qua TaskFlow.
Thanh dưới tô tab Thông báo để xác định màn đang mở.
*/
package com.example.baitap_tuan_4_uthtodo

/** View thông báo: chỉ hiển thị UiState và gọi callback markRead/addTask/settings. */

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.text.font.FontWeight

@Composable
internal fun NotificationsScreen(
    notices: List<TaskNotice>,
    onRead: (Int) -> Unit,
    onReadAll: () -> Unit,
    onReminderSettings: () -> Unit,
    onTest: () -> Unit,
    actions: TaskBarActions
) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier.fillMaxWidth().padding(start = PagePadding, end = PagePadding, top = 32.dp, bottom = 20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TodoText("Thông báo", 28, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (notices.isNotEmpty()) {
                TextButton(onClick = onReadAll, enabled = notices.any { it.unread },
                    contentPadding = PaddingValues(0.dp)) {
                    TodoText("Đánh dấu đã đọc", 12, if (notices.any { it.unread }) TodoBlue else TodoMuted, FontWeight.SemiBold)
                }
            }
        }
        if (notices.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 30.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(Modifier.size(140.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(140.dp).background(Color(0xFFE8EDFC), CircleShape))
                    Box(Modifier.size(104.dp).background(Color.White, CircleShape))
                    Icon(Icons.Outlined.Notifications, null, Modifier.size(52.dp), tint = TodoBlue)
                    Box(
                        Modifier.align(Alignment.BottomEnd).padding(8.dp).size(42.dp)
                            .background(Color(0xFF4BAB72), RoundedCornerShape(13.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Filled.Check, null, Modifier.size(25.dp), tint = Color.White)
                    }
                }
                Spacer(Modifier.height(25.dp))
                TodoText("Chưa có thông báo nào", 21, weight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                Text("Khi có việc sắp đến hạn, quá hạn hoặc lời nhắc, bạn sẽ thấy chúng ở đây.",
                    color = TodoMuted, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                Spacer(Modifier.height(27.dp))
                Button(onClick = actions.add, shape = RoundedCornerShape(15.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = TodoBlue),
                    modifier = Modifier.heightIn(min = 52.dp)) {
                    Icon(Icons.Filled.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Thêm việc cần làm", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                TextButton(onClick = onReminderSettings) { Text("Cài đặt nhắc việc", color = TodoBlue) }
            }
        } else {
            LazyColumn(
                Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(horizontal = PagePadding, vertical = 10.dp)
            ) {
                items(notices, key = { it.id }) { notice ->
                    NoticeRow(notice) { onRead(notice.id) }
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = PagePadding), horizontalArrangement = Arrangement.End) {
            TextButton(onClick = onTest) { Text("Gửi thử thông báo", color = TodoBlue) }
        }
        TaskBottomBar(false, actions, notificationsSelected = true)
    }
}

@Composable
private fun NoticeRow(notice: TaskNotice, onRead: () -> Unit) {
    val color = when (notice.kind) {
        NoticeKind.REMINDER -> TodoBlue
        NoticeKind.OVERDUE -> TodoRed
        NoticeKind.SUCCESS -> Color(0xFF36795B)
    }
    val background = when (notice.kind) {
        NoticeKind.REMINDER -> Color(0xFFE6ECFC)
        NoticeKind.OVERDUE -> Color(0xFFFBE9E5)
        NoticeKind.SUCCESS -> Color(0xFFE3F3EC)
    }
    Row(
        Modifier.fillMaxWidth().background(if (notice.unread) Color.Transparent else Color.White)
            .clickable(role = Role.Button, onClick = onRead).padding(vertical = 18.dp, horizontal = 12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Box(Modifier.size(42.dp).background(background, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
            when (notice.kind) {
                NoticeKind.REMINDER -> ClockSymbol(Modifier.size(22.dp))
                NoticeKind.SUCCESS -> Icon(Icons.Filled.Check, null, Modifier.size(22.dp), tint = color)
                NoticeKind.OVERDUE -> TodoText("!", 24, color, FontWeight.Bold)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                TodoText(notice.title, 15, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TodoText(notice.time, 11, TodoMuted)
                if (notice.unread) {
                    Spacer(Modifier.width(8.dp))
                    Box(Modifier.size(7.dp).background(TodoBlue, CircleShape))
                }
            }
            TodoText(notice.message, 14, TodoMuted)
        }
    }
    HorizontalDivider(color = TodoDivider)
}
