/*
VIEWMODEL BÀI THỰC HÀNH THÔNG BÁO 10 GIÂY
Tạo 4 TaskNotice mẫu trong StateFlow theo đề bài.
Sau 10 giây, đổi StateFlow thành emptyList để View tự hiện giao diện rỗng.
SavedStateHandle giữ mốc expires_at và các ID đã đọc qua việc tạo lại ViewModel.
markRead/markAllRead chỉ cập nhật trạng thái đã đọc trong danh sách thực hành.
Mở lại route sau khi đã thoát tạo một phiên thực hành mới.
*/
package com.example.baitap_tuan_4_uthtodo

/** ViewModel thông báo: giữ danh sách mẫu, đánh dấu đã đọc và phát trạng thái rỗng sau 10 giây. */

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

internal enum class NoticeKind { REMINDER, OVERDUE, SUCCESS }

internal data class TaskNotice(
    val id: Int, val title: String, val message: String, val time: String,
    val kind: NoticeKind, val unread: Boolean = true
)

/** The exercise deliberately replaces its four sample notifications with an empty list after 10 seconds. */
internal class NotificationsViewModel(private val savedState: SavedStateHandle) : ViewModel() {
    private val readIds = (savedState.get<IntArray>("read_ids") ?: intArrayOf()).toMutableSet()
    private val expiresAt = savedState.get<Long>("expires_at") ?: (System.currentTimeMillis() + 10_000L)
        .also { savedState["expires_at"] = it }
    private val _notices = MutableStateFlow(
        if (System.currentTimeMillis() >= expiresAt) emptyList() else listOf(
            TaskNotice(1, "Sắp đến hạn", "Ôn chương 3 – Cấu trúc dữ liệu lúc 14:00.", "13:45", NoticeKind.REMINDER),
            TaskNotice(2, "Đã quá hạn", "Bài đọc tham khảo môn Mạng máy tính chưa xong.", "10:10", NoticeKind.OVERDUE),
            TaskNotice(3, "Làm tốt lắm!", "Bạn đã xong 2 việc trong sáng nay.", "11:30", NoticeKind.SUCCESS, false),
            TaskNotice(4, "Nhắc việc", "Họp nhóm đồ án trong tuần này.", "Hôm qua", NoticeKind.REMINDER, false)
        ).map { if (it.id in readIds) it.copy(unread = false) else it }
    )
    val notices = _notices.asStateFlow()

    // delay chỉ treo coroutine, không khóa UI. Hết hạn đổi list rỗng để View hiện empty state.
    init {
        viewModelScope.launch {
            delay((expiresAt - System.currentTimeMillis()).coerceAtLeast(0L))
            _notices.value = emptyList()
        }
    }

    fun markRead(id: Int) {
        readIds.add(id)
        savedState["read_ids"] = readIds.toIntArray()
        _notices.update { list -> list.map { if (it.id == id) it.copy(unread = false) else it } }
    }

    fun markAllRead() {
        readIds.addAll(_notices.value.map { it.id })
        savedState["read_ids"] = readIds.toIntArray()
        _notices.update { list -> list.map { it.copy(unread = false) } }
    }
}
