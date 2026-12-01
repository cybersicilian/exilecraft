package com.cybersicilian.exile_core.gametest;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.commands.FillBiomeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;

/**
 * For a GameTest whose action reaches past its template (#530). The GameTest server lays every test out in one grid
 * at a random origin, 6 blocks apart, and never clears between batches; it force-loads only the chunks the template
 * touches, so only those tick entities. Past them an arrow, a mob or an item freezes mid-air, and whether a few
 * blocks off the template is still in its chunk changes with each run's origin. Clearing covers only a few blocks
 * round each template, so earlier tests' mobs can stand within a turret's reach.
 *
 * <p>Worse, at the grid's edge the chunk next to a template's may not be loaded at all on the test's first tick: a
 * mob spawned there is in the world but hidden from every entity query until the chunk loads. A test whose origin
 * falls on a chunk's last column (x of 15) and that spawns a block east of it reads nothing back, so it fails only
 * in the runs that lay it out there, which change with the run's origin and the set of tests (Weather2's or not).
 * {@link #whenLoaded} waits that out.
 *
 * <p>Positions are relative to the test, as everywhere in {@link GameTestHelper}. The runner unforces every forced
 * chunk when the batch ends, so nothing here needs undoing.
 */
public final class Arena {
    private Arena() {}

    /**
     * Force-loads every chunk the box from {@code a} to {@code b} (inclusive, relative) touches, so all of it ticks.
     * Each is loaded now, not left to the async loader: a server catching up runs its ticks back to back, and a test's
     * timeout could run out before a queued chunk arrived ("chunk ... is still loading").
     */
    public static void forceLoad(GameTestHelper helper, BlockPos a, BlockPos b) {
        ServerLevel level = helper.getLevel();
        for (ChunkPos c : chunks(helper, a, b)) {
            level.setChunkForced(c.x, c.z, true);
            level.getChunk(c.x, c.z);
        }
    }

    /**
     * Force-loads the box (as {@link #forceLoad}) and runs {@code then} on the first tick every chunk of it ticks
     * entities, so what the test spawns anywhere in the box is seen by entity queries. Assertions in {@code then}
     * fail the test as usual.
     */
    public static void whenLoaded(GameTestHelper helper, BlockPos a, BlockPos b, Runnable then) {
        forceLoad(helper, a, b);
        List<ChunkPos> chunks = chunks(helper, a, b);
        ServerLevel level = helper.getLevel();
        helper.startSequence().thenWaitUntil(() -> {
            for (ChunkPos c : chunks) {
                if (!level.isPositionEntityTicking(c.getWorldPosition())) throw new GameTestAssertException("chunk " + c + " is still loading");
            }
        }).thenExecute(then);
    }

    /**
     * Force-loads the cube of {@code radius} round {@code center} and discards every entity in it but players: what
     * earlier tests left there. Only for a test alone in its batch, which no other running test shares ground with.
     */
    public static void claim(GameTestHelper helper, BlockPos center, int radius) {
        BlockPos r = new BlockPos(radius, radius, radius);
        forceLoad(helper, center.subtract(r), center.offset(r));
        clear(helper, center, radius);
    }

    /**
     * Discards every entity but players in the cube of {@code radius} round {@code center} that is loaded now,
     * without force-loading any of it. Same rule as {@link #claim}: only for a test alone in its batch.
     */
    public static void clear(GameTestHelper helper, BlockPos center, int radius) {
        AABB box = new AABB(helper.absolutePos(center)).inflate(radius);
        helper.getLevel().getEntitiesOfClass(Entity.class, box, e -> !(e instanceof Player)).forEach(Entity::discard);
    }

    /**
     * Sets every block in the box from {@code a} to {@code b} (inclusive, relative) to air. The runner walls each template
     * in barriers one block out (and roofs it unless the test has sky access), so a test that stands a player, aims a
     * ray or places a block there on a 1-block template must clear that ground first.
     */
    public static void open(GameTestHelper helper, BlockPos a, BlockPos b) {
        for (BlockPos p : BlockPos.betweenClosed(a, b)) helper.setBlock(p, Blocks.AIR);
    }

    /**
     * Runs {@code body} with the box {@code reach} blocks round the test's origin (heights -6 to 10) painted
     * {@code biome}, then paints the old biome back. Biomes are read from jittered 4-block cells, so paint well past
     * what the test reads.
     */
    public static void inBiome(GameTestHelper helper, ResourceKey<Biome> biome, int reach, Runnable body) {
        Runnable restore = paintBiome(helper, biome, reach);
        try {
            body.run();
        } finally {
            restore.run();
        }
    }

    /**
     * As {@link #inBiome}, for a test that reads the biome over several ticks: paints it now and returns what paints the
     * old biome back, for the test to run when it is done.
     */
    public static Runnable paintBiome(GameTestHelper helper, ResourceKey<Biome> biome, int reach) {
        ServerLevel level = helper.getLevel();
        BlockPos from = helper.absolutePos(new BlockPos(-reach, -6, -reach)), to = helper.absolutePos(new BlockPos(reach, 10, reach));
        Holder<Biome> before = level.getBiome(helper.absolutePos(new BlockPos(0, 2, 0)));
        FillBiomeCommand.fill(level, from, to, level.registryAccess().registryOrThrow(Registries.BIOME).getHolderOrThrow(biome));
        return () -> FillBiomeCommand.fill(level, from, to, before);
    }

    /**
     * A closed 7 x 7 glass room round (0, 2, 0), relative, its floor packed ice but for the middle: a room colder than
     * any warm biome round it ({@code RoomClimates}). Open ground starts 4 blocks out.
     */
    public static void icedGlassRoom(GameTestHelper helper) {
        for (int x = -3; x <= 3; x++) for (int z = -3; z <= 3; z++) for (int y = 1; y <= 4; y++) {
            boolean shell = Math.abs(x) == 3 || Math.abs(z) == 3 || y == 4;
            boolean ice = !shell && y == 1 && (x != 0 || z != 0);
            if (shell) helper.setBlock(new BlockPos(x, y, z), Blocks.GLASS);
            else if (ice) helper.setBlock(new BlockPos(x, y, z), Blocks.PACKED_ICE);
        }
    }

    private static List<ChunkPos> chunks(GameTestHelper helper, BlockPos a, BlockPos b) {
        BlockPos p = helper.absolutePos(a), q = helper.absolutePos(b);
        int x0 = Math.min(p.getX(), q.getX()) >> 4, x1 = Math.max(p.getX(), q.getX()) >> 4;
        int z0 = Math.min(p.getZ(), q.getZ()) >> 4, z1 = Math.max(p.getZ(), q.getZ()) >> 4;
        List<ChunkPos> out = new ArrayList<>();
        for (int x = x0; x <= x1; x++) for (int z = z0; z <= z1; z++) out.add(new ChunkPos(x, z));
        return out;
    }
}
