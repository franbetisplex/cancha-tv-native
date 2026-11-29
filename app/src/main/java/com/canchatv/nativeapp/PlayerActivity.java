package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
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

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_player);
        VLCVideoLayout videoLayout = findViewById(R.id.video_layout);

        String url = getIntent().getStringExtra(EXTRA_URL);
        if (url == null) {
            Toast.makeText(this, R.string.player_error, Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        ArrayList<String> options = new ArrayList<>();
        options.add("--http-user-agent=" + Config.USER_AGENT);
        options.add("--network-caching=2000");
        mLibVLC = new LibVLC(this, options);
        mMediaPlayer = new MediaPlayer(mLibVLC);
        mMediaPlayer.attachViews(videoLayout, null, false, false);
        Media media = new Media(mLibVLC, android.net.Uri.parse(url));
        media.addOption(":network-caching=2000");
        media.addOption(":http-user-agent=" + Config.USER_AGENT);
        mMediaPlayer.setMedia(media);
        media.release();
        mMediaPlayer.play();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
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
