package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import is.xyz.mpv.MPV;

public class PlayerActivity extends Activity implements SurfaceHolder.Callback {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private static final String VIDEO_OUT = "gpu";
    private static final long CHECK_INTERVAL = 1500;
    private static final long CHECK_LIMIT = 15000;

    private MPV mpv;
    private SurfaceView surface;
    private TextView title;
    private TextView hint;
    private TextView message;

    private String address = "";
    private boolean attached = false;
    private boolean playing = false;
    private boolean software = false;
    private long checkingSince = 0;
    private int surfaceWidth = 0;
    private int surfaceHeight = 0;

    private final Handler main = new Handler(Looper.getMainLooper());

    private final Runnable hideOverlay = new Runnable() {
        @Override
        public void run() {
            title.setVisibility(View.GONE);
            hint.setVisibility(View.GONE);
        }
    };

    // Si a los pocos segundos no hay imagen se reintenta en software; si tampoco, se avisa.
    private final Runnable checkPlayback = new Runnable() {
        @Override
        public void run() {
            if (mpv == null || playing) {
                return;
            }
            if (videoWidth() > 0) {
                playing = true;
                message.setVisibility(View.GONE);
                return;
            }
            if (System.currentTimeMillis() - checkingSince > CHECK_LIMIT) {
                if (!software) {
                    software = true;
                    mpv.command("set", "hwdec", "no");
                    load();
                } else {
                    message.setText(R.string.player_error);
                    message.setVisibility(View.VISIBLE);
                }
                return;
            }
            main.postDelayed(this, CHECK_INTERVAL);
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

        mpv = new MPV(getApplicationContext(), getFilesDir().getAbsolutePath(), getCacheDir().getAbsolutePath());
        mpv.setOptionString("vo", VIDEO_OUT);
        mpv.setOptionString("profile", "fast");
        mpv.setOptionString("hwdec", "auto-safe");
        mpv.setOptionString("keep-open", "no");
        mpv.setOptionString("user-agent", Config.USER_AGENT);
        mpv.setOptionString("network-timeout", "10");
        mpv.setOptionString("demuxer-max-bytes", String.valueOf(32 * 1024 * 1024));
        mpv.setOptionString("audio-client-name", "Cancha TV");
        mpv.setOptionString("msg-level", "all=warn");
        // La ventana de video se abre al enganchar el surface.
        mpv.setOptionString("force-window", "no");

        surface = findViewById(R.id.player_surface);
        surface.getHolder().addCallback(this);

        hideOverlaySoon();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (mpv == null) {
            return;
        }
        mpv.attachSurface(holder.getSurface());
        attached = true;
        mpv.setOptionString("force-window", "yes");
        mpv.setPropertyString("vo", VIDEO_OUT);
        if (surfaceWidth > 0 && surfaceHeight > 0) {
            mpv.setPropertyString("android-surface-size", surfaceWidth + "x" + surfaceHeight);
        }
        load();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        surfaceWidth = width;
        surfaceHeight = height;
        if (mpv == null) {
            return;
        }
        mpv.setPropertyString("android-surface-size", width + "x" + height);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        if (mpv == null) {
            return;
        }
        mpv.detachSurface();
        attached = false;
    }

    private void load() {
        if (mpv == null || address.isEmpty()) {
            return;
        }
        playing = false;
        checkingSince = System.currentTimeMillis();
        main.removeCallbacks(checkPlayback);
        message.setText(R.string.player_loading);
        message.setVisibility(View.VISIBLE);
        mpv.command("loadfile", address);
        mpv.setPropertyBoolean("pause", false);
        main.postDelayed(checkPlayback, CHECK_INTERVAL);
    }

    private int videoWidth() {
        if (mpv == null) {
            return 0;
        }
        try {
            Integer width = mpv.getPropertyInt("width");
            return width == null ? 0 : width;
        } catch (Exception error) {
            return 0;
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

    // Mando: OK pausa (o reintenta si no hay imagen), izquierda/derecha 10 segundos, arriba/abajo volumen.
    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (mpv == null) {
            return super.onKeyDown(keyCode, event);
        }
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
                if (!playing) {
                    load();
                    showOverlay();
                    return true;
                }
                mpv.command("cycle", "pause");
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
                mpv.command("seek", "-10", "relative");
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
                mpv.command("seek", "10", "relative");
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                mpv.command("add", "volume", "5");
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                mpv.command("add", "volume", "-5");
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
        main.removeCallbacks(checkPlayback);
        if (mpv != null) {
            if (attached) {
                mpv.detachSurface();
                attached = false;
            }
            mpv.close();
            mpv = null;
        }
    }
}
