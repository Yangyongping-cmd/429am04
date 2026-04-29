package com.edgesense.model;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 数据分析结果模型
 * 表示对传感器数据进行分析后的结果
 */
public class AnalysisResult {
    
    private String id;
    private String sensorId;
    private String sensorType;
    private LocalDateTime startTime;
    private LocalDateTime endTime;
    private int dataPoints;
    
    private double min;
    private double max;
    private double mean;
    private double median;
    private double variance;
    private double standardDeviation;
    
    private boolean anomalyDetected;
    private List<AnomalyPoint> anomalies;
    private double anomalyScore;
    
    private Trend trend;
    private double trendSlope;
    private double trendConfidence;
    
    private Map<String, Object> additionalMetrics;
    private LocalDateTime analysisTime;
    
    public AnalysisResult() {
        this.analysisTime = LocalDateTime.now();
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
    
    public LocalDateTime getStartTime() {
        return startTime;
    }
    
    public void setStartTime(LocalDateTime startTime) {
        this.startTime = startTime;
    }
    
    public LocalDateTime getEndTime() {
        return endTime;
    }
    
    public void setEndTime(LocalDateTime endTime) {
        this.endTime = endTime;
    }
    
    public int getDataPoints() {
        return dataPoints;
    }
    
    public void setDataPoints(int dataPoints) {
        this.dataPoints = dataPoints;
    }
    
    public double getMin() {
        return min;
    }
    
    public void setMin(double min) {
        this.min = min;
    }
    
    public double getMax() {
        return max;
    }
    
    public void setMax(double max) {
        this.max = max;
    }
    
    public double getMean() {
        return mean;
    }
    
    public void setMean(double mean) {
        this.mean = mean;
    }
    
    public double getMedian() {
        return median;
    }
    
    public void setMedian(double median) {
        this.median = median;
    }
    
    public double getVariance() {
        return variance;
    }
    
    public void setVariance(double variance) {
        this.variance = variance;
    }
    
    public double getStandardDeviation() {
        return standardDeviation;
    }
    
    public void setStandardDeviation(double standardDeviation) {
        this.standardDeviation = standardDeviation;
    }
    
    public boolean isAnomalyDetected() {
        return anomalyDetected;
    }
    
    public void setAnomalyDetected(boolean anomalyDetected) {
        this.anomalyDetected = anomalyDetected;
    }
    
    public List<AnomalyPoint> getAnomalies() {
        return anomalies;
    }
    
    public void setAnomalies(List<AnomalyPoint> anomalies) {
        this.anomalies = anomalies;
    }
    
    public double getAnomalyScore() {
        return anomalyScore;
    }
    
    public void setAnomalyScore(double anomalyScore) {
        this.anomalyScore = anomalyScore;
    }
    
    public Trend getTrend() {
        return trend;
    }
    
    public void setTrend(Trend trend) {
        this.trend = trend;
    }
    
    public double getTrendSlope() {
        return trendSlope;
    }
    
    public void setTrendSlope(double trendSlope) {
        this.trendSlope = trendSlope;
    }
    
    public double getTrendConfidence() {
        return trendConfidence;
    }
    
    public void setTrendConfidence(double trendConfidence) {
        this.trendConfidence = trendConfidence;
    }
    
    public Map<String, Object> getAdditionalMetrics() {
        return additionalMetrics;
    }
    
    public void setAdditionalMetrics(Map<String, Object> additionalMetrics) {
        this.additionalMetrics = additionalMetrics;
    }
    
    public LocalDateTime getAnalysisTime() {
        return analysisTime;
    }
    
    public void setAnalysisTime(LocalDateTime analysisTime) {
        this.analysisTime = analysisTime;
    }
    
    @Override
    public String toString() {
        return "AnalysisResult{" +
                "sensorId='" + sensorId + '\'' +
                ", sensorType='" + sensorType + '\'' +
                ", dataPoints=" + dataPoints +
                ", mean=" + mean +
                ", min=" + min +
                ", max=" + max +
                ", anomalyDetected=" + anomalyDetected +
                ", trend=" + trend +
                '}';
    }
    
    public enum Trend {
        INCREASING,
        DECREASING,
        STABLE,
        UNKNOWN
    }
    
    public static class AnomalyPoint {
        private LocalDateTime timestamp;
        private double value;
        private String type;
        private String description;
        
        public AnomalyPoint() {}
        
        public AnomalyPoint(LocalDateTime timestamp, double value, String type, String description) {
            this.timestamp = timestamp;
            this.value = value;
            this.type = type;
            this.description = description;
        }
        
        public LocalDateTime getTimestamp() {
            return timestamp;
        }
        
        public void setTimestamp(LocalDateTime timestamp) {
            this.timestamp = timestamp;
        }
        
        public double getValue() {
            return value;
        }
        
        public void setValue(double value) {
            this.value = value;
        }
        
        public String getType() {
            return type;
        }
        
        public void setType(String type) {
            this.type = type;
        }
        
        public String getDescription() {
            return description;
        }
        
        public void setDescription(String description) {
            this.description = description;
        }
        
        @Override
        public String toString() {
            return "AnomalyPoint{" +
                    "timestamp=" + timestamp +
                    ", value=" + value +
                    ", type='" + type + '\'' +
                    '}';
        }
    }
}