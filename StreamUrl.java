package com.canchatv.nativeapp;

import android.util.Base64;

public class StreamUrl {

    // La lista pasa por un intermediario de la web. Se intenta primero la senal
    // directa (mas rapida, sin cortes) y se guarda el intermediario de respaldo.
    public static String[] split(String address) {
        if (address == null || !address.contains("streamShare")) {
            return new String[]{address == null ? "" : address, ""};
        }
        String direct = decode(parameter(address, "c"));
        if (direct.isEmpty() || !direct.startsWith("http")) {
            return new String[]{address, ""};
        }
        return new String[]{direct, address};
    }

    private static String parameter(String address, String key) {
        int start = address.indexOf("?" + key + "=");
        if (start == -1) {
            start = address.indexOf("&" + key + "=");
        }
        if (start == -1) {
            return "";
        }
        start += key.length() + 2;
        int end = address.indexOf('&', start);
        return end == -1 ? address.substring(start) : address.substring(start, end);
    }

    private static String decode(String value) {
        if (value == null || value.isEmpty()) {
            return "";
        }
        try {
            return new String(Base64.decode(value, Base64.URL_SAFE | Base64.NO_WRAP | Base64.NO_PADDING), "UTF-8");
        } catch (Exception error) {
            try {
                return new String(Base64.decode(value, Base64.DEFAULT), "UTF-8");
            } catch (Exception ignored) {
                return "";
            }
        }
    }
}
