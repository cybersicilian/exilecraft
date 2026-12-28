package com.cybersicilian.exile_tinkers.forge.client;

import com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest.Deed;
import com.cybersicilian.exile.rules.artifact.HeirloomPower;
import com.cybersicilian.exile.rules.artifact.HeirloomStyle;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

/** Test the client pixel code against gear_masks.py rows without booting the game. */
public final class CheckGear {
    private static boolean[] mask(String bits) {
        boolean[] pixels = new boolean[bits.length()];
        for (int i = 0; i < bits.length(); i++) pixels[i] = bits.charAt(i) == '1';
        return pixels;
    }

    private static int[] draw(String id, HeirloomStyle style, Wear wear, boolean[] pixels) {
        var art = new GearEtching(id, style, wear);
        int[] result = pixels.length == 0 ? art.badge() : art.inlay(pixels, (int) Math.sqrt(pixels.length));
        boolean visible = false;
        for (int i = 0; i < result.length; i++) {
            if (result[i] == 0) continue;
            if (pixels.length > 0 && !pixels[i]) throw new AssertionError("escaped mask " + id);
            visible = true;
        }
        if (!visible) throw new AssertionError("blank " + id);
        return result;
    }

    private static void unique(Map<String, String> prints, String item, Wear wear, int[] artwork) {
        String previous = prints.put(wear + Arrays.toString(artwork), item);
        if (previous != null) throw new AssertionError("identical " + wear + ": " + previous + " and " + item);
    }

    private static int[] difference(int[] base, int[] aged) {
        int[] result = aged.clone();
        for (int i = 0; i < base.length; i++) if (base[i] == aged[i]) result[i] = 0;
        return result;
    }

    public static void main(String[] args) throws Exception {
        var prints = new HashMap<String, String>();
        var wearOnly = new HashMap<String, String>();
        var rolls = new ArrayList<HeirloomStyle>();
        for (var power : HeirloomPower.values()) {
            rolls.add(HeirloomStyle.roll(3726, new HeirloomPower.Roll(power, Optional.empty())));
            for (var deed : Deed.values())
                rolls.add(HeirloomStyle.roll(3726, new HeirloomPower.Roll(power, Optional.of(deed))));
        }
        int minimum = Integer.MAX_VALUE;
        int count = 0, badges = 0, checks = 0, least = Integer.MAX_VALUE;
        for (String line : Files.readAllLines(Path.of(args[0]))) {
            String[] cols = line.split("\\t");
            String id = cols[0];
            boolean badge = cols[2].equals("-");
            boolean[] pixels = mask(badge ? "" : cols[2]);
            if (badge) badges++;
            count++;
            var looks = new HashSet<Integer>();
            for (int i = 0; i < rolls.size(); i++) {
                var style = rolls.get(i);
                int[][] states = new int[Wear.values().length][];
                for (Wear wear : Wear.values()) {
                    int[] actual = draw(id, style, wear, pixels);
                    for (int[] other : states) {
                        if (Arrays.equals(actual, other)) throw new AssertionError(id + " collapsed " + wear + " at " + i);
                    }
                    states[wear.ordinal()] = actual;
                    if (wear == Wear.FINE) looks.add(Arrays.hashCode(actual));
                    if (i == 0) {
                        unique(prints, id, wear, actual);
                        if (wear != Wear.FINE) unique(wearOnly, id, wear, difference(states[Wear.FINE.ordinal()], actual));
                        if (!Arrays.equals(actual, draw(id, style, wear, pixels))) throw new AssertionError("unstable " + id);
                    }
                    if (wear != Wear.FINE) {
                        int changed = 0;
                        for (int j = 0; j < actual.length; j++)
                            if (actual[j] != states[Wear.FINE.ordinal()][j]) changed++;
                        minimum = Math.min(minimum, changed);
                    }
                    checks++;
                }
            }
            least = Math.min(least, looks.size());
        }
        if (minimum < 3) throw new AssertionError("Only " + minimum + " pixels of wear");
        if (count == 0 || least < 16) throw new AssertionError("Insufficient gear or variation");
        System.out.printf("%d definitions (%d seals), %d rolls, %d renders, at least %d distinct fine designs per host, minimum %d wear pixels%n",
                count, badges, rolls.size(), checks, least, minimum);
    }
}
