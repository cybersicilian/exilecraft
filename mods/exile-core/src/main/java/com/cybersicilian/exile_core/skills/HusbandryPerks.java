package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.body.continence.LivestockNightSoil;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BeehiveBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Husbandry's perks on the keeper's own ground (#2421, #1818):
 * <ul>
 *   <li><b>Rotational Grazing</b>: livestock within {@value #GRAZE_REACH} blocks manure crops and regrow dirt to grass.</li>
 *   <li><b>Pollination Routes</b>: hives within {@value #HIVE_CHUNKS} chunks send bees to quicken nearby crops.</li>
 *   <li><b>Hive Reading</b> ({@link #HIVE_READING}): sneak-use an empty hand on a hive or apiary to read its honey,
 *       colony, nearby flowers, and climate diegetically via {@link Cue}.</li>
 *   <li><b>Swarm Calling</b> ({@link #SWARM_CALLING}): sneak-use an empty beehive on a thriving hive to split a new
 *       starter colony into the held hive.</li>
 *   <li><b>Training</b> ({@link #TRAINING}): sneak-use a stick or bone on a tamed wolf to toggle guard/herd stance;
 *       sneak-whistle with a stick in air to call your nearest owned horse within {@value #WHISTLE_RANGE} blocks.</li>
 *   <li><b>Drover</b> ({@link #DROVER}): sneak-use a lead or wheat to rally nearby livestock within
 *       {@value #DROVE_RANGE} blocks to follow cross-country at a brisk pace.</li>
 * </ul>
 */
public final class HusbandryPerks {
    public static final String GRAZING = "husbandry.rotational_grazing", POLLINATION = "husbandry.pollination_routes",
            HIVE_READING = "husbandry.hive_reading", SWARM_CALLING = "husbandry.swarm_calling",
            TRAINING = "husbandry.training", DROVER = "husbandry.drover",
            MILKING_PARLOUR = "husbandry.milking_parlour", TRUE_QUEEN = "husbandry.true_queen",
            DRAFT_LINE = "husbandry.draft_line";
    public static final String PEDIGREE = "husbandry.pedigree", CROSSBREED = "husbandry.crossbreed",
            HARDY_LINE = "husbandry.hardy_line", WILD_BLOOD = "husbandry.wild_blood";
    static final String DOG_MODE_KEY = "exile_dog_mode", DRAFT_KEY = "exile_draft_line";
    private static final java.util.Set<Long> TRUE_QUEENS = new java.util.HashSet<>();
    static final int GRAZE_EVERY = 200, ROUTE_EVERY = 200, DOG_EVERY = 60, GRAZE_REACH = 24, HIVE_CHUNKS = 2,
            ROUTE = 8, FLIGHTS = 6, MAX_GRAZERS = 24, MAX_HIVES = 8, FLOWER_RADIUS = 6,
            WHISTLE_RANGE = 48, DROVE_RANGE = 16, MAX_DROVE = 12;
    /** The chance a grazer manures the ground at its feet on one pass. */
    static final double MANURE = 0.15;

    private HusbandryPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HusbandryPerks::onTick);
        NeoForge.EVENT_BUS.addListener(HusbandryPerks::onBlockUse);
        NeoForge.EVENT_BUS.addListener(HusbandryPerks::onItemUse);
        NeoForge.EVENT_BUS.addListener(HusbandryPerks::onEntityUse);
    }

    /** True when the hive at {@code pos} holds a true-breeding queen ({@link #TRUE_QUEEN}). */
    public static boolean isTrueQueen(BlockPos pos) {
        return TRUE_QUEENS.contains(pos.asLong());
    }

    /** True when {@code mob} was bred/trained as strong Draft Line stock ({@link #DRAFT_LINE}). */
    public static boolean isDraftStock(net.minecraft.world.entity.LivingEntity mob) {
        return mob.getPersistentData().getBoolean(DRAFT_KEY);
    }

    /** True when {@code state} is a dairy parlour basin/hopper station ({@link #MILKING_PARLOUR}). */
    public static boolean isParlourStation(BlockState state) {
        return state.is(Blocks.CAULDRON) || state.is(Blocks.HOPPER)
                || net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath().contains("basin");
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (p.tickCount % GRAZE_EVERY == 0 && ExileSkills.has(p, GRAZING)) graze(p);
        if (p.tickCount % ROUTE_EVERY == 7 && ExileSkills.has(p, POLLINATION)) pollinate(p);
        if (p.tickCount % DOG_EVERY == 17 && ExileSkills.has(p, TRAINING)) workTrainedDogs(p);
        if (p.tickCount % GRAZE_EVERY == 23 && ExileSkills.has(p, MILKING_PARLOUR)) queueParlour(p);
    }

    /** Milking Parlour: nearby dairy cows and goats line up neatly at the parlour cauldron/basin. */
    private static void queueParlour(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos station = null;
        for (BlockPos probe : BlockPos.betweenClosed(p.blockPosition().offset(-8, -2, -8), p.blockPosition().offset(8, 2, 8))) {
            if (level.isLoaded(probe) && isParlourStation(level.getBlockState(probe))) {
                station = probe.immutable();
                break;
            }
        }
        if (station == null) return;
        for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(12),
                a -> a.isAlive() && !a.isBaby() && (a instanceof net.minecraft.world.entity.animal.Cow
                        || a instanceof net.minecraft.world.entity.animal.goat.Goat))) {
            a.getNavigation().moveTo(station.getX() + 0.5, station.getY(), station.getZ() + 0.5, 1.0);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, a.getX(), a.getY() + 1.0, a.getZ(), 1, 0.15, 0.1, 0.15, 0);
        }
    }

    /** Hive Reading, Swarm Calling, True Queen (honey bottle on hive), and Drover (sneak-lead/wheat). */
    private static void onBlockUse(PlayerInteractEvent.RightClickBlock e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ServerLevel level = p.serverLevel();
        BlockPos pos = e.getPos();
        BlockEntity be = level.getBlockEntity(pos);
        ItemStack held = p.getMainHandItem();

        if (be != null && hive(be)) {
            if (held.isEmpty() && ExileSkills.has(p, HIVE_READING)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                readHive(p, level, pos, be);
                return;
            }
            if (held.is(Items.BEEHIVE) && ExileSkills.has(p, SWARM_CALLING)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                splitSwarm(p, level, pos, be, held);
                return;
            }
            if (held.is(Items.HONEY_BOTTLE) && ExileSkills.has(p, TRUE_QUEEN)) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
                TRUE_QUEENS.add(pos.asLong());
                if (be instanceof BeehiveBlockEntity hive && !hive.isFull()) {
                    hive.storeBee(BeehiveBlockEntity.Occupant.create(0));
                }
                if (!p.getAbilities().instabuild) {
                    held.shrink(1);
                    if (!p.getInventory().add(new ItemStack(Items.GLASS_BOTTLE))) p.drop(new ItemStack(Items.GLASS_BOTTLE), false);
                }
                level.playSound(null, pos, SoundEvents.BEEHIVE_ENTER, SoundSource.BLOCKS, 0.9F, 1.2F);
                Cue.done(level, pos);
                ExileXp.awardFirst(p, Skill.HUSBANDRY, 5.0, "true_queen:" + pos.asLong());
                return;
            }
        }
        if ((held.is(Items.LEAD) || held.is(Items.WHEAT)) && ExileSkills.has(p, DROVER)) {
            if (driveHerd(p) > 0) {
                e.setCanceled(true);
                e.setCancellationResult(InteractionResult.SUCCESS);
            }
        }
    }

    /** Training (sneak-whistle with stick calls owned horse) and Drover (sneak-lead/wheat in air rallies herd). */
    private static void onItemUse(PlayerInteractEvent.RightClickItem e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        if (held.is(Items.STICK) && ExileSkills.has(p, TRAINING) && callHorse(p)) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if ((held.is(Items.LEAD) || held.is(Items.WHEAT)) && ExileSkills.has(p, DROVER) && driveHerd(p) > 0) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        }
    }

    /** Training (stick/bone on wolf) and Draft Line (hay block on tamed horse or grown cow for hauling strength). */
    private static void onEntityUse(PlayerInteractEvent.EntityInteract e) {
        if (e.getHand() != InteractionHand.MAIN_HAND || !(e.getEntity() instanceof ServerPlayer p)
                || !p.isSecondaryUseActive() || !NicheActs.real(p)) return;
        ItemStack held = p.getMainHandItem();
        ServerLevel level = p.serverLevel();

        if (held.is(Items.HAY_BLOCK) && ExileSkills.has(p, DRAFT_LINE)
                && (e.getTarget() instanceof AbstractHorse || e.getTarget() instanceof net.minecraft.world.entity.animal.Cow)
                && e.getTarget() instanceof Animal draft && !draft.isBaby()) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            draft.getPersistentData().putBoolean(DRAFT_KEY, true);
            draft.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 1200, 0, true, false));
            draft.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 1200, 0, true, false));
            if (!p.getAbilities().instabuild) held.shrink(1);
            level.playSound(null, draft.blockPosition(), SoundEvents.HORSE_EAT, SoundSource.NEUTRAL, 0.9F, 1.0F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, draft.getX(), draft.getY() + 1.2, draft.getZ(), 6, 0.3, 0.2, 0.3, 0);
            ExileXp.awardFirst(p, Skill.HUSBANDRY, 5.0, "draft_line:" + draft.getType());
            return;
        }

        if (!ExileSkills.has(p, TRAINING) || !(e.getTarget() instanceof Wolf wolf) || !wolf.isOwnedBy(p)) return;
        if (!held.is(Items.STICK) && !held.is(Items.BONE)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        String next = "guard".equals(dogMode(wolf)) ? "herd" : "guard";
        wolf.getPersistentData().putString(DOG_MODE_KEY, next);
        level.playSound(null, wolf.blockPosition(), SoundEvents.WOLF_AMBIENT, SoundSource.NEUTRAL, 0.9F,
                "guard".equals(next) ? 0.85F : 1.25F);
        level.sendParticles("guard".equals(next) ? ParticleTypes.CRIT : ParticleTypes.HEART,
                wolf.getX(), wolf.getY() + 0.8, wolf.getZ(), 5, 0.25, 0.2, 0.25, 0.02);
        ExileXp.awardFirst(p, Skill.HUSBANDRY, 3.0, "train_dog:" + next);
    }

    /** Returns a trained wolf's active stance ("guard", "herd", or empty when untrained). */
    public static String dogMode(Wolf wolf) {
        return wolf.getPersistentData().getString(DOG_MODE_KEY);
    }

    /** Hive Reading: inspects colony population, honey fill, climate, and nearby flowers via diegetic Cues. */
    static void readHive(ServerPlayer p, ServerLevel level, BlockPos pos, BlockEntity be) {
        BlockState state = level.getBlockState(pos);
        int honey = state.hasProperty(BeehiveBlock.HONEY_LEVEL) ? state.getValue(BeehiveBlock.HONEY_LEVEL) : 0;
        Cue.glance(p, pos, Cue.Gauge.PROGRESS, honey / 5.0, new ItemStack(Items.HONEYCOMB));
        if (be instanceof BeehiveBlockEntity hive && hive.isEmpty()) {
            Cue.no(p, pos, Why.EMPTY);
            return;
        }
        if (level.getBiome(pos).value().coldEnoughToSnow(pos)) {
            Cue.no(p, pos, Why.PLACE);
            return;
        }
        if (level.isRainingAt(pos.above())) {
            Cue.no(p, pos, Why.WET);
            return;
        }
        if (!hasFlowersNear(level, pos)) {
            Cue.want(p, pos, new ItemStack(Items.DANDELION));
            return;
        }
        Cue.done(level, pos);
        level.playSound(null, pos, SoundEvents.BEEHIVE_WORK, SoundSource.BLOCKS, 0.8F, 1.1F);
        ExileXp.awardFirst(p, Skill.HUSBANDRY, 2.0, "hive_read:" + pos.asLong());
    }

    static boolean hasFlowersNear(ServerLevel level, BlockPos pos) {
        for (BlockPos probe : BlockPos.betweenClosed(
                pos.offset(-FLOWER_RADIUS, -2, -FLOWER_RADIUS), pos.offset(FLOWER_RADIUS, 2, FLOWER_RADIUS))) {
            if (level.isLoaded(probe) && level.getBlockState(probe).is(BlockTags.FLOWERS)) return true;
        }
        return false;
    }

    /** Swarm Calling: splits a starter colony from an active hive into an empty held beehive. */
    static void splitSwarm(ServerPlayer p, ServerLevel level, BlockPos pos, BlockEntity be, ItemStack heldHive) {
        List<BeehiveBlockEntity.Occupant> already = heldHive.getOrDefault(DataComponents.BEES, List.of());
        if (!already.isEmpty()) {
            Cue.no(p, pos, Why.FULL);
            return;
        }
        BlockState state = level.getBlockState(pos);
        int honey = state.hasProperty(BeehiveBlock.HONEY_LEVEL) ? state.getValue(BeehiveBlock.HONEY_LEVEL) : 0;
        int bees = be instanceof BeehiveBlockEntity hive ? hive.getOccupantCount() : 0;
        if (bees < 2 && honey < 3) {
            Cue.no(p, pos, Why.EMPTY);
            return;
        }
        if (state.hasProperty(BeehiveBlock.HONEY_LEVEL) && honey >= 2) {
            level.setBlockAndUpdate(pos, state.setValue(BeehiveBlock.HONEY_LEVEL, honey - 2));
        }
        ItemStack seeded = heldHive.copyWithCount(1);
        seeded.set(DataComponents.BEES, List.of(BeehiveBlockEntity.Occupant.create(0)));
        if (!p.getAbilities().instabuild) heldHive.shrink(1);
        if (!p.getInventory().add(seeded)) p.drop(seeded, false);
        level.playSound(null, pos, SoundEvents.BEEHIVE_EXIT, SoundSource.BLOCKS, 0.9F, 1.0F);
        level.sendParticles(ParticleTypes.FALLING_NECTAR, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                8, 0.35, 0.25, 0.35, 0);
        Cue.done(level, pos);
        ExileXp.awardFirst(p, Skill.HUSBANDRY, 5.0, "swarm_split:" + pos.asLong());
    }

    /** Training: whistles for the keeper's nearest owned horse within {@value #WHISTLE_RANGE} blocks. */
    static boolean callHorse(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        AbstractHorse best = null;
        double bestDist = Double.MAX_VALUE;
        for (AbstractHorse horse : level.getEntitiesOfClass(AbstractHorse.class, p.getBoundingBox().inflate(WHISTLE_RANGE),
                h -> h.isAlive() && h.isTamed() && p.getUUID().equals(h.getOwnerUUID()))) {
            double d = horse.distanceToSqr(p);
            if (d < bestDist) {
                bestDist = d;
                best = horse;
            }
        }
        if (best == null) return false;
        best.getNavigation().moveTo(p, 1.35);
        level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_FLUTE.value(), SoundSource.PLAYERS, 0.9F, 1.4F);
        level.sendParticles(ParticleTypes.NOTE, best.getX(), best.getY() + 1.6, best.getZ(), 3, 0.2, 0.1, 0.2, 0);
        ExileXp.awardFirst(p, Skill.HUSBANDRY, 2.0, "whistle_horse");
        return true;
    }

    /** Drover: rallies up to {@value #MAX_DROVE} nearby livestock to follow cross-country. */
    static int driveHerd(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int moved = 0;
        for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(DROVE_RANGE),
                a -> a.isAlive() && a.getType().is(LivestockNightSoil.LIVESTOCK))) {
            if (moved >= MAX_DROVE) break;
            a.getNavigation().moveTo(p, 1.25);
            a.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, 160, 0, true, false));
            moved++;
        }
        if (moved > 0) {
            level.playSound(null, p.blockPosition(), SoundEvents.NOTE_BLOCK_COW_BELL.value(), SoundSource.PLAYERS, 0.9F, 1.0F);
            level.sendParticles(ParticleTypes.HAPPY_VILLAGER, p.getX(), p.getY() + 1.2, p.getZ(), 5, 0.5, 0.3, 0.5, 0);
            ExileXp.awardFirst(p, Skill.HUSBANDRY, 3.0, "drover_herd");
        }
        return moved;
    }

    /** Training: active guard dogs brace near their keeper; herd dogs gently gather stray livestock. */
    private static void workTrainedDogs(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        for (Wolf wolf : level.getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(16),
                w -> w.isAlive() && w.isOwnedBy(p))) {
            String mode = dogMode(wolf);
            if ("guard".equals(mode)) {
                wolf.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, DOG_EVERY + 20, 0, true, false));
            } else if ("herd".equals(mode)) {
                for (Animal a : level.getEntitiesOfClass(Animal.class, wolf.getBoundingBox().inflate(8),
                        a -> a.isAlive() && a.getType().is(LivestockNightSoil.LIVESTOCK))) {
                    a.getNavigation().moveTo(p, 1.1);
                }
            }
        }
    }

    /** Rotational Grazing: each grown grazer near the keeper may manure the spot it stands on. */
    private static void graze(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        RandomSource random = level.random;
        int n = 0;
        for (Animal a : level.getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(GRAZE_REACH),
                a -> a.isAlive() && !a.isBaby() && a.onGround() && a.getType().is(LivestockNightSoil.LIVESTOCK)
                        && !(a instanceof OwnableEntity o && o.getOwnerUUID() != null))) {
            if (++n > MAX_GRAZERS) break;
            if (random.nextDouble() >= MANURE) continue;
            BlockPos under = a.blockPosition().below();
            BlockState ground = level.getBlockState(under);
            if (ground.is(Blocks.DIRT) || ground.is(Blocks.COARSE_DIRT)) {
                level.setBlockAndUpdate(under, Blocks.GRASS_BLOCK.defaultBlockState());
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, under, 4);
                continue;
            }
            BlockPos beside = a.blockPosition().offset(random.nextInt(3) - 1, 0, random.nextInt(3) - 1);
            BlockState crop = level.getBlockState(beside);
            if (crop.getBlock() instanceof CropBlock c && !c.isMaxAge(crop)
                    && BoneMealItem.applyBonemeal(new ItemStack(Items.BONE_MEAL), level, beside, p)) {
                level.levelEvent(LevelEvent.PARTICLES_AND_SOUND_PLANT_GROWTH, beside, 6);
            }
        }
    }

    /** Pollination Routes: the keeper's hives each send a few flights over the crops around them. */
    private static void pollinate(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        int cx = SectionPos.blockToSectionCoord(p.getBlockX()), cz = SectionPos.blockToSectionCoord(p.getBlockZ());
        List<BlockPos> hives = new ArrayList<>();
        for (int dx = -HIVE_CHUNKS; dx <= HIVE_CHUNKS && hives.size() < MAX_HIVES; dx++) {
            for (int dz = -HIVE_CHUNKS; dz <= HIVE_CHUNKS && hives.size() < MAX_HIVES; dz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx + dx, cz + dz);
                if (chunk == null) continue;
                for (BlockEntity be : chunk.getBlockEntities().values()) {
                    if (hive(be) && hives.size() < MAX_HIVES) hives.add(be.getBlockPos());
                }
            }
        }
        for (BlockPos hive : hives) flights(level, hive);   // after the scan: a growing crop may change a chunk's block entities
    }

    /** A hive the keeper keeps: a vanilla beehive or nest, or one of Complicated Bees' apiaries (by class name). */
    static boolean hive(BlockEntity be) {
        if (be instanceof BeehiveBlockEntity || be.getBlockState().is(BlockTags.BEEHIVES)) return true;
        String name = be.getClass().getName();
        return name.startsWith("com.accbdd.complicated_bees.") && (name.contains("Apiary") || name.contains("Hive"));
    }

    private static void flights(ServerLevel level, BlockPos hive) {
        RandomSource random = level.random;
        for (int i = 0; i < FLIGHTS; i++) {
            BlockPos at = hive.offset(random.nextInt(ROUTE * 2 + 1) - ROUTE, random.nextInt(7) - 3, random.nextInt(ROUTE * 2 + 1) - ROUTE);
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof CropBlock crop) || crop.isMaxAge(state)) continue;
            state.randomTick(level, at, random);
            if (level.getBlockState(at) != state) {
                level.sendParticles(ParticleTypes.FALLING_NECTAR, at.getX() + 0.5, at.getY() + 0.8, at.getZ() + 0.5, 3, 0.25, 0.1, 0.25, 0);
            }
        }
    }
}
