package com.canchatv.nativeapp;

import android.graphics.Bitmap;
import android.graphics.Color;

import androidx.annotation.NonNull;

import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPool;
import com.bumptech.glide.load.resource.bitmap.BitmapTransformation;

import java.nio.charset.Charset;
import java.security.MessageDigest;

// Quita el fondo cuadrado del escudo: lo que rodea la imagen se vuelve transparente.
public class CrestTransform extends BitmapTransformation {

    private static final String ID = "com.canchatv.nativeapp.crest";
    private static final byte[] KEY = ID.getBytes(Charset.forName("UTF-8"));

    @Override
    protected Bitmap transform(@NonNull BitmapPool pool, @NonNull Bitmap source, int outWidth, int outHeight) {
        int width = source.getWidth();
        int height = source.getHeight();
        if (width < 8 || height < 8) {
            return source;
        }

        Bitmap copy = source.copy(Bitmap.Config.ARGB_8888, true);
        if (copy == null) {
            return source;
        }

        int[] pixels = new int[width * height];
        copy.getPixels(pixels, 0, width, 0, 0, width, height);

        int background = corner(pixels, width, height);
        boolean[] seen = new boolean[width * height];
        int[] queue = new int[width * height];
        int head = 0;
        int tail = 0;

        for (int x = 0; x < width; x++) {
            tail = push(pixels, seen, queue, tail, width, height, x, 0, background);
            tail = push(pixels, seen, queue, tail, width, height, x, height - 1, background);
        }
        for (int y = 0; y < height; y++) {
            tail = push(pixels, seen, queue, tail, width, height, 0, y, background);
            tail = push(pixels, seen, queue, tail, width, height, width - 1, y, background);
        }

        int removed = 0;
        while (head < tail) {
            int index = queue[head++];
            pixels[index] = 0;
            removed++;
            int x = index % width;
            int y = index / width;
            if (x > 0) {
                tail = push(pixels, seen, queue, tail, width, height, x - 1, y, background);
            }
            if (x < width - 1) {
                tail = push(pixels, seen, queue, tail, width, height, x + 1, y, background);
            }
            if (y > 0) {
                tail = push(pixels, seen, queue, tail, width, height, x, y - 1, background);
            }
            if (y < height - 1) {
                tail = push(pixels, seen, queue, tail, width, height, x, y + 1, background);
            }
        }

        // Si casi todo era del mismo color, el escudo es blanco: se deja tal cual.
        if (removed > width * height * 0.85) {
            return source;
        }

        copy.setPixels(pixels, 0, width, 0, 0, width, height);
        return copy;
    }

    private static int push(int[] pixels, boolean[] seen, int[] queue, int tail,
                            int width, int height, int x, int y, int background) {
        int index = y * width + x;
        if (seen[index]) {
            return tail;
        }
        seen[index] = true;
        if (!isBackground(pixels[index], background)) {
            return tail;
        }
        queue[tail] = index;
        return tail + 1;
    }

    private static boolean isBackground(int color, int background) {
        if (Color.alpha(color) == 0) {
            return true;
        }
        int red = Color.red(color);
        int green = Color.green(color);
        int blue = Color.blue(color);
        if (red > 238 && green > 238 && blue > 238) {
            return true;
        }
        int distance = Math.abs(red - Color.red(background))
                + Math.abs(green - Color.green(background))
                + Math.abs(blue - Color.blue(background));
        return distance < 40;
    }

    private static int corner(int[] pixels, int width, int height) {
        int left = pixels[0];
        int right = pixels[width - 1];
        int bottomLeft = pixels[(height - 1) * width];
        int bottomRight = pixels[height * width - 1];
        int red = (Color.red(left) + Color.red(right) + Color.red(bottomLeft) + Color.red(bottomRight)) / 4;
        int green = (Color.green(left) + Color.green(right) + Color.green(bottomLeft) + Color.green(bottomRight)) / 4;
        int blue = (Color.blue(left) + Color.blue(right) + Color.blue(bottomLeft) + Color.blue(bottomRight)) / 4;
        return Color.rgb(red, green, blue);
    }

    @Override
    public void updateDiskCacheKey(@NonNull MessageDigest messageDigest) {
        messageDigest.update(KEY);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof CrestTransform;
    }

    @Override
    public int hashCode() {
        return ID.hashCode();
    }
}
