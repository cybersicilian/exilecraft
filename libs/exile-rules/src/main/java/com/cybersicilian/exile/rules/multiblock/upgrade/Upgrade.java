package com.cybersicilian.exile.rules.multiblock.upgrade;

/**
 * One upgrade block as the pack's table lists it: its kind ({@code speed}, {@code efficiency}, ...), the act of its
 * grade (Ian, 2026-12-05: per-act grades, Oritech's own blocks being the Act 7 grade) and what it adds.
 */
public record Upgrade(String kind, int act, UpgradeEffect effect) {
    public Upgrade {
        if (kind.isBlank()) throw new IllegalArgumentException("upgrade needs a kind");
        if (act < 0 || act > 10) throw new IllegalArgumentException("upgrade act must be 0 to 10");
    }
}
