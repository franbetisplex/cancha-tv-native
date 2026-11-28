package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.media3.common.MediaItem;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private ExoPlayer player;
    private PlayerView view;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);

        String name = getIntent().getStringExtra(EXTRA_NAME);
        String address = getIntent().getStringExtra(EXTRA_URL);

        TextView title = findViewById(R.id.player_title);
        title.setText(name == null ? "" : name);

        view = findViewById(R.id.player_view);
        player = new ExoPlayer.Builder(this).build();
        view.setPlayer(player);

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(Config.USER_AGENT)
                .setAllowCrossProtocolRedirects(true);

        MediaSource source;
        if (address != null && address.contains(".m3u8")) {
            source = new HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(address));
        } else {
            source = new ProgressiveMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(address));
        }

        player.setMediaSource(source);
        player.setPlayWhenReady(true);
        player.prepare();
    }

    @Override
    protected void onStop() {
        super.onStop();
        if (view != null) {
            view.setPlayer(null);
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
