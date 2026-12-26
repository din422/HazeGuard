package com.example.hazeguard.utils;

import android.graphics.Color;

public class HazeUtils {

    public static String getStatus(int api) {
        if (api <= 50) return "Good";
        else if (api <= 100) return "Moderate";
        else if (api <= 200) return "Unhealthy";
        else if (api <= 300) return "Very Unhealthy";
        else return "Hazardous";
    }

    public static String getRecommendation(int api) {
        if (api <= 50) return "Normal outdoor activities";
        else if (api <= 100) return "Reduce prolonged or strenuous outdoor activities if sensitive";
        else if (api <= 200) return "Reduce outdoor activities, especially for sensitive groups";
        else if (api <= 300) return "Avoid strenuous outdoor activities";
        else return "Minimise outdoor exposure and follow official health advisories";
    }

    public static int getColor(int api) {
        if (api <= 50) return Color.parseColor("#1E88E5");      // biru
        else if (api <= 100) return Color.parseColor("#43A047"); // hijau
        else if (api <= 200) return Color.parseColor("#FDD835"); // kuning
        else if (api <= 300) return Color.parseColor("#FB8C00"); // oren
        else return Color.parseColor("#E53935");                 // merah
    }
}