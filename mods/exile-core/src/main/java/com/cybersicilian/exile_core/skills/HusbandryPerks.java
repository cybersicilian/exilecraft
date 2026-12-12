package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.body.continence.LivestockNightSoil;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LevelEvent;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Husbandry's perks on the keeper's own ground (#2421), on a slow player tick:
 * <ul>
 *   <li><b>Rotational Grazing</b>: livestock ({@code #exile_core:leaves_night_soil}) within {@value #GRAZE_REACH} blocks
 *       of the keeper manure the field as they graze: now and then a crop beside one is fed as night soil feeds it (a
 *       bone-meal growth), and bare dirt under one grows back to grass.</li>
 *   <li><b>Pollination Routes</b>: every hive within {@value #HIVE_CHUNKS} chunks of the keeper (vanilla beehives and
 *       nests, Complicated Bees' apiaries) sends its bees over the crops within {@value #ROUTE} blocks: each pass, a few
 *       of them get an extra growth chance, as a random tick, so the season and soil rules still hold.</li>
 * </ul>
 */
public final class HusbandryPerks {
    public static final String GRAZING = "husbandry.rotational_grazing", POLLINATION = "husbandry.pollination_routes";
    public static final String PEDIGREE = "husbandry.pedigree", CROSSBREED = "husbandry.crossbreed",
            HARDY_LINE = "husbandry.hardy_line", WILD_BLOOD = "husbandry.wild_blood";
    static final int GRAZE_EVERY = 200, ROUTE_EVERY = 200, GRAZE_REACH = 24, HIVE_CHUNKS = 2, ROUTE = 8, FLIGHTS = 6,
            MAX_GRAZERS = 24, MAX_HIVES = 8;
    /** The chance a grazer manures the ground at its feet on one pass. */
    static final double MANURE = 0.15;

    private HusbandryPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HusbandryPerks::onTick);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        if (p.tickCount % GRAZE_EVERY == 0 && ExileSkills.has(p, GRAZING)) graze(p);
        if (p.tickCount % ROUTE_EVERY == 7 && ExileSkills.has(p, POLLINATION)) pollinate(p);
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
