package com.canchatv.nativeapp;

import android.app.Activity;
import android.graphics.Color;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

public class MainActivity extends Activity {

    private static final String START_URL = "https://cancha-tv-copy-1a6419b3.base44.app/";
    private static final String BACKGROUND = "#0B0F0C";

    private WebView web;
    private AppChrome chrome;
    private View customView;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Window window = getWindow();
        window.setStatusBarColor(Color.parseColor(BACKGROUND));
        window.setNavigationBarColor(Color.parseColor(BACKGROUND));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor(BACKGROUND));

        WebSettings settings = web.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setDatabaseEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(false);
        settings.setUseWideViewPort(true);
        settings.setLoadWithOverviewMode(true);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);

        web.setWebViewClient(new WebViewClient());
        chrome = new AppChrome();
        web.setWebChromeClient(chrome);

        setContentView(web);
        web.requestFocus();
        web.loadUrl(START_URL);
    }

    private void exitFullscreen() {
        if (customView != null) {
            ViewGroup parent = (ViewGroup) customView.getParent();
            if (parent != null) {
                parent.removeView(customView);
            }
            customView = null;
        }
        if (chrome != null && chrome.callback != null) {
            chrome.callback.onCustomViewHidden();
            chrome.callback = null;
        }
        setContentView(web);
        web.requestFocus();
    }

    private class AppChrome extends WebChromeClient {
        CustomViewCallback callback;

        @Override
        public void onShowCustomView(View view, CustomViewCallback viewCallback) {
            customView = view;
            callback = viewCallback;
            setContentView(view);
        }

        @Override
        public void onHideCustomView() {
            exitFullscreen();
        }
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            exitFullscreen();
        } else if (web != null && web.canGoBack()) {
            web.goBack();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.destroy();
        }
        super.onDestroy();
    }
}
