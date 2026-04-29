package com.edgesense.visualization;

import com.edgesense.analysis.AnalysisManager;
import com.edgesense.analysis.StatisticsAnalyzer;
import com.edgesense.analysis.TrendAnalyzer;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import com.edgesense.sensor.Sensor;
import com.edgesense.sensor.SensorManager;
import com.edgesense.storage.DataCache;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;

/**
 * 可视化管理器
 * 整合所有可视化功能，提供统一接口
 */
public class VisualizationManager {
    
    private static final Logger logger = LoggerFactory.getLogger(VisualizationManager.class);
    
    private static VisualizationManager instance;
    private AsciiChartGenerator chartGenerator;
    
    private VisualizationManager() {
        this.chartGenerator = new AsciiChartGenerator();
    }
    
    public static synchronized VisualizationManager getInstance() {
        if (instance == null) {
            instance = new VisualizationManager();
        }
        return instance;
    }
    
    /**
     * 生成传感器数据的完整可视化报告
     */
    public String generateSensorReport(String sensorId) {
        StringBuilder report = new StringBuilder();
        
        Sensor sensor = SensorManager.getInstance().getSensor(sensorId);
        if (sensor == null) {
            return "传感器不存在: " + sensorId;
        }
        
        List<SensorData> dataList = DataCache.getInstance().getDataBySensor(sensorId);
        
        if (dataList.isEmpty()) {
            return "传感器 " + sensor.getSensorName() + " 暂无数据";
        }
        
        report.append(NEWLINE);
        report.append("╔══════════════════════════════════════════════════════════════════════╗").append(NEWLINE);
        report.append("║                    传感器数据可视化报告                                  ║").append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        report.append(String.format("║  传感器名称: %-52s ║%n", sensor.getSensorName()));
        report.append(String.format("║  传感器ID: %-54s ║%n", sensorId));
        report.append(String.format("║  传感器类型: %-52s ║%n", sensor.getSensorType()));
        report.append(String.format("║  测量单位: %-54s ║%n", sensor.getUnit()));
        report.append(String.format("║  数据点数: %-54d ║%n", dataList.size()));
        report.append(String.format("║  传感器状态: %-52s ║%n", sensor.isAvailable() ? "正常" : "不可用"));
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        StatisticsAnalyzer.StatisticsResult stats = StatisticsAnalyzer.analyze(dataList);
        if (stats != null) {
            report.append(chartGenerator.generateStatisticsReport(
                    sensor.getSensorName(),
                    sensor.getUnit(),
                    stats.getMin(),
                    stats.getMax(),
                    stats.getMean(),
                    stats.getMedian(),
                    stats.getStandardDeviation(),
                    stats.getCount()
            ));
        }
        
        report.append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        report.append("║                           数据趋势图                                    ║").append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        report.append(chartGenerator.generateLineChart(
                dataList,
                sensor.getSensorName() + " 数据趋势"
        ));
        
        if (dataList.size() >= 20) {
            report.append(NEWLINE);
            report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
            report.append("║                           数据分布图                                    ║").append(NEWLINE);
            report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
            
            report.append(chartGenerator.generateBarChart(
                    dataList,
                    sensor.getSensorName() + " 数据分布"
            ));
        }
        
        if (dataList.size() >= 5) {
            TrendAnalyzer.TrendResult trendResult = TrendAnalyzer.analyzeTrend(dataList);
            if (trendResult != null) {
                report.append(NEWLINE);
                report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
                report.append("║                           趋势分析结果                                  ║").append(NEWLINE);
                report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
                
                report.append(chartGenerator.generateTrendIndicator(
                        sensor.getSensorName(),
                        trendResult.getSlope(),
                        trendResult.getTrend() != null ? trendResult.getTrend().toString() : "UNKNOWN",
                        trendResult.getConfidence()
                ));
            }
        }
        
        report.append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        report.append("║                           最新数据明细                                  ║").append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        report.append(chartGenerator.generateDataTable(dataList, 10));
        
        report.append(NEWLINE);
        report.append("╚══════════════════════════════════════════════════════════════════════╝").append(NEWLINE);
        
        return report.toString();
    }
    
    /**
     * 生成所有传感器的汇总报告
     */
    public String generateAllSensorsSummary() {
        StringBuilder summary = new StringBuilder();
        
        summary.append(NEWLINE);
        summary.append("╔══════════════════════════════════════════════════════════════════════╗").append(NEWLINE);
        summary.append("║                    传感器数据汇总报告                                    ║").append(NEWLINE);
        summary.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        summary.append(String.format("║  总传感器数: %-52d ║%n", 
                SensorManager.getInstance().getSensorCount()));
        summary.append(String.format("║  可用传感器: %-52d ║%n", 
                SensorManager.getInstance().getAvailableSensorCount()));
        summary.append(String.format("║  总数据点数: %-52d ║%n", 
                DataCache.getInstance().getTotalCacheSize()));
        summary.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        summary.append("║  传感器                    │ 数据点 │    最新值    │  状态  │         ║").append(NEWLINE);
        summary.append("╠───────────────────────────────────────────────────────────────────────╣").append(NEWLINE);
        
        for (Sensor sensor : SensorManager.getInstance().getAllSensors()) {
            List<SensorData> dataList = DataCache.getInstance().getDataBySensor(sensor.getSensorId());
            
            String latestValueStr = "---";
            if (!dataList.isEmpty()) {
                SensorData latest = dataList.get(dataList.size() - 1);
                latestValueStr = String.format("%.2f %s", latest.getValue(), 
                        latest.getUnit() != null ? latest.getUnit() : "");
            }
            
            String status = sensor.isAvailable() ? "正常" : "不可用";
            
            summary.append(String.format("║  %-24s │ %6d │ %12s │ %6s │         ║%n",
                    sensor.getSensorName(),
                    dataList.size(),
                    latestValueStr,
                    status));
        }
        
        summary.append("╚══════════════════════════════════════════════════════════════════════╝").append(NEWLINE);
        
        return summary.toString();
    }
    
    /**
     * 生成分析结果的可视化报告
     */
    public String generateAnalysisReport(AnalysisResult result) {
        if (result == null) {
            return "分析结果为空";
        }
        
        StringBuilder report = new StringBuilder();
        
        report.append(NEWLINE);
        report.append("╔══════════════════════════════════════════════════════════════════════╗").append(NEWLINE);
        report.append("║                    数据分析结果报告                                      ║").append(NEWLINE);
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        report.append(String.format("║  传感器ID: %-54s ║%n", 
                result.getSensorId() != null ? result.getSensorId() : "---"));
        report.append(String.format("║  传感器类型: %-52s ║%n", 
                result.getSensorType() != null ? result.getSensorType() : "---"));
        report.append(String.format("║  数据点数: %-54d ║%n", 
                result.getDataPoints()));
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        report.append("║                           统计信息                                       ║").append(NEWLINE);
        report.append(String.format("║    最小值: %10.4f                        ║%n", result.getMin()));
        report.append(String.format("║    最大值: %10.4f                        ║%n", result.getMax()));
        report.append(String.format("║    平均值: %10.4f                        ║%n", result.getMean()));
        report.append(String.format("║    中位数: %10.4f                        ║%n", result.getMedian()));
        report.append(String.format("║    标准差: %10.4f                        ║%n", result.getStandardDeviation()));
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        report.append("║                           趋势分析                                       ║").append(NEWLINE);
        report.append(String.format("║    趋势方向: %-28s                      ║%n", 
                result.getTrend() != null ? result.getTrend().toString() : "UNKNOWN"));
        report.append(String.format("║    趋势斜率: %+10.6f                      ║%n", result.getTrendSlope()));
        report.append(String.format("║    置信度:   %10.1f%%                      ║%n", 
                result.getTrendConfidence() * 100));
        report.append("╠══════════════════════════════════════════════════════════════════════╣").append(NEWLINE);
        
        report.append("║                           异常检测                                       ║").append(NEWLINE);
        report.append(String.format("║    是否检测到异常: %-24s                ║%n", 
                result.isAnomalyDetected() ? "是" : "否"));
        report.append(String.format("║    异常数量: %-30d                      ║%n", 
                result.getAnomalies() != null ? result.getAnomalies().size() : 0));
        report.append(String.format("║    异常分数: %10.2f%%                      ║%n", 
                result.getAnomalyScore()));
        
        if (result.getAnomalies() != null && !result.getAnomalies().isEmpty()) {
            report.append("║    ────────────────────────────────────────────────────────────────    ║").append(NEWLINE);
            report.append("║    异常明细:                                                              ║").append(NEWLINE);
            
            int displayCount = Math.min(result.getAnomalies().size(), 5);
            for (int i = 0; i < displayCount; i++) {
                AnalysisResult.AnomalyPoint anomaly = result.getAnomalies().get(i);
                report.append(String.format("║      [%d] 时间: %s, 值: %.2f, 类型: %s  ║%n",
                        i + 1,
                        anomaly.getTimestamp() != null ? anomaly.getTimestamp().toString() : "---",
                        anomaly.getValue(),
                        anomaly.getType() != null ? anomaly.getType() : "---"));
            }
            
            if (result.getAnomalies().size() > 5) {
                report.append(String.format("║      ... 还有 %d 个异常未显示                                          ║%n",
                        result.getAnomalies().size() - 5));
            }
        }
        
        report.append("╚══════════════════════════════════════════════════════════════════════╝").append(NEWLINE);
        
        return report.toString();
    }
    
    private static final String NEWLINE = System.lineSeparator();
    
    public AsciiChartGenerator getChartGenerator() {
        return chartGenerator;
    }
}