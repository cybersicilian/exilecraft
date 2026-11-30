package com.cybersicilian.exile.rules.keys;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/**
 * Who gets a shared key. Every binding live right now claims its key (and modifier); on each key the claims with the
 * highest priority win and the rest stay quiet. A binding with no rule claims at priority 0, so any rule that applies
 * beats the plain default, and the default comes back the moment the rule stops applying (put the chisel away and R
 * is the spell wheel again). Equal claims all win, as in vanilla: that is a real clash, and the pack's checker
 * refuses it.
 */
public final class KeyArbiter {
    public static final String UNBOUND = "key.keyboard.unknown";

    /** One binding's claim this tick: its current key and modifier, its rule's priority, and whether it is live. */
    public record Claim(String binding, String key, String modifier, int priority, boolean live) {}

    private KeyArbiter() {}

    public static Set<String> winners(Collection<Claim> claims) {
        Map<String, Integer> top = new HashMap<>();
        for (Claim c : claims) {
            if (c.live() && !UNBOUND.equals(c.key())) top.merge(slot(c), c.priority(), Math::max);
        }
        Set<String> out = new HashSet<>();
        for (Claim c : claims) {
            if (!c.live()) continue;
            if (UNBOUND.equals(c.key()) || c.priority() >= top.get(slot(c))) out.add(c.binding());
        }
        return out;
    }

    private static String slot(Claim c) {
        return c.key() + "|" + c.modifier();
    }
}
