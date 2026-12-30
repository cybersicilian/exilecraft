package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.critters.KeptCreatures;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;

/** One server light for a real luminous occupant, removed when its keeper empties the vessel. */
final class JarLight {
    private JarLight() {}
    private static boolean luminous(ServerLevel level, BlockPos jar) {
        return KeptCreatures.kept(level, jar).map(BuiltInRegistries.ENTITY_TYPE::getKey).map(id -> {
            String name = id.getPath();
            return name.contains("firefly") || name.contains("fire_fly") || name.contains("glow")
                    || name.contains("lightning_bug");
        }).orElse(false);
    }

    static boolean link(ServerPlayer p, BlockPos jar) {
        var level = p.serverLevel();
        if (!PerkAction.allowed(p, jar) || !luminous(level, jar)) return false;
        var marks = FieldMarks.get(level);
        for (var dir : Direction.values()) {
            var old = marks.sites.get(jar.relative(dir).asLong());
            if (old != null && old.getString("kind").equals("jarLight") && old.getLong("jar") == jar.asLong())
                return false;
        }
        for (var dir : Direction.values()) {
            var at = jar.relative(dir);
            if (!level.hasChunkAt(at) || !level.isEmptyBlock(at) || !FieldSites.mark(p, at, "jarLight")) continue;
            if (!level.setBlockAndUpdate(at, Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, 12))) {
                marks.sites.remove(at.asLong());
                return false;
            }
            marks.sites.get(at.asLong()).putLong("jar", jar.asLong());
            return true;
        }
        return false;
    }

    static boolean tick(ServerLevel level, BlockPos at, CompoundTag site) {
        var light = level.getBlockState(at);
        if (!light.is(Blocks.LIGHT) || light.getValue(LightBlock.LEVEL) != 12) return false;
        if (level.getGameTime() % 40 != 0) return true;
        var jar = BlockPos.of(site.getLong("jar"));
        if (!level.hasChunkAt(jar) || luminous(level, jar)) return true;
        level.removeBlock(at, false);
        return false;
    }
}
