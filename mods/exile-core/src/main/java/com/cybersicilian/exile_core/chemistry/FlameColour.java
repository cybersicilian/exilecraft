package com.cybersicilian.exile_core.chemistry;

import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.paint.Paint;
import com.cybersicilian.exile_core.paint.Paints;
import java.util.Collections;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Temporary tints use the synchronized chunk mesh. Only loaded chunks with burning salts need expiry work. */
public final class FlameColour {
    private static final Set<LevelChunk> ACTIVE = Collections.newSetFromMap(new WeakHashMap<>());

    private FlameColour() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Load e) -> {
            if (e.getChunk() instanceof LevelChunk chunk && e.getLevel() instanceof ServerLevel
                    && chunk.getExistingDataOrNull(ExileAttachments.FLAME_TINTS.get()) != null) ACTIVE.add(chunk);
        });
        NeoForge.EVENT_BUS.addListener((ChunkEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel) ACTIVE.remove(e.getChunk());
        });
        NeoForge.EVENT_BUS.addListener((ServerTickEvent.Post e) -> {
            if (!ACTIVE.isEmpty() && e.getServer().getTickCount() % 10 == 0) ACTIVE.removeIf(FlameColour::expired);
        });
    }

    public static boolean lit(BlockState state) {
        return state.is(BlockTags.FIRE) || CampfireBlock.isLitCampfire(state);
    }

    public static int colour(ItemStack salt) {
        if (salt.isEmpty()) return 0;
        String id = BuiltInRegistries.ITEM.getKey(salt.getItem()).getPath();
        if (!(id.contains("salt") || id.endsWith("_nugget") || id.endsWith("_dust")
                || id.contains("chloride") || id.contains("sulfate") || id.contains("nitrate"))) return 0;
        var entry = ElementChartData.flameOf(salt);
        if (entry != null && entry.flame() instanceof DustParticleOptions dust) {
            var rgb = dust.getColor();
            return Math.round(rgb.x * 255) << 16 | Math.round(rgb.y * 255) << 8 | Math.round(rgb.z * 255);
        }
        if (id.contains("copper")) return 0x2FBF9A;
        if (id.contains("potassium") || id.contains("saltpeter")) return 0xC8A2E8;
        if (id.contains("iron")) return 0xFFC040;
        if (id.contains("silver") || id.contains("magnesium")) return 0xEEEEFF;
        if (id.contains("lithium") || id.contains("strontium")) return 0xFF3344;
        if (id.contains("calcium")) return 0xFF5A1F;
        if (id.contains("zinc")) return 0x68CFE0;
        return id.contains("sodium") || id.contains("gold") || id.equals("salt") ? 0xFFD21F : 0;
    }

    public static boolean apply(ServerLevel level, BlockPos pos, ItemStack salt) {
        int rgb = colour(salt);
        if (rgb == 0 || !lit(level.getBlockState(pos)) || Paints.get(level, pos) != Paint.NONE) return false;
        if (!Paints.set(level, pos, Paint.withGlow(Paint.colour(rgb), true))) return false;
        var chunk = level.getChunkAt(pos);
        chunk.getData(ExileAttachments.FLAME_TINTS).put(pos.asLong(), ((level.getGameTime() + 1200) << 24) | rgb);
        chunk.setUnsaved(true);
        ACTIVE.add(chunk);
        return true;
    }

    /** A brief perimeter alarm. Only monsters in the open catch the light. */
    private static void reveal(ServerLevel level, BlockPos pos) {
        var center = pos.getCenter();
        for (var mob : level.getEntitiesOfClass(net.minecraft.world.entity.Mob.class,
                new net.minecraft.world.phys.AABB(pos).inflate(7),
                m -> m instanceof net.minecraft.world.entity.monster.Enemy && m.isAlive() && m.distanceToSqr(center) <= 49)) {
            var ray = new net.minecraft.world.level.ClipContext(center.add(0, .4, 0), mob.getEyePosition(),
                    net.minecraft.world.level.ClipContext.Block.COLLIDER, net.minecraft.world.level.ClipContext.Fluid.NONE, mob);
            if (level.clip(ray).getType() == net.minecraft.world.phys.HitResult.Type.MISS)
                mob.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        net.minecraft.world.effect.MobEffects.GLOWING, 50, 0, false, false));
        }
    }

    private static boolean expired(LevelChunk chunk) {
        var map = chunk.getExistingDataOrNull(ExileAttachments.FLAME_TINTS.get());
        if (map == null) return true;
        var level = chunk.getLevel();
        var it = map.long2LongEntrySet().fastIterator();
        while (it.hasNext()) {
            var pair = it.next();
            var pos = BlockPos.of(pair.getLongKey());
            long stamp = pair.getLongValue();
            if (level.getGameTime() < (stamp >>> 24) && lit(chunk.getBlockState(pos))) {
                if (level instanceof ServerLevel server && server.getServer().getTickCount() % 40 == 0)
                    reveal(server, pos);
                continue;
            }
            if (Paints.get(level, pos) == Paint.withGlow(Paint.colour((int)stamp), true)) Paints.set(level, pos, Paint.NONE);
            it.remove();
            chunk.setUnsaved(true);
        }
        return map.isEmpty();
    }
}
