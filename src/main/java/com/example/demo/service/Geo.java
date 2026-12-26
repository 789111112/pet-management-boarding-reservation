package com.example.demo.service;

import java.util.Locale;

/**
 * 经纬度距离计算（Haversine 公式），单位为公里。
 */
public final class Geo {

    private static final double EARTH_RADIUS_KM = 6371.0;

    private Geo() {
    }

    public static double distanceKm(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        return EARTH_RADIUS_KM * 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
    }

    /** 展示用文本：1 公里内保留两位（0.85 km），更远保留一位（3.2 km）。 */
    public static String format(double km) {
        if (km < 1.0) {
            return String.format(Locale.ROOT, "%.2f km", km);
        }
        return String.format(Locale.ROOT, "%.1f km", km);
    }
}
