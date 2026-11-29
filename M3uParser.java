package com.canchatv.nativeapp;

import java.util.ArrayList;
import java.util.List;

public class M3uParser {

    public static List<Channel> parse(String body) {
        List<Channel> channels = new ArrayList<>();
        if (body == null) {
            return channels;
        }

        String[] lines = body.split("\\r?\\n");
        String name = "";
        String logo = "";

        for (int i = 0; i < lines.length; i += 1) {
            String line = lines[i].trim();
            if (line.isEmpty()) {
                continue;
            }

            if (line.startsWith("#EXTINF")) {
                name = nameOf(line);
                logo = attribute(line, "tvg-logo");
                continue;
            }

            if (line.startsWith("#")) {
                continue;
            }

            if (line.startsWith("http")) {
                String label = name.isEmpty() ? line.substring(line.lastIndexOf('/') + 1) : name;
                channels.add(new Channel(label, logo, line));
            }

            name = "";
            logo = "";
        }

        return channels;
    }

    private static String nameOf(String line) {
        int comma = line.indexOf(',');
        if (comma == -1 || comma == line.length() - 1) {
            return "";
        }
        return line.substring(comma + 1).trim();
    }

    private static String attribute(String line, String key) {
        String needle = key + "=\"";
        int start = line.indexOf(needle);
        if (start == -1) {
            return "";
        }
        start += needle.length();
        int end = line.indexOf('"', start);
        if (end == -1) {
            return "";
        }
        return line.substring(start, end);
    }
}
