package com.cybersicilian.exile.rules.spellcraft;

import java.util.*;
import static com.cybersicilian.exile.rules.spellcraft.School.*;
import static com.cybersicilian.exile.rules.spellcraft.SchoolTree.Gift.*;

/** The same table drives the in-game tree and server-side activation. */
public record SchoolTree(Gift root, Path first, Path second, Gift crown) {
    public enum Gift {
        SPEED("Speed"), HASTE("Haste"), LEAP("Jump Boost"), GLIDE("Slow Falling"),
        GUARD("Resistance"), MIGHT("Strength"), MEND("Regeneration"), SHELL("Absorption"),
        SIGHT("Night Vision"), VEIL("Invisibility"), GILLS("Water Breathing"), EMBER("Fire Resistance"),
        THAW("Thaw and extinguish yourself"), PURIFY("Remove poison and wither"),
        REVEAL("Reveal nearby monsters"), BIND("Slow nearby monsters"), DRAIN("Weaken nearby monsters"),
        RALLY("Regenerate nearby teammates"), CLEANSE("Clear blindness and darkness"),
        FORTIFY("Resistance II"), SURGE("Speed II"), INDUSTRY("Haste II"), RENEW("Regeneration II"),
        BULWARK("Absorption II"), FURY("Strength II"), STASIS("Slowness IV on nearby monsters");

        public final String label;
        Gift(String label) { this.label = label; }
    }

    public record Path(String name, Gift adept, Gift expert) {}
    public record Link(String name, School left, School right, Gift gift) {
        public boolean matches(Mastery mastery, Set<School> tags) {
            return tags.contains(left) && tags.contains(right)
                    && mastery.rank(left).compareTo(Mastery.Rank.ADEPT) >= 0
                    && mastery.rank(right).compareTo(Mastery.Rank.ADEPT) >= 0;
        }
    }

    public static SchoolTree of(School school) {
        return switch (school) {
            case EVOCATION -> new SchoolTree(LEAP, new Path("Gale", GLIDE, SPEED), new Path("Force", MIGHT, BIND), BULWARK);
            case LIGHTNING -> new SchoolTree(SPEED, new Path("Flash", LEAP, VEIL), new Path("Conductor", HASTE, REVEAL), SURGE);
            case ICE -> new SchoolTree(THAW, new Path("Glacier", GUARD, SHELL), new Path("Rime", BIND, GILLS), STASIS);
            case NATURE -> new SchoolTree(GILLS, new Path("Briar", BIND, DRAIN), new Path("Bloom", PURIFY, MEND), RALLY);
            case HOLY -> new SchoolTree(CLEANSE, new Path("Mercy", MEND, RALLY), new Path("Vigil", REVEAL, SHELL), FORTIFY);
            case FIRE -> new SchoolTree(EMBER, new Path("Cinder", SPEED, HASTE), new Path("Forge", GUARD, MIGHT), FURY);
            case BLOOD -> new SchoolTree(MEND, new Path("Pulse", SPEED, REVEAL), new Path("Pact", DRAIN, MIGHT), RENEW);
            case ELDRITCH -> new SchoolTree(SIGHT, new Path("Omen", REVEAL, DRAIN), new Path("Shroud", VEIL, CLEANSE), STASIS);
            case ENDER -> new SchoolTree(GLIDE, new Path("Rift", LEAP, SPEED), new Path("Void", VEIL, SIGHT), BULWARK);
            case ARTIFICE -> new SchoolTree(HASTE, new Path("Miner", SIGHT, GILLS), new Path("Builder", GLIDE, GUARD), INDUSTRY);
        };
    }

    public static final List<Link> LINKS = List.of(
            new Link("Thermal Shock", FIRE, ICE, DRAIN),
            new Link("Permafrost", ICE, ARTIFICE, EMBER),
            new Link("Clockwork", ARTIFICE, LIGHTNING, FORTIFY),
            new Link("Living Current", LIGHTNING, NATURE, RENEW),
            new Link("Sanctuary", NATURE, HOLY, BULWARK),
            new Link("Redemption", HOLY, BLOOD, PURIFY),
            new Link("Night Pact", BLOOD, ELDRITCH, FURY),
            new Link("Event Horizon", ELDRITCH, ENDER, FORTIFY),
            new Link("Folded Gust", ENDER, EVOCATION, SURGE),
            new Link("Blast Wave", EVOCATION, FIRE, REVEAL));

    public List<Gift> unlocked(Mastery.Rank rank, boolean alternate) {
        Path path = alternate ? second : first;
        return List.of(root, path.adept, path.expert, crown).subList(0, rank.ordinal());
    }

    /** A matching function extends timed perks by two seconds. Instant effects have no timer. */
    public static int duration(Gift gift, SpellTags tags) {
        String affinity = switch (gift) {
            case SPEED, SURGE, LEAP, GLIDE, VEIL -> "movement";
            case SHELL, BULWARK, GUARD, FORTIFY, EMBER -> "ward";
            case MEND, RENEW -> "healing";
            case BIND, STASIS, DRAIN, REVEAL -> "control";
            case MIGHT, FURY -> "attack";
            case RALLY -> "summon";
            case HASTE, INDUSTRY, GILLS, SIGHT -> "utility";
            case THAW, PURIFY, CLEANSE -> "";
        };
        int base = switch (gift) {
            case BIND, STASIS, DRAIN, REVEAL -> 80;
            case SIGHT -> 320;
            case THAW, PURIFY, CLEANSE -> 0;
            default -> 120;
        };
        return base + (affinity.equals(tags.function()) ? 40 : 0);
    }

    public static Set<Gift> active(Mastery mastery, SpellTags tags, Set<School> alternate) {
        var result = EnumSet.noneOf(Gift.class);
        for (School school : tags.schools())
            result.addAll(of(school).unlocked(mastery.rank(school), alternate.contains(school)));
        for (Link link : LINKS) if (link.matches(mastery, tags.schools())) result.add(link.gift);
        return result;
    }
}
