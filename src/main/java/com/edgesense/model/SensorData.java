package com.edgesense.model;

import java.time.LocalDateTime;
import java.util.Map;

/**
 * 传感器数据模型
 * 表示从传感器采集到的原始数据
 */
public class SensorData {
    
    private String id;
    private String sensorId;
    private String sensorType;
    private double value;
    private String unit;
    private LocalDateTime timestamp;
    private Map<String, Object> metadata;
    private String quality;
    
    public SensorData() {
        this.timestamp = LocalDateTime.now();
    }
    
    public SensorData(String sensorId, String sensorType, double value, String unit) {
        this();
        this.sensorId = sensorId;
        this.sensorType = sensorType;
        this.value = value;
        this.unit = unit;
    }
    
    public SensorData(String sensorId, String sensorType, double value, String unit, 
                      Map<String, Object> metadata) {
        this(sensorId, sensorType, value, unit);
        this.metadata = metadata;
    }
    
    public String getId() {
        return id;
    }
    
    public void setId(String id) {
        this.id = id;
    }
    
    public String getSensorId() {
        return sensorId;
    }
    
    public void setSensorId(String sensorId) {
        this.sensorId = sensorId;
    }
    
    public String getSensorType() {
        return sensorType;
    }
    
    public void setSensorType(String sensorType) {
        this.sensorType = sensorType;
    }
    
    public double getValue() {
        return value;
    }
    
    public void setValue(double value) {
        this.value = value;
    }
    
    public String getUnit() {
        return unit;
    }
    
    public void setUnit(String unit) {
        this.unit = unit;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public Map<String, Object> getMetadata() {
        return metadata;
    }
    
    public void setMetadata(Map<String, Object> metadata) {
        this.metadata = metadata;
    }
    
    public String getQuality() {
        return quality;
    }
    
    public void setQuality(String quality) {
        this.quality = quality;
    }
    
    @Override
    public String toString() {
        return "SensorData{" +
                "id='" + id + '\'' +
                ", sensorId='" + sensorId + '\'' +
                ", sensorType='" + sensorType + '\'' +
                ", value=" + value +
                ", unit='" + unit + '\'' +
                ", timestamp=" + timestamp +
                '}';
    }
}