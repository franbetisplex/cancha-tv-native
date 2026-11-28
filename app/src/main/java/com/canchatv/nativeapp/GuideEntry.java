package com.canchatv.nativeapp;

public class GuideEntry {

    public final String channel;
    public final String url;
    public final Programme now;
    public final Programme next;

    public GuideEntry(String channel, String url, Programme now, Programme next) {
        this.channel = channel;
        this.url = url;
        this.now = now;
        this.next = next;
    }
}
