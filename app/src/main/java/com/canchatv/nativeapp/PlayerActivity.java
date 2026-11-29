package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import android.os.Handler;
import android.view.KeyEvent;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
import org.videolan.libvlc.LibVLC;
import org.videolan.libvlc.Media;
import org.videolan.libvlc.MediaPlayer;
import org.videolan.libvlc.util.VLCVideoLayout;
import java.util.ArrayList;

public class PlayerActivity extends Activity {
    private LibVLC mLibVLC;
    private MediaPlayer mMediaPlayer;
    private VLCVideoLayout mVideoLayout;
    private ProgressBar mLoader;
    private TextView mErrorText;
    private String mUrl;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);

        mUrl = getIntent().getStringExtra("url");
        mVideoLayout = findViewById(R.id.video_layout);
        mLoader = findViewById(R.id.player_loader);
        mErrorText = findViewById(R.id.player_error_text);

        ArrayList<String> options = new ArrayList<>();
        options.add("--network-caching=1500");
        options.add("--clock-jitter=0");
        options.add("--clock-synchro=0");
        options.add("--http-reconnect=true");
        mLibVLC = new LibVLC(this, options);
        mMediaPlayer = new MediaPlayer(mLibVLC);
        mMediaPlayer.attachViews(mVideoLayout, null, false, false);

        play();
    }

    private void play() {
        mLoader.setVisibility(View.VISIBLE);
        mErrorText.setVisibility(View.GONE);
        Media media = new Media(mLibVLC, android.net.Uri.parse(mUrl));
        media.addOption(":network-caching=1500");
        media.addOption(":rtsp-tcp");
        mMediaPlayer.setMedia(media);
        mMediaPlayer.play();
    }

    @Override
    protected void onStop() {
        super.onStop();
        mMediaPlayer.stop();
        mMediaPlayer.detachViews();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        mMediaPlayer.release();
        mLibVLC.release();
    }

    @Override
    public boolean onKeyDown(int keyCode, KeyEvent event) {
        if (keyCode == KeyEvent.KEYCODE_DPAD_CENTER || keyCode == KeyEvent.KEYCODE_ENTER) {
            if (!mMediaPlayer.isPlaying()) play();
            return true;
        }
        return super.onKeyDown(keyCode, event);
    }
}