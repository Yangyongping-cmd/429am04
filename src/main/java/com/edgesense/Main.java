package com.edgesense;

import com.edgesense.alert.AlertIntegration;
import com.edgesense.alert.AlertLevel;
import com.edgesense.alert.AlertManager;
import com.edgesense.alert.AlertRecord;
import com.edgesense.analysis.AnalysisManager;
import com.edgesense.backup.BackupManager;
import com.edgesense.backup.BackupRecord;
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
import com.edgesense.visualization.VisualizationManager;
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
    private static Scanner scanner;
    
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
        
        VisualizationManager visualizationManager = VisualizationManager.getInstance();
        logger.info("可视化管理器已初始化");
        
        BackupManager backupManager = BackupManager.getInstance();
        logger.info("备份管理器已初始化");
        
        AlertManager alertManager = AlertManager.getInstance();
        logger.info("告警管理器已初始化");
        
        AlertIntegration alertIntegration = AlertIntegration.getInstance();
        logger.info("告警集成器已初始化");
        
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
        
        final AlertIntegration alertIntegration = AlertIntegration.getInstance();
        
        DataCollector dataCollector = DataCollector.getInstance();
        dataCollector.addListener(data -> {
            DataCache.getInstance().addData(data);
            DataStorageManager.getInstance().storeData(data);
            alertIntegration.checkSingleDataPoint(data);
        });
        dataCollector.start();
        
        AnalysisManager analysisManager = AnalysisManager.getInstance();
        analysisManager.addListener(result -> {
            alertIntegration.processAnalysisResult(result);
        });
        analysisManager.start();
        
        DeviceMonitor deviceMonitor = DeviceMonitor.getInstance();
        deviceMonitor.addListener(status -> {
            if (status.getCpuUsage() > 80.0) {
                alertIntegration.processHighCpuUsage(status.getCpuUsage(), 80.0);
            }
            if (status.getMemoryUsage() > 80.0) {
                alertIntegration.processHighMemoryUsage(status.getMemoryUsage(), 80.0);
            }
            if (status.getDiskUsage() > 85.0) {
                alertIntegration.processHighDiskUsage(status.getDiskUsage(), 85.0);
            }
        });
        deviceMonitor.start();
        
        BackupManager backupManager = BackupManager.getInstance();
        if (backupManager.isAutoBackupEnabled()) {
            backupManager.startAutoBackup();
        }
        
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
            
            BackupManager backupManager = BackupManager.getInstance();
            backupManager.stopAutoBackup();
            
            DataStorageManager storageManager = DataStorageManager.getInstance();
            storageManager.flushBuffer();
            storageManager.shutdown();
            
            SensorManager sensorManager = SensorManager.getInstance();
            sensorManager.closeAllSensors();
            
            if (scanner != null) {
                scanner.close();
            }
            
            logger.info("系统已关闭");
            
        } catch (Exception e) {
            logger.error("关闭系统时发生异常: {}", e.getMessage(), e);
        }
    }
    
    private static void showInteractiveMenu() {
        scanner = new Scanner(System.in);
        
        System.out.println("\n========================================");
        System.out.println("  EdgeSense 交互式菜单");
        System.out.println("========================================");
        System.out.println("1. 查看系统状态");
        System.out.println("2. 查看传感器数据");
        System.out.println("3. 执行数据分析");
        System.out.println("4. 导出数据");
        System.out.println("5. 数据可视化");
        System.out.println("6. 数据备份与恢复");
        System.out.println("7. 查看告警记录");
        System.out.println("8. 退出");
        System.out.println("========================================");
        System.out.print("请选择操作 (1-8): ");
        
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
                            showVisualization();
                            break;
                        case 6:
                            showBackupMenu();
                            break;
                        case 7:
                            showAlertRecords();
                            break;
                        case 8:
                            System.out.println("正在退出...");
                            shutdownSystem();
                            shutdownLatch.countDown();
                            return;
                        default:
                            System.out.println("无效的选择，请重新输入");
                    }
                    
                    System.out.print("\n请选择操作 (1-8): ");
                    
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
        
        BackupManager backupManager = BackupManager.getInstance();
        System.out.println("备份数量: " + backupManager.getAllBackupRecords().size());
        
        AlertManager alertManager = AlertManager.getInstance();
        List<AlertRecord> activeAlerts = alertManager.getActiveAlerts();
        System.out.println("活跃告警: " + activeAlerts.size());
        
        if (deviceMonitor.getLastStatus() != null) {
            System.out.println("\n设备资源使用:");
            System.out.println("  CPU使用率: " + String.format("%.1f", deviceMonitor.getLastStatus().getCpuUsage()) + "%");
            System.out.println("  内存使用率: " + String.format("%.1f", deviceMonitor.getLastStatus().getMemoryUsage()) + "%");
            System.out.println("  磁盘使用率: " + String.format("%.1f", deviceMonitor.getLastStatus().getDiskUsage()) + "%");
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
            System.out.println("传感器状态: " + (sensor.isAvailable() ? "正常" : "不可用"));
            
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
        VisualizationManager visualizationManager = VisualizationManager.getInstance();
        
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
            
            System.out.println(visualizationManager.generateAnalysisReport(result));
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
    
    private static void showVisualization() {
        System.out.println("\n========================================");
        System.out.println("  数据可视化");
        System.out.println("========================================");
        System.out.println("1. 查看所有传感器汇总");
        System.out.println("2. 查看单个传感器详细报告");
        System.out.println("========================================");
        System.out.print("请选择 (1-2): ");
        
        int choice = 0;
        try {
            choice = scanner.nextInt();
        } catch (Exception e) {
            System.out.println("输入错误");
            scanner.nextLine();
            return;
        }
        
        VisualizationManager visualizationManager = VisualizationManager.getInstance();
        SensorManager sensorManager = SensorManager.getInstance();
        
        switch (choice) {
            case 1:
                System.out.println(visualizationManager.generateAllSensorsSummary());
                break;
                
            case 2:
                List<Sensor> sensors = sensorManager.getAllSensors();
                System.out.println("\n可用传感器:");
                for (int i = 0; i < sensors.size(); i++) {
                    System.out.println((i + 1) + ". " + sensors.get(i).getSensorName() + 
                            " (" + sensors.get(i).getSensorId() + ")");
                }
                System.out.print("请选择传感器 (1-" + sensors.size() + "): ");
                
                int sensorChoice = 0;
                try {
                    sensorChoice = scanner.nextInt();
                    if (sensorChoice >= 1 && sensorChoice <= sensors.size()) {
                        String sensorId = sensors.get(sensorChoice - 1).getSensorId();
                        System.out.println(visualizationManager.generateSensorReport(sensorId));
                    } else {
                        System.out.println("无效的选择");
                    }
                } catch (Exception e) {
                    System.out.println("输入错误");
                    scanner.nextLine();
                }
                break;
                
            default:
                System.out.println("无效的选择");
        }
        
        System.out.println("========================================");
    }
    
    private static void showBackupMenu() {
        System.out.println("\n========================================");
        System.out.println("  数据备份与恢复");
        System.out.println("========================================");
        System.out.println("1. 创建手动备份");
        System.out.println("2. 查看备份列表");
        System.out.println("3. 从备份恢复");
        System.out.println("4. 删除备份");
        System.out.println("========================================");
        System.out.print("请选择 (1-4): ");
        
        int choice = 0;
        try {
            choice = scanner.nextInt();
        } catch (Exception e) {
            System.out.println("输入错误");
            scanner.nextLine();
            return;
        }
        
        BackupManager backupManager = BackupManager.getInstance();
        AlertIntegration alertIntegration = AlertIntegration.getInstance();
        
        switch (choice) {
            case 1:
                System.out.print("请输入备份描述 (可选): ");
                scanner.nextLine();
                String description = scanner.nextLine().trim();
                if (description.isEmpty()) {
                    description = "手动备份 - " + java.time.LocalDateTime.now().toString();
                }
                
                BackupRecord record = backupManager.createBackup(description);
                if (record != null) {
                    System.out.println("\n备份创建成功!");
                    System.out.println("备份ID: " + record.getBackupId());
                    System.out.println("备份名称: " + record.getBackupName());
                    System.out.println("数据条数: " + record.getDataCount());
                    System.out.println("文件大小: " + record.getFormattedFileSize());
                    
                    alertIntegration.logBackupCompleted(
                            record.getBackupName(),
                            record.getDataCount(),
                            record.getFormattedFileSize()
                    );
                } else {
                    System.out.println("备份创建失败!");
                }
                break;
                
            case 2:
                List<BackupRecord> backups = backupManager.getAllBackupRecords();
                System.out.println("\n备份列表:");
                System.out.println("─────────────────────────────────────────────────────────────");
                System.out.printf("%-12s %-25s %-10s %-10s\n", 
                        "备份ID", "备份名称", "数据条数", "大小");
                System.out.println("─────────────────────────────────────────────────────────────");
                
                for (BackupRecord br : backups) {
                    System.out.printf("%-12s %-25s %-10d %-10s\n",
                            br.getBackupId(),
                            br.getBackupName(),
                            br.getDataCount(),
                            br.getFormattedFileSize());
                }
                System.out.println("─────────────────────────────────────────────────────────────");
                System.out.println("共 " + backups.size() + " 个备份");
                break;
                
            case 3:
                backups = backupManager.getAllBackupRecords();
                if (backups.isEmpty()) {
                    System.out.println("没有可用的备份");
                    break;
                }
                
                System.out.println("\n可用备份:");
                for (int i = 0; i < backups.size(); i++) {
                    System.out.println((i + 1) + ". " + backups.get(i).getBackupName() + 
                            " (" + backups.get(i).getDataCount() + " 条数据)");
                }
                System.out.print("请选择要恢复的备份 (1-" + backups.size() + "): ");
                
                int restoreChoice = 0;
                try {
                    restoreChoice = scanner.nextInt();
                    if (restoreChoice >= 1 && restoreChoice <= backups.size()) {
                        BackupRecord br = backups.get(restoreChoice - 1);
                        System.out.print("确认要从备份 " + br.getBackupName() + " 恢复吗? (y/n): ");
                        scanner.nextLine();
                        String confirm = scanner.nextLine().trim().toLowerCase();
                        
                        if (confirm.equals("y") || confirm.equals("yes")) {
                            boolean success = backupManager.restoreBackup(br.getBackupId());
                            if (success) {
                                System.out.println("恢复成功!");
                                alertIntegration.logRestoreCompleted(br.getBackupId(), br.getDataCount());
                            } else {
                                System.out.println("恢复失败!");
                            }
                        } else {
                            System.out.println("已取消恢复操作");
                        }
                    } else {
                        System.out.println("无效的选择");
                    }
                } catch (Exception e) {
                    System.out.println("输入错误");
                    scanner.nextLine();
                }
                break;
                
            case 4:
                backups = backupManager.getAllBackupRecords();
                if (backups.isEmpty()) {
                    System.out.println("没有可用的备份");
                    break;
                }
                
                System.out.println("\n可用备份:");
                for (int i = 0; i < backups.size(); i++) {
                    System.out.println((i + 1) + ". " + backups.get(i).getBackupName() + 
                            " (" + backups.get(i).getDataCount() + " 条数据)");
                }
                System.out.print("请选择要删除的备份 (1-" + backups.size() + "): ");
                
                int deleteChoice = 0;
                try {
                    deleteChoice = scanner.nextInt();
                    if (deleteChoice >= 1 && deleteChoice <= backups.size()) {
                        BackupRecord br = backups.get(deleteChoice - 1);
                        System.out.print("确认要删除备份 " + br.getBackupName() + " 吗? (y/n): ");
                        scanner.nextLine();
                        String confirm = scanner.nextLine().trim().toLowerCase();
                        
                        if (confirm.equals("y") || confirm.equals("yes")) {
                            boolean success = backupManager.deleteBackup(br.getBackupId());
                            if (success) {
                                System.out.println("删除成功!");
                            } else {
                                System.out.println("删除失败!");
                            }
                        } else {
                            System.out.println("已取消删除操作");
                        }
                    } else {
                        System.out.println("无效的选择");
                    }
                } catch (Exception e) {
                    System.out.println("输入错误");
                    scanner.nextLine();
                }
                break;
                
            default:
                System.out.println("无效的选择");
        }
        
        System.out.println("========================================");
    }
    
    private static void showAlertRecords() {
        System.out.println("\n========================================");
        System.out.println("  告警记录");
        System.out.println("========================================");
        System.out.println("1. 查看所有告警");
        System.out.println("2. 查看活跃告警");
        System.out.println("3. 查看告警统计");
        System.out.println("4. 确认告警");
        System.out.println("========================================");
        System.out.print("请选择 (1-4): ");
        
        int choice = 0;
        try {
            choice = scanner.nextInt();
        } catch (Exception e) {
            System.out.println("输入错误");
            scanner.nextLine();
            return;
        }
        
        AlertManager alertManager = AlertManager.getInstance();
        
        switch (choice) {
            case 1:
                List<AlertRecord> allAlerts = alertManager.getRecentAlerts(50);
                System.out.println("\n最近50条告警:");
                printAlertList(allAlerts);
                break;
                
            case 2:
                List<AlertRecord> activeAlerts = alertManager.getActiveAlerts();
                System.out.println("\n活跃告警 (未确认):");
                printAlertList(activeAlerts);
                break;
                
            case 3:
                AlertManager.AlertStatistics stats = alertManager.getStatistics();
                System.out.println("\n告警统计:");
                System.out.println("─────────────────────────────────────────────────────────────");
                System.out.println("总告警数: " + stats.getTotalAlerts());
                System.out.println("活跃告警: " + stats.getActiveAlerts());
                System.out.println("\n按级别统计:");
                for (AlertLevel level : AlertLevel.values()) {
                    Long count = stats.getCountByLevel().get(level);
                    if (count == null) count = 0L;
                    System.out.println("  " + level.getDescription() + ": " + count);
                }
                if (stats.getFirstAlertTime() != null) {
                    System.out.println("\n首次告警时间: " + stats.getFirstAlertTime());
                }
                if (stats.getLastAlertTime() != null) {
                    System.out.println("最近告警时间: " + stats.getLastAlertTime());
                }
                System.out.println("─────────────────────────────────────────────────────────────");
                break;
                
            case 4:
                activeAlerts = alertManager.getActiveAlerts();
                if (activeAlerts.isEmpty()) {
                    System.out.println("没有活跃告警");
                    break;
                }
                
                System.out.println("\n活跃告警:");
                for (int i = 0; i < activeAlerts.size(); i++) {
                    AlertRecord alert = activeAlerts.get(i);
                    System.out.println((i + 1) + ". [" + alert.getLevelName() + "] " + 
                            alert.getMessage() + " (" + alert.getFormattedTimestamp() + ")");
                }
                System.out.print("请选择要确认的告警 (1-" + activeAlerts.size() + ", 输入0确认所有): ");
                
                int ackChoice = 0;
                try {
                    ackChoice = scanner.nextInt();
                    if (ackChoice == 0) {
                        for (AlertRecord alert : activeAlerts) {
                            alertManager.acknowledgeAlert(alert.getAlertId(), "用户");
                        }
                        System.out.println("已确认所有活跃告警");
                    } else if (ackChoice >= 1 && ackChoice <= activeAlerts.size()) {
                        AlertRecord alert = activeAlerts.get(ackChoice - 1);
                        alertManager.acknowledgeAlert(alert.getAlertId(), "用户");
                        System.out.println("已确认告警: " + alert.getMessage());
                    } else {
                        System.out.println("无效的选择");
                    }
                } catch (Exception e) {
                    System.out.println("输入错误");
                    scanner.nextLine();
                }
                break;
                
            default:
                System.out.println("无效的选择");
        }
        
        System.out.println("========================================");
    }
    
    private static void printAlertList(List<AlertRecord> alerts) {
        if (alerts.isEmpty()) {
            System.out.println("没有告警记录");
            return;
        }
        
        System.out.println("─────────────────────────────────────────────────────────────");
        System.out.printf("%-20s %-8s %-10s %s\n", 
                "时间", "级别", "状态", "消息");
        System.out.println("─────────────────────────────────────────────────────────────");
        
        for (AlertRecord alert : alerts) {
            String status = alert.isAcknowledged() ? "已确认" : "活跃";
            System.out.printf("%-20s %-8s %-10s %s\n",
                    alert.getFormattedTimestamp(),
                    alert.getLevelName(),
                    status,
                    alert.getMessage() != null ? 
                            (alert.getMessage().length() > 40 ? 
                                    alert.getMessage().substring(0, 40) + "..." : 
                                    alert.getMessage()) : "");
        }
        System.out.println("─────────────────────────────────────────────────────────────");
        System.out.println("共 " + alerts.size() + " 条记录");
    }
}