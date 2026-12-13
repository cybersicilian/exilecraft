package com.cybersicilian.exile_core.forms;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.hints.ExileHints;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Transformations (Ian, 30 Nov 2026: "werewolves, vampires and liches should exist and should have perk trees that
 * appear with their transforms"). A form is a state a player is in, not an item or a class: the {@link FormTable} says
 * what each is to the general systems (its own skill, needs, silver, how it is caught and cured), and this class
 * answers "is this player a vampire?" for all of them.
 *
 * <p>Two kinds of form, one test. Exile Core's own (werewolf, vampire) are kept in {@link FormState}, given and lifted by
 * alchemy instants and carrier bites. Another mod's (Goety's lich) registers its test with {@link #source}. A native
 * form another mod also keeps (Vampirism's vampire, Werewolves' werewolf) is {@linkplain #bridge bridged}: while that
 * mod is loaded it holds the state, our brews, bites and cures go through it, and our own state for that form stands
 * down, so there is never a second vampire (#3056).
 *
 * <p>A form's skill tree appears with the form: the Ledger and the level-up draft skip a form skill while the player
 * lacks its form ({@link #visible}), and the first time the form is taken its skill is discovered. Lifting a form keeps
 * the skill's XP and taken perks; they come back with the form.
 */
public final class Forms {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<FormState>> STATE =
            ATTACHMENTS.register("forms", () -> AttachmentType.serializable(FormState::new).copyOnDeath().build());

    /** Forms another mod owns: form id to its test. */
    private static final Map<String, Predicate<ServerPlayer>> SOURCES = new LinkedHashMap<>();
    /** Native forms another mod keeps while it is loaded: form id to that mod's side (#3056). */
    private static final Map<String, Bridge> BRIDGES = new LinkedHashMap<>();
    /** Worn gear or wards that keep carrier bites from passing a curse on (Hunter's Coat, #3310). */
    private static Predicate<LivingEntity> biteProof = e -> false;

    /** Registers a test for entities immune to bite-borne afflictions (#3310). */
    public static void biteProof(Predicate<LivingEntity> test) { biteProof = biteProof.or(test); }
    /** Creatures (not players) silver oil bites as it bites the undead: other mods' werewolves and vampires. */
    public static final TagKey<EntityType<?>> SILVER_BANE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "forms/silver_bane"));
    /** Creatures (not players) holy water burns (#3060): the undead and other mods' vampires. */
    public static final TagKey<EntityType<?>> HOLY_BANE =
            TagKey.create(Registries.ENTITY_TYPE, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "forms/holy_bane"));

    /**
     * Another mod's side of a native form (compat/vampirism/VampirismForms): whether the player is in it, and how it is
     * chosen (a form's {@code brew}), caught (a carrier's bite) and lifted (its {@code cure}, which also clears a
     * catching that has not yet turned).
     */
    public interface Bridge {
        boolean has(ServerPlayer p);

        void give(ServerPlayer p);

        void infect(ServerPlayer p);

        void lift(ServerPlayer p);
    }

    private Forms() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        Needs.exempt(Forms::needsOff);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(FormTable.INSTANCE));
        NeoForge.EVENT_BUS.addListener(Forms::onTick);
        NeoForge.EVENT_BUS.addListener(Forms::onKill);
        NeoForge.EVENT_BUS.addListener(Forms::onHurt);
        Werewolf.init();
        BeastSync.init(modBus);   // the beast shape shows to everyone near (#1110)
        Vampire.init();
        VampireUnlocks.init();   // Dark Sight, Coffin Rest, Bat Form, Daywalker (#1108)
        Lich.init();
    }

    /** Registers the test for a form another mod owns, e.g. {@code source("lich", LichdomHelper::isLich)}. */
    public static void source(String form, Predicate<ServerPlayer> test) { SOURCES.merge(form, test, Predicate::or); }

    /** Hands a native form to another mod that keeps it (#3056). */
    public static void bridge(String form, Bridge side) { BRIDGES.put(form, side); }

    /** Whether another mod keeps this form now, so the native ticks for it stand down. */
    public static boolean bridged(String form) { return BRIDGES.containsKey(form); }

    public static FormState state(ServerPlayer p) { return p.getData(STATE); }

    /** Whether the player is in {@code form} now. */
    public static boolean has(ServerPlayer p, String form) {
        Bridge b = BRIDGES.get(form);
        if (b != null) return b.has(p);
        if (state(p).afflicted.contains(form)) return true;
        Predicate<ServerPlayer> test = SOURCES.get(form);
        return test != null && test.test(p);
    }

    /** The forms the player is in now. */
    public static Set<FormTable.Def> held(ServerPlayer p) {
        Set<FormTable.Def> out = new LinkedHashSet<>();
        for (FormTable.Def d : FormTable.all()) if (has(p, d.id())) out.add(d);
        return out;
    }

    /** Whether {@code skill} shows for this player: every ordinary skill does, a form's only while in the form. */
    public static boolean visible(ServerPlayer p, Skill skill) {
        return FormTable.ofSkill(skill).map(d -> has(p, d.id())).orElse(true);
    }

    static boolean needsOff(ServerPlayer p) {
        for (FormTable.Def d : held(p)) if (d.needsOff()) return true;
        return false;
    }

    /**
     * Whether silver oil bites this creature as it bites the undead: a player in a silver-bane form (a bridged mod's
     * included), or another mod's werewolf or vampire ({@link #SILVER_BANE}).
     */
    public static boolean silverBane(LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) return e.getType().is(SILVER_BANE);
        if (com.cybersicilian.exile_core.skills.WerewolfHunt.scarred(p)) return false;   // Silverscar (#2421)
        for (FormTable.Def d : held(p)) if (d.silverBane()) return true;
        return false;
    }

    /**
     * Whether holy water burns this creature (#3060): a player who is a vampire (Vampirism's included) or a lich, or a
     * creature in {@link #HOLY_BANE}. A werewolf is no undead: silver is its bane, not holy water.
     */
    public static boolean holyBane(LivingEntity e) {
        if (!(e instanceof ServerPlayer p)) return e.getType().is(HOLY_BANE);
        return has(p, Vampire.FORM) || has(p, Lich.FORM);
    }

    /** Gives a native form. False when the table has no such form or the player already has it. */
    public static boolean afflict(ServerPlayer p, String form) {
        Bridge b = BRIDGES.get(form);
        if (b != null) {
            if (FormTable.get(form).isEmpty() || b.has(p)) return false;
            b.give(p);
            check(p);
            return b.has(p);
        }
        if (FormTable.get(form).isEmpty() || !state(p).afflicted.add(form)) return false;
        if (form.equals(Vampire.FORM)) state(p).lastFed = p.level().getGameTime();
        check(p);
        return true;
    }

    /** Lifts a native form. False when the player didn't have it. */
    public static boolean cure(ServerPlayer p, String form) {
        Bridge b = BRIDGES.get(form);
        if (b != null) {
            boolean had = b.has(p);
            b.lift(p);
            check(p);
            return had;
        }
        if (!state(p).afflicted.remove(form)) return false;
        check(p);
        return true;
    }

    /**
     * Runs an alchemy instant that gives or lifts a form (a form's {@code brew} or {@code cure}); false when no form
     * names it. A cure drunk by someone without the form does nothing, quietly.
     */
    public static boolean instant(ServerPlayer p, String action) {
        for (FormTable.Def d : FormTable.all()) {
            if (action.equals(d.brew())) { afflict(p, d.id()); return true; }
            if (action.equals(d.cure())) { cure(p, d.id()); return true; }
        }
        return false;
    }

    /** Whether an alchemy instant gives a form (a form's {@code brew}); such a brew works only when drunk. */
    public static boolean givesForm(String action) {
        for (FormTable.Def d : FormTable.all()) if (action.equals(d.brew())) return true;
        return false;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer) && p.tickCount % 20 == 0) check(p);
    }

    /**
     * Hint triggers (subject: the form's id) for a form taken and lifted: its lines are written into the Ledger's Notes
     * the first time ({@code exile/hints/forms.json}), never said in chat (docs/feedback.md).
     */
    static final String GAINED = "exile_core:form_gained", CURED = "exile_core:form_cured";

    /** Notices forms gained and lost since the last check: a new form discovers its skill and notes it in the Ledger. */
    static void check(ServerPlayer p) {
        FormState s = state(p);
        for (Map.Entry<String, Bridge> b : BRIDGES.entrySet()) {   // a native form taken before the mod came moves to it
            if (s.afflicted.remove(b.getKey())) b.getValue().give(p);
        }
        Set<String> now = new LinkedHashSet<>();
        for (FormTable.Def d : held(p)) {
            now.add(d.id());
            if (!s.held.contains(d.id())) gained(p, d);
        }
        for (String was : s.held) {
            if (!now.contains(was)) ExileHints.fire(p, CURED, was);
        }
        s.held.clear();
        s.held.addAll(now);
    }

    private static void gained(ServerPlayer p, FormTable.Def d) {
        ExileHints.fire(p, GAINED, d.id());
        var progress = ExileXp.of(p).progress();
        if (progress.discovered(d.skill())) return;
        ExileXp.award(p, d.skill(), d.discoverXp());
        if (!progress.discovered(d.skill())) progress.restoreXp(d.skill(), 1);   // a starved multiplier still shows it
    }

    /** Every kill made in a form trains it: act {@code exile_core:kill_as_<form>} in {@code exile/act_xp}. */
    private static void onKill(LivingDeathEvent e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (e.getEntity() instanceof ServerPlayer) return;
        for (FormTable.Def d : held(p)) ActXpTable.award(p, act("kill_as_" + d.id()), null, 0);
    }

    /** A carrier's hit may pass its form on. */
    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || e.getNewDamage() <= 0) return;
        if (biteProof.test(p)) return;
        Entity by = e.getSource().getEntity();
        if (by == null) return;
        for (FormTable.Def d : FormTable.all()) {
            if (d.carriers() == null || !by.getType().is(d.carriers())) continue;
            if (d.carrierAtNight() && !LocalSky.isNightAt(p.level(), p.blockPosition())) continue;
            if (p.getRandom().nextFloat() >= d.carrierChance() || has(p, d.id())) continue;
            Bridge b = BRIDGES.get(d.id());
            if (b != null) b.infect(p);   // the mod's own catching, which turns in its time
            else afflict(p, d.id());
        }
    }

    static ResourceLocation act(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }
}
