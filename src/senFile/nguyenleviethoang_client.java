package senFile;

import java.io.*;
import java.net.*;
import java.util.*;
import javax.swing.*;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.security.*;
import javax.crypto.*;
import java.util.Base64;

public class nguyenleviethoang_client extends JFrame {
    private static final String SERVER_HOST = "192.168.1.9";
    private static final int SERVER_PORT = 6002;
    
    private Socket socket;
    private BufferedReader reader;
    private PrintWriter writer;
    private boolean isConnected = false;
    
    // GUI Components
    private JLabel statusLabel;
    private JTextField serverHostField;
    private JTextField serverPortField;
    private JButton connectButton;
    private JButton disconnectButton;
    
    private JTextField sharedFolderField;
    private JButton browseFolderButton;
    private JButton registerFolderButton;
    
    private JTextField searchField;
    private JButton searchButton;
    private JTextArea resultArea;
    private JList<String> clientList;
    private DefaultListModel<String> clientListModel;
    private JButton downloadButton;
    
    // New components for search results management
    private JTable searchResultsTable;
    private DefaultTableModel searchResultsModel;
    private JButton removeResultButton;
    private JButton clearAllResultsButton;
    
    private JTextArea logArea;
    private JTextArea folderInfoArea;
    private JProgressBar progressBar;
    
    private String currentSearchFile = "";
    private Map<String, String> availableClients = new HashMap<>();
    private File downloadSaveFile = null;
    private long currentDownloadFileSize = 0;
    
    // Authentication
    private boolean isAuthenticated = false;
    private String loggedInUsername = "";
    private String loggedInFullName = "";
    
    // Credentials storage file
    private static final String CREDENTIALS_FILE = "client_credentials.dat";
    
    // RSA Encryption for file transfer
    private KeyPair rsaKeyPair;
    private String encryptedAesKey; // To store encrypted AES key from sender
    
    // Structure to store search results
    private static class SearchResult {
        String filename;
        String searchTime;
        Map<String, String> availableClients;
        
        public SearchResult(String filename, String searchTime, Map<String, String> clients) {
            this.filename = filename;
            this.searchTime = searchTime;
            this.availableClients = new HashMap<>(clients);
        }
    }
    
    // Structure to store saved credentials
    private static class SavedCredentials implements Serializable {
        private static final long serialVersionUID = 1L;
        String username;
        String password;
        
        public SavedCredentials(String username, String password) {
            this.username = username;
            this.password = password;
        }
    }
    
    private java.util.List<SearchResult> searchHistory = new ArrayList<>();
    
    public nguyenleviethoang_client() {
        generateRSAKeyPair();
        initializeGUI();
        setupEventHandlers();
    }
    
    private void initializeGUI() {
        setTitle("File Sharing Client");
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setSize(900, 700);
        setLocationRelativeTo(null);
        
        // Panel chính
        JPanel mainPanel = new JPanel(new BorderLayout());
        
        // Panel trên cùng - Connection
        JPanel connectionPanel = createConnectionPanel();
        
        // Panel trung tâm - Tabs
        JTabbedPane tabbedPane = new JTabbedPane();
        tabbedPane.addTab("Folder Setup", createFolderPanel());
        tabbedPane.addTab("Search & Download", createSearchPanel());
        tabbedPane.addTab("Activity Log", createLogPanel());
        
        // Panel dưới cùng - Status
        JPanel statusPanel = createStatusPanel();
        
        mainPanel.add(connectionPanel, BorderLayout.NORTH);
        mainPanel.add(tabbedPane, BorderLayout.CENTER);
        mainPanel.add(statusPanel, BorderLayout.SOUTH);
        
        add(mainPanel);
    }
    
    private JPanel createConnectionPanel() {
        JPanel panel = new JPanel(new GridBagLayout());
        panel.setBorder(BorderFactory.createTitledBorder("Server Connection"));
        GridBagConstraints gbc = new GridBagConstraints();
        
        gbc.insets = new Insets(5, 5, 5, 5);
        
        // Server Host
        gbc.gridx = 0; gbc.gridy = 0;
        panel.add(new JLabel("Server Host:"), gbc);
        gbc.gridx = 1;
        serverHostField = new JTextField(SERVER_HOST, 15);
        panel.add(serverHostField, gbc);
        
        // Server Port
        gbc.gridx = 2; 
        panel.add(new JLabel("Port:"), gbc);
        gbc.gridx = 3;
        serverPortField = new JTextField(String.valueOf(SERVER_PORT), 8);
        panel.add(serverPortField, gbc);
        
        // Status
        gbc.gridx = 4;
        statusLabel = new JLabel("Status: Disconnected");
        statusLabel.setFont(new Font("Arial", Font.BOLD, 12));
        statusLabel.setForeground(Color.RED);
        panel.add(statusLabel, gbc);
        
        // Buttons
        gbc.gridx = 0; gbc.gridy = 1;
        connectButton = new JButton("Connect");
        panel.add(connectButton, gbc);
        
        gbc.gridx = 1;
        disconnectButton = new JButton("Disconnect");
        disconnectButton.setEnabled(false);
        panel.add(disconnectButton, gbc);
        
        return panel;
    }
    
    private JPanel createFolderPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        JPanel topPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        topPanel.setBorder(BorderFactory.createTitledBorder("Shared Folder Configuration"));
        
        topPanel.add(new JLabel("Shared Folder:"));
        sharedFolderField = new JTextField(30);
        topPanel.add(sharedFolderField);
        
        browseFolderButton = new JButton("Browse");
        topPanel.add(browseFolderButton);
        
        registerFolderButton = new JButton("Register Folder");
        registerFolderButton.setEnabled(false);
        topPanel.add(registerFolderButton);
        
        panel.add(topPanel, BorderLayout.NORTH);
        
        // File list area
        JTextArea folderInfoArea = new JTextArea(10, 40);
        folderInfoArea.setEditable(false);
        folderInfoArea.setBorder(BorderFactory.createTitledBorder("Folder Information"));
        folderInfoArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        panel.add(new JScrollPane(folderInfoArea), BorderLayout.CENTER);
        
        // Add reference to folderInfoArea for updates
        this.folderInfoArea = folderInfoArea;
        
        return panel;
    }
    
    private JPanel createSearchPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        // Search panel
        JPanel searchPanel = new JPanel(new FlowLayout(FlowLayout.LEFT));
        searchPanel.setBorder(BorderFactory.createTitledBorder("File Search"));
        
        searchPanel.add(new JLabel("Search for file:"));
        searchField = new JTextField(20);
        searchPanel.add(searchField);
        
        searchButton = new JButton("Search");
        searchButton.setEnabled(false);
        searchPanel.add(searchButton);
        
        panel.add(searchPanel, BorderLayout.NORTH);
        
        // Main results panel with 3 sections
        JPanel resultsPanel = new JPanel(new BorderLayout());
        
        // Top: Search History Table
        JPanel historyPanel = new JPanel(new BorderLayout());
        historyPanel.setBorder(BorderFactory.createTitledBorder("Search History"));
        
        // Create table model for search results
        String[] columnNames = {"File Name", "Search Time", "Clients Found", "Status"};
        searchResultsModel = new DefaultTableModel(columnNames, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false; // Make table read-only
            }
        };
        
        searchResultsTable = new JTable(searchResultsModel);
        searchResultsTable.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        searchResultsTable.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                updateClientListFromSelectedResult();
            }
        });
        
        JScrollPane tableScrollPane = new JScrollPane(searchResultsTable);
        tableScrollPane.setPreferredSize(new Dimension(0, 150));
        historyPanel.add(tableScrollPane, BorderLayout.CENTER);
        
        // Buttons for managing search results
        JPanel historyButtonPanel = new JPanel(new FlowLayout());
        removeResultButton = new JButton("Remove Selected");
        removeResultButton.setEnabled(false);
        clearAllResultsButton = new JButton("Clear All");
        clearAllResultsButton.setEnabled(false);
        
        historyButtonPanel.add(removeResultButton);
        historyButtonPanel.add(clearAllResultsButton);
        historyPanel.add(historyButtonPanel, BorderLayout.SOUTH);
        
        resultsPanel.add(historyPanel, BorderLayout.NORTH);
        
        // Bottom: Current search details panel
        JPanel detailsPanel = new JPanel(new GridLayout(1, 2, 10, 0));
        
        // Left: Current search result details
        JPanel leftPanel = new JPanel(new BorderLayout());
        leftPanel.setBorder(BorderFactory.createTitledBorder("Current Search Details"));
        
        resultArea = new JTextArea(10, 30);
        resultArea.setEditable(false);
        resultArea.setFont(new Font("Consolas", Font.PLAIN, 12));
        leftPanel.add(new JScrollPane(resultArea), BorderLayout.CENTER);
        
        // Right: Available clients for selected file
        JPanel rightPanel = new JPanel(new BorderLayout());
        rightPanel.setBorder(BorderFactory.createTitledBorder("Available Clients"));
        
        clientListModel = new DefaultListModel<>();
        clientList = new JList<>(clientListModel);
        clientList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        rightPanel.add(new JScrollPane(clientList), BorderLayout.CENTER);
        
        downloadButton = new JButton("Download from Selected Client");
        downloadButton.setEnabled(false);
        rightPanel.add(downloadButton, BorderLayout.SOUTH);
        
        detailsPanel.add(leftPanel);
        detailsPanel.add(rightPanel);
        
        resultsPanel.add(detailsPanel, BorderLayout.CENTER);
        
        panel.add(resultsPanel, BorderLayout.CENTER);
        
        return panel;
    }
    
    private JPanel createLogPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        logArea = new JTextArea(20, 60);
        logArea.setEditable(false);
        logArea.setFont(new Font("Consolas", Font.PLAIN, 11));
        logArea.setBackground(Color.BLACK);
        logArea.setForeground(Color.GREEN);
        
        JScrollPane scrollPane = new JScrollPane(logArea);
        scrollPane.setBorder(BorderFactory.createTitledBorder("Activity Log"));
        panel.add(scrollPane, BorderLayout.CENTER);
        
        JButton clearLogButton = new JButton("Clear Log");
        clearLogButton.addActionListener(e -> logArea.setText(""));
        
        JPanel buttonPanel = new JPanel(new FlowLayout());
        buttonPanel.add(clearLogButton);
        panel.add(buttonPanel, BorderLayout.SOUTH);
        
        return panel;
    }
    
    private JPanel createStatusPanel() {
        JPanel panel = new JPanel(new BorderLayout());
        
        progressBar = new JProgressBar(0, 100);
        progressBar.setStringPainted(true);
        progressBar.setString("Ready");
        
        panel.add(progressBar, BorderLayout.CENTER);
        
        return panel;
    }
    
    private void setupEventHandlers() {
        connectButton.addActionListener(e -> connectToServer());
        disconnectButton.addActionListener(e -> disconnectFromServer());
        
        browseFolderButton.addActionListener(e -> browseFolder());
        registerFolderButton.addActionListener(e -> registerFolder());
        
        searchButton.addActionListener(e -> searchFile());
        downloadButton.addActionListener(e -> downloadFile());
        
        // New event handlers for search history management
        removeResultButton.addActionListener(e -> removeSelectedSearchResult());
        clearAllResultsButton.addActionListener(e -> clearAllSearchResults());
        
        // Enter key for search
        searchField.addActionListener(e -> searchFile());
    }
    
    private void connectToServer() {
        try {
            logMessage(">>> Attempting to connect to server...");
            String host = serverHostField.getText().trim();
            int port = Integer.parseInt(serverPortField.getText().trim());
            
            logMessage(">>> Target server: " + host + ":" + port);
            
            socket = new Socket();
            socket.connect(new InetSocketAddress(host, port), 10000); // 10 second timeout
            socket.setSoTimeout(0); // Remove read timeout to avoid issues
            
            logMessage(">>> Socket connected successfully");
            
            reader = new BufferedReader(new InputStreamReader(socket.getInputStream()));
            writer = new PrintWriter(socket.getOutputStream(), true);
            
            logMessage(">>> IO streams initialized");
            
            // Test connection by sending a small message
            if (writer != null) {
                logMessage(">>> Writer is ready, connection established");
            }
            
            isConnected = true;
            statusLabel.setText("Status: Connected (Not authenticated)");
            statusLabel.setForeground(Color.ORANGE);
            
            connectButton.setEnabled(false);
            disconnectButton.setEnabled(true);
            registerFolderButton.setEnabled(false);  // Disable until authenticated
            searchButton.setEnabled(false);  // Disable until authenticated
            
            logMessage(">>> Connected to server at " + host + ":" + port);
            logMessage(">>> UI elements updated, waiting for authentication");
            
            // Start message listener thread
            Thread listenerThread = new Thread(this::listenForMessages);
            listenerThread.setDaemon(true);
            listenerThread.start();
            logMessage(">>> Message listener thread started");
            
        } catch (Exception e) {
            logMessage(">>> Connection failed: " + e.getMessage());
            e.printStackTrace();
            JOptionPane.showMessageDialog(this, "Failed to connect to server: " + e.getMessage(), 
                                        "Connection Error", JOptionPane.ERROR_MESSAGE);
        }
    }
    
    private void disconnectFromServer() {
        try {
            isConnected = false;
            
            if (writer != null) writer.close();
            if (reader != null) reader.close();
            if (socket != null && !socket.isClosed()) socket.close();
            
            statusLabel.setText("Status: Disconnected");
            statusLabel.setForeground(Color.RED);
            
            connectButton.setEnabled(true);
            disconnectButton.setEnabled(false);
            registerFolderButton.setEnabled(false);
            searchButton.setEnabled(false);
            downloadButton.setEnabled(false);
            
            logMessage("Disconnected from server");
            
        } catch (IOException e) {
            logMessage("Error disconnecting: " + e.getMessage());
        }
    }
    
    private void browseFolder() {
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        fileChooser.setDialogTitle("Select Shared Folder");
        
        int result = fileChooser.showOpenDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File selectedFolder = fileChooser.getSelectedFile();
            sharedFolderField.setText(selectedFolder.getAbsolutePath());
            logMessage("Selected folder: " + selectedFolder.getAbsolutePath());
            
            // Display folder contents
            updateFolderInfo(selectedFolder);
        }
    }
    
    private void updateFolderInfo(File folder) {
        if (folderInfoArea != null) {
            StringBuilder info = new StringBuilder();
            info.append("Folder: ").append(folder.getAbsolutePath()).append("\n\n");
            
            File[] files = folder.listFiles();
            if (files != null && files.length > 0) {
                // Count files by type
                int imageCount = 0, documentCount = 0, videoCount = 0, audioCount = 0, otherCount = 0;
                
                for (File file : files) {
                    if (file.isFile()) {
                        String ext = getFileExtension(file.getName()).toLowerCase();
                        if (ext.matches("jpg|jpeg|png|gif|bmp|svg|ico|webp")) imageCount++;
                        else if (ext.matches("pdf|doc|docx|txt|rtf|odt|xls|xlsx|ppt|pptx")) documentCount++;
                        else if (ext.matches("mp4|avi|mkv|mov|wmv|flv|webm")) videoCount++;
                        else if (ext.matches("mp3|wav|flac|aac|ogg|wma|m4a")) audioCount++;
                        else otherCount++;
                    }
                }
                
                info.append("📊 File Statistics:\n");
                info.append("─".repeat(50)).append("\n");
                info.append(String.format("🖼️  Images:    %d files\n", imageCount));
                info.append(String.format("📄 Documents: %d files\n", documentCount));
                info.append(String.format("🎬 Videos:    %d files\n", videoCount));
                info.append(String.format("🎵 Audio:     %d files\n", audioCount));
                info.append(String.format("📦 Other:     %d files\n", otherCount));
                info.append(String.format("📁 Total:     %d files\n\n", files.length));
                
                info.append("📋 File List:\n");
                info.append("─".repeat(50)).append("\n");
                
                for (File file : files) {
                    if (file.isFile()) {
                        String icon = getFileIcon(file.getName());
                        info.append(icon).append(" ").append(file.getName())
                            .append(" (").append(formatFileSize(file.length())).append(")")
                            .append("\n");
                    }
                }
            } else {
                info.append("No files found in this folder.");
            }
            
            folderInfoArea.setText(info.toString());
        }
    }
    
    // Helper method to get file extension
    private String getFileExtension(String filename) {
        int lastDot = filename.lastIndexOf('.');
        if (lastDot > 0 && lastDot < filename.length() - 1) {
            return filename.substring(lastDot + 1);
        }
        return "";
    }
    
    // Helper method to get file icon based on extension
    private String getFileIcon(String filename) {
        String ext = getFileExtension(filename).toLowerCase();
        
        // Images
        if (ext.matches("jpg|jpeg|png|gif|bmp|svg|ico|webp")) return "🖼️";
        
        // Documents
        if (ext.matches("pdf")) return "📕";
        if (ext.matches("doc|docx|odt")) return "📘";
        if (ext.matches("xls|xlsx")) return "📗";
        if (ext.matches("ppt|pptx")) return "📙";
        if (ext.matches("txt|rtf")) return "📄";
        
        // Media
        if (ext.matches("mp4|avi|mkv|mov|wmv|flv|webm")) return "🎬";
        if (ext.matches("mp3|wav|flac|aac|ogg|wma|m4a")) return "🎵";
        
        // Archives
        if (ext.matches("zip|rar|7z|tar|gz")) return "📦";
        
        // Code
        if (ext.matches("java|py|js|html|css|cpp|c|h")) return "💻";
        
        // Default
        return "📄";
    }
    
    // Helper method to get file type description
    private String getFileTypeDescription(String filename) {
        String ext = getFileExtension(filename).toLowerCase();
        
        // Images
        if (ext.matches("jpg|jpeg")) return "JPEG Image";
        if (ext.matches("png")) return "PNG Image";
        if (ext.matches("gif")) return "GIF Image";
        if (ext.matches("bmp")) return "Bitmap Image";
        if (ext.matches("svg")) return "SVG Vector Image";
        if (ext.matches("ico")) return "Icon File";
        if (ext.matches("webp")) return "WebP Image";
        
        // Documents
        if (ext.matches("pdf")) return "PDF Document";
        if (ext.matches("doc|docx")) return "Microsoft Word Document";
        if (ext.matches("xls|xlsx")) return "Microsoft Excel Spreadsheet";
        if (ext.matches("ppt|pptx")) return "Microsoft PowerPoint Presentation";
        if (ext.matches("txt")) return "Text File";
        if (ext.matches("rtf")) return "Rich Text Document";
        if (ext.matches("odt")) return "OpenDocument Text";
        
        // Media
        if (ext.matches("mp4")) return "MP4 Video";
        if (ext.matches("avi")) return "AVI Video";
        if (ext.matches("mkv")) return "Matroska Video";
        if (ext.matches("mov")) return "QuickTime Video";
        if (ext.matches("wmv")) return "Windows Media Video";
        if (ext.matches("flv")) return "Flash Video";
        if (ext.matches("webm")) return "WebM Video";
        if (ext.matches("mp3")) return "MP3 Audio";
        if (ext.matches("wav")) return "WAV Audio";
        if (ext.matches("flac")) return "FLAC Audio";
        if (ext.matches("aac")) return "AAC Audio";
        if (ext.matches("ogg")) return "OGG Audio";
        if (ext.matches("wma")) return "Windows Media Audio";
        if (ext.matches("m4a")) return "M4A Audio";
        
        // Archives
        if (ext.matches("zip")) return "ZIP Archive";
        if (ext.matches("rar")) return "RAR Archive";
        if (ext.matches("7z")) return "7-Zip Archive";
        if (ext.matches("tar")) return "TAR Archive";
        if (ext.matches("gz")) return "GZip Archive";
        
        // Code
        if (ext.matches("java")) return "Java Source Code";
        if (ext.matches("py")) return "Python Script";
        if (ext.matches("js")) return "JavaScript File";
        if (ext.matches("html")) return "HTML Document";
        if (ext.matches("css")) return "CSS Stylesheet";
        if (ext.matches("cpp|c")) return "C/C++ Source Code";
        if (ext.matches("h")) return "C/C++ Header File";
        
        // Default
        if (!ext.isEmpty()) return ext.toUpperCase() + " File";
        return "Unknown File Type";
    }
    
    private String formatFileSize(long size) {
        if (size < 1024) return size + " B";
        else if (size < 1024 * 1024) return String.format("%.1f KB", size / 1024.0);
        else if (size < 1024 * 1024 * 1024) return String.format("%.1f MB", size / (1024.0 * 1024.0));
        else return String.format("%.1f GB", size / (1024.0 * 1024.0 * 1024.0));
    }
    
    private void registerFolder() {
        logMessage(">>> Register folder button clicked");
        
        if (!isConnected) {
            logMessage(">>> ERROR: Not connected to server");
            JOptionPane.showMessageDialog(this, "Please connect to server first!", 
                                        "Not Connected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        logMessage(">>> Connection status: OK");
        
        String folderPath = sharedFolderField.getText().trim();
        logMessage(">>> Folder path from field: '" + folderPath + "'");
        
        if (folderPath.isEmpty()) {
            logMessage(">>> ERROR: Folder path is empty");
            JOptionPane.showMessageDialog(this, "Please select a folder first!", 
                                        "No Folder Selected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        File folder = new File(folderPath);
        logMessage(">>> Checking folder: " + folder.getAbsolutePath());
        logMessage(">>> Folder exists: " + folder.exists());
        logMessage(">>> Is directory: " + folder.isDirectory());
        
        if (!folder.exists() || !folder.isDirectory()) {
            logMessage(">>> ERROR: Invalid folder path");
            JOptionPane.showMessageDialog(this, "Invalid folder path!", 
                                        "Invalid Folder", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        // Show folder info first
        File[] files = folder.listFiles();
        int fileCount = (files != null) ? files.length : 0;
        logMessage(">>> Folder contains " + fileCount + " files");
        if (files != null) {
            for (File file : files) {
                if (file.isFile()) {
                    logMessage(">>>   - " + file.getName() + " (" + file.length() + " bytes)");
                }
            }
        }
        
        // Send registration command
        String command = "REGISTER_FOLDER|" + folderPath;
        logMessage(">>> Sending command to server: " + command);
        
        if (writer != null) {
            writer.println(command);
            writer.flush();
            logMessage(">>> Command sent successfully");
        } else {
            logMessage(">>> ERROR: Writer is null!");
        }
        
        logMessage(">>> Registering shared folder: " + folderPath);
    }
    
    private void searchFile() {
        logMessage(">>> Search button clicked");
        
        if (!isConnected) {
            logMessage(">>> ERROR: Not connected to server");
            JOptionPane.showMessageDialog(this, "Please connect to server first!", 
                                        "Not Connected", JOptionPane.WARNING_MESSAGE);
            return;
        }
        logMessage(">>> Connection status: OK");
        
        String filename = searchField.getText().trim();
        logMessage(">>> Filename from field: '" + filename + "'");
        
        if (filename.isEmpty()) {
            logMessage(">>> ERROR: Filename is empty");
            JOptionPane.showMessageDialog(this, "Please enter a filename to search!", 
                                        "No Filename", JOptionPane.WARNING_MESSAGE);
            return;
        }
        
        currentSearchFile = filename;
        
        // Send search command
        String command = "SEARCH_FILE|" + filename;
        logMessage(">>> Sending command to server: " + command);
        
        if (writer != null) {
            writer.println(command);
            writer.flush();
            logMessage(">>> Search command sent successfully");
        } else {
            logMessage(">>> ERROR: Writer is null!");
            return;
        }
        
        logMessage(">>> Searching for file: " + filename);
        
        resultArea.setText("Searching for '" + filename + "'...\nPlease wait...");
        clientListModel.clear();
        availableClients.clear();
        downloadButton.setEnabled(false);
    }
    
    private void downloadFile() {
        if (!isConnected || clientList.getSelectedIndex() == -1) {
            return;
        }
        
        String selectedClient = clientList.getSelectedValue();
        String clientId = selectedClient.split(" ")[0]; // Extract client ID
        
        // Choose download location FIRST
        JFileChooser fileChooser = new JFileChooser();
        fileChooser.setDialogTitle("Save file as...");
        fileChooser.setSelectedFile(new File(currentSearchFile));
        
        // Add file filters for common file types (including images)
        fileChooser.setAcceptAllFileFilterUsed(true);
        fileChooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Image Files (*.jpg, *.jpeg, *.png, *.gif, *.bmp)", "jpg", "jpeg", "png", "gif", "bmp"));
        fileChooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Document Files (*.pdf, *.doc, *.docx, *.txt)", "pdf", "doc", "docx", "txt"));
        fileChooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Video Files (*.mp4, *.avi, *.mkv, *.mov)", "mp4", "avi", "mkv", "mov"));
        fileChooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Audio Files (*.mp3, *.wav, *.flac, *.aac)", "mp3", "wav", "flac", "aac"));
        fileChooser.addChoosableFileFilter(new javax.swing.filechooser.FileNameExtensionFilter(
            "Archive Files (*.zip, *.rar, *.7z, *.tar)", "zip", "rar", "7z", "tar"));
        
        int result = fileChooser.showSaveDialog(this);
        if (result == JFileChooser.APPROVE_OPTION) {
            File saveFile = fileChooser.getSelectedFile();
            
            // Store the save location for later use
            this.downloadSaveFile = saveFile;
            
            // Log file type information
            String fileType = getFileTypeDescription(currentSearchFile);
            String fileIcon = getFileIcon(currentSearchFile);
            
            writer.println("DOWNLOAD_REQUEST|" + currentSearchFile + "|" + clientId);
            logMessage("─".repeat(50));
            logMessage(fileIcon + " Requesting download: " + currentSearchFile);
            logMessage("📝 File Type: " + fileType);
            logMessage("📥 Download from: " + clientId);
            logMessage("💾 Save location: " + saveFile.getAbsolutePath());
            logMessage("🔐 Encryption: AES-128 + RSA-2048");
            logMessage("─".repeat(50));
            
            progressBar.setString("Requesting file...");
            progressBar.setIndeterminate(true);
            downloadButton.setEnabled(false);
        }
    }
    
    private void listenForMessages() {
        logMessage(">>> Message listener thread started");
        try {
            String message;
            while (isConnected && (message = reader.readLine()) != null) {
                logMessage(">>> Raw message from server: '" + message + "'");
                if (!message.trim().isEmpty()) {
                    processServerMessage(message);
                } else {
                    logMessage(">>> Received empty message, ignoring");
                }
            }
            logMessage(">>> Message listener loop ended");
        } catch (IOException e) {
            if (isConnected) {
                logMessage(">>> Connection lost in listener: " + e.getMessage());
                e.printStackTrace();
                SwingUtilities.invokeLater(this::disconnectFromServer);
            } else {
                logMessage(">>> Message listener stopped (disconnected)");
            }
        }
    }
    
    private void processServerMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            logMessage(">>> Received from server: " + message);
            
            String[] parts = message.split("\\|");
            String command = parts[0];
            
            logMessage(">>> Processing command: " + command + " with " + parts.length + " parts");
            // ...existing code...
            
            switch (command) {
                case "AUTH_REQUIRED":
                    logMessage(">>> Server requires authentication");
                    SwingUtilities.invokeLater(this::showLoginDialog);
                    break;
                    
                case "LOGIN_SUCCESS":
                    logMessage(">>> Login successful");
                    if (parts.length > 1) {
                        loggedInFullName = parts[1];
                        isAuthenticated = true;
                        statusLabel.setText("Status: Connected as " + loggedInUsername);
                        statusLabel.setForeground(Color.GREEN);
                        registerFolderButton.setEnabled(true);
                        searchButton.setEnabled(true);
                        
                        // Send public key to server after login
                        sendPublicKeyToServer();
                        
                        JOptionPane.showMessageDialog(this, "Welcome " + loggedInFullName + "!", 
                                                    "Login Success", JOptionPane.INFORMATION_MESSAGE);
                    }
                    break;
                    
                case "LOGIN_FAILED":
                    logMessage(">>> Login failed");
                    isAuthenticated = false;
                    if (parts.length > 1) {
                        JOptionPane.showMessageDialog(this, parts[1], 
                                                    "Login Failed", JOptionPane.ERROR_MESSAGE);
                    }
                    SwingUtilities.invokeLater(this::showLoginDialog);
                    break;
                    
                case "REGISTER_SUCCESS":
                    logMessage(">>> Registration successful");
                    if (parts.length > 1) {
                        String regMessage = parts[1];
                        JOptionPane.showMessageDialog(this, regMessage + "\nPlease login with your new account.", 
                                                    "Registration Success", JOptionPane.INFORMATION_MESSAGE);
                    }
                    SwingUtilities.invokeLater(this::showLoginDialog);
                    break;
                    
                case "REGISTER_FAILED":
                    logMessage(">>> Registration failed");
                    if (parts.length > 1) {
                        JOptionPane.showMessageDialog(this, parts[1], 
                                                    "Registration Failed", JOptionPane.ERROR_MESSAGE);
                    }
                    break;
                    
                case "ERROR":
                    logMessage(">>> Error from server");
                    if (parts.length > 1) {
                        JOptionPane.showMessageDialog(this, parts[1], 
                                                    "Server Error", JOptionPane.ERROR_MESSAGE);
                    }
                    break;
                    
                case "FOLDER_REGISTERED":
                    logMessage(">>> Processing FOLDER_REGISTERED response");
                    if (parts.length > 1 && "Success".equals(parts[1])) {
                        logMessage(">>> Folder registered successfully on server");
                        JOptionPane.showMessageDialog(this, "Folder registered successfully!", 
                                                    "Success", JOptionPane.INFORMATION_MESSAGE);
                    } else {
                        logMessage(">>> ERROR: Folder registration failed or invalid response");
                    }
                    break;
                    
                case "SEARCH_RESULT":
                    logMessage(">>> Processing SEARCH_RESULT response");
                    handleSearchResult(parts);
                    break;
                    
                case "SEND_FILE_REQUEST":
                    if (parts.length > 3) {
                        String filename = parts[1];
                        String requesterClientId = parts[2];
                        String publicKeyStr = parts[3];
                        handleFileSendRequest(filename, requesterClientId, publicKeyStr);
                    }
                    break;
                    
                case "FILE_INCOMING":
                    if (parts.length > 2) {
                        String filename = parts[1];
                        long fileSize = Long.parseLong(parts[2]);
                        handleIncomingFile(filename, fileSize);
                    }
                    break;
                
                case "ENCRYPTED_AES_KEY":
                    if (parts.length > 1) {
                        encryptedAesKey = parts[1];
                        logMessage(">>> Received encrypted AES key for file decryption");
                    }
                    break;

                case "FILE_TRANSFER_PORT":
                    if (parts.length > 1) {
                        int port = Integer.parseInt(parts[1]);
                        logMessage("Connecting to ENCRYPTED file transfer port: " + port);
                        new Thread(() -> downloadEncryptedFileFromPort(port)).start();
                    }
                    break;
                    
                case "FILE_COMPLETE":
                    if (parts.length > 2) {
                        String filename = parts[1];
                        long actualSize = Long.parseLong(parts[2]);
                        handleFileComplete(filename, actualSize);
                    } else if (parts.length > 1) {
                        String filename = parts[1];
                        handleFileComplete(filename, -1);
                    }
                    break;
                    
                case "DOWNLOAD_ERROR":
                    if (parts.length > 1) {
                        String error = parts[1];
                        JOptionPane.showMessageDialog(this, "Download error: " + error, 
                                                    "Error", JOptionPane.ERROR_MESSAGE);
                        progressBar.setIndeterminate(false);
                        progressBar.setString("Error");
                    }
                    break;
            }
        });
    }
    
    private void handleSearchResult(String[] parts) {
        if (parts.length < 3) return;
        
        String status = parts[1];
        String filename = parts[2];
        String searchTime = java.time.LocalTime.now().toString();
        
        Map<String, String> foundClients = new HashMap<>();
        
        if ("NOT_FOUND".equals(status)) {
            resultArea.setText("File '" + filename + "' not found on any connected client.");
            clientListModel.clear();
            availableClients.clear();
            downloadButton.setEnabled(false);
            
            // Add to search history even if not found
            SearchResult searchResult = new SearchResult(filename, searchTime, foundClients);
            addSearchResultToHistory(searchResult, "Not Found");
            
        } else if ("FOUND".equals(status)) {
            StringBuilder result = new StringBuilder();
            
            // Display file icon and type
            String fileIcon = getFileIcon(filename);
            String fileType = getFileTypeDescription(filename);
            
            result.append(fileIcon).append(" File: ").append(filename).append("\n");
            result.append("📝 Type: ").append(fileType).append("\n");
            result.append("─".repeat(50)).append("\n");
            result.append("Found on the following clients:\n\n");
            
            clientListModel.clear();
            availableClients.clear();
            
            // Parse client information
            for (int i = 3; i < parts.length; i++) {
                String clientInfo = parts[i];
                String[] clientParts = clientInfo.split(":");
                if (clientParts.length == 2) {
                    String clientId = clientParts[0];
                    String clientIP = clientParts[1];
                    
                    String displayText = clientId + " (" + clientIP + ")";
                    clientListModel.addElement(displayText);
                    availableClients.put(clientId, clientIP);
                    foundClients.put(clientId, clientIP);
                    
                    result.append("• ").append(clientId).append(" - ").append(clientIP).append("\n");
                }
            }
            
            result.append("\nSelect a client from the list and click 'Download' to get the file.");
            resultArea.setText(result.toString());
            
            if (!clientListModel.isEmpty()) {
                clientList.setSelectedIndex(0);
                downloadButton.setEnabled(true);
            }
            
            // Add to search history
            SearchResult searchResult = new SearchResult(filename, searchTime, foundClients);
            addSearchResultToHistory(searchResult, foundClients.size() + " client(s)");
        }
        
        logMessage("Search completed for '" + filename + "'. Found on " + clientListModel.getSize() + " clients.");
    }
    
    private void addSearchResultToHistory(SearchResult searchResult, String status) {
        // Check if this file already exists in history and update it
        boolean updated = false;
        for (int i = 0; i < searchHistory.size(); i++) {
            SearchResult existing = searchHistory.get(i);
            if (existing.filename.equals(searchResult.filename)) {
                // Update existing result
                searchHistory.set(i, searchResult);
                searchResultsModel.setValueAt(searchResult.searchTime, i, 1);
                searchResultsModel.setValueAt(searchResult.availableClients.size(), i, 2);
                searchResultsModel.setValueAt(status, i, 3);
                updated = true;
                break;
            }
        }
        
        if (!updated) {
            // Add new result
            searchHistory.add(searchResult);
            Object[] rowData = {
                searchResult.filename,
                searchResult.searchTime,
                searchResult.availableClients.size(),
                status
            };
            searchResultsModel.addRow(rowData);
        }
        
        // Enable clear all button
        clearAllResultsButton.setEnabled(true);
        
        // Auto-select the latest result
        int lastRow = searchResultsModel.getRowCount() - 1;
        if (lastRow >= 0) {
            searchResultsTable.setRowSelectionInterval(lastRow, lastRow);
        }
    }
    
    private void handleFileSendRequest(String filename, String requesterClientId, String publicKeyStr) {
        // Server yêu cầu gửi file cho client khác (encrypted)
        String folderPath = sharedFolderField.getText().trim();
        if (folderPath.isEmpty()) {
            logMessage("Cannot send file - no shared folder configured");
            return;
        }
        
        File file = new File(folderPath, filename);
        if (!file.exists()) {
            logMessage("File not found: " + filename);
            return;
        }
        
        int option = JOptionPane.showConfirmDialog(this, 
            "Client " + requesterClientId + " wants to download '" + filename + "' (ENCRYPTED).\nAllow download?", 
            "File Share Request", JOptionPane.YES_NO_OPTION);
            
        if (option == JOptionPane.YES_OPTION) {
            writer.println("SEND_FILE|" + filename + "|" + requesterClientId + "|" + publicKeyStr);
            logMessage("Approved ENCRYPTED file send request for '" + filename + "' to " + requesterClientId);
        } else {
            logMessage("Denied file send request for '" + filename + "' to " + requesterClientId);
        }
    }
    
    private void handleIncomingFile(String filename, long fileSize) {
        logMessage(">>> FILE_INCOMING received: " + filename + " (" + fileSize + " bytes)");
        // Lưu kích thước file để cập nhật progressBar khi nhận qua socket riêng
        currentDownloadFileSize = fileSize;
        if (downloadSaveFile == null) {
            logMessage(">>> No save location set, prompting user...");
            JFileChooser fileChooser = new JFileChooser();
            fileChooser.setDialogTitle("Save file as...");
            fileChooser.setSelectedFile(new File(filename));
            int result = fileChooser.showSaveDialog(this);
            if (result == JFileChooser.APPROVE_OPTION) {
                downloadSaveFile = fileChooser.getSelectedFile();
                logMessage(">>> User selected save location: " + downloadSaveFile.getAbsolutePath());
            } else {
                logMessage(">>> User cancelled download");
                progressBar.setString("Download cancelled");
                downloadButton.setEnabled(true);
                return;
            }
        } else {
            logMessage(">>> Using pre-set save location: " + downloadSaveFile.getAbsolutePath());
        }
        // Không nhận file ở đây nữa, sẽ nhận qua downloadFileFromPort khi nhận FILE_TRANSFER_PORT
    }
    
    private void receiveFile(File saveFile, long fileSize, String filename) {
        FileOutputStream fos = null;
        InputStream inputStream = null;
        try {
            logMessage(">>> Starting file receive: " + filename + " (" + fileSize + " bytes)");
            logMessage(">>> Save location: " + saveFile.getAbsolutePath());
            
            fos = new FileOutputStream(saveFile);
            inputStream = socket.getInputStream();
            
            // BƯỚC 1: Tìm magic header ">>>BINARY_START>>>"
            logMessage(">>> Looking for magic header...");
            String magicHeader = ">>>BINARY_START>>>";
            byte[] headerBytes = magicHeader.getBytes();
            int headerPos = 0;
            
            while (headerPos < headerBytes.length) {
                int b = inputStream.read();
                if (b == -1) {
                    throw new IOException("Unexpected end of stream while looking for header");
                }
                
                if (b == headerBytes[headerPos]) {
                    headerPos++;
                } else {
                    headerPos = 0; // Reset search
                }
            }
            logMessage(">>> Found magic header!");
            
            // BƯỚC 2: Đọc kích thước file (8 bytes)
            byte[] sizeBytes = new byte[8];
            int sizeBytesRead = 0;
            while (sizeBytesRead < 8) {
                int count = inputStream.read(sizeBytes, sizeBytesRead, 8 - sizeBytesRead);
                if (count == -1) {
                    throw new IOException("Unexpected end of stream while reading file size");
                }
                sizeBytesRead += count;
            }
            
            // Convert bytes to long
            long receivedFileSize = 0;
            for (int i = 0; i < 8; i++) {
                receivedFileSize = (receivedFileSize << 8) | (sizeBytes[i] & 0xFF);
            }
            
            logMessage(">>> Read file size from stream: " + receivedFileSize + " bytes");
            logMessage(">>> Expected file size: " + fileSize + " bytes");
            
            if (receivedFileSize != fileSize) {
                logMessage(">>> WARNING: File size mismatch! Stream: " + receivedFileSize + ", Expected: " + fileSize);
            }
            
            // BƯỚC 3: Đọc dữ liệu file
            byte[] buffer = new byte[8192];
            int bytesRead;
            long totalReceived = 0;
            long lastProgressUpdate = 0;
            long actualFileSize = receivedFileSize; // Sử dụng size từ stream
            
            SwingUtilities.invokeLater(() -> {
                progressBar.setIndeterminate(false);
                progressBar.setMinimum(0);
                progressBar.setMaximum(100);
                progressBar.setValue(0);
            });
            
            logMessage(">>> Starting binary data receive...");
            
            while (totalReceived < actualFileSize) {
                int remainingBytes = (int) Math.min(buffer.length, actualFileSize - totalReceived);
                bytesRead = inputStream.read(buffer, 0, remainingBytes);
                
                if (bytesRead == -1) {
                    logMessage(">>> WARNING: Unexpected end of stream at " + totalReceived + "/" + actualFileSize + " bytes");
                    break;
                }
                
                if (bytesRead > 0) {
                    fos.write(buffer, 0, bytesRead);
                    totalReceived += bytesRead;
                    
                    // Update progress
                    if (totalReceived - lastProgressUpdate >= 16384 || totalReceived == actualFileSize) { // Mỗi 16KB
                        final long currentReceived = totalReceived;
                        final int progress = (int) ((currentReceived * 100) / actualFileSize);
                        
                        SwingUtilities.invokeLater(() -> {
                            progressBar.setValue(progress);
                            progressBar.setString("Downloading " + filename + " (" + progress + "%)");
                        });
                        
                        logMessage(">>> Received: " + currentReceived + "/" + actualFileSize + " bytes (" + progress + "%)");
                        lastProgressUpdate = totalReceived;
                    }
                }
            }
            
            fos.flush();
            logMessage(">>> Binary data receive completed. Total received: " + totalReceived + " bytes");
            
            // BƯỚC 4: Tìm magic footer ">>>BINARY_END>>>"
            logMessage(">>> Looking for magic footer...");
            String magicFooter = ">>>BINARY_END>>>";
            byte[] footerBytes = magicFooter.getBytes();
            int footerPos = 0;
            
            while (footerPos < footerBytes.length) {
                int b = inputStream.read();
                if (b == -1) {
                    logMessage(">>> WARNING: End of stream before finding footer");
                    break;
                }
                
                if (b == footerBytes[footerPos]) {
                    footerPos++;
                } else {
                    footerPos = 0; // Reset search
                }
            }
            
            if (footerPos == footerBytes.length) {
                logMessage(">>> Found magic footer!");
            }
            
            // BƯỚC 5: Kiểm tra tính toàn vẹn
            final long finalTotalReceived = totalReceived;
            final long finalActualFileSize = actualFileSize;
            boolean downloadComplete = (finalTotalReceived == finalActualFileSize);
            
            logMessage(">>> Download summary:");
            logMessage(">>> Expected: " + finalActualFileSize + " bytes");
            logMessage(">>> Received: " + finalTotalReceived + " bytes");
            logMessage(">>> Complete: " + downloadComplete);
            
            SwingUtilities.invokeLater(() -> {
                if (downloadComplete) {
                    progressBar.setValue(100);
                    progressBar.setString("Download completed - " + filename);
                } else {
                    progressBar.setValue((int) ((finalTotalReceived * 100) / finalActualFileSize));
                    progressBar.setString("Download incomplete - " + filename);
                }
                downloadButton.setEnabled(true);
                downloadSaveFile = null;
            });
            
            if (downloadComplete) {
                logMessage(">>> SUCCESS: File downloaded successfully: " + saveFile.getAbsolutePath());
                
                // Verify file on disk
                if (saveFile.exists()) {
                    long diskSize = saveFile.length();
                    logMessage(">>> File on disk size: " + diskSize + " bytes");
                    if (diskSize == finalActualFileSize) {
                        logMessage(">>> File integrity verified!");
                    } else {
                        logMessage(">>> WARNING: Disk size mismatch! Expected: " + finalActualFileSize + ", Got: " + diskSize);
                    }
                }
                
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, 
                        "File downloaded successfully!\n" +
                        "File: " + filename + "\n" +
                        "Size: " + formatFileSize(finalTotalReceived) + "\n" +
                        "Saved to: " + saveFile.getAbsolutePath(), 
                        "Download Complete", JOptionPane.INFORMATION_MESSAGE);
                });
            } else {
                logMessage(">>> ERROR: File download incomplete!");
                
                SwingUtilities.invokeLater(() -> {
                    JOptionPane.showMessageDialog(this, 
                        "File download incomplete!\n" +
                        "Expected: " + formatFileSize(finalActualFileSize) + "\n" +
                        "Received: " + formatFileSize(finalTotalReceived) + "\n" +
                        "File may be corrupted.", 
                        "Download Warning", JOptionPane.WARNING_MESSAGE);
                });
            }
            
        } catch (Exception e) {
            logMessage("Error downloading file: " + e.getMessage());
            e.printStackTrace();
            
            SwingUtilities.invokeLater(() -> {
                progressBar.setString("Download failed");
                downloadButton.setEnabled(true);
                downloadSaveFile = null;
                
                JOptionPane.showMessageDialog(this, 
                    "Error downloading file: " + e.getMessage(), 
                    "Download Error", JOptionPane.ERROR_MESSAGE);
            });
        } finally {
            if (fos != null) {
                try {
                    fos.close();
                } catch (IOException e) {
                    logMessage(">>> Error closing file output stream: " + e.getMessage());
                }
            }
            // Không đóng inputStream vì nó sẽ đóng socket connection
        }
    }
    
    private void handleFileComplete(String filename, long actualSize) {
        if (actualSize > 0) {
            logMessage("Server confirmed download completed: " + filename + " (" + actualSize + " bytes)");
        } else {
            logMessage("Server confirmed download completed: " + filename);
        }
        
        SwingUtilities.invokeLater(() -> {
            if (progressBar.getValue() < 100) {
                progressBar.setValue(100);
                progressBar.setString("Download completed - " + filename);
            }
            downloadButton.setEnabled(true);
        });
    }
    
    private void updateClientListFromSelectedResult() {
        int selectedRow = searchResultsTable.getSelectedRow();
        if (selectedRow >= 0 && selectedRow < searchHistory.size()) {
            SearchResult selectedResult = searchHistory.get(selectedRow);
            
            // Update current search file and available clients
            currentSearchFile = selectedResult.filename;
            availableClients.clear();
            availableClients.putAll(selectedResult.availableClients);
            
            // Update client list
            clientListModel.clear();
            for (Map.Entry<String, String> entry : selectedResult.availableClients.entrySet()) {
                clientListModel.addElement(entry.getKey() + " (" + entry.getValue() + ")");
            }
            
            // Update result area
            StringBuilder details = new StringBuilder();
            details.append("Selected file: ").append(selectedResult.filename).append("\n");
            details.append("Search time: ").append(selectedResult.searchTime).append("\n");
            details.append("Available on ").append(selectedResult.availableClients.size()).append(" client(s):\n\n");
            
            for (Map.Entry<String, String> entry : selectedResult.availableClients.entrySet()) {
                details.append("• ").append(entry.getKey()).append(" (").append(entry.getValue()).append(")\n");
            }
            
            resultArea.setText(details.toString());
            
            // Enable download button if clients are available
            downloadButton.setEnabled(!selectedResult.availableClients.isEmpty());
            
            // Enable remove button
            removeResultButton.setEnabled(true);
            
            logMessage("Selected search result: " + selectedResult.filename + " with " + 
                      selectedResult.availableClients.size() + " available clients");
        } else {
            // Clear selection
            currentSearchFile = "";
            availableClients.clear();
            clientListModel.clear();
            resultArea.setText("");
            downloadButton.setEnabled(false);
            removeResultButton.setEnabled(false);
        }
    }
    
    private void removeSelectedSearchResult() {
        int selectedRow = searchResultsTable.getSelectedRow();
        if (selectedRow >= 0 && selectedRow < searchHistory.size()) {
            SearchResult removedResult = searchHistory.get(selectedRow);
            searchHistory.remove(selectedRow);
            searchResultsModel.removeRow(selectedRow);
            
            logMessage("Removed search result: " + removedResult.filename);
            
            // Clear current selection if it was the removed item
            if (currentSearchFile.equals(removedResult.filename)) {
                updateClientListFromSelectedResult();
            }
            
            // Update button states
            clearAllResultsButton.setEnabled(!searchHistory.isEmpty());
            removeResultButton.setEnabled(false);
        }
    }
    
    private void clearAllSearchResults() {
        int option = JOptionPane.showConfirmDialog(this, 
            "Are you sure you want to clear all search results?", 
            "Clear All Results", JOptionPane.YES_NO_OPTION);
            
        if (option == JOptionPane.YES_OPTION) {
            searchHistory.clear();
            searchResultsModel.setRowCount(0);
            
            // Clear current selection
            currentSearchFile = "";
            availableClients.clear();
            clientListModel.clear();
            resultArea.setText("");
            downloadButton.setEnabled(false);
            removeResultButton.setEnabled(false);
            clearAllResultsButton.setEnabled(false);
            
            logMessage("Cleared all search results");
        }
    }
    
    // RSA Key Management
    private void generateRSAKeyPair() {
        try {
            KeyPairGenerator keyGen = KeyPairGenerator.getInstance("RSA");
            keyGen.initialize(2048);
            rsaKeyPair = keyGen.generateKeyPair();
            logMessage(">>> RSA key pair generated (2048-bit)");
        } catch (Exception e) {
            logMessage(">>> ERROR generating RSA key pair: " + e.getMessage());
            e.printStackTrace();
        }
    }
    
    private void sendPublicKeyToServer() {
        if (rsaKeyPair != null && writer != null) {
            try {
                PublicKey publicKey = rsaKeyPair.getPublic();
                String publicKeyStr = Base64.getEncoder().encodeToString(publicKey.getEncoded());
                writer.println("PUBLIC_KEY|" + publicKeyStr);
                writer.flush();
                logMessage(">>> Sent public key to server");
            } catch (Exception e) {
                logMessage(">>> ERROR sending public key: " + e.getMessage());
            }
        }
    }
    
    // Load saved credentials
    private SavedCredentials loadSavedCredentials() {
        File file = new File(CREDENTIALS_FILE);
        if (!file.exists()) {
            return null;
        }
        
        try (ObjectInputStream ois = new ObjectInputStream(new FileInputStream(file))) {
            SavedCredentials creds = (SavedCredentials) ois.readObject();
            logMessage(">>> Loaded saved credentials for: " + creds.username);
            return creds;
        } catch (Exception e) {
            logMessage(">>> Could not load saved credentials: " + e.getMessage());
            return null;
        }
    }
    
    // Save credentials to file
    private void saveCredentials(String username, String password) {
        try (ObjectOutputStream oos = new ObjectOutputStream(new FileOutputStream(CREDENTIALS_FILE))) {
            SavedCredentials creds = new SavedCredentials(username, password);
            oos.writeObject(creds);
            logMessage(">>> Saved credentials for: " + username);
        } catch (Exception e) {
            logMessage(">>> Could not save credentials: " + e.getMessage());
        }
    }
    
    // Delete saved credentials
    private void deleteSavedCredentials() {
        File file = new File(CREDENTIALS_FILE);
        if (file.exists()) {
            file.delete();
            logMessage(">>> Deleted saved credentials");
        }
    }
    
    private void showLoginDialog() {
        JDialog loginDialog = new JDialog(this, "User Authentication", true);
        loginDialog.setSize(400, 350);
        loginDialog.setLocationRelativeTo(this);
        loginDialog.setDefaultCloseOperation(JDialog.DO_NOTHING_ON_CLOSE);
        
        JPanel mainPanel = new JPanel(new BorderLayout(10, 10));
        mainPanel.setBorder(BorderFactory.createEmptyBorder(20, 20, 20, 20));
        
        // Title
        JLabel titleLabel = new JLabel("Login to File Sharing System");
        titleLabel.setFont(new Font("Arial", Font.BOLD, 16));
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        mainPanel.add(titleLabel, BorderLayout.NORTH);
        
        // Form panel
        JPanel formPanel = new JPanel(new GridBagLayout());
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(5, 5, 5, 5);
        gbc.fill = GridBagConstraints.HORIZONTAL;
        
        // Username
        gbc.gridx = 0; gbc.gridy = 0;
        formPanel.add(new JLabel("Username:"), gbc);
        gbc.gridx = 1;
        JTextField usernameField = new JTextField(15);
        formPanel.add(usernameField, gbc);
        
        // Password
        gbc.gridx = 0; gbc.gridy = 1;
        formPanel.add(new JLabel("Password:"), gbc);
        gbc.gridx = 1;
        JPasswordField passwordField = new JPasswordField(15);
        formPanel.add(passwordField, gbc);
        
        // Remember Me checkbox
        gbc.gridx = 1; gbc.gridy = 2;
        JCheckBox rememberMeCheckbox = new JCheckBox("Remember Me");
        formPanel.add(rememberMeCheckbox, gbc);
        
        // Load saved credentials if available
        SavedCredentials savedCreds = loadSavedCredentials();
        if (savedCreds != null) {
            usernameField.setText(savedCreds.username);
            passwordField.setText(savedCreds.password);
            rememberMeCheckbox.setSelected(true);
            logMessage(">>> Auto-filled saved credentials");
        }
        
        // For register mode
        gbc.gridx = 0; gbc.gridy = 3;
        JLabel fullNameLabel = new JLabel("Full Name:");
        fullNameLabel.setVisible(false);
        formPanel.add(fullNameLabel, gbc);
        gbc.gridx = 1;
        JTextField fullNameField = new JTextField(15);
        fullNameField.setVisible(false);
        formPanel.add(fullNameField, gbc);
        
        gbc.gridx = 0; gbc.gridy = 4;
        JLabel emailLabel = new JLabel("Email:");
        emailLabel.setVisible(false);
        formPanel.add(emailLabel, gbc);
        gbc.gridx = 1;
        JTextField emailField = new JTextField(15);
        emailField.setVisible(false);
        formPanel.add(emailField, gbc);
        
        mainPanel.add(formPanel, BorderLayout.CENTER);
        
        // Button panel
        JPanel buttonPanel = new JPanel(new FlowLayout());
        JButton loginButton = new JButton("Login");
        JButton registerButton = new JButton("Register");
        JButton toggleButton = new JButton("Switch to Register");
        JButton cancelButton = new JButton("Cancel");
        
        final boolean[] isRegisterMode = {false};
        
        toggleButton.addActionListener(e -> {
            isRegisterMode[0] = !isRegisterMode[0];
            if (isRegisterMode[0]) {
                titleLabel.setText("Register New Account");
                fullNameLabel.setVisible(true);
                fullNameField.setVisible(true);
                emailLabel.setVisible(true);
                emailField.setVisible(true);
                loginButton.setVisible(false);
                registerButton.setVisible(true);
                toggleButton.setText("Switch to Login");
            } else {
                titleLabel.setText("Login to File Sharing System");
                fullNameLabel.setVisible(false);
                fullNameField.setVisible(false);
                emailLabel.setVisible(false);
                emailField.setVisible(false);
                loginButton.setVisible(true);
                registerButton.setVisible(false);
                toggleButton.setText("Switch to Register");
            }
            loginDialog.pack();
            loginDialog.setLocationRelativeTo(this);
        });
        
        loginButton.addActionListener(e -> {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            
            if (username.isEmpty() || password.isEmpty()) {
                JOptionPane.showMessageDialog(loginDialog, "Please fill in all fields", 
                                            "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            // Handle Remember Me checkbox
            if (rememberMeCheckbox.isSelected()) {
                saveCredentials(username, password);
                logMessage(">>> Credentials saved for next login");
            } else {
                deleteSavedCredentials();
            }
            
            loggedInUsername = username;
            writer.println("LOGIN|" + username + "|" + password);
            writer.flush();
            loginDialog.dispose();
        });
        
        registerButton.addActionListener(e -> {
            String username = usernameField.getText().trim();
            String password = new String(passwordField.getPassword());
            String fullName = fullNameField.getText().trim();
            String email = emailField.getText().trim();
            
            if (username.isEmpty() || password.isEmpty() || fullName.isEmpty() || email.isEmpty()) {
                JOptionPane.showMessageDialog(loginDialog, "Please fill in all fields", 
                                            "Error", JOptionPane.ERROR_MESSAGE);
                return;
            }
            
            writer.println("REGISTER|" + username + "|" + password + "|" + fullName + "|" + email);
            writer.flush();
            loginDialog.dispose();
        });
        
        cancelButton.addActionListener(e -> {
            loginDialog.dispose();
            disconnectFromServer();
        });
        
        registerButton.setVisible(false);
        
        buttonPanel.add(loginButton);
        buttonPanel.add(registerButton);
        buttonPanel.add(toggleButton);
        buttonPanel.add(cancelButton);
        
        mainPanel.add(buttonPanel, BorderLayout.SOUTH);
        
        // Enter key support
        passwordField.addActionListener(e -> {
            if (isRegisterMode[0]) {
                registerButton.doClick();
            } else {
                loginButton.doClick();
            }
        });
        
        loginDialog.add(mainPanel);
        loginDialog.pack();
        loginDialog.setVisible(true);
    }
    
    private void logMessage(String message) {
        SwingUtilities.invokeLater(() -> {
            String timestamp = java.time.LocalTime.now().toString();
            logArea.append("[" + timestamp + "] " + message + "\n");
            logArea.setCaretPosition(logArea.getDocument().getLength());
        });
    }
    
    public static void main(String[] args) {
        SwingUtilities.invokeLater(() -> {
            try {
            	UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());

            } catch (Exception e) {
                e.printStackTrace();
            }
            new nguyenleviethoang_client().setVisible(true);
        });
    }

        // Nhận file qua socket mới
        private void downloadFileFromPort(int port) {
            if (downloadSaveFile == null) {
                logMessage("No save file selected for download.");
                return;
            }
            try {
                String host = serverHostField.getText().trim();
                logMessage("Connecting to file transfer socket at " + host + ":" + port);
                Socket fileSocket = new Socket(host, port);
                InputStream in = fileSocket.getInputStream();
                FileOutputStream fos = new FileOutputStream(downloadSaveFile);
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalReceived = 0;
                progressBar.setIndeterminate(false);
                progressBar.setMaximum(100);
                progressBar.setValue(0);
                while ((bytesRead = in.read(buffer)) != -1) {
                    fos.write(buffer, 0, bytesRead);
                    totalReceived += bytesRead;
                    int percent = (int) ((totalReceived * 100) / Math.max(1, downloadSaveFile.length()));
                    progressBar.setValue(percent);
                    progressBar.setString("Downloading: " + percent + "%");
                }
                fos.close();
                in.close();
                fileSocket.close();
                logMessage("File download completed. Total received: " + totalReceived + " bytes");
            } catch (Exception e) {
                logMessage("Error downloading file: " + e.getMessage());
                e.printStackTrace();
            }
        }
        
        // Download and decrypt encrypted file
        private void downloadEncryptedFileFromPort(int port) {
            if (downloadSaveFile == null) {
                logMessage("No save file selected for encrypted download.");
                return;
            }
            if (encryptedAesKey == null) {
                logMessage("ERROR: No AES key received for decryption!");
                return;
            }
            
            try {
                logMessage(">>> [Encrypted Download] Starting encrypted file download...");
                
                // 1. Decrypt AES key with RSA private key
                byte[] encryptedKeyBytes = Base64.getDecoder().decode(encryptedAesKey);
                Cipher rsaCipher = Cipher.getInstance("RSA");
                rsaCipher.init(Cipher.DECRYPT_MODE, rsaKeyPair.getPrivate());
                byte[] aesKeyBytes = rsaCipher.doFinal(encryptedKeyBytes);
                javax.crypto.SecretKey aesKey = new javax.crypto.spec.SecretKeySpec(aesKeyBytes, "AES");
                logMessage(">>> [Encrypted Download] Decrypted AES key with RSA private key");
                
                // 2. Initialize AES cipher for decryption
                Cipher aesCipher = Cipher.getInstance("AES");
                aesCipher.init(Cipher.DECRYPT_MODE, aesKey);
                
                // 3. Connect and download encrypted file
                String host = serverHostField.getText().trim();
                logMessage(">>> [Encrypted Download] Connecting to encrypted file transfer port: " + port);
                Socket fileSocket = new Socket(host, port);
                InputStream in = fileSocket.getInputStream();
                FileOutputStream fos = new FileOutputStream(downloadSaveFile);
                
                byte[] buffer = new byte[8192];
                int bytesRead;
                long totalReceived = 0;
                long totalDecrypted = 0;
                
                progressBar.setIndeterminate(false);
                progressBar.setMaximum(100);
                progressBar.setValue(0);
                
                logMessage(">>> [Encrypted Download] Receiving and decrypting file data...");
                
                // Read encrypted data and decrypt on-the-fly
                while ((bytesRead = in.read(buffer)) != -1) {
                    byte[] decryptedBlock = aesCipher.update(buffer, 0, bytesRead);
                    if (decryptedBlock != null) {
                        fos.write(decryptedBlock);
                        totalDecrypted += decryptedBlock.length;
                    }
                    totalReceived += bytesRead;
                    
                    // Update progress
                    if (totalReceived % (50 * 1024) == 0) {
                        int percent = Math.min(95, (int)((totalReceived * 95) / (currentDownloadFileSize + 1000)));
                        progressBar.setValue(percent);
                        progressBar.setString("Downloading & Decrypting: " + percent + "%");
                    }
                }
                
                // Final decryption block
                byte[] finalBlock = aesCipher.doFinal();
                if (finalBlock != null && finalBlock.length > 0) {
                    fos.write(finalBlock);
                    totalDecrypted += finalBlock.length;
                }
                
                fos.close();
                in.close();
                fileSocket.close();
                
                progressBar.setValue(100);
                progressBar.setString("Download Complete!");
                
                logMessage(">>> [Encrypted Download] SUCCESS!");
                logMessage(">>> [Encrypted Download] Encrypted bytes received: " + totalReceived);
                logMessage(">>> [Encrypted Download] Decrypted bytes written: " + totalDecrypted);
                
                // Clear encrypted key for security
                encryptedAesKey = null;
                
            } catch (Exception e) {
                logMessage(">>> ERROR in encrypted file download: " + e.getMessage());
                e.printStackTrace();
                progressBar.setString("Download Failed!");
            }
        }
}