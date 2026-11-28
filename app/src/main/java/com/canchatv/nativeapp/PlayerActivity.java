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

    private MPV mpv;
    private SurfaceView surface;
    private TextView title;
    private TextView hint;
    private String address;
    private boolean attached = false;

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
        address = getIntent().getStringExtra(EXTRA_URL);

        title = findViewById(R.id.player_title);
        title.setText(name == null ? "" : name);
        hint = findViewById(R.id.player_hint);

        surface = findViewById(R.id.player_surface);
        surface.getHolder().addCallback(this);

        mpv = new MPV();
        mpv.create(getApplicationContext());
        mpv.setOptionString("vo", "gpu");
        mpv.setOptionString("gpu-context", "android");
        mpv.setOptionString("hwdec", "auto-safe");
        mpv.setOptionString("keep-open", "no");
        mpv.setOptionString("user-agent", Config.USER_AGENT);
        mpv.setOptionString("network-timeout", "10");
        mpv.init();

        hideOverlaySoon();
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (mpv == null) {
            return;
        }
        mpv.attachSurface(holder.getSurface());
        attached = true;
        load();
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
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
        if (address == null || address.isEmpty()) {
            return;
        }
        mpv.command("loadfile", address);
        mpv.setPropertyBoolean("pause", false);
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

    // Mando: OK pausa, izquierda/derecha 10 segundos, arriba/abajo volumen.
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
        if (mpv != null) {
            if (attached) {
                mpv.detachSurface();
                attached = false;
            }
            mpv.destroy();
            mpv = null;
        }
    }
}
