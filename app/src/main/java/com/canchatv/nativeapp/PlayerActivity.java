package com.canchatv.nativeapp;

import android.app.Activity;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.SurfaceView;
import android.view.View;
import android.view.WindowManager;
import android.widget.TextView;

import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.util.VLCVideoLayout;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// Se reproduce primero con el reproductor del propio televisor (arranca antes con HLS)
// y, si ese falla, con VLC. Asi ninguna senal se queda cargando sin imagen.
public class PlayerActivity extends Activity implements org.videolan.libvlc.MediaPlayer.EventListener {

    public static final String EXTRA_NAME = "channel_name";
    public static final String EXTRA_URL = "channel_url";

    private static final int STEP = 10000;
    private static final int START_TIMEOUT = 8000;
    private static final int VIDEO_TIMEOUT = 6000;

    private LibVLC libVLC;
    private org.videolan.libvlc.MediaPlayer vlcPlayer;
    private MediaPlayer nativePlayer;
    private VLCVideoLayout video;
    private SurfaceView surface;
    private TextView title;
    private TextView hint;
    private TextView message;

    private final List<String[]> plan = new ArrayList<>();
    private int attempt = 0;
    private int round = 0;
    private int waits = 0;
    private int volume = 100;
    private boolean playing = false;
    private boolean hasVideo = false;
    private boolean advancing = false;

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
            if (hasVideo) {
                return;
            }
            // Si VLC ya avanza es que la imagen esta al caer: una espera mas.
            if (vlcPlayer != null && vlcPlayer.isPlaying() && vlcPlayer.getTime() > 0 && waits < 1) {
                waits += 1;
                main.postDelayed(videoCheck, VIDEO_TIMEOUT);
                return;
            }
            next();
        }
    };

    // El reproductor del televisor puede quedarse preparado pero sin imagen.
    private final Runnable nativeCheck = new Runnable() {
        @Override
        public void run() {
            if (nativePlayer == null || hasVideo) {
                return;
            }
            int position;
            try {
                position = nativePlayer.getCurrentPosition();
            } catch (Exception error) {
                position = 0;
            }
            if (position <= 0) {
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
        surface = findViewById(R.id.player_surface);

        buildPlan(url == null ? "" : url);
        hideOverlaySoon();

        if (plan.isEmpty()) {
            message.setText(R.string.player_error);
            message.setVisibility(View.VISIBLE);
            return;
        }
        start(0);
    }

    // Orden: senal directa con el reproductor del televisor, directa con VLC,
    // y si no, el enlace de respaldo de la web.
    private void buildPlan(String address) {
        plan.clear();
        if (address.isEmpty()) {
            return;
        }
        String[] urls = StreamUrl.split(address);
        String direct = urls[0];
        String backup = urls[1];

        plan.add(new String[]{direct, "native"});
        plan.add(new String[]{direct, "vlc"});
        if (!backup.isEmpty() && !backup.equals(direct)) {
            plan.add(new String[]{backup, "native"});
            plan.add(new String[]{backup, "vlc"});
        }
    }

    private void start(int index) {
        if (index >= plan.size()) {
            // Segunda vuelta por si el fallo era del momento.
            if (round < 1) {
                round += 1;
                index = 0;
            } else {
                fail();
                return;
            }
        }
        attempt = index;
        String[] step = plan.get(index);
        open(step[0], step[1]);
    }

    private void next() {
        if (advancing) {
            return;
        }
        advancing = true;
        main.post(new Runnable() {
            @Override
            public void run() {
                advancing = false;
                start(attempt + 1);
            }
        });
    }

    private void fail() {
        main.removeCallbacks(watchdog);
        main.removeCallbacks(videoCheck);
        playing = false;
        hasVideo = false;
        releasePlayers();
        message.setText(R.string.player_error);
        message.setVisibility(View.VISIBLE);
        showOverlay();
    }

    private void open(String address, String engine) {
        releasePlayers();

        playing = false;
        hasVideo = false;
        waits = 0;
        message.setText(R.string.player_loading);
        message.setVisibility(View.VISIBLE);

        if ("native".equals(engine)) {
            openNative(address);
        } else {
            openVlc(address);
        }

        main.removeCallbacks(watchdog);
        main.postDelayed(watchdog, START_TIMEOUT);
    }

    private void openNative(String address) {
        surface.setVisibility(View.VISIBLE);
        video.setVisibility(View.GONE);

        nativePlayer = new MediaPlayer();
        nativePlayer.setAudioStreamType(AudioManager.STREAM_MUSIC);
        nativePlayer.setVolume(volume / 100f, volume / 100f);
        attachSurface();

        nativePlayer.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
            @Override
            public void onPrepared(MediaPlayer mp) {
                if (mp != nativePlayer) {
                    return;
                }
                playing = true;
                main.removeCallbacks(watchdog);
                main.removeCallbacks(videoCheck);
                attachSurface();
                mp.start();
                message.setVisibility(View.GONE);
                main.removeCallbacks(nativeCheck);
                main.postDelayed(nativeCheck, VIDEO_TIMEOUT);
            }
        });
        nativePlayer.setOnInfoListener(new MediaPlayer.OnInfoListener() {
            @Override
            public boolean onInfo(MediaPlayer mp, int what, int extra) {
                if (mp != nativePlayer) {
                    return false;
                }
                if (what == MediaPlayer.MEDIA_INFO_VIDEO_RENDERING_START
                        || what == MediaPlayer.MEDIA_INFO_BUFFERING_END) {
                    hasVideo = true;
                    message.setVisibility(View.GONE);
                }
                return false;
            }
        });
        nativePlayer.setOnBufferingUpdateListener(new MediaPlayer.OnBufferingUpdateListener() {
            @Override
            public void onBufferingUpdate(MediaPlayer mp, int percent) {
                if (mp != nativePlayer || playing) {
                    return;
                }
                message.setText(getString(R.string.player_loading) + " " + percent + "%");
            }
        });
        nativePlayer.setOnErrorListener(new MediaPlayer.OnErrorListener() {
            @Override
            public boolean onError(MediaPlayer mp, int what, int extra) {
                if (mp == nativePlayer) {
                    next();
                }
                return true;
            }
        });

        Map<String, String> headers = new HashMap<>();
        headers.put("User-Agent", Config.USER_AGENT);
        try {
            nativePlayer.setDataSource(this, Uri.parse(address), headers);
            nativePlayer.prepareAsync();
        } catch (Exception error) {
            next();
        }
    }

    // La ventana de video puede tardar un instante en estar lista.
    private void attachSurface() {
        if (nativePlayer == null) {
            return;
        }
        if (surface.getHolder().getSurface() != null && surface.getHolder().getSurface().isValid()) {
            nativePlayer.setDisplay(surface.getHolder());
            return;
        }
        main.postDelayed(new Runnable() {
            @Override
            public void run() {
                attachSurface();
            }
        }, 150);
    }

    private void openVlc(String address) {
        surface.setVisibility(View.GONE);
        video.setVisibility(View.VISIBLE);

        ArrayList<String> options = new ArrayList<>();
        // Buffer corto y reloj de VLC sin espera: la imagen entra enseguida y la
        // senal no se queda congelada en el primer segundo de reproduccion.
        options.add("--no-video-title-show");
        options.add("--http-reconnect");
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--network-caching=1200");
        options.add("--live-caching=1200");
        options.add("--file-caching=300");
        options.add("--drop-late-frames");
        options.add("--skip-frames");
        libVLC = new LibVLC(getApplicationContext(), options);

        vlcPlayer = new org.videolan.libvlc.MediaPlayer(libVLC);
        vlcPlayer.setEventListener(this);
        vlcPlayer.setVolume(volume);
        vlcPlayer.attachViews(video, null, false, false);

        Media media = new Media(libVLC, Uri.parse(address));
        media.setHWDecoderEnabled(true, false);
        media.addOption(":network-caching=1200");
        media.addOption(":live-caching=1200");
        media.addOption(":http-reconnect");
        media.addOption(":http-user-agent=" + Config.USER_AGENT);
        vlcPlayer.setMedia(media);
        media.release();
        vlcPlayer.play();
    }

    private void releasePlayers() {
        main.removeCallbacks(watchdog);
        main.removeCallbacks(videoCheck);
        main.removeCallbacks(nativeCheck);
        if (nativePlayer != null) {
            final MediaPlayer old = nativePlayer;
            nativePlayer = null;
            try {
                old.setOnPreparedListener(null);
                old.setOnInfoListener(null);
                old.setOnErrorListener(null);
                old.setOnBufferingUpdateListener(null);
                old.reset();
                old.release();
            } catch (Exception ignored) {
                // ya estaba liberado
            }
        }
        if (vlcPlayer != null) {
            vlcPlayer.setEventListener(null);
            vlcPlayer.stop();
            vlcPlayer.detachViews();
            vlcPlayer.release();
            vlcPlayer = null;
        }
        if (libVLC != null) {
            libVLC.release();
            libVLC = null;
        }
    }

    @Override
    public void onEvent(org.videolan.libvlc.MediaPlayer.Event event) {
        switch (event.type) {
            case org.videolan.libvlc.MediaPlayer.Event.Playing:
                playing = true;
                main.removeCallbacks(watchdog);
                main.removeCallbacks(videoCheck);
                main.postDelayed(videoCheck, VIDEO_TIMEOUT);
                break;
            case org.videolan.libvlc.MediaPlayer.Event.Vout:
                hasVideo = true;
                main.removeCallbacks(videoCheck);
                message.setVisibility(View.GONE);
                break;
            case org.videolan.libvlc.MediaPlayer.Event.Buffering:
                if (!playing) {
                    message.setText(getString(R.string.player_loading) + " " + (int) event.getBuffering() + "%");
                    message.setVisibility(View.VISIBLE);
                }
                break;
            case org.videolan.libvlc.MediaPlayer.Event.EncounteredError:
            case org.videolan.libvlc.MediaPlayer.Event.EndReached:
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
        if (nativePlayer != null) {
            try {
                int time = nativePlayer.getCurrentPosition();
                nativePlayer.seekTo(Math.max(0, time + delta));
            } catch (Exception ignored) {
                // en directo no siempre se puede saltar
            }
            return;
        }
        if (vlcPlayer == null) {
            return;
        }
        long time = vlcPlayer.getTime();
        if (time >= 0) {
            vlcPlayer.setTime(Math.max(0, time + delta));
        }
    }

    private void setVolume(int value) {
        if (nativePlayer != null) {
            float level = Math.min(1f, value / 100f);
            nativePlayer.setVolume(level, level);
        }
        if (vlcPlayer != null) {
            vlcPlayer.setVolume(value);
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
                if (nativePlayer == null && vlcPlayer == null) {
                    round = 0;
                    waits = 0;
                    start(0);
                } else if (playing) {
                    if (nativePlayer != null) {
                        nativePlayer.pause();
                    } else if (vlcPlayer != null) {
                        vlcPlayer.pause();
                    }
                    playing = false;
                } else {
                    if (nativePlayer != null) {
                        nativePlayer.start();
                        playing = true;
                    } else if (vlcPlayer != null) {
                        vlcPlayer.play();
                    }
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
                setVolume(volume);
                showOverlay();
                return true;
            case KeyEvent.KEYCODE_DPAD_DOWN:
                volume = Math.max(0, volume - 10);
                setVolume(volume);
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
        releasePlayers();
    }
}
