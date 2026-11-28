package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.media3.common.MediaItem;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.datasource.DefaultHttpDataSource;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.media3.exoplayer.hls.HlsMediaSource;
import androidx.media3.exoplayer.source.MediaSource;
import androidx.media3.exoplayer.source.ProgressiveMediaSource;
import androidx.media3.ui.PlayerView;

public class PlayerActivity extends Activity implements Player.Listener {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private ExoPlayer player;
    private PlayerView view;
    private TextView title;
    private TextView error;
    private MediaSource source;

    private final Handler main = new Handler(Looper.getMainLooper());

    private final Runnable hideTitle = new Runnable() {
        @Override
        public void run() {
            title.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);

        String name = getIntent().getStringExtra(EXTRA_NAME);
        String address = getIntent().getStringExtra(EXTRA_URL);

        title = findViewById(R.id.player_title);
        title.setText(name == null ? "" : name);
        error = findViewById(R.id.player_error);

        view = findViewById(R.id.player_view);
        player = new ExoPlayer.Builder(this).build();
        player.addListener(this);
        view.setPlayer(player);
        view.requestFocus();

        if (address == null || address.isEmpty()) {
            showError();
            return;
        }

        DefaultHttpDataSource.Factory http = new DefaultHttpDataSource.Factory()
                .setUserAgent(Config.USER_AGENT)
                .setAllowCrossProtocolRedirects(true);

        if (address.contains(".m3u8")) {
            source = new HlsMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(address));
        } else {
            source = new ProgressiveMediaSource.Factory(http).createMediaSource(MediaItem.fromUri(address));
        }

        start();
        hideTitleSoon();
    }

    private void start() {
        if (player == null || source == null) {
            return;
        }
        error.setVisibility(View.GONE);
        view.requestFocus();
        player.setMediaSource(source);
        player.setPlayWhenReady(true);
        player.prepare();
    }

    private void showError() {
        error.setVisibility(View.VISIBLE);
        error.requestFocus();
    }

    private void hideTitleSoon() {
        main.removeCallbacks(hideTitle);
        main.postDelayed(hideTitle, 8000);
    }

    // Mando: OK reintenta cuando falla la senal y PLAY/PAUSA pausa la emision.
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (error.getVisibility() == View.VISIBLE
                && (keyCode == KeyEvent.KEYCODE_DPAD_CENTER
                || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)) {
            start();
            return true;
        }
        if (keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE) {
            togglePlay();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    private void togglePlay() {
        if (player == null) {
            return;
        }
        if (player.isPlaying()) {
            player.pause();
        } else {
            player.play();
        }
    }

    @Override
    public void onPlayerError(@NonNull PlaybackException failure) {
        showError();
    }

    @Override
    protected void onStop() {
        super.onStop();
        main.removeCallbacks(hideTitle);
        if (view != null) {
            view.setPlayer(null);
        }
        if (player != null) {
            player.release();
            player = null;
        }
    }
}
