package com.canchatv.nativeapp;

import android.content.Context;
import android.content.pm.PackageManager;

public class Device {

    // Movil con pantalla tactil: la app se maneja con el dedo, sin mando.
    public static boolean isPhone(Context context) {
        if (context == null) {
            return false;
        }
        boolean touch = context.getPackageManager().hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN);
        int smallest = context.getResources().getConfiguration().smallestScreenWidthDp;
        return touch && smallest < 600;
    }
}
