package com.canchatv.nativeapp;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;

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

    // Quita la calidad (HD, FHD, HDR...) y une "B4R" con "BAR".
    private static String clean(String value) {
        String text = normalize(value);
        text = text.replace("b4r", "bar");
        text = text.replaceAll("\\b(fhd|uhd|hd|sd|4k|8k|hdr|hevc|h265|h264|1080p|720p)\\b", " ");
        return text.replaceAll("\\s+", " ").trim();
    }

    // Calidad alta: entre varias senales iguales se queda la ultima que la tenga.
    private static boolean hasHd(String value) {
        return normalize(value).matches(".*\\b(fhd|uhd|hd|4k|hdr)\\b.*");
    }

    private static List<String> words(String value) {
        List<String> list = new ArrayList<>();
        for (String word : clean(value).split(" ")) {
            if (!word.isEmpty()) {
                list.add(word);
            }
        }
        return list;
    }

    private static boolean inside(List<String> inner, List<String> outer) {
        return !inner.isEmpty() && outer.containsAll(inner);
    }

    // Devuelve el canal de la lista M3U que corresponde al partido, o null si no esta.
    public static Channel match(String signal, List<Channel> channels) {
        List<String> target = words(signal);
        if (target.isEmpty() || channels == null || channels.isEmpty()) {
            return null;
        }

        Channel exact = null;
        Channel partial = null;

        for (Channel channel : channels) {
            if (channel == null || channel.url == null || channel.url.isEmpty()) {
                continue;
            }
            List<String> candidate = words(channel.name);
            if (candidate.isEmpty()) {
                continue;
            }

            boolean same = candidate.equals(target);
            if (!same && !inside(candidate, target) && !inside(target, candidate)) {
                continue;
            }

            Channel current = same ? exact : partial;
            if (current == null || hasHd(channel.name) || !hasHd(current.name)) {
                if (same) {
                    exact = channel;
                } else {
                    partial = channel;
                }
            }
        }

        return exact != null ? exact : partial;
    }

    public static String find(String signal, List<Channel> channels) {
        Channel channel = match(signal, channels);
        return channel == null ? null : channel.url;
    }
}
