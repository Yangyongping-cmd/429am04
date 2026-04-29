package com.edgesense.alert;

import com.edgesense.analysis.AnalysisResult;
import com.edgesense.analysis.TrendAnalyzer;
import com.edgesense.model.SensorData;
import com.edgesense.monitor.DeviceMonitor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.HashMap;
import java.util.Map;

/**
 * 告警集成器
 * 将异常检测、趋势分析、设备监控与告警系统集成
 */
public class AlertIntegration {
    
    private static final Logger logger = LoggerFactory.getLogger(AlertIntegration.class);
    
    private static AlertIntegration instance;
    private AlertManager alertManager;
    
    private Map<String, Double> sensorBaselineMean;
    private Map<String, Double> sensorBaselineStd;
    private Map<String, TrendAnalyzer.Trend> lastKnownTrend;
    
    private double anomalyThresholdMultiplier;
    private int anomalyConsecutiveCount;
    private Map<String, Integer> sensorAnomalyCounter;
    
    private AlertIntegration() {
        this.alertManager = AlertManager.getInstance();
        this.sensorBaselineMean = new HashMap<>();
        this.sensorBaselineStd = new HashMap<>();
        this.lastKnownTrend = new HashMap<>();
        this.sensorAnomalyCounter = new HashMap<>();
        
        this.anomalyThresholdMultiplier = 3.0;
        this.anomalyConsecutiveCount = 3;
    }
    
    public static synchronized AlertIntegration getInstance() {
        if (instance == null) {
            instance = new AlertIntegration();
        }
        return instance;
    }
    
    /**
     * 处理分析结果，检查是否需要触发告警
     */
    public void processAnalysisResult(AnalysisResult result) {
        if (result == null) return;
        
        String sensorId = result.getSensorId();
        if (sensorId == null) return;
        
        checkForAnomalies(result);
        checkForTrendChange(result);
    }
    
    /**
     * 检查单个传感器数据点是否异常
     */
    public void checkSingleDataPoint(SensorData data) {
        if (data == null || data.getSensorId() == null) return;
        
        String sensorId = data.getSensorId();
        double value = data.getValue();
        
        Double baselineMean = sensorBaselineMean.get(sensorId);
        Double baselineStd = sensorBaselineStd.get(sensorId);
        
        if (baselineMean == null || baselineStd == null || baselineStd == 0) {
            return;
        }
        
        double zScore = Math.abs((value - baselineMean) / baselineStd);
        
        if (zScore > anomalyThresholdMultiplier) {
            int count = sensorAnomalyCounter.getOrDefault(sensorId, 0) + 1;
            sensorAnomalyCounter.put(sensorId, count);
            
            if (count >= anomalyConsecutiveCount) {
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("sensorId", sensorId);
                metadata.put("value", value);
                metadata.put("zScore", zScore);
                metadata.put("baselineMean", baselineMean);
                metadata.put("baselineStd", baselineStd);
                metadata.put("consecutiveCount", count);
                
                alertManager.triggerAlert(
                        AlertLevel.WARNING,
                        AlertType.SENSOR_ANOMALY,
                        "传感器数据检测",
                        String.format("传感器 %s 检测到连续异常数据 (Z-Score: %.2f, 连续 %d 次)", 
                                sensorId, zScore, count),
                        String.format("当前值: %.2f, 基准均值: %.2f, 基准标准差: %.2f", 
                                value, baselineMean, baselineStd),
                        metadata
                );
                
                sensorAnomalyCounter.put(sensorId, 0);
            }
        } else {
            sensorAnomalyCounter.put(sensorId, 0);
        }
    }
    
    /**
     * 处理设备状态变化
     */
    public void processDeviceStatusChange(String sensorName, boolean available, double currentValue) {
        if (!available) {
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("sensorName", sensorName);
            metadata.put("lastValue", currentValue);
            
            alertManager.triggerAlert(
                    AlertLevel.CRITICAL,
                    AlertType.SENSOR_OFFLINE,
                    "设备监控",
                    String.format("传感器 %s 离线或不可用", sensorName),
                    String.format("最后记录值: %.2f", currentValue),
                    metadata
            );
        }
    }
    
    /**
     * 处理CPU使用率告警
     */
    public void processHighCpuUsage(double cpuUsage, double threshold) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("cpuUsage", cpuUsage);
        metadata.put("threshold", threshold);
        
        AlertLevel level = cpuUsage > threshold * 1.2 ? AlertLevel.CRITICAL : AlertLevel.WARNING;
        
        alertManager.triggerAlert(
                level,
                AlertType.HIGH_CPU_USAGE,
                "系统监控",
                String.format("CPU使用率过高: %.1f%% (阈值: %.1f%%)", cpuUsage, threshold),
                String.format("当前CPU使用率 %.1f%% 超过阈值 %.1f%%", cpuUsage, threshold),
                metadata
        );
    }
    
    /**
     * 处理内存使用率告警
     */
    public void processHighMemoryUsage(double memoryUsage, double threshold) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("memoryUsage", memoryUsage);
        metadata.put("threshold", threshold);
        
        AlertLevel level = memoryUsage > threshold * 1.1 ? AlertLevel.CRITICAL : AlertLevel.WARNING;
        
        alertManager.triggerAlert(
                level,
                AlertType.HIGH_MEMORY_USAGE,
                "系统监控",
                String.format("内存使用率过高: %.1f%% (阈值: %.1f%%)", memoryUsage, threshold),
                null,
                metadata
        );
    }
    
    /**
     * 处理磁盘使用率告警
     */
    public void processHighDiskUsage(double diskUsage, double threshold) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("diskUsage", diskUsage);
        metadata.put("threshold", threshold);
        
        AlertLevel level = diskUsage > threshold * 1.05 ? AlertLevel.CRITICAL : AlertLevel.WARNING;
        
        alertManager.triggerAlert(
                level,
                AlertType.HIGH_DISK_USAGE,
                "系统监控",
                String.format("磁盘使用率过高: %.1f%% (阈值: %.1f%%)", diskUsage, threshold),
                null,
                metadata
        );
    }
    
    /**
     * 记录备份完成
     */
    public void logBackupCompleted(String backupName, long dataCount, String fileSize) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("backupName", backupName);
        metadata.put("dataCount", dataCount);
        metadata.put("fileSize", fileSize);
        
        alertManager.triggerAlert(
                AlertLevel.INFO,
                AlertType.BACKUP_COMPLETED,
                "备份管理",
                String.format("备份完成: %s (%d 条数据, %s)", backupName, dataCount, fileSize),
                null,
                metadata
        );
    }
    
    /**
     * 记录恢复完成
     */
    public void logRestoreCompleted(String backupId, long dataCount) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("backupId", backupId);
        metadata.put("dataCount", dataCount);
        
        alertManager.triggerAlert(
                AlertLevel.INFO,
                AlertType.RESTORE_COMPLETED,
                "恢复管理",
                String.format("恢复完成: 从备份 %s 恢复了 %d 条数据", backupId, dataCount),
                null,
                metadata
        );
    }
    
    /**
     * 记录系统错误
     */
    public void logSystemError(String component, String errorMessage, Exception e) {
        Map<String, Object> metadata = new HashMap<>();
        metadata.put("component", component);
        metadata.put("exceptionClass", e != null ? e.getClass().getName() : null);
        
        alertManager.triggerAlert(
                AlertLevel.ERROR,
                AlertType.SYSTEM_ERROR,
                component,
                String.format("系统错误: %s", errorMessage),
                e != null ? e.getMessage() : errorMessage,
                metadata
        );
    }
    
    /**
     * 设置传感器基准值
     */
    public void setSensorBaseline(String sensorId, double mean, double std) {
        sensorBaselineMean.put(sensorId, mean);
        sensorBaselineStd.put(sensorId, std);
        logger.debug("已设置传感器 {} 基准值: 均值={}, 标准差={}", sensorId, mean, std);
    }
    
    private void checkForAnomalies(AnalysisResult result) {
        if (result.isAnomalyDetected() && 
                result.getAnomalies() != null && 
                !result.getAnomalies().isEmpty()) {
            
            int anomalyCount = result.getAnomalies().size();
            double anomalyScore = result.getAnomalyScore();
            
            Map<String, Object> metadata = new HashMap<>();
            metadata.put("sensorId", result.getSensorId());
            metadata.put("anomalyCount", anomalyCount);
            metadata.put("anomalyScore", anomalyScore);
            metadata.put("dataPoints", result.getDataPoints());
            
            AlertLevel level;
            if (anomalyScore > 50.0) {
                level = AlertLevel.CRITICAL;
            } else if (anomalyScore > 20.0) {
                level = AlertLevel.WARNING;
            } else {
                level = AlertLevel.INFO;
            }
            
            alertManager.triggerAlert(
                    level,
                    AlertType.SENSOR_ANOMALY,
                    "异常检测",
                    String.format("传感器 %s 检测到 %d 个异常数据点 (异常分数: %.1f%%)", 
                            result.getSensorId(), anomalyCount, anomalyScore),
                    String.format("基于统计分析，检测到偏离正常模式的数据点"),
                    metadata
            );
        }
    }
    
    private void checkForTrendChange(AnalysisResult result) {
        String sensorId = result.getSensorId();
        TrendAnalyzer.Trend currentTrend = result.getTrend();
        
        if (currentTrend == null) return;
        
        TrendAnalyzer.Trend lastTrend = lastKnownTrend.get(sensorId);
        lastKnownTrend.put(sensorId, currentTrend);
        
        if (lastTrend != null && lastTrend != currentTrend) {
            double slope = result.getTrendSlope();
            double confidence = result.getTrendConfidence();
            
            if (confidence > 0.7) {
                Map<String, Object> metadata = new HashMap<>();
                metadata.put("sensorId", sensorId);
                metadata.put("oldTrend", lastTrend.toString());
                metadata.put("newTrend", currentTrend.toString());
                metadata.put("slope", slope);
                metadata.put("confidence", confidence);
                
                String trendDesc;
                switch (currentTrend) {
                    case INCREASING:
                        trendDesc = "由稳定转为上升趋势";
                        break;
                    case DECREASING:
                        trendDesc = "由稳定转为下降趋势";
                        break;
                    case STABLE:
                        trendDesc = "趋于稳定";
                        break;
                    default:
                        trendDesc = "发生变化";
                }
                
                alertManager.triggerAlert(
                        AlertLevel.INFO,
                        AlertType.TREND_CHANGE,
                        "趋势分析",
                        String.format("传感器 %s 数据趋势%s", sensorId, trendDesc),
                        String.format("斜率: %.6f, 置信度: %.1f%%", slope, confidence * 100),
                        metadata
                );
            }
        }
    }
    
    public double getAnomalyThresholdMultiplier() {
        return anomalyThresholdMultiplier;
    }
    
    public void setAnomalyThresholdMultiplier(double anomalyThresholdMultiplier) {
        this.anomalyThresholdMultiplier = anomalyThresholdMultiplier;
    }
    
    public int getAnomalyConsecutiveCount() {
        return anomalyConsecutiveCount;
    }
    
    public void setAnomalyConsecutiveCount(int anomalyConsecutiveCount) {
        this.anomalyConsecutiveCount = anomalyConsecutiveCount;
    }
}