package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A character's progress (Skills and perks tab): skill XP on the RuneScape curve, the one character level fed by
 * skill level-ups, perks taken, attribute picks, feats, the background, Legendary skills and firsts. Every character
 * level past the first gives one perk point and one attribute pick; every tenth gives a feat. Nothing temporarily
 * boosts a skill level (third draft: dishes carry table effects, flasks carry combat verbs). Pure state and rules;
 * Exile Core keeps one per player and saves it.
 */
public final class Progress {
    /** What a skill XP gain did. {@code skillLevels} lists each new level reached (usually none or one). */
    public record Gain(Skill skill, long xp, List<Integer> skillLevels, int characterLevelsGained) {
        public boolean leveled() { return !skillLevels.isEmpty(); }
    }

    private final EnumMap<Skill, Long> xp = new EnumMap<>(Skill.class);
    private final EnumMap<Skill, Integer> legendary = new EnumMap<>(Skill.class);
    private final EnumMap<Attribute, Integer> attributes = new EnumMap<>(Attribute.class);
    private final Set<String> perks = new LinkedHashSet<>();
    private final Set<String> feats = new LinkedHashSet<>();
    private final Set<String> firsts = new HashSet<>();
    private double characterXp;
    private String background;
    private boolean flawBoughtOff;

    // --- skills ---

    public long xp(Skill s) { return xp.getOrDefault(s, 0L); }

    /** The level, 1..99. Nothing boosts it. */
    public int level(Skill s) { return XpCurve.levelForXp(xp(s)); }

    /** Adds skill XP; each skill level reached gives character XP equal to the new level. */
    public Gain addXp(Skill s, long amount) {
        if (amount <= 0) return new Gain(s, 0, List.of(), 0);
        int before = level(s);
        xp.merge(s, amount, Long::sum);
        return afterGain(s, amount, before);
    }

    /** Raises a skill one level directly (a treatise, read once): bypasses the multiplier and calories. */
    public Gain grantLevel(Skill s) {
        int before = level(s);
        if (before >= XpCurve.MAX_LEVEL) return new Gain(s, 0, List.of(), 0);
        long need = XpCurve.xpForLevel(before + 1) - xp(s);
        xp.put(s, XpCurve.xpForLevel(before + 1));
        return afterGain(s, need, before);
    }

    private Gain afterGain(Skill s, long amount, int before) {
        int after = level(s);
        List<Integer> reached = new ArrayList<>();
        int charBefore = characterLevel();
        for (int l = before + 1; l <= after; l++) {
            reached.add(l);
            characterXp += CharacterLevel.xpForSkillLevelUp(l);
        }
        return new Gain(s, amount, List.copyOf(reached), characterLevel() - charBefore);
    }

    /** The grid ring cap at this skill's stations, from the base level. */
    public int ringCap(Skill s) { return SkillRules.ringCap(level(s)); }

    // --- character level, points, attributes and feats ---

    public double characterXp() { return characterXp; }

    public int characterLevel() { return CharacterLevel.levelForXp(characterXp); }

    /** One perk point per character level past the first. */
    public int perkPointsEarned() { return characterLevel() - 1; }

    /** Points spent: one per branch node taken (roots are free), plus a bought-off flaw. */
    public int perkPointsSpent() {
        int spent = 0;
        for (String id : perks) if (!isRootId(id)) spent++;
        return spent + (flawBoughtOff ? Perks.FLAW_BUYOFF_POINTS : 0);
    }

    private static boolean isRootId(String id) { return id.endsWith(".root"); }

    public int perkPointsFree() { return perkPointsEarned() - perkPointsSpent(); }

    public int attribute(Attribute a) { return attributes.getOrDefault(a, 0); }

    public int attributePicksFree() {
        return characterLevel() - 1 - attributes.values().stream().mapToInt(Integer::intValue).sum();
    }

    /** Spends an attribute pick. Attributes are permanent. */
    public boolean pickAttribute(Attribute a) {
        if (attributePicksFree() <= 0) return false;
        attributes.merge(a, 1, Integer::sum);
        return true;
    }

    /** Feats earned so far: one per ten character levels. */
    public int featsEarned() { return Feats.earned(characterLevel()); }

    public int featsFree() { return featsEarned() - feats.size(); }

    public boolean hasFeat(String id) { return feats.contains(id); }

    public Set<String> feats() { return Collections.unmodifiableSet(feats); }

    /**
     * Takes a feat from the list {@code known} (the feats table's ids). Feats are permanent: nothing refunds them.
     */
    public Feats.TakeResult takeFeat(String id, Collection<String> known) {
        if (id == null || !known.contains(id)) return Feats.TakeResult.UNKNOWN;
        if (feats.contains(id)) return Feats.TakeResult.ALREADY_TAKEN;
        if (featsFree() <= 0) return Feats.TakeResult.NONE_FREE;
        feats.add(id);
        return Feats.TakeResult.OK;
    }

    public int limbHealthBonus() { return sum(a -> a.limbHealth); }
    public int staminaBonus() { return sum(a -> a.stamina); }
    public int carryBonus() { return sum(a -> a.carry); }
    public int manaBonus() { return sum(a -> a.mana); }
    public int resonanceBonus() { return sum(a -> a.resonance); }

    /**
     * What the picks add to the body's one bar (#284): mana and Resonance capacity together, since the mana bar is
     * the Resonance the body holds (docs/progression/magic-roots.md, Hold).
     */
    public int focusCapacity() { return manaBonus() + resonanceBonus(); }

    private int sum(java.util.function.ToIntFunction<Attribute> f) {
        int total = 0;
        for (Map.Entry<Attribute, Integer> e : attributes.entrySet()) total += f.applyAsInt(e.getKey()) * e.getValue();
        return total;
    }

    // --- perks ---

    public boolean has(String nodeId) { return perks.contains(nodeId); }

    /** The perk node ids taken, roots included. */
    public Set<String> perks() { return Collections.unmodifiableSet(perks); }

    /** Whether the skill's free root is taken: it names the skill as one you're working at. */
    public boolean workingAt(Skill s) { return perks.contains(Perks.rootId(s)); }

    public Perks.TakeResult check(Perks.Node node) {
        return Perks.check(node, level(node.skill()), perks, perkPointsFree());
    }

    public Perks.TakeResult take(Perks.Node node) {
        Perks.TakeResult r = check(node);
        if (r == Perks.TakeResult.OK) perks.add(node.id());
        return r;
    }

    /** The flat bonus share for a skill (0..1): its level alone. */
    public double flatBonusScale(Skill s) { return FlatBonus.scale(level(s)); }

    /**
     * Clears a constellation and refunds its points (a Scribe's reset, or Legendary). Returns points refunded. Feats
     * and attribute picks are never refunded.
     */
    public int resetConstellation(Perks.Constellation c) {
        int refunded = 0;
        for (Perks.Node n : c.nodes()) {
            if (perks.remove(n.id())) refunded += n.cost();
        }
        return refunded;
    }

    // --- Legendary ---

    public int legendary(Skill s) { return legendary.getOrDefault(s, 0); }

    public boolean canMakeLegendary(Skill s) { return level(s) >= XpCurve.MAX_LEVEL; }

    /** At 99: back to 15, perk points refunded, a star kept. Character XP already earned stays. */
    public boolean makeLegendary(Skill s, Perks.Constellation c) {
        if (!canMakeLegendary(s) || c.skill() != s) return false;
        resetConstellation(c);
        xp.put(s, XpCurve.xpForLevel(SkillRules.LEGENDARY_RESET_LEVEL));
        legendary.merge(s, 1, Integer::sum);
        return true;
    }

    // --- background ---

    public String background() { return background; }

    /** Picks the background once: its two skills start at level 5 (no character XP for the head start). */
    public boolean chooseBackground(Background b) {
        if (background != null) return false;
        background = b.id();
        for (Skill s : b.headStart()) {
            long start = XpCurve.xpForLevel(SkillRules.HEAD_START_LEVEL);
            if (xp(s) < start) xp.put(s, start);
        }
        return true;
    }

    public boolean flawBoughtOff() { return flawBoughtOff; }

    public boolean buyOffFlaw() {
        if (background == null || flawBoughtOff || perkPointsFree() < Perks.FLAW_BUYOFF_POINTS) return false;
        flawBoughtOff = true;
        return true;
    }

    // --- firsts ---

    /** Records a first (e.g. "make:minecraft:bread"); returns 5 the first time, then 1. */
    public double first(String key) { return firsts.add(key) ? SkillRules.FIRST_MULTIPLIER : 1.0; }

    public boolean seen(String key) { return firsts.contains(key); }

    public Set<String> firsts() { return Collections.unmodifiableSet(firsts); }

    // --- restore (persistence) ---

    public void restoreXp(Skill s, long v) { xp.put(s, Math.max(0, v)); }
    public void restoreLegendary(Skill s, int v) { if (v > 0) legendary.put(s, v); }
    public void restoreAttribute(Attribute a, int v) { if (v > 0) attributes.put(a, v); }
    /** Restores a taken perk node (older saves stored ranks; any rank above zero counts as taken). */
    public void restorePerk(String id) { perks.add(id); }
    public void restoreFeat(String id) { feats.add(id); }
    public void restoreFirst(String key) { firsts.add(key); }
    public void restoreCharacterXp(double v) { characterXp = Math.max(0, v); }
    public void restoreBackground(String id, boolean flawOff) { background = id; flawBoughtOff = flawOff; }
}
