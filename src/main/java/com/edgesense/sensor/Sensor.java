package com.edgesense.sensor;

import com.edgesense.model.SensorData;

/**
 * 传感器接口
 * 定义所有传感器必须实现的方法
 */
public interface Sensor {
    
    /**
     * 获取传感器ID
     * @return 传感器ID
     */
    String getSensorId();
    
    /**
     * 获取传感器类型
     * @return 传感器类型
     */
    String getSensorType();
    
    /**
     * 获取传感器名称
     * @return 传感器名称
     */
    String getSensorName();
    
    /**
     * 获取测量单位
     * @return 测量单位
     */
    String getUnit();
    
    /**
     * 读取传感器数据
     * @return 传感器数据
     */
    SensorData read();
    
    /**
     * 初始化传感器
     * @return 是否初始化成功
     */
    boolean initialize();
    
    /**
     * 校准传感器
     * @return 是否校准成功
     */
    boolean calibrate();
    
    /**
     * 检查传感器是否可用
     * @return 是否可用
     */
    boolean isAvailable();
    
    /**
     * 获取传感器状态
     * @return 传感器状态
     */
    String getStatus();
    
    /**
     * 关闭传感器
     */
    void close();
}