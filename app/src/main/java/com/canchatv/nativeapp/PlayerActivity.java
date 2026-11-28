package com.canchatv.nativeapp;

import android.app.Activity;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;

import java.util.ArrayList;

public class PlayerActivity extends Activity implements MediaPlayer.EventListener {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private static final int STEP = 10000;

    private LibVLC libVLC;
    private MediaPlayer player;
    private TextView title;
    private TextView hint;
    private TextView message;

    private String address = "";
    private int volume = 100;
    private boolean playing = false;

    private final Handler main = new Handler(Looper.getMainLooper());

    private final Runnable hideOverlay = new Runnable() {
        @Override
        public void run() {
            title.setVisibility(View.GONE);
            hint.setVisibility(View.GONE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);

        String name = getIntent().getStringExtra(EXTRA_NAME);
        String url = getIntent().getStringExtra(EXTRA_URL);
        address = url == null ? "" : url;

        title = findViewById(R.id.player_title);
        title.setText(name == null ? "" : name);
        hint = findViewById(R.id.player_hint);
        message = findViewById(R.id.player_message);

        ArrayList<String> options = new ArrayList<>();
        options.add("--network-caching=1500");
        options.add("--live-caching=1500");
        options.add("--http-reconnect");
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--no-video-title-show");
        libVLC = new LibVLC(getApplicationContext(), options);

        player = new MediaPlayer(libVLC);
        player.setEventListener(this);
        player.setVolume(volume);

        VLCVideoLayout video = findViewById(R.id.player_video);
        player.attachViews(video, null, false, false);

        hideOverlaySoon();
        play();
    }

    private void play() {
        if (player == null || address.isEmpty()) {
            message.setText(R.string.player_error);
            message.setVisibility(View.VISIBLE);
            return;
        }

        playing = false;
        message.setText(R.string.player_loading);
        message.setVisibility(View.VISIBLE);

        Media media = new Media(libVLC, Uri.parse(address));
        media.setHWDecoderEnabled(true, true);
        media.addOption(":network-caching=1500");
        media.addOption(":http-reconnect");
        player.setMedia(media);
        media.release();
        player.play();
    }

    @Override
    public void onEvent(MediaPlayer.Event event) {
        switch (event.type) {
            case MediaPlayer.Event.Playing:
                playing = true;
                message.setVisibility(View.GONE);
                break;
            case MediaPlayer.Event.EncounteredError:
                playing = false;
                message.setText(R.string.player_error);
                message.setVisibility(View.VISIBLE);
                break;
            default:
                break;
        }
    }

    private void hideOverlaySoon() {
        main.removeCallbacks(hideOverlay);
        main.postDelayed(hideOverlay, 8000);
    }

    private void showOverlay() {
        title.setVisibility(View.VISIBLE);
        hint.setVisibility(View.VISIBLE);
        hideOverlaySoon();
    }

    private void seek(int delta) {
        if (player == null) {
            return;
        }
        long time = player.getTime();
        if (time >= 0) {
            player.setTime(Math.max(0, time + delta));
        }
    }

    // Mando: OK pausa (o reintenta si no hay imagen), izquierda/derecha 10 segundos, arriba/abajo volumen.
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (player == null) {
            return super.onKeyDown(keyCode, event);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (!playing) {
                    play();
                } else if (player.isPlaying()) {
                    player.pause();
                } else {
                    player.play();
                }
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                seek(-STEP);
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                seek(STEP);
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                volume = Math.min(200, volume + 10);
                player.setVolume(volume);
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                volume = Math.max(0, volume - 10);
                player.setVolume(volume);
                showOverlay();
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }

    @Override
    protected void onStop() {
        super.onStop();
        main.removeCallbacks(hideOverlay);
        if (player != null) {
            player.stop();
            player.detachViews();
            player.release();
            player = null;
        }
        if (libVLC != null) {
            libVLC.release();
            libVLC = null;
        }
    }
}
