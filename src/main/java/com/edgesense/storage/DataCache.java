package com.edgesense.storage;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;
import java.util.stream.Collectors;

/**
 * 数据缓存管理器
 * 负责在内存中缓存传感器数据，提供快速访问
 */
public class DataCache {
    
    private static final Logger logger = LoggerFactory.getLogger(DataCache.class);
    
    private static DataCache instance;
    private ConcurrentHashMap<String, List<SensorData>> sensorDataCache;
    private int maxCacheSizePerSensor;
    private AtomicLong totalCacheSize;
    private LocalDateTime lastAccessTime;
    
    private DataCache() {
        ConfigManager config = ConfigManager.getInstance();
        this.maxCacheSizePerSensor = config.getIntProperty("collection.buffer.size", 1000);
        this.sensorDataCache = new ConcurrentHashMap<>();
        this.totalCacheSize = new AtomicLong(0);
        this.lastAccessTime = LocalDateTime.now();
    }
    
    public static synchronized DataCache getInstance() {
        if (instance == null) {
            instance = new DataCache();
        }
        return instance;
    }
    
    public void addData(SensorData data) {
        if (data == null) {
            return;
        }
        
        String sensorId = data.getSensorId();
        
        sensorDataCache.compute(sensorId, (id, existingList) -> {
            if (existingList == null) {
                existingList = Collections.synchronizedList(new ArrayList<>());
            }
            
            synchronized (existingList) {
                existingList.add(data);
                
                while (existingList.size() > maxCacheSizePerSensor) {
                    existingList.remove(0);
                }
            }
            
            return existingList;
        });
        
        totalCacheSize.incrementAndGet();
        lastAccessTime = LocalDateTime.now();
        logger.debug("数据已添加到缓存: {}", data);
    }
    
    public List<SensorData> getDataBySensor(String sensorId) {
        List<SensorData> dataList = sensorDataCache.get(sensorId);
        
        if (dataList == null) {
            return new ArrayList<>();
        }
        
        lastAccessTime = LocalDateTime.now();
        synchronized (dataList) {
            return new ArrayList<>(dataList);
        }
    }
    
    public List<SensorData> getDataBySensorInRange(String sensorId, LocalDateTime startTime, LocalDateTime endTime) {
        List<SensorData> dataList = sensorDataCache.get(sensorId);
        
        if (dataList == null) {
            return new ArrayList<>();
        }
        
        lastAccessTime = LocalDateTime.now();
        synchronized (dataList) {
            return dataList.stream()
                    .filter(data -> {
                        LocalDateTime timestamp = data.getTimestamp();
                        return (timestamp.isEqual(startTime) || timestamp.isAfter(startTime))
                                && (timestamp.isEqual(endTime) || timestamp.isBefore(endTime));
                    })
                    .collect(Collectors.toList());
        }
    }
    
    public List<SensorData> getAllData() {
        List<SensorData> allData = new ArrayList<>();
        
        for (List<SensorData> dataList : sensorDataCache.values()) {
            synchronized (dataList) {
                allData.addAll(dataList);
            }
        }
        
        lastAccessTime = LocalDateTime.now();
        return allData;
    }
    
    public long getTotalCacheSize() {
        return totalCacheSize.get();
    }
    
    public int getSensorCount() {
        return sensorDataCache.size();
    }
    
    public void clearCache() {
        logger.info("正在清空数据缓存...");
        sensorDataCache.clear();
        totalCacheSize.set(0);
        logger.info("数据缓存已清空");
    }
    
    public void clearSensorCache(String sensorId) {
        if (sensorDataCache.containsKey(sensorId)) {
            List<SensorData> removed = sensorDataCache.remove(sensorId);
            totalCacheSize.addAndGet(-removed.size());
            logger.info("已清空传感器 {} 的数据缓存", sensorId);
        }
    }
    
    public int getMaxCacheSizePerSensor() {
        return maxCacheSizePerSensor;
    }
    
    public void setMaxCacheSizePerSensor(int maxCacheSizePerSensor) {
        this.maxCacheSizePerSensor = maxCacheSizePerSensor;
        logger.info("每传感器最大缓存大小已更新为: {}", maxCacheSizePerSensor);
    }
    
    public LocalDateTime getLastAccessTime() {
        return lastAccessTime;
    }
    
    public SensorData getLatestDataBySensor(String sensorId) {
        List<SensorData> dataList = sensorDataCache.get(sensorId);
        
        if (dataList == null || dataList.isEmpty()) {
            return null;
        }
        
        synchronized (dataList) {
            return dataList.get(dataList.size() - 1);
        }
    }
}