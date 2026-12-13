package com.cybersicilian.exile_frontier.boss.hollowstar;

import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.cannon.CannonScene;
import com.cybersicilian.exile_frontier.boss.cannon.CannonShot;
import com.cybersicilian.exile_frontier.boss.cannon.StellarCannonFiredEvent;
import com.cybersicilian.exile_frontier.foundry.CryoWake;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.jetbrains.annotations.Nullable;

/**
 * The arrival (docs/bosses/20-hollow-star.md § Summon and arena; #3454): the Stellar Cannon's shot opens a rift in
 * its muzzle for one night, and whoever steps off the crown into the gun's mouth comes out on the Landing in the
 * Dark Realm ({@code exile_frontier:dark_realm}, an empty black dimension), where the Star hangs
 * {@link HollowStarEntity#LANDING} blocks south and the fight lays its own ground. Those who watched the shot (S4)
 * are carried through when the scene ends.
 *
 * <p>The first arrival brings the Star if none hangs there. Once it has fallen a shot brings none: the Realm is the
 * emptied one, where the Starwatch charts raise the Echoes ({@code boss/echoes/StarwatchChartItem}). Before the fight
 * starts, and after a reset, a player who sneaks at the Landing's middle for {@value #LEAVE} ticks goes back to the
 * crown while the rift is open. When the Star falls everyone still in the Realm wakes in their own pod in the Wake
 * Hall, with no Iteration added ({@link CryoWake#recall}): after S5 for those who watched it, {@value #HOME_AFTER}
 * ticks after its death for the rest.
 */
public final class HollowRift {
    public static final ResourceKey<Level> REALM = ResourceKey.create(Registries.DIMENSION, ExileFrontier.id("dark_realm"));
    /** Where feet stand at the Landing's middle, and where the Star hangs: 68 south of it, its field two under it. */
    public static final Vec3 LANDING = new Vec3(0.5, 100.0, 0.5);
    static final Vec3 STAR = new Vec3(LANDING.x, LANDING.y + 2.0, LANDING.z + HollowStarEntity.LANDING);
    /** The gun's mouth: this far round the bore's middle, from 4 under the crown's walk to 12 over it. */
    static final double MOUTH = 13.0;
    static final int MOUTH_DOWN = 4, MOUTH_UP = 12;
    static final int LEAVE = 40, HOME_AFTER = 300;
    static final double LEAVE_REACH = 1.5;

    private static final Map<UUID, Integer> LEAVING = new HashMap<>();
    /** Who has been sent home since the Star last fell, and the server tick the rest are. */
    private static final Set<UUID> HOME = new HashSet<>();
    private static long homeAt = Long.MAX_VALUE;

    private HollowRift() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(HollowRift::onFired);
        NeoForge.EVENT_BUS.addListener(HollowRift::onServerTick);
        CannonScene.afterShot(HollowRift::arrive);
    }

    // ---- the rule ----

    /** Whether the rift a shot at {@code fired} opened is still open at {@code now}: one night. */
    static boolean open(long fired, long now) {
        return fired != Long.MIN_VALUE && now >= fired && now - fired < CannonShot.COOLING;
    }

    /** Whether {@code at} is in the gun's mouth over {@code muzzle}. */
    static boolean inMouth(BlockPos muzzle, Vec3 at) {
        double dx = at.x - (muzzle.getX() + 0.5), dz = at.z - (muzzle.getZ() + 0.5);
        return dx * dx + dz * dz <= MOUTH * MOUTH && at.y >= muzzle.getY() - MOUTH_DOWN && at.y <= muzzle.getY() + MOUTH_UP;
    }

    /** Where the {@code i}th of {@code n} arrivals stands on the Landing: a ring of radius 3 round its middle. */
    static Vec3 place(int i, int n) {
        if (n <= 1) return LANDING;
        double a = Math.PI * 2.0 * i / n;
        return LANDING.add(Math.cos(a) * 3.0, 0.0, Math.sin(a) * 3.0);
    }

    // ---- the shot ----

    private static void onFired(StellarCannonFiredEvent event) {
        Data data = Data.get(event.level().getServer());
        data.muzzle = event.muzzle();
        data.level = event.level().dimension();
        data.fired = event.level().getGameTime();
        data.setDirty();
    }

    /** The Dark Realm, or null when the pack does not load it. */
    public static @Nullable ServerLevel realm(MinecraftServer server) {
        return server.getLevel(REALM);
    }

    /** The Star that hangs over the Realm's field, alive; null when there is none. */
    static @Nullable HollowStarEntity star(ServerLevel realm) {
        List<HollowStarEntity> stars = realm.getEntitiesOfClass(HollowStarEntity.class,
                new AABB(STAR, STAR).inflate(40.0), HollowStarEntity::isAlive);
        return stars.isEmpty() ? null : stars.get(0);
    }

    /** Carries the group to the Landing, and brings the Star if none hangs there. */
    public static void arrive(ServerLevel from, List<ServerPlayer> group) {
        ServerLevel realm = realm(from.getServer());
        if (realm == null || group.isEmpty()) return;
        realm.getChunk(BlockPos.containing(STAR)); // loaded, so the Star can be looked for and set there
        floor(realm);
        // Once it has fallen the Realm is the emptied one, where the Echoes rise: a later shot brings no Star (its
        // repeat fights are the Recurrence's).
        if (!FoundryData.get(from.getServer()).hasFlag(HollowStarEntity.FLAG) && star(realm) == null) {
            HollowStarEntity star = FrontierRegistries.HOLLOW_STAR.get().create(realm);
            if (star != null) {
                star.moveTo(STAR.x, STAR.y, STAR.z, HollowStarEntity.YAW, 0.0F);
                realm.addFreshEntity(star); // its arena lays the Landing and the field on its first tick
            }
        }
        for (int i = 0; i < group.size(); i++) {
            ServerPlayer p = group.get(i);
            Vec3 to = place(i, group.size());
            from.sendParticles(ParticleTypes.REVERSE_PORTAL, p.getX(), p.getY() + 1.0, p.getZ(), 30, 0.4, 0.8, 0.4, 0.1);
            p.stopRiding();
            p.fallDistance = 0.0F;
            p.teleportTo(realm, to.x, to.y + 1.0, to.z, 0.0F, 0.0F); // facing south, at the Star; a block up, onto the slab
            realm.playSound(null, to.x, to.y, to.z, SoundEvents.PORTAL_TRAVEL, SoundSource.PLAYERS, 0.4F, 0.6F);
        }
    }

    /** The Landing's slab, where nothing lies under its middle yet (the Star's arena lays its own over this). */
    static void floor(ServerLevel realm) {
        BlockPos mid = BlockPos.containing(LANDING).below();
        if (!realm.getBlockState(mid).isAir()) return;
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                realm.setBlock(mid.offset(dx, 0, dz), Blocks.POLISHED_DEEPSLATE.defaultBlockState(), 3);
                realm.setBlock(mid.offset(dx, -1, dz), Blocks.DEEPSLATE_BRICKS.defaultBlockState(), 3);
            }
        }
    }

    // ---- every tick ----

    private static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        Data data = Data.get(server);
        ServerLevel at = data.muzzle == null ? null : server.getLevel(data.level);
        boolean open = at != null && open(data.fired, at.getGameTime());
        if (open) mouth(at, data.muzzle);
        ServerLevel realm = realm(server);
        if (realm == null) return;
        if (server.getTickCount() >= homeAt) {
            homeAt = Long.MAX_VALUE;
            home(realm.getPlayers(p -> p.isAlive() && !Scenes.held(p)));
        }
        if (open) leave(realm, at, data.muzzle);
        else LEAVING.clear();
    }

    /** The rift in the gun's mouth: its light, and whoever steps into it. */
    private static void mouth(ServerLevel level, BlockPos muzzle) {
        if (level.getGameTime() % 10 == 0) {
            level.sendParticles(ParticleTypes.END_ROD, muzzle.getX() + 0.5, muzzle.getY() + 1.0, muzzle.getZ() + 0.5,
                    40, MOUTH * 0.5, 0.5, MOUTH * 0.5, 0.01);
            level.sendParticles(ParticleTypes.REVERSE_PORTAL, muzzle.getX() + 0.5, muzzle.getY() + 2.0, muzzle.getZ() + 0.5,
                    30, MOUTH * 0.4, 1.5, MOUTH * 0.4, 0.05);
        }
        if (level.getGameTime() % 80 == 0) {
            level.playSound(null, muzzle, SoundEvents.BEACON_AMBIENT, SoundSource.BLOCKS, 4.0F, 0.5F);
        }
        List<ServerPlayer> in = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && !Scenes.held(p)
                && inMouth(muzzle, p.position()));
        if (!in.isEmpty()) arrive(level, in);
    }

    /** The way back: sneaking at the Landing's middle, while the fight is not on. */
    private static void leave(ServerLevel realm, ServerLevel crownLevel, BlockPos muzzle) {
        HollowStarEntity star = star(realm);
        if (star != null && star.arena().started()) {
            LEAVING.clear();
            return;
        }
        if (realm.getGameTime() % 10 == 0) {
            realm.sendParticles(ParticleTypes.REVERSE_PORTAL, LANDING.x, LANDING.y + 1.0, LANDING.z, 6, 0.5, 0.8, 0.5, 0.02);
        }
        Set<UUID> here = new HashSet<>();
        for (ServerPlayer p : realm.getPlayers(q -> q.isAlive() && q.isShiftKeyDown()
                && q.position().distanceToSqr(LANDING) <= LEAVE_REACH * LEAVE_REACH)) {
            here.add(p.getUUID());
            if (LEAVING.merge(p.getUUID(), 1, Integer::sum) < LEAVE) continue;
            LEAVING.remove(p.getUUID());
            // Onto the crown's walk, just outside the mouth, facing the bore.
            p.fallDistance = 0.0F;
            p.teleportTo(crownLevel, muzzle.getX() + 0.5, muzzle.getY() + 1.0, muzzle.getZ() + 0.5 + MOUTH + 3.0, 180.0F, 0.0F);
        }
        LEAVING.keySet().retainAll(here);
    }

    // ---- the pods ----

    /** The Star has fallen: nobody has been sent home yet, and those no scene holds are in {@link #HOME_AFTER} ticks. */
    static void fell(MinecraftServer server) {
        HOME.clear();
        homeAt = server.getTickCount() + HOME_AFTER;
    }

    /** Each of {@code players} still in the Realm wakes in their own pod, once; with no free pod, at the world's spawn. */
    static void home(List<ServerPlayer> players) {
        for (ServerPlayer p : players) {
            if (p.level().dimension() != REALM || !HOME.add(p.getUUID())) continue;
            p.fallDistance = 0.0F;
            if (CryoWake.recall(p)) continue;
            ServerLevel overworld = p.server.overworld();
            BlockPos spawn = overworld.getSharedSpawnPos();
            p.teleportTo(overworld, spawn.getX() + 0.5, spawn.getY(), spawn.getZ() + 0.5, 0.0F, 0.0F);
        }
    }

    // ---- what is kept ----

    /** The last shot: where its muzzle is and when it fired. */
    static final class Data extends SavedData {
        private static final String NAME = "exile_frontier_hollow_rift";
        @Nullable BlockPos muzzle;
        ResourceKey<Level> level = Level.OVERWORLD;
        long fired = Long.MIN_VALUE;

        static Data get(MinecraftServer server) {
            return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(Data::new, Data::load, null), NAME);
        }

        private static Data load(CompoundTag tag, HolderLookup.Provider registries) {
            Data d = new Data();
            if (tag.contains("Muzzle")) d.muzzle = BlockPos.of(tag.getLong("Muzzle"));
            if (tag.contains("Level")) {
                d.level = ResourceKey.create(Registries.DIMENSION, net.minecraft.resources.ResourceLocation.parse(tag.getString("Level")));
            }
            if (tag.contains("Fired")) d.fired = tag.getLong("Fired");
            return d;
        }

        @Override
        public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
            if (muzzle != null) tag.putLong("Muzzle", muzzle.asLong());
            tag.putString("Level", level.location().toString());
            tag.putLong("Fired", fired);
            return tag;
        }
    }
}
