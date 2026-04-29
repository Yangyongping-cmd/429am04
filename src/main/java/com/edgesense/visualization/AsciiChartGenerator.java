package com.edgesense.visualization;

import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * ASCII图表生成器
 * 用于生成轻量级的文本图表，适合边缘设备无GUI环境
 */
public class AsciiChartGenerator {
    
    private static final Logger logger = LoggerFactory.getLogger(AsciiChartGenerator.class);
    
    private static final char BAR_CHAR = '█';
    private static final char DASH_CHAR = '-';
    private static final char PIPE_CHAR = '|';
    private static final char DOT_CHAR = '·';
    private static final char STAR_CHAR = '*';
    private static final String NEWLINE = System.lineSeparator();
    
    private DateTimeFormatter timeFormatter;
    private int defaultChartWidth;
    private int defaultChartHeight;
    
    public AsciiChartGenerator() {
        this.timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss");
        this.defaultChartWidth = 60;
        this.defaultChartHeight = 10;
    }
    
    public AsciiChartGenerator(int chartWidth, int chartHeight) {
        this();
        this.defaultChartWidth = chartWidth;
        this.defaultChartHeight = chartHeight;
    }
    
    /**
     * 生成柱状图
     */
    public String generateBarChart(List<SensorData> dataList, String title) {
        return generateBarChart(dataList, title, defaultChartWidth, defaultChartHeight);
    }
    
    public String generateBarChart(List<SensorData> dataList, String title, int width, int height) {
        if (dataList == null || dataList.isEmpty()) {
            return "没有数据可显示" + NEWLINE;
        }
        
        StringBuilder sb = new StringBuilder();
        
        List<Double> values = new ArrayList<>();
        List<String> labels = new ArrayList<>();
        
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
                labels.add(data.getTimestamp() != null ? 
                        data.getTimestamp().format(timeFormatter) : "---");
            }
        }
        
        if (values.isEmpty()) {
            return "没有有效数据" + NEWLINE;
        }
        
        double min = Collections.min(values);
        double max = Collections.max(values);
        double range = max - min;
        if (range == 0) range = 1.0;
        
        int barCount = Math.min(values.size(), width / 4);
        int step = values.size() / barCount;
        if (step == 0) step = 1;
        
        sb.append(NEWLINE);
        sb.append("  ").append(title).append(NEWLINE);
        sb.append("  ").append(repeatString("=", title.length())).append(NEWLINE);
        sb.append(NEWLINE);
        
        int barWidth = 3;
        double valueRange = max - min;
        if (valueRange == 0) valueRange = 1;
        
        for (int row = height; row >= 0; row--) {
            double valueLevel = min + (valueRange * row / height);
            
            sb.append(String.format("%8.2f ", valueLevel));
            sb.append(PIPE_CHAR);
            
            for (int i = 0; i < barCount; i++) {
                int dataIndex = i * step;
                if (dataIndex >= values.size()) dataIndex = values.size() - 1;
                
                double value = values.get(dataIndex);
                int barHeight = (int) Math.round((value - min) / valueRange * height);
                
                if (barHeight >= row) {
                    sb.append(repeatString(String.valueOf(BAR_CHAR), barWidth));
                } else {
                    sb.append(repeatString(" ", barWidth));
                }
                sb.append(" ");
            }
            
            sb.append(NEWLINE);
        }
        
        sb.append(String.format("%8s ", "")).append("+");
        for (int i = 0; i < barCount; i++) {
            sb.append(repeatString(String.valueOf(DASH_CHAR), barWidth)).append("+");
        }
        sb.append(NEWLINE);
        
        sb.append(String.format("%8s ", "")).append(" ");
        for (int i = 0; i < barCount; i++) {
            int dataIndex = i * step;
            if (dataIndex >= labels.size()) dataIndex = labels.size() - 1;
            String label = labels.get(dataIndex);
            if (label.length() > barWidth) {
                label = label.substring(0, barWidth);
            }
            sb.append(String.format("%" + barWidth + "s ", label));
        }
        sb.append(NEWLINE);
        
        sb.append(NEWLINE);
        sb.append("  数据范围: ").append(String.format("%.2f", min)).append(" ~ ")
          .append(String.format("%.2f", max)).append(NEWLINE);
        sb.append("  数据点数: ").append(values.size()).append(NEWLINE);
        
        return sb.toString();
    }
    
    /**
     * 生成折线图（使用点和线表示）
     */
    public String generateLineChart(List<SensorData> dataList, String title) {
        return generateLineChart(dataList, title, defaultChartWidth, defaultChartHeight);
    }
    
    public String generateLineChart(List<SensorData> dataList, String title, int width, int height) {
        if (dataList == null || dataList.isEmpty()) {
            return "没有数据可显示" + NEWLINE;
        }
        
        StringBuilder sb = new StringBuilder();
        
        List<Double> values = new ArrayList<>();
        
        for (SensorData data : dataList) {
            if (data != null) {
                values.add(data.getValue());
            }
        }
        
        if (values.isEmpty()) {
            return "没有有效数据" + NEWLINE;
        }
        
        double min = Collections.min(values);
        double max = Collections.max(values);
        double valueRange = max - min;
        if (valueRange == 0) valueRange = 1;
        
        int pointCount = Math.min(values.size(), width - 10);
        int step = values.size() / pointCount;
        if (step == 0) step = 1;
        
        sb.append(NEWLINE);
        sb.append("  ").append(title).append(NEWLINE);
        sb.append("  ").append(repeatString("=", title.length())).append(NEWLINE);
        sb.append(NEWLINE);
        
        List<Integer> plotPoints = new ArrayList<>();
        for (int i = 0; i < pointCount; i++) {
            int dataIndex = i * step;
            if (dataIndex >= values.size()) dataIndex = values.size() - 1;
            double value = values.get(dataIndex);
            int plotY = (int) Math.round((value - min) / valueRange * height);
            plotPoints.add(plotY);
        }
        
        for (int row = height; row >= 0; row--) {
            double valueLevel = min + (valueRange * row / height);
            
            sb.append(String.format("%8.2f ", valueLevel));
            sb.append(PIPE_CHAR);
            
            for (int col = 0; col < pointCount; col++) {
                int plotY = plotPoints.get(col);
                
                if (plotY == row) {
                    sb.append(STAR_CHAR);
                } else {
                    int prevY = col > 0 ? plotPoints.get(col - 1) : plotY;
                    
                    boolean isOnLine = false;
                    if (col > 0) {
                        int minY = Math.min(prevY, plotY);
                        int maxY = Math.max(prevY, plotY);
                        if (row > minY && row < maxY) {
                            isOnLine = true;
                        }
                    }
                    
                    if (isOnLine) {
                        sb.append(DASH_CHAR);
                    } else {
                        sb.append(" ");
                    }
                }
            }
            
            sb.append(NEWLINE);
        }
        
        sb.append(String.format("%8s ", "")).append("+");
        sb.append(repeatString(String.valueOf(DASH_CHAR), pointCount)).append(NEWLINE);
        
        sb.append(NEWLINE);
        sb.append("  数据范围: ").append(String.format("%.2f", min)).append(" ~ ")
          .append(String.format("%.2f", max)).append(NEWLINE);
        sb.append("  数据点数: ").append(values.size()).append(NEWLINE);
        sb.append("  图例: ").append(STAR_CHAR).append("=数据点, ").append(DASH_CHAR).append("=趋势线").append(NEWLINE);
        
        return sb.toString();
    }
    
    /**
     * 生成统计报表
     */
    public String generateStatisticsReport(String sensorName, String unit, 
                                            double min, double max, double mean, 
                                            double median, double stdDev, int count) {
        StringBuilder sb = new StringBuilder();
        
        sb.append(NEWLINE);
        sb.append("  ╔══════════════════════════════════════════════════════════╗").append(NEWLINE);
        sb.append("  ║                 统计分析报表                               ║").append(NEWLINE);
        sb.append("  ╠══════════════════════════════════════════════════════════╣").append(NEWLINE);
        sb.append(String.format("  ║  传感器: %-45s ║%n", sensorName));
        sb.append(String.format("  ║  数据点数: %-44d ║%n", count));
        sb.append("  ╠══════════════════════════════════════════════════════════╣").append(NEWLINE);
        sb.append(String.format("  ║  最小值: %10.4f %-30s ║%n", min, unit));
        sb.append(String.format("  ║  最大值: %10.4f %-30s ║%n", max, unit));
        sb.append(String.format("  ║  平均值: %10.4f %-30s ║%n", mean, unit));
        sb.append(String.format("  ║  中位数: %10.4f %-30s ║%n", median, unit));
        sb.append(String.format("  ║  标准差: %10.4f %-30s ║%n", stdDev, unit));
        sb.append("  ╠══════════════════════════════════════════════════════════╣").append(NEWLINE);
        sb.append(String.format("  ║  数据范围: %10.4f ~ %-30.4f ║%n", min, max));
        sb.append(String.format("  ║  离散程度: %10.4f (变异系数)                     ║%n", 
                mean > 0 ? stdDev / mean : 0.0));
        sb.append("  ╚══════════════════════════════════════════════════════════╝").append(NEWLINE);
        
        return sb.toString();
    }
    
    /**
     * 生成简单的数据表格
     */
    public String generateDataTable(List<SensorData> dataList, int maxRows) {
        if (dataList == null || dataList.isEmpty()) {
            return "没有数据可显示" + NEWLINE;
        }
        
        StringBuilder sb = new StringBuilder();
        
        int displayCount = Math.min(dataList.size(), maxRows);
        boolean hasMore = dataList.size() > maxRows;
        
        sb.append(NEWLINE);
        sb.append("  ┌─────────────────────────────────────────────────────────────────────┐").append(NEWLINE);
        sb.append("  │  序号  │          时间          │    值    │ 单位 │   质量   │").append(NEWLINE);
        sb.append("  ├─────────────────────────────────────────────────────────────────────┤").append(NEWLINE);
        
        for (int i = 0; i < displayCount; i++) {
            SensorData data = dataList.get(dataList.size() - displayCount + i);
            if (data == null) continue;
            
            String timeStr = data.getTimestamp() != null ? 
                    data.getTimestamp().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")) : "---";
            String valueStr = String.format("%8.2f", data.getValue());
            String unitStr = data.getUnit() != null ? data.getUnit() : "";
            String qualityStr = data.getQuality() != null ? data.getQuality() : "正常";
            
            sb.append(String.format("  │ %5d  │ %-22s │ %s │ %-4s │ %-8s │%n",
                    i + 1, timeStr, valueStr, unitStr, qualityStr));
        }
        
        sb.append("  └─────────────────────────────────────────────────────────────────────┘").append(NEWLINE);
        
        if (hasMore) {
            sb.append("  ... 还有 ").append(dataList.size() - maxRows).append(" 条数据").append(NEWLINE);
        }
        
        return sb.toString();
    }
    
    /**
     * 生成趋势指示器
     */
    public String generateTrendIndicator(String sensorName, double slope, String trend, double confidence) {
        StringBuilder sb = new StringBuilder();
        
        sb.append(NEWLINE);
        sb.append("  [趋势分析] ").append(sensorName).append(NEWLINE);
        sb.append("  ──────────────────────────────────────").append(NEWLINE);
        
        String trendIcon;
        String trendDesc;
        
        switch (trend.toUpperCase()) {
            case "INCREASING":
                trendIcon = "↑";
                trendDesc = "上升趋势";
                break;
            case "DECREASING":
                trendIcon = "↓";
                trendDesc = "下降趋势";
                break;
            case "STABLE":
                trendIcon = "→";
                trendDesc = "保持稳定";
                break;
            default:
                trendIcon = "?";
                trendDesc = "未知趋势";
        }
        
        sb.append("  趋势方向: ").append(trendIcon).append(" ").append(trendDesc).append(NEWLINE);
        sb.append("  变化斜率: ").append(String.format("%+.6f", slope)).append(NEWLINE);
        sb.append("  置信度: ").append(String.format("%.1f%%", confidence * 100)).append(NEWLINE);
        
        int barLength = (int) (confidence * 20);
        sb.append("  置信度: [").append(repeatString(String.valueOf(BAR_CHAR), barLength))
          .append(repeatString(" ", 20 - barLength)).append("]").append(NEWLINE);
        
        return sb.toString();
    }
    
    private String repeatString(String str, int count) {
        if (count <= 0) return "";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < count; i++) {
            sb.append(str);
        }
        return sb.toString();
    }
    
    public int getDefaultChartWidth() {
        return defaultChartWidth;
    }
    
    public void setDefaultChartWidth(int defaultChartWidth) {
        this.defaultChartWidth = defaultChartWidth;
    }
    
    public int getDefaultChartHeight() {
        return defaultChartHeight;
    }
    
    public void setDefaultChartHeight(int defaultChartHeight) {
        this.defaultChartHeight = defaultChartHeight;
    }
}