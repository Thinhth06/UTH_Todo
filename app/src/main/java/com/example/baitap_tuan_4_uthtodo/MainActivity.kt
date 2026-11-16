/*
CỬA VÀO ỨNG DỤNG VÀ ĐIỀU HƯỚNG CẤP APP
onCreate -> setContent -> AppNavigation -> NavHost.
start hiện logo, auth_login hiện trang chào, auth_email hiện form email, home mở TaskFlow.
NavController giữ lịch sử màn hình. navigate đi tới route; popBackStack quay lại.
TaskFlow có NavHost riêng cho Trang chủ, Danh sách, Thêm/Sửa, Chi tiết và Thông báo.
Callback Facebook nhận kết quả từ SDK rồi chuyển về màn xác thực.
*/
package com.example.baitap_tuan_4_uthtodo

/** Activity gốc: nạp theme và khởi chạy AppNavigation; không chứa nghiệp vụ API. */

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.baitap_tuan_4_uthtodo.ui.theme.Baitap_tuan_4_uthtodoTheme
import android.content.Intent
import com.facebook.CallbackManager

object FacebookLoginCallback {
    val manager: CallbackManager by lazy {
        CallbackManager.Factory.create()
    }
}
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            Baitap_tuan_4_uthtodoTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppNavigation()
                }
            }
        }
    }

    @Deprecated("Facebook SDK activity result callback")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        FacebookLoginCallback.manager.onActivityResult(
            requestCode,
            resultCode,
            data
        )
    }
}


@androidx.compose.runtime.Composable
fun AppNavigation() {
    val navController = rememberNavController()

    // ĐIỂM BẮT ĐẦU LÀ MÀN HÌNH START
    NavHost(navController = navController, startDestination = "start") { // thay startDestination bằng "start"

        // --- MÀN HÌNH START (NỀN XANH, LOGO) ---
        composable("start") {
            StartScreen(navController)

            // Tự động chuyển sang Bài 1 sau 2.5 giây (Sửa lại sang AuthLoginScreen)
            androidx.compose.runtime.LaunchedEffect(Unit) {
                kotlinx.coroutines.delay(2500L)
                navController.navigate("auth_login") {
                    popUpTo("start") { inclusive = true } // Xóa Start khỏi lịch sử
                }
            }
        }
        
        // --- MÀN HÌNH ĐĂNG NHẬP VÀ ĐĂNG KÝ (EMAIL/GOOGLE/FACEBOOK) ---
        composable("auth_login") { AuthLoginScreen(navController) }
        composable("auth_register") { AuthRegisterScreen(navController) }

        // --- MÀN HÌNH TRANG CHỦ ---
        composable("home") { TaskFlow(onSettings = { navController.navigate("profile") }) }

        // --- MÀN HÌNH HỒ SƠ ---
        composable("profile") { ProfileScreen(navController) }

        // --- BÀI 1: ONBOARDING ---
        composable("bai1_onboarding") { TodoOnboardingScreen(navController) }

        // --- BÀI 2: QUẢN LÝ THƯ VIỆN ---
        composable("bai2_library") { LibraryScreen(navController) }

        // --- BÀI 3: DATA FLOW ---
        composable("bai3_forget") { AuthForgetPasswordScreen(navController) }

        composable(
            route = "bai3_verify/{email}",
            arguments = listOf(navArgument("email") { type = NavType.StringType })
        ) { backStackEntry ->
            val email = backStackEntry.arguments?.getString("email") ?: ""
            AuthVerifyCodeScreen(navController, email)
        }

        composable(
            route = "bai3_newpass/{email}/{otp}",
            arguments = listOf(
                navArgument("email") { type = NavType.StringType },
                navArgument("otp") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val email = backStackEntry.arguments?.getString("email") ?: ""
            val otp = backStackEntry.arguments?.getString("otp") ?: ""
            AuthCreatePasswordScreen(navController, email, otp)
        }

        composable(
            route = "bai3_confirm/{email}/{otp}/{password}",
            arguments = listOf(
                navArgument("email") { type = NavType.StringType },
                navArgument("otp") { type = NavType.StringType },
                navArgument("password") { type = NavType.StringType }
            )
        ) { backStackEntry ->
            val email = backStackEntry.arguments?.getString("email") ?: ""
            val otp = backStackEntry.arguments?.getString("otp") ?: ""
            val password = backStackEntry.arguments?.getString("password") ?: ""
            AuthConfirmScreen(navController, email, otp, password)
        }
    }
}
