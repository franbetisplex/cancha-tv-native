package com.canchatv.nativeapp;

import android.app.Activity;
import android.media.AudioManager;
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

public class PlayerActivity extends Activity {

    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_URL = "url";

    private static final int MAX_RETRIES = 4;
    private static final long RETRY_DELAY_MS = 2000;
    private static final long START_TIMEOUT_MS = 20000;
    private static final long OVERLAY_MS = 4000;
    private static final long SEEK_MS = 10000;

    private final Handler handler = new Handler(Looper.getMainLooper());

    private LibVLC libVlc;
    private MediaPlayer mediaPlayer;
    private VLCVideoLayout videoLayout;
    private View overlayTop;
    private View overlayBottom;
    private View loaderBox;
    private TextView loaderText;
    private TextView errorText;
    private TextView titleView;
    private TextView stateView;
    private AudioManager audio;

    private String title = "";
    // [0] senal directa, [1] respaldo (puede estar vacio).
    private String[] sources = new String[]{"", ""};
    private int sourceIndex = 0;
    private int retries = 0;
    private boolean started = false;
    private boolean failed = false;
    private boolean visible = false;
    private boolean touch = false;
    private boolean fullscreen = false;
    private View touchBar;
    private TextView touchFull;

    private final Runnable hideOverlay = new Runnable() {
        @Override
        public void run() {
            setOverlay(false);
        }
    };

    private final Runnable startTimeout = new Runnable() {
        @Override
        public void run() {
            if (!started) {
                handleFailure();
            }
        }
    };

    private final Runnable retryNow = new Runnable() {
        @Override
        public void run() {
            play();
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(R.layout.activity_player);

        String url = getIntent().getStringExtra(EXTRA_URL);
        title = getIntent().getStringExtra(EXTRA_NAME);
        if (url == null || url.trim().isEmpty()) {
            finish();
            return;
        }
        sources = StreamUrl.split(url.trim());

        videoLayout = findViewById(R.id.video_layout);
        overlayTop = findViewById(R.id.player_overlay_top);
        overlayBottom = findViewById(R.id.player_overlay_bottom);
        loaderBox = findViewById(R.id.player_loader_box);
        loaderText = findViewById(R.id.player_loader_text);
        errorText = findViewById(R.id.player_error_text);
        titleView = findViewById(R.id.player_title);
        stateView = findViewById(R.id.player_state);
        titleView.setText(title == null ? "" : title);
        audio = (AudioManager) getSystemService(AUDIO_SERVICE);

        // En el movil no hay mando: se toca la pantalla y salen los botones.
        touch = Device.isPhone(this);
        touchBar = findViewById(R.id.player_touch);
        if (touch) {
            setupTouchControls();
        }

        ArrayList<String> options = new ArrayList<>();
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--http-reconnect");
        options.add("--live-caching=1500");
        options.add("--network-caching=2500");
        options.add("--clock-jitter=0");
        options.add("--clock-synchro=0");
        options.add("--no-stats");
        options.add("--no-osd");
        libVlc = new LibVLC(this, options);
        mediaPlayer = new MediaPlayer(libVlc);
        mediaPlayer.setEventListener(new MediaPlayer.EventListener() {
            @Override
            public void onEvent(MediaPlayer.Event event) {
                onPlayerEvent(event);
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (mediaPlayer == null) {
            return;
        }
        mediaPlayer.attachViews(videoLayout, null, false, false);
        retries = 0;
        sourceIndex = 0;
        play();
        setOverlay(true);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacksAndMessages(null);
        if (mediaPlayer != null) {
            mediaPlayer.stop();
            mediaPlayer.setMedia(null);
            mediaPlayer.detachViews();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        final MediaPlayer player = mediaPlayer;
        final LibVLC lib = libVlc;
        mediaPlayer = null;
        libVlc = null;
        if (player == null || lib == null) {
            return;
        }
        player.setEventListener(null);
        // Liberar VLC puede tardar: se hace fuera del hilo principal.
        new Thread(new Runnable() {
            @Override
            public void run() {
                try {
                    player.release();
                    lib.release();
                } catch (Exception ignored) {
                }
            }
        }).start();
    }

    // Controles para el dedo: tocar la imagen muestra u oculta la barra.
    private void setupTouchControls() {
        videoLayout.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setOverlay(!visible);
            }
        });
        touchFull = findViewById(R.id.touch_full);
        touchBar.setVisibility(View.GONE);
        findViewById(R.id.touch_back).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                finish();
            }
        });
        findViewById(R.id.touch_rew).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                seek(-SEEK_MS);
            }
        });
        findViewById(R.id.touch_play).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                togglePause();
            }
        });
        findViewById(R.id.touch_ff).setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                seek(SEEK_MS);
            }
        });
        touchFull.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                setFullscreen(!fullscreen);
            }
        });
        // Tocar el aviso de error vuelve a intentarlo.
        errorText.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View view) {
                if (failed) {
                    retryManually();
                }
            }
        });
        // El video arranca a pantalla completa y se puede quitar desde la barra.
        setFullscreen(true);
    }

    // Pantalla completa: se ocultan las barras del sistema.
    private void setFullscreen(boolean on) {
        fullscreen = on;
        View decor = getWindow().getDecorView();
        if (on) {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        } else {
            decor.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        }
        if (touchFull != null) {
            touchFull.setText(on ? "Salir de pantalla completa" : "Pantalla completa");
        }
        setOverlay(true);
    }

    // ---------- Reproduccion ----------

    private String currentSource() {
        String source = sources[sourceIndex];
        if (source == null || source.isEmpty()) {
            source = sources[0];
        }
        return source;
    }

    private void play() {
        if (mediaPlayer == null) {
            return;
        }
        handler.removeCallbacks(retryNow);
        handler.removeCallbacks(startTimeout);
        started = false;
        failed = false;
        errorText.setVisibility(View.GONE);
        showLoader(getString(R.string.player_loading));

        Media media = new Media(libVlc, Uri.parse(currentSource()));
        media.setHWDecoderEnabled(true, false);
        media.addOption(":network-caching=2500");
        media.addOption(":http-user-agent=" + Config.USER_AGENT);
        mediaPlayer.setMedia(media);
        media.release();
        mediaPlayer.play();
        handler.postDelayed(startTimeout, START_TIMEOUT_MS);
    }

    private void onPlayerEvent(MediaPlayer.Event event) {
        switch (event.type) {
            case MediaPlayer.Event.Buffering:
                if (!started) {
                    float percent = event.getBuffering();
                    showLoader(percent >= 100f
                            ? getString(R.string.player_loading)
                            : getString(R.string.player_loading) + " " + (int) percent + "%");
                } else if (event.getBuffering() < 100f) {
                    showLoader(getString(R.string.player_loading));
                } else {
                    hideLoader();
                }
                break;
            case MediaPlayer.Event.Playing:
                started = true;
                retries = 0;
                handler.removeCallbacks(startTimeout);
                hideLoader();
                errorText.setVisibility(View.GONE);
                stateView.setText("");
                mediaPlayer.setVideoScale(MediaPlayer.ScaleType.SURFACE_BEST_FIT);
                handler.postDelayed(hideOverlay, OVERLAY_MS);
                break;
            case MediaPlayer.Event.Paused:
                stateView.setText("\u275a\u275a  PAUSA");
                setOverlay(true);
                handler.removeCallbacks(hideOverlay);
                break;
            case MediaPlayer.Event.EncounteredError:
                handleFailure();
                break;
            case MediaPlayer.Event.EndReached:
                // Un directo que "termina" es un corte de la senal: se reconecta.
                handleFailure();
                break;
            default:
                break;
        }
    }

    // Reintenta solo (alternando entre senal directa y respaldo) antes de rendirse.
    private void handleFailure() {
        if (isFinishing() || mediaPlayer == null || failed) {
            return;
        }
        handler.removeCallbacks(startTimeout);
        if (retries < MAX_RETRIES) {
            retries++;
            if (!sources[1].isEmpty() && retries % 2 == 0) {
                sourceIndex = sourceIndex == 0 ? 1 : 0;
            }
            showLoader(getString(R.string.player_retrying, retries, MAX_RETRIES));
            handler.removeCallbacks(retryNow);
            handler.postDelayed(retryNow, RETRY_DELAY_MS);
            return;
        }
        failed = true;
        hideLoader();
        mediaPlayer.stop();
        errorText.setVisibility(View.VISIBLE);
        setOverlay(true);
    }

    private void retryManually() {
        retries = 0;
        sourceIndex = 0;
        play();
    }

    private void togglePause() {
        if (mediaPlayer == null) {
            return;
        }
        if (failed) {
            retryManually();
            return;
        }
        if (mediaPlayer.isPlaying()) {
            mediaPlayer.pause();
        } else {
            mediaPlayer.play();
            stateView.setText("");
            handler.removeCallbacks(hideOverlay);
            handler.postDelayed(hideOverlay, OVERLAY_MS);
        }
    }

    private void seek(long deltaMs) {
        if (mediaPlayer == null || failed) {
            return;
        }
        setOverlay(true);
        if (!mediaPlayer.isSeekable()) {
            stateView.setText("EN DIRECTO");
            return;
        }
        long length = mediaPlayer.getLength();
        long target = mediaPlayer.getTime() + deltaMs;
        if (target < 0) {
            target = 0;
        }
        if (length > 0 && target > length) {
            target = length;
        }
        mediaPlayer.setTime(target);
        stateView.setText((deltaMs > 0 ? "\u25b6\u25b6 +" : "\u25c0\u25c0 -") + (Math.abs(deltaMs) / 1000) + " s");
    }

    // ---------- Interfaz ----------

    private void showLoader(String text) {
        loaderText.setText(text);
        loaderBox.setVisibility(View.VISIBLE);
    }

    private void hideLoader() {
        loaderBox.setVisibility(View.GONE);
    }

    private void setOverlay(boolean show) {
        visible = show;
        int state = show ? View.VISIBLE : View.GONE;
        overlayTop.setVisibility(state);
        // Con el dedo, abajo salen botones en vez de las pistas del mando.
        overlayBottom.setVisibility(touch ? View.GONE : state);
        if (touchBar != null) {
            touchBar.setVisibility(touch && show ? View.VISIBLE : View.GONE);
        }
        handler.removeCallbacks(hideOverlay);
        if (show && mediaPlayer != null && mediaPlayer.isPlaying()) {
            handler.postDelayed(hideOverlay, OVERLAY_MS);
        }
    }

    private void adjustVolume(int direction) {
        if (audio != null) {
            audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, AudioManager.FLAG_SHOW_UI);
        }
    }

    // ---------- Mando ----------

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        switch (keyCode) {
            case KeyEvent.KEYCODE_DPAD_CENTER:
            case KeyEvent.KEYCODE_ENTER:
            case KeyEvent.KEYCODE_NUMPAD_ENTER:
            case KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE:
            case KeyEvent.KEYCODE_SPACE:
                if (event.getRepeatCount() == 0) {
                    togglePause();
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_PLAY:
                if (failed) {
                    retryManually();
                } else if (mediaPlayer != null && !mediaPlayer.isPlaying()) {
                    togglePause();
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_PAUSE:
                if (mediaPlayer != null && mediaPlayer.isPlaying()) {
                    togglePause();
                }
                return true;
            case KeyEvent.KEYCODE_MEDIA_STOP:
                finish();
                return true;
            case KeyEvent.KEYCODE_DPAD_LEFT:
            case KeyEvent.KEYCODE_MEDIA_REWIND:
                seek(-SEEK_MS);
                return true;
            case KeyEvent.KEYCODE_DPAD_RIGHT:
            case KeyEvent.KEYCODE_MEDIA_FAST_FORWARD:
                seek(SEEK_MS);
                return true;
            case KeyEvent.KEYCODE_DPAD_UP:
                adjustVolume(AudioManager.ADJUST_RAISE);
                setOverlay(true);
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                adjustVolume(AudioManager.ADJUST_LOWER);
                setOverlay(true);
                return true;
            case KeyEvent.KEYCODE_MENU:
            case KeyEvent.KEYCODE_INFO:
                setOverlay(!visible);
                return true;
            default:
                return super.onKeyDown(keyCode, event);
        }
    }
}
