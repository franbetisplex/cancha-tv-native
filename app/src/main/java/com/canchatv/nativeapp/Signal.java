package com.canchatv.nativeapp;

public class Signal {

    public final String name;
    public final String url;
    // La senal que el proveedor marca como recomendada.
    public final boolean recommended;

    public Signal(String name, String url) {
        this(name, url, false);
    }

    public Signal(String name, String url, boolean recommended) {
        this.name = name;
        this.url = url;
        this.recommended = recommended;
    }
}
