package com.cybersicilian.exile_commons.law;

import com.cybersicilian.exile.rules.crime.Charter;
import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile.rules.crime.RealmLaw;
import com.cybersicilian.exile.rules.crime.LawEnds;
import com.cybersicilian.exile.rules.crime.LawRules;
import com.cybersicilian.exile.rules.crime.Standing;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.api.CrimeAccess;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;

/**
 * The law's face to the rest of Exile Commons (docs/realms.md § R10, docs/crime/README.md, #1427). The watch, the
 * fences and the talk box read and change a player's standing only through here; the law's own classes in this
 * package keep the records ({@code CrimeAccess}, ownership, witnesses, marks, bounties, charters).
 *
 * <p>Players are named by character id ({@code Characters.id(player)}), the id Core's crime reporters use, so each
 * character has its own record. Towns are named by settlement id.
 *
 * <p>CONTRACT, 2026-12-02: the signatures here are shared by five lanes of work. Lane 1 (the law core) writes the
 * bodies; the others code against them. Change a signature only with every caller.
 */
public final class Law {
    /** The Diary hints' trigger ({@code exile/hints/law.json}); the subject says which moment. */
    static final String HINT = "exile_commons:law";
    /** Biomes at a town's centre that put it by the sea, where a free port may be. */
    private static final Set<String> COAST = Set.of("minecraft:is_ocean", "minecraft:is_deep_ocean", "minecraft:is_beach");

    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();

    /** Core's door to the law: reports go to the witnesses, ownership to the town maps. */
    private static final CrimeAccess ACCESS = new CrimeAccess() {
        @Override
        public void report(ServerLevel level, BlockPos pos, Crime crime, List<UUID> witnesses) {
            Witnesses.report(level, pos, crime, witnesses);
        }

        @Override
        public Optional<UUID> ownerOf(ServerLevel level, BlockPos pos) {
            return Ownership.ownerOf(level, pos);
        }

        @Override
        public Optional<Component> ownerName(ServerLevel level, UUID owner) {
            return Ownership.name(level, owner);
        }

        @Override
        public void lifted(ServerLevel level, BlockPos pos, net.minecraft.server.level.ServerPlayer by,
                           ItemStack stack) {
            Theft.liftedFromBlock(level, pos, by, stack);
        }
    };

    private Law() {}

    /** A town's rooms changed hands (a townsperson took a room, docs/houses.md § Whose room): its owner map is redrawn on next asking. */
    public static void roomsChanged(UUID town) {
        Ownership.forget(town);
    }

    /** A seen crime a witness has not yet carried to the law. It becomes heat at {@code dueGameTime} unless silenced. */
    public record Pending(UUID id, UUID town, UUID witness, UUID offender, Crime crime, double noticed, long dueGameTime) {}

    /** Told whenever a player's heat with a town changes (a report carried, a fine paid, a sentence served). */
    @FunctionalInterface
    public interface Listener {
        void changed(ServerLevel level, Standing before, Standing now, Optional<Crime> cause);
    }

    /** Installs the law as Core's {@code CrimeAccess} and starts its upkeep. Called once from {@link LawInit}. */
    public static void init(IEventBus modBus) {
        ExileServices.installCrimes(ACCESS);
        Ownership.init();   // town maps of who owns what, forgotten when the server stops
        Witnesses.init();   // reports carried after a while, a witness's death, the "!" over them
        Theft.init();       // taking from someone else's container
        Arrivals.init();    // one cue on walking into a town where you have heat
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(LawGameTest.class));
    }

    /**
     * How {@code player} stands with {@code town}'s law now: its own heat, or a warrant of a court over it, whichever is
     * hotter (docs/crime/realm.md); {@link Standing#clean} when they have no record there or above it.
     */
    public static Standing standing(ServerLevel level, UUID town, UUID player) {
        LawData data = LawData.get(level.getServer());
        long today = today(level);
        int heat = RealmLaw.effective(data.heat(town, player, today), warrants(level, data, town, player, today));
        return heat <= 0 ? Standing.clean(town, player) : Heat.standing(town, player, heat, charter(level, town));
    }

    /** {@code player}'s heat with {@code town} alone, no warrant counted: what the town's own notices hold. */
    public static int ownHeat(ServerLevel level, UUID town, UUID player) {
        return LawData.get(level.getServer()).heat(town, player, today(level));
    }

    /** The courts over {@code town}, nearest first (empty with no realm). */
    public static List<Courts.Court> courts(ServerLevel level, UUID town) {
        return Courts.over(level, town);
    }

    /** {@code player}'s warrant with one court: its heat, faded, 0 when none. */
    public static int warrant(ServerLevel level, UUID court, UUID player) {
        return LawData.get(level.getServer()).heat(court, player, today(level));
    }

    /** Every court with a warrant on {@code player}, by court id. */
    public static Map<UUID, Integer> warrants(ServerLevel level, UUID player) {
        return LawData.get(level.getServer()).warrantsOf(player, today(level));
    }

    /** Adds heat to a court's warrant straight (a hunter killed, the court's dungeon broken). */
    public static void addWarrant(ServerLevel level, UUID court, UUID player, int heat) {
        if (heat <= 0) return;
        LawData data = LawData.get(level.getServer());
        long today = today(level);
        data.court(court);
        int was = data.heat(court, player, today);
        data.setHeat(court, player, was + heat, today);
        if (was < Heat.WANTED && was + heat >= Heat.WANTED) {   // the first warrant: say what it means, once
            net.minecraft.server.level.ServerPlayer p = Characters.awake(level.getServer(), player);
            if (p != null) com.cybersicilian.exile_core.hints.ExileHints.fire(p, HINT, "warrant");
        }
    }

    /** Clears {@code player}'s warrant with one court (its dungeon sentence served). */
    public static void clearWarrant(ServerLevel level, UUID court, UUID player) {
        LawData.get(level.getServer()).setHeat(court, player, 0, today(level));
    }

    /** Stars for the location banner in {@code town}, 0 to 5 ({@link RealmLaw#stars}). */
    public static int stars(ServerLevel level, UUID town, UUID player) {
        LawData data = LawData.get(level.getServer());
        long today = today(level);
        return RealmLaw.stars(data.heat(town, player, today), warrants(level, data, town, player, today));
    }

    /**
     * The court whose dungeon holds {@code player} if {@code town}'s watch takes them: the hottest warrant over the town
     * whose court has a seat, else the town's own lord's. Empty with no realm, or no seat to keep one.
     */
    public static Optional<Courts.Court> dungeonCourt(ServerLevel level, UUID town, UUID player) {
        List<Courts.Court> courts = courts(level, town).stream().filter(c -> c.seat().isPresent()).toList();
        return courts.stream().filter(c -> warrant(level, c.id(), player) > 0)
                .max(Comparator.comparingInt((Courts.Court c) -> warrant(level, c.id(), player)))
                .or(() -> courts.stream().findFirst());
    }

    private static List<Integer> warrants(ServerLevel level, LawData data, UUID town, UUID player, long today) {
        List<Courts.Court> courts = courts(level, town);
        if (courts.isEmpty()) return List.of();
        List<Integer> out = new ArrayList<>(courts.size());
        for (Courts.Court c : courts) out.add(data.heat(c.id(), player, today));
        return out;
    }

    /** Every town where {@code player} has heat, hottest first. */
    public static List<Standing> standings(ServerLevel level, UUID player) {
        List<Standing> out = new ArrayList<>();
        LawData.get(level.getServer()).heatOf(player, today(level))
                .forEach((town, heat) -> out.add(Heat.standing(town, player, heat, charter(level, town))));
        out.sort(Comparator.comparingInt(Standing::heat).reversed());
        return out;
    }

    /**
     * {@code town}'s law: what each crime weighs there and what heat costs. Rolled once from the town's id and size
     * (by the sea, a free port may come up) and kept; a town with nobody in it, or none at all, has no law.
     */
    public static Charter charter(ServerLevel level, UUID town) {
        SettlementData.Town t = SettlementData.get(level.getServer()).town(town).orElse(null);
        if (t == null || t.settlement.population() == 0) return Charter.of(Charter.Temper.LAWLESS);
        LawData data = LawData.get(level.getServer());
        Charter.Temper temper = data.temper(town).orElseGet(() -> {
            boolean coastal = t.settlement.biomes.stream().anyMatch(COAST::contains);
            Charter.Temper rolled = LawRules.temper(LawRules.seed(town), t.settlement.population(), coastal);
            data.temper(town, rolled);
            return rolled;
        });
        return Charter.of(temper);
    }

    /** Reports {@code witness} (a townsperson's id) holds against {@code offender} and has not yet carried. */
    public static List<Pending> pending(ServerLevel level, UUID witness, UUID offender) {
        return LawData.get(level.getServer()).pending().stream()
                .filter(p -> p.witness().equals(witness) && p.offender().equals(offender)).toList();
    }

    /** Every report still on its way against {@code offender}, soonest due first. */
    public static List<Pending> pendingAgainst(ServerLevel level, UUID offender) {
        return LawData.get(level.getServer()).pending().stream().filter(p -> p.offender().equals(offender))
                .sorted(Comparator.comparingLong(Pending::dueGameTime)).toList();
    }

    /** How many people hold copies of those same incidents, including the witness asked. */
    public static long witnessesTo(ServerLevel level, UUID witness, UUID offender) {
        return LawData.get(level.getServer()).copies(witness, offender).stream().map(Pending::witness).distinct().count();
    }

    /** Let only the undelivered reports for this hold-up lapse. */
    public static int loseTrail(ServerLevel level, UUID offender, Set<UUID> reports) {
        return LawData.get(level.getServer()).drop(p -> offender.equals(p.offender()) && reports.contains(p.id()));
    }

    /** Hush Money. A different theft of identical goods still has a different report id. */
    public static int hush(ServerLevel level, UUID witness, UUID offender) {
        LawData data = LawData.get(level.getServer());
        var ids = new java.util.HashSet<UUID>();
        for (Pending p : data.copies(witness, offender)) ids.add(p.id());
        return data.drop(p -> ids.contains(p.id()));
    }

    /** {@code witness} won't carry their reports against {@code offender} (bribed, scared, talked round). Returns how many were dropped. */
    public static int silence(ServerLevel level, UUID witness, UUID offender, LawEnds.Silence how) {
        return LawData.get(level.getServer()).drop(p -> p.witness().equals(witness) && p.offender().equals(offender));
    }

    /**
     * Clears {@code player}'s heat with {@code town} (fine paid, goods returned, time served, pardoned, guard bribed).
     * Reports still on their way there are dropped too: the slate is clean.
     */
    public static void clear(ServerLevel level, UUID town, UUID player, LawEnds.Clearance how) {
        Standing before = standing(level, town, player);
        LawData data = LawData.get(level.getServer());
        data.drop(p -> p.town().equals(town) && p.offender().equals(player));
        if (before.clean()) return;
        long today = today(level);
        data.setHeat(town, player, 0, today);
        for (Courts.Court c : courts(level, town)) data.setHeat(c.id(), player, 0, today);   // the warrants are served too
        tell(level, before, Standing.clean(town, player), Optional.empty());
    }

    /** Adds heat straight to the record, with no witness step: a guard saw it, or the player resisted or broke out. */
    public static void addHeat(ServerLevel level, UUID town, UUID player, int heat, Optional<Crime> cause) {
        if (heat == 0) return;
        Standing before = standing(level, town, player);
        LawData data = LawData.get(level.getServer());
        long today = today(level);
        data.setHeat(town, player, Math.max(0, data.heat(town, player, today) + heat), today);
        for (Courts.Court c : courts(level, town)) addWarrant(level, c.id(), player, RealmLaw.reach(heat, c.depth()));
        tell(level, before, standing(level, town, player), cause);
    }

    /** True when {@code stack} carries an owner's mark (it was lifted or taken and not cleaned). */
    public static boolean stolen(ItemStack stack) {
        return stack.has(LiftedMark.TYPE.get());
    }

    /** Whose mark {@code stack} carries, if any. */
    public static Optional<UUID> stolenFrom(ItemStack stack) {
        return Optional.ofNullable(stack.get(LiftedMark.TYPE.get())).map(LiftedMark::owner);
    }

    /** Unseen room theft with a live discovery deadline, offered by the original taker. */
    public static boolean undiscovered(ServerPlayer p, ItemStack stack) {
        return stolen(stack) && Burglar.fresh(p, stack);
    }

    /** Removes the owner's mark (a fence's work, or goods handed back are no longer stolen). Changes and returns {@code stack}. */
    public static ItemStack launder(ItemStack stack) {
        stack.remove(LiftedMark.TYPE.get());
        Burglar.clearMark(stack);
        return stack;
    }

    /** Hears every change in anyone's standing. */
    public static void listen(Listener listener) {
        LISTENERS.add(java.util.Objects.requireNonNull(listener));
    }

    // ---- inside the law ---------------------------------------------------------------------------------------------

    /** Tells every listener of a change. */
    static void tell(ServerLevel level, Standing before, Standing now, Optional<Crime> cause) {
        for (Listener l : LISTENERS) l.changed(level, before, now, cause);
    }

    /** The day heat fades by: the overworld's, as the towns' daily step counts it. */
    static long today(ServerLevel level) {
        return level.getServer().overworld().getDayTime() / 24_000L;
    }

    /** The game time reports fall due by (every level shares the overworld's clock). */
    static long now(ServerLevel level) {
        return level.getServer().overworld().getGameTime();
    }
}
