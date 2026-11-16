/*
LỊCH NHẮC VIỆC VÀ THÔNG BÁO TRÊN THIẾT BỊ
sync nhận danh sách mới và đặt lịch cho việc chưa xong, bật remind, còn hạn.
AlarmManager đặt mốc trước hạn 15 phút. Android có thể giao alarm muộn theo chế độ pin.
PendingIntent chứa tài khoản và ID để phân biệt lịch từng việc.
TaskReminderReceiver nhận alarm, khởi động máy, cập nhật app hoặc đổi giờ/múi giờ.
deliver kiểm tra tài khoản/hạn/trạng thái đã gửi rồi dựng NotificationCompat.
Thông báo hệ thống này khác danh sách mẫu 10 giây ở NotificationsViewModel.
*/
package com.example.baitap_tuan_4_uthtodo

/** Lập/cập nhật/cancel thông báo nhắc việc bằng AlarmManager và NotificationManager. */

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.google.firebase.auth.FirebaseAuth
import org.json.JSONArray
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

private const val ReminderAction = "com.example.baitap_tuan_4_uthtodo.TASK_REMINDER"
private const val ReminderChannel = "task_reminders"
private const val ReminderMinutes = 15L

private data class ScheduledReminder(
    val id: Long,
    val title: String,
    val deadline: LocalDateTime,
    val delivered: Boolean = false
) {
    val deadlineInstant: Instant get() = deadline.atZone(ZoneId.systemDefault()).toInstant()
}

internal object TaskReminders {
    fun isEnabled(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return false

        val manager = context.getSystemService(NotificationManager::class.java)
        return NotificationManagerCompat.from(context).areNotificationsEnabled() &&
            manager.getNotificationChannel(ReminderChannel)?.importance != NotificationManager.IMPORTANCE_NONE
    }

    fun createChannel(context: Context) {
        val channel = NotificationChannel(
            ReminderChannel, "Nhắc việc", NotificationManager.IMPORTANCE_HIGH
        ).apply { description = "Thông báo công việc sắp đến hạn trong UTH Todo" }
        context.getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
    }

    // Việc đã xong/tắt nhắc/bị xóa/đổi hạn phải hủy alarm cũ trước khi đặt lịch mới.
    fun sync(context: Context, account: String, tasks: List<SmartTask>) {
        val preferences = preferences(context)
        val previousAccount = preferences.getString("account", null)
        val previous = read(context)
        val now = Instant.now()
        val next = tasks.asSequence().filter { it.remind && !it.done }.map { task ->
            val deadline = LocalDateTime.of(task.date, task.time)
            val delivered = previousAccount == account && previous[task.id]?.let {
                it.deadline == deadline && it.delivered
            } == true
            ScheduledReminder(task.id, task.title, deadline, delivered)
        }.filter { it.deadlineInstant.isAfter(now) }.associateBy { it.id }

        previous.forEach { (id, reminder) ->
            val updated = next[id]
            if (previousAccount != account || updated == null || reminder.deadline != updated.deadline) {
                if (previousAccount != null) cancel(context, previousAccount, id)
            }
        }
        write(context, account, next.values)
        schedule(context, account, next.values, now)
    }

    fun restore(context: Context) {
        val account = preferences(context).getString("account", null) ?: return
        val reminders = read(context).values
        val now = Instant.now()
        reminders.filter { !it.deadlineInstant.isAfter(now) }.forEach { cancel(context, account, it.id) }
        schedule(context, account, reminders, now)
    }

    fun deliver(context: Context, account: String, id: Long) {
        if (account != preferences(context).getString("account", null)) return
        if (account != (FirebaseAuth.getInstance().currentUser?.uid ?: "guest")) return

        val reminders = read(context)
        val reminder = reminders[id] ?: return
        val now = Instant.now()
        if (reminder.delivered || !reminder.deadlineInstant.isAfter(now)) return
        if (reminder.deadlineInstant.minusSeconds(ReminderMinutes * 60).isAfter(now)) {
            schedule(context, account, listOf(reminder), now)
            return
        }

        val message = "Hạn chót lúc ${reminder.deadline.toLocalTime().format(TimeFormat)}"
        if (post(context, notificationTag(account, id), reminder.title, message)) {
            val delivered = reminders.values.map { if (it.id == id) it.copy(delivered = true) else it }
            write(context, account, delivered)
        }
    }

    fun sendTest(context: Context): Boolean =
        post(context, "uth_reminder_test", "Thông báo thử", "UTH Todo đã bật thông báo nhắc việc.")

    private fun schedule(
        context: Context, account: String, reminders: Collection<ScheduledReminder>, now: Instant
    ) {
        val alarms = context.getSystemService(AlarmManager::class.java)
        val enabled = isEnabled(context)
        reminders.forEach { reminder ->
            val pending = alarmIntent(context, account, reminder.id)
            if (!enabled || reminder.delivered || !reminder.deadlineInstant.isAfter(now)) {
                alarms.cancel(pending)
                pending.cancel()
            } else {
                val trigger = maxOf(
                    reminder.deadlineInstant.minusSeconds(ReminderMinutes * 60).toEpochMilli(),
                    now.toEpochMilli() + 500
                )
                alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pending)
            }
        }
    }

    private fun cancel(context: Context, account: String, id: Long) {
        val pending = alarmIntent(context, account, id)
        context.getSystemService(AlarmManager::class.java).cancel(pending)
        pending.cancel()
        NotificationManagerCompat.from(context).cancel(notificationTag(account, id), 1)
    }

    // URI chứa account/id là danh tính PendingIntent, giúp cập nhật đúng alarm của từng việc.
    private fun alarmIntent(context: Context, account: String, id: Long): PendingIntent {
        val intent = Intent(context, TaskReminderReceiver::class.java).apply {
            action = ReminderAction
            data = Uri.Builder().scheme("uth-todo").authority("reminder").appendPath(account)
                .appendPath(id.toString()).build()
        }
        return PendingIntent.getBroadcast(context, 0, intent, PendingIntent.FLAG_IMMUTABLE)
    }

    // Tạo notification hệ thống và PendingIntent mở app khi người dùng chạm vào.
    private fun post(context: Context, tag: String, title: String, message: String): Boolean {
        createChannel(context)
        if (!isEnabled(context)) return false

        val open = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        val pending = PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE)
        val notification = NotificationCompat.Builder(context, ReminderChannel)
            .setSmallIcon(R.drawable.ic_task_reminder)
            .setColor(0xFF3157E2.toInt())
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setContentIntent(pending)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .build()

        return try {
            NotificationManagerCompat.from(context).notify(tag, 1, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    private fun notificationTag(account: String, id: Long) = "uth_reminder_$account/$id"

    private fun preferences(context: Context) = context.getSharedPreferences("uth_reminders", Context.MODE_PRIVATE)

    private fun read(context: Context): Map<Long, ScheduledReminder> = runCatching {
        val data = JSONArray(preferences(context).getString("entries", "[]"))
        (0 until data.length()).associate { index ->
            val entry = data.getJSONObject(index)
            val id = entry.getLong("id")
            id to ScheduledReminder(
                id, entry.getString("title"), LocalDateTime.parse(entry.getString("deadline")),
                entry.optBoolean("delivered")
            )
        }
    }.getOrDefault(emptyMap())

    private fun write(context: Context, account: String, reminders: Collection<ScheduledReminder>) {
        val data = JSONArray(reminders.map {
            JSONObject().put("id", it.id).put("title", it.title)
                .put("deadline", it.deadline.toString()).put("delivered", it.delivered)
        })
        preferences(context).edit().putString("account", account).putString("entries", data.toString()).apply()
    }
}

class TaskReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderAction -> {
                val parts = intent.data?.pathSegments ?: return
                val account = parts.getOrNull(0) ?: return
                val id = parts.getOrNull(1)?.toLongOrNull() ?: return
                TaskReminders.deliver(context, account, id)
            }
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            Intent.ACTION_TIME_CHANGED,
            Intent.ACTION_TIMEZONE_CHANGED -> TaskReminders.restore(context)
        }
    }
}
