package dev.shipsafe.evaluator;

import java.nio.charset.StandardCharsets;

/**
 * Puts a user into a fixed bucket 0..9999 for a flag.
 * Same flag + salt + user always gives the same bucket, on every server and in the JS SDK.
 * Uses MurmurHash3 (x86, 32-bit, seed 0): fast, spreads values evenly, not for security.
 */
public final class Bucketer {

    public static final int BUCKETS = 10_000;

    private Bucketer() {}

    public static int bucket(String flagKey, String salt, String userId) {
        long hash = murmur3(flagKey + ":" + salt + ":" + userId) & 0xFFFFFFFFL; // unsigned 32-bit
        return (int) (hash % BUCKETS);
    }

    /** MurmurHash3 x86_32 of the UTF-8 bytes of the text, seed 0. */
    static int murmur3(String text) {
        byte[] data = text.getBytes(StandardCharsets.UTF_8);
        final int c1 = 0xcc9e2d51, c2 = 0x1b873593;
        int h = 0;
        int blocks = data.length / 4;

        for (int i = 0; i < blocks; i++) {
            int k = (data[i * 4] & 0xff) | (data[i * 4 + 1] & 0xff) << 8
                    | (data[i * 4 + 2] & 0xff) << 16 | (data[i * 4 + 3] & 0xff) << 24;
            k *= c1;
            k = Integer.rotateLeft(k, 15);
            k *= c2;
            h ^= k;
            h = Integer.rotateLeft(h, 13);
            h = h * 5 + 0xe6546b64;
        }

        int k = 0;
        int tail = blocks * 4;
        switch (data.length & 3) {
            case 3: k ^= (data[tail + 2] & 0xff) << 16;
            case 2: k ^= (data[tail + 1] & 0xff) << 8;
            case 1: k ^= (data[tail] & 0xff);
                k *= c1;
                k = Integer.rotateLeft(k, 15);
                k *= c2;
                h ^= k;
        }

        h ^= data.length;
        h ^= h >>> 16;
        h *= 0x85ebca6b;
        h ^= h >>> 13;
        h *= 0xc2b2ae35;
        h ^= h >>> 16;
        return h;
    }
}
