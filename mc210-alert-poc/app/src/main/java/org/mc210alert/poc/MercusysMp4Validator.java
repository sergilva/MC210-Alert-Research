package org.mc210alert.poc;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;

/** Conservative ISO-BMFF/MP4 sanity check, not a full media decoder. */
public final class MercusysMp4Validator {
    private static final int MAX_ATOM_SCAN = 64 * 1024 * 1024;
    private MercusysMp4Validator() {}

    public static boolean isPlausibleMp4(InputStream raw) throws IOException {
        if (raw == null) return false;
        BufferedInputStream in = new BufferedInputStream(raw, 64 * 1024);
        byte[] head = new byte[12];
        if (readFully(in, head) != head.length || !ascii(head, 4, "ftyp")) return false;

        byte[] window = new byte[4];
        int count = 0, total = 0, value;
        boolean moov = false, mdat = false;
        while ((value = in.read()) != -1 && total++ < MAX_ATOM_SCAN) {
            window[count & 3] = (byte) value;
            count++;
            if (count >= 4) {
                int a = window[(count - 4) & 3] & 0xff;
                int b = window[(count - 3) & 3] & 0xff;
                int c = window[(count - 2) & 3] & 0xff;
                int d = window[(count - 1) & 3] & 0xff;
                if (a == 'm' && b == 'o' && c == 'o' && d == 'v') moov = true;
                if (a == 'm' && b == 'd' && c == 'a' && d == 't') mdat = true;
                if (moov && mdat) return true;
            }
        }
        return false;
    }

    private static int readFully(InputStream in, byte[] data) throws IOException {
        int offset = 0, n;
        while (offset < data.length && (n = in.read(data, offset, data.length - offset)) > 0) offset += n;
        return offset;
    }

    private static boolean ascii(byte[] bytes, int offset, String value) {
        if (offset < 0 || offset + value.length() > bytes.length) return false;
        for (int i = 0; i < value.length(); i++)
            if (bytes[offset + i] != (byte) value.charAt(i)) return false;
        return true;
    }
}
