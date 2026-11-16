/*
CÁC VIEW CỦA BÀI LUỒNG QUÊN MẬT KHẨU
Chứa màn Quên mật khẩu, Mã xác nhận, Đặt lại và Xác nhận theo route bai3_*.
NavController truyền tham số qua route, MainActivity khai báo nơi nhận tham số.
Một số bước của luồng bài tập chỉ mô phỏng UI; đọc lời gọi Firebase trong từng hàm để phân biệt.
*/
package com.example.baitap_tuan_4_uthtodo

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavController
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.mutableStateListOf
// Header UTH - To và rõ hơn
@Composable
fun AuthHeader() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally, 
        modifier = Modifier.padding(top = 16.dp) // Giảm padding top một chút
    ) {
        Text("UTH", color = Color(0xFF1E8A8A), fontSize = 56.sp, fontWeight = FontWeight.ExtraBold)
        Text("UNIVERSITY OF TRANSPORT\nHOCHIMINH CITY", color = Color(0xFFB00000), fontSize = 11.sp, textAlign = TextAlign.Center, fontWeight = FontWeight.Bold, lineHeight = 14.sp)
        Spacer(modifier = Modifier.height(16.dp))
        Text("SmartTasks", color = Color(0xFF4A7DFF), fontSize = 24.sp, fontWeight = FontWeight.Bold) // Chữ to hơn và đồng bộ màu xanh với nút
    }
}

// Màn hình 1: Nhập Email
@Composable
fun AuthForgetPasswordScreen(navController: NavController) {
    var email by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 24.dp, vertical = 20.dp), 
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Nút Back tròn xanh bọc ngoài icon trắng
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF4A7DFF), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        AuthHeader()
        Spacer(modifier = Modifier.height(48.dp))

        Text("Forget Password?", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(12.dp))
        Text("Enter your Email, we will send you a verification\ncode.", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center, lineHeight = 20.sp)
        Spacer(modifier = Modifier.height(36.dp))

        OutlinedTextField(
            value = email,
            onValueChange = { email = it },
            placeholder = { Text("Your Email", fontSize = 15.sp, color = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = Color.Gray) }
        )
        Spacer(modifier = Modifier.height(24.dp))
        Button(
            onClick = { navController.navigate("bai3_verify/$email") },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp), // Bo góc tròn hơn (giống thiết kế)
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A7DFF))
        ) { Text("Next", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

// Màn hình 2: Nhập OTP (Nhập đại cũng được Next)
@Composable
fun AuthVerifyCodeScreen(navController: NavController, email: String) {
    val otpValues = remember { mutableStateListOf("", "", "", "", "") }
    val isOtpFilled = otpValues.all { it.isNotEmpty() }

    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 24.dp, vertical = 20.dp), 
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Nút Back
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF4A7DFF), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        AuthHeader()
        Spacer(modifier = Modifier.height(48.dp))

        Text("Verify Code", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(12.dp))
        Text("Enter the code\nwe just sent you on your registered Email", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center, lineHeight = 20.sp)
        Spacer(modifier = Modifier.height(36.dp))

        // 5 ô vuông OTP
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            repeat(5) { index ->
                OutlinedTextField(
                    value = otpValues[index], 
                    onValueChange = {
                        if (it.length <= 1) otpValues[index] = it 
                    },
                    modifier = Modifier.size(56.dp),
                    shape = RoundedCornerShape(12.dp),
                    textStyle = androidx.compose.ui.text.TextStyle(textAlign = TextAlign.Center, fontSize = 24.sp, fontWeight = FontWeight.Bold),
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF4A7DFF),
                        unfocusedBorderColor = Color(0xFFE5E7EB),
                        unfocusedContainerColor = Color(0xFFF3F4F6) // Màu nền xám nhạt cho ô
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(36.dp))
        Button(
            onClick = {
                val finalOtp = otpValues.joinToString("")
                navController.navigate("bai3_newpass/$email/$finalOtp")
            },
            enabled = isOtpFilled, 
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = Color(0xFF4A7DFF),
                disabledContainerColor = Color.LightGray 
            )
        ) { Text("Next", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

// Màn hình 3: Tạo mật khẩu mới
@Composable
fun AuthCreatePasswordScreen(navController: NavController, email: String, otp: String) {
    var password by remember { mutableStateOf("") }
    var confirmPass by remember { mutableStateOf("") }
    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 24.dp, vertical = 20.dp), 
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF4A7DFF), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        AuthHeader()
        Spacer(modifier = Modifier.height(48.dp))

        Text("Create new password", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(12.dp))
        Text("Your new password must be different form\npreviously used password", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center, lineHeight = 20.sp)
        Spacer(modifier = Modifier.height(36.dp))

        OutlinedTextField(
            value = password,
            onValueChange = { password = it },
            placeholder = { Text("Password", fontSize = 15.sp, color = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Gray) }
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = confirmPass,
            onValueChange = { confirmPass = it },
            placeholder = { Text("Confirm Password", fontSize = 15.sp, color = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp),
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Gray) }
        )

        Spacer(modifier = Modifier.height(36.dp))
        Button(
            onClick = { navController.navigate("bai3_confirm/$email/$otp/$password") },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A7DFF))
        ) { Text("Next", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}

// Màn hình 4: Xác nhận
@Composable
fun AuthConfirmScreen(navController: NavController, email: String, otp: String, password: String) {
    Column(
        modifier = Modifier.fillMaxSize().background(Color.White).padding(horizontal = 24.dp, vertical = 20.dp), 
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(Color(0xFF4A7DFF), shape = CircleShape),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { navController.popBackStack() }) {
                    Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))
        AuthHeader()
        Spacer(modifier = Modifier.height(48.dp))

        Text("Confirm", fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Spacer(modifier = Modifier.height(12.dp))
        Text("We are here to help you!", fontSize = 14.sp, color = Color.Gray, textAlign = TextAlign.Center)
        Spacer(modifier = Modifier.height(36.dp))

        OutlinedTextField(
            value = email,
            onValueChange = {},
            readOnly = true,
            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null, tint = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = otp,
            onValueChange = {},
            readOnly = true,
            leadingIcon = { Icon(Icons.Default.Email, contentDescription = null, tint = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        )
        Spacer(modifier = Modifier.height(16.dp))
        OutlinedTextField(
            value = "********",
            onValueChange = {},
            readOnly = true,
            leadingIcon = { Icon(Icons.Default.Lock, contentDescription = null, tint = Color.Gray) },
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(36.dp))
        Button(
            // điều hướng quay về màn hình Forget password
            onClick = { navController.navigate("bai3_forget") { popUpTo(0) } },
            modifier = Modifier.fillMaxWidth().height(52.dp),
            shape = RoundedCornerShape(26.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4A7DFF))
        ) { Text("Summit", fontSize = 16.sp, fontWeight = FontWeight.Bold) }
    }
}