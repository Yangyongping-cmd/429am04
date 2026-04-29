package com.edgesense;

import com.edgesense.analysis.StatisticsAnalyzer;
import com.edgesense.analysis.TrendAnalyzer;
import com.edgesense.config.ConfigManager;
import com.edgesense.model.AnalysisResult;
import com.edgesense.model.SensorData;
import com.edgesense.sensor.Sensor;
import com.edgesense.sensor.SensorManager;
import com.edgesense.sensor.impl.TemperatureSensor;
import com.edgesense.storage.DataCache;
import org.junit.Before;
import org.junit.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.Assert.*;

/**
 * EdgeSense 单元测试
 */
public class EdgeSenseTest {
    
    @Before
    public void setUp() {
        ConfigManager config = ConfigManager.getInstance();
        assertNotNull(config);
    }
    
    @Test
    public void testConfigManager() {
        ConfigManager config = ConfigManager.getInstance();
        
        String deviceId = config.getProperty("device.id");
        assertNotNull(deviceId);
        assertEquals("EdgeSense-001", deviceId);
        
        long interval = config.getLongProperty("collection.interval", 1000);
        assertEquals(1000, interval);
    }
    
    @Test
    public void testSensorRegistration() {
        SensorManager sensorManager = SensorManager.getInstance();
        
        Sensor tempSensor = new TemperatureSensor("TEST-TEMP-001", "测试温度传感器");
        sensorManager.registerSensor(tempSensor);
        
        assertEquals(1, sensorManager.getSensorCount());
        
        Sensor retrievedSensor = sensorManager.getSensor("TEST-TEMP-001");
        assertNotNull(retrievedSensor);
        assertEquals("TEST-TEMP-001", retrievedSensor.getSensorId());
        
        sensorManager.unregisterSensor("TEST-TEMP-001");
        assertEquals(0, sensorManager.getSensorCount());
    }
    
    @Test
    public void testSensorInitialization() {
        Sensor tempSensor = new TemperatureSensor("TEST-TEMP-002", "测试温度传感器2");
        
        assertFalse(tempSensor.isAvailable());
        
        boolean initialized = tempSensor.initialize();
        assertTrue(initialized);
        assertTrue(tempSensor.isAvailable());
        assertEquals("正常", tempSensor.getStatus());
        
        tempSensor.close();
        assertFalse(tempSensor.isAvailable());
    }
    
    @Test
    public void testSensorDataReading() {
        Sensor tempSensor = new TemperatureSensor("TEST-TEMP-003", "测试温度传感器3");
        tempSensor.initialize();
        
        SensorData data = tempSensor.read();
        assertNotNull(data);
        assertNotNull(data.getTimestamp());
        assertEquals("TEST-TEMP-003", data.getSensorId());
        assertEquals("TEMPERATURE", data.getSensorType());
        assertEquals("°C", data.getUnit());
        assertTrue(data.getValue() >= 23.0 && data.getValue() <= 27.0);
        
        tempSensor.close();
    }
    
    @Test
    public void testDataCache() {
        DataCache dataCache = DataCache.getInstance();
        dataCache.clearCache();
        
        SensorData data1 = new SensorData("TEST-CACHE-001", "TEMPERATURE", 25.5, "°C");
        SensorData data2 = new SensorData("TEST-CACHE-001", "TEMPERATURE", 26.2, "°C");
        SensorData data3 = new SensorData("TEST-CACHE-002", "HUMIDITY", 65.0, "%");
        
        dataCache.addData(data1);
        dataCache.addData(data2);
        dataCache.addData(data3);
        
        assertEquals(3, dataCache.getTotalCacheSize());
        
        List<SensorData> sensor1Data = dataCache.getDataBySensor("TEST-CACHE-001");
        assertEquals(2, sensor1Data.size());
        
        List<SensorData> sensor2Data = dataCache.getDataBySensor("TEST-CACHE-002");
        assertEquals(1, sensor2Data.size());
        
        SensorData latestData = dataCache.getLatestDataBySensor("TEST-CACHE-001");
        assertNotNull(latestData);
        assertEquals(26.2, latestData.getValue(), 0.01);
    }
    
    @Test
    public void testStatisticsAnalysis() {
        List<SensorData> dataList = new ArrayList<>();
        
        for (int i = 0; i < 10; i++) {
            SensorData data = new SensorData();
            data.setValue(i + 1);
            dataList.add(data);
        }
        
        StatisticsAnalyzer.StatisticsResult result = StatisticsAnalyzer.analyze(dataList);
        
        assertNotNull(result);
        assertEquals(10, result.getCount());
        assertEquals(1.0, result.getMin(), 0.01);
        assertEquals(10.0, result.getMax(), 0.01);
        assertEquals(5.5, result.getMean(), 0.01);
        assertEquals(9.0, result.getRange(), 0.01);
    }
    
    @Test
    public void testTrendAnalysis() {
        List<SensorData> dataList = new ArrayList<>();
        
        for (int i = 0; i < 20; i++) {
            SensorData data = new SensorData();
            data.setValue(i * 2.0 + 10.0);
            dataList.add(data);
        }
        
        TrendAnalyzer.TrendResult result = TrendAnalyzer.analyzeTrend(dataList);
        
        assertNotNull(result);
        assertEquals(AnalysisResult.Trend.INCREASING, result.getTrend());
        assertTrue(result.getSlope() > 0);
        assertTrue(result.getRSquared() > 0.9);
    }
    
    @Test
    public void testMovingAverage() {
        List<SensorData> dataList = new ArrayList<>();
        
        for (int i = 0; i < 10; i++) {
            SensorData data = new SensorData();
            data.setValue(i + 1.0);
            dataList.add(data);
        }
        
        TrendAnalyzer.MovingAverageResult result = TrendAnalyzer.calculateMovingAverage(dataList, 3);
        
        assertNotNull(result);
        assertEquals(3, result.getWindowSize());
        assertEquals(8, result.getMovingAverages().size());
        assertEquals(9.0, result.getLatestAverage(), 0.01);
    }
}