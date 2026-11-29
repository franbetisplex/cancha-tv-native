package com.canchatv.nativeapp;

import java.util.ArrayList;
import java.util.List;

public class Match {

    public String competition = "";
    public String time = "";
    // Inicio del partido en ISO (2026-11-29T12:00:00): sirve para ordenar por fecha.
    public String start = "";
    public Team home = new Team();
    public Team away = new Team();
    public final List<TvChannel> channels = new ArrayList<>();

    // Resultado: -1 mientras el partido no ha empezado.
    public int scoreHome = -1;
    public int scoreAway = -1;
    public int minute = 0;
    public String phase = "";

    public boolean hasScore() {
        return scoreHome >= 0 && scoreAway >= 0;
    }

    public boolean isLive() {
        return "directo".equals(phase) || "descanso".equals(phase);
    }
}
