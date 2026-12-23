package com.example.helpers;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

public final class PublicIpChecker {
    private PublicIpChecker() {}

    public static Map<String, String> fetchPublicIps() {
        Map<String, String> map = new HashMap<>();
        map.put("ipv4", fetch("https://api4.ipify.org", "Unavailable"));
        map.put("ipv6", fetch("https://api6.ipify.org", "IPv6 not assigned"));
        return map;
    }

    private static String fetch(String endpoint, String fallback) {
        HttpURLConnection conn = null;
        try {
            conn = (HttpURLConnection) new URL(endpoint).openConnection();
            conn.setConnectTimeout(2200);
            conn.setReadTimeout(2200);
            if (conn.getResponseCode() == 200) {
                try (BufferedReader br = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line = br.readLine();
                    if (line != null && !line.trim().isEmpty()) return line.trim();
                }
            }
        } catch (Exception ignored) {
            return fallback;
        } finally {
            if (conn != null) conn.disconnect();
        }
        return fallback;
    }
}
