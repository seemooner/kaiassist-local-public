package io.github.seemooner.kaiassistlocal;

import java.util.*;

final class ErrorHistory {
    enum Kind {
        VOICE("助手启动失败"), SEARCH("画圈搜索请求失败"), PHOTO("图片读取失败");
        final String label;
        Kind(String label) { this.label = label; }
    }

    // Canonical ASCII only. Never persist caller-supplied text or exception messages.
    static String update(String stored, long now, Kind extra) {
        if (now < 0) return "";
        if (stored == null || stored.length() > 4096) stored = "";
        String[] lines = (stored + (extra == null ? "" : now + ":" + extra.name() + "\n")).split("\n");
        long[] times = new long[lines.length];
        int[] sizes = new int[lines.length];
        for (int i=0; i<lines.length; i++) {
            String line = lines[i];
            if (!line.matches("[0-9]{1,19}:(VOICE|SEARCH|PHOTO)")) continue;
            try {
                times[i] = Long.parseLong(line.substring(0,line.indexOf(':')));
                sizes[i] = line.length()+1;
            } catch (NumberFormatException invalid) { /* Discard invalid timestamp. */ }
        }
        boolean[] keep = RetentionPolicy.keep(now,times,sizes);
        StringBuilder out = new StringBuilder();
        for (int i=Math.max(0,lines.length-128);i<lines.length;i++)
            if (keep[i]) out.append(lines[i]).append('\n');
        return out.toString();
    }
}
