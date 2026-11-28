package com.canchatv.nativeapp;

import java.util.concurrent.TimeUnit;

import okhttp3.OkHttpClient;

// Cliente de red de la app: todas las peticiones salen resueltas por 1.1.1.1.
public class Net {

    private static final OkHttpClient CLIENT = new OkHttpClient.Builder()
            .dns(new CloudflareDns())
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .followRedirects(true)
            .build();

    public static OkHttpClient client() {
        return CLIENT;
    }

    public static OkHttpClient longClient() {
        return CLIENT.newBuilder()
                .readTimeout(90, TimeUnit.SECONDS)
                .build();
    }
}
