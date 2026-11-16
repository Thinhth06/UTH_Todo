/*
BẢN ĐỒ MÀN HÌNH CÔNG VIỆC — nên đọc file này đầu tiên
Vai trò View/navigation của MVVM. File nối ViewModel với các màn Compose.
TaskViewModel dùng chung danh sách. Mỗi form Thêm/Sửa có TaskEditorViewModel theo nav entry.
Route today = Trang chủ; list?group=... = Danh sách; new = Thêm mới;
edit/{id} = Sửa; detail/{id}/{origin} = Chi tiết; notifications = Thông báo.
UI đọc StateFlow bằng collectAsStateWithLifecycle và gửi sự kiện qua callback.
Gọi HTTP nằm trong TaskRepository; kiểm tra form nằm trong TaskEditorViewModel.
*/
package com.example.baitap_tuan_4_uthtodo

/**
 * Navigation graph của ứng dụng. Mỗi route ghép một màn hình với ViewModel
 * đúng phạm vi; route new/edit truyền taskId, còn thao tác dữ liệu đi qua VM.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.*
import androidx.navigation.navArgument
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch

@Composable
internal fun TaskFlow(onSettings: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val account = remember { FirebaseAuth.getInstance().currentUser?.uid ?: "guest" }
    // Factory chỉ tạo ViewModel lần đầu; NavBackStackEntry giữ nó qua recomposition/xoay màn hình.
    val factory = remember(context, account) {
        viewModelFactory { initializer { TaskViewModel(TaskRepository(context, account)) } }
    }
    val model: TaskViewModel = viewModel(key = "tasks_$account", factory = factory)
    // Thu thập StateFlow khi màn hình hoạt động; dữ liệu đổi thì Compose vẽ lại phần liên quan.
    val state by model.uiState.collectAsStateWithLifecycle()
    val tasks = state.tasks
    val controller = rememberNavController()
    val scope = rememberCoroutineScope()
    val snackbar = remember { SnackbarHostState() }
    val permission = rememberTaskNotificationPermission()

    LaunchedEffect(state.error) {
        state.error?.let {
            snackbar.showSnackbar(it, actionLabel = "Thử lại")
                .takeIf { result -> result == SnackbarResult.ActionPerformed }?.let { model.refresh() }
            model.clearError()
        }
    }
    // Đây là tác động tới Android (alarm), được đồng bộ khi dữ liệu hoặc quyền thay đổi.
    LaunchedEffect(account, tasks, state.hasSnapshot, permission.enabled) {
        if (state.hasSnapshot) TaskReminders.sync(context, account, tasks)
    }

    // group=null -> all. popUpTo giữ Trang chủ trong lịch sử, launchSingleTop tránh lặp màn trên cùng.
    fun showList(group: TaskGroup? = null) {
        controller.navigate("list?group=${group?.wire ?: "all"}") {
            popUpTo("today")
            launchSingleTop = true
        }
    }
    // Truyền ID để lấy đúng việc; origin quyết định nhãn quay lại Trang chủ/Danh sách.
    fun showTask(task: SmartTask, origin: String) {
        controller.navigate("detail/${task.id}/$origin") { launchSingleTop = true }
    }
    val actions = TaskBarActions(
        home = { controller.popBackStack("today", false) },
        list = { showList() },
        add = { controller.navigate("new") { launchSingleTop = true } },
        notifications = {
            controller.navigate("notifications") {
                popUpTo("today")
                launchSingleTop = true
            }
        },
        settings = onSettings
    )
    val toggle: (SmartTask) -> Unit = { task ->
        model.update(task.id, { it.copy(done = !it.done) })
    }

    Box(
        Modifier.fillMaxSize().background(TodoBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
        contentAlignment = Alignment.TopCenter
    ) {
        NavHost(controller, startDestination = "today", modifier = Modifier.widthIn(max = 520.dp).fillMaxSize()) {
            composable("today") {
                HomeScreen(model.repository.today, tasks, ::showList, { showTask(it, "home") }, toggle, actions)
            }
            composable(
                "list?group={group}",
                arguments = listOf(navArgument("group") { defaultValue = "all" })
            ) { entry ->
                val group = TaskGroup.entries.firstOrNull { it.wire == entry.arguments?.getString("group") }
                TaskListScreen(tasks, model.repository.today, group, { showTask(it, "list") }, toggle, actions)
            }
            composable(
                "detail/{id}/{origin}",
                arguments = listOf(navArgument("id") { type = NavType.LongType })
            ) { entry ->
                val id = requireNotNull(entry.arguments).getLong("id")
                var loading by remember(id) { mutableStateOf(true) }
                LaunchedEffect(id) {
                    model.loadDetail(id)
                    loading = false
                }
                TaskDetailScreen(
                    task = tasks.firstOrNull { it.id == id },
                    today = model.repository.today,
                    fromList = entry.arguments?.getString("origin") == "list",
                    loading = loading,
                    saving = state.saving,
                    onBack = { controller.popBackStack() },
                    onEdit = { controller.navigate("edit/$id") { launchSingleTop = true } },
                    onUpdate = { change, done -> model.update(id, change, done) },
                    onDelete = {
                        model.delete(id) {
                            if (controller.currentBackStackEntry == entry) controller.popBackStack()
                        }
                    }
                )
            }
            // Form mới và form sửa dùng cùng View, mỗi nav entry có một ViewModel riêng.
            composable("new") { entry ->
                TaskEditorRoute(entry, null, model, controller, onSaved = {
                    scope.launch { snackbar.showSnackbar("Đã thêm công việc.") }
                })
            }
            composable("edit/{id}", arguments = listOf(navArgument("id") { type = NavType.LongType })) { entry ->
                TaskEditorRoute(entry, requireNotNull(entry.arguments).getLong("id"), model, controller, onSaved = {
                    scope.launch { snackbar.showSnackbar("Đã lưu thay đổi.") }
                })
            }
            composable("notifications") { entry ->
                val notificationModel: NotificationsViewModel = viewModel(
                    viewModelStoreOwner = entry,
                    factory = viewModelFactory { initializer { NotificationsViewModel(createSavedStateHandle()) } }
                )
                val notices by notificationModel.notices.collectAsStateWithLifecycle()
                NotificationsScreen(
                    notices = notices,
                    onRead = notificationModel::markRead,
                    onReadAll = notificationModel::markAllRead,
                    onReminderSettings = permission.openIntro,
                    onTest = {
                        if (permission.enabled) {
                            if (!TaskReminders.sendTest(context)) permission.openIntro()
                        } else permission.openIntro()
                    },
                    actions = actions
                )
            }
        }
        if (state.loading) {
            LinearProgressIndicator(color = TodoBlue,
                modifier = Modifier.align(Alignment.TopCenter).fillMaxWidth().height(2.dp))
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(bottom = 74.dp))
    }
    if (permission.showIntro) TaskNotificationPermissionDialog(permission)
}

@Composable
private fun TaskEditorRoute(
    entry: NavBackStackEntry,
    taskId: Long?,
    taskModel: TaskViewModel,
    controller: NavHostController,
    onSaved: () -> Unit
) {
    val model: TaskEditorViewModel = viewModel(
        viewModelStoreOwner = entry,
        factory = viewModelFactory {
            initializer { TaskEditorViewModel(taskModel.repository, createSavedStateHandle(), taskId) }
        }
    )
    val state by model.uiState.collectAsStateWithLifecycle()
    // Thành công mới đóng form; nếu POST/PATCH lỗi, UI giữ form và nội dung đã nhập.
    LaunchedEffect(state.saved) {
        if (state.saved && controller.currentBackStackEntry == entry) {
            controller.popBackStack()
            onSaved()
        }
    }
    TaskEditorScreen(
        state, taskId != null,
        model::setTitle, model::setNote, model::setGroup, model::setDate,
        model::setTime, model::setRemind, model::setPriority,
        model::save, model::load, { controller.popBackStack() }
    )
}
