package com.dnsguard.app;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.HashMap;
import java.util.Map;

/**
 * Safe IPv4 / IPv6 public IP lookup & DNS/WebRTC leak-check helper.
 */
public final class PublicIpChecker {

    private static final String IPV4_ENDPOINT = "https://api4.ipify.org";
    private static final String IPV6_ENDPOINT = "https://api6.ipify.org";

    private PublicIpChecker() {}

    public static Map<String, String> fetchPublicIps() {
        Map<String, String> out = new HashMap<>();
        out.put("ipv4", queryPlainIp(IPV4_ENDPOINT, "Unavailable"));
        out.put("ipv6", queryPlainIp(IPV6_ENDPOINT, "IPv6 not assigned"));
        return out;
    }

    private static String queryPlainIp(String endpoint, String fallback) {
        HttpURLConnection conn = null;
        try {
            URL url = new URL(endpoint);
            conn = (HttpURLConnection) url.openConnection();
            conn.setConnectTimeout(2500);
            conn.setReadTimeout(2500);
            conn.setRequestMethod("GET");
            if (conn.getResponseCode() == 200) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(conn.getInputStream()))) {
                    String line = reader.readLine();
                    if (line != null && !line.trim().isEmpty()) {
                        return line.trim();
                    }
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
