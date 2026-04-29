package com.edgesense.storage;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.SensorData;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.stream.Collectors;

/**
 * 数据存储管理器
 * 负责将传感器数据持久化到本地文件系统
 */
public class DataStorageManager {
    
    private static final Logger logger = LoggerFactory.getLogger(DataStorageManager.class);
    
    private static DataStorageManager instance;
    private String storagePath;
    private int batchSize;
    private int maxRetentionDays;
    private Map<String, List<SensorData>> writeBuffer;
    private ObjectMapper objectMapper;
    private ScheduledExecutorService scheduler;
    private DateTimeFormatter dateFormatter;
    private DateTimeFormatter timestampFormatter;
    
    private DataStorageManager() {
        ConfigManager config = ConfigManager.getInstance();
        this.storagePath = config.getProperty("storage.database.path", "./data");
        this.batchSize = config.getIntProperty("storage.batch.size", 100);
        this.maxRetentionDays = config.getIntProperty("storage.retention.days", 30);
        this.writeBuffer = new ConcurrentHashMap<>();
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.dateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd");
        this.timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        
        initializeStorage();
        startBackgroundTasks();
    }
    
    public static synchronized DataStorageManager getInstance() {
        if (instance == null) {
            instance = new DataStorageManager();
        }
        return instance;
    }
    
    private void initializeStorage() {
        try {
            Path path = Paths.get(storagePath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                logger.info("数据存储目录已创建: {}", storagePath);
            } else {
                logger.info("数据存储目录已存在: {}", storagePath);
            }
        } catch (IOException e) {
            logger.error("初始化数据存储目录失败: {}", e.getMessage());
        }
    }
    
    private void startBackgroundTasks() {
        scheduler = Executors.newSingleThreadScheduledExecutor();
        
        scheduler.scheduleAtFixedRate(
                this::flushBuffer,
                5,
                5,
                TimeUnit.MINUTES
        );
        
        scheduler.scheduleAtFixedRate(
                this::cleanOldData,
                1,
                1,
                TimeUnit.DAYS
        );
        
        logger.info("后台存储任务已启动");
    }
    
    public void storeData(SensorData data) {
        if (data == null) {
            return;
        }
        
        String sensorId = data.getSensorId();
        
        writeBuffer.compute(sensorId, (id, existingList) -> {
            if (existingList == null) {
                existingList = Collections.synchronizedList(new ArrayList<>());
            }
            
            synchronized (existingList) {
                existingList.add(data);
                
                if (existingList.size() >= batchSize) {
                    flushSensorData(sensorId, existingList);
                    return Collections.synchronizedList(new ArrayList<>());
                }
            }
            
            return existingList;
        });
        
        logger.debug("数据已添加到存储缓冲区: {}", data);
    }
    
    public void storeDataList(List<SensorData> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            return;
        }
        
        for (SensorData data : dataList) {
            storeData(data);
        }
    }
    
    private void flushSensorData(String sensorId, List<SensorData> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            return;
        }
        
        try {
            Map<String, List<SensorData>> dataByDate = dataList.stream()
                    .collect(Collectors.groupingBy(
                            data -> data.getTimestamp().format(dateFormatter)
                    ));
            
            for (Map.Entry<String, List<SensorData>> entry : dataByDate.entrySet()) {
                String date = entry.getKey();
                List<SensorData> dateData = entry.getValue();
                
                Path dateDir = Paths.get(storagePath, sensorId, date);
                Files.createDirectories(dateDir);
                
                String timestamp = LocalDateTime.now().format(timestampFormatter)
                        .replace(":", "-").replace(" ", "_");
                Path dataFile = dateDir.resolve("data_" + timestamp + ".json");
                
                List<Map<String, Object>> dataMaps = dateData.stream()
                        .map(this::sensorDataToMap)
                        .collect(Collectors.toList());
                
                objectMapper.writeValue(dataFile.toFile(), dataMaps);
                logger.info("已写入 {} 条数据到文件: {}", dateData.size(), dataFile);
            }
            
        } catch (IOException e) {
            logger.error("刷新传感器数据失败: {} - {}", sensorId, e.getMessage());
        }
    }
    
    private Map<String, Object> sensorDataToMap(SensorData data) {
        Map<String, Object> map = new HashMap<>();
        map.put("sensorId", data.getSensorId());
        map.put("sensorType", data.getSensorType());
        map.put("value", data.getValue());
        map.put("unit", data.getUnit());
        map.put("timestamp", data.getTimestamp().format(timestampFormatter));
        map.put("quality", data.getQuality());
        
        if (data.getMetadata() != null) {
            map.put("metadata", data.getMetadata());
        }
        
        return map;
    }
    
    public void flushBuffer() {
        logger.info("正在刷新存储缓冲区...");
        
        for (Map.Entry<String, List<SensorData>> entry : writeBuffer.entrySet()) {
            String sensorId = entry.getKey();
            List<SensorData> dataList = entry.getValue();
            
            synchronized (dataList) {
                if (!dataList.isEmpty()) {
                    flushSensorData(sensorId, dataList);
                    dataList.clear();
                }
            }
        }
        
        logger.info("存储缓冲区刷新完成");
    }
    
    public List<SensorData> loadData(String sensorId, LocalDateTime startTime, LocalDateTime endTime) {
        List<SensorData> result = new ArrayList<>();
        
        try {
            Path sensorDir = Paths.get(storagePath, sensorId);
            if (!Files.exists(sensorDir)) {
                logger.warn("传感器数据目录不存在: {}", sensorId);
                return result;
            }
            
            LocalDate startDate = startTime.toLocalDate();
            LocalDate endDate = endTime.toLocalDate();
            
            for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
                String dateStr = date.format(dateFormatter);
                Path dateDir = sensorDir.resolve(dateStr);
                
                if (!Files.exists(dateDir)) {
                    continue;
                }
                
                Files.list(dateDir)
                        .filter(path -> path.toString().endsWith(".json"))
                        .forEach(path -> {
                            try {
                                List<Map<String, Object>> dataMaps = objectMapper.readValue(
                                        path.toFile(),
                                        new TypeReference<List<Map<String, Object>>>() {}
                                );
                                
                                for (Map<String, Object> map : dataMaps) {
                                    SensorData data = mapToSensorData(map);
                                    if (data != null) {
                                        LocalDateTime timestamp = data.getTimestamp();
                                        if ((timestamp.isEqual(startTime) || timestamp.isAfter(startTime))
                                                && (timestamp.isEqual(endTime) || timestamp.isBefore(endTime))) {
                                            result.add(data);
                                        }
                                    }
                                }
                                
                            } catch (IOException e) {
                                logger.error("读取数据文件失败: {} - {}", path, e.getMessage());
                            }
                        });
            }
            
        } catch (IOException e) {
            logger.error("加载数据失败: {}", e.getMessage());
        }
        
        return result;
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
            if (metadata != null) {
                data.setMetadata(metadata);
            }
            
            return data;
            
        } catch (Exception e) {
            logger.error("转换数据失败: {}", e.getMessage());
            return null;
        }
    }
    
    private void cleanOldData() {
        logger.info("正在清理过期数据...");
        
        try {
            Path storageDir = Paths.get(storagePath);
            if (!Files.exists(storageDir)) {
                return;
            }
            
            LocalDate cutoffDate = LocalDate.now().minusDays(maxRetentionDays);
            
            Files.list(storageDir)
                    .filter(Files::isDirectory)
                    .forEach(sensorDir -> {
                        try {
                            Files.list(sensorDir)
                                    .filter(Files::isDirectory)
                                    .forEach(dateDir -> {
                                        try {
                                            String dateStr = dateDir.getFileName().toString();
                                            LocalDate date = LocalDate.parse(dateStr, dateFormatter);
                                            
                                            if (date.isBefore(cutoffDate)) {
                                                deleteDirectory(dateDir);
                                                logger.info("已删除过期数据目录: {}", dateDir);
                                            }
                                            
                                        } catch (Exception e) {
                                            logger.error("清理数据目录失败: {} - {}", dateDir, e.getMessage());
                                        }
                                    });
                        } catch (IOException e) {
                            logger.error("遍历传感器目录失败: {} - {}", sensorDir, e.getMessage());
                        }
                    });
            
            logger.info("过期数据清理完成");
            
        } catch (IOException e) {
            logger.error("清理过期数据失败: {}", e.getMessage());
        }
    }
    
    private void deleteDirectory(Path path) throws IOException {
        if (Files.isDirectory(path)) {
            Files.list(path).forEach(child -> {
                try {
                    deleteDirectory(child);
                } catch (IOException e) {
                    logger.error("删除目录失败: {} - {}", child, e.getMessage());
                }
            });
        }
        Files.delete(path);
    }
    
    public void shutdown() {
        logger.info("正在关闭数据存储管理器...");
        
        flushBuffer();
        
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
        
        logger.info("数据存储管理器已关闭");
    }
    
    public String getStoragePath() {
        return storagePath;
    }
    
    public int getBatchSize() {
        return batchSize;
    }
    
    public int getMaxRetentionDays() {
        return maxRetentionDays;
    }
}