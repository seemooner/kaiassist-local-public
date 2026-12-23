package io.github.seemooner.kaiassistlocal;

import java.io.*;
import java.util.Arrays;

final class PhotoBytes {
    static final int LIMIT = 16 * 1024 * 1024;

    static byte[] read(InputStream input, int limit) throws IOException {
        if (input == null || limit <= 0 || limit > LIMIT) throw new IOException();
        byte[] data = new byte[Math.min(limit,65536)];
        int used = 0;
        while (used < limit) {
            if (used == data.length) data = Arrays.copyOf(data,Math.min(limit,used*2));
            int count = input.read(data,used,data.length-used);
            if (count < 0) break;
            if (count == 0) throw new IOException();
            used += count;
        }
        if (used == 0 || (used == limit && input.read() != -1)) throw new IOException();
        return used == data.length ? data : Arrays.copyOf(data,used);
    }
}
