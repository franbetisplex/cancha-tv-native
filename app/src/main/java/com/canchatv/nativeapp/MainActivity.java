package com.canchatv.nativeapp;

import android.app.Activity;
import android.os.Bundle;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public class MainActivity extends Activity {
    // ... (rest of class implementation)

    private Match processMatchSignals(Match match) {
        if (match.signals == null || match.signals.isEmpty()) return match;
        
        Map<String, Match.Signal> filtered = new HashMap<>();
        Pattern pattern = Pattern.compile("(.*?)(\\d+)$");

        for (Match.Signal s : match.signals) {
            Matcher m = pattern.matcher(s.name.trim());
            String baseName = m.find() ? m.group(1).trim() : s.name.trim();
            int number = m.find() ? Integer.parseInt(m.group(2)) : 0;

            if (!filtered.containsKey(baseName) || number > getNumberFromName(filtered.get(baseName).name)) {
                filtered.put(baseName, s);
            }
        }
        match.signals = new ArrayList<>(filtered.values());
        return match;
    }

    private int getNumberFromName(String name) {
        Pattern p = Pattern.compile("(\\d+)$");
        Matcher m = p.matcher(name.trim());
        return m.find() ? Integer.parseInt(m.group(1)) : 0;
    }
    
    // ... (rest of methods)
}