package com.canchatv.nativeapp;

import java.util.ArrayList;
import java.util.List;

public class Match {

    public String competition = "";
    public String time = "";
    public String home = "";
    public String away = "";
    public String status = "scheduled";
    public Integer homeScore = null;
    public Integer awayScore = null;
    public final List<Signal> signals = new ArrayList<>();
}
