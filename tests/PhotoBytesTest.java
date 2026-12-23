package io.github.seemooner.kaiassistlocal;

import java.io.*;
import java.util.Arrays;

public final class PhotoBytesTest {
    public static void main(String[] args) throws IOException {
        for (int size : new int[]{1,65535,65536,65537,100000}) {
            byte[] source = new byte[size];
            source[size-1] = 42;
            byte[] result = PhotoBytes.read(new ByteArrayInputStream(source),100000);
            assert Arrays.equals(result,source);
            source[size-1] = 0;
            assert result[size-1] == 42;
        }
        for (int size : new int[]{0,101}) {
            try {
                PhotoBytes.read(new ByteArrayInputStream(new byte[size]),100);
                throw new AssertionError();
            } catch (IOException expected) { }
        }
        System.out.println("Photo snapshot size and identity checks passed");
    }
}
