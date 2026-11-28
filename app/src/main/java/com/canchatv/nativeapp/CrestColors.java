package com.canchatv.nativeapp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;

import androidx.palette.graphics.Palette;

import com.bumptech.glide.Glide;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

// Color del equipo: el que trae la web o, si no lo trae, el que manda el escudo.
public class CrestColors {

    public interface Callback {
        void onColor(int color);
    }

    private static final Map<String, Integer> CACHE = new HashMap<>();
    private static final ExecutorService WORKER = Executors.newFixedThreadPool(2);
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    public static void resolve(Context context, String logo, String hex, Callback callback) {
        Integer given = parse(hex);
        if (given != null) {
            callback.onColor(given);
            return;
        }
        if (logo == null || logo.isEmpty()) {
            return;
        }

        Integer cached = CACHE.get(logo);
        if (cached != null) {
            callback.onColor(cached);
            return;
        }

        final Context app = context.getApplicationContext();
        final String address = logo;

        WORKER.execute(new Runnable() {
            @Override
            public void run() {
                int color = 0;
                try {
                    Bitmap bitmap = Glide.with(app).asBitmap().load(address).override(96, 96).submit().get();
                    Palette palette = Palette.from(bitmap).generate();
                    color = palette.getVibrantColor(palette.getDominantColor(0));
                } catch (Exception ignored) {
                    color = 0;
                }
                if (color == 0) {
                    return;
                }

                final int found = color;
                synchronized (CACHE) {
                    CACHE.put(address, found);
                }
                MAIN.post(new Runnable() {
                    @Override
                    public void run() {
                        callback.onColor(found);
                    }
                });
            }
        });
    }

    private static Integer parse(String hex) {
        if (hex == null || hex.isEmpty()) {
            return null;
        }
        try {
            return Color.parseColor(hex);
        } catch (Exception error) {
            return null;
        }
    }
}
