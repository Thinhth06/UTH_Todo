/*
VIEWMODEL CHO DANH SÁCH CÔNG VIỆC DÙNG CHUNG
Giữ TaskUiState gồm tasks, loading, saving, hasSnapshot và error.
ViewModel nhận sự kiện từ View, gọi TaskDataSource và phát StateFlow mới cho UI.
viewModelScope chạy coroutine theo vòng đời ViewModel, tiếp tục qua xoay màn hình.
TaskFlow chịu trách nhiệm navigation; lớp này xử lý đọc/cập nhật/xóa dữ liệu.
TaskEditorViewModel phụ trách riêng phần dữ liệu nhập và thêm việc.
*/
package com.example.baitap_tuan_4_uthtodo

/**
 * ViewModel cấp màn hình: nhận dữ liệu từ Repository, giữ UiState và điều phối
 * refresh/thêm/sửa/xóa. Compose quan sát StateFlow nên xoay màn hình không làm
 * mất trạng thái và UI không gọi API trực tiếp.
 */

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONException
import java.io.IOException
import java.time.DateTimeException

internal data class TaskUiState(
    val tasks: List<SmartTask> = emptyList(),
    val loading: Boolean = false,
    val saving: Boolean = false,
    val hasSnapshot: Boolean = false,
    val error: String? = null
)

internal fun taskErrorMessage(error: Exception): String = when (error) {
    is IOException -> error.message.orEmpty().takeIf {
        it.startsWith("API ") || it.startsWith("Không ") || it.startsWith("Máy chủ ")
    } ?: "Không kết nối được API. Hãy kiểm tra mạng và thử lại."
    is JSONException -> "Dữ liệu trả về từ API không hợp lệ."
    is DateTimeException -> "Ngày hoặc giờ từ API không hợp lệ."
    else -> "Chưa lưu được thay đổi. Vui lòng thử lại."
}

internal class TaskViewModel(internal val repository: TaskDataSource) : ViewModel() {
    private val _uiState = MutableStateFlow(
        TaskUiState(tasks = repository.tasks, hasSnapshot = repository.hasTaskSnapshot)
    )
    val uiState = _uiState.asStateFlow()

    // Quan sát dữ liệu từ Model rồi sắp xếp ngày -> giờ -> id; tải API ở lần tạo ViewModel đầu.
    init {
        viewModelScope.launch {
            repository.taskUpdates.collect { tasks ->
                _uiState.update { it.copy(tasks = tasks.sortedWith(compareBy({ it.date }, { it.time }, { it.id }))) }
            }
        }
        refresh()
    }

    fun refresh() {
        if (_uiState.value.loading) return
        _uiState.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            try {
                repository.refresh()
                _uiState.update { it.copy(hasSnapshot = repository.hasTaskSnapshot) }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = taskErrorMessage(error)) }
            } finally {
                _uiState.update { it.copy(loading = false) }
            }
        }
    }

    suspend fun loadDetail(id: Long) {
        try {
            if (repository.tasks.isEmpty()) repository.refresh()
            repository.loadDetail(id)
            _uiState.update { it.copy(hasSnapshot = repository.hasTaskSnapshot) }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            _uiState.update { it.copy(error = taskErrorMessage(error)) }
        }
    }

    fun update(id: Long, change: (SmartTask) -> SmartTask, onSuccess: () -> Unit = {}) =
        save({ repository.update(id, change) }, onSuccess)

    fun delete(id: Long, onSuccess: () -> Unit) = save({ repository.delete(id) }, onSuccess)

    // saving chặn thao tác lưu trùng; finally mở khóa cả khi lỗi. onSuccess dành cho navigation.
    private fun save(action: suspend () -> Unit, onSuccess: () -> Unit) {
        if (_uiState.value.saving) return
        _uiState.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            try {
                action()
                onSuccess()
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: Exception) {
                _uiState.update { it.copy(error = taskErrorMessage(error)) }
            } finally {
                _uiState.update { it.copy(saving = false) }
            }
        }
    }

    fun clearError() { _uiState.update { it.copy(error = null) } }
}
