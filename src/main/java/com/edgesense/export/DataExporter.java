package com.edgesense.export;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.opencsv.CSVWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.FileWriter;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * 数据导出管理器
 * 负责将数据导出为不同格式的文件
 */
public class DataExporter {
    
    private static final Logger logger = LoggerFactory.getLogger(DataExporter.class);
    
    private static DataExporter instance;
    private String exportPath;
    private String defaultFormat;
    private ObjectMapper objectMapper;
    private DateTimeFormatter timestampFormatter;
    private DateTimeFormatter filenameFormatter;
    
    private DataExporter() {
        ConfigManager config = ConfigManager.getInstance();
        this.exportPath = config.getProperty("export.path", "./exports");
        this.defaultFormat = config.getProperty("export.default.format", "csv");
        this.objectMapper = new ObjectMapper();
        this.objectMapper.registerModule(new JavaTimeModule());
        this.timestampFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
        this.filenameFormatter = DateTimeFormatter.ofPattern("yyyyMMdd_HHmmss");
        
        initializeExportPath();
    }
    
    public static synchronized DataExporter getInstance() {
        if (instance == null) {
            instance = new DataExporter();
        }
        return instance;
    }
    
    private void initializeExportPath() {
        try {
            Path path = Paths.get(exportPath);
            if (!Files.exists(path)) {
                Files.createDirectories(path);
                logger.info("导出目录已创建: {}", exportPath);
            } else {
                logger.info("导出目录已存在: {}", exportPath);
            }
        } catch (IOException e) {
            logger.error("初始化导出目录失败: {}", e.getMessage());
        }
    }
    
    public String exportSensorData(List<SensorData> dataList, ExportFormat format) {
        if (dataList == null || dataList.isEmpty()) {
            logger.warn("数据列表为空，无法导出");
            return null;
        }
        
        String timestamp = LocalDateTime.now().format(filenameFormatter);
        String filename = String.format("sensor_data_%s.%s", timestamp, format.getExtension());
        Path filePath = Paths.get(exportPath, filename);
        
        try {
            switch (format) {
                case CSV:
                    exportToCSV(dataList, filePath);
                    break;
                case JSON:
                    exportToJSON(dataList, filePath);
                    break;
                default:
                    logger.warn("不支持的导出格式: {}", format);
                    return null;
            }
            
            logger.info("数据导出成功: {} ({}条记录)", filePath, dataList.size());
            return filePath.toString();
            
        } catch (IOException e) {
            logger.error("数据导出失败: {}", e.getMessage());
            return null;
        }
    }
    
    public String exportSensorData(List<SensorData> dataList) {
        return exportSensorData(dataList, ExportFormat.fromString(defaultFormat));
    }
    
    public String exportAnalysisResult(AnalysisResult result, ExportFormat format) {
        if (result == null) {
            logger.warn("分析结果为空，无法导出");
            return null;
        }
        
        String timestamp = LocalDateTime.now().format(filenameFormatter);
        String filename = String.format("analysis_result_%s.%s", timestamp, format.getExtension());
        Path filePath = Paths.get(exportPath, filename);
        
        try {
            if (format == ExportFormat.JSON) {
                objectMapper.writerWithDefaultPrettyPrinter().writeValue(filePath.toFile(), result);
            } else if (format == ExportFormat.CSV) {
                exportAnalysisResultToCSV(result, filePath);
            }
            
            logger.info("分析结果导出成功: {}", filePath);
            return filePath.toString();
            
        } catch (IOException e) {
            logger.error("分析结果导出失败: {}", e.getMessage());
            return null;
        }
    }
    
    private void exportToCSV(List<SensorData> dataList, Path filePath) throws IOException {
        try (CSVWriter writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            String[] header = {"Timestamp", "SensorID", "SensorType", "Value", "Unit", "Quality"};
            writer.writeNext(header);
            
            for (SensorData data : dataList) {
                if (data == null) continue;
                
                String[] row = {
                        data.getTimestamp() != null ? data.getTimestamp().format(timestampFormatter) : "",
                        data.getSensorId() != null ? data.getSensorId() : "",
                        data.getSensorType() != null ? data.getSensorType() : "",
                        String.valueOf(data.getValue()),
                        data.getUnit() != null ? data.getUnit() : "",
                        data.getQuality() != null ? data.getQuality() : ""
                };
                writer.writeNext(row);
            }
        }
    }
    
    private void exportToJSON(List<SensorData> dataList, Path filePath) throws IOException {
        List<Map<String, Object>> dataMaps = new ArrayList<>();
        
        for (SensorData data : dataList) {
            if (data == null) continue;
            
            Map<String, Object> map = new HashMap<>();
            map.put("timestamp", data.getTimestamp() != null ? 
                    data.getTimestamp().format(timestampFormatter) : null);
            map.put("sensorId", data.getSensorId());
            map.put("sensorType", data.getSensorType());
            map.put("value", data.getValue());
            map.put("unit", data.getUnit());
            map.put("quality", data.getQuality());
            
            if (data.getMetadata() != null) {
                map.put("metadata", data.getMetadata());
            }
            
            dataMaps.add(map);
        }
        
        objectMapper.writerWithDefaultPrettyPrinter().writeValue(filePath.toFile(), dataMaps);
    }
    
    private void exportAnalysisResultToCSV(AnalysisResult result, Path filePath) throws IOException {
        try (CSVWriter writer = new CSVWriter(new FileWriter(filePath.toFile()))) {
            writer.writeNext(new String[]{"Metric", "Value"});
            
            writer.writeNext(new String[]{"SensorID", result.getSensorId()});
            writer.writeNext(new String[]{"SensorType", result.getSensorType()});
            writer.writeNext(new String[]{"StartTime", result.getStartTime() != null ? 
                    result.getStartTime().format(timestampFormatter) : ""});
            writer.writeNext(new String[]{"EndTime", result.getEndTime() != null ? 
                    result.getEndTime().format(timestampFormatter) : ""});
            writer.writeNext(new String[]{"DataPoints", String.valueOf(result.getDataPoints())});
            
            writer.writeNext(new String[]{"Min", String.valueOf(result.getMin())});
            writer.writeNext(new String[]{"Max", String.valueOf(result.getMax())});
            writer.writeNext(new String[]{"Mean", String.valueOf(result.getMean())});
            writer.writeNext(new String[]{"Median", String.valueOf(result.getMedian())});
            writer.writeNext(new String[]{"Variance", String.valueOf(result.getVariance())});
            writer.writeNext(new String[]{"StandardDeviation", String.valueOf(result.getStandardDeviation())});
            
            writer.writeNext(new String[]{"AnomalyDetected", String.valueOf(result.isAnomalyDetected())});
            writer.writeNext(new String[]{"AnomalyCount", result.getAnomalies() != null ? 
                    String.valueOf(result.getAnomalies().size()) : "0"});
            writer.writeNext(new String[]{"AnomalyScore", String.valueOf(result.getAnomalyScore())});
            
            writer.writeNext(new String[]{"Trend", result.getTrend() != null ? 
                    result.getTrend().toString() : ""});
            writer.writeNext(new String[]{"TrendSlope", String.valueOf(result.getTrendSlope())});
            writer.writeNext(new String[]{"TrendConfidence", String.valueOf(result.getTrendConfidence())});
        }
    }
    
    public String getExportPath() {
        return exportPath;
    }
    
    public void setExportPath(String exportPath) {
        this.exportPath = exportPath;
        initializeExportPath();
    }
    
    public String getDefaultFormat() {
        return defaultFormat;
    }
    
    public void setDefaultFormat(String defaultFormat) {
        this.defaultFormat = defaultFormat;
    }
    
    public enum ExportFormat {
        CSV("csv"),
        JSON("json");
        
        private final String extension;
        
        ExportFormat(String extension) {
            this.extension = extension;
        }
        
        public String getExtension() {
            return extension;
        }
        
        public static ExportFormat fromString(String format) {
            if (format == null) {
                return CSV;
            }
            
            for (ExportFormat f : values()) {
                if (f.extension.equalsIgnoreCase(format)) {
                    return f;
                }
            }
            
            return CSV;
        }
    }
}