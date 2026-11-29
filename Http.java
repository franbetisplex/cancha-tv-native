package com.canchatv.nativeapp;

import java.io.InputStream;

import okhttp3.MediaType;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;

public class Http {

    private static final MediaType JSON = MediaType.parse("application/json; charset=utf-8");

    public static String get(String address) throws Exception {
        return text(builder(address).get().build());
    }

    public static String postJson(String address, String body) throws Exception {
        RequestBody payload = RequestBody.create(JSON, body == null ? "{}" : body);
        return text(builder(address).post(payload).build());
    }

    // Para descargas largas (la guia de programacion).
    public static InputStream stream(String address) throws Exception {
        Response response = Net.longClient().newCall(builder(address).get().build()).execute();
        if (!response.isSuccessful()) {
            response.close();
            throw new Exception("HTTP " + response.code());
        }
        return response.body().byteStream();
    }

    private static Request.Builder builder(String address) {
        return new Request.Builder()
                .url(address)
                .header("User-Agent", Config.USER_AGENT);
    }

    private static String text(Request request) throws Exception {
        Response response = Net.client().newCall(request).execute();
        try {
            if (!response.isSuccessful()) {
                throw new Exception("HTTP " + response.code());
            }
            return response.body().string();
        } finally {
            response.close();
        }
    }
}
