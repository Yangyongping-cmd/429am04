package com.edgesense.sensor;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 传感器管理器
 * 负责管理所有注册的传感器
 */
public class SensorManager {
    
    private static final Logger logger = LoggerFactory.getLogger(SensorManager.class);
    
    private static SensorManager instance;
    private Map<String, Sensor> sensors;
    
    private SensorManager() {
        sensors = new ConcurrentHashMap<>();
    }
    
    public static synchronized SensorManager getInstance() {
        if (instance == null) {
            instance = new SensorManager();
        }
        return instance;
    }
    
    public void registerSensor(Sensor sensor) {
        if (sensor == null) {
            logger.warn("尝试注册空传感器");
            return;
        }
        
        String sensorId = sensor.getSensorId();
        if (sensors.containsKey(sensorId)) {
            logger.warn("传感器已存在，将被覆盖: {}", sensorId);
        }
        
        sensors.put(sensorId, sensor);
        logger.info("传感器已注册: {} ({})", sensor.getSensorName(), sensorId);
    }
    
    public void unregisterSensor(String sensorId) {
        if (sensors.containsKey(sensorId)) {
            Sensor sensor = sensors.remove(sensorId);
            sensor.close();
            logger.info("传感器已注销: {} ({})", sensor.getSensorName(), sensorId);
        } else {
            logger.warn("尝试注销不存在的传感器: {}", sensorId);
        }
    }
    
    public Sensor getSensor(String sensorId) {
        return sensors.get(sensorId);
    }
    
    public List<Sensor> getAllSensors() {
        return new ArrayList<>(sensors.values());
    }
    
    public List<Sensor> getAvailableSensors() {
        List<Sensor> availableSensors = new ArrayList<>();
        for (Sensor sensor : sensors.values()) {
            if (sensor.isAvailable()) {
                availableSensors.add(sensor);
            }
        }
        return availableSensors;
    }
    
    public void initializeAllSensors() {
        logger.info("正在初始化所有传感器...");
        for (Sensor sensor : sensors.values()) {
            if (!sensor.isAvailable()) {
                sensor.initialize();
            }
        }
        logger.info("所有传感器初始化完成，可用传感器: {}/{}", 
                getAvailableSensors().size(), sensors.size());
    }
    
    public void closeAllSensors() {
        logger.info("正在关闭所有传感器...");
        for (Sensor sensor : sensors.values()) {
            sensor.close();
        }
        logger.info("所有传感器已关闭");
    }
    
    public int getSensorCount() {
        return sensors.size();
    }
    
    public int getAvailableSensorCount() {
        return getAvailableSensors().size();
    }
    
    public void clearSensors() {
        closeAllSensors();
        sensors.clear();
        logger.info("所有传感器已清除");
    }
}