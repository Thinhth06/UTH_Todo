package com.example.baitap_tuan_4_uthtodo

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Email
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.Canvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.navigation.NavController
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.FacebookAuthProvider
import com.facebook.FacebookCallback
import com.facebook.FacebookException
import com.facebook.login.LoginManager
import com.facebook.login.LoginResult
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

@Composable
fun AuthLoginScreen(navController: NavController) {
    val context = LocalContext.current
    val coroutineScope = rememberCoroutineScope()
    val auth = FirebaseAuth.getInstance()
    val facebookManager = remember { LoginManager.getInstance() }
    var emailMode by remember { mutableStateOf(false) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }

    BackHandler(enabled = emailMode) { emailMode = false }
    var dragDistance by remember { mutableFloatStateOf(0f) }

    DisposableEffect(Unit) {
        facebookManager.registerCallback(FacebookLoginCallback.manager, object : FacebookCallback<LoginResult> {
            override fun onSuccess(result: LoginResult) {
                coroutineScope.launch {
                    try {
                        auth.signInWithCredential(FacebookAuthProvider.getCredential(result.accessToken.token)).await()
                        navController.navigate("home") { popUpTo("auth_login") { inclusive = true } }
                    } catch (_: Exception) { Toast.makeText(context, "Facebook chưa được bật trong Firebase", Toast.LENGTH_LONG).show() }
                }
            }
            override fun onCancel() { Toast.makeText(context, "Đã hủy đăng nhập Facebook", Toast.LENGTH_SHORT).show() }
            override fun onError(error: FacebookException) { Toast.makeText(context, "Lỗi Facebook: ${error.localizedMessage}", Toast.LENGTH_LONG).show() }
        })
        onDispose { facebookManager.unregisterCallback(FacebookLoginCallback.manager) }
    }

    // Khởi tạo Google Sign-in Launcher
    val launcher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)!!
                val credential = GoogleAuthProvider.getCredential(account.idToken, null)
                coroutineScope.launch {
                    try {
                        auth.signInWithCredential(credential).await()
                        Toast.makeText(context, "Đăng nhập Google thành công!", Toast.LENGTH_SHORT).show()
                        navController.navigate("home") {
                            popUpTo("auth_login") { inclusive = true }
                        }
                    } catch (e: Exception) {
                        Toast.makeText(context, "Lỗi xác thực: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: ApiException) {
                Toast.makeText(context, "Lỗi Google Sign In", Toast.LENGTH_SHORT).show()
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFFF9FAFB)) // Màu nền nhạt nhẹ theo chuẩn UI
            .pointerInput(emailMode) {
                var totalDrag = 0f
                detectHorizontalDragGestures(
                    onHorizontalDrag = { change, amount ->
                        if (change.position.x < 36.dp.toPx() && amount > 0) totalDrag += amount
                    },
                    onDragEnd = { if (emailMode && totalDrag > 90.dp.toPx()) emailMode = false; totalDrag = 0f },
                    onDragCancel = { totalDrag = 0f }
                )
            }
            .padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Spacer(modifier = Modifier.height(140.dp)) // Đẩy cao hơn một chút

        // Box logo
        Box(
            modifier = Modifier
                .align(Alignment.Start)
                .size(72.dp)
                .background(Color(0xFF4A7DFF), shape = RoundedCornerShape(20.dp)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.Done,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(40.dp)
            )
        }

        Spacer(modifier = Modifier.height(28.dp))

        // Tiêu đề căn trái, to hơn
        Text(
            text = "Chào mừng đến với\nUTH Todo",
            fontSize = 34.sp,
            fontWeight = FontWeight.ExtraBold,
            color = Color.Black,
            textAlign = TextAlign.Start,
            lineHeight = 40.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(16.dp))

        // Subtitle căn trái, to và giãn dòng hơn
        Text(
            text = "Đăng nhập để lưu công việc và đồng bộ\ntrên mọi thiết bị của bạn.",
            fontSize = 16.sp,
            color = Color.Gray,
            textAlign = TextAlign.Start,
            lineHeight = 24.sp,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(if (emailMode) 48.dp else 64.dp))

        if (emailMode) {
            OutlinedTextField(email, { email = it }, placeholder = { Text("Email", fontSize = 16.sp) }, singleLine = true, modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(12.dp))
            OutlinedTextField(password, { password = it }, placeholder = { Text("Mật khẩu", fontSize = 16.sp) }, singleLine = true, visualTransformation = androidx.compose.ui.text.input.PasswordVisualTransformation(), modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp))
            Spacer(Modifier.height(12.dp))
            Button(onClick = {
                if (email.isBlank() || password.isBlank()) Toast.makeText(context, "Nhập email và mật khẩu", Toast.LENGTH_SHORT).show()
                else coroutineScope.launch { try { auth.signInWithEmailAndPassword(email.trim(), password).await(); navController.navigate("home") { popUpTo("auth_login") { inclusive = true } } } catch (_: Exception) { Toast.makeText(context, "Sai email hoặc mật khẩu", Toast.LENGTH_SHORT).show() } }
            }, modifier = Modifier.fillMaxWidth().height(54.dp), shape = RoundedCornerShape(27.dp)) { Text("Đăng nhập", fontSize = 17.sp, fontWeight = FontWeight.Bold) }
            TextButton(onClick = {
                if (email.isBlank()) Toast.makeText(context, "Nhập email để đặt lại mật khẩu", Toast.LENGTH_SHORT).show()
                else coroutineScope.launch { try { auth.sendPasswordResetEmail(email.trim()).await(); Toast.makeText(context, "Đã gửi email đặt lại mật khẩu", Toast.LENGTH_LONG).show() } catch (_: Exception) { Toast.makeText(context, "Không gửi được email đặt lại mật khẩu", Toast.LENGTH_LONG).show() } }
            }) { Text("Quên mật khẩu?", fontSize = 14.sp, color = Color(0xFF4A7DFF)) }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Chưa có tài khoản?", fontSize = 14.sp, color = Color.Gray)
                TextButton(onClick = { navController.navigate("auth_register") }) { Text("Đăng ký ngay", fontSize = 14.sp, color = Color(0xFF4A7DFF), fontWeight = FontWeight.SemiBold) }
            }
            TextButton(onClick = { emailMode = false }) { Text("Quay lại", fontSize = 15.sp) }
        } else {

        // Nút Google to và bo góc hoàn hảo
        OutlinedButton(
            onClick = {
                try {
                    val clientIdRes = context.resources.getIdentifier("default_web_client_id", "string", context.packageName)
                    if (clientIdRes == 0) {
                        Toast.makeText(context, "Chưa có SHA-1", Toast.LENGTH_LONG).show()
                        return@OutlinedButton
                    }
                    val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                        .requestIdToken(context.resources.getString(clientIdRes))
                        .requestEmail()
                        .build()
                    launcher.launch(GoogleSignIn.getClient(context, gso).signInIntent)
                } catch (e: Exception) {
                    Toast.makeText(context, "Lỗi: ${e.message}", Toast.LENGTH_LONG).show()
                }
            },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(28.dp),
            colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)
        ) {
            GoogleMark()
            Spacer(modifier = Modifier.width(12.dp))
            Text(text = "Tiếp tục với Google", color = Color.Black, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }

        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = {
            try { facebookManager.logInWithReadPermissions(context as Activity, listOf("email", "public_profile")) }
            catch (_: Exception) { Toast.makeText(context, "Không mở được Facebook Login", Toast.LENGTH_LONG).show() }
        }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = Color(0xFF1877F2))) {
            Text("f", fontSize = 23.sp, fontWeight = FontWeight.ExtraBold, color = Color.White)
            Spacer(Modifier.width(12.dp)); Text("Tiếp tục với Facebook", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
        Spacer(Modifier.height(12.dp))
        OutlinedButton(onClick = { emailMode = true }, modifier = Modifier.fillMaxWidth().height(56.dp), shape = RoundedCornerShape(28.dp), colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White)) {
            Icon(Icons.Default.Email, contentDescription = null, tint = Color(0xFF4A7DFF)); Spacer(Modifier.width(10.dp)); Text("Đăng nhập bằng email", fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.Black)
        }

        Spacer(modifier = Modifier.height(32.dp)) // Giãn divider rộng ra

        // Divider
        Row(
            verticalAlignment = Alignment.CenterVertically, 
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE5E7EB))
            Text(
                text = "hoặc", 
                modifier = Modifier.padding(horizontal = 20.dp), 
                color = Color.Gray, 
                fontSize = 15.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), color = Color(0xFFE5E7EB))
        }

        Spacer(modifier = Modifier.height(40.dp)) // Hạ lựa chọn dùng thử nhẹ xuống

        // Dùng thử
        TextButton(onClick = { navController.navigate("home") }) {
            Text(text = "Dùng thử không cần tài khoản", color = Color(0xFF4A7DFF), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
        }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Footer nhỏ và gọn ở đáy màn hình
        Text(
            text = "Khi tiếp tục, bạn đồng ý với Điều khoản sử dụng và Chính sách quyền riêng tư của UTH Todo.",
            fontSize = 13.sp,
            color = Color.Gray,
            textAlign = TextAlign.Center,
            lineHeight = 18.sp,
            modifier = Modifier.padding(bottom = 24.dp, top = 8.dp)
        )
    }
}

@Composable
private fun GoogleMark() {
    // G nhiều màu gần với logo Google, vẽ vector để không cần thêm ảnh asset.
    Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) {
        Text("G", fontSize = 20.sp, fontWeight = FontWeight.Bold, color = Color(0xFF4285F4))
        Canvas(Modifier.matchParentSize()) {
            drawArc(Color(0xFFEA4335), 205f, 95f, false, style = Stroke(width = 2.dp.toPx()))
            drawArc(Color(0xFFFBBC05), 30f, 65f, false, style = Stroke(width = 2.dp.toPx()))
            drawArc(Color(0xFF34A853), 95f, 75f, false, style = Stroke(width = 2.dp.toPx()))
        }
    }
}
