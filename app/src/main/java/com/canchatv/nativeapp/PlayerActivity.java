package com.canchatv.nativeapp;

import android.app.Activity;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.KeyEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.HashMap;
import java.util.Map;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

public class PlayerActivity extends Activity implements SurfaceHolder.Callback {

    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_URL = "url";

    private static final int TIMEOUT_MS = 15000;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final OkHttpClient http = new OkHttpClient();
    private MediaPlayer player;
    private ProgressBar loader;
    private TextView errorText;
    private SurfaceView surface;
    private PlaylistServer server;
    private String url;
    private boolean ready;
    private boolean direct;
    private int attempt;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        loader = findViewById(R.id.player_loader);
        errorText = findViewById(R.id.player_error_text);
        surface = findViewById(R.id.video_surface);
        surface.getHolder().addCallback(this);

        String extra = getIntent().getStringExtra(EXTRA_URL);
        if (extra == null || extra.trim().isEmpty()) {
            showError();
            return;
        }
        url = extra.trim();
        play();
    }

    private void play() {
        releasePlayer();
        stopServer();
        ready = false;
        direct = false;
        attempt++;
        final int current = attempt;
        loader.setVisibility(View.VISIBLE);
        errorText.setVisibility(View.GONE);

        final String source = url;
        new Thread(new Runnable() {
            @Override
            public void run() {
                String media = resolvePlaylist(source);
                String local = null;
                if (media != null) {
                    local = startServer(media);
                }
                final String localUrl = local;
                runOnUiThread(new Runnable() {
                    @Override
                    public void run() {
                        if (current != attempt || isFinishing()) return;
                        if (localUrl != null) {
                            prepare(localUrl, false);
                        } else {
                            prepare(source, true);
                        }
                    }
                });
            }
        }).start();
    }

    // Devuelve la URL de la lista de reproducción real (siguiendo variantes) o null si no es HLS.
    private String resolvePlaylist(String source) {
        String text = fetch(source);
        if (text == null || !text.contains("#EXTM3U")) return null;
        if (text.contains("#EXT-X-STREAM-INF")) {
            String variant = firstUri(text);
            if (variant != null) {
                String next = fetch(variant);
                if (next != null && next.contains("#EXTM3U")) return variant;
            }
        }
        return source;
    }

    private String fetch(String target) {
        Response response = null;
        try {
            Request request = new Request.Builder().url(target).header("User-Agent", Config.USER_AGENT).build();
            response = http.newCall(request).execute();
            ResponseBody body = response.body();
            String text = body == null ? null : body.string();
            String base = response.request().url().toString();
            if (text == null || text.trim().isEmpty()) return null;
            return rewrite(text, base);
        } catch (Exception e) {
            return null;
        } finally {
            if (response != null) response.close();
        }
    }

    // Las rutas relativas de la lista se convierten en absolutas para que el reproductor las alcance.
    private String rewrite(String playlist, String base) {
        String dir = base;
        int query = dir.indexOf('?');
        if (query >= 0) dir = dir.substring(0, query);
        dir = dir.substring(0, dir.lastIndexOf('/') + 1);
        StringBuilder out = new StringBuilder();
        for (String line : playlist.split("\n")) {
            String clean = line.trim();
            if (clean.isEmpty() || clean.startsWith("#")) {
                out.append(line).append('\n');
            } else if (clean.startsWith("http")) {
                out.append(clean).append('\n');
            } else {
                out.append(dir).append(clean).append('\n');
            }
        }
        return out.toString();
    }

    private String firstUri(String playlist) {
        for (String line : playlist.split("\n")) {
            String clean = line.trim();
            if (!clean.isEmpty() && !clean.startsWith("#")) return clean;
        }
        return null;
    }

    private String startServer(String media) {
        try {
            server = new PlaylistServer(media);
            server.start();
            return server.address();
        } catch (Exception e) {
            server = null;
            return null;
        }
    }

    private void prepare(String source, boolean isDirect) {
        direct = isDirect;
        releasePlayer();
        try {
            player = new MediaPlayer();
            player.setAudioStreamType(AudioManager.STREAM_MUSIC);
            player.setScreenOnWhilePlaying(true);
            player.setOnPreparedListener(new MediaPlayer.OnPreparedListener() {
                @Override
                public void onPrepared(MediaPlayer mp) {
                    ready = true;
                    loader.setVisibility(View.GONE);
                    errorText.setVisibility(View.GONE);
                    mp.start();
                }
            });
            player.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override
                public boolean onError(MediaPlayer mp, int what, int extra) {
                    failed();
                    return true;
                }
            });
            player.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override
                public void onCompletion(MediaPlayer mp) {
                    finish();
                }
            });

            Map<String, String> headers = new HashMap<>();
            headers.put("User-Agent", Config.USER_AGENT);
            player.setDataSource(this, Uri.parse(source), headers);
            SurfaceHolder holder = surface.getHolder();
            if (holder.getSurface() != null && holder.getSurface().isValid()) {
                player.setDisplay(holder);
            }
            player.prepareAsync();

            final int current = attempt;
            handler.postDelayed(new Runnable() {
                @Override
                public void run() {
                    if (current == attempt && !ready) failed();
                }
            }, TIMEOUT_MS);
        } catch (Exception e) {
            failed();
        }
    }

    // Si falla la reproducción en local, se intenta la URL original antes de dar error.
    private void failed() {
        if (ready) return;
        releasePlayer();
        if (!direct) {
            prepare(url, true);
        } else {
            showError();
        }
    }

    private void showError() {
        releasePlayer();
        stopServer();
        loader.setVisibility(View.GONE);
        errorText.setVisibility(View.VISIBLE);
    }

    private void stopServer() {
        if (server != null) {
            server.stop();
            server = null;
        }
    }

    private void releasePlayer() {
        if (player != null) {
            try {
                player.reset();
            } catch (Exception ignored) {
            }
            try {
                player.release();
            } catch (Exception ignored) {
            }
            player = null;
        }
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (errorText.getVisibility() == View.VISIBLE) {
                play();
                return true;
            }
        }
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER
                || keyCode == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE || keyCode == KeyEvent.KEYCODE_MEDIA_PAUSE) {
            if (player != null) {
                try {
                    if (player.isPlaying()) {
                        player.pause();
                    } else {
                        player.start();
                    }
                } catch (Exception ignored) {
                }
            }
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {
        if (player != null) player.setDisplay(holder);
    }

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        if (player != null) player.setDisplay(holder);
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        if (player != null) player.setDisplay(null);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        releasePlayer();
        stopServer();
    }

    // Sirve la lista HLS en http://127.0.0.1:puerto/live.m3u8 para que el reproductor de Android
    // la reconozca (el proxy no tiene extensión .m3u8) y la refresca en cada petición.
    private class PlaylistServer implements Runnable {

        private final String media;
        private String cache;
        private ServerSocket socket;
        private Thread thread;

        PlaylistServer(String media) {
            this.media = media;
        }

        void start() throws Exception {
            socket = new ServerSocket(0, 8, InetAddress.getByName("127.0.0.1"));
            thread = new Thread(this);
            thread.setDaemon(true);
            thread.start();
        }

        String address() {
            return "http://127.0.0.1:" + socket.getLocalPort() + "/live.m3u8";
        }

        void stop() {
            try {
                if (socket != null) socket.close();
            } catch (Exception ignored) {
            }
            socket = null;
        }

        @Override
        public void run() {
            while (socket != null && !socket.isClosed()) {
                Socket client = null;
                try {
                    client = socket.accept();
                    client.setSoTimeout(6000);
                    BufferedReader reader = new BufferedReader(new InputStreamReader(client.getInputStream()));
                    String line;
                    while ((line = reader.readLine()) != null && !line.isEmpty()) {
                        // se descartan las cabeceras
                    }
                    String fresh = fetch(media);
                    if (fresh != null) cache = fresh;
                    if (cache == null) cache = "#EXTM3U\n";
                    byte[] body = cache.getBytes("UTF-8");
                    OutputStream out = client.getOutputStream();
                    out.write(("HTTP/1.1 200 OK\r\nContent-Type: application/vnd.apple.mpegurl\r\nContent-Length: "
                            + body.length + "\r\nConnection: close\r\n\r\n").getBytes("UTF-8"));
                    out.write(body);
                    out.flush();
                } catch (Exception ignored) {
                } finally {
                    try {
                        if (client != null) client.close();
                    } catch (Exception ignored) {
                    }
                }
            }
        }
    }
}
