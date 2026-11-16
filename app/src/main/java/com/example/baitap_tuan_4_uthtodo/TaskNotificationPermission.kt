/*
QUYỀN THÔNG BÁO CỦA ANDROID
Hộp giới thiệu trong app giải thích vì sao cần quyền; hộp quyền hệ thống do Android hiển thị.
Android 13+ cần POST_NOTIFICATIONS. Nếu đã bị từ chối và không thể hỏi tiếp, mở Settings.
LifecycleEventObserver kiểm tra lại quyền khi người dùng quay từ Settings về app.
SharedPreferences ghi intro_seen/requested để tránh liên tục mở hộp thoại.
File này quản lý quyền và UI xin quyền; TaskReminders tạo lịch và gửi thông báo.
*/
package com.example.baitap_tuan_4_uthtodo

/** Quản lý quyền POST_NOTIFICATIONS theo phiên bản Android; đây là lớp hệ điều hành, không phải API task. */

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.LocalActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner

internal class TaskNotificationPermission(
    val enabled: Boolean,
    val showIntro: Boolean,
    val openIntro: () -> Unit,
    val dismissIntro: () -> Unit,
    val request: () -> Unit
)

@Composable
internal fun rememberTaskNotificationPermission(): TaskNotificationPermission {
    val context = LocalContext.current
    val activity = LocalActivity.current
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val preferences = remember(context) {
        context.getSharedPreferences("uth_notification_permission", Context.MODE_PRIVATE)
    }
    var enabled by remember { mutableStateOf(TaskReminders.isEnabled(context)) }
    var showIntro by rememberSaveable { mutableStateOf(false) }

    // Activity Result API nhận kết quả Cho phép/Từ chối từ hộp quyền của Android.
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        enabled = TaskReminders.isEnabled(context)
    }

    // Đăng ký observer đúng vòng đời và gỡ ở onDispose để không giữ tham chiếu màn hình cũ.
    DisposableEffect(lifecycle, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) enabled = TaskReminders.isEnabled(context)
        }
        lifecycle.addObserver(observer)
        onDispose { lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(context) {
        TaskReminders.createChannel(context)
        enabled = TaskReminders.isEnabled(context)
        if (!enabled && !preferences.getBoolean("intro_seen", false)) {
            showIntro = true
            preferences.edit().putBoolean("intro_seen", true).apply()
        }
    }

    return TaskNotificationPermission(
        enabled = enabled,
        showIntro = showIntro,
        openIntro = { showIntro = true },
        dismissIntro = { showIntro = false },
        request = {
            showIntro = false
            val permission = Manifest.permission.POST_NOTIFICATIONS
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, permission) != PackageManager.PERMISSION_GRANTED &&
                (!preferences.getBoolean("requested", false) ||
                    activity?.let { ActivityCompat.shouldShowRequestPermissionRationale(it, permission) } == true)
            ) {
                preferences.edit().putBoolean("requested", true).apply()
                launcher.launch(permission)
            } else {
                context.startActivity(
                    Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }
        }
    )
}

@Composable
internal fun TaskNotificationPermissionDialog(permission: TaskNotificationPermission) {
    Dialog(onDismissRequest = permission.dismissIntro) {
        Surface(shape = RoundedCornerShape(24.dp), color = Color.White) {
            Column(
                Modifier.widthIn(max = 340.dp).fillMaxWidth().verticalScroll(rememberScrollState()).padding(28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                NotificationIllustration()
                Spacer(Modifier.height(24.dp))
                TodoText("Thông báo", 22, weight = FontWeight.Bold)
                Spacer(Modifier.height(14.dp))
                androidx.compose.material3.Text(
                    "Bật thông báo để UTH Todo nhắc bạn khi công việc sắp đến hạn.",
                    color = TodoMuted,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(28.dp))
                PermissionButton("Bật thông báo", true, permission.request)
                Spacer(Modifier.height(12.dp))
                PermissionButton("Để sau", false, permission.dismissIntro)
            }
        }
    }
}

@Composable
private fun PermissionButton(label: String, primary: Boolean, onClick: () -> Unit) {
    val modifier = Modifier.fillMaxWidth().heightIn(min = 46.dp).clip(CircleShape)
    val color = Color(0xFFA84A22)
    val style = if (primary) {
        modifier.background(Brush.verticalGradient(listOf(Color(0xFFC64B32), Color(0xFFBA551C))))
    } else {
        modifier.border(1.dp, Color(0xFFD5A16C), CircleShape)
    }
    Box(
        style.clickable(role = Role.Button, onClick = onClick).padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        TodoText(label, 15, if (primary) Color.White else color, FontWeight.SemiBold)
    }
}

@Composable
private fun NotificationIllustration() {
    Box(Modifier.size(width = 140.dp, height = 110.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            val w = size.width
            val h = size.height
            val background = Path().apply {
                moveTo(w * .14f, h * .63f)
                cubicTo(w * -.06f, h * .49f, w * .14f, h * .11f, w * .46f, h * .16f)
                cubicTo(w * .68f, h * .2f, w * .71f, h * -.1f, w * .84f, h * .08f)
                cubicTo(w * .94f, h * .19f, w * .75f, h * .4f, w * .93f, h * .46f)
                cubicTo(w * 1.12f, h * .59f, w * .88f, h * .9f, w * .64f, h * .88f)
                cubicTo(w * .45f, h * .83f, w * .29f, h * 1.1f, w * .26f, h * .82f)
                cubicTo(w * .24f, h * .68f, w * .25f, h * .64f, w * .14f, h * .63f)
                close()
            }
            drawPath(background, Color(0xFFE4F4EC))
            val line = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
            val amber = Color(0xFFE99B35)
            drawArc(amber, 193f, 76f, false, Offset(w * .23f, h * .22f), Size(w * .21f, h * .27f), style = line)
            drawArc(amber, 198f, 66f, false, Offset(w * .28f, h * .28f), Size(w * .14f, h * .19f), style = line)
            drawArc(amber, 12f, 73f, false, Offset(w * .59f, h * .45f), Size(w * .24f, h * .29f), style = line)
            drawArc(amber, 13f, 67f, false, Offset(w * .61f, h * .46f), Size(w * .16f, h * .21f), style = line)
        }
        Icon(
            Icons.Filled.Notifications,
            contentDescription = null,
            tint = Color(0xFFF2AE37),
            modifier = Modifier.size(69.dp).rotate(31f)
        )
    }
}
