package com.cybersicilian.exile_wilderness.world.wayworks;

import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/** World(seed).rng("relief").getrandbits(32), once at world load.
 * Python seeds MT19937 from the string followed by its SHA-512 digest,
 * interpreted as an unsigned big-endian integer in least-significant-word order.
 */
final class ReliefSeed {
    private ReliefSeed() {}

    static int key(long seed) {
        return key(seed, "relief");
    }

    static int key(long seed, String field) {
        byte[] label = (seed + "/" + field).getBytes(StandardCharsets.US_ASCII);
        byte[] digest;
        try {
            digest = MessageDigest.getInstance("SHA-512").digest(label);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
        BigInteger value = new BigInteger(1, label).shiftLeft(512).or(new BigInteger(1, digest));
        int[] words = new int[(value.bitLength() + 31) / 32];
        for (int i = 0; i < words.length; i++, value = value.shiftRight(32)) words[i] = value.intValue();

        int[] state = new int[624];
        state[0] = 19650218;
        for (int i = 1; i < state.length; i++) state[i] = 1812433253 * mix(state[i - 1]) + i;
        int index = 1;
        for (int n = 0; n < state.length; n++) {
            int j = n % words.length;
            state[index] = (state[index] ^ (mix(state[index - 1]) * 1664525)) + words[j] + j;
            if (++index == state.length) {
                state[0] = state[index - 1];
                index = 1;
            }
        }
        for (int n = 1; n < state.length; n++) {
            state[index] = (state[index] ^ (mix(state[index - 1]) * 1566083941)) - index;
            if (++index == state.length) {
                state[0] = state[index - 1];
                index = 1;
            }
        }
        // Only the first twist and tempered word are needed.
        int y = 0x80000000 | state[1];
        int first = state[397] ^ (y >>> 1) ^ ((y & 1) == 0 ? 0 : 0x9908b0df);
        first ^= first >>> 11;
        first ^= (first << 7) & 0x9d2c5680;
        first ^= (first << 15) & 0xefc60000;
        return first ^ (first >>> 18);
    }

    private static int mix(int x) {
        return x ^ (x >>> 30);
    }
}
