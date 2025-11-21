package senFile;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.List;
import java.util.concurrent.*;
import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.security.*;
import javax.crypto.*;
import java.util.Base64;

public class nguyenleviethoang_server extends JFrame {
    private static final int PORT = 6002;
    private ServerSocket serverSocket;
    private Map<String, ClientHandler> connectedClients;
    private JTextArea logArea;
    private JLabel statusLabel;
    private JLabel clientCountLabel;
    private boolean isRunning = false;
    private ExecutorService threadPool;
    
    // User authentication
    private Map<String, UserAccount> userAccounts;
    
    // RSA Public Keys storage (username -> PublicKey)
    private Map<String, PublicKey> clientPublicKeys;
    
    // File path for persistent storage
    private static final String USER_DATA_FILE = "users.dat";
    
    // Inner class for user account
    private static class UserAccount implements Serializable {
        private static final long serialVersionUID = 1L;
        String username;
        String password;
        String fullName;
        String email;
        
        public UserAccount(String username, String password, String fullName, String email) {
            this.username = username;
            this.password = password;
            this.fullName = fullName;
            this.email = email;
        }
    }
    
    public nguyenleviethoang_server() {
        connectedClients = new ConcurrentHashMap<>();
        threadPool = Executors.newCachedThreadPool();
        userAccounts = new ConcurrentHashMap<>();
        clientPublicKeys = new ConcurrentHashMap<>();
        loadUserAccounts();  // Load từ file trước
        initializeDefaultUsers();  // Thêm default users nếu chưa có
        initializeGUI();
    }
    
    // Khởi tạo tài khoản mặc định (chỉ thêm nếu chưa có)
    private void initializeDefaultUsers() {
        if (!userAccounts.containsKey("admin")) {
            userAccounts.put("admin", new UserAccount("admin", "admin123", "Administrator", "admin@fileshare.com"));
        }
        if (!userAccounts.containsKey("user1")) {
            userAccounts.put("user1", new UserAccount("user1", "pass123", "User One", "user1@test.com"));
        }
        if (!userAccounts.containsKey("user2")) {
            userAccounts.put("user2", new UserAccount("user2", "pass456", "User Two", "user2@test.com"));
        }
        // Lưu lại sau khi thêm default users
        saveUserAccounts();
    }
    
    // Load user accounts từ file
    private void loadUserAccounts() {
        File file = new File(USER_DATA_FILE);
        if (!file.exists()) {
            logMessage(">>> User data file not found. Starting with empty user list.");
            return;
        }
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            @SuppressWarnings("unchecked")
            Map<String, UserAccount> loadedAccounts = (Map<String, UserAccount>) ois.readObject();
            userAccounts.putAll(loadedAccounts);
            logMessage(">>> Loaded " + userAccounts.size() + " user accounts from file");
            
            // Log danh sách users
            for (String username : userAccounts.keySet()) {
                UserAccount acc = userAccounts.get(username);
                logMessage(">>>   - " + username + " (" + acc.fullName + ")");
            }
        } catch (Exception e) {
            logMessage(">>> ERROR loading user accounts: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    // Save user accounts vào file
    private void saveUserAccounts() {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(USER_DATA_FILE))) {
            oos.writeObject(new HashMap<>(userAccounts));
            logMessage(">>> Saved " + userAccounts.size() + " user accounts to file");
        } catch (Exception e) {
            logMessage(">>> ERROR saving user accounts: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void initializeGUI() {
        setTitle("File Sharing Server - TCP Forwarder");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(800, 600);
        setLocationRelativeTo(null);
        
        // Panel chính
        JPanel mainPanel = new JPanel(new BorderLayout());
        
        // Panel trên cùng - thông tin server
        JPanel topPanel = new JPanel(new GridLayout(3, 1));
        topPanel.setBorder(BorderFactory.createTitledBorder("Server Information"));
        
        statusLabel = new JLabel("Status: Stopped");
        statusLabel.setFont(new Font("Arial", Font.BOLD, 14));
        statusLabel.setForeground(Color.RED);
        
        clientCountLabel = new JLabel("Connected Clients: 0");
        clientCountLabel.setFont(new Font("Arial", Font.PLAIN, 12));
        
        JLabel portLabel = new JLabel("Port: " + PORT);
        portLabel.setFont(new Font("Arial", Font.PLAIN, 12));
        
        topPanel.add(statusLabel);
        topPanel.add(clientCountLabel);
        topPanel.add(portLabel);
        
        // Panel trung tâm - log area
        logArea = new JTextArea();
        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        logArea.setBackground(Color.BLACK);
        logArea.setForeground(Color.GREEN);
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Server Logs"));
        
        // Panel dưới cùng - control buttons
        JPanel bottomPanel = new JPanel(new FlowLayout());
        JButton startButton = new JButton("Start Server");
        JButton stopButton = new JButton("Stop Server");
        JButton clearLogButton = new JButton("Clear Log");
        
        startButton.addActionListener(e -> startServer());
        stopButton.addActionListener(e -> stopServer());
        clearLogButton.addActionListener(e -> logArea.setText(""));
        
        bottomPanel.add(startButton);
        bottomPanel.add(stopButton);
        bottomPanel.add(clearLogButton);
        
        mainPanel.add(topPanel, BorderLayout.NORTH);
        mainPanel.add(scrollPane, BorderLayout.CENTER);
        mainPanel.add(bottomPanel, BorderLayout.SOUTH);
        
        add(mainPanel);
        
        // Log khởi tạo
        logMessage("Server initialized. Ready to start on port " + PORT);
    }
    
    private void startServer() {
        if (isRunning) return;
        
        try {
            serverSocket = new ServerSocket(PORT);
            isRunning = true;
            
            statusLabel.setText("Status: Running");
            statusLabel.setForeground(Color.GREEN);
            
            
            logMessage("Server started on port " + PORT);
            logMessage("Waiting for client connections...");
            
            // Thread chính để accept connections
            Thread acceptThread = new Thread(() -> {
                while (isRunning) {
                    try {
                        Socket clientSocket = serverSocket.accept();
                        String clientId = "Client_" + System.currentTimeMillis();
                        
                        ClientHandler handler = new ClientHandler(clientSocket, clientId);
                        connectedClients.put(clientId, handler);
                        threadPool.execute(handler);
                        
                        logMessage("New client connected: " + clientId + " from " + 
                                 clientSocket.getInetAddress().getHostAddress());
                        updateClientCount();
                        
                    } catch (IOException e) {
                        if (isRunning) {
                            logMessage("Error accepting connection: " + e.getMessage());
                        }
                    }
                }
            });
            acceptThread.start();
            
        } catch (IOException e) {
            logMessage("Failed to start server: " + e.getMessage());
            statusLabel.setText("Status: Error");
            statusLabel.setForeground(Color.RED);
        }
    }
    
    private void stopServer() {
        if (!isRunning) return;
        
        isRunning = false;
        
        try {
            // Đóng tất cả client connections
            for (ClientHandler handler : connectedClients.values()) {
                handler.closeConnection();
            }
            connectedClients.clear();
            
            if (serverSocket != null && !serverSocket.isClosed()) {
                serverSocket.close();
            }
            
            threadPool.shutdown();
            
            statusLabel.setText("Status: Stopped");
            statusLabel.setForeground(Color.RED);
            updateClientCount();
            
            logMessage("Server stopped successfully");
            
        } catch (IOException e) {
            logMessage("Error stopping server: " + e.getMessage());
        }
    }
    
    private void logMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = new Date().toString();
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
    
    private void updateClientCount() {
        SwingUtilities.invokeLater(() -> {
            clientCountLabel.setText("Connected Clients: " + connectedClients.size());
        });
    }
    
    // Class xử lý từng client
    private class ClientHandler implements Runnable {
        private Socket clientSocket;
        private String clientId;
        private BufferedReader reader;
        private PrintWriter writer;
        private String sharedFolder = "";
        public List<String> availableFiles = new ArrayList<>();
        
        // Authentication
        private boolean authenticated = false;
        private String username = "";
        private String fullName = "";
        
        public ClientHandler(Socket socket, String id) {
            this.clientSocket = socket;
            this.clientId = id;
        }
        
        @Override
        public void run() {
            try {
                logMessage(">>> " + clientId + " - Initializing client handler");
                reader = new BufferedReader(new InputStreamReader(clientSocket.getInputStream()));
                writer = new PrintWriter(clientSocket.getOutputStream(), true);
                logMessage(">>> " + clientId + " - IO streams initialized successfully");
                
                // Yêu cầu authentication ngay khi kết nối
                writer.println("AUTH_REQUIRED|Please login to continue");
                writer.flush();
                logMessage(">>> " + clientId + " - Sent authentication requirement");
                
                String message;
                logMessage(">>> " + clientId + " - Starting message loop");
                while ((message = reader.readLine()) != null) {
                    logMessage(">>> " + clientId + " - Raw message received: '" + message + "'");
                    if (!message.trim().isEmpty()) {
                        processMessage(message);
                    } else {
                        logMessage(">>> " + clientId + " - Received empty message, ignoring");
                    }
                }
                logMessage(">>> " + clientId + " - Message loop ended (client disconnected)");
                
            } catch (IOException e) {
                logMessage(">>> " + clientId + " - Connection lost: " + e.getMessage());
                e.printStackTrace();
            } finally {
                logMessage(">>> " + clientId + " - Cleaning up connection");
                closeConnection();
                connectedClients.remove(clientId);
                if (!username.isEmpty()) {
                    connectedClients.remove(username);
                }
                updateClientCount();
                logMessage(">>> " + clientId + " - Client disconnected and cleaned up");
            }
        }
        
        private void processMessage(String message) {
            String[] parts = message.split("\\|");
            String command = parts[0];
            
            logMessage(">>> Received from " + clientId + ": " + message);
            logMessage(">>> Processing command: " + command + " with " + parts.length + " parts");
            
            switch (command) {
                case "PUBLIC_KEY":
                    if (parts.length > 1 && authenticated) {
                        handlePublicKeyRegistration(parts[1]);
                    }
                    break;
                    
                case "LOGIN":
                    if (parts.length > 2) {
                        handleLogin(parts[1], parts[2]);
                    }
                    break;
                    
                case "REGISTER":
                    if (parts.length > 4) {
                        handleRegister(parts[1], parts[2], parts[3], parts[4]);
                    }
                    break;
                    
                case "REGISTER_FOLDER":
                    if (!authenticated) {
                        writer.println("ERROR|Please login first");
                        break;
                    }
                    logMessage(">>> Processing REGISTER_FOLDER command");
                    if (parts.length > 1) {
                        sharedFolder = parts[1];
                        logMessage(">>> Setting shared folder to: " + sharedFolder);
                        scanFiles();
                        writer.println("FOLDER_REGISTERED|Success");
                        writer.flush();
                        logMessage(">>> " + username + " registered folder: " + sharedFolder);
                        logMessage(">>> Sent confirmation back to client");
                    } else {
                        logMessage(">>> ERROR: REGISTER_FOLDER command missing folder path");
                    }
                    break;
                    
                case "SEARCH_FILE":
                    if (!authenticated) {
                        writer.println("ERROR|Please login first");
                        break;
                    }
                    logMessage(">>> Processing SEARCH_FILE command");
                    if (parts.length > 1) {
                        String filename = parts[1];
                        logMessage(">>> Searching for filename: " + filename);
                        handleFileSearch(filename);
                    } else {
                        logMessage(">>> ERROR: SEARCH_FILE command missing filename");
                    }
                    break;
                    
                case "DOWNLOAD_REQUEST":
                    if (!authenticated) {
                        writer.println("ERROR|Please login first");
                        break;
                    }
                    logMessage(">>> Processing DOWNLOAD_REQUEST command");
                    if (parts.length > 2) {
                        String filename = parts[1];
                        String targetClientId = parts[2];
                        logMessage(">>> Download request: " + filename + " from " + targetClientId);
                        handleDownloadRequest(filename, targetClientId);
                    } else {
                        logMessage(">>> ERROR: DOWNLOAD_REQUEST command missing parameters");
                    }
                    break;
                    
                case "FILE_RESPONSE":
                    logMessage(">>> Processing FILE_RESPONSE command");
                    if (parts.length > 1) {
                        // Xử lý phản hồi tìm kiếm file
                        logMessage(">>> FILE_RESPONSE: " + parts[1]);
                    } else {
                        logMessage(">>> ERROR: FILE_RESPONSE command missing data");
                    }
                    break;
                    
                case "SEND_FILE":
                    logMessage(">>> Processing SEND_FILE command");
                    if (parts.length > 3) {
                        String filename = parts[1];
                        String requesterClientId = parts[2];
                        String publicKeyStr = parts[3];
                        logMessage(">>> Send file: " + filename + " to " + requesterClientId + " (encrypted)");
                        handleFileSend(filename, requesterClientId, publicKeyStr);
                    } else {
                        logMessage(">>> ERROR: SEND_FILE command missing parameters");
                    }
                    break;
                    
                default:
                    logMessage(">>> WARNING: Unknown command received: " + command);
                    break;
            }
        }
        
        private void scanFiles() {
            logMessage(">>> " + clientId + " - Starting file scan for folder: " + sharedFolder);
            availableFiles.clear();
            
            if (sharedFolder.isEmpty()) {
                logMessage(">>> ERROR: " + clientId + " - Shared folder is empty!");
                return;
            }
            
            File folder = new File(sharedFolder);
            logMessage(">>> " + clientId + " - Checking folder: " + folder.getAbsolutePath());
            logMessage(">>> " + clientId + " - Folder exists: " + folder.exists());
            logMessage(">>> " + clientId + " - Is directory: " + folder.isDirectory());
            
            if (folder.exists() && folder.isDirectory()) {
                File[] files = folder.listFiles();
                logMessage(">>> " + clientId + " - Found " + (files != null ? files.length : 0) + " items in folder");
                
                if (files != null) {
                    int fileCount = 0;
                    for (File file : files) {
                        if (file.isFile()) {
                            availableFiles.add(file.getName());
                            fileCount++;
                            logMessage(">>> " + clientId + " - Added file: " + file.getName() + " (size: " + file.length() + " bytes)");
                        } else {
                            logMessage(">>> " + clientId + " - Skipped (not a file): " + file.getName());
                        }
                    }
                    logMessage(">>> " + clientId + " - Total files added: " + fileCount);
                } else {
                    logMessage(">>> ERROR: " + clientId + " - Could not list files in folder");
                }
            } else {
                logMessage(">>> ERROR: " + clientId + " - Folder does not exist or is not a directory: " + sharedFolder);
            }
            
            logMessage(">>> " + clientId + " - Final file list (" + availableFiles.size() + " files): " + availableFiles.toString());
        }
        
        private void handleFileSearch(String filename) {
            logMessage(">>> " + clientId + " - Starting search for file: '" + filename + "'");
            logMessage(">>> Total connected clients: " + connectedClients.size());
            
            Map<String, String> foundClients = new HashMap<>();
            
            // Gửi yêu cầu tìm kiếm tới tất cả clients khác
            for (Map.Entry<String, ClientHandler> entry : connectedClients.entrySet()) {
                String otherClientId = entry.getKey();
                ClientHandler otherClient = entry.getValue();
                
                logMessage(">>> Checking client: " + otherClientId);
                
                if (!otherClientId.equals(clientId)) {
                    logMessage(">>> " + otherClientId + " - Available files count: " + otherClient.availableFiles.size());
                    logMessage(">>> " + otherClientId + " - File list: " + otherClient.availableFiles.toString());
                    
                    if (otherClient.hasFile(filename)) {
                        String clientIP = otherClient.clientSocket.getInetAddress().getHostAddress();
                        foundClients.put(otherClientId, clientIP);
                        logMessage(">>> FOUND: File '" + filename + "' exists on " + otherClientId + " (" + clientIP + ")");
                    } else {
                        logMessage(">>> NOT FOUND: File '" + filename + "' does not exist on " + otherClientId);
                    }
                } else {
                    logMessage(">>> Skipping requester client: " + otherClientId);
                }
            }
            
            // Gửi kết quả về client yêu cầu
            logMessage(">>> Search completed. Found on " + foundClients.size() + " clients");
            
            if (foundClients.isEmpty()) {
                String response = "SEARCH_RESULT|NOT_FOUND|" + filename;
                writer.println(response);
                writer.flush();
                logMessage(">>> Sent to " + clientId + ": " + response);
            } else {
                StringBuilder result = new StringBuilder("SEARCH_RESULT|FOUND|" + filename);
                for (Map.Entry<String, String> client : foundClients.entrySet()) {
                    result.append("|").append(client.getKey()).append(":").append(client.getValue());
                }
                String response = result.toString();
                writer.println(response);
                writer.flush();
                logMessage(">>> Sent to " + clientId + ": " + response);
            }
        }
        
        private boolean hasFile(String filename) {
            return availableFiles.contains(filename);
        }
        
        private void handleLogin(String user, String pass) {
            logMessage(">>> Login attempt - Username: " + user);
            
            UserAccount account = userAccounts.get(user);
            if (account != null && account.password.equals(pass)) {
                authenticated = true;
                username = user;
                fullName = account.fullName;
                
                // Cập nhật clientId thành username
                connectedClients.remove(clientId);
                clientId = username;
                connectedClients.put(username, this);
                
                writer.println("LOGIN_SUCCESS|" + fullName);
                writer.flush();
                logMessage(">>> LOGIN SUCCESS: " + username + " (" + fullName + ")");
            } else {
                writer.println("LOGIN_FAILED|Invalid username or password");
                writer.flush();
                logMessage(">>> LOGIN FAILED: " + user);
            }
        }
        
        private void handleRegister(String user, String pass, String name, String email) {
            logMessage(">>> Registration attempt - Username: " + user);
            
            if (userAccounts.containsKey(user)) {
                writer.println("REGISTER_FAILED|Username already exists");
                writer.flush();
                logMessage(">>> REGISTER FAILED: Username " + user + " already exists");
            } else {
                UserAccount newAccount = new UserAccount(user, pass, name, email);
                userAccounts.put(user, newAccount);
                
                // Lưu vào file ngay sau khi đăng ký thành công
                saveUserAccounts();
                
                writer.println("REGISTER_SUCCESS|Account created successfully");
                writer.flush();
                logMessage(">>> REGISTER SUCCESS: " + user + " (" + name + ") - Saved to file");
            }
        }
        
        private void handlePublicKeyRegistration(String publicKeyStr) {
            try {
                // Decode Base64 public key
                byte[] keyBytes = Base64.getDecoder().decode(publicKeyStr);
                KeyFactory keyFactory = KeyFactory.getInstance("RSA");
                PublicKey publicKey = keyFactory.generatePublic(new java.security.spec.X509EncodedKeySpec(keyBytes));
                
                // Store public key with username
                clientPublicKeys.put(username, publicKey);
                
                writer.println("PUBLIC_KEY_REGISTERED|Success");
                writer.flush();
                logMessage(">>> PUBLIC KEY registered for: " + username);
            } catch (Exception e) {
                logMessage(">>> ERROR registering public key: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        private void handleDownloadRequest(String filename, String targetClientId) {
            logMessage(clientId + " requests to download '" + filename + "' from " + targetClientId);
            
            ClientHandler targetClient = connectedClients.get(targetClientId);
            if (targetClient != null) {
                // Lấy public key của requester để gửi cho sender
                PublicKey requesterPublicKey = clientPublicKeys.get(username);
                String publicKeyStr = "";
                if (requesterPublicKey != null) {
                    publicKeyStr = Base64.getEncoder().encodeToString(requesterPublicKey.getEncoded());
                }
                
                // Yêu cầu client có file gửi file với public key của requester
                targetClient.writer.println("SEND_FILE_REQUEST|" + filename + "|" + clientId + "|" + publicKeyStr);
                logMessage("Forwarded download request to " + targetClientId + " with public key");
            } else {
                writer.println("DOWNLOAD_ERROR|Client not available");
                logMessage("Target client " + targetClientId + " not found");
            }
        }

        
        private void handleFileSend(String filename, String requesterClientId, String publicKeyStr) {
            try {
                File file = new File(sharedFolder, filename);
                if (!file.exists()) {
                    logMessage(">>> ERROR: File not found: " + filename + " on " + clientId);
                    return;
                }
                ClientHandler requesterClient = connectedClients.get(requesterClientId);
                if (requesterClient == null) {
                    logMessage(">>> ERROR: Requester client " + requesterClientId + " not found");
                    return;
                }
                long fileSize = file.length();
                logMessage(">>> Preparing to send ENCRYPTED file: " + filename + " (" + fileSize + " bytes)");

                // === HYBRID ENCRYPTION: AES + RSA ===
                // 1. Generate random AES key for this file
                KeyGenerator keyGen = KeyGenerator.getInstance("AES");
                keyGen.init(128);
                javax.crypto.SecretKey aesKey = keyGen.generateKey();
                logMessage(">>> Generated AES key for file encryption");
                
                // 2. Encrypt AES key with RSA public key
                byte[] publicKeyBytes = Base64.getDecoder().decode(publicKeyStr);
                KeyFactory keyFactory = KeyFactory.getInstance("RSA");
                PublicKey publicKey = keyFactory.generatePublic(new java.security.spec.X509EncodedKeySpec(publicKeyBytes));
                
                Cipher rsaCipher = Cipher.getInstance("RSA");
                rsaCipher.init(Cipher.ENCRYPT_MODE, publicKey);
                byte[] encryptedAesKey = rsaCipher.doFinal(aesKey.getEncoded());
                String encryptedAesKeyStr = Base64.getEncoder().encodeToString(encryptedAesKey);
                logMessage(">>> Encrypted AES key with RSA public key");

                // Tạo ServerSocket tạm thời cho truyền file
                ServerSocket fileServerSocket = new ServerSocket(0);
                int filePort = fileServerSocket.getLocalPort();
                logMessage(">>> [FileTransfer-Encrypted] Created temp file transfer socket on port " + filePort);

                // Gửi thông báo FILE_INCOMING, AES KEY, và FILE_TRANSFER_PORT
                String fileInfoMsg = "FILE_INCOMING|" + filename + "|" + fileSize;
                String aesKeyMsg = "ENCRYPTED_AES_KEY|" + encryptedAesKeyStr;
                String portMsg = "FILE_TRANSFER_PORT|" + filePort;
                requesterClient.writer.println(fileInfoMsg);
                requesterClient.writer.println(aesKeyMsg);
                requesterClient.writer.println(portMsg);
                requesterClient.writer.flush();
                logMessage(">>> [FileTransfer-Encrypted] Sent file info and encrypted AES key");

                // Chờ client kết nối
                logMessage(">>> [FileTransfer-Encrypted] Waiting for client connection...");
                Socket fileSocket = fileServerSocket.accept();
                logMessage(">>> [FileTransfer-Encrypted] Client connected");

                // 3. Encrypt file data with AES and send
                Cipher aesCipher = Cipher.getInstance("AES");
                aesCipher.init(Cipher.ENCRYPT_MODE, aesKey);
                
                OutputStream out = fileSocket.getOutputStream();
                FileInputStream fis = new FileInputStream(file);
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalSent = 0;
                logMessage(">>> [FileTransfer-Encrypted] Start sending ENCRYPTED file data...");
                
                while ((bytesRead = fis.read(buffer)) != -1) {
                    // Mã hóa từng block với AES
                    byte[] encryptedBlock = aesCipher.update(buffer, 0, bytesRead);
                    if (encryptedBlock != null) {
                        out.write(encryptedBlock);
                        totalSent += encryptedBlock.length;
                    }
                    
                    if (totalSent % (50 * 1024) == 0) {
                        int progress = (int) ((fis.getChannel().position() * 100) / fileSize);
                        logMessage(">>> [FileTransfer-Encrypted] Encrypted and sent: " + progress + "%");
                    }
                }
                
                // Gửi final block
                byte[] finalBlock = aesCipher.doFinal();
                if (finalBlock != null && finalBlock.length > 0) {
                    out.write(finalBlock);
                    totalSent += finalBlock.length;
                }
                
                fis.close();
                out.flush();
                logMessage(">>> [FileTransfer-Encrypted] Encrypted file transfer completed. Total encrypted bytes: " + totalSent);
                fileSocket.close();
                fileServerSocket.close();
                logMessage(">>> [FileTransfer-Encrypted] Closed file transfer socket");

                // Gửi completion message
                String completeMsg = "FILE_COMPLETE|" + filename + "|" + totalSent;
                requesterClient.writer.println(completeMsg);
                requesterClient.writer.flush();
                logMessage(">>> [FileTransfer-Encrypted] SUCCESS: Encrypted file '" + filename + "' sent from " + clientId + " to " + requesterClientId);
            } catch (Exception e) {
                logMessage(">>> ERROR in encrypted file send: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        public void closeConnection() {
            try {
                if (reader != null) reader.close();
                if (writer != null) writer.close();
                if (clientSocket != null && !clientSocket.isClosed()) {
                    clientSocket.close();
                }
            } catch (IOException e) {
                logMessage("Error closing connection for " + clientId + ": " + e.getMessage());
            }
        }
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
            	UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());

            } catch (Exception e) {
                e.printStackTrace();
            }
            new nguyenleviethoang_server().setVisible(true);
        });
    }
}
