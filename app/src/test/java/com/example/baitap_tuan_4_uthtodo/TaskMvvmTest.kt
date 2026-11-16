package com.example.baitap_tuan_4_uthtodo

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelStore
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.*
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class TaskMvvmTest {
    private val dispatcher = StandardTestDispatcher()
    private val stores = mutableListOf<ViewModelStore>()

    @Before fun setUp() { Dispatchers.setMain(dispatcher) }
    @After fun tearDown() {
        stores.forEach { it.clear() }
        Dispatchers.resetMain()
    }

    private fun <T : ViewModel> own(model: T): T {
        ViewModelStore().also { it.put("model", model); stores.add(it) }
        return model
    }

    @Test fun doubleSaveSubmitsOnlyOnceAndUsesEnteredValues() = runTest(dispatcher) {
        val repository = FakeTaskDataSource()
        val model = own(TaskEditorViewModel(repository, SavedStateHandle()))
        runCurrent()
        model.setTitle("  Ôn chương 4  ")
        model.setNote(" Ghi chú ")
        model.setDate(LocalDate.now().plusDays(1))
        model.setGroup(TaskGroup.LIFE)
        model.setPriority(TaskPriority.HIGH)
        model.setRemind(false)
        model.save()
        model.save()
        runCurrent()
        assertEquals(1, repository.posts)
        assertTrue(model.uiState.value.saving)
        repository.gate.complete(Unit)
        runCurrent()
        assertTrue(model.uiState.value.saved)
        val task = repository.tasks.single()
        assertEquals("Ôn chương 4", task.title)
        assertEquals("Ghi chú", task.note)
        assertEquals(TaskGroup.LIFE, task.group)
        assertEquals(TaskPriority.HIGH, task.priority)
        assertFalse(task.remind)
    }

    @Test fun failureKeepsDraftAndAllowsRetry() = runTest(dispatcher) {
        val repository = FakeTaskDataSource().apply {
            fail = true
            gate.complete(Unit)
        }
        val model = own(TaskEditorViewModel(repository, SavedStateHandle()))
        runCurrent()
        model.setTitle("Công việc còn giữ lại")
        model.setDate(LocalDate.now().plusDays(1))
        model.save()
        runCurrent()
        assertEquals("Công việc còn giữ lại", model.uiState.value.title)
        assertNotNull(model.uiState.value.error)
        assertFalse(model.uiState.value.saving)
        assertFalse(model.uiState.value.saved)
        repository.fail = false
        model.save()
        runCurrent()
        assertTrue(model.uiState.value.saved)
        assertEquals(2, repository.posts)
    }

    @Test fun invalidInputNeverCallsPost() = runTest(dispatcher) {
        val repository = FakeTaskDataSource()
        val model = own(TaskEditorViewModel(repository, SavedStateHandle()))
        runCurrent()
        model.setTitle("   ")
        model.save()
        assertNotNull(model.uiState.value.titleError)
        model.setTitle("Việc quá hạn")
        model.setDate(LocalDate.now().minusDays(1))
        model.save()
        assertNotNull(model.uiState.value.deadlineError)
        runCurrent()
        assertEquals(0, repository.posts)
    }

    @Test fun savedStateRestoresDraft() = runTest(dispatcher) {
        val saved = SavedStateHandle()
        val repository = FakeTaskDataSource()
        val first = own(TaskEditorViewModel(repository, saved))
        runCurrent()
        first.setTitle("Bản nháp đang nhập")
        first.setDate(LocalDate.now().plusDays(2))
        first.setGroup(TaskGroup.LIFE)
        val restored = own(TaskEditorViewModel(repository, saved))
        runCurrent()
        assertEquals(first.uiState.value.title, restored.uiState.value.title)
        assertEquals(first.uiState.value.date, restored.uiState.value.date)
        assertEquals(TaskGroup.LIFE, restored.uiState.value.group)
        assertTrue(restored.uiState.value.dirty)
    }

    @Test fun notificationsMarkReadThenBecomeEmptyAfterTenSeconds() = runTest(dispatcher) {
        val model = own(NotificationsViewModel(SavedStateHandle()))
        runCurrent()
        assertEquals(4, model.notices.value.size)
        model.markAllRead()
        assertTrue(model.notices.value.none { it.unread })
        advanceTimeBy(9_000)
        runCurrent()
        assertEquals(4, model.notices.value.size)
        advanceTimeBy(1_100)
        runCurrent()
        assertTrue(model.notices.value.isEmpty())
    }

    private class FakeTaskDataSource : TaskDataSource {
        override val taskUpdates = MutableStateFlow<List<SmartTask>>(emptyList())
        override val tasks get() = taskUpdates.value
        override val hasTaskSnapshot = true
        override val today get() = LocalDate.now()
        val gate = CompletableDeferred<Unit>()
        var posts = 0
        var fail = false

        override suspend fun refresh() {}
        override suspend fun loadDetail(id: Long) {}
        override suspend fun update(id: Long, change: (SmartTask) -> SmartTask) {
            taskUpdates.value = tasks.map { if (it.id == id) change(it) else it }
        }
        override suspend fun add(task: SmartTask): SmartTask {
            posts++
            gate.await()
            if (fail) throw IOException("Network unavailable")
            val created = task.copy(id = -posts.toLong())
            taskUpdates.value = tasks + created
            return created
        }
        override suspend fun delete(id: Long) { taskUpdates.value = tasks.filterNot { it.id == id } }
    }
}
