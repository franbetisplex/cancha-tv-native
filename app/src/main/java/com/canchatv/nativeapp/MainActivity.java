package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

public class MainActivity extends Activity {

    private RecyclerView grid;
    private TextView status;
    private ProgressBar loader;
    private final Handler main = new Handler(Looper.getMainLooper());

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        grid = findViewById(R.id.grid);
        status = findViewById(R.id.status);
        loader = findViewById(R.id.loader);

        grid.setLayoutManager(new GridLayoutManager(this, 4));
        grid.setHasFixedSize(true);
        loadChannels();
    }

    private void loadChannels() {
        if (Config.STREAMS_URL.isEmpty()) {
            loader.setVisibility(View.GONE);
            status.setText(getString(R.string.no_source));
            return;
        }

        status.setText(getString(R.string.loading_channels));

        new Thread(new Runnable() {
            @Override
            public void run() {
                List<Channel> channels = null;
                String failure = null;
                try {
                    channels = M3uParser.parse(Http.get(Config.STREAMS_URL));
                } catch (Exception error) {
                    failure = error.getMessage();
                }

                final List<Channel> result = channels;
                final String message = failure;

                main.post(new Runnable() {
                    @Override
                    public void run() {
                        loader.setVisibility(View.GONE);
                        if (result == null || result.isEmpty()) {
                            status.setText(message == null ? getString(R.string.no_channels) : getString(R.string.load_error, message));
                            return;
                        }
                        status.setText(getString(R.string.channel_count, result.size()));
                        grid.setAdapter(new ChannelAdapter(result));
                        grid.requestFocus();
                    }
                });
            }
        }).start();
    }
}
