/*
VIEWMODEL CỦA FORM THÊM/SỬA VIỆC
TaskEditorUiState là ảnh chụp dữ liệu form: title, note, group, date, time, priority, remind.
setTitle/setDate/... nhận thao tác nhập. SavedStateHandle giữ các giá trị khi Android tạo lại màn hình.
save kiểm tra tên, độ dài và hạn chót; gọi add (POST) hoặc update (PATCH) qua TaskDataSource.
saving chặn gửi trùng; saved cho TaskFlow biết đã thành công để quay lại.
Nếu API lỗi, giữ bản nháp và hiện error để người dùng thử lại.
*/
package com.example.baitap_tuan_4_uthtodo

/**
 * ViewModel của form thêm/sửa việc: giữ draft, kiểm tra dữ liệu và chỉ POST
 * (hoặc PATCH khi sửa) sau khi người dùng bấm Lưu. SavedStateHandle giúp khôi
 * phục nội dung đang nhập khi Activity bị tạo lại.
 */

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

internal data class TaskEditorUiState(
    val title: String = "",
    val note: String = "",
    val group: TaskGroup = TaskGroup.STUDY,
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime = LocalTime.of(19, 0),
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val remind: Boolean = true,
    val loading: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val dirty: Boolean = false,
    val error: String? = null,
    val titleError: String? = null,
    val deadlineError: String? = null
) {
    val canSave: Boolean get() = title.isNotBlank() && !loading && !saving && !saved
}

internal class TaskEditorViewModel(
    private val repository: TaskDataSource,
    private val savedState: SavedStateHandle,
    private val taskId: Long? = null
) : ViewModel() {
    private var original: SmartTask? = null
    private val _uiState = MutableStateFlow(TaskEditorUiState(loading = taskId != null))
    val uiState = _uiState.asStateFlow()

    init { load() }

    // Nếu sửa thì tìm việc theo ID. Giá trị đã lưu trong SavedStateHandle được ưu tiên hơn mặc định.
    fun load() {
        // Coroutine thuộc ViewModel nên thao tác đang lưu có thể tiếp tục khi xoay màn hình.
        viewModelScope.launch {
            try {
                if (taskId != null) {
                    _uiState.update { it.copy(loading = true, error = null) }
                    if (repository.tasks.none { it.id == taskId }) repository.refresh()
                    original = repository.tasks.firstOrNull { it.id == taskId }
                        ?: throw java.io.IOException("Không tìm thấy công việc.")
                }
                val now = LocalDateTime.now()
                val initial = original
                val defaultDeadline = if (now.toLocalTime() < LocalTime.of(19, 0)) {
                    now.toLocalDate().atTime(19, 0)
                } else now.plusHours(1).withSecond(0).withNano(0)
                _uiState.value = TaskEditorUiState(
                    title = savedState["title"] ?: initial?.title.orEmpty(),
                    note = savedState["note"] ?: initial?.note.orEmpty(),
                    group = TaskGroup.fromWire(savedState["group"] ?: initial?.group?.wire ?: "study"),
                    date = LocalDate.parse(savedState["date"] ?: (initial?.date ?: defaultDeadline.toLocalDate()).toString()),
                    time = LocalTime.parse(savedState["time"] ?: (initial?.time ?: defaultDeadline.toLocalTime()).toString()),
                    priority = TaskPriority.fromWire(savedState["priority"] ?: initial?.priority?.wire ?: "medium"),
                    remind = savedState["remind"] ?: initial?.remind ?: true,
                    dirty = savedState["dirty"] ?: false,
                    saved = savedState["saved"] ?: false
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(loading = false, error = taskErrorMessage(error)) }
            }
        }
    }

    fun setTitle(value: String) = change("title", value) { it.copy(title = value, titleError = null) }
    fun setNote(value: String) = change("note", value) { it.copy(note = value) }
    fun setGroup(value: TaskGroup) = change("group", value.wire) { it.copy(group = value) }
    fun setPriority(value: TaskPriority) = change("priority", value.wire) { it.copy(priority = value) }
    fun setRemind(value: Boolean) = change("remind", value) { it.copy(remind = value) }
    fun setDate(value: LocalDate) = change("date", value.toString()) { it.copy(date = value, deadlineError = null) }
    fun setTime(value: LocalTime) = change("time", value.toString()) { it.copy(time = value, deadlineError = null) }

    // Mọi ô form đi qua đây: lưu bản nháp và phát UiState mới; copy giữ nguyên các trường còn lại.
    private fun <T> change(key: String, value: T, transform: (TaskEditorUiState) -> TaskEditorUiState) {
        if (_uiState.value.saving || _uiState.value.saved) return
        savedState[key] = value
        savedState["dirty"] = true
        _uiState.update { transform(it).copy(dirty = true, error = null) }
    }

    // Kiểm tra dữ liệu trước HTTP. Tên 1..200 ký tự, ghi chú <=2000, hạn mới phải ở tương lai.
    fun save() {
        val state = _uiState.value
        if (state.loading || state.saving || state.saved) return
        val titleError = when {
            state.title.isBlank() -> "Vui lòng nhập tên công việc."
            state.title.trim().length > 200 -> "Tên công việc tối đa 200 ký tự."
            else -> null
        }
        val deadline = LocalDateTime.of(state.date, state.time)
        val unchangedDeadline = original?.let { it.date == state.date && it.time == state.time } == true
        val deadlineError = if (!unchangedDeadline && !deadline.isAfter(LocalDateTime.now())) {
            "Hãy chọn ngày và giờ trong tương lai."
        } else null
        if (titleError != null || deadlineError != null) {
            _uiState.update { it.copy(titleError = titleError, deadlineError = deadlineError) }
            return
        }
        if (state.note.length > 2000) {
            _uiState.update { it.copy(error = "Ghi chú tối đa 2.000 ký tự.") }
            return
        }
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                val task = SmartTask(
                    taskId ?: 0, state.title.trim(), state.group, state.date, state.time,
                    state.note.trim(), state.priority, state.remind
                )
                if (taskId == null) repository.add(task)
                else repository.update(taskId) { task.copy(done = it.done, steps = it.steps) }
                savedState["saved"] = true
                _uiState.update { it.copy(saving = false, saved = true, dirty = false) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(saving = false, error = taskErrorMessage(error)) }
            }
        }
    }
}
