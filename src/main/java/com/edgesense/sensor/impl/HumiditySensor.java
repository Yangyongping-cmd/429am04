package com.edgesense.sensor.impl;

import com.edgesense.model.SensorData;
import com.edgesense.sensor.AbstractSensor;

import java.util.Random;

/**
 * 湿度传感器实现
 * 模拟环境湿度传感器
 */
public class HumiditySensor extends AbstractSensor {
    
    private static final String SENSOR_TYPE = "HUMIDITY";
    private static final String UNIT = "%";
    
    private double baseHumidity;
    private double variance;
    private Random random;
    
    public HumiditySensor(String sensorId, String sensorName) {
        this(sensorId, sensorName, 60.0, 10.0);
    }
    
    public HumiditySensor(String sensorId, String sensorName, double baseHumidity, double variance) {
        super(sensorId, SENSOR_TYPE, sensorName, UNIT);
        this.baseHumidity = baseHumidity;
        this.variance = variance;
        this.random = new Random(System.currentTimeMillis());
    }
    
    @Override
    protected boolean doInitialize() {
        try {
            Thread.sleep(150);
            logger.info("湿度传感器硬件初始化完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("湿度传感器初始化被中断");
            return false;
        }
    }
    
    @Override
    protected boolean doCalibrate() {
        try {
            Thread.sleep(400);
            logger.info("湿度传感器校准完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("湿度传感器校准被中断");
            return false;
        }
    }
    
    @Override
    protected SensorData doRead() {
        double humidity = baseHumidity + (random.nextDouble() - 0.5) * 2 * variance;
        humidity = Math.max(0.0, Math.min(100.0, humidity));
        humidity = Math.round(humidity * 100.0) / 100.0;
        
        SensorData data = new SensorData();
        data.setValue(humidity);
        data.setUnit(UNIT);
        
        return data;
    }
    
    @Override
    protected void doClose() {
        logger.info("湿度传感器硬件资源已释放");
    }
    
    public double getBaseHumidity() {
        return baseHumidity;
    }
    
    public void setBaseHumidity(double baseHumidity) {
        this.baseHumidity = baseHumidity;
    }
    
    public double getVariance() {
        return variance;
    }
    
    public void setVariance(double variance) {
        this.variance = variance;
    }
}