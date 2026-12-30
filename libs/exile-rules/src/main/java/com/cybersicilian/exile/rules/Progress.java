package com.cybersicilian.exile.rules;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.random.RandomGenerator;

/**
 * A character's progress (Skills and perks tab): skill XP on the RuneScape curve, the one character level fed by
 * skill level-ups, perks taken, attribute raises from items, feats, the background, Legendary skills and firsts. Every
 * character level past the first deals one {@link Draft} offer (up to three perks or feats; keep one). Levels raise no
 * stat: an {@link Attribute} rises only when an item is taken in ({@link #raise}, Ian, 2026-12-09).
 * Skills stay unknown to the player until they first gain XP ({@link #discovered}). Nothing temporarily
 * boosts a skill level (third draft: dishes carry table effects, flasks carry combat verbs). Pure state and rules;
 * Exile Core keeps one per player and saves it.
 */
public final class Progress {
    /** What a skill XP gain did. {@code skillLevels} lists each new level reached (usually none or one). */
    public record Gain(Skill skill, long xp, List<Integer> skillLevels, int characterLevelsGained) {
        public boolean leveled() { return !skillLevels.isEmpty(); }
    }

    private final Map<Skill, Long> xp = new HashMap<>();
    private final Map<Skill, Integer> legendary = new HashMap<>();
    /** XP saved under a skill id no table defines now (a niche skill's file removed): kept and saved back, unused. */
    private final Map<String, Long> shelvedXp = new java.util.TreeMap<>();
    /** Raises taken in from items (a Mana Crystal), by attribute; never from levels. */
    private final EnumMap<Attribute, Integer> attributes = new EnumMap<>(Attribute.class);
    private final Set<String> perks = new LinkedHashSet<>();
    private final Set<String> feats = new LinkedHashSet<>();
    /** Feats taken at character creation (boons, docs/characters.md): they count as held but not as draft picks. */
    private final Set<String> boons = new LinkedHashSet<>();
    private final Set<String> forfeited = new LinkedHashSet<>();
    private final Set<String> firsts = new HashSet<>();
    private final Set<String> seen = new LinkedHashSet<>();
    private final List<String> offer = new ArrayList<>();
    private int draftsDone;
    private int draftCredit;
    /** Levels skills began at (a background's or a superskill's head start): worth no character XP until 99. */
    private final Map<Skill, Integer> starts = new HashMap<>();
    /** Character XP, worked out from the skills when first asked; negative when a skill has changed since. */
    private double characterXp = -1;
    private String background;
    private boolean flawBoughtOff;

    // --- skills ---

    public long xp(Skill s) { return xp.getOrDefault(s, 0L); }

    /** The level, 1..99. Nothing boosts it. */
    public int level(Skill s) { return XpCurve.levelForXp(xp(s)); }

    /** Adds skill XP; each skill level reached gives character XP equal to the new level. */
    public Gain addXp(Skill s, long amount) {
        if (amount <= 0) return new Gain(s, 0, List.of(), 0);
        return settle(s, xp(s) + amount);
    }

    /**
     * Raises a skill one level directly (a treatise, read once): bypasses the multiplier and calories. Nothing raises
     * a superskill but the skills under it.
     */
    public Gain grantLevel(Skill s) {
        int before = level(s);
        if (before >= XpCurve.MAX_LEVEL || s.isSuper()) return new Gain(s, 0, List.of(), 0);
        return settle(s, XpCurve.xpForLevel(before + 1));
    }

    /** Sets a skill's XP and says what that did to its level and the character's. */
    Gain settle(Skill s, long total) {
        long had = xp(s);
        int before = level(s), charBefore = characterLevel();
        put(s, total);
        List<Integer> reached = new ArrayList<>();
        for (int l = before + 1; l <= level(s); l++) reached.add(l);
        return new Gain(s, total - had, List.copyOf(reached), characterLevel() - charBefore);
    }

    private void put(Skill s, long v) {
        xp.put(s, v);
        characterXp = -1;
    }

    /** XP toward 99, for a superskill's share: never more than 99 takes, and all of it once Legendary. */
    long counted(Skill s) {
        long full = XpCurve.xpForLevel(XpCurve.MAX_LEVEL);
        return legendary(s) > 0 ? full : Math.min(xp(s), full);
    }

    /** Starts a skill at {@code level}, where it wasn't there already: worth no character XP until it is at 99. */
    void startAt(Skill s, int level) {
        if (xp(s) >= XpCurve.xpForLevel(level)) return;
        put(s, XpCurve.xpForLevel(level));
        starts.put(s, level);
        characterXp = -1;
    }

    /** Counts a skill's present level as the one it began at, so those levels give no character XP. */
    void markStart(Skill s) {
        if (level(s) <= 1) return;
        starts.put(s, level(s));
        characterXp = -1;
    }

    /** The level a skill began at, 1 for most. */
    public int start(Skill s) { return starts.getOrDefault(s, 1); }

    /** The grid ring cap at this skill's stations, from the base level. */
    public int ringCap(Skill s) { return SkillRules.ringCap(level(s)); }

    // --- character level, drafts, attributes and feats ---

    /**
     * What every skill has come to, {@link CharacterLevel#total} with all of them at 99. A Legendary skill counts as 99;
     * a bonus skill ({@link Skill#levelled} false) counts for nothing.
     */
    public double characterXp() {
        if (characterXp < 0) {
            double sum = 0;
            for (Skill s : xp.keySet()) {
                if (!s.levelled()) continue;   // a bonus skill (Social, Overachiever) gives no character XP
                sum += CharacterLevel.weight(s)   // its importance: rank 1 counts most (skill-importance.md)
                        * CharacterLevel.xpForSkill(start(s), !s.isSuper() && legendary(s) > 0 ? XpCurve.MAX_LEVEL : level(s));
            }
            characterXp = sum;
        }
        return characterXp;
    }

    public int characterLevel() { return CharacterLevel.levelForXp(characterXp(), characterTotal()); }

    /** What level 999 takes of this character: every levelled skill at 99, less the levels its skills began with. */
    public double characterTotal() {
        double left = CharacterLevel.total();
        for (Map.Entry<Skill, Integer> e : starts.entrySet()) if (e.getKey().levelled()) left -= CharacterLevel.weight(e.getKey()) * CharacterLevel.startXp(e.getValue());
        return left;
    }

    /** Offers earned: one per character level past the first, plus any credit (a reset refunds picks as offers). */
    public int draftsEarned() { return characterLevel() - 1 + draftCredit; }

    /** Offers already resolved (a card kept, or spent on the flaw). */
    public int draftsDone() { return draftsDone; }

    public int draftCredit() { return draftCredit; }

    /** Offers waiting to be dealt or chosen from. */
    public int draftsPending() { return Math.max(0, draftsEarned() - draftsDone); }

    /** The offer on the table, as {@link Draft.Card#key()}s; empty until {@link #deal} has been called for a pending offer. */
    public List<String> offer() { return Collections.unmodifiableList(offer); }

    /** Whether an offer is pending and none is on the table yet. */
    public boolean needsDeal() { return draftsPending() > 0 && offer.isEmpty(); }

    /** Every perk and feat card this player has been dealt, as keys. Taken cards stay in it. */
    public Set<String> seen() { return Collections.unmodifiableSet(seen); }

    /**
     * The perk and feat cards this character may be dealt now: branch nodes of {@code trees} by {@link Perks#eligible},
     * and untaken feats of {@code featIds} while {@link Feats#open} allows another.
     */
    public List<Draft.Card> eligible(Collection<Perks.Constellation> trees, Collection<String> featIds) {
        return eligible(trees, featIds, Set.of());
    }

    /** {@link #eligible} where {@code knackIds} are knacks: never dealt here, and not counted against the feat allowance. */
    public List<Draft.Card> eligible(Collection<Perks.Constellation> trees, Collection<String> featIds, Set<String> knackIds) {
        List<Draft.Card> out = new ArrayList<>();
        for (Perks.Constellation c : trees) {
            int lvl = level(c.skill());
            for (Perks.Node n : c.nodes()) if (Perks.eligible(n, lvl, perks)) out.add(new Draft.Card(Draft.Kind.PERK, n.id()));
        }
        if (Feats.open(characterLevel(), Feats.counted(feats, knackIds))) {
            for (String f : featIds) if (!knackIds.contains(f) && canGainFeat(f)) out.add(new Draft.Card(Draft.Kind.FEAT, f));
        }
        return out;
    }

    /** The knacks of {@code knackIds} this character hasn't taken, as feat cards ({@link Feats}). */
    public List<Draft.Card> knacks(Set<String> knackIds) {
        List<Draft.Card> out = new ArrayList<>();
        for (String k : knackIds) if (canGainFeat(k)) out.add(new Draft.Card(Draft.Kind.FEAT, k));
        out.sort(java.util.Comparator.comparing(Draft.Card::id));
        return out;
    }

    /**
     * Deals the next offer when one is pending and none is on the table (see {@link Draft#deal}); its perk and feat
     * cards become seen. Returns the offer on the table either way.
     */
    public List<String> deal(Collection<Perks.Constellation> trees, Collection<String> featIds, Set<String> worldPicked,
                             RandomGenerator rng) {
        return deal(trees, featIds, Set.of(), worldPicked, rng);
    }

    /**
     * {@link #deal} where knacks ({@code knackIds}, {@link Feats}) fill the slots too few perks and feats leave empty.
     * No stat cards: the pools grow from items ({@link #raise}).
     */
    public List<String> deal(Collection<Perks.Constellation> trees, Collection<String> featIds, Set<String> knackIds,
                             Set<String> worldPicked, RandomGenerator rng) {
        return deal(trees, featIds, knackIds, worldPicked, rng, card -> true);
    }

    /** Filter rewards before dealing, so an alternative that already granted the benefit leaves room for another card. */
    public List<String> deal(Collection<Perks.Constellation> trees, Collection<String> featIds, Set<String> knackIds,
                             Set<String> worldPicked, RandomGenerator rng, Predicate<Draft.Card> useful) {
        if (!needsDeal()) return offer();
        List<Draft.Card> eligible = eligible(trees, featIds, knackIds);
        eligible.removeIf(useful.negate());
        List<Draft.Card> filler = eligible.size() < Draft.PERKS ? knacks(knackIds).stream().filter(useful).toList() : List.of();
        for (Draft.Card c : Draft.deal(List.of(), Draft.STATS, eligible, filler, worldPicked, seen, rng)) {
            offer.add(c.key());
            seen.add(c.key());
        }
        return offer();
    }

    /** A legacy is its own one-card draft. Neither spend an earned pick nor overwrite an open offer. */
    public boolean inherit(Perks.Node node) {
        if (!node.capstone() || node.isRoot() || !offer.isEmpty() || perks.contains(node.id())) return false;
        String key = new Draft.Card(Draft.Kind.PERK,node.id()).key();
        draftCredit++;
        offer.add(key);
        seen.add(key);
        return true;
    }

    /** Keeps {@link Draft#PICKS} cards of the offer on the table: a perk or feat is taken. */
    public Draft.ChooseResult choose(List<String> keys) {
        if (draftsPending() <= 0) return Draft.ChooseResult.NOTHING_PENDING;
        Draft.ChooseResult r = Draft.check(offer, keys);
        if (r != Draft.ChooseResult.OK) return r;
        for (String k : keys) {
            Draft.Card c = Draft.Card.parse(k).orElseThrow();
            switch (c.kind()) {
                case ATTRIBUTE -> { }   // never dealt since 2026-12-09; restoreOffer drops old ones
                case PERK -> perks.add(c.id());
                case FEAT -> feats.add(c.id());
            }
        }
        draftsDone++;
        offer.clear();
        return r;
    }

    /** Raises of {@code a} taken in from items. */
    public int attribute(Attribute a) { return attributes.getOrDefault(a, 0); }

    /** Takes in one raise of {@code a} from an item (a Mana Crystal); false at {@link Attribute#MOST}, when the item is kept. */
    public boolean raise(Attribute a) {
        if (attribute(a) >= Attribute.MOST) return false;
        attributes.merge(a, 1, Integer::sum);
        return true;
    }

    public boolean hasFeat(String id) { return feats.contains(id) || boons.contains(id); }

    /** The feats taken at creation; {@link #hasFeat} counts them, the draft's feat allowance doesn't. */
    public Set<String> boons() { return Collections.unmodifiableSet(boons); }

    /** Takes a feat as a creation boon; false when it is already held. */
    public boolean takeBoon(String id) { return canGainFeat(id) && boons.add(id); }

    public boolean canGainFeat(String id) { return !hasFeat(id) && !forfeited.contains(id); }
    public Set<String> forfeited() { return Collections.unmodifiableSet(forfeited); }

    /** A permanent surrender is possible only for a creation boon the character still holds. */
    public boolean forfeitBoon(String id) {
        if (!boons.contains(id)) return false;
        restoreForfeit(id);
        return true;
    }

    public void restoreForfeit(String id) {
        if (id.isBlank()) return;
        forfeited.add(id);
        boons.remove(id);
        feats.remove(id);
        offer.remove(new Draft.Card(Draft.Kind.FEAT, id).key());
    }

    public Set<String> feats() { return Collections.unmodifiableSet(feats); }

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
        for (Map.Entry<Attribute, Integer> e : attributes.entrySet()) total += Attribute.points(e.getValue(), f.applyAsInt(e.getKey()));
        return total;
    }

    // --- perks ---

    public boolean has(String nodeId) { return perks.contains(nodeId); }

    /** The perk node ids taken. */
    public Set<String> perks() { return Collections.unmodifiableSet(perks); }

    /** Whether the player has found this skill: any XP in it (a background's head start counts). */
    public boolean discovered(Skill s) { return xp(s) > 0; }

    /** The flat bonus share for a skill (0..1): its level alone. */
    public double flatBonusScale(Skill s) { return FlatBonus.scale(level(s)); }

    /** The flat bonus share with {@code bonusLevels} from gear on top, which may take it past 1 ({@link FlatBonus}). */
    public double flatBonusScale(Skill s, int bonusLevels) { return FlatBonus.scale(level(s), bonusLevels); }

    /**
     * Clears a constellation (a Scribe's reset, or Legendary) and refunds its picks as offers: one offer per two
     * perks, rounded up. The offer on the table is withdrawn, since it may hold nodes no longer eligible. Returns the
     * perks cleared. Feats and attributes are never refunded.
     */
    public int resetConstellation(Perks.Constellation c) {
        int cleared = 0;
        for (Perks.Node n : c.nodes()) if (perks.remove(n.id())) cleared += n.cost();
        draftCredit += (cleared + Draft.PICKS - 1) / Draft.PICKS;
        offer.clear();
        return cleared;
    }

    // --- Legendary ---

    public int legendary(Skill s) { return legendary.getOrDefault(s, 0); }

    public boolean canMakeLegendary(Skill s) { return !s.isSuper() && level(s) >= XpCurve.MAX_LEVEL; }

    /** At 99: back to 15, its perks refunded as offers, a star kept. Character XP already earned stays. */
    public boolean makeLegendary(Skill s, Perks.Constellation c) {
        return makeLegendary(s, c, SkillRules.LEGENDARY_RESET_LEVEL, false);
    }

    /**
     * As {@link #makeLegendary(Skill, Perks.Constellation)}, back to {@code resetLevel} (Overachiever's Teacher's Pet:
     * 20); with {@code encore} (Overachiever's Encore) the highest branch perk held stays taken and is not refunded.
     */
    public boolean makeLegendary(Skill s, Perks.Constellation c, int resetLevel, boolean encore) {
        if (!canMakeLegendary(s) || c.skill() != s) return false;
        String kept = encore ? encorePerk(c) : null;
        if (kept != null) perks.remove(kept);
        resetConstellation(c);
        if (kept != null) perks.add(kept);
        legendary.merge(s, 1, Integer::sum);
        put(s, XpCurve.xpForLevel(resetLevel));
        return true;
    }

    /** The perk Encore keeps: the held branch node with the highest level (the first such, in table order), or null. */
    public String encorePerk(Perks.Constellation c) {
        Perks.Node best = null;
        for (Perks.Node n : c.nodes()) {
            if (!n.isRoot() && perks.contains(n.id()) && (best == null || n.level() > best.level())) best = n;
        }
        return best == null ? null : best.id();
    }

    // --- background ---

    public String background() { return background; }

    /** Picks the background once: its two skills start at level 5 (no character XP for the head start). */
    public boolean chooseBackground(Background b) { return chooseBackground(b, b.headStart()); }

    /** Picks the background once, with the skills drawn for it ({@link Background#draw}). */
    public boolean chooseBackground(Background b, List<Skill> headStart) {
        if (background != null) return false;
        background = b.id();
        for (Skill s : headStart) startAt(s, SkillRules.HEAD_START_LEVEL);
        return true;
    }

    /** An origin's head start (the sheet's Background page): its skills start at level 5, as a background's do. */
    public void startOrigin(List<Skill> headStart) {
        for (Skill s : headStart) startAt(s, SkillRules.HEAD_START_LEVEL);
    }

    public boolean flawBoughtOff() { return flawBoughtOff; }

    /** Whether the flaw can be bought off now: a background with its flaw, and a whole offer to spend. */
    public boolean canBuyOffFlaw() {
        return background != null && !flawBoughtOff && draftsPending() >= Draft.FLAW_BUYOFF_DRAFTS;
    }

    /** Spends {@link Draft#FLAW_BUYOFF_DRAFTS} whole offers (the one on the table first) to strike the flaw out. */
    public boolean buyOffFlaw() {
        if (!canBuyOffFlaw()) return false;
        flawBoughtOff = true;
        draftsDone += Draft.FLAW_BUYOFF_DRAFTS;
        offer.clear();
        return true;
    }

    // --- firsts ---

    /** Records a first (e.g. "make:minecraft:bread"); returns 5 the first time, then 1. */
    public double first(String key) { return firsts.add(key) ? SkillRules.FIRST_MULTIPLIER : 1.0; }

    public boolean seen(String key) { return firsts.contains(key); }

    public Set<String> firsts() { return Collections.unmodifiableSet(firsts); }

    // --- restore (persistence) ---

    public void restoreXp(Skill s, long v) { put(s, Math.max(0, v)); }
    public void restoreStart(Skill s, int level) { if (level > 1) { starts.put(s, level); characterXp = -1; } }
    /** Keeps XP saved under an id no skill has now, so a skill whose data comes back finds it again. */
    public void shelveXp(String id, long v) { if (v > 0) shelvedXp.put(id, v); }
    /** XP kept under ids no skill has now, by id. */
    public Map<String, Long> shelvedXp() { return Collections.unmodifiableMap(shelvedXp); }
    public void restoreLegendary(Skill s, int v) { if (v > 0) { legendary.put(s, v); characterXp = -1; } }
    public void restoreAttribute(Attribute a, int v) { if (v > 0) attributes.put(a, v); }
    /** Restores a taken perk node (older saves stored ranks; any rank above zero counts as taken). Roots are dropped. */
    public void restorePerk(String id) { if (!Perks.isRootId(id)) perks.add(id); }
    public void restoreFeat(String id) { if (!forfeited.contains(id)) feats.add(id); }
    public void restoreBoon(String id) { if (!forfeited.contains(id)) boons.add(id); }
    public void restoreFirst(String key) { firsts.add(key); }
    /** For tests of the drafts: holds the character XP at {@code v} until a skill next changes. */
    void pinCharacterXp(double v) { characterXp = Math.max(0, v); }
    public void restoreBackground(String id, boolean flawOff) { background = id; flawBoughtOff = flawOff; }
    public void restoreSeen(String key) { seen.add(key); }
    public void restoreOffer(List<String> keys) {
        offer.clear();
        for (String k : keys) if (Draft.Card.parse(k).filter(card -> card.kind() != Draft.Kind.FEAT
                || !forfeited.contains(card.id())).isPresent() && !Draft.isStat(k) && !offer.contains(k)) offer.add(k);
    }

    /**
     * For a save from when levels raised stats (before 2026-12-09): the raises it holds came from levels, so they go,
     * and every offer that gave only stats is dealt again as a perk offer. An old offer gave at most one perk or feat,
     * so the offers without one are those done less the perks, draft feats and a bought-off flaw. Returns the offers
     * refunded.
     */
    public int dropLevelRaises() {
        attributes.clear();
        int refunded = Math.max(0, draftsDone - perks.size() - feats.size() - (flawBoughtOff ? Draft.FLAW_BUYOFF_DRAFTS : 0));
        draftCredit += refunded;
        return refunded;
    }
    public void restoreDrafts(int done, int credit) { draftsDone = Math.max(0, done); draftCredit = Math.max(0, credit); }

    /**
     * For a save from before the draft: the offers its spent points stand for (perks, feats and a bought-off flaw's
     * three points, one pick to an offer), never more than were earned. Its attribute points came from levels and go
     * ({@link #dropLevelRaises}). Everything it took counts as seen.
     */
    public void restoreDraftsFromPoints() {
        int spent = perks.size() + feats.size() + (flawBoughtOff ? 3 : 0);
        attributes.clear();
        draftsDone = Math.min(Math.max(0, characterLevel() - 1), (spent + Draft.PICKS - 1) / Draft.PICKS);
        for (String id : perks) seen.add(new Draft.Card(Draft.Kind.PERK, id).key());
        for (String id : feats) seen.add(new Draft.Card(Draft.Kind.FEAT, id).key());
    }
}
