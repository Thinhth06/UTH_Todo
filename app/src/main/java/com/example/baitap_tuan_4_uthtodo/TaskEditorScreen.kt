/*
VIEW CỦA FORM THÊM/SỬA VIỆC
Chỉ hiển thị TaskEditorUiState và gửi thao tác qua onTitle/onDate/onSave/...
Không tự giữ bản sao dữ liệu công việc: ViewModel là nơi sở hữu dữ liệu form.
DatePickerDialog/TimePickerDialog là thao tác giao diện; kết quả được gửi lại ViewModel.
loading/saving/error điều khiển vòng chờ, khóa nút và thông báo lỗi tại form.
BackHandler và hộp thoại discard xác nhận khi người dùng bỏ bản nháp chưa lưu.
*/
package com.example.baitap_tuan_4_uthtodo

/** View (Compose thuần): vẽ form và phát callback; validation/API nằm trong TaskEditorViewModel. */

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun TaskEditorScreen(
    state: TaskEditorUiState,
    editing: Boolean,
    onTitle: (String) -> Unit,
    onNote: (String) -> Unit,
    onGroup: (TaskGroup) -> Unit,
    onDate: (LocalDate) -> Unit,
    onTime: (LocalTime) -> Unit,
    onRemind: (Boolean) -> Unit,
    onPriority: (TaskPriority) -> Unit,
    onSave: () -> Unit,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    var discard by rememberSaveable { mutableStateOf(false) }
    val requestBack = {
        if (!state.saving) {
            if (state.dirty && !state.saved) discard = true else onBack()
        }
    }
    // Chặn thoát khi đang lưu; hỏi trước khi bỏ nội dung chưa lưu.
    BackHandler { requestBack() }

    Column(Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal = PagePadding)) {
        Row(
            Modifier.fillMaxWidth().padding(top = 22.dp, bottom = 14.dp).heightIn(min = 44.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = requestBack, enabled = !state.saving, contentPadding = PaddingValues(0.dp)) {
                Text("Hủy", color = if (state.saving) TodoMuted else TodoBlue)
            }
            Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                TodoText(if (editing) "Sửa công việc" else "Việc mới", 18, weight = FontWeight.Bold)
            }
            TextButton(onClick = onSave, enabled = state.canSave, contentPadding = PaddingValues(0.dp)) {
                Text("Lưu", color = if (state.canSave) TodoBlue else TodoMuted)
            }
        }
        if (state.loading) {
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { CircularTaskLoading() }
        } else {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (state.error != null) {
                    Column(Modifier.fillMaxWidth().background(Color(0xFFFBE9E5), PanelShape).padding(14.dp)) {
                        TodoText(state.error, 14, TodoRed)
                        if (editing && state.title.isEmpty()) {
                            TextButton(onClick = onRetry) { Text("Tải lại", color = TodoBlue) }
                        }
                    }
                }
                Column(Modifier.fillMaxWidth().clip(PanelShape).background(Color.White)) {
                    EditorTextField("Tên công việc", state.title, onTitle,
                        "Ví dụ: Ôn chương 4 – Giải thuật", !state.saving, true)
                    if (state.titleError != null) ErrorText(state.titleError)
                    HorizontalDivider(color = TodoDivider)
                    EditorTextField("Ghi chú", state.note, onNote,
                        "Thêm ghi chú (không bắt buộc)", !state.saving, false)
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    TodoText("Nhóm", 13, TodoMuted, FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        TaskGroup.entries.forEach { group ->
                            EditorOption(group.label, state.group == group, !state.saving, Modifier.weight(1f)) {
                                onGroup(group)
                            }
                        }
                    }
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        TodoText("Ngày", 13, TodoMuted, FontWeight.Medium, Modifier.weight(1f))
                        TextButton(
                            enabled = !state.saving,
                            onClick = {
                                // Picker trả ngày về ViewModel. Trong Android, tháng của picker bắt đầu từ 0.
                DatePickerDialog(context, { _, year, month, day ->
                                    onDate(LocalDate.of(year, month + 1, day))
                                }, state.date.year, state.date.monthValue - 1, state.date.dayOfMonth).apply {
                                    datePicker.minDate = System.currentTimeMillis()
                                }.show()
                            },
                            contentPadding = PaddingValues(0.dp),
                            modifier = Modifier.height(32.dp).semantics { contentDescription = "Chọn ngày khác" }
                        ) {
                            Text(state.date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy")), color = TodoBlue)
                            Spacer(Modifier.width(4.dp))
                            Icon(Icons.Outlined.DateRange, null, Modifier.size(16.dp), tint = TodoBlue)
                        }
                    }
                    val today = LocalDate.now()
                    // "Tuần này" uses the last day of the current ISO week.
                    val weekDay = today.plusDays((7 - today.dayOfWeek.value).toLong())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Hôm nay" to today, "Ngày mai" to today.plusDays(1), "Tuần này" to weekDay)
                            .forEach { (label, day) ->
                                EditorOption(label, state.date == day, !state.saving, Modifier.weight(1f)) { onDate(day) }
                            }
                    }
                }
                Column(Modifier.fillMaxWidth().clip(PanelShape).background(Color.White)) {
                    Row(
                        Modifier.fillMaxWidth().clickable(enabled = !state.saving) {
                            TimePickerDialog(context, { _, hour, minute -> onTime(LocalTime.of(hour, minute)) },
                                state.time.hour, state.time.minute, true).show()
                        }.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        ClockSymbol(Modifier.size(20.dp))
                        Spacer(Modifier.width(12.dp))
                        TodoText("Giờ", 16, modifier = Modifier.weight(1f))
                        TodoText(state.time.format(TimeFormat), 16,
                            modifier = Modifier.background(TodoDivider, RoundedCornerShape(8.dp))
                                .padding(horizontal = 14.dp, vertical = 7.dp))
                    }
                    HorizontalDivider(color = TodoDivider)
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp).heightIn(min = 64.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Outlined.Notifications, null, Modifier.size(22.dp), tint = TodoMuted)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            TodoText("Nhắc tôi", 16)
                            TodoText(if (state.remind) "Trước 15 phút" else "Đã tắt nhắc nhở", 12, TodoMuted)
                        }
                        Switch(state.remind, onRemind, enabled = !state.saving,
                            colors = SwitchDefaults.colors(checkedTrackColor = Color(0xFF39C862)),
                            modifier = Modifier.semantics { contentDescription = "Nhắc tôi" })
                    }
                    if (state.deadlineError != null) ErrorText(state.deadlineError)
                }
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    TodoText("Mức ưu tiên", 13, TodoMuted, FontWeight.Medium)
                    Row(
                        Modifier.fillMaxWidth().background(TodoDivider, RoundedCornerShape(13.dp)).padding(4.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TaskPriority.entries.forEach { priority ->
                            EditorOption(priority.label, state.priority == priority, !state.saving,
                                Modifier.weight(1f), segmented = true) { onPriority(priority) }
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
            }
        }
        Button(
            onClick = onSave, enabled = state.canSave,
            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 18.dp).heightIn(min = 56.dp),
            shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = TodoBlue)
        ) {
            if (state.saving) {
                CircularProgressIndicator(Modifier.size(19.dp), color = TodoBlue, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(if (state.saving) "Đang lưu..." else if (editing) "Lưu thay đổi" else "Lưu công việc")
        }
    }
    if (discard) {
        AlertDialog(
            onDismissRequest = { discard = false },
            title = { Text("Bỏ thay đổi?") },
            text = { Text("Các nội dung bạn đang nhập chưa được lưu.") },
            confirmButton = { TextButton(onClick = { discard = false; onBack() }) { Text("Bỏ thay đổi", color = TodoRed) } },
            dismissButton = { TextButton(onClick = { discard = false }) { Text("Tiếp tục nhập") } },
            containerColor = Color.White
        )
    }
}

@Composable
private fun EditorTextField(
    label: String, value: String, onChange: (String) -> Unit, placeholder: String, enabled: Boolean, singleLine: Boolean
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        TodoText(label, 12, TodoMuted)
        TaskInput(value, onChange, placeholder,
            Modifier.fillMaxWidth().heightIn(min = if (singleLine) 28.dp else 52.dp)
                .semantics { contentDescription = label }, singleLine, enabled)
    }
}

@Composable
private fun ErrorText(message: String) {
    TodoText(message, 13, TodoRed, modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 12.dp))
}

@Composable
private fun EditorOption(
    label: String, selected: Boolean, enabled: Boolean, modifier: Modifier,
    segmented: Boolean = false, onSelect: () -> Unit
) {
    val shape = RoundedCornerShape(12.dp)
    val fill = when {
        segmented && !selected -> Color.Transparent
        segmented -> Color.White
        selected -> Color(0xFFE7ECFB)
        else -> Color.White
    }
    Box(
        modifier.heightIn(min = if (segmented) 40.dp else 46.dp).clip(shape).background(fill)
            .border(1.dp, if (!segmented && selected) TodoBlue else if (segmented) Color.Transparent else TodoDivider, shape)
            .selectable(selected, enabled = enabled, role = Role.RadioButton, onClick = onSelect).padding(5.dp),
        contentAlignment = Alignment.Center
    ) {
        TodoText(label, 14, if (selected && !segmented) TodoBlue else TodoInk, FontWeight.SemiBold)
    }
}

@Composable
internal fun ClockSymbol(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier) {
        val stroke = androidx.compose.ui.graphics.drawscope.Stroke(1.6.dp.toPx())
        drawCircle(TodoMuted, style = stroke)
        drawLine(TodoMuted, center, androidx.compose.ui.geometry.Offset(center.x, size.height * .24f), 1.6.dp.toPx())
        drawLine(TodoMuted, center, androidx.compose.ui.geometry.Offset(size.width * .72f, size.height * .62f), 1.6.dp.toPx())
    }
}
