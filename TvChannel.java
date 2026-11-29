package com.canchatv.nativeapp;

public class TvChannel {

    // Nombre del proveedor tal como sale en la web ("DAZN", "LaLiga TV M2").
    public final String label;
    // Nombre del canal en la lista M3U ("DAZN LaLiga HD").
    public final String channelName;

    public TvChannel(String label, String channelName) {
        this.label = label;
        this.channelName = channelName;
    }
}
