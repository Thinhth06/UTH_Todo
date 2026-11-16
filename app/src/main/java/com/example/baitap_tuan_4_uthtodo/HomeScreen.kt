/*
VIEW TRANG CHỦ, DANH SÁCH VÀ THÀNH PHẦN GIAO DIỆN DÙNG CHUNG
HomeScreen lọc việc theo ngày, đếm số việc xong và vẽ phần trăm tiến độ.
TaskListScreen tìm kiếm/lọc nhóm ngay trong bộ nhớ rồi chia Cần làm/Đã xong.
TaskRow hiển thị một việc: bấm thân hàng mở Chi tiết, bấm checkbox gửi onToggle.
TaskBottomBar dùng TaskBarActions để gửi thao tác tới navigation trong TaskFlow.
TodoText/TaskInput/TaskCheck/TaskBadge dùng chung để thống nhất bố cục và màu.
*/
package com.example.baitap_tuan_4_uthtodo

/** Màn hình trang chủ/danh sách; nhận task từ TaskFlow và chỉ phát sự kiện điều hướng. */

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.List
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.auth.FirebaseAuth
import java.text.Normalizer
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.WeekFields
import java.util.Locale
import kotlin.math.roundToInt

internal val TodoBackground = Color(0xFFF2F2F6)
internal val TodoBlue = Color(0xFF3157E2)
internal val TodoInk = Color(0xFF1D1E20)
internal val TodoMuted = Color(0xFF626367)
internal val TodoDivider = Color(0xFFE9E9ED)
internal val TodoRed = Color(0xFFAC4437)

/** Lấy chữ viết tắt của hai từ cuối tên, ví dụ “Minh Anh” thành “MA”. */
internal fun accountInitials(name: String): String = name.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.takeLast(2).mapNotNull { it.firstOrNull()?.uppercaseChar() }.joinToString("").ifBlank { "U" }
internal val PanelShape = RoundedCornerShape(18.dp)
internal val PagePadding = 20.dp
internal val TimeFormat: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
private val StudyFill = Color(0xFFE6EDFC)
private val StudyInk = Color(0xFF3458A0)
private val LifeFill = Color(0xFFFBECD9)
private val LifeInk = Color(0xFF875627)

@Composable
internal fun HomeScreen(
    today: LocalDate,
    tasks: List<SmartTask>,
    onList: (TaskGroup?) -> Unit,
    onOpen: (SmartTask) -> Unit,
    onToggle: (SmartTask) -> Unit,
    actions: TaskBarActions
) {
    val showSampleDay = tasks.none { it.date == today } && tasks.any { it.date == SampleTaskDay }
    val displayedDay = if (showSampleDay) SampleTaskDay else today
    val dayLabel = "${displayedDay.dayOfMonth}/${displayedDay.monthValue}"
    val todaysTasks = tasks.filter { it.date == displayedDay }
    val done = todaysTasks.count { it.done }
    // Tránh chia 0: số việc xong / tổng số việc của ngày đang hiển thị.
    val progress = if (todaysTasks.isEmpty()) 0f else done.toFloat() / todaysTasks.size

    Column(Modifier.fillMaxSize()) {
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = PagePadding, end = PagePadding, top = 28.dp, bottom = 4.dp)
        ) {
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val signedInUser = FirebaseAuth.getInstance().currentUser
                    val accountName = signedInUser?.displayName?.takeIf { it.isNotBlank() }
                        ?: signedInUser?.email?.substringBefore("@")?.replace('.', ' ')?.replace('_', ' ')
                            ?.split(Regex("\\s+"))?.joinToString(" ") { it.replaceFirstChar(Char::uppercase) }
                        ?: "bạn"
                    Box(Modifier.size(46.dp).background(StudyFill, CircleShape), contentAlignment = Alignment.Center) {
                        TodoText(accountInitials(accountName), 18, StudyInk, FontWeight.Bold)
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        TodoText(today.headerLabel(), 13, TodoMuted)
                        TodoText("Chào $accountName!", 27, weight = FontWeight.Bold)
                    }
                    Box(
                        Modifier.size(42.dp).clip(CircleShape).background(Color.White)
                            .clickable(onClick = actions.notifications)
                            .semantics { contentDescription = "Thông báo" },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Outlined.Notifications, null, Modifier.size(22.dp), tint = TodoInk)
                        if (tasks.any { it.remind && !it.done }) {
                            Box(Modifier.offset(7.dp, (-6).dp).size(7.dp)
                                .background(Color(0xFFEF5350), CircleShape).border(1.dp, Color.White, CircleShape))
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(
                    Modifier.fillMaxWidth().background(TodoBlue, RoundedCornerShape(22.dp)).padding(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        TodoText(if (showSampleDay) "Tiến độ ngày $dayLabel" else "Tiến độ hôm nay", 14, Color.White.copy(alpha = .85f))
                        TodoText("$done/${todaysTasks.size} việc", 28, Color.White, FontWeight.Bold)
                        val message = when {
                            todaysTasks.isEmpty() -> "Hôm nay chưa có việc nào."
                            progress == 1f -> "Bạn đã hoàn thành mọi việc!"
                            progress >= .5f -> "Đã hơn nửa chặng, cố lên!"
                            else -> "Bắt đầu từ việc nhỏ nhất nhé."
                        }
                        TodoText(message, 13, Color.White.copy(alpha = .9f))
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(Modifier.size(72.dp), contentAlignment = Alignment.Center) {
                        Canvas(Modifier.matchParentSize().padding(4.dp)) {
                            val line = Stroke(width = 7.dp.toPx(), cap = StrokeCap.Round)
                            drawArc(Color.White.copy(alpha = .35f), 0f, 360f, false, style = line)
                            if (progress > 0f) drawArc(Color.White, -90f, progress * 360, false, style = line)
                        }
                        TodoText("${(progress * 100).roundToInt()}%", 16, Color.White, FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(20.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TaskGroup.entries.forEach { group ->
                        GroupCard(group, tasks.count { it.group == group && !it.done }, Modifier.weight(1f)) {
                            onList(group)
                        }
                    }
                }
                Spacer(Modifier.height(22.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TodoText(if (showSampleDay) "Việc ngày $dayLabel" else "Việc hôm nay", 21, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TodoText("Xem tất cả", 14, TodoBlue, FontWeight.SemiBold,
                        Modifier.clickable { onList(null) }.padding(vertical = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
                if (todaysTasks.isEmpty()) TodoText("Chưa có công việc hôm nay.", 14, TodoMuted)
            }
            items(todaysTasks, key = { it.id }) { task ->
                TaskRow(task, task.time.format(TimeFormat), showArrow = true, onOpen = { onOpen(task) }) {
                    onToggle(task)
                }
                Spacer(Modifier.height(8.dp))
            }
        }
        TaskBottomBar(false, actions)
    }
}

@Composable
internal fun TaskListScreen(
    tasks: List<SmartTask>,
    today: LocalDate,
    initialGroup: TaskGroup?,
    onOpen: (SmartTask) -> Unit,
    onToggle: (SmartTask) -> Unit,
    actions: TaskBarActions
) {
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable(initialGroup) { mutableStateOf(initialGroup) }
    val term = query.trim().searchKey()
    // Tìm kiếm/lọc trên danh sách đã tải; gõ chữ không tạo GET mới.
    val matching = tasks.filter {
        (group == null || it.group == group) && it.title.searchKey().contains(term)
    }
    val pending = matching.filterNot { it.done }
    val complete = matching.filter { it.done }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.fillMaxWidth().padding(start = PagePadding, end = PagePadding, top = 34.dp)) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TodoText("Danh sách", 29, weight = FontWeight.Bold, modifier = Modifier.weight(1f))
                TodoText("${pending.size} việc chưa xong", 13, TodoMuted)
            }
            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().heightIn(min = 44.dp).background(TodoDivider, RoundedCornerShape(12.dp))
                    .padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Search, null, Modifier.size(19.dp), tint = TodoMuted)
                Spacer(Modifier.width(10.dp))
                TaskInput(query, { query = it }, "Tìm công việc", Modifier.weight(1f)
                    .semantics { contentDescription = "Tìm công việc" })
                if (query.isNotEmpty()) {
                    Icon(Icons.Filled.Clear, "Xóa tìm kiếm", Modifier.size(30.dp)
                        .clickable { query = "" }.padding(6.dp), tint = TodoMuted)
                }
            }
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                (listOf(null) + TaskGroup.entries).forEach { option ->
                    TaskFilter(option?.label ?: "Tất cả", group == option) { group = option }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
        LazyColumn(
            Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(start = PagePadding, end = PagePadding, bottom = 8.dp)
        ) {
            if (matching.isEmpty()) {
                item { TodoText("Không tìm thấy công việc.", 14, TodoMuted, modifier = Modifier.padding(top = 8.dp)) }
            }
            if (pending.isNotEmpty()) {
                item { TaskSectionLabel("CẦN LÀM") }
                items(pending, key = { it.id }) { task ->
                    TaskRow(task, task.dueLabel(today), showUrgency = true, onOpen = { onOpen(task) }) { onToggle(task) }
                    Spacer(Modifier.height(8.dp))
                }
            }
            if (complete.isNotEmpty()) {
                item { TaskSectionLabel("ĐÃ XONG") }
                items(complete, key = { it.id }) { task ->
                    TaskRow(task, null, onOpen = { onOpen(task) }) { onToggle(task) }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
        TaskBottomBar(true, actions)
    }
}

@Composable
private fun TaskFilter(label: String, selected: Boolean, onSelect: () -> Unit) {
    TodoText(label, 14, if (selected) Color.White else TodoInk, FontWeight.SemiBold,
        Modifier.clip(CircleShape).background(if (selected) TodoInk else Color.White)
            .border(1.dp, if (selected) TodoInk else TodoDivider, CircleShape)
            .selectable(selected, role = Role.Tab, onClick = onSelect)
            .padding(horizontal = 15.dp, vertical = 9.dp))
}

@Composable
private fun TaskSectionLabel(label: String) {
    TodoText(label, 12, TodoMuted, FontWeight.Bold, Modifier.padding(top = 5.dp, bottom = 12.dp))
}

@Composable
/** Một hàng công việc. onOpen mở Chi tiết; onToggle chỉ đổi trạng thái checkbox. */
private fun TaskRow(
    task: SmartTask,
    metadata: String?,
    showArrow: Boolean = false,
    showUrgency: Boolean = false,
    onOpen: () -> Unit,
    onToggle: () -> Unit
) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = if (metadata == null) 54.dp else 64.dp)
            .clip(PanelShape).background(Color.White).clickable(onClick = onOpen).padding(end = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TaskCheck(task.done, task.title, Modifier.width(54.dp), onToggle = onToggle)
        Column(Modifier.weight(1f).padding(vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                task.title, color = if (task.done) TodoMuted else TodoInk, fontSize = 15.sp,
                lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textDecoration = if (task.done) TextDecoration.LineThrough else null
            )
            if (metadata != null) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    GroupBadge(task.group)
                    TodoText(metadata, 12, TodoMuted, maxLines = 1)
                }
            }
        }
        if (showArrow) Icon(Icons.Filled.KeyboardArrowRight, null, Modifier.size(19.dp), tint = Color(0xFFB8B9BF))
        if (showUrgency && task.priority == TaskPriority.HIGH) {
            Spacer(Modifier.width(6.dp))
            TaskBadge("Gấp", Color(0xFFFBE9E5), TodoRed)
        }
    }
}

@Composable
private fun GroupCard(group: TaskGroup, remaining: Int, modifier: Modifier, onClick: () -> Unit) {
    val study = group == TaskGroup.STUDY
    Column(modifier.clip(PanelShape).background(Color.White).clickable(onClick = onClick).padding(15.dp)) {
        Box(
            Modifier.size(36.dp).background(if (study) StudyFill else LifeFill, RoundedCornerShape(10.dp)),
            contentAlignment = Alignment.Center
        ) {
            if (study) {
                Canvas(Modifier.size(19.dp)) {
                    val x = size.width
                    val y = size.height
                    val stroke = Stroke(1.6.dp.toPx(), cap = StrokeCap.Round)
                    drawPath(Path().apply {
                        moveTo(x * .06f, y * .35f)
                        lineTo(x * .5f, y * .16f)
                        lineTo(x * .94f, y * .35f)
                        lineTo(x * .5f, y * .54f)
                        close()
                        moveTo(x * .24f, y * .45f)
                        lineTo(x * .24f, y * .68f)
                        quadraticTo(x * .5f, y * .91f, x * .76f, y * .68f)
                        lineTo(x * .76f, y * .45f)
                    }, StudyInk, style = stroke)
                }
            } else {
                Icon(Icons.Outlined.Home, null, Modifier.size(19.dp), tint = LifeInk)
            }
        }
        Spacer(Modifier.height(9.dp))
        TodoText(group.label, 16, weight = FontWeight.Bold)
        Spacer(Modifier.height(5.dp))
        TodoText("$remaining việc còn lại", 13, TodoMuted)
    }
}

@Composable
internal fun GroupBadge(group: TaskGroup) {
    if (group == TaskGroup.STUDY) TaskBadge(group.label, StudyFill, StudyInk)
    else TaskBadge(group.label, LifeFill, LifeInk)
}

@Composable
internal fun TaskBadge(label: String, background: Color, foreground: Color) {
    TodoText(label, 11, foreground, FontWeight.SemiBold,
        Modifier.background(background, RoundedCornerShape(6.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
internal fun TaskCheck(
    checked: Boolean,
    label: String,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    enabled: Boolean = true,
    onToggle: () -> Unit
) {
    val shape = if (square) RoundedCornerShape(6.dp) else CircleShape
    Box(
        modifier.defaultMinSize(minWidth = 44.dp, minHeight = 44.dp)
            .toggleable(checked, enabled = enabled, role = Role.Checkbox, onValueChange = { onToggle() })
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier.size(if (square) 22.dp else 25.dp)
                .background(if (checked) TodoBlue else Color.White, shape)
                .border(1.6.dp, if (checked) TodoBlue else Color(0xFFC9C9CD), shape),
            contentAlignment = Alignment.Center
        ) {
            if (checked) Icon(Icons.Filled.Check, null, Modifier.size(15.dp), tint = Color.White)
        }
    }
}

internal data class TaskBarActions(
    val home: () -> Unit,
    val list: () -> Unit,
    val add: () -> Unit,
    val notifications: () -> Unit,
    val settings: () -> Unit
)

@Composable
internal fun TaskBottomBar(listSelected: Boolean, actions: TaskBarActions, notificationsSelected: Boolean = false) {
    Box(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(top = 13.dp).fillMaxWidth().background(Color.White).navigationBarsPadding()) {
            HorizontalDivider(color = TodoDivider)
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), verticalAlignment = Alignment.CenterVertically) {
                BottomTaskTab("Trang chủ", Icons.Outlined.Home, !listSelected && !notificationsSelected, Modifier.weight(1f), actions.home)
                BottomTaskTab("Danh sách", Icons.AutoMirrored.Outlined.List, listSelected, Modifier.weight(1f), actions.list)
                Spacer(Modifier.weight(1f))
                BottomTaskTab("Thông báo", Icons.Outlined.Notifications, notificationsSelected, Modifier.weight(1f), actions.notifications)
                BottomTaskTab("Cài đặt", null, false, Modifier.weight(1f), actions.settings)
            }
        }
        Box(
            Modifier.align(Alignment.TopCenter).size(56.dp).shadow(6.dp, CircleShape)
                .clip(CircleShape).background(TodoBlue).clickable(onClick = actions.add)
                .semantics { contentDescription = "Thêm công việc" },
            contentAlignment = Alignment.Center
        ) {
            Icon(Icons.Filled.Add, null, Modifier.size(27.dp), tint = Color.White)
        }
    }
}

@Composable
private fun BottomTaskTab(
    label: String, icon: ImageVector?, selected: Boolean, modifier: Modifier, onClick: () -> Unit
) {
    val tint = if (selected) TodoBlue else TodoMuted
    Column(
        modifier.selectable(selected, role = Role.Tab, onClick = onClick).padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(22.dp), tint = tint)
        } else {
            Canvas(Modifier.size(22.dp).padding(3.dp)) {
                val stroke = 1.6.dp.toPx()
                listOf(.2f, .5f, .8f).forEachIndexed { index, position ->
                    val y = size.height * position
                    val center = size.width * (if (index == 1) .3f else .68f)
                    drawLine(tint, Offset(0f, y), Offset(center - stroke, y), stroke, StrokeCap.Round)
                    drawLine(tint, Offset(center + stroke, y), Offset(size.width, y), stroke, StrokeCap.Round)
                    drawCircle(tint, stroke, Offset(center, y), style = Stroke(stroke))
                }
            }
        }
        TodoText(label, 10, tint, if (selected) FontWeight.Bold else FontWeight.Medium, maxLines = 1)
    }
}

@Composable
internal fun TodoText(
    text: String, size: Int, color: Color = TodoInk, weight: FontWeight = FontWeight.Normal,
    modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE
) {
    Text(text, modifier, color = color, fontSize = size.sp, fontWeight = weight,
        lineHeight = (size * 1.2f).sp, maxLines = maxLines, overflow = TextOverflow.Ellipsis)
}

@Composable
internal fun TaskInput(
    value: String, onChange: (String) -> Unit, placeholder: String,
    modifier: Modifier = Modifier, singleLine: Boolean = true, enabled: Boolean = true
) {
    BasicTextField(
        value, onChange, modifier, enabled = enabled, singleLine = singleLine,
        textStyle = TextStyle(color = TodoInk, fontSize = 15.sp, lineHeight = 19.sp),
        cursorBrush = SolidColor(TodoBlue),
        decorationBox = { input ->
            Box {
                if (value.isEmpty()) TodoText(placeholder, 15, TodoMuted)
                input()
            }
        }
    )
}

private val AccentMarks = Regex("\\p{M}+")
// Chuẩn hóa chữ thường và bỏ dấu để 'hoc tap' khớp 'Học tập'.
private fun String.searchKey() = Normalizer.normalize(lowercase(Locale.ROOT), Normalizer.Form.NFD)
    .replace(AccentMarks, "").replace('đ', 'd')

private fun LocalDate.headerLabel(): String {
    val weekdays = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")
    return "${weekdays[dayOfWeek.value - 1]}, $dayOfMonth tháng $monthValue"
}

internal fun SmartTask.dueLabel(today: LocalDate): String {
    val weekStart = today.with(WeekFields.ISO.dayOfWeek(), 1)
    val day = when {
        date == today -> "Hôm nay"
        date == today.plusDays(1) -> "Ngày mai"
        date == today.minusDays(1) -> "Hôm qua"
        date >= today && date < weekStart.plusWeeks(1) -> "Tuần này"
        else -> "${date.dayOfMonth}/${date.monthValue}/${date.year}"
    }
    return "$day, ${time.format(TimeFormat)}"
}
