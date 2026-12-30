package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.SkillRules;
import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Overachiever (Ian, 2026-12-03; docs/progression/skills-niche-11.md): every point of skill XP earned past level 99, in
 * any other skill, is Overachiever XP too. It is a bonus skill: like Social it never feeds the character level, so 999
 * needs none of it ({@link Skill#levelled}). Its flat bonus speeds the climb back of a skill made Legendary.
 * <p>Fixed unlocks (#2104): 20 Show-Off, a skill page at 99 shows the XP past it ({@code LedgerView}); 45 Extra Credit,
 * a treatise for a skill at 99 gives an Overachiever level ({@link #extraCredit}); 70 Teacher's Pet, a skill made
 * Legendary starts again at 20 ({@link #makeLegendary}); 99 Valedictorian, a gold mark after your name on the tab list.
 * <p>Perks while you train a skill at 99 (any award to it in the last ten seconds; #2421, #2104):
 * <ul>
 *   <li><b>Humblebrag</b>: townsfolk who see it like you more (Exile Commons listens, {@link #onShowingOff}).</li>
 *   <li><b>Study Group</b>: with a party member near, that skill trains 10% faster ({@link #lift}).</li>
 *   <li><b>Muscle Memory</b>: tools wear 15% slower ({@code PassiveWork.wear}).</li>
 *   <li><b>No Days Off</b>: calories burn 10% slower ({@code FoodEvents}).</li>
 *   <li><b>Encore</b>: a skill made Legendary keeps its highest perk ({@link #makeLegendary}).</li>
 * </ul>
 */
public final class Overachiever {
    /** Named here as a bonus skill, so it stays out of the character level even before its table file loads. */
    public static final Skill SKILL = Skill.of("overachiever", Skill.Area.ODD, false);

    public static final String MUSCLE_MEMORY = "overachiever.muscle_memory", NO_DAYS_OFF = "overachiever.no_days_off",
            HUMBLEBRAG = "overachiever.humblebrag", STUDY_GROUP = "overachiever.study_group", ENCORE = "overachiever.encore";
    /** The fixed unlocks' levels, and where Teacher's Pet starts a Legendary skill again. */
    public static final int SHOW_OFF = 20, EXTRA_CREDIT = 45, TEACHERS_PET = 70, VALEDICTORIAN = 99, TEACHERS_PET_RESET = 20;
    static final long TRAINING = 200;
    /** Humblebrag tells the townsfolk near at most this often, in game ticks (they warm once a day each: Commons). */
    static final long SHOW_EVERY = 1_200;
    static final double SPARED = 0.15, APPETITE = 0.9, STUDY = 0.1;
    /** When each player last trained a skill at 99, and last showed it off. */
    private static final Map<ServerPlayer, Training> AT_MAX = new java.util.WeakHashMap<>();
    private record Training(UUID character, long at, net.minecraft.world.item.ItemStack tool) {}
    private static final Map<UUID, Long> SHOWN = new ConcurrentHashMap<>();
    private static final List<Consumer<ServerPlayer>> WATCHERS = new CopyOnWriteArrayList<>();

    private Overachiever() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, Overachiever::onTabName);
    }

    /** Humblebrag: {@code watcher} hears when a player with it works a skill at 99 (at most once a minute). */
    public static void onShowingOff(Consumer<ServerPlayer> watcher) { WATCHERS.add(watcher); }

    private static boolean trainingAtMax(ServerPlayer p) {
        Training t = AT_MAX.get(p);
        if (t == null) return false;
        long elapsed = p.level().getGameTime() - t.at;
        return elapsed >= 0 && elapsed <= TRAINING && NicheActs.real(p)
                && t.character.equals(com.cybersicilian.exile_core.character.Characters.id(p));
    }

    /** Wear only the held tool that did the work, never armour, another tool or another character's gear. */
    public static double spareWear(ServerPlayer p, net.minecraft.world.item.ItemStack stack) {
        return trainingAtMax(p) && AT_MAX.get(p).tool == stack && ExileSkills.has(p, MUSCLE_MEMORY) ? SPARED : 0;
    }

    public static void made(ServerPlayer player, net.minecraft.world.item.ItemStack result, Skill skill) {
        if (skill == null || result.isEmpty() || !ExileSkills.has(player,"overachiever.gold_star")
                || ExileSkills.level(player,skill) < XpCurve.MAX_LEVEL) return;
        PerkAction.mark(result,"master",skill.id());
        PerkAction.mark(result,"maker",com.cybersicilian.exile_core.character.Characters.id(player).toString());
    }

    private static java.util.function.Predicate<ServerPlayer> teachers = p -> false;
    public static void teaching(java.util.function.Predicate<ServerPlayer> provider) { teachers = provider; }
    static boolean handUp(ServerPlayer p) {
        if (!teachers.test(p)) return false;
        p.swing(net.minecraft.world.InteractionHand.MAIN_HAND,true);
        return true;
    }

    /** No Days Off: the share of calorie burn and blood thirst paid during training. */
    public static double appetite(ServerPlayer p) { return trainingAtMax(p) && ExileSkills.has(p, NO_DAYS_OFF) ? APPETITE : 1; }

    /**
     * The XP multiplier Overachiever gives an award to {@code skill}: its bonus for a Legendary skill, and Study Group's
     * 10% for a skill at 99 with a party member near.
     */
    public static double lift(ServerPlayer p, Skill skill) {
        if (skill == SKILL) return 1;
        double lift = 1;
        if (ExileSkills.progress(p).legendary(skill) > 0) lift += ExileSkills.bonus(p, "overachiever.legendary_xp");
        if (ExileSkills.level(p, skill) >= XpCurve.MAX_LEVEL && ExileSkills.has(p, STUDY_GROUP) && NicheActs.real(p)
                && !Social.fellowsNear(p).isEmpty()) lift += STUDY;
        return lift;
    }

    /** After {@code skill}, which had {@code before}, gained {@code given}: what crossed or lay past 99 goes to Overachiever. */
    public static void after(ServerPlayer p, Skill skill, long before, long given) {
        if (skill == SKILL || skill.isSuper()) return;
        if (given > 0 && ExileSkills.level(p, skill) >= XpCurve.MAX_LEVEL) {
            long now = p.level().getGameTime();
            var hand = p.isUsingItem() ? p.getUseItem() : p.getMainHandItem();
            AT_MAX.put(p, new Training(com.cybersicilian.exile_core.character.Characters.id(p), now,
                    hand.isDamageableItem() ? hand : net.minecraft.world.item.ItemStack.EMPTY));
            showOff(p, now);
        }
        boolean wasTop = ExileSkills.level(p, SKILL) >= VALEDICTORIAN;
        ExileXp.credit(p, SKILL, XpCurve.pastMax(before, given));
        if (!wasTop && ExileSkills.level(p, SKILL) >= VALEDICTORIAN) p.refreshTabListName();   // the gold mark goes up
    }

    private static void showOff(ServerPlayer p, long now) {
        if (WATCHERS.isEmpty() || !NicheActs.real(p) || !ExileSkills.has(p, HUMBLEBRAG)) return;
        Long last = SHOWN.get(p.getUUID());
        if (last != null && now >= last && now - last < SHOW_EVERY) return;
        SHOWN.put(p.getUUID(), now);
        for (Consumer<ServerPlayer> w : WATCHERS) w.accept(p);
    }

    /** Show-Off: whether a skill page at 99 shows this player the XP past it. */
    public static boolean showsOff(ServerPlayer p) { return ExileSkills.level(p, SKILL) >= SHOW_OFF; }

    /**
     * Extra Credit: the skill a treatise for {@code skill} raises. At 99 that skill can go no higher, so from Overachiever
     * 45 the level goes to Overachiever instead.
     */
    public static Skill extraCredit(ServerPlayer p, Skill skill) {
        return skill != SKILL && ExileSkills.level(p, skill) >= XpCurve.MAX_LEVEL && ExileSkills.level(p, SKILL) >= EXTRA_CREDIT
                ? SKILL : skill;
    }

    /**
     * Makes {@code s} Legendary for {@code p} (the Ledger's verb and the command): back to 15, or 20 with Teacher's Pet,
     * and with Encore its highest perk stays taken.
     */
    public static boolean makeLegendary(ServerPlayer p, Skill s) {
        int back = ExileSkills.level(p, SKILL) >= TEACHERS_PET ? TEACHERS_PET_RESET : SkillRules.LEGENDARY_RESET_LEVEL;
        boolean encore = ExileSkills.has(p, ENCORE);
        var tree = SkillTable.constellation(s);
        if (tree.isEmpty()) return false;
        boolean legacy = ExileSkills.has(p,OddJobsWaveTenPerks.LEGACY);
        if (!ExileSkills.progress(p).makeLegendary(s, tree.get(), back, encore)) return false;
        if (legacy) Teaching.legacy(p,tree.get());
        return true;
    }

    /** Valedictorian: a gold mark after the name on the tab list, last of the decorations. */
    private static void onTabName(PlayerEvent.TabListNameFormat e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || ExileSkills.level(p, SKILL) < VALEDICTORIAN) return;
        Component was = e.getDisplayName() != null ? e.getDisplayName() : p.getName();
        e.setDisplayName(was.copy().append(Component.literal(" ★").withStyle(ChatFormatting.GOLD)));
    }
}
