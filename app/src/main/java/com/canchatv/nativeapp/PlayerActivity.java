package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class PlayerActivity extends Activity {

    public static final String EXTRA_NAME = "name";
    public static final String EXTRA_URL = "url";

    private MediaPlayer mMediaPlayer;
    private LibVLC mLibVLC;
    private ProgressBar loader;
    private TextView errorText;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean playing = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        VLCVideoLayout videoLayout = findViewById(R.id.video_layout);
        loader = findViewById(R.id.player_loader);
        errorText = findViewById(R.id.player_error_text);

        String url = getIntent().getStringExtra(EXTRA_URL);
        if (url == null || url.isEmpty()) {
            loader.setVisibility(View.GONE);
            errorText.setVisibility(View.VISIBLE);
            return;
        }

        ArrayList<String> options = new ArrayList<>();
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--network-caching=2000");
        options.add("--live-caching=2000");
        mLibVLC = new LibVLC(this, options);
        mMediaPlayer = new MediaPlayer(mLibVLC);
        mMediaPlayer.attachViews(videoLayout, null, false, false);

        mMediaPlayer.setEventListener(new MediaPlayer.EventListener() {
            @Override
            public void onEvent(MediaPlayer.Event event) {
                switch (event.type) {
                    case MediaPlayer.Event.Playing:
                    case MediaPlayer.Event.Vout:
                        playing = true;
                        loader.setVisibility(View.GONE);
                        errorText.setVisibility(View.GONE);
                        break;
                    case MediaPlayer.Event.EncounteredError:
                        playing = true;
                        loader.setVisibility(View.GONE);
                        errorText.setVisibility(View.VISIBLE);
                        break;
                    case MediaPlayer.Event.EndReached:
                        finish();
                        break;
                    default:
                        break;
                }
            }
        });

        Media media = new Media(mLibVLC, android.net.Uri.parse(url));
        media.addOption(":network-caching=2000");
        media.addOption(":live-caching=2000");
        media.addOption(":http-user-agent=" + Config.USER_AGENT);
        mMediaPlayer.setMedia(media);
        media.release();
        mMediaPlayer.play();

        // si en 20 s no hay imagen, mostramos el aviso en vez de girar para siempre
        handler.postDelayed(new Runnable() {
            @Override
            public void run() {
                if (!playing) {
                    loader.setVisibility(View.GONE);
                    errorText.setVisibility(View.VISIBLE);
                }
            }
        }, 20000);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null);
        if (mMediaPlayer != null) {
            mMediaPlayer.stop();
            mMediaPlayer.detachViews();
            mMediaPlayer.release();
            mMediaPlayer = null;
        }
        if (mLibVLC != null) {
            mLibVLC.release();
            mLibVLC = null;
        }
    }
}
