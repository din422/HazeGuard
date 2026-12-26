package com.example.hazeguard.model;

public class HazeRecord {
    private String recordId, locationName, state, date, time;
    private int apiReading;
    private Double pm25, pm10, temperature, humidity, latitude, longitude;
    private String hazeStatus, recommendation, userId;

    public HazeRecord() { } // wajib untuk Firestore

    public String getRecordId() { return recordId; }
    public void setRecordId(String recordId) { this.recordId = recordId; }
    public String getLocationName() { return locationName; }
    public void setLocationName(String locationName) { this.locationName = locationName; }
    public String getState() { return state; }
    public void setState(String state) { this.state = state; }
    public String getDate() { return date; }
    public void setDate(String date) { this.date = date; }
    public String getTime() { return time; }
    public void setTime(String time) { this.time = time; }
    public int getApiReading() { return apiReading; }
    public void setApiReading(int apiReading) { this.apiReading = apiReading; }
    public Double getPm25() { return pm25; }
    public void setPm25(Double pm25) { this.pm25 = pm25; }
    public Double getPm10() { return pm10; }
    public void setPm10(Double pm10) { this.pm10 = pm10; }
    public Double getTemperature() { return temperature; }
    public void setTemperature(Double temperature) { this.temperature = temperature; }
    public Double getHumidity() { return humidity; }
    public void setHumidity(Double humidity) { this.humidity = humidity; }
    public Double getLatitude() { return latitude; }
    public void setLatitude(Double latitude) { this.latitude = latitude; }
    public Double getLongitude() { return longitude; }
    public void setLongitude(Double longitude) { this.longitude = longitude; }
    public String getHazeStatus() { return hazeStatus; }
    public void setHazeStatus(String hazeStatus) { this.hazeStatus = hazeStatus; }
    public String getRecommendation() { return recommendation; }
    public void setRecommendation(String recommendation) { this.recommendation = recommendation; }
    public String getUserId() { return userId; }
    public void setUserId(String userId) { this.userId = userId; }
}