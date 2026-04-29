package com.edgesense.analysis;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import com.edgesense.storage.DataCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.Collectors;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 数据分析管理器
 * 负责管理和调度数据分析任务
 */
public class AnalysisManager {
    
    private static final Logger logger = LoggerFactory.getLogger(AnalysisManager.class);
    
    private static AnalysisManager instance;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> analysisTask;
    private AtomicBoolean running;
    private long analysisInterval;
    private boolean anomalyDetectionEnabled;
    private boolean trendAnalysisEnabled;
    
    private AnalysisManager() {
        ConfigManager config = ConfigManager.getInstance();
        this.analysisInterval = config.getLongProperty("analysis.interval", 5000);
        this.anomalyDetectionEnabled = config.getBooleanProperty("analysis.anomaly.detection.enabled", true);
        this.trendAnalysisEnabled = config.getBooleanProperty("analysis.trend.analysis.enabled", true);
        this.running = new AtomicBoolean(false);
    }
    
    public static synchronized AnalysisManager getInstance() {
        if (instance == null) {
            instance = new AnalysisManager();
        }
        return instance;
    }
    
    public void start() {
        if (running.get()) {
            logger.warn("数据分析管理器已经在运行");
            return;
        }
        
        logger.info("正在启动数据分析管理器，分析间隔: {}ms", analysisInterval);
        
        scheduler = Executors.newSingleThreadScheduledExecutor();
        analysisTask = scheduler.scheduleAtFixedRate(
                this::runAnalysis,
                0,
                analysisInterval,
                TimeUnit.MILLISECONDS
        );
        
        running.set(true);
        logger.info("数据分析管理器已启动");
    }
    
    public void stop() {
        if (!running.get()) {
            logger.warn("数据分析管理器未运行");
            return;
        }
        
        logger.info("正在停止数据分析管理器...");
        
        if (analysisTask != null) {
            analysisTask.cancel(false);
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
        logger.info("数据分析管理器已停止");
    }
    
    private void runAnalysis() {
        try {
            List<String> sensorIds = DataCache.getInstance().getAllData().stream()
                    .map(SensorData::getSensorId)
                    .distinct()
                    .collect(Collectors.toList());
            
            for (String sensorId : sensorIds) {
                List<SensorData> dataList = DataCache.getInstance().getDataBySensor(sensorId);
                
                if (dataList.size() >= 10) {
                    AnalysisResult result = analyzeData(sensorId, dataList);
                    if (result != null) {
                        logger.info("数据分析结果: {}", result);
                        
                        if (result.isAnomalyDetected()) {
                            logger.warn("传感器 {} 检测到异常数据点: {}", sensorId, result.getAnomalies().size());
                        }
                    }
                }
            }
            
        } catch (Exception e) {
            logger.error("数据分析过程中发生异常: {}", e.getMessage());
        }
    }
    
    public AnalysisResult analyzeData(String sensorId, List<SensorData> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            logger.warn("数据列表为空，无法进行分析");
            return null;
        }
        
        AnalysisResult result = new AnalysisResult();
        result.setSensorId(sensorId);
        
        if (!dataList.isEmpty()) {
            result.setStartTime(dataList.get(0).getTimestamp());
            result.setEndTime(dataList.get(dataList.size() - 1).getTimestamp());
            result.setSensorType(dataList.get(0).getSensorType());
        }
        
        result.setDataPoints(dataList.size());
        
        StatisticsAnalyzer.StatisticsResult stats = StatisticsAnalyzer.analyze(dataList);
        if (stats != null) {
            result.setMin(stats.getMin());
            result.setMax(stats.getMax());
            result.setMean(stats.getMean());
            result.setMedian(stats.getMedian());
            result.setVariance(stats.getVariance());
            result.setStandardDeviation(stats.getStandardDeviation());
        }
        
        if (anomalyDetectionEnabled) {
            List<AnalysisResult.AnomalyPoint> anomalies = AnomalyDetector.getInstance().detectAllAnomalies(dataList);
            result.setAnomalies(anomalies);
            result.setAnomalyDetected(!anomalies.isEmpty());
            result.setAnomalyScore(AnomalyDetector.getInstance().calculateAnomalyScore(anomalies, dataList.size()));
        }
        
        if (trendAnalysisEnabled && dataList.size() >= 5) {
            TrendAnalyzer.TrendResult trendResult = TrendAnalyzer.analyzeTrend(dataList);
            if (trendResult != null) {
                result.setTrend(trendResult.getTrend());
                result.setTrendSlope(trendResult.getSlope());
                result.setTrendConfidence(trendResult.getConfidence());
            }
        }
        
        return result;
    }
    
    public AnalysisResult analyzeDataInRange(String sensorId, LocalDateTime startTime, LocalDateTime endTime) {
        List<SensorData> dataList = DataCache.getInstance().getDataBySensorInRange(sensorId, startTime, endTime);
        
        if (dataList.isEmpty()) {
            logger.warn("在指定时间范围内没有数据: {} - {}", startTime, endTime);
            return null;
        }
        
        return analyzeData(sensorId, dataList);
    }
    
    public TrendAnalyzer.MovingAverageResult calculateMovingAverage(String sensorId, int windowSize) {
        List<SensorData> dataList = DataCache.getInstance().getDataBySensor(sensorId);
        return TrendAnalyzer.calculateMovingAverage(dataList, windowSize);
    }
    
    public boolean isRunning() {
        return running.get();
    }
    
    public long getAnalysisInterval() {
        return analysisInterval;
    }
    
    public void setAnalysisInterval(long analysisInterval) {
        this.analysisInterval = analysisInterval;
        logger.info("分析间隔已更新为: {}ms", analysisInterval);
        
        if (running.get()) {
            logger.warn("数据分析管理器正在运行，新的间隔将在重启后生效");
        }
    }
    
    public boolean isAnomalyDetectionEnabled() {
        return anomalyDetectionEnabled;
    }
    
    public void setAnomalyDetectionEnabled(boolean anomalyDetectionEnabled) {
        this.anomalyDetectionEnabled = anomalyDetectionEnabled;
        logger.info("异常检测功能已{}", anomalyDetectionEnabled ? "启用" : "禁用");
    }
    
    public boolean isTrendAnalysisEnabled() {
        return trendAnalysisEnabled;
    }
    
    public void setTrendAnalysisEnabled(boolean trendAnalysisEnabled) {
        this.trendAnalysisEnabled = trendAnalysisEnabled;
        logger.info("趋势分析功能已{}", trendAnalysisEnabled ? "启用" : "禁用");
    }
}