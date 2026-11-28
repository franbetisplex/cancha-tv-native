package com.canchatv.nativeapp;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.List;

public class MatchParser {

    public static List<Match> parse(String body) throws Exception {
        List<Match> matches = new ArrayList<>();
        JSONArray array = new JSONArray(body);

        for (int i = 0; i < array.length(); i += 1) {
            JSONObject item = array.getJSONObject(i);
            Match match = new Match();
            match.competition = item.optString("competition");
            match.time = item.optString("time");
            match.home = item.optString("home");
            match.away = item.optString("away");
            match.status = item.optString("status", "scheduled");

            if (item.has("homeScore") && !item.isNull("homeScore")) {
                match.homeScore = item.optInt("homeScore");
            }
            if (item.has("awayScore") && !item.isNull("awayScore")) {
                match.awayScore = item.optInt("awayScore");
            }

            JSONArray signals = item.optJSONArray("signals");
            if (signals != null) {
                for (int s = 0; s < signals.length(); s += 1) {
                    JSONObject signal = signals.getJSONObject(s);
                    match.signals.add(new Signal(signal.optString("name"), signal.optString("url")));
                }
            }

            matches.add(match);
        }

        return matches;
    }
}
