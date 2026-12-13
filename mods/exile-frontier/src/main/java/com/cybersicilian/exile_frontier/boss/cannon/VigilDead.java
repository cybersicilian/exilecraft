package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Vigil's dead (docs/stellar-cannon.md § The acolytes, #1961): {@value #ACOLYTES} {@link AcolyteEntity acolytes}
 * in the ring city's streets and houses, and a {@link RevenantEntity revenant} at each of the Cannon's four chargers.
 * The city's roll is kept with the Cannon ({@link CannonData}): a place on it is filled while nobody is near enough to
 * see it done (so a killed acolyte's is filled again once the street is empty), and a revenant struck down rises again
 * where it fell. When the Cannon fires they all go up as ash with the beam, the city's candles go out, and the roll is
 * closed: none come again.
 *
 * <p>The Vigil is Exile Wilderness's ({@code CannonPlan}, which Frontier doesn't depend on): its numbers are copied
 * here, as {@code KeepGarrison}'s are, and must move with it. The types are registered here so the Frontier's main
 * registry does not grow.
 */
public final class VigilDead {
    static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileFrontier.MOD_ID);

    public static final DeferredHolder<EntityType<?>, EntityType<AcolyteEntity>> ACOLYTE = ENTITIES.register("acolyte",
            () -> EntityType.Builder.<AcolyteEntity>of(AcolyteEntity::new, MobCategory.MISC).sized(0.6F, 1.8F)
                    .clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":acolyte"));
    public static final DeferredHolder<EntityType<?>, EntityType<RevenantEntity>> REVENANT = ENTITIES.register("revenant",
            () -> EntityType.Builder.<RevenantEntity>of(RevenantEntity::new, MobCategory.MISC).sized(0.6F, 1.8F)
                    .clientTrackingRange(10).build(ExileFrontier.MOD_ID + ":revenant"));

    /** The bore's axis ({@code CannonPlan.CENTRE_X}, {@code CENTRE_Z}). */
    static final int CENTRE_X = 0;
    static final int CENTRE_Z = 9876;
    /** The Kneeling Ring's deck, the terraces' inner radii and tops, the crown and its chargers ({@code CannonPlan}). */
    static final int DECK = 82;
    static final double[] RINGS = {40, 50, 68, 86, 104, 116};
    static final int[] TOPS = {DECK, 78, 74, 70, 66};
    static final int CROWN = 118;
    static final int[] CHARGERS = {45, 135, 225, 315};
    static final double CHARGER_R = 19;
    /** The cradle stands on the charger's cap, seven above the crown. */
    static final int CRADLE_ABOVE_CROWN = 7;
    /** The sea wall's outer face: the city's edge. */
    static final double EDGE = 122;

    /** Acolytes on the roll: one every fifteen degrees, by turns on the four terraces' promenades. */
    public static final int ACOLYTES = 24;
    /** A revenant's place on the roll is this plus its charger's number. */
    static final int REVENANT_SLOTS = 100;
    /** Where the acolytes kneel: the Kneeling Ring's inner half, clear of the candles in its outer half. */
    static final double KNEEL_R = 42.5;
    /** A revenant stands this many degrees round from its charger, clear of the plinth. */
    static final double POST_ASIDE = 12;
    /** A place is filled only while no player is this near it, and only while a player is this near the Cannon. */
    static final double UNSEEN = 24.0;
    static final double NEAR = 200.0;
    static final int EVERY = 200;
    /** Ticks a struck revenant lies before it rises, and how far from its post it may rise. */
    public static final int RISE_AFTER = 100;
    static final double RISE_REACH = 8.0;

    /** A revenant that fell and is yet to rise. Not saved: after a restart its place is simply filled again. */
    private record Rise(BlockPos at, int slot, BlockPos post, BlockPos charger, long due) {
    }

    private static final List<Rise> RISES = new ArrayList<>();

    private VigilDead() {
    }

    public static void register(IEventBus modBus) {
        ENTITIES.register(modBus);
        modBus.addListener((EntityAttributeCreationEvent e) -> {
            e.put(ACOLYTE.get(), VigilDeadEntity.attributes().build());
            e.put(REVENANT.get(), VigilDeadEntity.attributes().build());
        });
        NeoForge.EVENT_BUS.addListener(VigilDead::onServerTick);
        NeoForge.EVENT_BUS.addListener((StellarCannonFiredEvent e) -> shot(e.level(), e.muzzle()));
        NeoForge.EVENT_BUS.addListener((ServerStoppedEvent e) -> RISES.clear());
    }

    // ---- where things stand -----------------------------------------------------------------------------------------

    /** The block r out from the axis on a compass bearing (degrees clockwise from north), at height y. */
    static BlockPos at(double r, double bearing, int y) {
        double a = Math.toRadians(bearing);
        return new BlockPos(CENTRE_X + (int) Math.round(r * Math.sin(a)), y, CENTRE_Z + (int) Math.round(-r * Math.cos(a)));
    }

    private static double bearing(int slot) {
        return 7.5 + slot * (360.0 / ACOLYTES);
    }

    /** Where an acolyte lingers: on a terrace's promenade, between two streets. */
    static BlockPos home(int slot) {
        int ring = 1 + slot % (TOPS.length - 1);
        return at(RINGS[ring] + 2, bearing(slot), TOPS[ring] + 1);
    }

    /** Where it kneels at dusk: on the Kneeling Ring, on the line from its home to the bore. */
    static BlockPos kneelingPlace(int slot) {
        return at(KNEEL_R, bearing(slot), DECK + 1);
    }

    /** A charger's cradle, and where its revenant stands beside it on the crown. */
    static BlockPos cradle(int charger) {
        return at(CHARGER_R, CHARGERS[charger], CROWN + CRADLE_ABOVE_CROWN);
    }

    static BlockPos post(int charger) {
        return at(CHARGER_R, CHARGERS[charger] + POST_ASIDE, CROWN + 1);
    }

    /** Whether an entity stands in the Vigil, in the overworld. */
    static boolean inVigil(Entity e) {
        double dx = e.getX() - CENTRE_X, dz = e.getZ() - CENTRE_Z;
        return e.level().dimension() == Level.OVERWORLD && dx * dx + dz * dz <= EDGE * EDGE;
    }

    /** Whether no player is near enough to see an acolyte, or the place it would be moved to. */
    static boolean unseen(Entity e, BlockPos place) {
        return e.level() instanceof ServerLevel level && !anyoneNear(level, e.getX(), e.getZ(), UNSEEN)
                && !anyoneNear(level, place.getX(), place.getZ(), UNSEEN);
    }

    // ---- the roll ---------------------------------------------------------------------------------------------------

    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        ServerLevel level = server.overworld();
        rise(level);
        if (server.getTickCount() % EVERY != 71 || FoundryData.get(server).hasFlag(CannonShot.FLAG)
                || !anyoneNear(level, CENTRE_X, CENTRE_Z, NEAR)) {
            return;
        }
        BlockPos axis = new BlockPos(CENTRE_X, DECK, CENTRE_Z);
        if (!level.isLoaded(axis) || !CannonChargers.inCannon(level, axis)) {
            return; // a world without the Boundary Seas has no Cannon
        }
        CannonData roll = CannonData.get(server);
        for (int slot = 0; slot < ACOLYTES; slot++) {
            BlockPos home = home(slot);
            if (!roll.vigilTaken(slot) && canFill(level, home)) {
                AcolyteEntity acolyte = ACOLYTE.get().create(level);
                if (acolyte != null && station(level, acolyte, home, slot)) {
                    acolyte.lingerAt(home);
                    roll.vigilTake(slot);
                }
            }
        }
        for (int c = 0; c < CHARGERS.length; c++) {
            int slot = REVENANT_SLOTS + c;
            BlockPos post = post(c);
            if (!roll.vigilTaken(slot) && !rising(slot) && canFill(level, post)) {
                RevenantEntity revenant = REVENANT.get().create(level);
                if (revenant != null && station(level, revenant, post, slot)) {
                    revenant.keep(post, cradle(c));
                    roll.vigilTake(slot);
                }
            }
        }
    }

    private static boolean canFill(ServerLevel level, BlockPos at) {
        return level.isLoaded(at) && level.isPositionEntityTicking(at) && !level.getBlockState(at.below()).isAir()
                && !anyoneNear(level, at.getX(), at.getZ(), UNSEEN);
    }

    /** Puts one of the dead into the world at a place, on the roll at {@code slot}; false when it does not fit there. */
    static boolean station(ServerLevel level, VigilDeadEntity dead, BlockPos at, int slot) {
        dead.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, level.getRandom().nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(dead)) {
            return false;
        }
        EventHooks.finalizeMobSpawn(dead, level, level.getCurrentDifficultyAt(at), MobSpawnType.STRUCTURE, null);
        dead.slot(slot);
        level.addFreshEntity(dead);
        return true;
    }

    /** One of the dead was killed: its place on the roll opens, and a revenant is set to rise. */
    static void fell(ServerLevel level, VigilDeadEntity dead) {
        MinecraftServer server = level.getServer();
        if (dead.slot() >= 0) {
            CannonData.get(server).vigilFree(dead.slot());
        }
        if (!(dead instanceof RevenantEntity revenant) || level != server.overworld()
                || FoundryData.get(server).hasFlag(CannonShot.FLAG)) {
            return; // the Cannon stands in the overworld, and after its shot none rise
        }
        BlockPos post = revenant.hasRestriction() ? revenant.getRestrictCenter() : revenant.blockPosition();
        BlockPos at = revenant.blockPosition().closerThan(post, RISE_REACH) ? revenant.blockPosition() : post;
        RISES.add(new Rise(at, revenant.slot(), post, revenant.charger(), level.getGameTime() + RISE_AFTER));
    }

    private static boolean rising(int slot) {
        for (Rise r : RISES) {
            if (r.slot() == slot) {
                return true;
            }
        }
        return false;
    }

    /** Raises the revenants whose time has come, where they fell. After the shot none rise. */
    private static void rise(ServerLevel level) {
        if (RISES.isEmpty()) {
            return;
        }
        boolean fired = FoundryData.get(level.getServer()).hasFlag(CannonShot.FLAG);
        for (Iterator<Rise> it = RISES.iterator(); it.hasNext(); ) {
            Rise r = it.next();
            if (fired) {
                it.remove();
                continue;
            }
            if (level.getGameTime() < r.due() || !level.isLoaded(r.at())) {
                continue;
            }
            it.remove();
            RevenantEntity revenant = REVENANT.get().create(level);
            if (revenant == null || !station(level, revenant, r.at(), r.slot())) {
                continue; // its place is open on the roll, and is filled again when nobody is near
            }
            revenant.keep(r.post(), r.charger());
            if (r.slot() >= 0) {
                CannonData.get(level.getServer()).vigilTake(r.slot());
            }
            level.sendParticles(ParticleTypes.SOUL, r.at().getX() + 0.5, r.at().getY() + 0.8, r.at().getZ() + 0.5,
                    24, 0.3, 0.6, 0.3, 0.02);
            level.playSound(null, r.at(), SoundEvents.ZOMBIE_VILLAGER_CONVERTED, SoundSource.NEUTRAL, 0.8F, 0.6F);
        }
    }

    // ---- the shot ---------------------------------------------------------------------------------------------------

    /**
     * The Cannon has fired: every one of the dead within sight of the muzzle goes up as ash, and the Vigil's candles
     * go out. Those not loaded go up when they next wake ({@link VigilDeadEntity#customServerAiStep}); the roll fills
     * no more places once the flag is set.
     */
    public static void shot(ServerLevel level, BlockPos muzzle) {
        RISES.clear();
        AABB reach = new AABB(muzzle).inflate(CannonShot.AUDIENCE, 96.0, CannonShot.AUDIENCE);
        for (VigilDeadEntity dead : level.getEntitiesOfClass(VigilDeadEntity.class, reach)) {
            dead.goUp();
        }
        double dx = muzzle.getX() - CENTRE_X, dz = muzzle.getZ() - CENTRE_Z;
        if (level.dimension() == Level.OVERWORLD && dx * dx + dz * dz <= RINGS[0] * RINGS[0]) {
            snuffCandles(level);
        }
    }

    /** Puts out every lit candle on the Kneeling Ring and the terraces: on the paving, the biers and the columns. */
    private static void snuffCandles(ServerLevel level) {
        int edge = (int) Math.ceil(RINGS[RINGS.length - 1]);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        for (int x = -edge; x <= edge; x++) {
            for (int z = -edge; z <= edge; z++) {
                double r = Math.sqrt(x * x + z * z);
                if (r < RINGS[0] || r >= RINGS[RINGS.length - 1]) {
                    continue;
                }
                int ring = 0;
                while (ring < TOPS.length - 1 && r >= RINGS[ring + 1]) {
                    ring++;
                }
                p.set(CENTRE_X + x, TOPS[ring], CENTRE_Z + z);
                if (!level.isLoaded(p)) {
                    continue;
                }
                for (int y = TOPS[ring] + 1; y <= TOPS[ring] + 9; y++) {
                    p.setY(y);
                    BlockState state = level.getBlockState(p);
                    if (state.is(BlockTags.CANDLES) && state.hasProperty(BlockStateProperties.LIT)
                            && state.getValue(BlockStateProperties.LIT)) {
                        level.setBlock(p, state.setValue(BlockStateProperties.LIT, false), 3);
                    }
                }
            }
        }
    }

    private static boolean anyoneNear(ServerLevel level, double x, double z, double range) {
        for (ServerPlayer p : level.players()) {
            double dx = p.getX() - x, dz = p.getZ() - z;
            if (!p.isSpectator() && dx * dx + dz * dz <= range * range) {
                return true;
            }
        }
        return false;
    }
}
