package com.edgesense.sensor;

import com.edgesense.model.SensorData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.concurrent.atomic.AtomicBoolean;

/**
 * 抽象传感器基类
 * 实现传感器的通用功能
 */
public abstract class AbstractSensor implements Sensor {
    
    protected static final Logger logger = LoggerFactory.getLogger(AbstractSensor.class);
    
    protected String sensorId;
    protected String sensorType;
    protected String sensorName;
    protected String unit;
    protected AtomicBoolean available;
    protected String status;
    protected AtomicBoolean initialized;
    
    public AbstractSensor(String sensorId, String sensorType, String sensorName, String unit) {
        this.sensorId = sensorId;
        this.sensorType = sensorType;
        this.sensorName = sensorName;
        this.unit = unit;
        this.available = new AtomicBoolean(false);
        this.status = "未初始化";
        this.initialized = new AtomicBoolean(false);
    }
    
    @Override
    public String getSensorId() {
        return sensorId;
    }
    
    @Override
    public String getSensorType() {
        return sensorType;
    }
    
    @Override
    public String getSensorName() {
        return sensorName;
    }
    
    @Override
    public String getUnit() {
        return unit;
    }
    
    @Override
    public boolean initialize() {
        try {
            logger.info("正在初始化传感器: {} ({})", sensorName, sensorId);
            boolean success = doInitialize();
            
            if (success) {
                available.set(true);
                status = "正常";
                initialized.set(true);
                logger.info("传感器初始化成功: {} ({})", sensorName, sensorId);
            } else {
                status = "初始化失败";
                logger.warn("传感器初始化失败: {} ({})", sensorName, sensorId);
            }
            
            return success;
            
        } catch (Exception e) {
            logger.error("传感器初始化异常: {} ({}) - {}", sensorName, sensorId, e.getMessage());
            status = "初始化异常";
            return false;
        }
    }
    
    @Override
    public boolean calibrate() {
        if (!initialized.get()) {
            logger.warn("传感器未初始化，无法校准: {} ({})", sensorName, sensorId);
            return false;
        }
        
        try {
            logger.info("正在校准传感器: {} ({})", sensorName, sensorId);
            boolean success = doCalibrate();
            
            if (success) {
                logger.info("传感器校准成功: {} ({})", sensorName, sensorId);
            } else {
                logger.warn("传感器校准失败: {} ({})", sensorName, sensorId);
            }
            
            return success;
            
        } catch (Exception e) {
            logger.error("传感器校准异常: {} ({}) - {}", sensorName, sensorId, e.getMessage());
            return false;
        }
    }
    
    @Override
    public boolean isAvailable() {
        return available.get() && initialized.get();
    }
    
    @Override
    public String getStatus() {
        return status;
    }
    
    @Override
    public void close() {
        logger.info("正在关闭传感器: {} ({})", sensorName, sensorId);
        try {
            doClose();
            available.set(false);
            initialized.set(false);
            status = "已关闭";
            logger.info("传感器已关闭: {} ({})", sensorName, sensorId);
        } catch (Exception e) {
            logger.error("关闭传感器异常: {} ({}) - {}", sensorName, sensorId, e.getMessage());
        }
    }
    
    @Override
    public SensorData read() {
        if (!isAvailable()) {
            logger.warn("传感器不可用，无法读取数据: {} ({})", sensorName, sensorId);
            return null;
        }
        
        try {
            SensorData data = doRead();
            if (data != null) {
                data.setSensorId(sensorId);
                data.setSensorType(sensorType);
                data.setQuality("正常");
            }
            return data;
            
        } catch (Exception e) {
            logger.error("读取传感器数据异常: {} ({}) - {}", sensorName, sensorId, e.getMessage());
            status = "读取异常";
            return null;
        }
    }
    
    /**
     * 执行传感器初始化
     * @return 是否初始化成功
     */
    protected abstract boolean doInitialize();
    
    /**
     * 执行传感器校准
     * @return 是否校准成功
     */
    protected abstract boolean doCalibrate();
    
    /**
     * 执行传感器数据读取
     * @return 传感器数据
     */
    protected abstract SensorData doRead();
    
    /**
     * 执行传感器关闭
     */
    protected abstract void doClose();
}