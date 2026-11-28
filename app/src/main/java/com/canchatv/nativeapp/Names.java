package com.canchatv.nativeapp;

import java.text.Normalizer;
import java.util.Map;

public class Names {

    public static String normalize(String value) {
        String text = value == null ? "" : value;
        text = Normalizer.normalize(text, Normalizer.Form.NFD)
                .replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
        text = text.toLowerCase()
                .replaceAll("\\([^)]*\\)", " ")
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        return text;
    }

    // "DAZN LaLiga HD" y "DAZN LaLiga" son el mismo canal.
    private static String clean(String value) {
        String text = normalize(value);
        text = text.replaceAll("\\b(fhd|uhd|hd|sd|4k|8k|hevc|h265|h264|1080p|720p)\\b", " ");
        return text.replaceAll("\\s+", " ").trim();
    }

    // Busca en la lista M3U el canal que corresponde a la senal del partido.
    public static String find(String signal, Map<String, String> streams) {
        String target = clean(signal);
        if (target.length() < 3 || streams == null || streams.isEmpty()) {
            return null;
        }

        String bestKey = null;
        int bestDiff = Integer.MAX_VALUE;

        for (String key : streams.keySet()) {
            String candidate = clean(key);
            if (candidate.length() < 3) {
                continue;
            }
            if (!candidate.equals(target) && !wordsInside(target, candidate) && !wordsInside(candidate, target)) {
                continue;
            }
            int diff = Math.abs(candidate.length() - target.length());
            if (diff < bestDiff) {
                bestDiff = diff;
                bestKey = key;
            }
        }

        return bestKey == null ? null : streams.get(bestKey);
    }

    private static boolean wordsInside(String inner, String outer) {
        String[] words = inner.split(" ");
        if (words.length == 0) {
            return false;
        }
        for (String word : words) {
            if (word.length() < 3 || !outer.contains(word)) {
                return false;
            }
        }
        return true;
    }
}
