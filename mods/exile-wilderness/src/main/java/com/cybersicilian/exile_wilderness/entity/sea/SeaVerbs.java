package com.cybersicilian.exile_wilderness.entity.sea;

import com.cybersicilian.exile.rules.calendar.Season;
import com.cybersicilian.exile.rules.weather.Forecast;
import com.cybersicilian.exile_core.sky.LocalSeasons;
import com.cybersicilian.exile_core.world.weather.Sky;
import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.entity.TargetBlocks;
import com.cybersicilian.exile_wilderness.entity.sea.SeaCreature.Kind;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

/**
 * What each sea creature does (#3624): one verb a kind, kept lean. {@link #tick} runs a kind's verb and may hand
 * back a spot for it to head to; the rest are the moments a verb hangs on: struck, touched, used, died, and whether a
 * spot is one it would be born at.
 */
final class SeaVerbs {
    /** What a hermit crab leaves behind when it moves into a better shell. */
    static final ResourceKey<LootTable> HERMIT_TRADE = ResourceKey.create(Registries.LOOT_TABLE, ExileWilderness.id("gameplay/hermit_crab_trade"));
    /** A day, in ticks: how long a hermit crab is content with a new shell. */
    private static final long DAY = 24000;
    /** How far below itself a man o' war's threads sting. */
    static final int THREADS = 5;
    private SeaVerbs() {
    }

    /** The kind's own rule for a spot to be born at, past "it is water". */
    static boolean spawns(Kind kind, LevelReader level, BlockPos pos) {
        return switch (kind) {
            case SNAILFISH -> snailfishHabitat(level, pos);
            case OARFISH -> OarfishDepth.deep(d -> level.getFluidState(pos.above(d)).is(FluidTags.WATER));
            case YETI_CRAB -> hotNear(level, pos, 6);
            case MAN_O_WAR -> !level.getFluidState(pos.above(2)).is(FluidTags.WATER);
            case HUMPBACK_WHALE -> humpbackSeason(level, pos);
            default -> true;
        };
    }

    /** Deep water no more than eight blocks over a solid floor, with no air gap. */
    static boolean snailfishHabitat(LevelReader level, BlockPos pos) {
        return BottomHabitat.contains(pos.getY(),
                d -> level.getFluidState(pos.below(d)).is(FluidTags.WATER),
                d -> level.getBlockState(pos.below(d)).isSolid());
    }

    /** Cold water in summer, the open sea the rest of the year; anywhere, in a world without local seasons. */
    private static boolean humpbackSeason(LevelReader level, BlockPos pos) {
        if (!(level instanceof net.minecraft.world.level.ServerLevelAccessor a) || !LocalSeasons.local(a.getLevel())) return true;
        boolean summer = LocalSeasons.at(a.getLevel(), pos).season() == Season.SUMMER;
        boolean cold = level.getBiome(pos).is(ExileWilderness.id("kelp_forest"));
        return humpbackSeasonAllows(summer, cold);
    }

    static boolean humpbackSeasonAllows(boolean summer, boolean cold) {
        return summer == cold;
    }

    /** A water column reaching unobstructed air within four blocks. */
    static boolean breachClear(LevelReader level, BlockPos pos) {
        for (int dy = 1; dy <= 4; dy++) {
            BlockPos above = pos.above(dy);
            if (level.getBlockState(above).isAir()) return true;
            if (!level.getFluidState(above).is(FluidTags.WATER)) return false;
        }
        return false;
    }

    /** Generated smokers have a magma tip up to seven blocks above their floor. */
    static boolean hotNear(LevelReader level, BlockPos pos, int reach) {
        BlockPos min = pos.offset(-reach, -3, -reach), max = pos.offset(reach, 7, reach);
        if (!TargetBlocks.mayContain(level, min, max, state -> state.is(Blocks.MAGMA_BLOCK))) return false;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            if (level.getBlockState(p).is(Blocks.MAGMA_BLOCK)) return true;
        }
        return false;
    }

    private static boolean kelp(BlockState state) {
        return state.is(Blocks.KELP) || state.is(Blocks.KELP_PLANT);
    }

    static boolean besideKelp(LevelReader level, BlockPos pos) {
        for (Direction direction : Direction.Plane.HORIZONTAL) {
            BlockState state = level.getBlockState(pos.relative(direction));
            if (kelp(state)) return true;
        }
        return false;
    }

    @Nullable
    static BlockPos kelpShelter(LevelReader level, BlockPos here) {
        BlockPos best = null;
        double distance = Double.MAX_VALUE;
        BlockPos min = here.offset(-6, -2, -6), max = here.offset(6, 2, 6);
        if (!TargetBlocks.mayContain(level, min, max, SeaVerbs::kelp)) return null;
        for (BlockPos p : BlockPos.betweenClosed(min, max)) {
            BlockState state = level.getBlockState(p);
            if (!kelp(state)) continue;
            for (Direction direction : Direction.Plane.HORIZONTAL) {
                BlockPos candidate = p.relative(direction);
                BlockState space = level.getBlockState(candidate);
                if (!level.getFluidState(candidate).is(FluidTags.WATER) || kelp(space)
                        || !space.getCollisionShape(level, candidate).isEmpty()) continue;
                double d = candidate.distSqr(here);
                if (d < distance) {
                    best = candidate.immutable();
                    distance = d;
                }
            }
        }
        return best;
    }

    /** The kind's verb, this tick. Returns where it should head, or null to wander as it pleases. */
    @Nullable
    static BlockPos tick(SeaCreature c, ServerLevel level) {
        int beat = c.tickCount + c.getId();
        BlockPos here = c.blockPosition();
        switch (c.kind) {
            case NARWHAL -> {
                // Only open a surface: embedded ice or a roof would not make a fishable hole.
                if (beat % 200 == 0 && net.neoforged.neoforge.event.EventHooks.canEntityGrief(level, c)) {
                    for (int dy = 1; dy <= 5; dy++) {
                        BlockPos up = here.above(dy);
                        if (level.getBlockState(up).is(BlockTags.ICE)) {
                            if (level.getBlockState(up.above()).isAir()) {
                                level.levelEvent(2001, up, net.minecraft.world.level.block.Block.getId(level.getBlockState(up)));
                                level.setBlockAndUpdate(up, Blocks.WATER.defaultBlockState());
                            }
                            break;
                        }
                        if (!level.getFluidState(up).is(FluidTags.WATER)) break;
                    }
                }
                return narwhalPodTarget(c);
            }
            case BELUGA -> {
                if (beat % 100 == 0 && builtNear(level, here)) {
                    level.playSound(null, c, SoundEvents.DOLPHIN_PLAY, SoundSource.NEUTRAL, 1.2F, 1.6F);
                    level.sendParticles(ParticleTypes.NOTE, c.getX(), c.getY() + 1, c.getZ(), 3, 0.5, 0.3, 0.5, 0);
                }
                return belugaBoatTarget(c, level);
            }
            case WALRUS -> {
                LivingEntity foe = c.getTarget();
                if (foe != null && foe.isAlive() && c.distanceToSqr(foe) < 256) {
                    c.bite(foe, 2.4, 30);
                    return foe.blockPosition();
                }
                c.setTarget(null);
                if (beat % 60 == 0) {
                    Player near = level.getNearestPlayer(c, 6);
                    if (near != null && !near.isCreative() && !near.isSpectator()) {
                        level.playSound(null, c, SoundEvents.POLAR_BEAR_WARNING, SoundSource.NEUTRAL, 1.0F, 0.7F);
                        c.getLookControl().setLookAt(near);
                    }
                }
            }
            case LEAFY_SEA_DRAGON -> {
                // Stay beside either part of a kelp stalk; otherwise periodically seek a wet neighbour.
                if (besideKelp(level, here)) return here;
                if (beat % 80 == 0) return kelpShelter(level, here);
            }
            case WOLF_EEL -> {
                // Never leaves the den; a hand within reach of it is bitten.
                Player near = level.getNearestPlayer(c, 2.2);
                if (near != null && !near.isCreative() && !near.isSpectator()) c.bite(near, 2.2, 60);
            }
            case MORAY -> {
                // The saved home is a den anchor, not a generated physical hole.
                Player near = c.home == null ? null : level.getEntitiesOfClass(Player.class,
                        new AABB(c.home).inflate(5), p -> p.isAlive() && p.isInWater()
                                && !p.isCreative() && !p.isSpectator()
                                && c.home.distToCenterSqr(p.position()) <= 25).stream()
                        .min(java.util.Comparator.comparingDouble(c::distanceToSqr)).orElse(null);
                c.flag(SeaCreature.OPEN, near != null || beat % 80 < 30);
                if (near != null && c.cooldown == 0) {
                    if (!c.bite(near, 1.8, 80)) return near.blockPosition();
                }
                return c.home;
            }
            case BASKING_SHARK -> {
                c.flag(SeaCreature.OPEN, true);
                // Small fish fall in behind it.
                if (beat % 40 == 0) {
                    for (AbstractFish f : level.getEntitiesOfClass(AbstractFish.class, c.getBoundingBox().inflate(12))) {
                        f.getNavigation().moveTo(c.getX(), c.getY(), c.getZ(), 1.2);
                    }
                }
                BlockPos krill = krill(c, level, beat);
                if (krill != null) return krill;
            }
            case HUMPBACK_WHALE -> {
                // Breaches: at the surface, now and then, it throws itself clear.
                if (beat % 600 == 0 && c.isInWater() && breachClear(level, here)) {
                    c.setDeltaMovement(c.getDeltaMovement().add(c.getLookAngle().x * 0.6, 1.1, c.getLookAngle().z * 0.6));
                    level.playSound(null, c, SoundEvents.PLAYER_SPLASH_HIGH_SPEED, SoundSource.NEUTRAL, 2.0F, 0.6F);
                }
                BlockPos krill = krill(c, level, beat);
                if (krill != null) return krill;
            }
            case WHALE_SHARK -> {
                BlockPos krill = krill(c, level, beat);
                if (krill != null) return krill;
            }
            case MAN_O_WAR -> {
                // Rides the surface; its threads sting whatever swims under it.
                if (beat % 10 == 0) {
                    AABB threads = new AABB(c.getX() - 0.6, c.getY() - THREADS, c.getZ() - 0.6, c.getX() + 0.6, c.getY(), c.getZ() + 0.6);
                    for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, threads,
                            e -> e != c && (!(e instanceof SeaCreature sea) || sea.kind != Kind.MAN_O_WAR)
                                    && level.getFluidState(e.blockPosition()).is(FluidTags.WATER))) {
                        e.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 0), c);
                        e.hurt(c.damageSources().mobAttack(c), 1);
                    }
                }
                if (level.getFluidState(here.above()).is(FluidTags.WATER)) return here.above(2);
            }
            case SARGASSUM_FROGFISH -> {
                // Still until a small fish passes, then one lunge.
                if (beat % 20 == 0) {
                    List<AbstractFish> prey = level.getEntitiesOfClass(AbstractFish.class, c.getBoundingBox().inflate(3));
                    c.flag(SeaCreature.OPEN, !prey.isEmpty());
                    if (!prey.isEmpty()) {
                        c.bite(prey.get(0), 3, 200);
                        return prey.get(0).blockPosition();
                    }
                }
            }
            case CUTTLEFISH -> {
                // Wears the colour of what lies under it.
                if (beat % 10 == 0) {
                    for (int y = here.getY() - 1; y >= level.getMinBuildHeight(); y--) {
                        BlockPos down = new BlockPos(here.getX(), y, here.getZ());
                        BlockState s = level.getBlockState(down);
                        if (!s.getFluidState().is(FluidTags.WATER) && !s.isAir()) {
                            c.tint(s.getMapColor(level, down).col);
                            break;
                        }
                    }
                }
            }
            case CLEANER_SHRIMP -> CleaningStation.tick(c, level);
            case HORSESHOE_CRAB -> {
                // Spring tides: on the nights of the full and the new moon it walks up the beach to spawn.
                boolean spring = HorseshoeShore.spawningNight(level.isNight(), level.getMoonPhase());
                if (spring && c.isInWater() && beat % 40 == 0) {
                    for (int i = 0; i < 10; i++) {
                        BlockPos p = level.getHeightmapPos(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                                here.offset(c.getRandom().nextInt(33) - 16, 0, c.getRandom().nextInt(33) - 16));
                        if (HorseshoeShore.isBeach(level, p)) return p;
                    }
                }
                if (spring && !c.isInWater() && HorseshoeShore.isBeach(level, here) && beat % 200 == 0) {
                    level.sendParticles(ParticleTypes.EGG_CRACK, c.getX(), c.getY() + 0.1, c.getZ(), 6, 0.3, 0.05, 0.3, 0);
                }
            }
            case VAMPIRE_SQUID -> {
                if (c.flag(SeaCreature.HIDDEN) && c.cooldown == 90) c.setInvisible(true);
                if (c.flag(SeaCreature.HIDDEN) && c.cooldown == 0) {
                    c.flag(SeaCreature.HIDDEN, false);
                    c.setInvisible(false);
                }
                Player near = level.getNearestPlayer(c, 4);
                if (near != null && !near.isSpectator() && !c.flag(SeaCreature.HIDDEN)) return vanish(c, level);
            }
            case OARFISH -> {
                var weather = Sky.outlook(level, here);
                boolean storm = OarfishDepth.storm(weather.thundering(), weather.next() == Forecast.Change.STORM,
                        weather.inTicks());
                int dy = OarfishDepth.direction(storm, d -> level.getFluidState(here.above(d)).is(FluidTags.WATER));
                if (dy != Integer.MIN_VALUE) return here.above(dy);
            }
            case SEA_CUCUMBER -> {
                // Works the ooze: now and then a pellet of clean clay. Keeps with its herd.
                if (beat % 2400 == 0 && c.onGround() && c.isInWater()) {
                    BlockState under = level.getBlockState(here.below());
                    if (under.is(Blocks.CLAY) || under.is(Blocks.GRAVEL) || under.is(BlockTags.DIRT) || under.is(BlockTags.SAND)) {
                        c.spawnAtLocation(Items.CLAY_BALL);
                    }
                }
                if (beat % 200 == 0) {
                    List<SeaCreature> herd = c.kin(12);
                    if (!herd.isEmpty() && c.distanceToSqr(herd.get(0)) > 25) return herd.get(0).blockPosition();
                }
            }
            case PACK_CRAB -> {
                if (beat % 20 == 0 && c.pack != null) c.flag(SeaCreature.LOADED, !c.pack.isEmpty());
            }
            case GULPER_EEL -> {
                // Comes to a line and swallows the lure whole.
                List<FishingHook> hooks = level.getEntitiesOfClass(FishingHook.class, c.getBoundingBox().inflate(10), FishingHook::isInWater);
                c.flag(SeaCreature.OPEN, !hooks.isEmpty());
                if (!hooks.isEmpty()) {
                    FishingHook hook = hooks.get(0);
                    if (c.distanceToSqr(hook) < 2.5) {
                        hook.discard();
                        c.memory++;
                        level.playSound(null, c, SoundEvents.GENERIC_EAT, SoundSource.NEUTRAL, 1.0F, 0.5F);
                    }
                    return hook.blockPosition();
                }
            }
            default -> {
            }
        }
        return null;
    }

    /** A separated pod member follows an older-id neighbour; close animals keep their own wander. */
    @Nullable
    static BlockPos narwhalPodTarget(SeaCreature c) {
        return c.kin(16).stream()
                .filter(other -> other.isAlive() && other.getId() < c.getId()
                        && c.distanceToSqr(other) > 36 && c.fits(c.level(), other.blockPosition()))
                .min(java.util.Comparator.comparingInt(SeaCreature::getId))
                .map(SeaCreature::blockPosition).orElse(null);
    }

    /** A whale or great shark heading for a krill swarm, and eating it on arrival. */
    @Nullable
    private static BlockPos krill(SeaCreature c, ServerLevel level, int beat) {
        if (beat % 20 != 0) return null;
        List<SeaCreature> swarms = level.getEntitiesOfClass(SeaCreature.class, c.getBoundingBox().inflate(24), k -> k.kind == Kind.KRILL_SWARM);
        if (swarms.isEmpty()) return null;
        SeaCreature swarm = swarms.get(0);
        if (c.distanceToSqr(swarm) < c.getBbWidth() * c.getBbWidth() + 2) {
            swarm.discard();
            c.heal(4);
            level.sendParticles(ParticleTypes.BUBBLE, swarm.getX(), swarm.getY(), swarm.getZ(), 12, 0.5, 0.5, 0.5, 0.02);
            return null;
        }
        return swarm.blockPosition();
    }

    /** Follow the nearest player-crewed boat only when its underwater destination is clear. */
    @Nullable
    static BlockPos belugaBoatTarget(SeaCreature c, ServerLevel level) {
        return level.getEntitiesOfClass(Boat.class, c.getBoundingBox().inflate(16), b ->
                b.isAlive() && b.getFirstPassenger() instanceof Player && belugaBoatWater(level, b.blockPosition()) != null)
                .stream().min(java.util.Comparator.comparingDouble(c::distanceToSqr))
                .map(b -> belugaBoatWater(level, b.blockPosition())).orElse(null);
    }

    @Nullable
    static BlockPos belugaBoatWater(LevelReader level, BlockPos boat) {
        for (int depth = 2; depth >= 1; depth--) {
            BlockPos p = boat.below(depth);
            if (level.getFluidState(p).is(FluidTags.WATER)
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) return p;
        }
        return null;
    }

    /** Something built within three chunks: a structure's start is recorded there. Reads loaded chunks only. */
    private static boolean builtNear(ServerLevel level, BlockPos here) {
        int cx = here.getX() >> 4, cz = here.getZ() >> 4;
        for (int dx = -3; dx <= 3; dx++) {
            for (int dz = -3; dz <= 3; dz++) {
                ChunkAccess chunk = level.getChunk(cx + dx, cz + dz, ChunkStatus.STRUCTURE_STARTS, false);
                if (chunk != null && chunk.getAllStarts().values().stream().anyMatch(s -> s.isValid())) return true;
            }
        }
        return false;
    }

    /** The vampire squid's trick: a burst of light, then nothing where it was; it is some way off by the time it shows. */
    private static BlockPos vanish(SeaCreature c, ServerLevel level) {
        level.sendParticles(ParticleTypes.GLOW, c.getX(), c.getY() + 0.3, c.getZ(), 30, 0.6, 0.6, 0.6, 0.05);
        level.playSound(null, c, SoundEvents.GLOW_SQUID_SQUIRT, SoundSource.NEUTRAL, 1.0F, 1.2F);
        c.flag(SeaCreature.HIDDEN, true);
        // Leave the cloak visible for half a second before disappearing.
        c.cooldown = 100;
        BlockPos away = c.wander(level);
        c.setDeltaMovement(c.getDeltaMovement().add((away.getX() - c.getX()) * 0.08, 0.1, (away.getZ() - c.getZ()) * 0.08));
        return away;
    }

    static void struck(SeaCreature c, DamageSource source) {
        if (c.kind == Kind.VAMPIRE_SQUID && c.level() instanceof ServerLevel level && !c.flag(SeaCreature.HIDDEN)) {
            c.target = vanish(c, level);
        }
        if (!(source.getEntity() instanceof LivingEntity by)) return;
        switch (c.kind) {
            case WALRUS -> {
                // Strike one and the herd answers.
                if (by instanceof Player p && (p.isCreative() || p.isSpectator())) return;
                c.setTarget(by);
                for (SeaCreature kin : c.kin(12)) kin.setTarget(by);
            }
            case LIONFISH -> {
                if (source.getDirectEntity() == by && by.getMainHandItem().isEmpty()) by.addEffect(new MobEffectInstance(MobEffects.POISON, 140, 1), c);
            }
            default -> {
            }
        }
    }

    static void touched(SeaCreature c, Player player) {
        if (c.kind == Kind.LIONFISH && !player.isCreative() && !player.hasEffect(MobEffects.POISON)) {
            player.addEffect(new MobEffectInstance(MobEffects.POISON, 60, 0), c);
        }
    }

    static InteractionResult used(SeaCreature c, Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean server = !c.level().isClientSide;
        switch (c.kind) {
            case WHALE_SHARK -> {
                // An empty hand takes hold of its fin.
                if (held.isEmpty() && !c.isVehicle()) {
                    if (server) player.startRiding(c);
                    return InteractionResult.sidedSuccess(!server);
                }
            }
            case HERMIT_CRAB -> {
                // A better shell: it moves in, and leaves what it had gathered.
                if (held.is(Items.NAUTILUS_SHELL)) {
                    if (server && c.level() instanceof ServerLevel level) {
                        long day = level.getGameTime() / DAY + 1;
                        if (c.memory == day) return InteractionResult.CONSUME;
                        c.memory = day;
                        c.flag(SeaCreature.LOADED, true);
                        held.consume(1, player);
                        LootParams params = new LootParams.Builder(level).withParameter(LootContextParams.ORIGIN, c.position())
                                .withParameter(LootContextParams.THIS_ENTITY, player).create(LootContextParamSets.GIFT);
                        level.getServer().reloadableRegistries().getLootTable(HERMIT_TRADE).getRandomItems(params).forEach(c::spawnAtLocation);
                        level.playSound(null, c, SoundEvents.TURTLE_EGG_CRACK, SoundSource.NEUTRAL, 1.0F, 1.4F);
                    }
                    return InteractionResult.sidedSuccess(!server);
                }
            }
            case PACK_CRAB -> {
                // Its load is on its back: open the pack by using the crab itself (#2246).
                if (c.pack != null && !held.is(Items.LEAD)) {
                    if (server) {
                        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ChestMenu(MenuType.GENERIC_9x2, id, inv, c.pack, 2), c.getDisplayName()));
                    }
                    return InteractionResult.sidedSuccess(!server);
                }
            }
            default -> {
            }
        }
        return InteractionResult.PASS;
    }

    /** A gulper that swallowed lures still has them: a length of line and a hook's iron for each. */
    static void died(SeaCreature c, ServerLevel level) {
        if (c.kind == Kind.GULPER_EEL) {
            for (long remaining = c.memory; remaining > 0; remaining -= 64) {
                int count = (int) Math.min(remaining, 64);
                c.spawnAtLocation(new ItemStack(Items.STRING, count));
                c.spawnAtLocation(new ItemStack(Items.IRON_NUGGET, count));
            }
        }
    }
}
