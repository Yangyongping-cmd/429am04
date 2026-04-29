package com.edgesense.alert;

import com.edgesense.config.ConfigManager;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 告警管理器
 * 负责告警的记录、查询、统计，并与异常检测集成
 */
public class AlertManager {
    
    private static final Logger logger = LoggerFactory.getLogger(AlertManager.class);
    
    private static AlertManager instance;
    
    private List<AlertRecord> alertRecords;
    private Map<String, AlertRecord> activeAlerts;
    private Map<AlertLevel, AtomicLong> alertCountByLevel;
    private Map<AlertType, AtomicLong> alertCountByType;
    
    private List<AlertListener> listeners;
    private ObjectMapper objectMapper;
    private DateTimeFormatter timestampFormatter;
    
    private String alertStoragePath;
    private int maxAlertRecords;
    private boolean deduplicationEnabled;
    private int deduplicationWindowSeconds;
    
    private AtomicInteger alertIdCounter;
    private final Object lock = new Object();
    
    private AlertManager() {
        ConfigManager config = ConfigManager.getInstance();
        this.alertStoragePath = config.getProperty("alert.storage.path", "./alerts");
        this.maxAlertRecords = config.getIntProperty("alert.max.records", 1000);
        this.deduplicationEnabled = config.getBooleanProperty("alert.deduplication.enabled", true);
        this.deduplicationWindowSeconds = config.getIntProperty("alert.deduplication.window", 60);
        
        this.alertRecords = new CopyOnWriteArrayList<>();
        this.activeAlerts = new ConcurrentHashMap<>();
        this.listeners = new CopyOnWriteArrayList<>();
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        this.alertIdCounter = new AtomicInteger(0);
        
        this.alertCountByLevel = new ConcurrentHashMap<>();
        this.alertCountByType = new ConcurrentHashMap<>();
        for (AlertLevel level : AlertLevel.values()) {
            alertCountByLevel.put(level, new AtomicLong(0));
        }
        for (AlertType type : AlertType.values()) {
            alertCountByType.put(type, new AtomicLong(0));
        }
        
        initializeAlertDirectory();
        loadAlerts();
    }
    
    public static synchronized AlertManager getInstance() {
        if (instance == null) {
            instance = new AlertManager();
        }
        return instance;
    }
    
    private void initializeAlertDirectory() {
        try {
            Path path = Paths.get(alertStoragePath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                logger.info("告警存储目录已创建: {}", alertStoragePath);
            }
        } catch (IOException e) {
            logger.error("初始化告警目录失败: {}", e.getMessage());
        }
    }
    
    private void loadAlerts() {
        try {
            Path alertsFile = Paths.get(alertStoragePath, "alerts.json");
            if (Files.exists(alertsFile)) {
                @SuppressWarnings("unchecked")
                List<Map<String, Object>> records = objectMapper.readValue(
                        alertsFile.toFile(),
                        List.class
                );
                
                int loadedCount = 0;
                for (Map<String, Object> record : records) {
                    AlertRecord alert = mapToAlertRecord(record);
                    if (alert != null) {
                        alertRecords.add(alert);
                        updateStatistics(alert);
                        if (!alert.isAcknowledged()) {
                            activeAlerts.put(alert.getAlertId(), alert);
                        }
                        loadedCount++;
                    }
                }
                
                logger.info("已加载 {} 条告警记录", loadedCount);
            }
        } catch (Exception e) {
            logger.warn("加载告警记录失败: {}", e.getMessage());
        }
    }
    
    private void saveAlerts() {
        try {
            List<AlertRecord> recordsToSave = getRecentAlerts(maxAlertRecords);
            
            Path alertsFile = Paths.get(alertStoragePath, "alerts.json");
            List<Map<String, Object>> records = new ArrayList<>();
            
            for (AlertRecord record : recordsToSave) {
                records.add(alertRecordToMap(record));
            }
            
            objectMapper.writerWithDefaultPrettyPrinter().writeValue(alertsFile.toFile(), records);
            logger.debug("告警记录已保存，共 {} 条", records.size());
            
        } catch (Exception e) {
            logger.error("保存告警记录失败: {}", e.getMessage());
        }
    }
    
    /**
     * 触发告警
     */
    public AlertRecord triggerAlert(AlertLevel level, AlertType type, 
                                      String source, String message) {
        return triggerAlert(level, type, source, message, null, null);
    }
    
    public AlertRecord triggerAlert(AlertLevel level, AlertType type,
                                      String source, String message, 
                                      String details, Map<String, Object> metadata) {
        synchronized (lock) {
            if (deduplicationEnabled) {
                AlertRecord existing = findDuplicateAlert(level, type, source, message);
                if (existing != null) {
                    existing.incrementOccurrence();
                    logger.info("告警去重: {} (已出现 {} 次)", existing.toShortString(), 
                            existing.getOccurrenceCount());
                    return existing;
                }
            }
            
            AlertRecord alert = new AlertRecord(level, type, source, message);
            alert.setAlertId(generateAlertId());
            alert.setDetails(details);
            
            if (metadata != null) {
                alert.setMetadata(new HashMap<>(metadata));
            }
            
            alertRecords.add(alert);
            activeAlerts.put(alert.getAlertId(), alert);
            updateStatistics(alert);
            
            switch (level) {
                case INFO:
                    logger.info("告警: {}", alert.toShortString());
                    break;
                case WARNING:
                    logger.warn("告警: {}", alert.toShortString());
                    break;
                case CRITICAL:
                case FATAL:
                    logger.error("告警: {}", alert.toShortString());
                    break;
            }
            
            notifyListeners(alert);
            
            if (alertRecords.size() % 10 == 0) {
                saveAlerts();
            }
            
            return alert;
        }
    }
    
    /**
     * 确认告警
     */
    public boolean acknowledgeAlert(String alertId, String acknowledgedBy) {
        AlertRecord alert = activeAlerts.remove(alertId);
        if (alert == null) {
            alert = getAlertById(alertId);
            if (alert == null) {
                logger.warn("告警不存在: {}", alertId);
                return false;
            }
        }
        
        alert.acknowledge(acknowledgedBy);
        
        logger.info("告警已确认: {} (确认人: {})", alert.toShortString(), 
                alert.getAcknowledgedBy());
        
        saveAlerts();
        return true;
    }
    
    /**
     * 获取指定ID的告警
     */
    public AlertRecord getAlertById(String alertId) {
        for (AlertRecord record : alertRecords) {
            if (record.getAlertId().equals(alertId)) {
                return record;
            }
        }
        return null;
    }
    
    /**
     * 获取所有告警记录
     */
    public List<AlertRecord> getAllAlerts() {
        return new ArrayList<>(alertRecords);
    }
    
    /**
     * 获取最近的告警
     */
    public List<AlertRecord> getRecentAlerts(int count) {
        int start = Math.max(0, alertRecords.size() - count);
        List<AlertRecord> result = new ArrayList<>();
        for (int i = start; i < alertRecords.size(); i++) {
            result.add(alertRecords.get(i));
        }
        return result;
    }
    
    /**
     * 获取未确认的活跃告警
     */
    public List<AlertRecord> getActiveAlerts() {
        return new ArrayList<>(activeAlerts.values());
    }
    
    /**
     * 按级别过滤告警
     */
    public List<AlertRecord> getAlertsByLevel(AlertLevel level) {
        return alertRecords.stream()
                .filter(a -> a.getLevel() == level)
                .collect(Collectors.toList());
    }
    
    /**
     * 按类型过滤告警
     */
    public List<AlertRecord> getAlertsByType(AlertType type) {
        return alertRecords.stream()
                .filter(a -> a.getType() == type)
                .collect(Collectors.toList());
    }
    
    /**
     * 按时间范围查询告警
     */
    public List<AlertRecord> getAlertsByTimeRange(LocalDateTime startTime, 
                                                    LocalDateTime endTime) {
        return alertRecords.stream()
                .filter(a -> {
                    LocalDateTime timestamp = a.getTimestamp();
                    if (timestamp == null) return false;
                    if (startTime != null && timestamp.isBefore(startTime)) return false;
                    return endTime == null || !timestamp.isAfter(endTime);
                })
                .collect(Collectors.toList());
    }
    
    /**
     * 清除所有告警（仅用于测试或重置）
     */
    public void clearAllAlerts() {
        alertRecords.clear();
        activeAlerts.clear();
        alertCountByLevel.values().forEach(c -> c.set(0));
        alertCountByType.values().forEach(c -> c.set(0));
        saveAlerts();
        logger.info("所有告警已清除");
    }
    
    /**
     * 获取告警统计
     */
    public AlertStatistics getStatistics() {
        AlertStatistics stats = new AlertStatistics();
        stats.setTotalAlerts(alertRecords.size());
        stats.setActiveAlerts(activeAlerts.size());
        
        for (Map.Entry<AlertLevel, AtomicLong> entry : alertCountByLevel.entrySet()) {
            stats.addCountByLevel(entry.getKey(), entry.getValue().get());
        }
        
        for (Map.Entry<AlertType, AtomicLong> entry : alertCountByType.entrySet()) {
            stats.addCountByType(entry.getKey(), entry.getValue().get());
        }
        
        if (!alertRecords.isEmpty()) {
            stats.setFirstAlertTime(alertRecords.get(0).getTimestamp());
            stats.setLastAlertTime(alertRecords.get(alertRecords.size() - 1).getTimestamp());
        }
        
        return stats;
    }
    
    /**
     * 添加告警监听器
     */
    public void addAlertListener(AlertListener listener) {
        if (listener != null && !listeners.contains(listener)) {
            listeners.add(listener);
            logger.debug("已添加告警监听器");
        }
    }
    
    /**
     * 移除告警监听器
     */
    public void removeAlertListener(AlertListener listener) {
        listeners.remove(listener);
    }
    
    private void notifyListeners(AlertRecord alert) {
        for (AlertListener listener : listeners) {
            try {
                listener.onAlert(alert);
            } catch (Exception e) {
                logger.warn("告警监听器执行失败: {}", e.getMessage());
            }
        }
    }
    
    private AlertRecord findDuplicateAlert(AlertLevel level, AlertType type,
                                             String source, String message) {
        LocalDateTime windowStart = LocalDateTime.now().minusSeconds(deduplicationWindowSeconds);
        
        for (AlertRecord alert : activeAlerts.values()) {
            if (alert.getLevel() == level &&
                    alert.getType() == type &&
                    Objects.equals(alert.getSource(), source) &&
                    Objects.equals(alert.getMessage(), message) &&
                    alert.getLastOccurrenceTime() != null &&
                    alert.getLastOccurrenceTime().isAfter(windowStart)) {
                return alert;
            }
        }
        return null;
    }
    
    private void updateStatistics(AlertRecord alert) {
        if (alert.getLevel() != null) {
            AtomicLong count = alertCountByLevel.get(alert.getLevel());
            if (count != null) {
                count.incrementAndGet();
            }
        }
        
        if (alert.getType() != null) {
            AtomicLong count = alertCountByType.get(alert.getType());
            if (count != null) {
                count.incrementAndGet();
            }
        }
    }
    
    private String generateAlertId() {
        return "ALT" + System.currentTimeMillis() + 
                String.format("%04d", alertIdCounter.getAndIncrement() % 10000);
    }
    
    private Map<String, Object> alertRecordToMap(AlertRecord alert) {
        Map<String, Object> map = new HashMap<>();
        map.put("alertId", alert.getAlertId());
        map.put("level", alert.getLevel() != null ? alert.getLevel().name() : null);
        map.put("type", alert.getType() != null ? alert.getType().name() : null);
        map.put("timestamp", alert.getTimestamp() != null ? 
                alert.getTimestamp().format(timestampFormatter) : null);
        map.put("source", alert.getSource());
        map.put("message", alert.getMessage());
        map.put("details", alert.getDetails());
        map.put("metadata", alert.getMetadata());
        map.put("acknowledged", alert.isAcknowledged());
        map.put("acknowledgedTime", alert.getAcknowledgedTime() != null ? 
                alert.getAcknowledgedTime().format(timestampFormatter) : null);
        map.put("acknowledgedBy", alert.getAcknowledgedBy());
        map.put("occurrenceCount", alert.getOccurrenceCount());
        map.put("firstOccurrenceTime", alert.getFirstOccurrenceTime() != null ? 
                alert.getFirstOccurrenceTime().format(timestampFormatter) : null);
        map.put("lastOccurrenceTime", alert.getLastOccurrenceTime() != null ? 
                alert.getLastOccurrenceTime().format(timestampFormatter) : null);
        return map;
    }
    
    private AlertRecord mapToAlertRecord(Map<String, Object> map) {
        try {
            AlertRecord alert = new AlertRecord();
            alert.setAlertId((String) map.get("alertId"));
            
            String levelStr = (String) map.get("level");
            if (levelStr != null) {
                alert.setLevel(AlertLevel.valueOf(levelStr));
            }
            
            String typeStr = (String) map.get("type");
            if (typeStr != null) {
                alert.setType(AlertType.valueOf(typeStr));
            }
            
            String timestampStr = (String) map.get("timestamp");
            if (timestampStr != null) {
                alert.setTimestamp(LocalDateTime.parse(timestampStr, timestampFormatter));
            }
            
            alert.setSource((String) map.get("source"));
            alert.setMessage((String) map.get("message"));
            alert.setDetails((String) map.get("details"));
            
            @SuppressWarnings("unchecked")
            Map<String, Object> metadata = (Map<String, Object>) map.get("metadata");
            alert.setMetadata(metadata);
            
            alert.setAcknowledged((Boolean) map.get("acknowledged"));
            
            String ackTimeStr = (String) map.get("acknowledgedTime");
            if (ackTimeStr != null) {
                alert.setAcknowledgedTime(LocalDateTime.parse(ackTimeStr, timestampFormatter));
            }
            
            alert.setAcknowledgedBy((String) map.get("acknowledgedBy"));
            
            Object countObj = map.get("occurrenceCount");
            if (countObj instanceof Number) {
                alert.setOccurrenceCount(((Number) countObj).intValue());
            }
            
            String firstOccurStr = (String) map.get("firstOccurrenceTime");
            if (firstOccurStr != null) {
                alert.setFirstOccurrenceTime(LocalDateTime.parse(firstOccurStr, timestampFormatter));
            }
            
            String lastOccurStr = (String) map.get("lastOccurrenceTime");
            if (lastOccurStr != null) {
                alert.setLastOccurrenceTime(LocalDateTime.parse(lastOccurStr, timestampFormatter));
            }
            
            return alert;
        } catch (Exception e) {
            logger.warn("转换告警记录失败: {}", e.getMessage());
            return null;
        }
    }
    
    /**
     * 告警统计信息
     */
    public static class AlertStatistics {
        private int totalAlerts;
        private int activeAlerts;
        private Map<AlertLevel, Long> countByLevel;
        private Map<AlertType, Long> countByType;
        private LocalDateTime firstAlertTime;
        private LocalDateTime lastAlertTime;
        
        public AlertStatistics() {
            this.countByLevel = new HashMap<>();
            this.countByType = new HashMap<>();
        }
        
        public void addCountByLevel(AlertLevel level, long count) {
            this.countByLevel.put(level, count);
        }
        
        public void addCountByType(AlertType type, long count) {
            this.countByType.put(type, count);
        }
        
        public int getTotalAlerts() {
            return totalAlerts;
        }
        
        public void setTotalAlerts(int totalAlerts) {
            this.totalAlerts = totalAlerts;
        }
        
        public int getActiveAlerts() {
            return activeAlerts;
        }
        
        public void setActiveAlerts(int activeAlerts) {
            this.activeAlerts = activeAlerts;
        }
        
        public Map<AlertLevel, Long> getCountByLevel() {
            return countByLevel;
        }
        
        public Map<AlertType, Long> getCountByType() {
            return countByType;
        }
        
        public LocalDateTime getFirstAlertTime() {
            return firstAlertTime;
        }
        
        public void setFirstAlertTime(LocalDateTime firstAlertTime) {
            this.firstAlertTime = firstAlertTime;
        }
        
        public LocalDateTime getLastAlertTime() {
            return lastAlertTime;
        }
        
        public void setLastAlertTime(LocalDateTime lastAlertTime) {
            this.lastAlertTime = lastAlertTime;
        }
    }
    
    /**
     * 告警监听器接口
     * 预留用于扩展通知机制（如邮件、消息队列等）
     */
    public interface AlertListener {
        void onAlert(AlertRecord alert);
    }
}