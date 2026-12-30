package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.lockpick.Locks;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.*;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.level.BlockEvent;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

/** A mason's connected blocks share a nightly repair. A repair spends a matching piece of loose rubble. */
final class LivingRock {
    private LivingRock() {}
    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, LivingRock::placed);
    }

    private static void placed(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.level() != e.getLevel()) return;
        var l = p.serverLevel();
        var b = e.getPos();
        var s = l.getBlockState(b);
        if (!(s.is(BlockTags.STONE_BRICKS) || s.is(Blocks.COBBLESTONE) || s.is(Blocks.STONE)
                || s.is(BlockTags.WALLS)) || !has(p, OddJobsWaveEightPerks.LIVING_ROCK)) return;
        var marks = FieldMarks.get(l);
        String material = name(s);
        for (var mark : marks.sites.values()) {
            if (!mark.getString("kind").equals("wall") || !mark.getString("block").equals(material)
                    || !Characters.is(p, mark.getUUID("owner")) || !BlockPos.of(mark.getLong("pos")).closerThan(b, 24))
                continue;
            long[] wall = mark.getLongArray("stones");
            boolean touches = false;
            for (long stone : wall) {
                if (b.asLong() == stone) return;
                if (b.distManhattan(BlockPos.of(stone)) == 1) touches = true;
            }
            if (touches && wall.length < 256) {
                long[] next = Arrays.copyOf(wall, wall.length + 1);
                next[wall.length] = b.asLong();
                mark.putLongArray("stones", next);
                marks.walls.put(b.asLong(),mark.getLong("pos"));
                marks.setDirty();
                return;
            }
        }
        if (FieldSites.mark(p, b, "wall")) {
            var row = marks.sites.get(b.asLong());
            row.putLongArray("stones", new long[]{b.asLong()});
            marks.walls.put(b.asLong(),b.asLong());
            row.putString("material",net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(s.getBlock()).toString());
        }
    }

    static void rubble(ServerLevel level, net.neoforged.neoforge.event.level.BlockDropsEvent event) {
        var sites = FieldMarks.get(level);
        if (sites.walls.isEmpty()) return;
        Long anchor = sites.walls.get(event.getPos().asLong());
        if (anchor == null) return;
        var wall = sites.sites.get(anchor);
        if (wall == null || !wall.getString("kind").equals("wall")
                || !wall.getString("block").equals(name(event.getState()))) return;
        for (var drop : event.getDrops()) {
            var item = drop.getItem();
            if (item.is(event.getState().getBlock().asItem()) || event.getState().is(Blocks.STONE)
                    && item.is(net.minecraft.world.item.Items.COBBLESTONE)) {
                drop.getPersistentData().putLong("exile_wall",anchor);
            }
        }
    }

    static boolean tick(ServerLevel l, BlockPos base, CompoundTag mark) {
        var s = l.getBlockState(base);
        if (!name(s).equals(mark.getString("block"))) {
            var key = net.minecraft.resources.ResourceLocation.tryParse(mark.getString("material"));
            if (key == null) return false;
            s = net.minecraft.core.registries.BuiltInRegistries.BLOCK.get(key).defaultBlockState();
            if (s.isAir()) return false;
        }
        long now = l.getGameTime();
        if (now % 100 != 0) return true;
        if (!LocalSky.nightAt(l,base)) return true;
        long night = LocalSky.localDayAt(l,base);
        if (mark.contains("night") && mark.getLong("night") == night) return true;
        final var material = s;
        var owner = Characters.awake(l.getServer(), mark.getUUID("owner"));
        if (owner == null || owner.level() != l || !has(owner, OddJobsWaveEightPerks.LIVING_ROCK)) return true;
        for (long cell : mark.getLongArray("stones")) {
            var b = BlockPos.of(cell);
            if (!l.hasChunkAt(b) || !l.isEmptyBlock(b) || !allowed(owner, b) || Locks.keepsOut(l, b, owner)) continue;
            var rebuilt = net.minecraft.world.level.block.Block.updateFromNeighbourShapes(s.getBlock().defaultBlockState(), l, b);
            if (rebuilt.isAir() || !rebuilt.canSurvive(l,b)
                    || !l.isUnobstructed(rebuilt, b, net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            var rubble = l.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(1), item ->
                    item.isAlive() && item.getPersistentData().contains("exile_wall")
                    && item.getPersistentData().getLong("exile_wall") == base.asLong() && (item.getOwner() == null || item.getOwner() == owner)
                    && (item.getItem().is(material.getBlock().asItem()) || material.is(Blocks.STONE)
                            && item.getItem().is(net.minecraft.world.item.Items.COBBLESTONE)));
            if (rubble.isEmpty() || !l.setBlockAndUpdate(b, rebuilt)) continue;
            var drop = rubble.getFirst();
            var left = drop.getItem().copy();
            left.shrink(1);
            if (left.isEmpty()) drop.discard();
            else drop.setItem(left);
            mark.putLong("night",night);
            FieldMarks.get(l).setDirty();
            Cue.done(l, b);
            break;
        }
        return true;
    }
}
