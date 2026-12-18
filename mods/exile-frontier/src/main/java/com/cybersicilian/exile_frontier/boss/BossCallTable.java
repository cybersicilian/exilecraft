package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.trial.BossCalls;
import com.cybersicilian.exile_core.trial.BossCalls.Call;
import com.cybersicilian.exile_core.trial.BossCalls.Called;
import com.cybersicilian.exile_core.trial.BossCalls.Need;
import com.cybersicilian.exile_frontier.boss.kaplan.KaplanEntity;
import com.cybersicilian.exile_frontier.boss.matriarch.SplinterMatriarchEntity;
import com.cybersicilian.exile_frontier.boss.mossback.MossbackEngineEntity;
import com.cybersicilian.exile_frontier.boss.ooze.OozeRegentEntity;
import com.cybersicilian.exile_frontier.boss.ooze.SoundingWeightItem;
import com.cybersicilian.exile_frontier.boss.selenarch.AirLureItem;
import com.cybersicilian.exile_frontier.boss.selenarch.SelenarchEntity;
import com.cybersicilian.exile_frontier.boss.anu.AnuEntity;
import com.cybersicilian.exile_frontier.boss.dreadlich.DreadLichEntity;
import com.cybersicilian.exile_frontier.boss.thrummother.ThrummotherEntity;
import com.cybersicilian.exile_frontier.boss.vohr.CharonsObolItem;
import com.cybersicilian.exile_frontier.boss.vohr.VohrYmTeratEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.EnumSet;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.SpawnEggItem;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * Frontier's bosses for {@code /exile boss <id>} (Exile Core's {@link BossCalls}, #2695), in ladder order. Each call
 * is its summon item's own half ({@link StormLensItem#call} and the rest) where it has one, so a called boss arrives as
 * a summoned one does: its reveal, its target, its arena. The sky its summon checks (night, a thunderstorm) the command
 * brings and holds; the place it checks is checked here and named when wrong. A boss with no summon yet (woken by a
 * shrine, a comb, a captive, an egg) is set down ahead of the caller, its arena centred on where they stand.
 */
public final class BossCallTable {
    private BossCallTable() {}

    /** One of a kind this close to the caller already, and the call is refused, as the summon items refuse. */
    private static final double ONE_NEAR = 128.0;
    /** How far the nearest gel pool may be for the Ooze Regent. */
    private static final int GEL_REACH = 24;
    /** How far Kaplan may kneel from the caller and still be woken. */
    private static final double KAPLAN_REACH = 256.0;

    public static void register() {
        add(FrontierRegistries.TOLLING_RING, "tolling_ring", "the Tolling Ring", EnumSet.of(Need.NIGHT, Need.OPEN_SKY), null, TollingRingEntity.class,
                (level, p) -> found(CrackedTuningForkItem.call(level, p)));
        add(FrontierRegistries.OOZE_REGENT, "ooze_regent", "the Ooze Regent", Set.of(), null, null, BossCallTable::ooze);
        add(FrontierRegistries.SPLINTER_MATRIARCH, "splinter_matriarch", "the Splinter Matriarch", Set.of(), null, SplinterMatriarchEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.SPLINTER_MATRIARCH, 10.0, (m, at) -> {})));
        add(FrontierRegistries.THRUMMOTHER, "thrummother", "the Thrummother", Set.of(), null, ThrummotherEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.THRUMMOTHER, 8.0, (q, at) -> {
                    q.setCentre(at);
                    q.setPersistenceRequired();
                })));
        add(FrontierRegistries.MOSSBACK_ENGINE, "mossback_engine", "the Mossback Engine", Set.of(), null, MossbackEngineEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.MOSSBACK_ENGINE, 10.0, (e, at) -> e.setCentre(at))));
        // Its returned form (#3380), beside the one it returns from, so a trial is called and recorded for each. The
        // call asks nothing of the Seal: it is for testing the fight, as the others skip their climbs.
        add(FrontierRegistries.MOSSBACK_ENGINE,
                com.cybersicilian.exile.rules.boss.Tempered.trialId("mossback_engine", com.cybersicilian.exile.rules.boss.Tempered.Form.STARBORN),
                "the Starborn Mossback Engine", Set.of(), null, MossbackEngineEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.MOSSBACK_ENGINE, 10.0, (e, at) -> {
                    e.setCentre(at);
                    e.temper();
                })));
        add(FrontierRegistries.FOUNDRY_KEEPER, "foundry_keeper", "the Foundry Keeper", EnumSet.of(Need.NIGHT), null, FoundryKeeperEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.FOUNDRY_KEEPER, 8.0, (k, at) -> k.setArena(at))));
        add(FrontierRegistries.SLAG_REGENT, "slag_regent", "the Slag Regent", Set.of(), Level.NETHER, SlagRegentEntity.class,
                (level, p) -> found(KindledCrucibleItem.call(level, p)));
        add(FrontierRegistries.GALE_ORRERY, "gale_orrery", "the Gale Orrery", EnumSet.of(Need.THUNDER), null, GaleOrreryEntity.class,
                BossCallTable::orrery);
        add(FrontierRegistries.VOHR_YM_TERAT, "vohr_ym_terat", "Vohr Ym Terat", EnumSet.of(Need.NIGHT, Need.OPEN_SKY), Level.OVERWORLD,
                VohrYmTeratEntity.class, (level, p) -> found(CharonsObolItem.call(level, p)));
        add(FrontierRegistries.SELENARCH, "selenarch", "the Selenarch", EnumSet.of(Need.OPEN_SKY), null, SelenarchEntity.class,
                (level, p) -> found(AirLureItem.call(level, p)));
        // The Gleam Consort rises ahead of the caller, its bed where it rose, until its End summon lands (#3025).
        add(FrontierRegistries.GLEAM_CONSORT, "gleam_consort", "the Gleam Consort", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.consort.GleamConsortEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.GLEAM_CONSORT, 10.0, (c, at) -> {
                    c.setCentre(at);
                    c.setPersistenceRequired();
                })));
        // The Escapement climbs out ahead of the caller, the dial centred where it stands, until the Winding Key lands (#3103).
        add(FrontierRegistries.ESCAPEMENT, "escapement", "the Escapement", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.escapement.EscapementEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.ESCAPEMENT, 10.0, (e, at) -> {
                    e.setCentre(at);
                    e.setPersistenceRequired();
                })));
        // The Crucible Wyrm rises from the floor ahead of the caller, its lap centred there, until the basin lands (#3104).
        add(FrontierRegistries.CRUCIBLE_WYRM, "crucible_wyrm", "the Crucible Wyrm", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.CRUCIBLE_WYRM, 14.0, (w, at) -> {
                    w.setCentre(at);
                    w.setPersistenceRequired();
                })));
        // The Arc Tyrant comes down ahead of the caller, its six caps ringed there, until the spire forest lands (#3105).
        add(FrontierRegistries.ARC_TYRANT, "arc_tyrant", "the Arc Tyrant", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.tyrant.ArcTyrantEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.ARC_TYRANT, 12.0, (t, at) -> {
                    t.setCentre(at);
                    t.setPersistenceRequired();
                })));
        // The Prism Choir comes down over the nearest tuning stone, as a lodged fork calls it, or over the caller (#3454).
        add(FrontierRegistries.PRISM_CHOIR, "prism_choir", "the Prism Choir", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.prism.PrismChoirEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.prism.MendedForkItem.callNear(level, p)));
        // Anu rises through the floor ahead of the caller, with no hall; his own summon is a Canopic Heart set on the
        // Weighing Hall's altar (WeighingAltarBlock, #3099).
        add(FrontierRegistries.ANU, "anu", "Anu", Set.of(), null, AnuEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.ANU, 12.0, (a, at) -> {
                    a.setCentre(at);
                    a.setPersistenceRequired();
                })));
        // The Dread Lich digs his nine graves where he is called until the Sepulchre and its register land (#3106).
        add(FrontierRegistries.DREAD_LICH, "dread_lich", "the Dread Lich", EnumSet.of(Need.NIGHT), null, DreadLichEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.DREAD_LICH, 12.0, (l, at) -> {
                    l.setCentre(at);
                    l.setPersistenceRequired();
                })));
        // The Lich Lord stands where he is called, with no Pale Court; his own summon is a lieutenant's Signet in the
        // throne of the Fortress of Solitude (LichThroneBlock).
        add(com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry.LICH_LORD, "lich_lord", "the Lich Lord", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.lichlord.LichLordEntity.class,
                (level, p) -> found(ahead(level, p, com.cybersicilian.exile_frontier.boss.lichlord.LichLordRegistry.LICH_LORD, 14.0, (l, at) -> {
                    l.setCentre(at);
                    l.setPersistenceRequired();
                })));
        // The Dread Queen is seated where she is called and her riders come out round her until the Hall of Standards
        // and the Seal of the Seneschal land (#3113).
        add(FrontierRegistries.DREAD_QUEEN, "dread_queen", "the Dread Queen", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.dreadqueen.DreadQueenEntity.class,
                (level, p) -> found(ahead(level, p, FrontierRegistries.DREAD_QUEEN, 16.0, (q, at) -> {
                    q.setCentre(at);
                    q.setPersistenceRequired();
                })));
        // The Sapper Leviathan rises at the end of its chain, anchored ahead of the caller as a rolled cask sets it (#2999).
        add(com.cybersicilian.exile_frontier.boss.leviathan.LeviathanRegistry.SAPPER_LEVIATHAN, "sapper_leviathan",
                "the Sapper Leviathan", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.leviathan.SapperLeviathanEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.leviathan.GorgingCaskItem.call(level, p)));
        // The Crane Foreman crawls out ahead of the caller, its yard centred there, until the Raising Yard lands (#3000).
        add(com.cybersicilian.exile_frontier.boss.foreman.ForemanRegistry.CRANE_FOREMAN, "crane_foreman",
                "the Crane Foreman", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.foreman.CraneForemanEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.foreman.WorkOrderItem.call(level, p)));
        // The Iron Harrier drops from its roost over the caller, the floor under them its deck, as a swung lure calls it (#3001).
        add(com.cybersicilian.exile_frontier.boss.harrier.HarrierRegistry.IRON_HARRIER, "iron_harrier",
                "the Iron Harrier", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.harrier.IronHarrierEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.harrier.FalconersLureItem.call(level, p)));
        // The Concord Engine musters round the caller: the cradle 20 blocks ahead on open floor, until the Muster Yard is found (#2074).
        add(com.cybersicilian.exile_frontier.boss.concord.ConcordRegistry.CONCORD_ENGINE, "concord_engine",
                "the Concord Engine", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.concord.ConcordEngineEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.concord.ConcordEngineEntity.callAt(level, p,
                        new com.cybersicilian.exile_frontier.boss.concord.ConcordYard(
                                net.minecraft.world.phys.Vec3.atBottomCenterOf(p.blockPosition().relative(p.getDirection(), 20)),
                                p.getDirection()))));
        // The Hundredcar comes up round the caller as if a Sounding Charge were struck at their feet (#3078).
        add(com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarRegistry.HUNDREDCAR, "hundredcar",
                "the Hundredcar", Set.of(), null,
                com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarEntity.class,
                (level, p) -> found(com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarEntity.call(level, p.blockPosition())));
        add(FrontierRegistries.KAPLAN, "kaplan", "Kaplan", Set.of(), null, null, BossCallTable::kaplan);
    }

    /** A boss's summon half: the boss, or why it would not come (#2695: the Ooze Regent and Kaplan name a place). */
    @FunctionalInterface
    private interface Summon {
        Called summon(ServerLevel level, ServerPlayer player);
    }

    /** A summon item's half that answers only with the boss or null: null is "could not be called here". */
    private static Called found(@Nullable LivingEntity boss) {
        return boss != null ? Called.of(boss) : Called.no("");
    }

    /**
     * Registers one call, its icon {@code type}'s spawn egg. {@code alone}, when given, refuses the call while one of that class lives within
     * {@link #ONE_NEAR} blocks.
     */
    private static void add(Supplier<? extends EntityType<?>> type, String id, String name, Set<Need> needs,
                            @Nullable ResourceKey<Level> dimension, @Nullable Class<? extends LivingEntity> alone, Summon summon) {
        BossCalls.register(new Call(id, name, needs, dimension, (level, p) -> {
            if (alone != null && !level.getEntitiesOfClass(alone, p.getBoundingBox().inflate(ONE_NEAR), LivingEntity::isAlive).isEmpty()) {
                return Called.no(Character.toUpperCase(name.charAt(0)) + name.substring(1) + " is already here.");
            }
            return summon.summon(level, p);
        }, () -> egg(type)));
    }

    /** The boss's spawn egg, the Bosses tab's icon (#2706); empty when it has none. */
    private static ItemStack egg(Supplier<? extends EntityType<?>> type) {
        SpawnEggItem egg = SpawnEggItem.byId(type.get());
        return egg == null ? ItemStack.EMPTY : new ItemStack(egg);
    }

    /**
     * The Orrery over the lightning rod beside the caller, as the lens calls it; over the caller with no rod. Its skies
     * are two, the overworld's and the Welkin's (#2044), so the place is checked here rather than as one dimension.
     */
    private static Called orrery(ServerLevel level, ServerPlayer p) {
        if (!StormLensItem.skyOf(level)) return Called.no("The Gale Orrery is called in the overworld or the Welkin.");
        BlockPos rod = StormLensItem.findRod(level, p);
        return found(StormLensItem.call(level, p, rod != null ? rod : p.blockPosition()));
    }

    /** The Regent out of the nearest gel pool, as the weight raises it. */
    private static Called ooze(ServerLevel level, ServerPlayer p) {
        BlockPos gel = SoundingWeightItem.nearestGel(level, p.blockPosition(), GEL_REACH);
        if (gel == null) return Called.no("The Ooze Regent rises from a slime island's gel pool: stand within "
                + GEL_REACH + " blocks of one.");
        OozeRegentEntity regent = SoundingWeightItem.raise(level, gel);
        return regent != null ? Called.of(regent)
                : Called.no("That pool won't hold the Ooze Regent: its island needs 12 blocks of standing room all round, and one Regent to an island.");
    }

    /** Kaplan wakes in his keep: the floor he fights on is the keep's, so he is never set down elsewhere. */
    private static Called kaplan(ServerLevel level, ServerPlayer p) {
        KaplanEntity nearest = null;
        for (KaplanEntity k : level.getEntitiesOfClass(KaplanEntity.class, p.getBoundingBox().inflate(KAPLAN_REACH), LivingEntity::isAlive)) {
            if (nearest == null || k.distanceToSqr(p) < nearest.distanceToSqr(p)) nearest = k;
        }
        if (nearest == null) return Called.no("Kaplan fights only in his keep at the Core's centre: go within "
                + (int) KAPLAN_REACH + " blocks of him.");
        nearest.setTarget(p);
        nearest.wake();
        return Called.of(nearest);
    }

    /**
     * A boss with no summon of its own yet, set down {@code ahead} blocks before the caller (raised out of anything
     * solid), facing them, then {@code setup} with the caller's block as its arena's centre.
     */
    private static <T extends Mob> @Nullable LivingEntity ahead(ServerLevel level, ServerPlayer p,
                                                                Supplier<? extends EntityType<T>> type, double ahead,
                                                                BiConsumer<T, BlockPos> setup) {
        T boss = type.get().create(level);
        if (boss == null) return null;
        Vec3 spot = p.position().add(Vec3.directionFromRotation(0.0F, p.getYRot()).scale(ahead));
        BlockPos at = BlockPos.containing(spot);
        for (int up = 0; up < 8 && !level.getBlockState(at).getCollisionShape(level, at).isEmpty(); up++) at = at.above();
        float yaw = (float) (Mth.atan2(p.getZ() - spot.z, p.getX() - spot.x) * Mth.RAD_TO_DEG) - 90.0F;
        boss.moveTo(spot.x, at.getY(), spot.z, yaw, 0.0F);
        boss.setYHeadRot(yaw);
        setup.accept(boss, p.blockPosition());
        boss.setTarget(p);
        level.addFreshEntity(boss);
        return boss;
    }
}
