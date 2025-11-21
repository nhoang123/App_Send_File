# 📋 TÓM TẮT NHANH - HOẠT ĐỘNG HỆ THỐNG

## 🎯 MỤC ĐÍCH
Hệ thống chia sẻ file P2P với Server làm trung gian, hỗ trợ mã hóa RSA + AES.

---

## 🏗️ KIẾN TRÚC 3 TẦNG

```
┌─────────────┐         ┌─────────────┐         ┌─────────────┐
│  CLIENT A   │◄───────►│   SERVER    │◄───────►│  CLIENT B   │
│  (Sender)   │ Control │ (Mediator)  │ Control │ (Receiver)  │
│             │ Channel │             │ Channel │             │
│   Port: ?   │         │  Port: 6002 │         │   Port: ?   │
└──────┬──────┘         └─────────────┘         └──────┬──────┘
       │                                                 │
       │              Direct File Transfer               │
       │◄═══════════════════════════════════════════════►│
       └─────────────────────────────────────────────────┘
            Socket tạm (ephemeral port), encrypted
```

**Vai trò:**
- **SERVER**: Điều phối, chuyển tiếp request, lưu public key
- **CLIENT A**: Chia sẻ file, mã hóa và gửi
- **CLIENT B**: Tìm kiếm, tải file, giải mã

---

## 🔑 5 BƯỚC CHÍNH

### 1️⃣ AUTHENTICATION (Xác thực)
```
CLIENT → SERVER: LOGIN|username|password
SERVER → CLIENT: LOGIN_SUCCESS|Full Name
CLIENT → SERVER: PUBLIC_KEY|<RSA_2048_public_key>
```

### 2️⃣ REGISTER FOLDER (Đăng ký folder)
```
CLIENT A → SERVER: REGISTER_FOLDER|C:\MyFiles
SERVER: Scan files → availableFiles list
SERVER → CLIENT A: FOLDER_REGISTERED|Success
```

### 3️⃣ SEARCH FILE (Tìm kiếm)
```
CLIENT B → SERVER: SEARCH_FILE|photo.jpg
SERVER: Loop all clients, check availableFiles
SERVER → CLIENT B: SEARCH_RESULT|FOUND|photo.jpg|CLIENT_A:IP|...
```

### 4️⃣ REQUEST DOWNLOAD (Yêu cầu tải)
```
CLIENT B → SERVER: DOWNLOAD_REQUEST|photo.jpg|CLIENT_A
SERVER → CLIENT A: SEND_FILE_REQUEST|photo.jpg|CLIENT_B|<publickey_B>
CLIENT A: User confirms YES
CLIENT A → SERVER: SEND_FILE|photo.jpg|CLIENT_B|<publickey_B>
```

### 5️⃣ ENCRYPTED TRANSFER (Truyền mã hóa)
```
┌─────────────────────────────────────────────────────────────────┐
│ PHASE A: SETUP                                                  │
├─────────────────────────────────────────────────────────────────┤
│ CLIENT A:                                                       │
│   ① Generate random AES-128 key                                │
│   ② Encrypt AES key with RSA public key of CLIENT B           │
│   ③ Create ServerSocket(0) → Get random port (e.g., 50123)    │
│                                                                 │
│ SERVER → CLIENT B:                                             │
│   ① FILE_INCOMING|photo.jpg|524288                            │
│   ② ENCRYPTED_AES_KEY|<base64_encrypted_aes_key>              │
│   ③ FILE_TRANSFER_PORT|50123                                  │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ PHASE B: TRANSFER                                               │
├─────────────────────────────────────────────────────────────────┤
│ CLIENT B:                                                       │
│   ① Decrypt AES key with RSA private key                       │
│   ② Connect to CLIENT A port 50123                            │
│   ③ Receive encrypted data stream                             │
│   ④ Decrypt with AES on-the-fly                               │
│   ⑤ Write decrypted data to file                              │
│                                                                 │
│ CLIENT A:                                                       │
│   ① Accept connection from CLIENT B                            │
│   ② Read file → Encrypt with AES → Stream encrypted bytes     │
│   ③ Close socket after transfer                               │
└─────────────────────────────────────────────────────────────────┘

┌─────────────────────────────────────────────────────────────────┐
│ PHASE C: COMPLETION                                             │
├─────────────────────────────────────────────────────────────────┤
│ SERVER → CLIENT B: FILE_COMPLETE|photo.jpg|524288              │
│ CLIENT B: ProgressBar 100%, Show "Download Complete!"          │
└─────────────────────────────────────────────────────────────────┘
```

---

## 🔐 BẢO MẬT HYBRID

```
┌─────────────────────────────────────────────────────────────────┐
│                        ENCRYPTION FLOW                          │
└─────────────────────────────────────────────────────────────────┘

CLIENT A                                              CLIENT B
────────                                              ────────
                                                          │
  ① Generate AES-128 key (random)                        │
     KeyGenerator.getInstance("AES")                     │
     keyGen.init(128)                                    │
     SecretKey aesKey = keyGen.generateKey()            │
                                                          │
                                                          ▼
  ② Encrypt AES key with Public Key B                   Has Private Key B
     Cipher.getInstance("RSA")                           (never transmitted)
     cipher.init(ENCRYPT, publicKeyB)                    │
     encryptedKey = cipher.doFinal(aesKey)              │
                                                          │
  ③ Send encrypted AES key ───────────────────────────► │
                                                          │
                                                          ▼
  ④ Encrypt file with AES                              ⑤ Decrypt AES key
     Cipher.getInstance("AES")                             Cipher.getInstance("RSA")
     cipher.init(ENCRYPT, aesKey)                         cipher.init(DECRYPT, privateKeyB)
     encrypted = cipher.update(fileData)                  aesKey = cipher.doFinal(encryptedKey)
     │                                                     │
     │                                                     ▼
     ⑥ Stream encrypted data ═══════════════════════════► ⑦ Decrypt file
        out.write(encrypted)                                cipher.init(DECRYPT, aesKey)
                                                            decrypted = cipher.update(encrypted)
                                                            fos.write(decrypted)
                                                            │
                                                            ▼
                                                         ✅ ORIGINAL FILE
```

**Tại sao an toàn?**
- ✅ AES key chỉ tồn tại trong memory, không lưu disk
- ✅ AES key được mã hóa RSA, chỉ receiver decrypt được
- ✅ Private key không bao giờ rời khỏi client
- ✅ Random AES key cho mỗi file transfer
- ✅ Server không thấy được nội dung file

---

## 📡 PROTOCOL COMMANDS

### Authentication
```
LOGIN|username|password
LOGIN_SUCCESS|fullName
PUBLIC_KEY|<base64_encoded_key>
```

### File Sharing
```
REGISTER_FOLDER|<path>
FOLDER_REGISTERED|Success
```

### Search & Download
```
SEARCH_FILE|filename
SEARCH_RESULT|FOUND|filename|clientId:ip|...
DOWNLOAD_REQUEST|filename|targetClientId
SEND_FILE_REQUEST|filename|requesterClientId|publicKey
SEND_FILE|filename|requesterClientId|publicKey
```

### File Transfer
```
FILE_INCOMING|filename|fileSize
ENCRYPTED_AES_KEY|<base64_encrypted_key>
FILE_TRANSFER_PORT|port
FILE_COMPLETE|filename|actualSize
```

---

## ⚡ ĐIỂM NỔI BẬT

### 1. Multi-threading
```
SERVER:
├─ Main Thread (accept connections)
└─ Thread Pool
   ├─ ClientHandler 1 (User A)
   ├─ ClientHandler 2 (User B)
   └─ ClientHandler 3 (User C)

CLIENT:
├─ Main Thread (GUI EDT)
├─ Server Listener Thread (read messages)
└─ File Download Thread (download & decrypt)
```

### 2. Stream Processing
- Buffer size: 8192 bytes
- No temporary files
- On-the-fly encryption/decryption
- Memory efficient

### 3. Direct P2P Transfer
- File không đi qua server
- Temporary dedicated socket
- Random port assignment
- Close immediately after transfer

---

## 📊 DATA STRUCTURES

### Server Storage
```java
Map<String, ClientHandler> connectedClients;  // username → handler
Map<String, UserAccount> userAccounts;        // username → account
Map<String, PublicKey> clientPublicKeys;      // username → RSA public key
```

### ClientHandler Properties
```java
String clientId;              // username after login
String sharedFolder;          // folder path
List<String> availableFiles;  // list of file names
boolean authenticated;        // login status
```

### Client Properties
```java
KeyPair rsaKeyPair;                    // RSA 2048-bit keys
String encryptedAesKey;                // temporary encrypted AES key
File downloadSaveFile;                 // save location
Map<String, String> availableClients;  // clientId → IP
```

---

## 🔄 FLOW DIAGRAM (Simplified)

```
   START
     │
     ▼
┌─────────────┐
│ 1. Connect  │ Client → Server (port 6002)
└──────┬──────┘
       ▼
┌─────────────┐
│ 2. Login    │ Username + Password → Authenticated
└──────┬──────┘
       ▼
┌─────────────┐
│ 3. Gen Keys │ RSA 2048-bit → Send Public Key
└──────┬──────┘
       ▼
┌─────────────┐
│ 4. Register │ Share folder → Server scans files
└──────┬──────┘
       │
       ├───────────────────────────────────────┐
       │                                       │
       ▼                                       ▼
   CLIENT A                              CLIENT B
(Has file)                             (Wants file)
       │                                       │
       │                                       ▼
       │                              5. Search file
       │                                       │
       │                                       ▼
       │                              6. Request download
       │                                       │
       ▼◄──────────────────────────────────────┘
   7. Confirm send
       │
       ▼
   8. Generate AES key
       │
       ▼
   9. Encrypt AES key with RSA
       │
       ▼
   10. Create temp socket
       │
       ├───────► 11. Send encrypted key ───────►┐
       │                                         │
       │                                         ▼
       │                                    12. Decrypt key
       │                                         │
       │         13. Stream encrypted file       │
       ├═════════════════════════════════════════►
       │                                         │
       │                                         ▼
       │                                    14. Decrypt & save
       │                                         │
       ▼                                         ▼
   Close socket                             File saved ✅
       │                                         │
       └─────────────────┬───────────────────────┘
                         ▼
                      COMPLETE
```

---

## 💡 LƯU Ý QUAN TRỌNG

### Security
- ⚠️ Private key KHÔNG BAO GIỜ rời khỏi client
- ⚠️ AES key KHÔNG lưu trên disk
- ⚠️ File được mã hóa trong quá trình truyền
- ✅ Server không thể xem nội dung file

### Performance
- ✅ Multi-threading cho concurrent operations
- ✅ Stream processing cho file lớn
- ✅ Direct P2P cho transfer nhanh
- ✅ Progress bar realtime

### Reliability
- ✅ Thread-safe collections (ConcurrentHashMap)
- ✅ GUI updates trên EDT (SwingUtilities.invokeLater)
- ✅ Error handling đầy đủ
- ✅ Resource cleanup (finally blocks)

---

## 📝 QUICK REFERENCE

### Default Credentials
```
admin / admin123
user1 / pass123
user2 / pass456
```

### Ports
```
Server:        6002 (fixed)
File Transfer: Random ephemeral port
```

### Encryption
```
RSA:  2048-bit (key exchange)
AES:  128-bit (file data)
```

### Buffer Size
```
8192 bytes (8 KB)
```

---

**🎉 HỆ THỐNG SẴN SÀNG SỬ DỤNG!**

1. Chạy Server
2. Chạy Client A → Login → Register folder
3. Chạy Client B → Login → Search → Download
4. File được truyền mã hóa an toàn!
