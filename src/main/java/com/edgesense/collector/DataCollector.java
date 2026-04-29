package com.edgesense.collector;

import com.edgesense.config.ConfigManager;
import com.edgesense.model.SensorData;
import com.edgesense.sensor.Sensor;
import com.edgesense.sensor.SensorManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 数据采集器
 * 负责定期从传感器采集数据
 */
public class DataCollector {
    
    private static final Logger logger = LoggerFactory.getLogger(DataCollector.class);
    
    private static DataCollector instance;
    private ScheduledExecutorService scheduler;
    private ScheduledFuture<?> collectionTask;
    private AtomicBoolean running;
    private long collectionInterval;
    private int bufferSize;
    private List<DataListener> listeners;
    private List<SensorData> dataBuffer;
    
    private DataCollector() {
        ConfigManager config = ConfigManager.getInstance();
        this.collectionInterval = config.getLongProperty("collection.interval", 1000);
        this.bufferSize = config.getIntProperty("collection.buffer.size", 1000);
        this.running = new AtomicBoolean(false);
        this.listeners = new ArrayList<>();
        this.dataBuffer = new ArrayList<>();
    }
    
    public static synchronized DataCollector getInstance() {
        if (instance == null) {
            instance = new DataCollector();
        }
        return instance;
    }
    
    public void start() {
        if (running.get()) {
            logger.warn("数据采集器已经在运行");
            return;
        }
        
        logger.info("正在启动数据采集器，采集间隔: {}ms", collectionInterval);
        
        scheduler = Executors.newSingleThreadScheduledExecutor();
        collectionTask = scheduler.scheduleAtFixedRate(
                this::collectData,
                0,
                collectionInterval,
                TimeUnit.MILLISECONDS
        );
        
        running.set(true);
        logger.info("数据采集器已启动");
    }
    
    public void stop() {
        if (!running.get()) {
            logger.warn("数据采集器未运行");
            return;
        }
        
        logger.info("正在停止数据采集器...");
        
        if (collectionTask != null) {
            collectionTask.cancel(false);
        }
        
        if (scheduler != null) {
            scheduler.shutdown();
            try {
                if (!scheduler.awaitTermination(5, TimeUnit.SECONDS)) {
                    scheduler.shutdownNow();
                }
            } catch (InterruptedException e) {
                scheduler.shutdownNow();
                Thread.currentThread().interrupt();
            }
        }
        
        running.set(false);
        logger.info("数据采集器已停止");
    }
    
    private void collectData() {
        try {
            List<Sensor> availableSensors = SensorManager.getInstance().getAvailableSensors();
            
            if (availableSensors.isEmpty()) {
                logger.debug("没有可用的传感器");
                return;
            }
            
            for (Sensor sensor : availableSensors) {
                SensorData data = sensor.read();
                
                if (data != null) {
                    addToBuffer(data);
                    notifyListeners(data);
                    logger.debug("采集到数据: {}", data);
                }
            }
            
        } catch (Exception e) {
            logger.error("数据采集过程中发生异常: {}", e.getMessage());
        }
    }
    
    private void addToBuffer(SensorData data) {
        synchronized (dataBuffer) {
            dataBuffer.add(data);
            
            if (dataBuffer.size() > bufferSize) {
                dataBuffer.remove(0);
                logger.debug("数据缓冲区已满，移除最早的数据");
            }
        }
    }
    
    public List<SensorData> getBufferedData() {
        synchronized (dataBuffer) {
            return new ArrayList<>(dataBuffer);
        }
    }
    
    public void clearBuffer() {
        synchronized (dataBuffer) {
            dataBuffer.clear();
            logger.info("数据缓冲区已清空");
        }
    }
    
    public void addListener(DataListener listener) {
        if (listener != null) {
            listeners.add(listener);
            logger.info("已添加数据监听器");
        }
    }
    
    public void removeListener(DataListener listener) {
        listeners.remove(listener);
        logger.info("已移除数据监听器");
    }
    
    private void notifyListeners(SensorData data) {
        for (DataListener listener : listeners) {
            try {
                listener.onDataCollected(data);
            } catch (Exception e) {
                logger.error("数据监听器通知异常: {}", e.getMessage());
            }
        }
    }
    
    public boolean isRunning() {
        return running.get();
    }
    
    public long getCollectionInterval() {
        return collectionInterval;
    }
    
    public void setCollectionInterval(long collectionInterval) {
        this.collectionInterval = collectionInterval;
        logger.info("采集间隔已更新为: {}ms", collectionInterval);
        
        if (running.get()) {
            logger.warn("数据采集器正在运行，新的间隔将在重启后生效");
        }
    }
    
    public int getBufferSize() {
        return bufferSize;
    }
    
    public void setBufferSize(int bufferSize) {
        this.bufferSize = bufferSize;
        logger.info("缓冲区大小已更新为: {}", bufferSize);
    }
    
    /**
     * 数据监听器接口
     */
    public interface DataListener {
        void onDataCollected(SensorData data);
    }
}