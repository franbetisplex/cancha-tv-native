package com.canchatv.nativeapp;

import java.util.ArrayList;
import java.util.List;

public class Match {

    public String competition = "";
    public String time = "";
    public Team home = new Team();
    public Team away = new Team();
    public final List<TvChannel> channels = new ArrayList<>();
}
