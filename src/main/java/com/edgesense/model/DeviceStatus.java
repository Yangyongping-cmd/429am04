package com.edgesense.model;

import java.time.LocalDateTime;

/**
 * 设备状态模型
 * 表示边缘设备的运行状态
 */
public class DeviceStatus {
    
    private String deviceId;
    private String deviceName;
    private LocalDateTime timestamp;
    private double cpuUsage;
    private double memoryUsage;
    private double diskUsage;
    private double networkIn;
    private double networkOut;
    private int sensorCount;
    private int activeSensors;
    private String status;
    private long uptime;
    private String version;
    
    public DeviceStatus() {
        this.timestamp = LocalDateTime.now();
    }
    
    public DeviceStatus(String deviceId, String deviceName) {
        this();
        this.deviceId = deviceId;
        this.deviceName = deviceName;
    }
    
    public String getDeviceId() {
        return deviceId;
    }
    
    public void setDeviceId(String deviceId) {
        this.deviceId = deviceId;
    }
    
    public String getDeviceName() {
        return deviceName;
    }
    
    public void setDeviceName(String deviceName) {
        this.deviceName = deviceName;
    }
    
    public LocalDateTime getTimestamp() {
        return timestamp;
    }
    
    public void setTimestamp(LocalDateTime timestamp) {
        this.timestamp = timestamp;
    }
    
    public double getCpuUsage() {
        return cpuUsage;
    }
    
    public void setCpuUsage(double cpuUsage) {
        this.cpuUsage = cpuUsage;
    }
    
    public double getMemoryUsage() {
        return memoryUsage;
    }
    
    public void setMemoryUsage(double memoryUsage) {
        this.memoryUsage = memoryUsage;
    }
    
    public double getDiskUsage() {
        return diskUsage;
    }
    
    public void setDiskUsage(double diskUsage) {
        this.diskUsage = diskUsage;
    }
    
    public double getNetworkIn() {
        return networkIn;
    }
    
    public void setNetworkIn(double networkIn) {
        this.networkIn = networkIn;
    }
    
    public double getNetworkOut() {
        return networkOut;
    }
    
    public void setNetworkOut(double networkOut) {
        this.networkOut = networkOut;
    }
    
    public int getSensorCount() {
        return sensorCount;
    }
    
    public void setSensorCount(int sensorCount) {
        this.sensorCount = sensorCount;
    }
    
    public int getActiveSensors() {
        return activeSensors;
    }
    
    public void setActiveSensors(int activeSensors) {
        this.activeSensors = activeSensors;
    }
    
    public String getStatus() {
        return status;
    }
    
    public void setStatus(String status) {
        this.status = status;
    }
    
    public long getUptime() {
        return uptime;
    }
    
    public void setUptime(long uptime) {
        this.uptime = uptime;
    }
    
    public String getVersion() {
        return version;
    }
    
    public void setVersion(String version) {
        this.version = version;
    }
    
    @Override
    public String toString() {
        return "DeviceStatus{" +
                "deviceId='" + deviceId + '\'' +
                ", deviceName='" + deviceName + '\'' +
                ", timestamp=" + timestamp +
                ", cpuUsage=" + cpuUsage + "%" +
                ", memoryUsage=" + memoryUsage + "%" +
                ", diskUsage=" + diskUsage + "%" +
                ", status='" + status + '\'' +
                '}';
    }
}