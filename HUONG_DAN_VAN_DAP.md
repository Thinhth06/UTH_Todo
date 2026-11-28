# UTH Todo — sơ đồ project để ôn vấn đáp

## Bài đã ổn chưa?

Project đã có UI, Firebase Authentication, API task, MVVM, navigation và nhắc việc. Trước khi nộp, nên tự chạy thử đăng nhập email/Google/Facebook, thêm/sửa/xóa task, bật quyền thông báo và kiểm tra build trên Android Studio. Firebase provider và API server cần được xác nhận bằng thao tác thật; chỉ có code chưa chứng minh cấu hình console/server đã đúng.

## Luồng tổng thể (đọc theo số)

1. **Khởi động:** `MainActivity.kt` tạo Activity và gọi luồng ứng dụng.
2. **Điều hướng:** `AuthScreens.kt` điều phối start/onboarding/auth; `TaskFlow.kt` điều phối các màn task và notifications.
3. **UI:** `HomeScreen.kt`, `TaskEditorScreen.kt`, `TaskDetailScreen.kt`, `NotificationsScreen.kt`, `ProfileScreen.kt` hiển thị màn hình và chuyển sự kiện người dùng.
4. **State / MVVM:** `TaskViewModel.kt`, `TaskEditorViewModel.kt`, `NotificationsViewModel.kt` giữ state và xử lý thao tác; UI quan sát state để cập nhật.
5. **Dữ liệu:** `TaskRepository.kt` chuyển model sang JSON, gọi API HTTP và duy trì cache cục bộ khi cần.
6. **Tích hợp hệ thống:** `TaskNotificationPermission.kt` xin quyền; `TaskReminders.kt` lập lịch nhắc và receiver nhận alarm.

## Nhóm file theo chức năng

### UI và điều hướng
- `StartScreen.kt`: màn bắt đầu.
- `TodoOnboardingScreen.kt`: giới thiệu lần đầu.
- `AuthScreens.kt`: điều hướng các màn xác thực và một số màn flow phụ.
- `HomeScreen.kt`: trang chủ/thống kê task.
- `TaskEditorScreen.kt`: form thêm/sửa.
- `TaskDetailScreen.kt`: chi tiết, việc nhỏ, hoàn thành/xóa.
- `NotificationsScreen.kt`: danh sách thông báo.
- `ProfileScreen.kt`: thông tin tài khoản và đăng xuất.
- `UthBrandComponents.kt`, `ui/theme/*`: thành phần dùng chung và màu/chữ.

### Auth / Firebase
- `AuthLoginScreen.kt`: đăng nhập email, Google, Facebook và gửi email reset mật khẩu.
- `AuthRegisterScreen.kt`: tạo tài khoản email và đăng nhập provider.
- `MainActivity.kt`: nhận callback Activity Result từ Facebook SDK.
- `app/google-services.json`: liên kết app Android với Firebase project. `res/values/facebook_config.xml` và `AndroidManifest.xml`: Facebook app ID/token, scheme/metadata.

### Task / MVVM / API
- `TodoModels.kt`: model/state dùng chung.
- `TaskRepository.kt`: data source; GET/POST/PATCH/DELETE, JSON, cache và fallback.
- `TaskViewModel.kt`: gọi repository, phát state cho màn task.
- `TaskEditorViewModel.kt`: kiểm tra dữ liệu form và lưu task.
- `TaskFlow.kt`: tạo ViewModel, collect state, định tuyến và nối callback UI.
- `LibraryModels.kt`, `LibraryScreen.kt`: phần thư viện.

### Thông báo
- `NotificationsViewModel.kt`: state và thao tác đọc thông báo.
- `TaskNotificationPermission.kt`: giải thích/xin quyền thông báo Android.
- `TaskReminders.kt`: lên lịch và hiển thị nhắc việc.

## Câu trả lời mẫu khi vấn đáp

- **MVVM là gì?** View chỉ vẽ UI và gửi sự kiện; ViewModel xử lý nghiệp vụ/state; Repository lấy/lưu dữ liệu. Nhờ vậy UI không tự gọi HTTP.
- **API đi theo đường nào?** UI → ViewModel → TaskRepository → HTTP API; kết quả được đổi thành model rồi phát qua StateFlow để UI vẽ lại.
- **Firebase dùng để làm gì?** FirebaseAuth xác thực email/password và credential Google/Facebook; `currentUser` cung cấp tài khoản đang đăng nhập.
- **Nếu API mất mạng?** Repository dùng cache/local state để UI vẫn có dữ liệu; cần phân biệt dữ liệu cục bộ với dữ liệu đã xác nhận trên server.
- **Thông báo hoạt động sao?** App xin quyền khi cần, lập alarm theo task; receiver nhận alarm và hiển thị notification.

## Kiểm tra trước khi nộp

1. Android Studio: Sync Gradle → `assembleDebug` → chạy emulator.
2. Thử từng provider Firebase; kiểm tra Email/Google/Facebook đang bật trong Firebase Console và cấu hình OAuth/SHA tương ứng.
3. Thử API khi online và offline; kiểm tra task mới có tồn tại trên server hay chỉ ở cache.
4. Thử quyền notification trên Android 13 trở lên và kiểm tra nhắc sau khi khởi động lại máy.
5. Không commit token API hoặc khóa bí mật; giữ cấu hình cục bộ trong `local.properties`/secret store.
