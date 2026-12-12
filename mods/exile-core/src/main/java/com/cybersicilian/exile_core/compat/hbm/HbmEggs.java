package com.cybersicilian.exile_core.compat.hbm;

import com.cybersicilian.exile_core.ExileCore;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

/**
 * A nuclear strike hatches Tremorzilla eggs (#3412): Alex's Caves' own nuclear bomb, which hatched them, merged into
 * the port's gun-type device (#3400), so any port strike now does it. The egg has no block entity, so the loaded chunk
 * sections in range are asked first whether their palette holds an egg at all ({@link LevelChunkSection#maybeHas}),
 * and only those are scanned. Alex's Caves' {@code DinosaurEggBlock.spawnDinosaurs} does the hatching (reflection:
 * Exile Core does not compile against Alex's Caves). Nothing happens without Alex's Caves.
 */
public final class HbmEggs {
    public static final ResourceLocation EGG = ResourceLocation.fromNamespaceAndPath("alexscaves", "tremorzilla_egg");

    private HbmEggs() {}

    /** Hatches every Tremorzilla egg within {@code r} blocks of {@code centre}; returns how many. */
    public static int hatch(ServerLevel level, BlockPos centre, int r) {
        Optional<Block> egg = BuiltInRegistries.BLOCK.getOptional(EGG);
        if (egg.isEmpty()) return 0;
        Method spawn;
        try {
            spawn = egg.get().getClass().getMethod("spawnDinosaurs", Level.class, BlockPos.class, BlockState.class);
        } catch (NoSuchMethodException e) {
            ExileCore.LOGGER.warn("Alex's Caves' egg has no spawnDinosaurs; strikes leave Tremorzilla eggs alone", e);
            return 0;
        }
        List<BlockPos> found = find(level, centre, r, egg.get());
        int n = 0;
        for (BlockPos p : found) {
            BlockState s = level.getBlockState(p);
            if (!s.is(egg.get())) continue;
            try {
                spawn.invoke(s.getBlock(), level, p, s);
                n++;
            } catch (ReflectiveOperationException e) {
                ExileCore.LOGGER.warn("Hatching a Tremorzilla egg at {} failed", p, e);
            }
        }
        return n;
    }

    private static List<BlockPos> find(ServerLevel level, BlockPos c, int r, Block egg) {
        List<BlockPos> out = new ArrayList<>();
        long r2 = (long) r * r;
        int minY = Math.max(level.getMinBuildHeight(), c.getY() - r), maxY = Math.min(level.getMaxBuildHeight() - 1, c.getY() + r);
        for (int cx = (c.getX() - r) >> 4; cx <= (c.getX() + r) >> 4; cx++) {
            for (int cz = (c.getZ() - r) >> 4; cz <= (c.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection sec = sections[i];
                    if (sec.hasOnlyAir() || !sec.maybeHas(s -> s.is(egg))) continue;
                    int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
                    if (baseY + 15 < minY || baseY > maxY) continue;
                    for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                        if (!sec.getBlockState(x, y, z).is(egg)) continue;
                        BlockPos p = new BlockPos((cx << 4) + x, baseY + y, (cz << 4) + z);
                        if (p.distSqr(c) <= r2) out.add(p);
                    }
                }
            }
        }
        return out;
    }
}
