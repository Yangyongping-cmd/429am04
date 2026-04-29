package com.edgesense.sensor.impl;

import com.edgesense.model.SensorData;
import com.edgesense.sensor.AbstractSensor;

import java.util.Random;

/**
 * 压力传感器实现
 * 模拟大气压力传感器
 */
public class PressureSensor extends AbstractSensor {
    
    private static final String SENSOR_TYPE = "PRESSURE";
    private static final String UNIT = "kPa";
    
    private double basePressure;
    private double variance;
    private Random random;
    
    public PressureSensor(String sensorId, String sensorName) {
        this(sensorId, sensorName, 101.3, 1.0);
    }
    
    public PressureSensor(String sensorId, String sensorName, double basePressure, double variance) {
        super(sensorId, SENSOR_TYPE, sensorName, UNIT);
        this.basePressure = basePressure;
        this.variance = variance;
        this.random = new Random(System.currentTimeMillis());
    }
    
    @Override
    protected boolean doInitialize() {
        try {
            Thread.sleep(120);
            logger.info("压力传感器硬件初始化完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("压力传感器初始化被中断");
            return false;
        }
    }
    
    @Override
    protected boolean doCalibrate() {
        try {
            Thread.sleep(450);
            logger.info("压力传感器校准完成");
            return true;
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            logger.error("压力传感器校准被中断");
            return false;
        }
    }
    
    @Override
    protected SensorData doRead() {
        double pressure = basePressure + (random.nextDouble() - 0.5) * 2 * variance;
        pressure = Math.round(pressure * 100.0) / 100.0;
        
        SensorData data = new SensorData();
        data.setValue(pressure);
        data.setUnit(UNIT);
        
        return data;
    }
    
    @Override
    protected void doClose() {
        logger.info("压力传感器硬件资源已释放");
    }
    
    public double getBasePressure() {
        return basePressure;
    }
    
    public void setBasePressure(double basePressure) {
        this.basePressure = basePressure;
    }
    
    public double getVariance() {
        return variance;
    }
    
    public void setVariance(double variance) {
        this.variance = variance;
    }
}