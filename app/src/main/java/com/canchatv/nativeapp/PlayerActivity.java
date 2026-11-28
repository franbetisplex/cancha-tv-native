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
import java.util.List;

public class PlayerActivity extends Activity implements MediaPlayer.EventListener {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private static final int STEP = 10000;
    private static final int START_TIMEOUT = 15000;
    private static final int VIDEO_TIMEOUT = 8000;

    private LibVLC libVLC;
    private MediaPlayer player;
    private VLCVideoLayout video;
    private TextView title;
    private TextView hint;
    private TextView message;

    private final List<String[]> plan = new ArrayList<>();
    private int attempt = 0;
    private int volume = 100;
    private boolean playing = false;
    private boolean hasVideo = false;
    private boolean switching = false;

    private final Handler main = new Handler(Looper.getMainLooper());

    private final Runnable hideOverlay = new Runnable() {
        @Override
        public void run() {
            title.setVisibility(View.GONE);
            hint.setVisibility(View.GONE);
        }
    };

    private final Runnable watchdog = new Runnable() {
        @Override
        public void run() {
            if (!playing) {
                next();
            }
        }
    };

    private final Runnable videoCheck = new Runnable() {
        @Override
        public void run() {
            if (!hasVideo) {
                next();
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);

        String name = getIntent().getStringExtra(EXTRA_NAME);
        String url = getIntent().getStringExtra(EXTRA_URL);

        title = findViewById(R.id.player_title);
        title.setText(name == null ? "" : name);
        hint = findViewById(R.id.player_hint);
        message = findViewById(R.id.player_message);
        video = findViewById(R.id.player_video);

        buildPlan(url == null ? "" : url);
        hideOverlaySoon();

        if (plan.isEmpty()) {
            message.setText(R.string.player_error);
            message.setVisibility(View.VISIBLE);
            return;
        }
        start(0);
    }

    // Se prueban en orden: senal directa, intermediario, y luego sin aceleracion por hardware.
    private void buildPlan(String address) {
        plan.clear();
        if (address.isEmpty()) {
            return;
        }
        String[] urls = StreamUrl.split(address);
        String direct = urls[0];
        String backup = urls[1];

        plan.add(new String[]{direct, "1"});
        if (!backup.isEmpty()) {
            plan.add(new String[]{backup, "1"});
        }
        plan.add(new String[]{direct, "0"});
        if (!backup.isEmpty()) {
            plan.add(new String[]{backup, "0"});
        }
    }

    private void start(int index) {
        if (index >= plan.size()) {
            fail();
            return;
        }
        attempt = index;
        String[] step = plan.get(index);
        open(step[0], "1".equals(step[1]));
    }

    private void next() {
        if (switching) {
            return;
        }
        switching = true;
        main.post(new Runnable() {
            @Override
            public void run() {
                switching = false;
                start(attempt + 1);
            }
        });
    }

    private void fail() {
        main.removeCallbacks(watchdog);
        main.removeCallbacks(videoCheck);
        playing = false;
        hasVideo = false;
        releasePlayer();
        message.setText(R.string.player_error);
        message.setVisibility(View.VISIBLE);
        showOverlay();
    }

    private void open(String address, boolean hardware) {
        releasePlayer();

        playing = false;
        hasVideo = false;
        message.setText(R.string.player_loading);
        message.setVisibility(View.VISIBLE);

        ArrayList<String> options = new ArrayList<>();
        options.add("--no-video-title-show");
        options.add("--http-reconnect");
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--network-caching=1000");
        options.add("--live-caching=1000");
        options.add("--file-caching=1000");
        options.add("--clock-jitter=0");
        options.add("--clock-synchro=0");
        options.add("--drop-late-frames");
        options.add("--skip-frames");
        options.add(hardware ? "--avcodec-hw=any" : "--avcodec-hw=none");
        libVLC = new LibVLC(getApplicationContext(), options);

        player = new MediaPlayer(libVLC);
        player.setEventListener(this);
        player.setVolume(volume);
        player.attachViews(video, null, false, false);

        Media media = new Media(libVLC, Uri.parse(address));
        media.setHWDecoderEnabled(hardware, hardware);
        media.addOption(":network-caching=1000");
        media.addOption(":live-caching=1000");
        media.addOption(":hls-live-edge=2");
        media.addOption(":clock-jitter=0");
        media.addOption(":clock-synchro=0");
        media.addOption(":http-reconnect");
        player.setMedia(media);
        media.release();
        player.play();

        main.removeCallbacks(watchdog);
        main.removeCallbacks(videoCheck);
        main.postDelayed(watchdog, START_TIMEOUT);
    }

    private void releasePlayer() {
        main.removeCallbacks(watchdog);
        main.removeCallbacks(videoCheck);
        if (player != null) {
            player.setEventListener(null);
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

    @Override
    public void onEvent(MediaPlayer.Event event) {
        switch (event.type) {
            case MediaPlayer.Event.Playing:
                playing = true;
                main.removeCallbacks(watchdog);
                main.removeCallbacks(videoCheck);
                main.postDelayed(videoCheck, VIDEO_TIMEOUT);
                break;
            case MediaPlayer.Event.Vout:
                hasVideo = true;
                main.removeCallbacks(videoCheck);
                message.setVisibility(View.GONE);
                break;
            case MediaPlayer.Event.Buffering:
                if (!playing) {
                    message.setText(getString(R.string.player_loading) + " " + (int) event.getBuffering() + "%");
                    message.setVisibility(View.VISIBLE);
                }
                break;
            case MediaPlayer.Event.EncounteredError:
            case MediaPlayer.Event.EndReached:
                next();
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
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (player == null || (!playing && !hasVideo)) {
                    start(0);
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
                if (player != null) {
                    player.setVolume(volume);
                }
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                volume = Math.max(0, volume - 10);
                if (player != null) {
                    player.setVolume(volume);
                }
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
        releasePlayer();
    }
}
