package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;

public class PlayerActivity extends Activity {
    public static final String EXTRA_NAME = "extra_name";
    public static final String EXTRA_URL = "extra_url";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
    }
}