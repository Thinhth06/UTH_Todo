/*
VIEW CHI TIẾT MỘT CÔNG VIỆC
Nhận SmartTask và các callback từ TaskFlow. task null nghĩa là đang tải hoặc không tìm thấy.
Hiển thị hạn chót, nhắc nhở, ghi chú, việc nhỏ và trạng thái hoàn thành.
onUpdate truyền một hàm biến đổi SmartTask; ViewModel/repository thực hiện PATCH.
Sửa/thêm/xóa việc nhỏ cập nhật mảng subtasks của việc chính.
Nút Xóa công việc yêu cầu xác nhận rồi gọi DELETE; nút Sửa mở route edit/{id}.
*/
package com.example.baitap_tuan_4_uthtodo

/** Màn hình chi tiết: hiển thị task và checklist; chỉnh sửa/xóa được ủy quyền cho TaskViewModel. */

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter

@Composable
internal fun TaskDetailScreen(
    task: SmartTask?,
    today: LocalDate,
    fromList: Boolean,
    loading: Boolean,
    saving: Boolean,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onUpdate: ((SmartTask) -> SmartTask, () -> Unit) -> Unit,
    onDelete: () -> Unit
) {
    var newStep by rememberSaveable(task?.id) { mutableStateOf("") }
    var editingStep by rememberSaveable(task?.id) { mutableStateOf<Int?>(null) }
    var editedTitle by rememberSaveable(task?.id) { mutableStateOf("") }
    var confirmDelete by rememberSaveable(task?.id) { mutableStateOf(false) }
    val editIndex = editingStep

    Column(
        Modifier.fillMaxSize().navigationBarsPadding().imePadding().padding(horizontal = PagePadding)
    ) {
        Row(
            Modifier.fillMaxWidth().padding(top = 30.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onBack).heightIn(min = 42.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Filled.KeyboardArrowLeft, null, Modifier.size(18.dp), tint = TodoBlue)
                TodoText(if (fromList) "Danh sách" else "Trang chủ", 16, TodoBlue)
            }
            Spacer(Modifier.weight(1f))
            if (task != null) LinkAction("Sửa", onEdit, enabled = !saving)
        }

        if (task == null) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                if (loading) CircularTaskLoading() else TodoText("Không tìm thấy công việc.", 15, TodoMuted)
            }
            return
        }

        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupBadge(task.group)
                val high = task.priority == TaskPriority.HIGH
                TaskBadge(
                    "Ưu tiên ${task.priority.label.lowercase()}",
                    if (high) Color(0xFFFBE9E5) else TodoDivider,
                    if (high) TodoRed else TodoMuted
                )
            }
            Spacer(Modifier.height(10.dp))
            TodoText(task.title, 28, weight = FontWeight.Bold)
            Spacer(Modifier.height(16.dp))

            Column(Modifier.fillMaxWidth().clip(PanelShape).background(Color.White)) {
                TaskProperty("Hạn chót", task.dueLabel(today), Icons.Outlined.DateRange)
                HorizontalDivider(color = TodoDivider)
                TaskProperty("Nhắc nhở", if (task.remind) "Trước 15 phút" else "Tắt", Icons.Outlined.Notifications)
            }

            Spacer(Modifier.height(16.dp))
            TodoText("Ghi chú", 13, TodoMuted, FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            TodoText(
                task.note.ifBlank { "Chưa có ghi chú." }, 15,
                color = if (task.note.isBlank()) TodoMuted else TodoInk,
                modifier = Modifier.fillMaxWidth().background(Color.White, PanelShape).padding(16.dp)
            )

            Spacer(Modifier.height(16.dp))
            val completed = task.steps.count { it.done }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                TodoText("Việc nhỏ", 13, TodoMuted, FontWeight.SemiBold)
                TodoText("$completed/${task.steps.size}", 13, TodoMuted, FontWeight.SemiBold)
            }
            Spacer(Modifier.height(7.dp))
            BoxWithConstraints(Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(8.dp)).background(TodoDivider)) {
                if (completed > 0) {
                    val fraction = completed.toFloat() / task.steps.size
                    Box(Modifier.width(maxWidth * fraction).fillMaxHeight().background(TodoBlue, RoundedCornerShape(8.dp)))
                }
            }
            Spacer(Modifier.height(12.dp))
            Column(Modifier.fillMaxWidth().clip(PanelShape).background(Color.White)) {
                task.steps.forEachIndexed { index, step ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 54.dp), verticalAlignment = Alignment.CenterVertically) {
                        // Đổi một việc nhỏ -> tạo steps mới -> PATCH trường subtasks qua onUpdate.
                        TaskCheck(step.done, step.title, Modifier.width(54.dp), square = true, enabled = !saving) {
                            onUpdate({ current ->
                                current.copy(steps = current.steps.mapIndexed { i, item ->
                                    if (i == index) item.copy(done = !item.done) else item
                                })
                            }, {})
                        }
                        Text(
                            step.title, Modifier.weight(1f), color = if (step.done) TodoMuted else TodoInk,
                            fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            textDecoration = if (step.done) TextDecoration.LineThrough else null
                        )
                        IconButton(
                            onClick = {
                                editingStep = index
                                editedTitle = step.title
                            },
                            enabled = !saving
                        ) {
                            Icon(Icons.Outlined.Edit, "Sửa ${step.title}", Modifier.size(18.dp), tint = TodoMuted)
                        }
                        IconButton(
                            onClick = {
                                onUpdate({ current ->
                                    current.copy(steps = current.steps.filterIndexed { i, _ -> i != index })
                                }, {})
                            },
                            enabled = !saving
                        ) {
                            Icon(Icons.Outlined.Delete, "Xóa ${step.title}", Modifier.size(18.dp), tint = TodoRed)
                        }
                    }
                    HorizontalDivider(color = TodoDivider)
                }
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 54.dp).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(Icons.Filled.Add, null, Modifier.size(20.dp), tint = TodoBlue)
                    Spacer(Modifier.width(12.dp))
                    TaskInput(newStep, { newStep = it }, "Thêm việc nhỏ", Modifier.weight(1f)
                        .semantics { contentDescription = "Thêm việc nhỏ" }, enabled = !saving)
                    LinkAction("Thêm", {
                        val title = newStep.trim()
                        onUpdate({ it.copy(steps = it.steps + TaskStep(title)) }, { newStep = "" })
                    }, enabled = newStep.isNotBlank() && !saving)
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        Column(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 18.dp)) {
            PrimaryTaskButton(
                if (task.done) "Đánh dấu chưa hoàn thành" else "Đánh dấu hoàn thành",
                !saving
            ) {
                // Trạng thái hoàn thành việc chính độc lập với tiến độ việc nhỏ.
                onUpdate({ it.copy(done = !it.done) }, {})
            }
            Box(Modifier.fillMaxWidth().padding(top = 4.dp), contentAlignment = Alignment.Center) {
                LinkAction("Xóa công việc", { confirmDelete = true }, enabled = !saving, color = TodoRed)
            }
        }
    }

    if (editIndex != null && task != null && editIndex in task.steps.indices) {
        AlertDialog(
            onDismissRequest = { if (!saving) editingStep = null },
            title = { TodoText("Sửa việc nhỏ", 20, weight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = editedTitle, onValueChange = { editedTitle = it }, singleLine = true,
                    label = { Text("Tên việc nhỏ") }, enabled = !saving
                )
            },
            confirmButton = {
                TextButton(
                    enabled = editedTitle.isNotBlank() && !saving,
                    onClick = {
                        val title = editedTitle.trim()
                        onUpdate({ current ->
                            current.copy(steps = current.steps.mapIndexed { i, step ->
                                if (i == editIndex) step.copy(title = title) else step
                            })
                        }, { editingStep = null })
                    }
                ) { Text("Lưu", color = if (editedTitle.isNotBlank() && !saving) TodoBlue else TodoMuted) }
            },
            dismissButton = { TextButton(onClick = { editingStep = null }, enabled = !saving) { Text("Hủy") } },
            containerColor = Color.White
        )
    }

    // Chỉ xác nhận xóa ở đây; TaskFlow/ViewModel thực hiện DELETE và quay lại khi thành công.
    if (confirmDelete && task != null) {
        AlertDialog(
            onDismissRequest = { if (!saving) confirmDelete = false },
            title = { TodoText("Xóa công việc?", 20, weight = FontWeight.Bold) },
            text = { TodoText(task.title, 15) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    onDelete()
                }, enabled = !saving) {
                    Text("Xóa", color = TodoRed)
                }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }, enabled = !saving) { Text("Hủy") } },
            containerColor = Color.White
        )
    }
}

@Composable
private fun TaskProperty(label: String, value: String, icon: ImageVector, onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 52.dp)
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, null, Modifier.size(20.dp), tint = TodoMuted)
        Spacer(Modifier.width(12.dp))
        TodoText(label, 15, TodoMuted, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(8.dp))
        TodoText(value, 15, weight = FontWeight.SemiBold)
    }
}

@Composable
private fun LinkAction(label: String, onClick: () -> Unit, enabled: Boolean = true, color: Color = TodoBlue) {
    Box(
        Modifier.clip(RoundedCornerShape(8.dp)).heightIn(min = 42.dp)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick).padding(horizontal = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        TodoText(label, 15, if (enabled) color else TodoMuted.copy(alpha = .65f), FontWeight.SemiBold)
    }
}

@Composable
private fun PrimaryTaskButton(label: String, enabled: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled, modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp),
        shape = RoundedCornerShape(16.dp), colors = ButtonDefaults.buttonColors(containerColor = TodoBlue)
    ) {
        TodoText(label, 16, if (enabled) Color.White else TodoMuted, FontWeight.SemiBold)
    }
}

@Composable
internal fun CircularTaskLoading() {
    CircularProgressIndicator(color = TodoBlue, modifier = Modifier.size(30.dp))
}
