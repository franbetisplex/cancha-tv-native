package com.canchatv.nativeapp;

import java.util.ArrayList;
import java.util.List;

public class Match {
    public String competition;
    public String time;
    public String start;
    public Team home;
    public Team away;
    public List<TvChannel> channels = new ArrayList<>();
}