package com.edgesense.backup;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.SensorData;
import com.edgesense.storage.DataCache;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.*;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;
import java.util.zip.ZipOutputStream;

/**
 * 备份管理器
 * 负责数据备份和恢复功能
 */
public class BackupManager {
    
    private static final Logger logger = LoggerFactory.getLogger(BackupManager.class);
    
    private static BackupManager instance;
    private String backupPath;
    private String dataPath;
    private int maxBackupCount;
    private boolean autoBackupEnabled;
    private long autoBackupInterval;
    
    private List<BackupRecord> backupRecords;
    private ObjectMapper objectMapper;
    private DateTimeFormatter timestampFormatter;
    private DateTimeFormatter filenameFormatter;
    
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> autoBackupTask;
    private AtomicBoolean running;
    
    private BackupManager() {
        ConfigManager config = ConfigManager.getInstance();
        this.backupPath = config.getProperty("backup.path", "./backups");
        this.dataPath = config.getProperty("storage.database.path", "./data");
        this.maxBackupCount = config.getIntProperty("backup.max.count", 10);
        this.autoBackupEnabled = config.getBooleanProperty("backup.auto.enabled", false);
        this.autoBackupInterval = config.getLongProperty("backup.auto.interval", 24 * 60 * 60 * 1000);
        
        this.backupRecords = new ArrayList<>();
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        this.filenameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
        this.running = new AtomicBoolean(false);
        
        initializeBackupDirectory();
        loadBackupRecords();
    }
    
    public static synchronized BackupManager getInstance() {
        if (instance == null) {
            instance = new BackupManager();
        }
        return instance;
    }
    
    private void initializeBackupDirectory() {
        try {
            Path path = Paths.get(backupPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                logger.info("备份目录已创建: {}", backupPath);
            }
        } catch (IOException e) {
            logger.error("初始化备份目录失败: {}", e.getMessage());
        }
    }
    
    private void loadBackupRecords() {
        try {
            Path recordsFile = Paths.get(backupPath, "backup_records.json");
            if (Files.exists(recordsFile)) {
                List<Map<String, Object>> records = objectMapper.readValue(
                        recordsFile.toFile(),
                        new com.fasterxml.jackson.core.type.TypeReference<List<Map<String, Object>>>() {}
                );
                
                for (Map<String, Object> record : records) {
                    BackupRecord br = mapToBackupRecord(record);
                    if (br != null) {
                        backupRecords.add(br);
                    }
                }
                
                logger.info("已加载 {} 条备份记录", backupRecords.size());
            }
        } catch (Exception e) {
            logger.warn("加载备份记录失败: {}", e.getMessage());
        }
    }
    
    private void saveBackupRecords() {
        try {
            Path recordsFile = Paths.get(backupPath, "backup_records.json");
            
            List<Map<String, Object>> records = new ArrayList<>();
            for (BackupRecord record : backupRecords) {
                records.add(backupRecordToMap(record));
            }
            
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(recordsFile.toFile(), records);
            logger.debug("备份记录已保存");
            
        } catch (Exception e) {
            logger.error("保存备份记录失败: {}", e.getMessage());
        }
    }
    
    /**
     * 创建手动备份
     */
    public BackupRecord createBackup(String description) {
        return createBackup(description, false);
    }
    
    public BackupRecord createBackup(String description, boolean compress) {
        logger.info("正在创建数据备份...");
        
        try {
            String backupId = generateBackupId();
            String timestamp = LocalDateTime.now().format(filenameFormatter);
            String backupName = "backup_" + timestamp;
            
            Path backupDir = Paths.get(backupPath, backupId);
            Files.createDirectories(backupDir);
            
            List<SensorData> allData = DataCache.getInstance().getAllData();
            
            Path dataFile = backupDir.resolve("sensor_data.json");
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(
                    dataFile.toFile(),
                    allData.stream().map(this::sensorDataToMap).collect(Collectors.toList())
            );
            
            Path dataDir = Paths.get(dataPath);
            if (Files.exists(dataDir)) {
                Path targetDir = backupDir.resolve("data_files");
                Files.createDirectories(targetDir);
                copyDirectory(dataDir, targetDir);
            }
            
            BackupRecord record = new BackupRecord(backupId, backupName);
            record.setDataCount(allData.size());
            record.setBackupPath(backupDir.toString());
            record.setDescription(description != null ? description : "手动备份");
            record.setBackupType("MANUAL");
            record.setCompressed(false);
            
            record.setFileSize(calculateDirectorySize(backupDir));
            
            if (compress) {
                Path zipFile = Paths.get(backupPath, backupName + ".zip");
                compressDirectory(backupDir, zipFile);
                
                record.setBackupPath(zipFile.toString());
                record.setCompressed(true);
                record.setFileSize(Files.size(zipFile));
                
                deleteDirectory(backupDir);
            }
            
            backupRecords.add(record);
            saveBackupRecords();
            
            cleanupOldBackups();
            
            logger.info("备份创建成功: {} ({}条数据, {})", 
                    backupName, record.getDataCount(), record.getFormattedFileSize());
            
            return record;
            
        } catch (Exception e) {
            logger.error("创建备份失败: {}", e.getMessage(), e);
            return null;
        }
    }
    
    /**
     * 从备份恢复数据
     */
    public boolean restoreBackup(String backupId) {
        logger.info("正在从备份恢复数据: {}", backupId);
        
        BackupRecord record = getBackupRecord(backupId);
        if (record == null) {
            logger.error("备份记录不存在: {}", backupId);
            return false;
        }
        
        try {
            Path backupPath = Paths.get(record.getBackupPath());
            
            if (!Files.exists(backupPath)) {
                logger.error("备份文件不存在: {}", record.getBackupPath());
                return false;
            }
            
            Path tempDir = Paths.get(this.backupPath, "restore_temp_" + System.currentTimeMillis());
            
            try {
                if (record.isCompressed()) {
                    extractZip(backupPath, tempDir);
                } else {
                    tempDir = backupPath;
                }
                
                Path dataFile = tempDir.resolve("sensor_data.json");
                if (Files.exists(dataFile)) {
                    @SuppressWarnings("unchecked")
                    List<Map<String, Object>> dataMaps = objectMapper.readValue(
                            dataFile.toFile(),
                            List.class
                    );
                    
                    DataCache.getInstance().clearCache();
                    
                    for (Map<String, Object> map : dataMaps) {
                        SensorData data = mapToSensorData(map);
                        if (data != null) {
                            DataCache.getInstance().addData(data);
                        }
                    }
                    
                    logger.info("已恢复 {} 条数据到缓存", dataMaps.size());
                }
                
                Path dataFilesDir = tempDir.resolve("data_files");
                if (Files.exists(dataFilesDir)) {
                    Path targetDataDir = Paths.get(dataPath);
                    
                    if (Files.exists(targetDataDir)) {
                        Path backupDataDir = Paths.get(this.backupPath, "data_backup_" + System.currentTimeMillis());
                        Files.move(targetDataDir, backupDataDir);
                        logger.info("已将原数据目录备份到: {}", backupDataDir);
                    }
                    
                    copyDirectory(dataFilesDir, targetDataDir);
                    logger.info("已恢复数据文件到: {}", dataPath);
                }
                
                logger.info("数据恢复完成: {}", backupId);
                return true;
                
            } finally {
                if (record.isCompressed() && Files.exists(tempDir)) {
                    deleteDirectory(tempDir);
                }
            }
            
        } catch (Exception e) {
            logger.error("恢复备份失败: {}", e.getMessage(), e);
            return false;
        }
    }
    
    /**
     * 获取所有备份记录
     */
    public List<BackupRecord> getAllBackupRecords() {
        return new ArrayList<>(backupRecords);
    }
    
    /**
     * 获取指定备份记录
     */
    public BackupRecord getBackupRecord(String backupId) {
        for (BackupRecord record : backupRecords) {
            if (record.getBackupId().equals(backupId)) {
                return record;
            }
        }
        return null;
    }
    
    /**
     * 删除备份
     */
    public boolean deleteBackup(String backupId) {
        BackupRecord record = getBackupRecord(backupId);
        if (record == null) {
            logger.warn("备份记录不存在: {}", backupId);
            return false;
        }
        
        try {
            Path backupPath = Paths.get(record.getBackupPath());
            if (Files.exists(backupPath)) {
                if (Files.isDirectory(backupPath)) {
                    deleteDirectory(backupPath);
                } else {
                    Files.delete(backupPath);
                }
            }
            
            backupRecords.remove(record);
            saveBackupRecords();
            
            logger.info("备份已删除: {}", backupId);
            return true;
            
        } catch (Exception e) {
            logger.error("删除备份失败: {}", e.getMessage());
            return false;
        }
    }
    
    /**
     * 启动自动备份
     */
    public void startAutoBackup() {
        if (running.get()) {
            logger.warn("自动备份已经在运行");
            return;
        }
        
        if (!autoBackupEnabled) {
            logger.info("自动备份未启用");
            return;
        }
        
        logger.info("正在启动自动备份，间隔: {}ms", autoBackupInterval);
        
        scheduler = Executors.newSingleThreadScheduledExecutor();
        autoBackupTask = scheduler.scheduleAtFixedRate(
                () -> {
                    logger.info("执行自动备份...");
                    createBackup("自动备份 - " + LocalDateTime.now().format(timestampFormatter));
                },
                autoBackupInterval,
                autoBackupInterval,
                TimeUnit.MILLISECONDS
        );
        
        running.set(true);
        logger.info("自动备份已启动");
    }
    
    /**
     * 停止自动备份
     */
    public void stopAutoBackup() {
        if (!running.get()) {
            logger.warn("自动备份未运行");
            return;
        }
        
        logger.info("正在停止自动备份...");
        
        if (autoBackupTask != null) {
            autoBackupTask.cancel(false);
        }
        
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        running.set(false);
        logger.info("自动备份已停止");
    }
    
    private void cleanupOldBackups() {
        if (backupRecords.size() <= maxBackupCount) {
            return;
        }
        
        logger.info("清理旧备份，当前数量: {}, 最大保留: {}", backupRecords.size(), maxBackupCount);
        
        Collections.sort(backupRecords, (r1, r2) -> 
                r2.getCreateTime().compareTo(r1.getCreateTime()));
        
        while (backupRecords.size() > maxBackupCount) {
            BackupRecord oldRecord = backupRecords.remove(backupRecords.size() - 1);
            deleteBackup(oldRecord.getBackupId());
            logger.info("已删除旧备份: {}", oldRecord.getBackupName());
        }
    }
    
    private String generateBackupId() {
        return "BK" + System.currentTimeMillis() + 
                String.format("%04d", new Random().nextInt(10000));
    }
    
    private long calculateDirectorySize(Path dir) throws IOException {
        if (!Files.exists(dir)) return 0;
        
        final long[] size = {0};
        Files.walk(dir)
                .filter(Files::isRegularFile)
                .forEach(file -> {
                    try {
                        size[0] += Files.size(file);
                    } catch (IOException e) {
                        logger.warn("无法获取文件大小: {}", file);
                    }
                });
        return size[0];
    }
    
    private void copyDirectory(Path source, Path target) throws IOException {
        Files.walk(source)
                .forEach(path -> {
                    try {
                        Path targetPath = target.resolve(source.relativize(path));
                        if (Files.isDirectory(path)) {
                            if (!Files.exists(targetPath)) {
                                Files.createDirectories(targetPath);
                            }
                        } else {
                            Files.copy(path, targetPath, StandardCopyOption.REPLACE_EXISTING);
                        }
                    } catch (IOException e) {
                        logger.warn("复制文件失败: {}", path);
                    }
                });
    }
    
    private void deleteDirectory(Path dir) throws IOException {
        if (!Files.exists(dir)) return;
        
        Files.walk(dir)
                .sorted(Comparator.reverseOrder())
                .forEach(path -> {
                    try {
                        Files.delete(path);
                    } catch (IOException e) {
                        logger.warn("删除文件失败: {}", path);
                    }
                });
    }
    
    private void compressDirectory(Path sourceDir, Path targetZip) throws IOException {
        try (ZipOutputStream zos = new ZipOutputStream(new FileOutputStream(targetZip.toFile()))) {
            Files.walk(sourceDir)
                    .filter(Files::isRegularFile)
                    .forEach(file -> {
                        try {
                            String entryName = sourceDir.relativize(file).toString();
                            ZipEntry zipEntry = new ZipEntry(entryName);
                            zos.putNextEntry(zipEntry);
                            Files.copy(file, zos);
                            zos.closeEntry();
                        } catch (IOException e) {
                            logger.warn("压缩文件失败: {}", file);
                        }
                    });
        }
    }
    
    private void extractZip(Path zipFile, Path targetDir) throws IOException {
        if (!Files.exists(targetDir)) {
            Files.createDirectories(targetDir);
        }
        
        try (ZipInputStream zis = new ZipInputStream(new FileInputStream(zipFile.toFile()))) {
            ZipEntry entry;
            while ((entry = zis.getNextEntry()) != null) {
                Path entryPath = targetDir.resolve(entry.getName());
                
                if (entry.isDirectory()) {
                    Files.createDirectories(entryPath);
                } else {
                    Path parentDir = entryPath.getParent();
                    if (!Files.exists(parentDir)) {
                        Files.createDirectories(parentDir);
                    }
                    
                    Files.copy(zis, entryPath, StandardCopyOption.REPLACE_EXISTING);
                }
                
                zis.closeEntry();
            }
        }
    }
    
    private Map<String, Object> sensorDataToMap(SensorData data) {
        Map<String, Object> map = new HashMap<>();
        map.put("sensorId", data.getSensorId());
        map.put("sensorType", data.getSensorType());
        map.put("value", data.getValue());
        map.put("unit", data.getUnit());
        map.put("timestamp", data.getTimestamp() != null ? 
                data.getTimestamp().format(timestampFormatter) : null);
        map.put("quality", data.getQuality());
        map.put("metadata", data.getMetadata());
        return map;
    }
    
    private SensorData mapToSensorData(Map<String, Object> map) {
        try {
            SensorData data = new SensorData();
            data.setSensorId((String) map.get("sensorId"));
            data.setSensorType((String) map.get("sensorType"));
            data.setValue(((Number) map.get("value")).doubleValue());
            data.setUnit((String) map.get("unit"));
            
            String timestampStr = (String) map.get("timestamp");
            if (timestampStr != null) {
                data.setTimestamp(LocalDateTime.parse(timestampStr, timestampFormatter));
            }
            
            data.setQuality((String) map.get("quality"));
            
            @SuppressWarnings("unchecked")
            Map<String, Object> metadata = (Map<String, Object>) map.get("metadata");
            data.setMetadata(metadata);
            
            return data;
        } catch (Exception e) {
            logger.warn("转换数据失败: {}", e.getMessage());
            return null;
        }
    }
    
    private Map<String, Object> backupRecordToMap(BackupRecord record) {
        Map<String, Object> map = new HashMap<>();
        map.put("backupId", record.getBackupId());
        map.put("backupName", record.getBackupName());
        map.put("createTime", record.getCreateTime() != null ? 
                record.getCreateTime().format(timestampFormatter) : null);
        map.put("backupPath", record.getBackupPath());
        map.put("dataCount", record.getDataCount());
        map.put("fileSize", record.getFileSize());
        map.put("description", record.getDescription());
        map.put("backupType", record.getBackupType());
        map.put("compressed", record.isCompressed());
        return map;
    }
    
    private BackupRecord mapToBackupRecord(Map<String, Object> map) {
        try {
            BackupRecord record = new BackupRecord();
            record.setBackupId((String) map.get("backupId"));
            record.setBackupName((String) map.get("backupName"));
            
            String createTimeStr = (String) map.get("createTime");
            if (createTimeStr != null) {
                record.setCreateTime(LocalDateTime.parse(createTimeStr, timestampFormatter));
            }
            
            record.setBackupPath((String) map.get("backupPath"));
            record.setDataCount(((Number) map.get("dataCount")).longValue());
            record.setFileSize(((Number) map.get("fileSize")).longValue());
            record.setDescription((String) map.get("description"));
            record.setBackupType((String) map.get("backupType"));
            record.setCompressed((Boolean) map.get("compressed"));
            
            return record;
        } catch (Exception e) {
            logger.warn("转换备份记录失败: {}", e.getMessage());
            return null;
        }
    }
    
    public boolean isAutoBackupEnabled() {
        return autoBackupEnabled;
    }
    
    public void setAutoBackupEnabled(boolean autoBackupEnabled) {
        this.autoBackupEnabled = autoBackupEnabled;
    }
    
    public long getAutoBackupInterval() {
        return autoBackupInterval;
    }
    
    public void setAutoBackupInterval(long autoBackupInterval) {
        this.autoBackupInterval = autoBackupInterval;
    }
    
    public int getMaxBackupCount() {
        return maxBackupCount;
    }
    
    public void setMaxBackupCount(int maxBackupCount) {
        this.maxBackupCount = maxBackupCount;
    }
    
    public String getBackupPath() {
        return backupPath;
    }
}