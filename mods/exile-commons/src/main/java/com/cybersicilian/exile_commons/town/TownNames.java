package com.cybersicilian.exile_commons.town;

import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Settler names for towns the world founds on its own (a village whose people turned townsfolk): a first part and a
 * second, Ashford, Brackholm, Wethermere. Seeded, so the same place always gets the same name, and never one already
 * in use. No Minecraft types.
 */
public final class TownNames {
    static final List<String> FIRST = List.of("Ash", "Brack", "Wether", "Cold", "Thorn", "Fen", "Marl", "Hollin",
            "Stan", "Elder", "Rook", "Kettle", "Wynd", "Harrow", "Oak", "Salt", "Mill", "Bram", "Cinder", "Dun", "Grey",
            "Heron", "Lark", "Mere", "Pike", "Rush", "Sedge", "Tarn", "Wick", "Yarrow");
    static final List<String> SECOND = List.of("ford", "holm", "mere", "stead", "wick", "by", "ton", "ham", "well",
            "field", "thorpe", "combe", "ley", "bridge", "cross", "fold", "worth", "hythe");

    private TownNames() {
    }

    public static String pick(long seed, Collection<String> taken) {
        Set<String> used = taken.stream().map(n -> n.toLowerCase(Locale.ROOT)).collect(Collectors.toSet());
        int combos = FIRST.size() * SECOND.size();
        int start = (int) Math.floorMod(seed * 0x9E3779B97F4A7C15L >>> 11, (long) combos);
        for (int i = 0; i < combos; i++) {
            int k = (start + i * 7919) % combos; // a stride coprime with the table walks every pair once
            String name = join(FIRST.get(k / SECOND.size()), SECOND.get(k % SECOND.size()));
            if (!used.contains(name.toLowerCase(Locale.ROOT))) return name;
        }
        return "New " + FIRST.get(start % FIRST.size()) + SECOND.get(0) + " " + (used.size() + 1);
    }

    /** Joins the parts, dropping a doubled letter at the seam (Mill + ley = Milley, not Millley). */
    static String join(String a, String b) {
        if (a.toLowerCase(Locale.ROOT).endsWith(b.substring(0, 1)) && a.length() > 1
                && a.charAt(a.length() - 1) == a.charAt(a.length() - 2)) {
            return a + b.substring(1);
        }
        return a + b;
    }
}
