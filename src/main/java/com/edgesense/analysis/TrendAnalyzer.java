package com.edgesense.analysis;

import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;

/**
 * 趋势分析器
 * 用于分析数据的趋势变化
 */
public class TrendAnalyzer {
    
    private static final Logger logger = LoggerFactory.getLogger(TrendAnalyzer.class);
    
    public static TrendResult analyzeTrend(List<SensorData> dataList) {
        if (dataList == null || dataList.size() < 2) {
            logger.warn("数据点太少，无法进行趋势分析");
            return null;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.size() < 2) {
            logger.warn("有效数据点太少，无法进行趋势分析");
            return null;
        }
        
        TrendResult result = new TrendResult();
        
        LinearRegressionResult lr = calculateLinearRegression(values);
        
        result.setSlope(lr.slope);
        result.setIntercept(lr.intercept);
        result.setRSquared(lr.rSquared);
        
        if (Math.abs(lr.slope) < 0.001) {
            result.setTrend(AnalysisResult.Trend.STABLE);
        } else if (lr.slope > 0) {
            result.setTrend(AnalysisResult.Trend.INCREASING);
        } else {
            result.setTrend(AnalysisResult.Trend.DECREASING);
        }
        
        result.setConfidence(calculateConfidence(lr.rSquared));
        
        double firstHalfMean = calculateFirstHalfMean(values);
        double secondHalfMean = calculateSecondHalfMean(values);
        result.setChangeRate((secondHalfMean - firstHalfMean) / Math.abs(firstHalfMean + 0.001) * 100);
        
        logger.debug("趋势分析完成: 趋势={}, 斜率={}, R²={}, 置信度={}", 
                result.getTrend(), result.getSlope(), result.getRSquared(), result.getConfidence());
        
        return result;
    }
    
    public static MovingAverageResult calculateMovingAverage(List<SensorData> dataList, int windowSize) {
        if (dataList == null || dataList.size() < windowSize) {
            logger.warn("数据点太少，无法计算移动平均");
            return null;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.size() < windowSize) {
            logger.warn("有效数据点太少，无法计算移动平均");
            return null;
        }
        
        MovingAverageResult result = new MovingAverageResult();
        List<Double> movingAverages = new ArrayList<>();
        
        for (int i = windowSize - 1; i < values.size(); i++) {
            double sum = 0.0;
            for (int j = 0; j < windowSize; j++) {
                sum += values.get(i - j);
            }
            movingAverages.add(sum / windowSize);
        }
        
        result.setWindowSize(windowSize);
        result.setMovingAverages(movingAverages);
        
        if (movingAverages.isEmpty()) {
            result.setLatestAverage(0.0);
            result.setChange(0.0);
        } else {
            result.setLatestAverage(movingAverages.get(movingAverages.size() - 1));
            
            if (movingAverages.size() >= 2) {
                result.setChange(movingAverages.get(movingAverages.size() - 1) - movingAverages.get(0));
            } else {
                result.setChange(0.0);
            }
        }
        
        return result;
    }
    
    private static LinearRegressionResult calculateLinearRegression(List<Double> values) {
        int n = values.size();
        
        double sumX = 0.0, sumY = 0.0;
        double sumXY = 0.0;
        double sumX2 = 0.0, sumY2 = 0.0;
        
        for (int i = 0; i < n; i++) {
            double x = i + 1;
            double y = values.get(i);
            
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
            sumY2 += y * y;
        }
        
        double slope = (n * sumXY - sumX * sumY) / (n * sumX2 - sumX * sumX);
        double intercept = (sumY - slope * sumX) / n;
        
        double yMean = sumY / n;
        double totalSS = 0.0;
        double residualSS = 0.0;
        
        for (int i = 0; i < n; i++) {
            double x = i + 1;
            double y = values.get(i);
            double predictedY = intercept + slope * x;
            
            totalSS += Math.pow(y - yMean, 2);
            residualSS += Math.pow(y - predictedY, 2);
        }
        
        double rSquared = totalSS == 0 ? 1.0 : 1.0 - (residualSS / totalSS);
        
        LinearRegressionResult result = new LinearRegressionResult();
        result.slope = slope;
        result.intercept = intercept;
        result.rSquared = rSquared;
        
        return result;
    }
    
    private static double calculateConfidence(double rSquared) {
        if (rSquared < 0.5) {
            return 0.3;
        } else if (rSquared < 0.7) {
            return 0.5;
        } else if (rSquared < 0.85) {
            return 0.7;
        } else if (rSquared < 0.95) {
            return 0.9;
        } else {
            return 0.95;
        }
    }
    
    private static double calculateFirstHalfMean(List<Double> values) {
        if (values.isEmpty()) return 0.0;
        
        int half = values.size() / 2;
        double sum = 0.0;
        
        for (int i = 0; i < half; i++) {
            sum += values.get(i);
        }
        
        return sum / half;
    }
    
    private static double calculateSecondHalfMean(List<Double> values) {
        if (values.isEmpty()) return 0.0;
        
        int half = values.size() / 2;
        int start = half;
        int count = values.size() - start;
        
        if (count == 0) return 0.0;
        
        double sum = 0.0;
        for (int i = start; i < values.size(); i++) {
            sum += values.get(i);
        }
        
        return sum / count;
    }
    
    public static class TrendResult {
        private AnalysisResult.Trend trend;
        private double slope;
        private double intercept;
        private double rSquared;
        private double confidence;
        private double changeRate;
        
        public AnalysisResult.Trend getTrend() {
            return trend;
        }
        
        public void setTrend(AnalysisResult.Trend trend) {
            this.trend = trend;
        }
        
        public double getSlope() {
            return slope;
        }
        
        public void setSlope(double slope) {
            this.slope = slope;
        }
        
        public double getIntercept() {
            return intercept;
        }
        
        public void setIntercept(double intercept) {
            this.intercept = intercept;
        }
        
        public double getRSquared() {
            return rSquared;
        }
        
        public void setRSquared(double rSquared) {
            this.rSquared = rSquared;
        }
        
        public double getConfidence() {
            return confidence;
        }
        
        public void setConfidence(double confidence) {
            this.confidence = confidence;
        }
        
        public double getChangeRate() {
            return changeRate;
        }
        
        public void setChangeRate(double changeRate) {
            this.changeRate = changeRate;
        }
        
        @Override
        public String toString() {
            return "TrendResult{" +
                    "trend=" + trend +
                    ", slope=" + slope +
                    ", rSquared=" + rSquared +
                    ", confidence=" + confidence +
                    '}';
        }
    }
    
    public static class MovingAverageResult {
        private int windowSize;
        private List<Double> movingAverages;
        private double latestAverage;
        private double change;
        
        public int getWindowSize() {
            return windowSize;
        }
        
        public void setWindowSize(int windowSize) {
            this.windowSize = windowSize;
        }
        
        public List<Double> getMovingAverages() {
            return movingAverages;
        }
        
        public void setMovingAverages(List<Double> movingAverages) {
            this.movingAverages = movingAverages;
        }
        
        public double getLatestAverage() {
            return latestAverage;
        }
        
        public void setLatestAverage(double latestAverage) {
            this.latestAverage = latestAverage;
        }
        
        public double getChange() {
            return change;
        }
        
        public void setChange(double change) {
            this.change = change;
        }
    }
    
    private static class LinearRegressionResult {
        double slope;
        double intercept;
        double rSquared;
    }
}