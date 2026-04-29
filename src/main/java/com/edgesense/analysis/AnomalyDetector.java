package com.edgesense.analysis;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 异常检测器
 * 提供多种异常检测算法
 */
public class AnomalyDetector {
    
    private static final Logger logger = LoggerFactory.getLogger(AnomalyDetector.class);
    
    private static AnomalyDetector instance;
    private double defaultThreshold;
    
    private AnomalyDetector() {
        ConfigManager config = ConfigManager.getInstance();
        this.defaultThreshold = config.getDoubleProperty("analysis.anomaly.threshold", 3.0);
    }
    
    public static synchronized AnomalyDetector getInstance() {
        if (instance == null) {
            instance = new AnomalyDetector();
        }
        return instance;
    }
    
    public List<AnalysisResult.AnomalyPoint> detectZScoreAnomalies(List<SensorData> dataList) {
        return detectZScoreAnomalies(dataList, defaultThreshold);
    }
    
    public List<AnalysisResult.AnomalyPoint> detectZScoreAnomalies(List<SensorData> dataList, double threshold) {
        List<AnalysisResult.AnomalyPoint> anomalies = new ArrayList<>();
        
        if (dataList == null || dataList.isEmpty()) {
            logger.warn("数据列表为空，无法进行异常检测");
            return anomalies;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.size() < 2) {
            logger.warn("数据点太少，无法进行异常检测");
            return anomalies;
        }
        
        double mean = StatisticsAnalyzer.calculateMean(values);
        double stdDev = StatisticsAnalyzer.calculateStandardDeviation(values);
        
        if (stdDev == 0) {
            logger.debug("标准差为0，所有值相同，没有异常");
            return anomalies;
        }
        
        for (SensorData data : dataList) {
            if (data == null) continue;
            
            double value = data.getValue();
            double zScore = (value - mean) / stdDev;
            
            if (Math.abs(zScore) > threshold) {
                AnalysisResult.AnomalyPoint anomaly = new AnalysisResult.AnomalyPoint(
                        data.getTimestamp(),
                        value,
                        "Z-SCORE",
                        String.format("Z-Score: %.2f, 阈值: %.2f", zScore, threshold)
                );
                anomalies.add(anomaly);
                
                logger.warn("检测到异常数据: 时间={}, 值={}, Z-Score={}", 
                        data.getTimestamp(), value, zScore);
            }
        }
        
        return anomalies;
    }
    
    public List<AnalysisResult.AnomalyPoint> detectIQRAnomalies(List<SensorData> dataList) {
        List<AnalysisResult.AnomalyPoint> anomalies = new ArrayList<>();
        
        if (dataList == null || dataList.size() < 4) {
            logger.warn("数据点太少，无法进行IQR异常检测");
            return anomalies;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.size() < 4) {
            logger.warn("有效数据点太少，无法进行IQR异常检测");
            return anomalies;
        }
        
        List<Double> sorted = new ArrayList<>(values);
        java.util.Collections.sort(sorted);
        
        int n = sorted.size();
        double q1 = calculateQuartile(sorted, 0.25);
        double q3 = calculateQuartile(sorted, 0.75);
        double iqr = q3 - q1;
        
        double lowerBound = q1 - 1.5 * iqr;
        double upperBound = q3 + 1.5 * iqr;
        
        logger.debug("IQR分析: Q1={}, Q3={}, IQR={}, 下界={}, 上界={}", 
                q1, q3, iqr, lowerBound, upperBound);
        
        for (SensorData data : dataList) {
            if (data == null) continue;
            
            double value = data.getValue();
            
            if (value < lowerBound || value > upperBound) {
                String type = value < lowerBound ? "LOW_OUTLIER" : "HIGH_OUTLIER";
                AnalysisResult.AnomalyPoint anomaly = new AnalysisResult.AnomalyPoint(
                        data.getTimestamp(),
                        value,
                        type,
                        String.format("IQR: 下界=%.2f, 上界=%.2f", lowerBound, upperBound)
                );
                anomalies.add(anomaly);
                
                logger.warn("检测到IQR异常数据: 时间={}, 值={}, 类型={}", 
                        data.getTimestamp(), value, type);
            }
        }
        
        return anomalies;
    }
    
    public List<AnalysisResult.AnomalyPoint> detectMovingAverageAnomalies(List<SensorData> dataList, int windowSize, double thresholdMultiplier) {
        List<AnalysisResult.AnomalyPoint> anomalies = new ArrayList<>();
        
        if (dataList == null || dataList.size() < windowSize) {
            logger.warn("数据点太少，无法进行移动平均异常检测");
            return anomalies;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.size() < windowSize) {
            logger.warn("有效数据点太少，无法进行移动平均异常检测");
            return anomalies;
        }
        
        for (int i = windowSize; i < values.size(); i++) {
            List<Double> window = values.subList(i - windowSize, i);
            double windowMean = StatisticsAnalyzer.calculateMean(window);
            double windowStd = StatisticsAnalyzer.calculateStandardDeviation(window);
            
            if (windowStd == 0) continue;
            
            double currentValue = values.get(i);
            double deviation = Math.abs(currentValue - windowMean);
            
            if (deviation > thresholdMultiplier * windowStd) {
                SensorData data = dataList.get(i);
                if (data != null) {
                    AnalysisResult.AnomalyPoint anomaly = new AnalysisResult.AnomalyPoint(
                            data.getTimestamp(),
                            currentValue,
                            "MOVING_AVERAGE",
                            String.format("偏离均值: %.2f, 阈值: %.2f", deviation, thresholdMultiplier * windowStd)
                    );
                    anomalies.add(anomaly);
                    
                    logger.warn("检测到移动平均异常数据: 时间={}, 值={}, 偏离={}", 
                            data.getTimestamp(), currentValue, deviation);
                }
            }
        }
        
        return anomalies;
    }
    
    public List<AnalysisResult.AnomalyPoint> detectAllAnomalies(List<SensorData> dataList) {
        List<AnalysisResult.AnomalyPoint> allAnomalies = new ArrayList<>();
        
        if (dataList == null || dataList.isEmpty()) {
            return allAnomalies;
        }
        
        List<AnalysisResult.AnomalyPoint> zScoreAnomalies = detectZScoreAnomalies(dataList);
        allAnomalies.addAll(zScoreAnomalies);
        
        List<AnalysisResult.AnomalyPoint> iqrAnomalies = detectIQRAnomalies(dataList);
        allAnomalies.addAll(iqrAnomalies);
        
        if (dataList.size() >= 10) {
            List<AnalysisResult.AnomalyPoint> maAnomalies = detectMovingAverageAnomalies(dataList, 5, 2.0);
            allAnomalies.addAll(maAnomalies);
        }
        
        return allAnomalies;
    }
    
    private double calculateQuartile(List<Double> sortedData, double quartile) {
        int n = sortedData.size();
        double index = (n - 1) * quartile;
        int lowerIndex = (int) Math.floor(index);
        int upperIndex = (int) Math.ceil(index);
        
        if (lowerIndex == upperIndex) {
            return sortedData.get(lowerIndex);
        }
        
        double weight = index - lowerIndex;
        return sortedData.get(lowerIndex) * (1 - weight) + sortedData.get(upperIndex) * weight;
    }
    
    public double calculateAnomalyScore(List<AnalysisResult.AnomalyPoint> anomalies, int totalDataPoints) {
        if (totalDataPoints == 0) {
            return 0.0;
        }
        
        int anomalyCount = anomalies.size();
        double score = (double) anomalyCount / totalDataPoints * 100;
        
        return Math.round(score * 100.0) / 100.0;
    }
    
    public double getDefaultThreshold() {
        return defaultThreshold;
    }
    
    public void setDefaultThreshold(double defaultThreshold) {
        this.defaultThreshold = defaultThreshold;
    }
}