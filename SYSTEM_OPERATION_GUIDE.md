# 📖 MÔ TẢ CHI TIẾT HOẠT ĐỘNG HỆ THỐNG FILE SHARING

## 📋 MỤC LỤC
1. [Tổng quan hệ thống](#1-tổng-quan-hệ-thống)
2. [Kiến trúc hệ thống](#2-kiến-trúc-hệ-thống)
3. [Các thành phần chính](#3-các-thành-phần-chính)
4. [Luồng hoạt động chi tiết](#4-luồng-hoạt-động-chi-tiết)
5. [Giao thức truyền thông](#5-giao-thức-truyền-thông)
6. [Cơ chế bảo mật](#6-cơ-chế-bảo-mật)

---

## 1. TỔNG QUAN HỆ THỐNG

### 🎯 Mục đích
Hệ thống chia sẻ file P2P (Peer-to-Peer) với Server làm trung gian điều phối, hỗ trợ:
- ✅ Xác thực người dùng (Authentication)
- ✅ Tìm kiếm file trên nhiều client
- ✅ Truyền file trực tiếp giữa 2 client
- ✅ Mã hóa file với RSA + AES

### 🏗️ Mô hình hoạt động
```
┌─────────────┐          ┌─────────────┐          ┌─────────────┐
│  CLIENT A   │◄────────►│   SERVER    │◄────────►│  CLIENT B   │
│  (Sender)   │          │ (Điều phối) │          │ (Receiver)  │
└─────────────┘          └─────────────┘          └─────────────┘
      │                         │                         │
      └─────────────────────────┴─────────────────────────┘
              File transfer trực tiếp (qua socket tạm)
```

**Đặc điểm:**
- **Server**: Không lưu trữ file, chỉ điều phối và chuyển tiếp yêu cầu
- **Client-to-Client**: File truyền trực tiếp giữa 2 client qua socket tạm thời
- **Mã hóa**: File được mã hóa trong quá trình truyền

---

## 2. KIẾN TRÚC HỆ THỐNG

### 📐 Sơ đồ kiến trúc tổng quát

```
┌─────────────────────────────────────────────────────────────────┐
│                          SERVER (Port 6002)                      │
├─────────────────────────────────────────────────────────────────┤
│  • ServerSocket (main port 6002)                                 │
│  • ExecutorService (thread pool)                                 │
│  • Map<String, ClientHandler> connectedClients                   │
│  • Map<String, UserAccount> userAccounts                         │
│  • Map<String, PublicKey> clientPublicKeys                       │
│                                                                   │
│  ┌─────────────────────────────────────────────────────────┐   │
│  │  ClientHandler (cho mỗi client kết nối)                  │   │
│  │  • Socket clientSocket                                    │   │
│  │  • BufferedReader reader / PrintWriter writer            │   │
│  │  • String sharedFolder                                    │   │
│  │  • List<String> availableFiles                           │   │
│  │  • boolean authenticated                                  │   │
│  │  • String username                                        │   │
│  └─────────────────────────────────────────────────────────┘   │
└─────────────────────────────────────────────────────────────────┘
                              ▲  ▼
                              │  │  TCP Socket (port 6002)
                              │  │
┌─────────────────────────────┴──┴─────────────────────────────────┐
│                         CLIENT                                    │
├───────────────────────────────────────────────────────────────────┤
│  • Socket socket (kết nối server port 6002)                       │
│  • BufferedReader reader / PrintWriter writer                     │
│  • String sharedFolder (folder chia sẻ)                           │
│  • Map<String, String> availableClients (danh sách client)        │
│  • KeyPair rsaKeyPair (RSA 2048-bit)                             │
│  • String encryptedAesKey (AES key được mã hóa)                  │
│  • boolean isAuthenticated                                        │
│  • String loggedInUsername                                        │
│                                                                   │
│  ┌─────────────────────────────────────────────────────────┐    │
│  │  GUI Components                                           │    │
│  │  • Connection Panel (kết nối server)                     │    │
│  │  • Folder Setup Panel (chọn folder chia sẻ)             │    │
│  │  • Search Panel (tìm kiếm file)                          │    │
│  │  • Log Area (hiển thị log)                              │    │
│  └─────────────────────────────────────────────────────────┘    │
└───────────────────────────────────────────────────────────────────┘
```

---

## 3. CÁC THÀNH PHẦN CHÍNH

### 🖥️ SERVER

#### 3.1. Thành phần chính
```java
public class nguyenleviethoang_server {
    // Port lắng nghe
    private static final int PORT = 6002;
    
    // Socket chính
    private ServerSocket serverSocket;
    
    // Quản lý kết nối
    private Map<String, ClientHandler> connectedClients;
    private ExecutorService threadPool;
    
    // Xác thực
    private Map<String, UserAccount> userAccounts;
    
    // Mã hóa
    private Map<String, PublicKey> clientPublicKeys;
}
```

#### 3.2. ClientHandler (Inner Class)
Mỗi client kết nối có 1 ClientHandler riêng chạy trên thread pool:
```java
private class ClientHandler implements Runnable {
    private Socket clientSocket;
    private String clientId;              // Ban đầu: Client_timestamp
    private String username;              // Sau login: username
    private String sharedFolder;          // Folder đang chia sẻ
    private List<String> availableFiles;  // Danh sách file
    private boolean authenticated;        // Trạng thái đăng nhập
    
    @Override
    public void run() {
        // Xử lý message từ client trong vòng lặp
        while ((message = reader.readLine()) != null) {
            processMessage(message);
        }
    }
}
```

### 💻 CLIENT

#### 3.3. Thành phần chính
```java
public class nguyenleviethoang_client {
    // Kết nối server
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    
    // Xác thực
    private boolean isAuthenticated;
    private String loggedInUsername;
    
    // Chia sẻ file
    private String sharedFolder;
    private Map<String, String> availableClients;
    
    // Mã hóa
    private KeyPair rsaKeyPair;           // RSA 2048-bit
    private String encryptedAesKey;       // AES key đã mã hóa
    
    // Download
    private File downloadSaveFile;
    private long currentDownloadFileSize;
}
```

---

## 4. LUỒNG HOẠT ĐỘNG CHI TIẾT

### 🔐 4.1. AUTHENTICATION - Xác thực người dùng

```
┌──────────┐                                    ┌──────────┐
│ CLIENT A │                                    │  SERVER  │
└────┬─────┘                                    └────┬─────┘
     │                                                │
     │ ① Kết nối đến server (port 6002)              │
     │────────────────────────────────────────────►  │
     │                                                │ ② Tạo ClientHandler
     │                                                │    cho CLIENT A
     │  ③ AUTH_REQUIRED|Please login               │
     │ ◄────────────────────────────────────────────  │
     │                                                │
     │ ④ Hiển thị Login Dialog                       │
     │                                                │
     │ ⑤ LOGIN|username|password                     │
     │────────────────────────────────────────────►  │
     │                                                │ ⑥ handleLogin()
     │                                                │    - Kiểm tra userAccounts
     │                                                │    - authenticated = true
     │                                                │    - clientId = username
     │                                                │
     │  ⑦ LOGIN_SUCCESS|Full Name                   │
     │ ◄────────────────────────────────────────────  │
     │                                                │
     │ ⑧ isAuthenticated = true                      │
     │    statusLabel = "Connected as username"      │
     │    Enable buttons (Register, Search)          │
     │                                                │
     │ ⑨ Tạo RSA KeyPair (2048-bit)                 │
     │                                                │
     │ ⑩ PUBLIC_KEY|<base64_encoded_public_key>     │
     │────────────────────────────────────────────►  │
     │                                                │ ⑪ handlePublicKeyRegistration()
     │                                                │    clientPublicKeys.put(username, key)
     │                                                │
     └────────────────────────────────────────────────┘
```

**Chi tiết các bước:**

1. **Kết nối**: Client tạo Socket kết nối đến server port 6002
2. **ClientHandler**: Server tạo thread xử lý riêng cho client này
3. **Yêu cầu auth**: Server gửi `AUTH_REQUIRED` ngay sau khi kết nối
4. **Login Dialog**: Client hiển thị form đăng nhập
5. **Gửi thông tin**: Client gửi `LOGIN|username|password`
6. **Xác thực**: Server kiểm tra trong `userAccounts` map
7. **Thành công**: Server gửi `LOGIN_SUCCESS|Full Name`
8. **Cập nhật UI**: Client enable các nút chức năng
9. **Tạo RSA key**: Client tạo cặp khóa RSA 2048-bit
10. **Gửi Public Key**: Client gửi public key lên server
11. **Lưu trữ key**: Server lưu public key vào map

---

### 📁 4.2. FOLDER REGISTRATION - Đăng ký folder chia sẻ

```
┌──────────┐                                    ┌──────────┐
│ CLIENT A │                                    │  SERVER  │
└────┬─────┘                                    └────┬─────┘
     │                                                │
     │ ① User chọn folder qua Browse button          │
     │    (JFileChooser - DIRECTORIES_ONLY)          │
     │                                                │
     │ ② Click "Register Folder" button              │
     │                                                │
     │ ③ REGISTER_FOLDER|C:\MySharedFiles           │
     │────────────────────────────────────────────►  │
     │                                                │ ④ sharedFolder = path
     │                                                │    scanFiles()
     │                                                │    - folder.listFiles()
     │                                                │    - Quét tất cả files
     │                                                │    - availableFiles.add()
     │                                                │
     │  ⑤ FOLDER_REGISTERED|Success                 │
     │ ◄────────────────────────────────────────────  │
     │                                                │
     │ ⑥ Show success message                        │
     │    "Folder registered successfully!"          │
     │                                                │
     └────────────────────────────────────────────────┘
```

**Chi tiết các bước:**

1. **Browse**: User dùng JFileChooser chọn folder
2. **Register**: Click nút "Register Folder"
3. **Gửi path**: Client gửi `REGISTER_FOLDER|<đường dẫn folder>`
4. **Scan files**: Server quét tất cả file trong folder
   ```java
   File[] files = folder.listFiles();
   for (File file : files) {
       if (file.isFile()) {
           availableFiles.add(file.getName());
       }
   }
   ```
5. **Xác nhận**: Server gửi `FOLDER_REGISTERED|Success`
6. **Thông báo**: Client hiển thị dialog thành công

---

### 🔍 4.3. FILE SEARCH - Tìm kiếm file

```
┌──────────┐     ┌──────────┐     ┌──────────┐     ┌──────────┐
│ CLIENT A │     │  SERVER  │     │ CLIENT B │     │ CLIENT C │
│(Tìm kiếm)│     │(Điều phối│     │(Có file) │     │(Có file) │
└────┬─────┘     └────┬─────┘     └────┬─────┘     └────┬─────┘
     │                 │                 │                 │
     │ ① User nhập tên file: "photo.jpg" │                 │
     │    Click "Search"                 │                 │
     │                 │                 │                 │
     │ ② SEARCH_FILE|photo.jpg          │                 │
     │────────────────►│                 │                 │
     │                 │ ③ handleFileSearch()              │
     │                 │    - Loop qua connectedClients    │
     │                 │    - Kiểm tra availableFiles      │
     │                 │                 │                 │
     │                 │ ④ Check CLIENT B                  │
     │                 │    availableFiles.contains()      │
     │                 │────────────────►│                 │
     │                 │                 │ ⑤ YES - có file │
     │                 │◄────────────────│                 │
     │                 │                 │                 │
     │                 │ ⑥ Check CLIENT C                  │
     │                 │────────────────────────────────────►│
     │                 │                                     │ ⑦ YES - có file
     │                 │◄────────────────────────────────────│
     │                 │                 │                 │
     │                 │ ⑧ Tạo response với danh sách     │
     │                 │    SEARCH_RESULT|FOUND|photo.jpg  │
     │                 │    |CLIENT_B:192.168.0.10         │
     │                 │    |CLIENT_C:192.168.0.11         │
     │                 │                 │                 │
     │  ⑨ Response    │                 │                 │
     │◄────────────────│                 │                 │
     │                 │                 │                 │
     │ ⑩ Hiển thị kết quả:               │                 │
     │    🖼️ File: photo.jpg            │                 │
     │    📝 Type: JPEG Image            │                 │
     │    Found on:                      │                 │
     │    • CLIENT_B (192.168.0.10)      │                 │
     │    • CLIENT_C (192.168.0.11)      │                 │
     │                 │                 │                 │
     └─────────────────┴─────────────────┴─────────────────┘
```

**Chi tiết các bước:**

1. **Input**: User nhập tên file và click Search
2. **Gửi request**: Client gửi `SEARCH_FILE|filename`
3. **Handle search**: Server xử lý tìm kiếm
4. **Loop clients**: Server duyệt qua tất cả client đã kết nối
5. **Check files**: Kiểm tra `availableFiles.contains(filename)`
6. **Collect results**: Thu thập danh sách client có file
7. **Build response**: Tạo message với format:
   ```
   SEARCH_RESULT|FOUND|filename|clientId1:ip1|clientId2:ip2|...
   ```
8. **Send back**: Gửi kết quả về client yêu cầu
9. **Display**: Client hiển thị danh sách với icon và type

---

### 📥 4.4. FILE DOWNLOAD - Tải file với mã hóa (QUAN TRỌNG NHẤT!)

Đây là luồng phức tạp nhất với 3 bên tham gia: CLIENT B (tải), SERVER (điều phối), CLIENT A (gửi)

```
┌──────────┐              ┌──────────┐              ┌──────────┐
│ CLIENT B │              │  SERVER  │              │ CLIENT A │
│(Receiver)│              │(Mediator)│              │ (Sender) │
└────┬─────┘              └────┬─────┘              └────┬─────┘
     │                          │                          │
     │ PHASE 1: DOWNLOAD REQUEST                           │
     │ ═══════════════════════════                         │
     │                          │                          │
     │ ① User chọn client & click Download                │
     │    JFileChooser - chọn nơi lưu file                │
     │    downloadSaveFile = selected location            │
     │                          │                          │
     │ ② DOWNLOAD_REQUEST|photo.jpg|CLIENT_A              │
     │─────────────────────────►│                          │
     │                          │ ③ handleDownloadRequest()│
     │                          │    - Get requester key   │
     │                          │    - Forward to sender   │
     │                          │                          │
     │                          │ ④ SEND_FILE_REQUEST|     │
     │                          │    photo.jpg|CLIENT_B|   │
     │                          │    <PUBLIC_KEY_B>        │
     │                          │─────────────────────────►│
     │                          │                          │
     │                          │                          │ ⑤ Show confirm dialog
     │                          │                          │    "CLIENT_B wants photo.jpg"
     │                          │                          │    User clicks YES
     │                          │                          │
     │                          │ ⑥ SEND_FILE|photo.jpg|   │
     │                          │    CLIENT_B|<PUBLIC_KEY> │
     │                          │◄─────────────────────────│
     │                          │                          │
     │                          │                          │
     │ PHASE 2: ENCRYPTION & SETUP                         │
     │ ═══════════════════════════                         │
     │                          │                          │
     │                          │                          │ ⑦ handleFileSend()
     │                          │                          │    a. Generate AES-128 key
     │                          │                          │       KeyGenerator.getInstance("AES")
     │                          │                          │       keyGen.init(128)
     │                          │                          │       aesKey = keyGen.generateKey()
     │                          │                          │
     │                          │                          │    b. Encrypt AES key with RSA
     │                          │                          │       rsaCipher.init(ENCRYPT, publicKeyB)
     │                          │                          │       encryptedKey = rsaCipher.doFinal(aesKey)
     │                          │                          │
     │                          │                          │    c. Create temp socket
     │                          │                          │       fileServerSocket = new ServerSocket(0)
     │                          │                          │       port = fileServerSocket.getLocalPort()
     │                          │                          │
     │                          │ ⑧ FILE_INCOMING|         │
     │                          │    photo.jpg|524288      │
     │                          │◄─────────────────────────│
     │  ⑨ Receive             │                          │
     │◄─────────────────────────│                          │
     │    currentDownloadFileSize = 524288                 │
     │                          │                          │
     │                          │ ⑩ ENCRYPTED_AES_KEY|     │
     │                          │    <base64_encoded>      │
     │                          │◄─────────────────────────│
     │  ⑪ Receive             │                          │
     │◄─────────────────────────│                          │
     │    encryptedAesKey = value                          │
     │                          │                          │
     │                          │ ⑫ FILE_TRANSFER_PORT|    │
     │                          │    50123                 │
     │                          │◄─────────────────────────│
     │  ⑬ Receive             │                          │
     │◄─────────────────────────│                          │
     │                          │                          │
     │                          │                          │
     │ PHASE 3: ENCRYPTED FILE TRANSFER                    │
     │ ════════════════════════════════                    │
     │                          │                          │
     │ ⑭ downloadEncryptedFileFromPort(50123)             │
     │    a. Decrypt AES key with RSA private key         │
     │       rsaCipher.init(DECRYPT, rsaKeyPair.getPrivate())│
     │       aesKeyBytes = rsaCipher.doFinal(encryptedKey)│
     │       aesKey = new SecretKeySpec(aesKeyBytes, "AES")│
     │                          │                          │
     │    b. Init AES cipher for decryption               │
     │       aesCipher.init(DECRYPT_MODE, aesKey)         │
     │                          │                          │
     │    c. Connect to file transfer port                │
     │       fileSocket = new Socket(host, 50123)         │
     │                          │                          │
     │ ⑮ Connect to port 50123 ────────────────────────── │
     │═══════════════════════════════════════════════════►│
     │                          │                          │ ⑯ Accept connection
     │                          │                          │    fileSocket = fileServerSocket.accept()
     │                          │                          │
     │                          │                          │ ⑰ Read & Encrypt file
     │                          │                          │    aesCipher.init(ENCRYPT, aesKey)
     │                          │                          │    while (read buffer from file) {
     │                          │                          │      encrypted = aesCipher.update(buffer)
     │                          │                          │      out.write(encrypted)
     │                          │                          │    }
     │                          │                          │    finalBlock = aesCipher.doFinal()
     │                          │                          │
     │ ⑱ Receive ENCRYPTED bytes ◄══════════════════════ │
     │    while ((bytesRead = in.read(buffer)) != -1) {   │
     │      decrypted = aesCipher.update(buffer, bytesRead)│
     │      fos.write(decrypted)  // Write DECRYPTED      │
     │      updateProgressBar()                            │
     │    }                       │                          │
     │    finalBlock = aesCipher.doFinal()                │
     │    fos.write(finalBlock)   │                          │
     │                          │                          │
     │                          │                          │ ⑲ Close file transfer socket
     │                          │                          │    fileSocket.close()
     │                          │                          │    fileServerSocket.close()
     │                          │                          │
     │                          │ ⑳ FILE_COMPLETE|         │
     │                          │    photo.jpg|524288      │
     │                          │◄─────────────────────────│
     │  ㉑ Receive             │                          │
     │◄─────────────────────────│                          │
     │    progressBar = 100%    │                          │
     │    Show "Download Complete!"                        │
     │                          │                          │
     └──────────────────────────┴──────────────────────────┘
```

**Chi tiết từng phase:**

#### PHASE 1: Download Request
- **Bước 1-2**: CLIENT B chọn nơi lưu và gửi `DOWNLOAD_REQUEST`
- **Bước 3**: Server lấy public key của CLIENT B
- **Bước 4**: Server forward request đến CLIENT A kèm public key
- **Bước 5**: CLIENT A hiển thị confirm dialog
- **Bước 6**: CLIENT A đồng ý, gửi `SEND_FILE` về server

#### PHASE 2: Encryption Setup
- **Bước 7a**: CLIENT A tạo random AES-128 key
- **Bước 7b**: CLIENT A mã hóa AES key bằng public key của CLIENT B
- **Bước 7c**: CLIENT A tạo ServerSocket tạm thời (port ngẫu nhiên)
- **Bước 8-13**: CLIENT A gửi 3 message qua server đến CLIENT B:
  - `FILE_INCOMING`: Thông tin file (tên, kích thước)
  - `ENCRYPTED_AES_KEY`: AES key đã mã hóa (chỉ CLIENT B decrypt được)
  - `FILE_TRANSFER_PORT`: Port socket tạm để truyền file

#### PHASE 3: Encrypted Transfer
- **Bước 14**: CLIENT B decrypt AES key bằng RSA private key của mình
- **Bước 15**: CLIENT B kết nối trực tiếp đến port tạm của CLIENT A
- **Bước 16**: CLIENT A accept connection
- **Bước 17**: CLIENT A đọc file, mã hóa từng block với AES, gửi encrypted data
- **Bước 18**: CLIENT B nhận encrypted data, decrypt on-the-fly, ghi vào file
- **Bước 19**: Đóng socket tạm
- **Bước 20-21**: CLIENT A gửi `FILE_COMPLETE` qua server

---

## 5. GIAO THỨC TRUYỀN THÔNG

### 📡 5.1. Message Format

Tất cả message giữa client-server đều có format:
```
COMMAND|param1|param2|param3|...
```

Sử dụng delimiter `|` để tách các phần.

### 📋 5.2. Danh sách Commands

#### A. Authentication Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `AUTH_REQUIRED` | Server → Client | `AUTH_REQUIRED|message` | Yêu cầu đăng nhập |
| `LOGIN` | Client → Server | `LOGIN|username|password` | Đăng nhập |
| `LOGIN_SUCCESS` | Server → Client | `LOGIN_SUCCESS|fullName` | Đăng nhập thành công |
| `LOGIN_FAILED` | Server → Client | `LOGIN_FAILED|error` | Đăng nhập thất bại |
| `REGISTER` | Client → Server | `REGISTER|user|pass|name|email` | Đăng ký tài khoản |
| `REGISTER_SUCCESS` | Server → Client | `REGISTER_SUCCESS|message` | Đăng ký thành công |
| `REGISTER_FAILED` | Server → Client | `REGISTER_FAILED|error` | Đăng ký thất bại |

#### B. Encryption Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `PUBLIC_KEY` | Client → Server | `PUBLIC_KEY|<base64_key>` | Gửi RSA public key |
| `PUBLIC_KEY_REGISTERED` | Server → Client | `PUBLIC_KEY_REGISTERED` | Xác nhận đã lưu key |

#### C. File Sharing Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `REGISTER_FOLDER` | Client → Server | `REGISTER_FOLDER|path` | Đăng ký folder chia sẻ |
| `FOLDER_REGISTERED` | Server → Client | `FOLDER_REGISTERED|Success` | Xác nhận đã đăng ký |

#### D. Search Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `SEARCH_FILE` | Client → Server | `SEARCH_FILE|filename` | Tìm kiếm file |
| `SEARCH_RESULT` | Server → Client | `SEARCH_RESULT|FOUND\|NOT_FOUND|filename|clientId:ip|...` | Kết quả tìm kiếm |

#### E. Download Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `DOWNLOAD_REQUEST` | Client B → Server | `DOWNLOAD_REQUEST|filename|targetClientId` | Yêu cầu tải file |
| `SEND_FILE_REQUEST` | Server → Client A | `SEND_FILE_REQUEST|filename|requesterClientId|publicKey` | Yêu cầu gửi file |
| `SEND_FILE` | Client A → Server | `SEND_FILE|filename|requesterClientId|publicKey` | Đồng ý gửi file |

#### F. File Transfer Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `FILE_INCOMING` | Server → Client B | `FILE_INCOMING|filename|fileSize` | Thông báo file sắp đến |
| `ENCRYPTED_AES_KEY` | Server → Client B | `ENCRYPTED_AES_KEY|<base64_encrypted_key>` | Gửi AES key đã mã hóa |
| `FILE_TRANSFER_PORT` | Server → Client B | `FILE_TRANSFER_PORT|port` | Thông báo port truyền file |
| `FILE_COMPLETE` | Server → Client B | `FILE_COMPLETE|filename|actualSize` | File đã truyền xong |

#### G. Error Commands
| Command | Direction | Format | Mô tả |
|---------|-----------|--------|-------|
| `ERROR` | Server → Client | `ERROR|message` | Lỗi chung |
| `DOWNLOAD_ERROR` | Server → Client | `DOWNLOAD_ERROR|message` | Lỗi khi tải file |

---

## 6. CƠ CHẾ BẢO MẬT

### 🔐 6.1. Hybrid Encryption (RSA + AES)

Hệ thống sử dụng **Hybrid Encryption** kết hợp ưu điểm của cả RSA và AES:

```
┌─────────────────────────────────────────────────────────────────┐
│                    HYBRID ENCRYPTION FLOW                        │
└─────────────────────────────────────────────────────────────────┘

  CLIENT A (Sender)                          CLIENT B (Receiver)
┌─────────────────────┐                    ┌─────────────────────┐
│ RSA KeyPair         │                    │ RSA KeyPair         │
│ • Private Key A     │                    │ • Private Key B     │
│ • Public Key A      │                    │ • Public Key B      │
└─────────────────────┘                    └─────────────────────┘
          │                                           │
          │ ① Public Key B được gửi qua server       │
          │◄──────────────────────────────────────────│
          │                                           │
          ▼                                           │
┌─────────────────────┐                              │
│ ② Generate Random   │                              │
│    AES-128 Key      │                              │
│    (Symmetric)      │                              │
└─────────────────────┘                              │
          │                                           │
          ▼                                           │
┌─────────────────────┐                              │
│ ③ Encrypt AES Key   │                              │
│    with Public Key B│                              │
│    (RSA Encryption) │                              │
└─────────────────────┘                              │
          │                                           │
          │ ④ Send Encrypted AES Key                 │
          │──────────────────────────────────────────►│
          │                                           │
          ▼                                           ▼
┌─────────────────────┐                    ┌─────────────────────┐
│ ⑤ Encrypt File Data │                    │ ⑥ Decrypt AES Key   │
│    with AES Key     │                    │    with Private Key B│
│    (Fast!)          │                    │    (RSA Decryption) │
└─────────────────────┘                    └─────────────────────┘
          │                                           │
          │ ⑦ Send Encrypted File Data (binary)      │
          │══════════════════════════════════════════►│
          │                                           │
          │                                           ▼
          │                              ┌─────────────────────┐
          │                              │ ⑧ Decrypt File Data │
          │                              │    with AES Key     │
          │                              │    (On-the-fly!)    │
          │                              └─────────────────────┘
          │                                           │
          │                                           ▼
          │                              ┌─────────────────────┐
          │                              │ ⑨ Write Decrypted   │
          │                              │    File to Disk     │
          │                              └─────────────────────┘
```

### 📊 6.2. Chi tiết kỹ thuật

#### A. RSA (Asymmetric Encryption)
```java
// CLIENT: Tạo RSA Key Pair 2048-bit
KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
keyGen.initialize(2048);
rsaKeyPair = keyGen.generateKeyPair();

// Public Key được gửi lên server
PublicKey publicKey = rsaKeyPair.getPublic();
String publicKeyStr = Base64.getEncoder().encodeToString(publicKey.getEncoded());
writer.println("PUBLIC_KEY|" + publicKeyStr);
```

**Đặc điểm RSA:**
- ✅ **Bảo mật cao**: 2048-bit rất khó bẻ khóa
- ✅ **Asymmetric**: Public key công khai, Private key bí mật
- ❌ **Chậm**: Không phù hợp mã hóa file lớn
- ✅ **Sử dụng**: Chỉ mã hóa AES key (nhỏ, 128-bit = 16 bytes)

#### B. AES (Symmetric Encryption)
```java
// SENDER: Tạo random AES key
KeyGenerator keyGen = KeyGenerator.getInstance("AES");
keyGen.init(128);
SecretKey aesKey = keyGen.generateKey();

// Mã hóa file data
Cipher aesCipher = Cipher.getInstance("AES");
aesCipher.init(Cipher.ENCRYPT_MODE, aesKey);

while ((bytesRead = fis.read(buffer)) != -1) {
    byte[] encryptedBlock = aesCipher.update(buffer, 0, bytesRead);
    out.write(encryptedBlock);
}
byte[] finalBlock = aesCipher.doFinal();
out.write(finalBlock);
```

```java
// RECEIVER: Decrypt file data
Cipher aesCipher = Cipher.getInstance("AES");
aesCipher.init(Cipher.DECRYPT_MODE, aesKey);

while ((bytesRead = in.read(buffer)) != -1) {
    byte[] decryptedBlock = aesCipher.update(buffer, 0, bytesRead);
    fos.write(decryptedBlock);  // Ghi trực tiếp decrypted data
}
byte[] finalBlock = aesCipher.doFinal();
fos.write(finalBlock);
```

**Đặc điểm AES:**
- ✅ **Rất nhanh**: Phù hợp mã hóa file lớn
- ✅ **Symmetric**: Cùng 1 key để encrypt và decrypt
- ✅ **An toàn**: AES-128 là chuẩn công nghiệp
- ✅ **Sử dụng**: Mã hóa toàn bộ file data

### 🔒 6.3. Tại sao dùng Hybrid?

| Tình huống | Chỉ dùng RSA | Chỉ dùng AES | Hybrid (RSA + AES) |
|------------|--------------|--------------|---------------------|
| **Bảo mật key** | ✅ Public/Private | ❌ Phải gửi key qua mạng | ✅ AES key được mã hóa RSA |
| **Tốc độ** | ❌ Rất chậm với file lớn | ✅ Rất nhanh | ✅ Nhanh (chỉ RSA cho key) |
| **Giới hạn size** | ❌ Chỉ mã hóa data < 245 bytes | ✅ Không giới hạn | ✅ Không giới hạn |
| **Độ an toàn** | ✅ Cao | ❌ Nếu key bị lộ | ✅ Cao nhất |

### 🛡️ 6.4. Mức độ bảo mật

```
┌─────────────────────────────────────────────────────────────────┐
│                    SECURITY LAYERS                               │
├─────────────────────────────────────────────────────────────────┤
│                                                                  │
│  Layer 1: USER AUTHENTICATION                                   │
│  ├─ Username/Password verification                              │
│  ├─ Session-based authentication                                │
│  └─ Tất cả command yêu cầu authenticated = true                 │
│                                                                  │
│  Layer 2: PUBLIC KEY EXCHANGE                                   │
│  ├─ Mỗi client có RSA KeyPair riêng (2048-bit)                 │
│  ├─ Public key được gửi an toàn qua authenticated session      │
│  └─ Server làm trung gian trusted third-party                   │
│                                                                  │
│  Layer 3: AES KEY ENCRYPTION                                    │
│  ├─ Random AES key cho MỖI file transfer                       │
│  ├─ AES key được mã hóa bằng RSA public key của receiver       │
│  └─ Chỉ receiver (có private key) mới decrypt được             │
│                                                                  │
│  Layer 4: FILE DATA ENCRYPTION                                  │
│  ├─ Toàn bộ file data được mã hóa AES-128                      │
│  ├─ Encryption on-the-fly (không lưu file tạm)                 │
│  ├─ Stream processing (memory efficient)                        │
│  └─ Final block với doFinal() để đảm bảo integrity            │
│                                                                  │
│  Layer 5: SECURE FILE TRANSFER                                  │
│  ├─ Temporary dedicated socket (ngẫu nhiên port)               │
│  ├─ Direct peer-to-peer connection                              │
│  ├─ Socket đóng ngay sau khi transfer xong                     │
│  └─ Không lưu encrypted data trên disk                         │
│                                                                  │
└─────────────────────────────────────────────────────────────────┘
```

### 🔑 6.5. Key Management

```
SERVER Storage:
┌────────────────────────────────────────────────────┐
│ Map<String, PublicKey> clientPublicKeys            │
│ ├─ "user1" → RSA Public Key 2048-bit (X.509)     │
│ ├─ "user2" → RSA Public Key 2048-bit (X.509)     │
│ └─ "user3" → RSA Public Key 2048-bit (X.509)     │
│                                                    │
│ ⚠️  Server KHÔNG BAO GIỜ có Private Key của client│
└────────────────────────────────────────────────────┘

CLIENT Storage:
┌────────────────────────────────────────────────────┐
│ KeyPair rsaKeyPair                                 │
│ ├─ Private Key (BÍ MẬT - không bao giờ gửi đi)   │
│ └─ Public Key (công khai - gửi lên server)       │
│                                                    │
│ String encryptedAesKey (temporary)                 │
│ └─ Chỉ lưu khi đang download, clear sau khi xong │
└────────────────────────────────────────────────────┘
```

---

## 7. ĐẶC ĐIỂM KỸ THUẬT

### ⚡ 7.1. Performance

#### A. Multi-threading
```
SERVER:
┌─────────────────────────────────────────────────┐
│ Main Thread (Accept connections)                │
│   └─► ExecutorService (Thread Pool)            │
│        ├─► ClientHandler Thread 1 (User1)      │
│        ├─► ClientHandler Thread 2 (User2)      │
│        ├─► ClientHandler Thread 3 (User3)      │
│        └─► ...                                  │
└─────────────────────────────────────────────────┘

CLIENT:
┌─────────────────────────────────────────────────┐
│ Main Thread (GUI Event Dispatch Thread)         │
│   ├─► Server Listener Thread (đọc message)     │
│   └─► File Download Thread (download file)     │
│        └─► On-the-fly decryption               │
└─────────────────────────────────────────────────┘
```

#### B. Memory Efficiency
- **Stream Processing**: Đọc/ghi file theo buffer 8192 bytes
- **No Temp Files**: Không lưu file tạm khi mã hóa/giải mã
- **On-the-fly**: Decrypt ngay khi nhận data, ghi trực tiếp vào file

#### C. Network Optimization
- **Dedicated Socket**: File transfer dùng socket riêng (không block command channel)
- **Direct P2P**: File không qua server, truyền trực tiếp giữa 2 client
- **Progress Tracking**: Update progress bar mỗi 50KB

### 🔄 7.2. Concurrency Control

```java
// SERVER: Thread-safe collections
private Map<String, ClientHandler> connectedClients = new ConcurrentHashMap<>();
private Map<String, UserAccount> userAccounts = new ConcurrentHashMap<>();
private Map<String, PublicKey> clientPublicKeys = new ConcurrentHashMap<>();

// GUI Updates: Luôn chạy trên EDT
SwingUtilities.invokeLater(() -> {
    // Update GUI components
});
```

### 📊 7.3. Scalability

| Thành phần | Giới hạn | Ghi chú |
|------------|----------|---------|
| **Max Clients** | Không giới hạn cứng | Phụ thuộc thread pool và memory |
| **File Size** | Không giới hạn | Stream processing, chỉ phụ thuộc disk space |
| **Concurrent Downloads** | Multiple | Mỗi download dùng thread và socket riêng |
| **Search Speed** | O(N × M) | N = số client, M = số file/client |

---

## 8. ERROR HANDLING

### ⚠️ 8.1. Xử lý lỗi

```
┌─────────────────────────────────────────────────────────────────┐
│                    ERROR HANDLING FLOW                           │
└─────────────────────────────────────────────────────────────────┘

Level 1: CONNECTION ERRORS
├─ Socket connection failed
│  └─► Show error dialog: "Cannot connect to server"
├─ Server not responding
│  └─► Reconnect mechanism (manual)
└─ Connection lost during operation
   └─► Clean up resources, reset UI state

Level 2: AUTHENTICATION ERRORS
├─ Invalid credentials
│  └─► Show "LOGIN_FAILED" dialog, allow retry
├─ Session timeout
│  └─► Request re-authentication
└─ Duplicate username
   └─► Show "REGISTER_FAILED" dialog

Level 3: FILE OPERATION ERRORS
├─ File not found
│  └─► Log error, notify user
├─ Permission denied
│  └─► Show error dialog with details
├─ Disk full
│  └─► Abort download, show error
└─ Invalid file path
   └─► Validate before operation

Level 4: ENCRYPTION ERRORS
├─ Public key not found
│  └─► Log error, request key re-registration
├─ Decryption failed
│  └─► Log error, abort download
└─ Key generation failed
   └─► Log error, restart application

Level 5: NETWORK ERRORS
├─ Port already in use
│  └─► Retry with different port (automatic)
├─ Transfer interrupted
│  └─► Clean up, reset progress bar
└─ Timeout
   └─► Log error, allow retry
```

### 🛠️ 8.2. Logging

Hệ thống có logging chi tiết trên cả client và server:

```java
// Format: [Timestamp] Message
logMessage(">>> " + clientId + " - Detailed operation");
logMessage(">>> ERROR: Error description");
logMessage(">>> SUCCESS: Operation completed");
```

Tất cả log hiển thị trong GUI (JTextArea) và có thể export.

---

## 9. SEQUENCE DIAGRAMS TỔNG HỢP

### 📊 9.1. Complete End-to-End Flow

```
USER A (Sender)          CLIENT A              SERVER           CLIENT B          USER B (Receiver)
     │                       │                     │                 │                   │
     │ ① Start application   │                     │                 │                   │
     ├──────────────────────►│                     │                 │                   │
     │                       │ ② Connect           │                 │                   │
     │                       ├────────────────────►│                 │                   │
     │                       │                     │ ③ ClientHandler │                   │
     │                       │◄────────────────────┤                 │                   │
     │                       │ AUTH_REQUIRED       │                 │                   │
     │ ④ Login dialog        │                     │                 │                   │
     │◄──────────────────────┤                     │                 │                   │
     │ ⑤ Enter credentials   │                     │                 │                   │
     ├──────────────────────►│ LOGIN               │                 │                   │
     │                       ├────────────────────►│                 │                   │
     │                       │                     │ ⑥ Verify        │                   │
     │                       │ LOGIN_SUCCESS       │                 │                   │
     │                       │◄────────────────────┤                 │                   │
     │                       │ ⑦ Generate RSA      │                 │                   │
     │                       │ PUBLIC_KEY          │                 │                   │
     │                       ├────────────────────►│                 │                   │
     │                       │                     │ ⑧ Store key     │                   │
     │ ⑨ Browse folder       │                     │                 │                   │
     ├──────────────────────►│                     │                 │                   │
     │ ⑩ Register folder     │ REGISTER_FOLDER     │                 │                   │
     ├──────────────────────►├────────────────────►│                 │                   │
     │                       │                     │ ⑪ Scan files    │                   │
     │                       │ FOLDER_REGISTERED   │                 │                   │
     │                       │◄────────────────────┤                 │                   │
     │ ⑫ Share files ready   │                     │                 │                   │
     │                       │                     │                 │ (USER B starts)   │
     │                       │                     │                 │◄──────────────────┤
     │                       │                     │◄────────────────┤ ⑬ Connect & Login │
     │                       │                     ├────────────────►│                   │
     │                       │                     │                 │ ⑭ Enter filename  │
     │                       │                     │ SEARCH_FILE     │◄──────────────────┤
     │                       │                     │◄────────────────┤                   │
     │                       │◄────Check files─────┤                 │                   │
     │                       ├────Has file────────►│                 │                   │
     │                       │                     ├────SEARCH_RESULT────────────────────►│
     │                       │                     │                 │ ⑮ Select & Download│
     │                       │                     │ DOWNLOAD_REQUEST│◄──────────────────┤
     │                       │ SEND_FILE_REQUEST   │◄────────────────┤                   │
     │                       │◄────────────────────┤                 │                   │
     │ ⑯ Approve dialog      │                     │                 │                   │
     │◄──────────────────────┤                     │                 │                   │
     │ ⑰ YES                 │                     │                 │                   │
     ├──────────────────────►│ SEND_FILE           │                 │                   │
     │                       ├────────────────────►│                 │                   │
     │                       │ ⑱ Gen AES key       │ FILE_INCOMING   │                   │
     │                       │    Encrypt with RSA │────────────────►│                   │
     │                       │    Create socket    │ ENCRYPTED_AES_KEY│                  │
     │                       │                     ├────────────────►│                   │
     │                       │                     │ FILE_TRANSFER_PORT│                 │
     │                       │                     ├────────────────►│                   │
     │                       │                     │                 │ ⑲ Decrypt AES key │
     │                       │◄══════════════ENCRYPTED FILE═══════════┤                   │
     │                       │ ⑳ Encrypt & Send    │                 │ ㉑ Decrypt & Save │
     │                       ├══════════════════════════════════════►│                   │
     │                       │                     │ FILE_COMPLETE   │                   │
     │                       │                     ├────────────────►│ ㉒ Download done  │
     │                       │                     │                 ├──────────────────►│
     └───────────────────────┴─────────────────────┴─────────────────┴───────────────────┘
```

---

## 10. TÓM TẮT & KẾT LUẬN

### ✨ 10.1. Điểm mạnh của hệ thống

1. **🔐 Bảo mật cao**
   - Hybrid encryption (RSA 2048-bit + AES 128-bit)
   - Authentication bắt buộc
   - Private key không bao giờ rời khỏi client
   - Random AES key cho mỗi file transfer

2. **⚡ Hiệu năng tốt**
   - Multi-threading (server thread pool, client async)
   - Stream processing (không lưu file tạm)
   - Direct P2P transfer (không qua server)
   - On-the-fly encryption/decryption

3. **🎯 Kiến trúc rõ ràng**
   - Server làm trung gian điều phối
   - Client-to-client direct transfer
   - Separation of concerns (command channel vs data channel)
   - Clear protocol definition

4. **📊 Scalability**
   - Hỗ trợ nhiều client đồng thời
   - Không giới hạn file size
   - Concurrent downloads
   - Thread-safe collections

5. **🖥️ User-friendly**
   - GUI Swing trực quan
   - Progress bar realtime
   - File type icons và descriptions
   - Detailed logging

### 🔄 10.2. Luồng hoạt động tổng quát

```
1. SETUP PHASE
   ├─ Server khởi động, lắng nghe port 6002
   ├─ Client A kết nối, đăng nhập, gửi public key
   ├─ Client A đăng ký folder chia sẻ
   ├─ Client B kết nối, đăng nhập, gửi public key
   └─ Cả 2 client đều ready

2. SEARCH PHASE
   ├─ Client B tìm kiếm file
   ├─ Server kiểm tra tất cả client
   ├─ Server trả về danh sách client có file
   └─ Client B chọn nguồn download

3. DOWNLOAD PHASE
   ├─ Client B gửi DOWNLOAD_REQUEST
   ├─ Server forward đến Client A (kèm public key B)
   ├─ Client A confirm và bắt đầu quá trình
   ├─ Client A tạo AES key, mã hóa với public key B
   ├─ Client A tạo socket tạm cho transfer
   ├─ Client A gửi encrypted AES key và port
   ├─ Client B decrypt AES key bằng private key
   ├─ Client B kết nối trực tiếp đến Client A
   ├─ Client A mã hóa file với AES, stream encrypted data
   ├─ Client B decrypt on-the-fly, ghi vào file
   └─ Transfer hoàn tất, đóng socket tạm

4. COMPLETION
   ├─ File saved successfully
   ├─ Progress bar 100%
   ├─ Cleanup resources
   └─ Ready cho operation tiếp theo
```

### 🎓 10.3. Kết luận

Đây là một hệ thống chia sẻ file P2P **hoàn chỉnh** với:
- ✅ Kiến trúc client-server-client rõ ràng
- ✅ Bảo mật mạnh mẽ với hybrid encryption
- ✅ Hiệu năng cao với multithreading và stream processing
- ✅ Giao diện thân thiện với người dùng
- ✅ Protocol được định nghĩa rõ ràng
- ✅ Error handling đầy đủ

**Điểm nổi bật:** Server chỉ làm trung gian điều phối, không lưu trữ file, không xem được nội dung file (vì đã mã hóa), đảm bảo privacy cao nhất cho người dùng.

---

## 📚 PHỤ LỤC

### A. Default User Accounts
```
Username: admin    | Password: admin123 | Role: Administrator
Username: user1    | Password: pass123  | Role: Regular User
Username: user2    | Password: pass456  | Role: Regular User
```

### B. Port Configuration
```
Main Server Port:  6002 (TCP)
File Transfer:     Random ephemeral port (assigned by OS)
```

### C. Supported File Types
- ✅ Tất cả các loại file (text, binary, image, video, audio, archive, etc.)
- ✅ Không giới hạn file size (chỉ phụ thuộc disk space)

### D. Encryption Specifications
```
RSA:
- Algorithm: RSA
- Key Size: 2048 bits
- Mode: ECB (for key encryption only)
- Padding: PKCS1Padding (default)

AES:
- Algorithm: AES
- Key Size: 128 bits
- Mode: ECB (default)
- Padding: PKCS5Padding (default)
```

---

**Document Version:** 1.0  
**Last Updated:** October 18, 2025  
**Author:** System Architecture Documentation  
**Project:** File Sharing System with Hybrid Encryption
