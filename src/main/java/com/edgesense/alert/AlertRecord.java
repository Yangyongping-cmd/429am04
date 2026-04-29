package com.edgesense.alert;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.Map;

/**
 * 告警记录
 * 存储告警的详细信息
 */
public class AlertRecord {
    
    private String alertId;
    private AlertLevel level;
    private AlertType type;
    private LocalDateTime timestamp;
    private String source;
    private String message;
    private String details;
    private Map<String, Object> metadata;
    private boolean acknowledged;
    private LocalDateTime acknowledgedTime;
    private String acknowledgedBy;
    private int occurrenceCount;
    private LocalDateTime firstOccurrenceTime;
    private LocalDateTime lastOccurrenceTime;
    
    private static final DateTimeFormatter timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    
    public AlertRecord() {
        this.timestamp = LocalDateTime.now();
        this.firstOccurrenceTime = this.timestamp;
        this.lastOccurrenceTime = this.timestamp;
        this.acknowledged = false;
        this.occurrenceCount = 1;
        this.metadata = new HashMap<>();
    }
    
    public AlertRecord(AlertLevel level, AlertType type, String source, String message) {
        this();
        this.level = level;
        this.type = type;
        this.source = source;
        this.message = message;
    }
    
    public String getAlertId() {
        return alertId;
    }
    
    public void setAlertId(String alertId) {
        this.alertId = alertId;
    }
    
    public AlertLevel getLevel() {
        return level;
    }
    
    public void setLevel(AlertLevel level) {
        this.level = level;
    }
    
    public AlertType getType() {
        return type;
    }
    
    public void setType(AlertType type) {
        this.type = type;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public String getSource() {
        return source;
    }
    
    public void setSource(String source) {
        this.source = source;
    }
    
    public String getMessage() {
        return message;
    }
    
    public void setMessage(String message) {
        this.message = message;
    }
    
    public String getDetails() {
        return details;
    }
    
    public void setDetails(String details) {
        this.details = details;
    }
    
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    public void addMetadata(String key, Object value) {
        if (this.metadata == null) {
            this.metadata = new HashMap<>();
        }
        this.metadata.put(key, value);
    }
    
    public boolean isAcknowledged() {
        return acknowledged;
    }
    
    public void setAcknowledged(boolean acknowledged) {
        this.acknowledged = acknowledged;
    }
    
    public LocalDateTime getAcknowledgedTime() {
        return acknowledgedTime;
    }
    
    public void setAcknowledgedTime(LocalDateTime acknowledgedTime) {
        this.acknowledgedTime = acknowledgedTime;
    }
    
    public String getAcknowledgedBy() {
        return acknowledgedBy;
    }
    
    public void setAcknowledgedBy(String acknowledgedBy) {
        this.acknowledgedBy = acknowledgedBy;
    }
    
    public int getOccurrenceCount() {
        return occurrenceCount;
    }
    
    public void setOccurrenceCount(int occurrenceCount) {
        this.occurrenceCount = occurrenceCount;
    }
    
    public void incrementOccurrence() {
        this.occurrenceCount++;
        this.lastOccurrenceTime = LocalDateTime.now();
    }
    
    public LocalDateTime getFirstOccurrenceTime() {
        return firstOccurrenceTime;
    }
    
    public void setFirstOccurrenceTime(LocalDateTime firstOccurrenceTime) {
        this.firstOccurrenceTime = firstOccurrenceTime;
    }
    
    public LocalDateTime getLastOccurrenceTime() {
        return lastOccurrenceTime;
    }
    
    public void setLastOccurrenceTime(LocalDateTime lastOccurrenceTime) {
        this.lastOccurrenceTime = lastOccurrenceTime;
    }
    
    public void acknowledge(String acknowledgedBy) {
        this.acknowledged = true;
        this.acknowledgedTime = LocalDateTime.now();
        this.acknowledgedBy = acknowledgedBy != null ? acknowledgedBy : "系统";
    }
    
    public String getFormattedTimestamp() {
        return timestamp != null ? timestamp.format(timestampFormatter) : "";
    }
    
    public String getFormattedFirstOccurrenceTime() {
        return firstOccurrenceTime != null ? firstOccurrenceTime.format(timestampFormatter) : "";
    }
    
    public String getFormattedLastOccurrenceTime() {
        return lastOccurrenceTime != null ? lastOccurrenceTime.format(timestampFormatter) : "";
    }
    
    public String getLevelIcon() {
        if (level == null) return "?";
        switch (level) {
            case INFO: return "ℹ";
            case WARNING: return "⚠";
            case CRITICAL: return "⛔";
            case FATAL: return "💀";
            default: return "?";
        }
    }
    
    public String getLevelName() {
        return level != null ? level.getDescription() : "未知";
    }
    
    public String getTypeName() {
        return type != null ? type.getName() : "未知";
    }
    
    @Override
    public String toString() {
        return String.format("[%s] %s %s: %s (来源: %s, 次数: %d)",
                getFormattedTimestamp(),
                getLevelIcon(),
                getLevelName(),
                message != null ? message : "",
                source != null ? source : "未知",
                occurrenceCount);
    }
    
    public String toShortString() {
        return String.format("[%s] %s %s",
                getFormattedTimestamp(),
                getLevelIcon(),
                message != null ? message : "");
    }
}