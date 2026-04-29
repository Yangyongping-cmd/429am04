package com.edgesense.sensor.impl;

import com.edgesense.model.SensorData;
import com.edgesense.sensor.AbstractSensor;

import java.util.Random;

/**
 * 温度传感器实现
 * 模拟环境温度传感器
 */
public class TemperatureSensor extends AbstractSensor {
    
    private static final String SENSOR_TYPE = "TEMPERATURE";
    private static final String UNIT = "°C";
    
    private double baseTemperature;
    private double variance;
    private Random random;
    
    public TemperatureSensor(String sensorId, String sensorName) {
        this(sensorId, sensorName, 25.0, 2.0);
    }
    
    public TemperatureSensor(String sensorId, String sensorName, double baseTemperature, double variance) {
        super(sensorId, SENSOR_TYPE, sensorName, UNIT);
        this.baseTemperature = baseTemperature;
        this.variance = variance;
        this.random = new Random(System.currentTimeMillis());
    }
    
    @Override
    protected boolean doInitialize() {
        try {
            Thread.sleep(100);
            logger.info("温度传感器硬件初始化完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("温度传感器初始化被中断");
            return false;
        }
    }
    
    @Override
    protected boolean doCalibrate() {
        try {
            Thread.sleep(500);
            logger.info("温度传感器校准完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("温度传感器校准被中断");
            return false;
        }
    }
    
    @Override
    protected SensorData doRead() {
        double temperature = baseTemperature + (random.nextDouble() - 0.5) * 2 * variance;
        temperature = Math.round(temperature * 100.0) / 100.0;
        
        SensorData data = new SensorData();
        data.setValue(temperature);
        data.setUnit(UNIT);
        
        return data;
    }
    
    @Override
    protected void doClose() {
        logger.info("温度传感器硬件资源已释放");
    }
    
    public double getBaseTemperature() {
        return baseTemperature;
    }
    
    public void setBaseTemperature(double baseTemperature) {
        this.baseTemperature = baseTemperature;
    }
    
    public double getVariance() {
        return variance;
    }
    
    public void setVariance(double variance) {
        this.variance = variance;
    }
}