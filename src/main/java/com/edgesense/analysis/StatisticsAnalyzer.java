package com.edgesense.analysis;

import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.*;

/**
 * 基础统计分析器
 * 提供基础的统计计算功能
 */
public class StatisticsAnalyzer {
    
    private static final Logger logger = LoggerFactory.getLogger(StatisticsAnalyzer.class);
    
    public static StatisticsResult analyze(List<SensorData> dataList) {
        if (dataList == null || dataList.isEmpty()) {
            logger.warn("数据列表为空，无法进行统计分析");
            return null;
        }
        
        List<Double> values = new ArrayList<>();
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.isEmpty()) {
            logger.warn("没有有效的数据值，无法进行统计分析");
            return null;
        }
        
        StatisticsResult result = new StatisticsResult();
        
        double sum = 0.0;
        double min = Double.MAX_VALUE;
        double max = Double.MIN_VALUE;
        
        for (double value : values) {
            sum += value;
            if (value < min) min = value;
            if (value > max) max = value;
        }
        
        double mean = sum / values.size();
        
        double variance = 0.0;
        for (double value : values) {
            variance += Math.pow(value - mean, 2);
        }
        variance /= values.size();
        
        double standardDeviation = Math.sqrt(variance);
        
        List<Double> sortedValues = new ArrayList<>(values);
        Collections.sort(sortedValues);
        double median;
        int size = sortedValues.size();
        if (size % 2 == 0) {
            median = (sortedValues.get(size/2 - 1) + sortedValues.get(size/2)) / 2.0;
        } else {
            median = sortedValues.get(size/2);
        }
        
        result.setMin(min);
        result.setMax(max);
        result.setMean(mean);
        result.setMedian(median);
        result.setVariance(variance);
        result.setStandardDeviation(standardDeviation);
        result.setSum(sum);
        result.setCount(values.size());
        result.setRange(max - min);
        
        logger.debug("统计分析完成: 最小值={}, 最大值={}, 平均值={}, 标准差={}", 
                min, max, mean, standardDeviation);
        
        return result;
    }
    
    public static double calculateMean(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return Double.NaN;
        }
        
        double sum = 0.0;
        for (double value : values) {
            sum += value;
        }
        
        return sum / values.size();
    }
    
    public static double calculateMedian(List<Double> values) {
        if (values == null || values.isEmpty()) {
            return Double.NaN;
        }
        
        List<Double> sorted = new ArrayList<>(values);
        Collections.sort(sorted);
        
        int size = sorted.size();
        if (size % 2 == 0) {
            return (sorted.get(size/2 - 1) + sorted.get(size/2)) / 2.0;
        } else {
            return sorted.get(size/2);
        }
    }
    
    public static double calculateVariance(List<Double> values) {
        if (values == null || values.size() < 2) {
            return Double.NaN;
        }
        
        double mean = calculateMean(values);
        double sumOfSquares = 0.0;
        
        for (double value : values) {
            sumOfSquares += Math.pow(value - mean, 2);
        }
        
        return sumOfSquares / values.size();
    }
    
    public static double calculateStandardDeviation(List<Double> values) {
        double variance = calculateVariance(values);
        return Double.isNaN(variance) ? Double.NaN : Math.sqrt(variance);
    }
    
    public static double calculateCorrelation(List<Double> xValues, List<Double> yValues) {
        if (xValues == null || yValues == null || xValues.size() != yValues.size() || xValues.size() < 2) {
            return Double.NaN;
        }
        
        int n = xValues.size();
        double sumX = 0.0, sumY = 0.0;
        double sumXY = 0.0;
        double sumX2 = 0.0, sumY2 = 0.0;
        
        for (int i = 0; i < n; i++) {
            double x = xValues.get(i);
            double y = yValues.get(i);
            
            sumX += x;
            sumY += y;
            sumXY += x * y;
            sumX2 += x * x;
            sumY2 += y * y;
        }
        
        double numerator = n * sumXY - sumX * sumY;
        double denominator = Math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY));
        
        if (denominator == 0) {
            return Double.NaN;
        }
        
        return numerator / denominator;
    }
    
    public static class StatisticsResult {
        private double min;
        private double max;
        private double mean;
        private double median;
        private double variance;
        private double standardDeviation;
        private double sum;
        private int count;
        private double range;
        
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
        
        public double getSum() {
            return sum;
        }
        
        public void setSum(double sum) {
            this.sum = sum;
        }
        
        public int getCount() {
            return count;
        }
        
        public void setCount(int count) {
            this.count = count;
        }
        
        public double getRange() {
            return range;
        }
        
        public void setRange(double range) {
            this.range = range;
        }
        
        @Override
        public String toString() {
            return "StatisticsResult{" +
                    "min=" + min +
                    ", max=" + max +
                    ", mean=" + mean +
                    ", median=" + median +
                    ", variance=" + variance +
                    ", standardDeviation=" + standardDeviation +
                    ", count=" + count +
                    '}';
        }
    }
}