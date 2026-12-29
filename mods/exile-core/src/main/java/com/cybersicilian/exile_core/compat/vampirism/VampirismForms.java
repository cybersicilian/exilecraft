package com.cybersicilian.exile_core.compat.vampirism;

import com.cybersicilian.exile.rules.XpCurve;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ActXpTable;
import com.cybersicilian.exile_core.forms.FormTable;
import com.cybersicilian.exile_core.forms.Forms;
import com.cybersicilian.exile_core.forms.Vampire;
import com.cybersicilian.exile_core.forms.Werewolf;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.Map;
import java.util.function.Consumer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.Event;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.ICancellableEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Vampirism and Werewolves as Exile Core's vampire and werewolf (#3056; DESIGN-CALLS "Vampirism and Werewolves: the
 * mods own the body, our skills own progress"). Bridge, don't double:
 * <ul>
 *   <li>The forms: {@link Forms#bridge} hands both forms to the mods. A player is a vampire while in Vampirism's vampire
 *   faction and a werewolf while in Werewolves' werewolf faction; the Sanguine draught joins them to it, a carrier's
 *   bite gives the mod's own catching (Sanguinare, Lupus Sanguinem), and the Dawn and Wolfsbane draughts clear the
 *   catching and leave the faction. Our sun, thirst, beast effects and drawn wolf stand down.</li>
 *   <li>The level: the faction level follows our Vampire or Werewolf skill, {@code 1 + 13 * skill / 99} (14 at 99), set
 *   here once a second; any other level change within the faction (their altars) is cancelled. Joining and leaving are
 *   left alone, so their own catching and cures still turn and lift.</li>
 *   <li>Their skills: FormPointsMixin disables the native point grants, so the form table's {@code mod_skills} grants them at our levels.</li>
 *   <li>Hunters: a player can't join Vampirism's hunters; they are an NPC people (#3058).</li>
 *   <li>The verb: crouch and use an empty hand on a creature is Vampirism's bite, and each drink from a creature
 *   trains the Vampire skill ({@link Vampire#drankByBite}).</li>
 * </ul>
 * Loaded only with Vampirism (Werewolves needs it). Neither mod is compiled against ({@link VampirismApi}); if their
 * API can't be read at start the native forms stay, and a failure in play turns the bridge's level and skill work off
 * with one log line.
 */
public final class VampirismForms {
    static final ResourceLocation VAMPIRE = ResourceLocation.fromNamespaceAndPath("vampirism", "vampire"),
            HUNTER = ResourceLocation.fromNamespaceAndPath("vampirism", "hunter"),
            WEREWOLF = ResourceLocation.fromNamespaceAndPath("werewolves", "werewolf"),
            SANGUINARE = ResourceLocation.fromNamespaceAndPath("vampirism", "sanguinare"),
            LUPUS = ResourceLocation.fromNamespaceAndPath("werewolves", "lupus_sanguinem");
    /** The faction level our skill gives: 1 at 0, plus {@link #SPAN} over the skill's 99 levels. */
    static final int SPAN = 13, TOP_SKILL = 99;

    private static VampirismApi api;
    /** Set while the bridge itself changes a faction level, so its own change isn't cancelled. */
    private static boolean bridging;

    private VampirismForms() {}

    public static void init(boolean werewolves) {
        try {
            api = new VampirismApi(werewolves);
            listen(VampirismApi.LEVEL_PRE, VampirismForms::onLevel);
            listen(VampirismApi.CAN_JOIN, VampirismForms::onJoin);
            listen(VampirismApi.PLAYER_DRINK, VampirismForms::onDrink);
        } catch (ReflectiveOperationException | LinkageError | ClassCastException ex) {
            api = null;
            ExileCore.LOGGER.warn("Vampirism's API is not readable, so the native vampire and werewolf stay ({})", ex.toString());
            return;
        }
        Forms.bridge(Vampire.FORM, new Side(Vampire.FORM, VAMPIRE, SANGUINARE));
        Vampire.biteWith((p, target) -> run("bite", () -> api.bite(p, target)));
        if (werewolves) {
            Forms.bridge(Werewolf.FORM, new Side(Werewolf.FORM, WEREWOLF, LUPUS));
            Werewolf.shapeFrom(p -> ask(() -> api.transformed(p)));
        }
        NeoForge.EVENT_BUS.addListener(VampirismForms::onTick);
    }

    /** Our level for the faction: from the form's skill, capped at the faction's top. */
    static int level(int skill, int top) { return Math.min(top, 1 + SPAN * Math.min(skill, TOP_SKILL) / TOP_SKILL); }

    /** One form's side in the mod: its faction and its catching effect. */
    private record Side(String form, ResourceLocation faction, ResourceLocation catching) implements Forms.Bridge {
        @Override
        public boolean has(ServerPlayer p) { return ask(() -> faction.equals(api.faction(p))); }

        @Override
        public void give(ServerPlayer p) {
            run("give", () -> {
                int skill = FormTable.get(form).map(d -> ExileSkills.level(p, d.skill())).orElse(0);
                set(p, faction, level(skill, api.top(faction)));
            });
        }

        @Override
        public void infect(ServerPlayer p) {
            run("infect", () -> {
                if (faction.equals(VAMPIRE)) api.infectVampire(p);
                else api.infectWerewolf(p);
            });
        }

        @Override
        public void lift(ServerPlayer p) {
            BuiltInRegistries.MOB_EFFECT.getHolder(catching).ifPresent(p::removeEffect);
            run("lift", () -> {
                if (faction.equals(api.faction(p))) api.leave(p);
            });
        }
    }

    /** Keeps each bridged player's faction level and granted skills with our skill, once a second. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (api == null || !(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer || p.tickCount % 20 != 10) return;
        run("level", () -> {
            ResourceLocation faction = api.faction(p);
            String form = VAMPIRE.equals(faction) ? Vampire.FORM : WEREWOLF.equals(faction) ? Werewolf.FORM : null;
            if (form == null || !Forms.bridged(form)) return;
            FormTable.Def d = FormTable.get(form).orElse(null);
            if (d == null) return;
            int skill = ExileSkills.level(p, d.skill());
            int want = level(skill, api.top(faction));
            if (api.level(p) != want) set(p, faction, want);
            for (Map.Entry<ResourceLocation, Integer> s : d.modSkills().entrySet()) {
                if (skill >= s.getValue()) api.enable(p, s.getKey());
            }
        });
    }

    private static void set(Player p, ResourceLocation faction, int level) throws ReflectiveOperationException {
        bridging = true;
        try {
            api.set(p, faction, level);
        } finally {
            bridging = false;
        }
    }

    /**
     * A level change within a faction that the bridge didn't make is cancelled: our skill is the only way up. A rise of
     * one is a rite (the Altar of Infusion's, the stone altar's; #3060), which it already cost its reagents, so it pays
     * the form's skill XP instead ({@link #rite}).
     */
    private static void onLevel(Event e) {
        if (bridging || api == null) return;
        run("level change", () -> {
            ResourceLocation was = api.preFaction(e), next = api.preNewFaction(e);
            int to = api.preNewLevel(e);
            if (was == null || !was.equals(next) || to <= 0) return;
            ((ICancellableEvent) e).setCanceled(true);
            if (api.eventPlayer(e) instanceof ServerPlayer p && !(p instanceof FakePlayer) && to == api.level(p) + 1) rite(p, was, to - 1);
        });
    }

    /**
     * A rite done at faction level {@code tier}: {@code exile_core:rite_<form>} (act_xp forms.json) pays the form's
     * skill, each of its XP worth one level's cost at the player's own skill level over level 1's, so a rite is worth
     * the same few levels at any tier, as the altar's level was.
     */
    private static void rite(ServerPlayer p, ResourceLocation faction, int tier) {
        String form = VAMPIRE.equals(faction) ? Vampire.FORM : WEREWOLF.equals(faction) ? Werewolf.FORM : null;
        if (form == null) return;
        ActXpTable.award(p, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "rite_" + form), null, tier,
                s -> levelCost(ExileSkills.level(p, s)) / (double) levelCost(1));
    }

    /** XP from {@code level} to the next. */
    static long levelCost(int level) {
        int l = Math.max(1, Math.min(level, XpCurve.MAX_LEVEL - 1));
        return XpCurve.xpForLevel(l + 1) - XpCurve.xpForLevel(l);
    }

    private static void onJoin(Event e) {
        if (api != null) run("hunters", () -> {
            if (HUNTER.equals(api.joining(e))) api.denyJoin(e);
        });
    }

    private static void onDrink(Event e) {
        if (api != null) run("drink", () -> {
            if (api.drinker(e) instanceof ServerPlayer p && !(p instanceof FakePlayer)) {
                LivingEntity from = api.drunkFrom(e);
                if (from != null) Vampire.drankByBite(p, from);
            }
        });
    }

    @SuppressWarnings("unchecked")
    private static void listen(String type, Consumer<Event> on) throws ReflectiveOperationException {
        NeoForge.EVENT_BUS.addListener(EventPriority.NORMAL, false, (Class<Event>) Class.forName(type).asSubclass(Event.class), on);
    }

    private interface Call {
        void run() throws ReflectiveOperationException;
    }

    private interface Ask {
        boolean get() throws ReflectiveOperationException;
    }

    /** Runs a call into the mod; true when it ran. A failure turns the bridge's work off, with one log line. */
    private static boolean run(String what, Call call) {
        if (api == null) return false;
        try {
            call.run();
            return true;
        } catch (ReflectiveOperationException | RuntimeException ex) {
            off(what, ex);
            return false;
        }
    }

    private static boolean ask(Ask q) {
        if (api == null) return false;
        try {
            return q.get();
        } catch (ReflectiveOperationException | RuntimeException ex) {
            off("read", ex);
            return false;
        }
    }

    private static void off(String what, Throwable why) {
        api = null;
        ExileCore.LOGGER.error("Vampirism bridge: {} failed, so the bridge stops ({})", what, why.toString());
    }
}
