package com.edgesense.monitor;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.DeviceStatus;
import com.edgesense.sensor.SensorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.lang.management.ManagementFactory;
import java.lang.management.OperatingSystemMXBean;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 设备监控管理器
 * 负责监控边缘设备的运行状态
 */
public class DeviceMonitor {
    
    private static final Logger logger = LoggerFactory.getLogger(DeviceMonitor.class);
    
    private static DeviceMonitor instance;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> monitoringTask;
    private AtomicBoolean running;
    private long monitoringInterval;
    private String deviceId;
    private String deviceName;
    private long startTime;
    
    private double cpuWarningThreshold;
    private double cpuCriticalThreshold;
    private double memoryWarningThreshold;
    private double memoryCriticalThreshold;
    private double diskWarningThreshold;
    private double diskCriticalThreshold;
    
    private List<DeviceStatusListener> listeners;
    private DeviceStatus lastStatus;
    
    private DeviceMonitor() {
        ConfigManager config = ConfigManager.getInstance();
        this.deviceId = config.getProperty("device.id", "EdgeSense-001");
        this.deviceName = config.getProperty("device.name", "EdgeSense边缘设备");
        this.monitoringInterval = config.getLongProperty("monitoring.interval", 10000);
        this.cpuWarningThreshold = config.getDoubleProperty("monitoring.cpu.warning.threshold", 80.0);
        this.cpuCriticalThreshold = config.getDoubleProperty("monitoring.cpu.critical.threshold", 95.0);
        this.memoryWarningThreshold = config.getDoubleProperty("monitoring.memory.warning.threshold", 85.0);
        this.memoryCriticalThreshold = config.getDoubleProperty("monitoring.memory.critical.threshold", 95.0);
        this.diskWarningThreshold = config.getDoubleProperty("monitoring.disk.warning.threshold", 80.0);
        this.diskCriticalThreshold = config.getDoubleProperty("monitoring.disk.critical.threshold", 90.0);
        this.running = new AtomicBoolean(false);
        this.listeners = new ArrayList<>();
        this.startTime = System.currentTimeMillis();
    }
    
    public static synchronized DeviceMonitor getInstance() {
        if (instance == null) {
            instance = new DeviceMonitor();
        }
        return instance;
    }
    
    public void start() {
        if (running.get()) {
            logger.warn("设备监控器已经在运行");
            return;
        }
        
        logger.info("正在启动设备监控器，监控间隔: {}ms", monitoringInterval);
        
        scheduler = Executors.newSingleThreadScheduledExecutor();
        monitoringTask = scheduler.scheduleAtFixedRate(
                this::checkDeviceStatus,
                0,
                monitoringInterval,
                TimeUnit.MILLISECONDS
        );
        
        running.set(true);
        logger.info("设备监控器已启动");
    }
    
    public void stop() {
        if (!running.get()) {
            logger.warn("设备监控器未运行");
            return;
        }
        
        logger.info("正在停止设备监控器...");
        
        if (monitoringTask != null) {
            monitoringTask.cancel(false);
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
        logger.info("设备监控器已停止");
    }
    
    private void checkDeviceStatus() {
        try {
            DeviceStatus status = collectDeviceStatus();
            this.lastStatus = status;
            
            checkThresholds(status);
            
            notifyListeners(status);
            
            logger.debug("设备状态检查完成: {}", status);
            
        } catch (Exception e) {
            logger.error("设备状态检查过程中发生异常: {}", e.getMessage());
        }
    }
    
    private DeviceStatus collectDeviceStatus() {
        DeviceStatus status = new DeviceStatus(deviceId, deviceName);
        
        Runtime runtime = Runtime.getRuntime();
        long totalMemory = runtime.totalMemory();
        long freeMemory = runtime.freeMemory();
        long usedMemory = totalMemory - freeMemory;
        double memoryUsage = (double) usedMemory / totalMemory * 100;
        
        OperatingSystemMXBean osBean = ManagementFactory.getOperatingSystemMXBean();
        double cpuUsage = osBean.getSystemLoadAverage();
        if (cpuUsage < 0) {
            cpuUsage = 0.0;
        }
        
        int availableProcessors = osBean.getAvailableProcessors();
        cpuUsage = cpuUsage / availableProcessors * 100;
        
        double diskUsage = calculateDiskUsage();
        
        long uptime = System.currentTimeMillis() - startTime;
        
        int sensorCount = SensorManager.getInstance().getSensorCount();
        int activeSensors = SensorManager.getInstance().getAvailableSensorCount();
        
        status.setCpuUsage(Math.round(cpuUsage * 100.0) / 100.0);
        status.setMemoryUsage(Math.round(memoryUsage * 100.0) / 100.0);
        status.setDiskUsage(Math.round(diskUsage * 100.0) / 100.0);
        status.setNetworkIn(0.0);
        status.setNetworkOut(0.0);
        status.setSensorCount(sensorCount);
        status.setActiveSensors(activeSensors);
        status.setUptime(uptime);
        status.setVersion("1.0.0");
        
        String overallStatus = determineOverallStatus(status);
        status.setStatus(overallStatus);
        
        return status;
    }
    
    private double calculateDiskUsage() {
        try {
            java.io.File file = new java.io.File(".");
            long totalSpace = file.getTotalSpace();
            long freeSpace = file.getFreeSpace();
            long usedSpace = totalSpace - freeSpace;
            
            return (double) usedSpace / totalSpace * 100;
        } catch (Exception e) {
            logger.warn("无法计算磁盘使用率: {}", e.getMessage());
            return 0.0;
        }
    }
    
    private String determineOverallStatus(DeviceStatus status) {
        boolean hasCritical = false;
        boolean hasWarning = false;
        
        if (status.getCpuUsage() >= cpuCriticalThreshold ||
            status.getMemoryUsage() >= memoryCriticalThreshold ||
            status.getDiskUsage() >= diskCriticalThreshold) {
            hasCritical = true;
        }
        
        if (status.getCpuUsage() >= cpuWarningThreshold ||
            status.getMemoryUsage() >= memoryWarningThreshold ||
            status.getDiskUsage() >= diskWarningThreshold) {
            hasWarning = true;
        }
        
        if (hasCritical) {
            return "CRITICAL";
        } else if (hasWarning) {
            return "WARNING";
        } else {
            return "NORMAL";
        }
    }
    
    private void checkThresholds(DeviceStatus status) {
        if (status.getCpuUsage() >= cpuCriticalThreshold) {
            logger.error("CPU使用率严重超标: {}% (阈值: {}%)", 
                    status.getCpuUsage(), cpuCriticalThreshold);
        } else if (status.getCpuUsage() >= cpuWarningThreshold) {
            logger.warn("CPU使用率警告: {}% (阈值: {}%)", 
                    status.getCpuUsage(), cpuWarningThreshold);
        }
        
        if (status.getMemoryUsage() >= memoryCriticalThreshold) {
            logger.error("内存使用率严重超标: {}% (阈值: {}%)", 
                    status.getMemoryUsage(), memoryCriticalThreshold);
        } else if (status.getMemoryUsage() >= memoryWarningThreshold) {
            logger.warn("内存使用率警告: {}% (阈值: {}%)", 
                    status.getMemoryUsage(), memoryWarningThreshold);
        }
        
        if (status.getDiskUsage() >= diskCriticalThreshold) {
            logger.error("磁盘使用率严重超标: {}% (阈值: {}%)", 
                    status.getDiskUsage(), diskCriticalThreshold);
        } else if (status.getDiskUsage() >= diskWarningThreshold) {
            logger.warn("磁盘使用率警告: {}% (阈值: {}%)", 
                    status.getDiskUsage(), diskWarningThreshold);
        }
    }
    
    public DeviceStatus getLastStatus() {
        return lastStatus;
    }
    
    public void addListener(DeviceStatusListener listener) {
        if (listener != null) {
            listeners.add(listener);
            logger.info("已添加设备状态监听器");
        }
    }
    
    public void removeListener(DeviceStatusListener listener) {
        listeners.remove(listener);
        logger.info("已移除设备状态监听器");
    }
    
    private void notifyListeners(DeviceStatus status) {
        for (DeviceStatusListener listener : listeners) {
            try {
                listener.onStatusUpdated(status);
            } catch (Exception e) {
                logger.error("设备状态监听器通知异常: {}", e.getMessage());
            }
        }
    }
    
    public boolean isRunning() {
        return running.get();
    }
    
    public long getMonitoringInterval() {
        return monitoringInterval;
    }
    
    public void setMonitoringInterval(long monitoringInterval) {
        this.monitoringInterval = monitoringInterval;
        logger.info("监控间隔已更新为: {}ms", monitoringInterval);
        
        if (running.get()) {
            logger.warn("设备监控器正在运行，新的间隔将在重启后生效");
        }
    }
    
    public String getDeviceId() {
        return deviceId;
    }
    
    public String getDeviceName() {
        return deviceName;
    }
    
    public long getUptime() {
        return System.currentTimeMillis() - startTime;
    }
    
    public interface DeviceStatusListener {
        void onStatusUpdated(DeviceStatus status);
    }
}