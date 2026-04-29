package com.edgesense.backup;

import java.time.LocalDateTime;

/**
 * 备份记录
 * 存储备份的元数据信息
 */
public class BackupRecord {
    
    private String backupId;
    private String backupName;
    private LocalDateTime createTime;
    private String backupPath;
    private long dataCount;
    private long fileSize;
    private String description;
    private String backupType;
    private boolean compressed;
    
    public BackupRecord() {
        this.createTime = LocalDateTime.now();
    }
    
    public BackupRecord(String backupId, String backupName) {
        this();
        this.backupId = backupId;
        this.backupName = backupName;
    }
    
    public String getBackupId() {
        return backupId;
    }
    
    public void setBackupId(String backupId) {
        this.backupId = backupId;
    }
    
    public String getBackupName() {
        return backupName;
    }
    
    public void setBackupName(String backupName) {
        this.backupName = backupName;
    }
    
    public LocalDateTime getCreateTime() {
        return createTime;
    }
    
    public void setCreateTime(LocalDateTime createTime) {
        this.createTime = createTime;
    }
    
    public String getBackupPath() {
        return backupPath;
    }
    
    public void setBackupPath(String backupPath) {
        this.backupPath = backupPath;
    }
    
    public long getDataCount() {
        return dataCount;
    }
    
    public void setDataCount(long dataCount) {
        this.dataCount = dataCount;
    }
    
    public long getFileSize() {
        return fileSize;
    }
    
    public void setFileSize(long fileSize) {
        this.fileSize = fileSize;
    }
    
    public String getDescription() {
        return description;
    }
    
    public void setDescription(String description) {
        this.description = description;
    }
    
    public String getBackupType() {
        return backupType;
    }
    
    public void setBackupType(String backupType) {
        this.backupType = backupType;
    }
    
    public boolean isCompressed() {
        return compressed;
    }
    
    public void setCompressed(boolean compressed) {
        this.compressed = compressed;
    }
    
    public String getFormattedFileSize() {
        if (fileSize < 1024) {
            return fileSize + " B";
        } else if (fileSize < 1024 * 1024) {
            return String.format("%.2f KB", fileSize / 1024.0);
        } else if (fileSize < 1024 * 1024 * 1024) {
            return String.format("%.2f MB", fileSize / (1024.0 * 1024.0));
        } else {
            return String.format("%.2f GB", fileSize / (1024.0 * 1024.0 * 1024.0));
        }
    }
    
    @Override
    public String toString() {
        return "BackupRecord{" +
                "backupId='" + backupId + '\'' +
                ", backupName='" + backupName + '\'' +
                ", createTime=" + createTime +
                ", dataCount=" + dataCount +
                ", fileSize=" + getFormattedFileSize() +
                ", backupType='" + backupType + '\'' +
                '}';
    }
}