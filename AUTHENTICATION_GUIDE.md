═══════════════════════════════════════════════════════════════════
HƯỚNG DẪN SỬ DỤNG HỆ THỐNG XÁC THỰC NGƯỜI DÙNG
FILE SHARING SYSTEM - USER AUTHENTICATION
═══════════════════════════════════════════════════════════════════

🔐 TỔNG QUAN HỆ THỐNG
━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━━

Hệ thống đã được nâng cấp với tính năng xác thực người dùng đầy đủ:

✅ Login/Register qua giao diện đẹp mắt
✅ Lưu trữ tài khoản trong server
✅ Hiển thị username thay vì "Client_timestamp"
✅ Bảo vệ các chức năng: chỉ user đã login mới sử dụng được
✅ Hỗ trợ nhiều user đồng thời

═══════════════════════════════════════════════════════════════════
📚 TÀI KHOẢN MẶC ĐỊNH
═══════════════════════════════════════════════════════════════════

Hệ thống có sẵn 3 tài khoản để test:

┌─────────────┬──────────────┬─────────────────┬────────────────────┐
│  Username   │  Password    │   Full Name     │      Email         │
├─────────────┼──────────────┼─────────────────┼────────────────────┤
│   admin     │  admin123    │ Administrator   │ admin@fileshare.com│
│   user1     │  pass123     │ User One        │ user1@test.com     │
│   user2     │  pass456     │ User Two        │ user2@test.com     │
└─────────────┴──────────────┴─────────────────┴────────────────────┘

═══════════════════════════════════════════════════════════════════
🚀 HƯỚNG DẪN SỬ DỤNG
═══════════════════════════════════════════════════════════════════

【BƯỚC 1】 KHỞI ĐỘNG SERVER
──────────────────────────────────────────────────────────────────

1. Chạy nguyenleviethoang_server.java
2. Click nút "Start Server"
3. Quan sát log: "Server started on port 6002"

【BƯỚC 2】 KẾT NỐI CLIENT
──────────────────────────────────────────────────────────────────

1. Chạy nguyenleviethoang_client.java
2. Nhập địa chỉ server (mặc định: 172.16.14.13)
3. Click nút "Connect"
4. ✨ Dialog đăng nhập tự động xuất hiện!

【BƯỚC 3】 ĐĂNG NHẬP
──────────────────────────────────────────────────────────────────
Option A: Đăng nhập với tài khoản có sẵn

1. Nhập username: admin
2. Nhập password: admin123
3. Click "Login"
4. ✅ Thành công! Status hiện: "Connected as admin"

Option B: Đăng ký tài khoản mới

1. Click nút "Switch to Register"
2. Nhập thông tin:
   - Username: your_username
   - Password: your_password
   - Full Name: Your Name
   - Email: your@email.com
3. Click "Create Account"
4. ✅ Đăng ký thành công!
5. Dialog tự động chuyển về Login
6. Đăng nhập với tài khoản vừa tạo

【BƯỚC 4】 SỬ DỤNG HỆ THỐNG
──────────────────────────────────────────────────────────────────
Sau khi login thành công:

📂 Chia sẻ folder:

- Tab "Folder Setup" → Browse → Register Folder
- Server log sẽ hiển thị username của bạn (không phải Client_timestamp)

🔍 Tìm kiếm file:

- Tab "Search & Download" → Nhập tên file → Search
- Kết quả hiển thị username người chia sẻ

📥 Tải file:

- Chọn user trong danh sách → Download
- File được tải về thành công!

═══════════════════════════════════════════════════════════════════
🔒 BẢO MẬT VÀ KIỂM SOÁT TRUY CẬP
═══════════════════════════════════════════════════════════════════

【QUY TẮC BẢO MẬT】
────────────────────────────────────────────────────────────────
✓ KHÔNG LOGIN = KHÔNG DÙNG ĐƯỢC

- Register Folder: ❌ Disabled
- Search File: ❌ Disabled
- Download: ❌ Disabled

✓ ĐÃ LOGIN = MỞ TẤT CẢ TÍNH NĂNG

- Register Folder: ✅ Enabled
- Search File: ✅ Enabled
- Download: ✅ Enabled

【PHIÊN LÀM VIỆC】
────────────────────────────────────────────────────────────────
• Mỗi user có một phiên riêng biệt
• Username hiển thị ở status bar: "Connected as [username]"
• Server log tracking đầy đủ theo username
• Disconnect tự động logout

═══════════════════════════════════════════════════════════════════
📊 GIAO THỨC XÁC THỰC (PROTOCOL)
═══════════════════════════════════════════════════════════════════

【CLIENT → SERVER】
────────────────────────────────────────────────────────────────
LOGIN|username|password
→ Yêu cầu đăng nhập

REGISTER|username|password|fullName|email
→ Yêu cầu đăng ký tài khoản mới

【SERVER → CLIENT】
────────────────────────────────────────────────────────────────
AUTH_REQUIRED|message
→ Yêu cầu client phải đăng nhập

LOGIN_SUCCESS|fullName
→ Đăng nhập thành công

LOGIN_FAILED|errorMessage
→ Đăng nhập thất bại

REGISTER_SUCCESS|message
→ Đăng ký thành công

REGISTER_FAILED|errorMessage
→ Đăng ký thất bại

ERROR|errorMessage
→ Lỗi chung

═══════════════════════════════════════════════════════════════════
🎯 DEMO SCENARIOS
═══════════════════════════════════════════════════════════════════

【SCENARIO 1】 Multi-User File Sharing
────────────────────────────────────────────────────────────────
Client 1 (admin):

1. Login: admin / admin123
2. Register folder: C:\SharedFiles
3. Server log: "admin registered folder: C:\SharedFiles"

Client 2 (user1):

1. Login: user1 / pass123
2. Search file: test.txt
3. Result: "Found on admin" ← Hiển thị username!
4. Download from admin
5. ✅ Success!

【SCENARIO 2】 Registration Flow
────────────────────────────────────────────────────────────────

1. Client connect → Dialog hiện
2. Click "Switch to Register"
3. Fill form:
   - Username: newuser
   - Password: newpass123
   - Full Name: New User
   - Email: newuser@test.com
4. Click "Create Account"
5. Success message → Dialog chuyển về Login
6. Login: newuser / newpass123
7. ✅ Login success!

【SCENARIO 3】 Access Control Test
────────────────────────────────────────────────────────────────

1. Connect without login
2. Try to register folder → ❌ Disabled button
3. Try to search → ❌ Disabled button
4. Login success
5. All buttons → ✅ Enabled!

═══════════════════════════════════════════════════════════════════
🛠️ THAY ĐỔI KỸ THUẬT
═══════════════════════════════════════════════════════════════════

【SERVER】 nguyenleviethoang_server.java
────────────────────────────────────────────────────────────────

+ Map<String, UserAccount> userAccounts
  → Lưu trữ tài khoản trong memory
+ class UserAccount
  → username, password, fullName, email
+ initializeDefaultUsers()
  → Tạo 3 tài khoản mặc định
+ ClientHandler.authenticated
  → Flag kiểm tra trạng thái login
+ ClientHandler.username
  → Username của user đã login
+ handleLogin(username, password)
  → Xử lý đăng nhập
+ handleRegister(user, pass, name, email)
  → Xử lý đăng ký
+ Kiểm tra authentication cho:

  - REGISTER_FOLDER
  - SEARCH_FILE
  - DOWNLOAD_REQUEST

【CLIENT】 nguyenleviethoang_client.java
────────────────────────────────────────────────────────────────

+ isAuthenticated
  → Trạng thái đăng nhập
+ loggedInUsername
  → Username đã login
+ loggedInFullName
  → Tên đầy đủ
+ showLoginDialog()
  → Dialog đăng nhập/đăng ký đẹp mắt
  → Toggle giữa Login/Register mode
  → Validation input
  → Enter key support
+ processServerMessage() thêm xử lý:

  - AUTH_REQUIRED → Show login dialog
  - LOGIN_SUCCESS → Update UI, enable buttons
  - LOGIN_FAILED → Show error, retry
  - REGISTER_SUCCESS → Show message, show login
  - REGISTER_FAILED → Show error
  - ERROR → Show error message

═══════════════════════════════════════════════════════════════════
✨ ĐIỂM NỔI BẬT
═══════════════════════════════════════════════════════════════════

【USER EXPERIENCE】
────────────────────────────────────────────────────────────────
✓ Dialog đẹp mắt, chuyên nghiệp
✓ Toggle dễ dàng giữa Login/Register
✓ Validation input đầy đủ
✓ Thông báo rõ ràng (success/error)
✓ Username hiển thị ở status bar
✓ Enter key để submit nhanh

【SECURITY】
────────────────────────────────────────────────────────────────
✓ Authentication required ngay khi connect
✓ Không login = không dùng được features
✓ Server kiểm tra authentication mọi request
✓ Session tracking theo username
✓ Logout tự động khi disconnect

【SERVER MANAGEMENT】
────────────────────────────────────────────────────────────────
✓ Log hiển thị username rõ ràng
✓ Track activities theo user
✓ Dễ debug và monitoring
✓ Support multi-user đồng thời

═══════════════════════════════════════════════════════════════════
🎓 HƯỚNG DẪN TESTING
═══════════════════════════════════════════════════════════════════

【TEST 1】 Login thành công
────────────────────────────────────────────────────────────────
✓ Start server
✓ Connect client
✓ Login: admin/admin123
✓ Check status: "Connected as admin"
✓ Check buttons enabled
✓ Check server log shows "admin"

【TEST 2】 Login thất bại
────────────────────────────────────────────────────────────────
✓ Login: wrong/password
✓ Check error message
✓ Dialog hiện lại để retry

【TEST 3】 Register tài khoản mới
────────────────────────────────────────────────────────────────
✓ Click "Switch to Register"
✓ Fill: testuser/pass123/Test User/test@email.com
✓ Create account
✓ Check success message
✓ Login with new account
✓ Check success

【TEST 4】 Register duplicate username
────────────────────────────────────────────────────────────────
✓ Register: admin/anypass/Name/email
✓ Check error: "Username already exists"

【TEST 5】 Access control
────────────────────────────────────────────────────────────────
✓ Connect without login
✓ Check buttons disabled
✓ Login
✓ Check buttons enabled

【TEST 6】 Multi-user
────────────────────────────────────────────────────────────────
✓ Client 1: Login as admin
✓ Client 2: Login as user1
✓ Client 3: Login as user2
✓ Client 1: Share file
✓ Client 2: Search and find on "admin"
✓ Client 2: Download from admin
✓ Check server log shows correct usernames

═══════════════════════════════════════════════════════════════════
🎉 KẾT LUẬN
═══════════════════════════════════════════════════════════════════

Hệ thống User Authentication đã được triển khai HOÀN CHỈNH với:

✅ Login/Register đầy đủ tính năng
✅ UI/UX chuyên nghiệp, thân thiện
✅ Bảo mật tốt với access control
✅ Server tracking theo username
✅ Hỗ trợ multi-user
✅ Code clean, dễ maintain

═══════════════════════════════════════════════════════════════════

📧 Contact: support@fileshare.com
📅 Version: 2.0 with User Authentication
📝 Date: October 16, 2025

═══════════════════════════════════════════════════════════════════
