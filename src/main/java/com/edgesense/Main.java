package com.edgesense;

import com.edgesense.analysis.AnalysisManager;
import com.edgesense.collector.DataCollector;
import com.edgesense.config.ConfigManager;
import com.edgesense.export.DataExporter;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import com.edgesense.monitor.DeviceMonitor;
import com.edgesense.sensor.Sensor;
import com.edgesense.sensor.SensorManager;
import com.edgesense.sensor.impl.HumiditySensor;
import com.edgesense.sensor.impl.PressureSensor;
import com.edgesense.sensor.impl.TemperatureSensor;
import com.edgesense.storage.DataCache;
import com.edgesense.storage.DataStorageManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.Scanner;
import java.util.concurrent.CountDownLatch;

/**
 * EdgeSense 边缘设备数据采集分析器
 * 主程序入口
 */
public class Main {
    
    private static final Logger logger = LoggerFactory.getLogger(Main.class);
    
    private static final CountDownLatch shutdownLatch = new CountDownLatch(1);
    
    public static void main(String[] args) {
        logger.info("========================================");
        logger.info("  EdgeSense 边缘设备数据采集分析器");
        logger.info("  版本: 1.0.0");
        logger.info("========================================");
        
        try {
            initializeSystem();
            
            registerSensors();
            
            startComponents();
            
            addShutdownHook();
            
            showInteractiveMenu();
            
            shutdownLatch.await();
            
        } catch (Exception e) {
            logger.error("系统运行时发生异常: {}", e.getMessage(), e);
            shutdownSystem();
        }
    }
    
    private static void initializeSystem() {
        logger.info("正在初始化系统...");
        
        ConfigManager config = ConfigManager.getInstance();
        logger.info("配置管理器已初始化");
        
        SensorManager sensorManager = SensorManager.getInstance();
        logger.info("传感器管理器已初始化");
        
        DataCache dataCache = DataCache.getInstance();
        logger.info("数据缓存管理器已初始化");
        
        DataStorageManager storageManager = DataStorageManager.getInstance();
        logger.info("数据存储管理器已初始化");
        
        DataCollector dataCollector = DataCollector.getInstance();
        logger.info("数据采集器已初始化");
        
        AnalysisManager analysisManager = AnalysisManager.getInstance();
        logger.info("数据分析管理器已初始化");
        
        DeviceMonitor deviceMonitor = DeviceMonitor.getInstance();
        logger.info("设备监控器已初始化");
        
        DataExporter dataExporter = DataExporter.getInstance();
        logger.info("数据导出器已初始化");
        
        logger.info("系统初始化完成");
    }
    
    private static void registerSensors() {
        logger.info("正在注册传感器...");
        
        SensorManager sensorManager = SensorManager.getInstance();
        
        Sensor tempSensor = new TemperatureSensor("TEMP-001", "环境温度传感器");
        sensorManager.registerSensor(tempSensor);
        
        Sensor humiditySensor = new HumiditySensor("HUMID-001", "环境湿度传感器");
        sensorManager.registerSensor(humiditySensor);
        
        Sensor pressureSensor = new PressureSensor("PRESS-001", "大气压力传感器");
        sensorManager.registerSensor(pressureSensor);
        
        sensorManager.initializeAllSensors();
        
        logger.info("传感器注册完成，共注册 {} 个传感器", sensorManager.getSensorCount());
    }
    
    private static void startComponents() {
        logger.info("正在启动系统组件...");
        
        DataCollector dataCollector = DataCollector.getInstance();
        dataCollector.addListener(data -> {
            DataCache.getInstance().addData(data);
            DataStorageManager.getInstance().storeData(data);
        });
        dataCollector.start();
        
        AnalysisManager analysisManager = AnalysisManager.getInstance();
        analysisManager.start();
        
        DeviceMonitor deviceMonitor = DeviceMonitor.getInstance();
        deviceMonitor.start();
        
        logger.info("系统组件启动完成");
    }
    
    private static void addShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            logger.info("接收到关闭信号，正在关闭系统...");
            shutdownSystem();
            shutdownLatch.countDown();
        }));
    }
    
    private static void shutdownSystem() {
        logger.info("正在关闭系统...");
        
        try {
            DataCollector dataCollector = DataCollector.getInstance();
            if (dataCollector.isRunning()) {
                dataCollector.stop();
            }
            
            AnalysisManager analysisManager = AnalysisManager.getInstance();
            if (analysisManager.isRunning()) {
                analysisManager.stop();
            }
            
            DeviceMonitor deviceMonitor = DeviceMonitor.getInstance();
            if (deviceMonitor.isRunning()) {
                deviceMonitor.stop();
            }
            
            DataStorageManager storageManager = DataStorageManager.getInstance();
            storageManager.flushBuffer();
            storageManager.shutdown();
            
            SensorManager sensorManager = SensorManager.getInstance();
            sensorManager.closeAllSensors();
            
            logger.info("系统已关闭");
            
        } catch (Exception e) {
            logger.error("关闭系统时发生异常: {}", e.getMessage(), e);
        }
    }
    
    private static void showInteractiveMenu() {
        Scanner scanner = new Scanner(System.in);
        
        System.out.println("\n========================================");
        System.out.println("  EdgeSense 交互式菜单");
        System.out.println("========================================");
        System.out.println("1. 查看系统状态");
        System.out.println("2. 查看传感器数据");
        System.out.println("3. 执行数据分析");
        System.out.println("4. 导出数据");
        System.out.println("5. 退出");
        System.out.println("========================================");
        System.out.print("请选择操作 (1-5): ");
        
        new Thread(() -> {
            while (true) {
                try {
                    int choice = scanner.nextInt();
                    
                    switch (choice) {
                        case 1:
                            showSystemStatus();
                            break;
                        case 2:
                            showSensorData();
                            break;
                        case 3:
                            performAnalysis();
                            break;
                        case 4:
                            exportData();
                            break;
                        case 5:
                            System.out.println("正在退出...");
                            shutdownSystem();
                            shutdownLatch.countDown();
                            return;
                        default:
                            System.out.println("无效的选择，请重新输入");
                    }
                    
                    System.out.print("\n请选择操作 (1-5): ");
                    
                } catch (Exception e) {
                    System.out.println("输入错误，请重新输入");
                    scanner.nextLine();
                }
            }
        }).start();
    }
    
    private static void showSystemStatus() {
        System.out.println("\n========================================");
        System.out.println("  系统状态");
        System.out.println("========================================");
        
        SensorManager sensorManager = SensorManager.getInstance();
        System.out.println("传感器数量: " + sensorManager.getSensorCount());
        System.out.println("可用传感器: " + sensorManager.getAvailableSensorCount());
        
        DataCache dataCache = DataCache.getInstance();
        System.out.println("缓存数据量: " + dataCache.getTotalCacheSize());
        
        DataCollector dataCollector = DataCollector.getInstance();
        System.out.println("数据采集器状态: " + (dataCollector.isRunning() ? "运行中" : "已停止"));
        
        AnalysisManager analysisManager = AnalysisManager.getInstance();
        System.out.println("分析管理器状态: " + (analysisManager.isRunning() ? "运行中" : "已停止"));
        
        DeviceMonitor deviceMonitor = DeviceMonitor.getInstance();
        System.out.println("设备监控器状态: " + (deviceMonitor.isRunning() ? "运行中" : "已停止"));
        
        if (deviceMonitor.getLastStatus() != null) {
            System.out.println("设备状态: " + deviceMonitor.getLastStatus().getStatus());
            System.out.println("CPU使用率: " + deviceMonitor.getLastStatus().getCpuUsage() + "%");
            System.out.println("内存使用率: " + deviceMonitor.getLastStatus().getMemoryUsage() + "%");
            System.out.println("磁盘使用率: " + deviceMonitor.getLastStatus().getDiskUsage() + "%");
        }
        
        System.out.println("========================================");
    }
    
    private static void showSensorData() {
        System.out.println("\n========================================");
        System.out.println("  传感器数据");
        System.out.println("========================================");
        
        SensorManager sensorManager = SensorManager.getInstance();
        DataCache dataCache = DataCache.getInstance();
        
        for (Sensor sensor : sensorManager.getAllSensors()) {
            String sensorId = sensor.getSensorId();
            String sensorName = sensor.getSensorName();
            
            List<SensorData> dataList = dataCache.getDataBySensor(sensorId);
            
            System.out.println("\n传感器: " + sensorName + " (" + sensorId + ")");
            System.out.println("数据点数量: " + dataList.size());
            
            if (!dataList.isEmpty()) {
                SensorData latestData = dataList.get(dataList.size() - 1);
                System.out.println("最新数据: " + latestData.getValue() + " " + latestData.getUnit());
                System.out.println("时间: " + latestData.getTimestamp());
            }
        }
        
        System.out.println("========================================");
    }
    
    private static void performAnalysis() {
        System.out.println("\n========================================");
        System.out.println("  数据分析");
        System.out.println("========================================");
        
        SensorManager sensorManager = SensorManager.getInstance();
        DataCache dataCache = DataCache.getInstance();
        AnalysisManager analysisManager = AnalysisManager.getInstance();
        
        for (Sensor sensor : sensorManager.getAllSensors()) {
            String sensorId = sensor.getSensorId();
            String sensorName = sensor.getSensorName();
            
            List<SensorData> dataList = dataCache.getDataBySensor(sensorId);
            
            if (dataList.size() < 10) {
                System.out.println("\n传感器: " + sensorName + " - 数据不足，需要至少10个数据点");
                continue;
            }
            
            AnalysisResult result = analysisManager.analyzeData(sensorId, dataList);
            
            if (result == null) {
                System.out.println("\n传感器: " + sensorName + " - 分析失败");
                continue;
            }
            
            System.out.println("\n传感器: " + sensorName + " (" + sensorId + ")");
            System.out.println("数据点数量: " + result.getDataPoints());
            
            System.out.println("\n统计信息:");
            System.out.println("  最小值: " + result.getMin());
            System.out.println("  最大值: " + result.getMax());
            System.out.println("  平均值: " + result.getMean());
            System.out.println("  标准差: " + result.getStandardDeviation());
            
            System.out.println("\n趋势分析:");
            System.out.println("  趋势: " + result.getTrend());
            System.out.println("  斜率: " + result.getTrendSlope());
            System.out.println("  置信度: " + result.getTrendConfidence());
            
            System.out.println("\n异常检测:");
            System.out.println("  是否检测到异常: " + result.isAnomalyDetected());
            System.out.println("  异常数量: " + (result.getAnomalies() != null ? result.getAnomalies().size() : 0));
            System.out.println("  异常分数: " + result.getAnomalyScore() + "%");
        }
        
        System.out.println("========================================");
    }
    
    private static void exportData() {
        System.out.println("\n========================================");
        System.out.println("  数据导出");
        System.out.println("========================================");
        
        DataCache dataCache = DataCache.getInstance();
        DataExporter dataExporter = DataExporter.getInstance();
        
        List<SensorData> allData = dataCache.getAllData();
        
        if (allData.isEmpty()) {
            System.out.println("没有数据可导出");
            System.out.println("========================================");
            return;
        }
        
        System.out.println("可导出数据点数量: " + allData.size());
        System.out.println("导出格式: CSV 和 JSON");
        
        String csvPath = dataExporter.exportSensorData(allData, DataExporter.ExportFormat.CSV);
        if (csvPath != null) {
            System.out.println("CSV文件已导出: " + csvPath);
        }
        
        String jsonPath = dataExporter.exportSensorData(allData, DataExporter.ExportFormat.JSON);
        if (jsonPath != null) {
            System.out.println("JSON文件已导出: " + jsonPath);
        }
        
        System.out.println("========================================");
    }
}