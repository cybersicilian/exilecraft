package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_core.compat.portals.SeeThroughPortals;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FallingBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The fall into the layer below ({@link Below}: the Undergarden, or the Nether on a server without it). With a
 * see-through portal mod installed (Exile Core's {@link SeeThroughPortals}), opening the Descent gate breaks the dais
 * floor open: a 3x3 hole that shows the layer far below. Step in and you drop out of its roof down a shaft onto the
 * landing, unhurt. Without one, the gate stays a plain teleport ({@link DescentGateBlock}).
 *
 * <p>Geometry: the hole is centred on the gate, its plane level with the dais. Under it a pit three deep (so a
 * player's eyes, not just their feet, cross the plane). Below, the shaft is a 3x3 column one block east of the
 * landing's centre, from the landing's roof up to {@link #DROP} blocks above its floor, lined only where it cuts
 * through lava or gravel so that open caverns stay open to the view. Anything that lands in the column takes no fall
 * damage. Feedback is sound and particles only.
 *
 * <p>The way back is a window only (#294): at the top of the shaft, under the deepslate plug, a reverse portal faces
 * down and shows the Descent chamber's ceiling far above, so from the landing you can see which way home is. It
 * carries nothing, so anything flying up the shaft stops at the plug. Worlds whose Descent opened
 * before this have no window until the floor is opened again.
 */
public final class DescentDrop {
    /**
     * How far above the landing's floor you come out: a second and a half of falling. Deeper and the layer's dark
     * swallows the glow you look down at through the hole.
     */
    static final int DROP = 28;
    /** The portal's tag (Exile Core's {@link SeeThroughPortals.Link#tag}). */
    static final String TAG = "exile_frontier:descent";
    /** The hole: 3x3 blocks. */
    private static final int HALF = 1;
    /** Pit depth under the plane, so a crouching player's eyes still cross it. */
    private static final int PIT = 3;
    /** The landing pad, the glow you look down at through the hole: lit copper bulbs, Artificer work. */
    static final BlockState PAD = FoundryBuilder.litBulb(Blocks.WAXED_COPPER_BULB);
    /** The odd light in the shaft's rock wall. */
    private static final BlockState WALL_LIGHT = FoundryBuilder.litBulb(Blocks.WAXED_WEATHERED_COPPER_BULB);
    /** Players in free fall down the shaft, for the trail and the landing. */
    private static final Set<UUID> FALLING = new HashSet<>();

    private DescentDrop() {
    }

    /** The column's centre below, one block east of the landing's centre (where the teleport sets you). */
    static BlockPos column(BlockPos landing) {
        return landing.offset(1, 0, 0);
    }

    static int exitY(ServerLevel below, BlockPos landing) {
        return Math.min(landing.getY() + DROP, below.getMinBuildHeight() + below.getLogicalHeight() - 8);
    }

    /**
     * Breaks the floor open under the gate and links it to the roof of the layer below. Returns false (and leaves the
     * gate as it was) when the portal can't be made, so the caller can fall back to the teleport.
     */
    static boolean open(ServerLevel overworld, BlockPos gate, ServerLevel below, BlockPos landing,
                        FoundryData town, SeeThroughPortals portals) {
        Vec3 destination = buildShaft(below, landing);
        carvePit(overworld, gate);
        try {
            portals.open(new SeeThroughPortals.Link(overworld, SeeThroughPortals.Face.floor(new Vec3(gate.getX() + 0.5,
                    gate.getY(), gate.getZ() + 0.5), 2 * HALF + 1, 2 * HALF + 1), below.dimension(), destination,
                    SeeThroughPortals.Turn.NONE, true, false, TAG, List.of(), false));
        } catch (RuntimeException error) {
            ExileFrontier.LOG.error("Couldn't open the Descent portal; the gate stays a teleport", error);
            close(overworld, gate);
            return false;
        }
        town.setDescentOpen(true);
        AscentDoorway.open(below, landing, town, portals); // the way back up; the click gate stays if it fails
        ExileFrontier.LOG.info("The Descent floor opened at {}, falling to {} in {}", gate, destination,
                below.dimension().location());
        openingEffects(overworld, gate);
        return true;
    }

    /** The side below: the shaft above the landing. Returns where the portal lets you out. */
    static Vec3 buildShaft(ServerLevel below, BlockPos landing) {
        BlockPos c = column(landing);
        int roof = landing.getY() + 5;
        int exit = exitY(below, landing);
        for (int y = roof; y <= exit + 2; y++) {
            for (int dx = -2; dx <= 2; dx++) {
                for (int dz = -2; dz <= 2; dz++) {
                    BlockPos p = new BlockPos(c.getX() + dx, y, c.getZ() + dz);
                    boolean inside = Math.abs(dx) <= HALF && Math.abs(dz) <= HALF;
                    if (inside) {
                        below.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                    } else if (y > roof) {
                        lineWall(below, p, y, dx, dz);
                    }
                }
            }
        }
        // A plug of deepslate masonry over the exit, so nothing pours in from above: the underside of the Foundry.
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                BlockState plug = dx == 0 && dz == 0 ? Blocks.CHISELED_DEEPSLATE.defaultBlockState()
                        : Blocks.DEEPSLATE_BRICKS.defaultBlockState();
                below.setBlock(new BlockPos(c.getX() + dx, exit + 3, c.getZ() + dz), plug, Block.UPDATE_CLIENTS);
            }
        }
        // Where you land: a pad of lit copper bulbs in the floor, the glow you see from the top.
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-HALF, -1, -HALF), c.offset(HALF, -1, HALF))) {
            below.setBlock(p, PAD, Block.UPDATE_CLIENTS);
        }
        return new Vec3(c.getX() + 0.5, exit, c.getZ() + 0.5);
    }

    /** Lines the shaft where it would leak (fluid, gravel); leaves open air open and rock as rock, lit now and then. */
    private static void lineWall(ServerLevel below, BlockPos p, int y, int dx, int dz) {
        BlockState was = below.getBlockState(p);
        if (!was.getFluidState().isEmpty() || was.getBlock() instanceof FallingBlock) {
            below.setBlock(p, Blocks.COBBLED_DEEPSLATE.defaultBlockState(), Block.UPDATE_CLIENTS);
        } else if (!was.isAir() && Math.floorMod(y, 8) == 0 && (dx == 0 || dz == 0)) {
            below.setBlock(p, WALL_LIGHT, Block.UPDATE_CLIENTS);
        }
    }

    /**
     * The Overworld side: a framed hole where the gate stood (a blackstone rim and lantern posts at the corners) over a
     * pit walled so it never opens into a labyrinth room below. The portal lies level with the rim and hides the pit.
     */
    private static void carvePit(ServerLevel overworld, BlockPos gate) {
        Block brick = FrontierRegistries.FORGE_BRICKS.get();
        for (int d = 0; d <= PIT; d++) {
            int y = gate.getY() - 1 - d;
            for (int dx = -HALF - 1; dx <= HALF + 1; dx++) {
                for (int dz = -HALF - 1; dz <= HALF + 1; dz++) {
                    BlockPos p = new BlockPos(gate.getX() + dx, y, gate.getZ() + dz);
                    boolean hole = Math.abs(dx) <= HALF && Math.abs(dz) <= HALF;
                    if (hole && d < PIT) {
                        overworld.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    } else if (d == 0) {
                        overworld.setBlock(p, rim(dx, dz), Block.UPDATE_CLIENTS);
                    } else {
                        overworld.setBlock(p, brick.defaultBlockState(), Block.UPDATE_CLIENTS);
                    }
                }
            }
        }
        overworld.setBlock(gate, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        // Four lantern posts at the rim's corners, where the floor around them is free to take one.
        int r = HALF + 1;
        for (int[] corner : new int[][]{{-r, -r}, {r, -r}, {-r, r}, {r, r}}) {
            BlockPos base = gate.offset(corner[0], 0, corner[1]);
            if (overworld.getBlockState(base).isAir() && overworld.getBlockState(base.above()).isAir()
                    && overworld.getBlockState(base.above(2)).isAir()) {
                overworld.setBlock(base, Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), Block.UPDATE_ALL);
                overworld.setBlock(base.above(), Blocks.POLISHED_BLACKSTONE_WALL.defaultBlockState(), Block.UPDATE_ALL);
                overworld.setBlock(base.above(2), Blocks.SOUL_LANTERN.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
    }

    /** The rim around the hole, level with the floor: chiseled corners, gilded mid-sides, blackstone brick between. */
    static BlockState rim(int dx, int dz) {
        if (Math.abs(dx) == Math.abs(dz)) {
            return Blocks.CHISELED_POLISHED_BLACKSTONE.defaultBlockState();
        }
        return dx == 0 || dz == 0 ? Blocks.GILDED_BLACKSTONE.defaultBlockState()
                : Blocks.POLISHED_BLACKSTONE_BRICKS.defaultBlockState();
    }

    /** Puts the floor and the gate back (the portal mod was removed, or the portal failed). */
    private static void close(ServerLevel overworld, BlockPos gate) {
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                overworld.setBlock(gate.offset(dx, -1, dz), Blocks.CRYING_OBSIDIAN.defaultBlockState(), Block.UPDATE_ALL);
            }
        }
        overworld.setBlock(gate, FrontierRegistries.DESCENT_GATE.get().defaultBlockState(), Block.UPDATE_ALL);
    }

    /**
     * A world whose Descent was opened with a portal mod that is now gone, or onto a layer it no longer opens onto (the
     * Nether, before #1573), gets its gate back; opening it again links the new landing.
     */
    @SubscribeEvent
    public static void serverStarted(ServerStartedEvent event) {
        FoundryData town = FoundryData.get(event.getServer());
        boolean stale = town.landingDimension() != Below.dimension(event.getServer());
        if (town.descentOpen() && (SeeThroughPortals.get().isEmpty() || stale)) {
            close(event.getServer().overworld(), town.descentPos());
            town.setDescentOpen(false);
            ExileFrontier.LOG.info("The Descent floor is closed again and its gate restored ({})",
                    stale ? "it opened onto another layer" : "no see-through portal mod");
        }
    }

    @SubscribeEvent
    public static void serverStopped(ServerStoppedEvent event) {
        FALLING.clear();
    }

    // ---- feedback: sound and particles, nothing on screen -----------------------------------------------------

    private static void openingEffects(ServerLevel level, BlockPos gate) {
        double x = gate.getX() + 0.5, y = gate.getY(), z = gate.getZ() + 0.5;
        level.playSound(null, gate, SoundEvents.IRON_TRAPDOOR_OPEN, SoundSource.BLOCKS, 1.2F, 0.5F);
        level.playSound(null, gate, SoundEvents.BLAZE_SHOOT, SoundSource.BLOCKS, 1.0F, 0.4F);
        level.playSound(null, gate, SoundEvents.LAVA_AMBIENT, SoundSource.BLOCKS, 1.0F, 0.7F);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.CRYING_OBSIDIAN.defaultBlockState()),
                x, y + 0.1, z, 80, 0.9, 0.1, 0.9, 0.2);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, x, y + 0.5, z, 40, 0.8, 0.3, 0.8, 0.06);
        level.sendParticles(ParticleTypes.FLAME, x, y + 0.2, z, 30, 0.8, 0.1, 0.8, 0.08);
        level.sendParticles(ParticleTypes.LAVA, x, y + 0.2, z, 12, 0.8, 0.1, 0.8, 0.0);
    }

    /** The open hole breathes heat: smoke and the odd spark rise from it while someone is near. */
    @SubscribeEvent
    public static void levelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != Level.OVERWORLD
                || level.getGameTime() % 10 != 0) {
            return;
        }
        FoundryData town = FoundryData.get(level.getServer());
        if (!town.descentOpen()) {
            return;
        }
        BlockPos gate = town.descentPos();
        double x = gate.getX() + 0.5, y = gate.getY() + 0.1, z = gate.getZ() + 0.5;
        if (level.getNearestPlayer(x, y, z, 16.0, false) == null) {
            return;
        }
        level.sendParticles(ParticleTypes.SMOKE, x, y, z, 3, 0.9, 0.0, 0.9, 0.03);
        if (level.random.nextInt(3) == 0) {
            level.sendParticles(ParticleTypes.FLAME, x, y, z, 1, 0.9, 0.0, 0.9, 0.02);
        }
        if (level.random.nextInt(8) == 0) {
            level.sendParticles(ParticleTypes.LAVA, x, y, z, 1, 0.9, 0.0, 0.9, 0.0);
            level.playSound(null, gate, SoundEvents.LAVA_POP, SoundSource.BLOCKS, 0.6F, 0.6F);
        }
    }

    /** Below: notice a player dropping out of the hole in the roof and trail smoke behind them. */
    @SubscribeEvent
    public static void playerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !(player.level() instanceof ServerLevel below)) {
            return;
        }
        BlockPos landing = landingHere(below);
        boolean falling = FALLING.contains(player.getUUID());
        if (landing == null || !inColumn(player, below, landing) || player.onGround()) {
            if (falling) {
                FALLING.remove(player.getUUID());
            }
            return;
        }
        if (!falling && player.getY() > landing.getY() + 8 && player.getDeltaMovement().y < 0) {
            FALLING.add(player.getUUID());
            below.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.FIRECHARGE_USE,
                    SoundSource.PLAYERS, 1.0F, 0.5F);
            below.sendParticles(ParticleTypes.LARGE_SMOKE, player.getX(), player.getY() + 2, player.getZ(), 20,
                    0.6, 0.4, 0.6, 0.02);
            ServerLevel overworld = below.getServer().overworld();
            BlockPos gate = FoundryData.get(below.getServer()).descentPos();
            overworld.playSound(null, gate, SoundEvents.FIRECHARGE_USE, SoundSource.PLAYERS, 0.8F, 0.6F);
        } else if (falling && player.tickCount % 2 == 0) {
            below.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY() + 1.8, player.getZ(), 3,
                    0.25, 0.3, 0.25, 0.01);
            if (player.getRandom().nextInt(4) == 0) {
                below.sendParticles(ParticleTypes.FLAME, player.getX(), player.getY() + 1.0, player.getZ(), 1,
                        0.3, 0.3, 0.3, 0.0);
            }
        }
    }

    /** No fall damage on the drop, for anything that comes down the column; a heavy landing instead. */
    @SubscribeEvent
    public static void fall(LivingFallEvent event) {
        Entity entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel below)) {
            return;
        }
        BlockPos landing = landingHere(below);
        if (landing == null || !inColumn(entity, below, landing)) {
            return;
        }
        event.setCanceled(true);
        FALLING.remove(entity.getUUID());
        if (event.getDistance() > 4.0F) {
            landingEffects(below, entity, event.getDistance());
        }
    }

    private static void landingEffects(ServerLevel below, Entity entity, float distance) {
        float weight = Math.min(1.0F, distance / DROP);
        below.playSound(null, entity.getX(), entity.getY(), entity.getZ(), SoundEvents.MACE_SMASH_GROUND_HEAVY,
                entity instanceof Player ? SoundSource.PLAYERS : SoundSource.NEUTRAL, 0.6F + 0.6F * weight, 0.7F);
        below.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK,
                Blocks.POLISHED_DEEPSLATE.defaultBlockState()), entity.getX(), entity.getY() + 0.1, entity.getZ(),
                (int) (20 + 40 * weight), 1.0, 0.05, 1.0, 0.15);
        below.sendParticles(ParticleTypes.LARGE_SMOKE, entity.getX(), entity.getY() + 0.2, entity.getZ(),
                (int) (8 + 16 * weight), 0.9, 0.1, 0.9, 0.04);
    }

    /** The current landing when this level is the layer it's in ({@link Below}), else null. */
    private static BlockPos landingHere(ServerLevel level) {
        return Below.is(level) ? FoundryData.get(level.getServer()).landingIn(level.dimension()) : null;
    }

    /** Inside the drop column, from the landing's floor to the exit. */
    private static boolean inColumn(Entity entity, ServerLevel below, BlockPos landing) {
        BlockPos c = column(landing);
        double dx = entity.getX() - (c.getX() + 0.5);
        double dz = entity.getZ() - (c.getZ() + 0.5);
        double y = entity.getY();
        return Math.abs(dx) <= HALF + 0.5 && Math.abs(dz) <= HALF + 0.5 && y >= landing.getY() - 1
                && y <= exitY(below, landing) + 3;
    }
}
