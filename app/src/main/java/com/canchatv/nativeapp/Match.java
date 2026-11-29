package com.canchatv.nativeapp;

import java.util.List;

public class Match {
    public String id;
    public String time;
    public String home;
    public String away;
    public String homeCrest;
    public String awayCrest;
    public List<Signal> signals;

    public static class Signal {
        public String name;
        public String url;
    }
}