package com.edgesense.alert;

/**
 * 告警级别
 */
public enum AlertLevel {
    
    INFO("信息", 1),
    WARNING("警告", 2),
    CRITICAL("严重", 3),
    FATAL("致命", 4);
    
    private final String description;
    private final int priority;
    
    AlertLevel(String description, int priority) {
        this.description = description;
        this.priority = priority;
    }
    
    public String getDescription() {
        return description;
    }
    
    public int getPriority() {
        return priority;
    }
    
    public boolean isMoreSevereThan(AlertLevel other) {
        return this.priority > other.priority;
    }
    
    @Override
    public String toString() {
        return this.name() + "(" + description + ")";
    }
}