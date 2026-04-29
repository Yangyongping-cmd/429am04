package com.edgesense.alert;

/**
 * 告警类型
 */
public enum AlertType {
    
    SENSOR_ANOMALY("传感器异常", "检测到传感器数据异常"),
    SENSOR_OFFLINE("传感器离线", "传感器连接断开或不可用"),
    HIGH_CPU_USAGE("CPU使用率过高", "CPU使用率超过阈值"),
    HIGH_MEMORY_USAGE("内存使用率过高", "内存使用率超过阈值"),
    HIGH_DISK_USAGE("磁盘使用率过高", "磁盘使用率超过阈值"),
    DATA_LOSS("数据丢失", "检测到可能的数据丢失"),
    TREND_CHANGE("趋势变化", "检测到数据趋势发生显著变化"),
    SYSTEM_ERROR("系统错误", "系统运行时发生错误"),
    CONFIG_CHANGE("配置变更", "系统配置发生变更"),
    BACKUP_COMPLETED("备份完成", "数据备份已完成"),
    RESTORE_COMPLETED("恢复完成", "数据恢复已完成");
    
    private final String name;
    private final String description;
    
    AlertType(String name, String description) {
        this.name = name;
        this.description = description;
    }
    
    public String getName() {
        return name;
    }
    
    public String getDescription() {
        return description;
    }
    
    public static AlertType fromName(String name) {
        if (name == null) return null;
        for (AlertType type : values()) {
            if (type.name.equals(name) || type.name().equals(name)) {
                return type;
            }
        }
        return null;
    }
    
    @Override
    public String toString() {
        return this.name() + ": " + name + " - " + description;
    }
}