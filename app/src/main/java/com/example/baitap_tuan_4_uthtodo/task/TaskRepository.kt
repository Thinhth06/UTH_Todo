/*
MODEL VÀ DATA LAYER CỦA MVVM
SmartTask/TaskStep là cấu trúc dữ liệu. TaskDataSource là hợp đồng để ViewModel dùng.
TaskRepository thực hiện hợp đồng bằng HTTP và SharedPreferences (lưu trên thiết bị).
TaskApi dùng HttpURLConnection: GET danh sách/chi tiết, POST tạo, PATCH sửa, DELETE xóa.
readTask/readTasks chuyển JSON -> Kotlin; toJson chuyển Kotlin -> JSON.
API mẫu có thể trả lại dữ liệu cố định. mock_changes giữ thay đổi đã xác nhận trên máy.
ID âm dành cho bản ghi cục bộ khi phản hồi POST là dữ liệu mẫu; sửa/xóa ID âm chỉ chạy cục bộ.
*/
package com.example.baitap_tuan_4_uthtodo

/**
 * Model/data layer: gọi GET/POST/PATCH/DELETE tới mock API và lưu cache cục bộ.
 * ViewModel chỉ gọi TaskDataSource, không biết HttpURLConnection hay JSON.
 * Khi API lỗi, repository giữ dữ liệu cache để UI vẫn dùng được.
 */

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.StateFlow

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.time.LocalDate
import java.time.LocalTime

internal enum class TaskGroup(val label: String, val wire: String) {
    STUDY("Học tập", "study"),
    LIFE("Cuộc sống", "life");

    companion object {
        fun fromWire(value: String) = entries.firstOrNull { it.wire == value } ?: STUDY
    }
}

internal enum class TaskPriority(val label: String, val wire: String) {
    LOW("Thấp", "low"),
    MEDIUM("Vừa", "medium"),
    HIGH("Cao", "high");

    companion object {
        fun fromWire(value: String) = entries.firstOrNull { it.wire == value } ?: MEDIUM
    }
}

internal data class TaskStep(val title: String, val done: Boolean = false)

internal data class SmartTask(
    val id: Long,
    val title: String,
    val group: TaskGroup,
    val date: LocalDate,
    val time: LocalTime,
    val note: String = "",
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val remind: Boolean = true,
    val done: Boolean = false,
    val steps: List<TaskStep> = emptyList()
)

internal val SampleTaskDay = LocalDate.of(2026, 10, 20)

private fun sampleTasks() = listOf(
    SmartTask(4, "Tập thể dục 30 phút", TaskGroup.LIFE, SampleTaskDay, LocalTime.of(6, 30), done = true),
    SmartTask(
        1, "Nộp bài tập Lập trình di động", TaskGroup.STUDY, SampleTaskDay, LocalTime.of(9, 0),
        note = "Nộp file .zip lên hệ thống của trường. Nhớ kèm ảnh chụp màn hình app.",
        priority = TaskPriority.HIGH, done = true,
        steps = listOf(
            TaskStep("Hoàn thiện màn hình đăng nhập", true),
            TaskStep("Chụp ảnh màn hình app", true),
            TaskStep("Nén file và nộp bài")
        )
    ),
    SmartTask(
        2, "Ôn chương 3 – Cấu trúc dữ liệu", TaskGroup.STUDY, SampleTaskDay, LocalTime.of(14, 0),
        note = "Tập trung phần cây nhị phân và bảng băm.",
        steps = listOf(TaskStep("Đọc lại slide bài giảng", true), TaskStep("Làm 10 bài tập cuối chương"))
    ),
    SmartTask(5, "Đi chợ mua đồ cho tuần", TaskGroup.LIFE, SampleTaskDay, LocalTime.of(17, 30)),
    SmartTask(6, "Gọi điện về nhà", TaskGroup.LIFE, SampleTaskDay.plusDays(1), LocalTime.of(21, 0)),
    SmartTask(
        3, "Họp nhóm đồ án", TaskGroup.STUDY, SampleTaskDay.plusDays(2), LocalTime.of(20, 0),
        priority = TaskPriority.HIGH
    )
)

internal interface TaskDataSource {
    val tasks: List<SmartTask>
    val taskUpdates: StateFlow<List<SmartTask>>
    val hasTaskSnapshot: Boolean
    val today: LocalDate
    suspend fun refresh()
    suspend fun loadDetail(id: Long)
    suspend fun update(id: Long, change: (SmartTask) -> SmartTask)
    suspend fun add(task: SmartTask): SmartTask
    suspend fun delete(id: Long)
}

internal class TaskRepository(context: Context, account: String) : TaskDataSource {
    private val token = BuildConfig.MOCK_API_TOKEN
    private val api = token.takeIf { it.isNotBlank() }?.let(::TaskApi)
    private val preferences = context.getSharedPreferences("uth_tasks_$account", Context.MODE_PRIVATE)
    private val demoKey = "demo_tasks"
    private val changesKey = "mock_changes"
    private val cacheKey = "mock_tasks"
    private val changes = readChanges()
    // Mutex đảm bảo hai coroutine không đồng thời sửa cùng danh sách trong repository này.
    private val lock = Mutex()

    private val isDemo = api == null
    override val today: LocalDate get() = LocalDate.now()
    private val cached = readJson(if (isDemo) demoKey else cacheKey)
        ?.let { runCatching { it.readTasks() }.getOrNull() }

    override var hasTaskSnapshot = isDemo || cached != null
        private set

    private val _taskUpdates = MutableStateFlow(cached ?: if (isDemo) sampleTasks() else emptyList())
    override val taskUpdates = _taskUpdates.asStateFlow()
    override var tasks: List<SmartTask>
        get() = _taskUpdates.value
        private set(value) { _taskUpdates.value = value }

    // GET /tasks -> ghép thay đổi cục bộ -> cập nhật StateFlow -> lưu bản cache.
    override suspend fun refresh() = lock.withLock {
        val remote = api ?: return@withLock
        val fetched = remote.list().associateByTo(LinkedHashMap()) { it.id }
        changes.forEach { (id, task) ->
            if (task == null) fetched.remove(id) else fetched[id] = task
        }
        tasks = fetched.values.toList()
        storeCache()
        hasTaskSnapshot = true
    }

    // GET /tasks/{id}. ID âm chỉ tồn tại trên máy nên bỏ qua lời gọi chi tiết.
    override suspend fun loadDetail(id: Long) = lock.withLock {
        val remote = api ?: return@withLock
        if (id < 0) return@withLock
        val fetched = remote.get(id)
        // The teaching endpoint can return a fixed example even when another ID is requested.
        if (fetched.id == id && !changes.containsKey(id)) {
            replace(fetched)
            if (hasTaskSnapshot) storeCache()
        }
    }

    // So JSON trước/sau để tạo PATCH chỉ gồm trường đổi. Thành công mới cập nhật danh sách.
    override suspend fun update(id: Long, change: (SmartTask) -> SmartTask) = lock.withLock {
        val current = tasks.firstOrNull { it.id == id } ?: throw IOException("Không tìm thấy công việc.")
        val updated = change(current)
        val patch = updated.toJson().let { after ->
            val before = current.toJson()
            JSONObject().apply {
                after.keys().forEach { key ->
                    if (after.get(key).toString() != before.get(key).toString()) put(key, after.get(key))
                }
            }
        }
        if (patch.length() == 0) return@withLock
        if (id >= 0) api?.patch(id, patch)
        replace(updated)
        persist(id, updated)
    }

    // POST /tasks gửi thông tin form (không gửi id). Dùng ID server nếu phản hồi khớp việc đã nhập.
    override suspend fun add(task: SmartTask) = lock.withLock {
        val id = if (api == null) {
            (tasks.maxOfOrNull { it.id } ?: 0L) + 1
        } else {
            val returned = api.create(task)
            if (returned.id > 0 && returned.title == task.title && tasks.none { it.id == returned.id }) {
                returned.id
            } else {
                // The teaching POST accepts the request and returns a fixed example.
                minOf(changes.keys.minOrNull() ?: 0L, 0L) - 1
            }
        }
        val created = task.copy(id = id)
        replace(created)
        persist(id, created)
        created
    }

    // DELETE /tasks/{id}; ID âm được xóa cục bộ. null trong changes là dấu đã xóa.
    override suspend fun delete(id: Long) = lock.withLock {
        if (id >= 0) api?.delete(id)
        tasks = tasks.filterNot { it.id == id }
        persist(id, null)
    }

    private fun replace(task: SmartTask) {
        tasks = if (tasks.any { it.id == task.id }) {
            tasks.map { if (it.id == task.id) task else it }
        } else {
            tasks + task
        }
    }

    // Lưu changes và danh sách theo UID/guest để lần GET mẫu sau không ghi đè thay đổi.
    private fun persist(id: Long, task: SmartTask?) {
        if (isDemo) {
            storeCache()
        } else {
            // Keep acknowledged changes visible when the mock GET serves the original fixture.
            changes[id] = task
            val data = JSONArray(changes.map { (key, value) ->
                JSONObject().put("id", key).put("task", value?.toJson() ?: JSONObject.NULL)
            })
            preferences.edit()
                .putString(changesKey, data.toString())
                .putString(cacheKey, JSONArray(tasks.map { it.toJson() }).toString())
                .apply()
        }
    }

    private fun storeCache() {
        val data = JSONArray(tasks.map { it.toJson() })
        preferences.edit().putString(if (isDemo) demoKey else cacheKey, data.toString()).apply()
    }

    private fun readChanges(): MutableMap<Long, SmartTask?> = runCatching {
        val data = readJson(changesKey) ?: JSONArray()
        (0 until data.length()).associateTo(linkedMapOf()) { index ->
            val entry = data.getJSONObject(index)
            entry.getLong("id") to entry.optJSONObject("task")?.readTask()
        }
    }.getOrElse { linkedMapOf() }

    private fun readJson(key: String): JSONArray? =
        preferences.getString(key, null)?.let { runCatching { JSONArray(it) }.getOrNull() }
}

private class TaskApi(private val token: String) {
    private val endpoint = "https://share.tryapps.store/mock/teach/tasks"

    suspend fun list(): List<SmartTask> = JSONArray(request("GET")).readTasks()
    suspend fun get(id: Long): SmartTask = JSONObject(request("GET", id)).readTask()

    suspend fun create(task: SmartTask): SmartTask {
        val body = task.toJson().apply { remove("id") }
        return JSONObject(request("POST", body = body)).readTask()
    }

    suspend fun patch(id: Long, patch: JSONObject) {
        request("PATCH", id, patch)
    }

    suspend fun delete(id: Long) {
        request("DELETE", id)
    }

    // Hàm HTTP dùng chung. IO tránh chặn UI; headers xác thực Bearer và khai báo dữ liệu JSON.
    private suspend fun request(method: String, id: Long? = null, body: JSONObject? = null): String =
        withContext(Dispatchers.IO) {
            val url = if (id == null) endpoint else "$endpoint/$id"
            val connection = URL(url).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.requestMethod = method
                connection.connectTimeout = 8_000
                connection.readTimeout = 8_000
                connection.setRequestProperty("Authorization", "Bearer $token")
                connection.setRequestProperty("Accept", "application/json")
                if (body != null) {
                    connection.doOutput = true
                    connection.setRequestProperty("Content-Type", "application/json; charset=utf-8")
                    connection.outputStream.bufferedWriter(Charsets.UTF_8).use { it.write(body.toString()) }
                }
                // 2xx là thành công. 401/403 là lỗi xác thực; các mã còn lại tạo IOException.
                val status = connection.responseCode
                if (status == 401 || status == 403) {
                    throw IOException("API từ chối mã truy cập. Hãy kiểm tra MOCK_API_TOKEN.")
                }
                if (status !in 200..299) throw IOException("Không thể đồng bộ công việc (HTTP $status).")
                connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            } finally {
                connection.disconnect()
            }
        }
}

private fun JSONArray.readTasks() = List(length()) { getJSONObject(it).readTask() }

// Tên JSON category/subtasks được đổi thành group/steps khi tạo model Kotlin.
private fun JSONObject.readTask(): SmartTask {
    val steps = optJSONArray("subtasks") ?: JSONArray()
    return SmartTask(
        id = getLong("id"),
        title = getString("title"),
        group = TaskGroup.fromWire(optString("category")),
        date = LocalDate.parse(getString("date")),
        time = LocalTime.parse(getString("time")),
        note = optString("note").takeUnless { isNull("note") }.orEmpty(),
        priority = TaskPriority.fromWire(optString("priority")),
        remind = optBoolean("remind"),
        done = optBoolean("done"),
        steps = List(steps.length()) { index ->
            val step = steps.getJSONObject(index)
            TaskStep(step.getString("title"), step.optBoolean("done"))
        }
    )
}

// Đổi model Kotlin sang đúng tên trường server cần khi POST/PATCH.
private fun SmartTask.toJson() = JSONObject()
    .put("id", id)
    .put("title", title)
    .put("note", note)
    .put("category", group.wire)
    .put("date", date.toString())
    .put("time", time.toString())
    .put("priority", priority.wire)
    .put("remind", remind)
    .put("done", done)
    .put("subtasks", JSONArray(steps.map { JSONObject().put("title", it.title).put("done", it.done) }))
