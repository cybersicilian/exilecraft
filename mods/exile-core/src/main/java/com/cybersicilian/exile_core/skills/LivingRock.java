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
                marks.setDirty();
                return;
            }
        }
        if (FieldSites.mark(p, b, "wall"))
            marks.sites.get(b.asLong()).putLongArray("stones", new long[]{b.asLong()});
    }

    static boolean tick(ServerLevel l, BlockPos base, CompoundTag mark) {
        var s = l.getBlockState(base);
        if (!name(s).equals(mark.getString("block"))) return false;
        long now = l.getGameTime();
        if (now % 100 != 0 || now < mark.getLong("next") || !LocalSky.nightAt(l, base)) return true;
        var owner = Characters.awake(l.getServer(), mark.getUUID("owner"));
        if (owner == null || owner.level() != l || !has(owner, OddJobsWaveEightPerks.LIVING_ROCK)) return true;
        for (long cell : mark.getLongArray("stones")) {
            var b = BlockPos.of(cell);
            if (!l.hasChunkAt(b) || !l.isEmptyBlock(b) || !allowed(owner, b) || Locks.keepsOut(l, b, owner)) continue;
            var rebuilt = net.minecraft.world.level.block.Block.updateFromNeighbourShapes(s.getBlock().defaultBlockState(), l, b);
            if (rebuilt.isAir() || !rebuilt.canSurvive(l,b)
                    || !l.isUnobstructed(rebuilt, b, net.minecraft.world.phys.shapes.CollisionContext.empty())) continue;
            var rubble = l.getEntitiesOfClass(ItemEntity.class, new AABB(b).inflate(1), item ->
                    item.isAlive() && (item.getOwner() == null || item.getOwner() == owner)
                    && (item.getItem().is(s.getBlock().asItem()) || s.is(Blocks.STONE)
                            && item.getItem().is(net.minecraft.world.item.Items.COBBLESTONE)));
            if (rubble.isEmpty() || !l.setBlockAndUpdate(b, rebuilt)) continue;
            var drop = rubble.getFirst();
            var left = drop.getItem().copy();
            left.shrink(1);
            if (left.isEmpty()) drop.discard();
            else drop.setItem(left);
            mark.putLong("next", now + 24000);
            FieldMarks.get(l).setDirty();
            Cue.done(l, b);
            break;
        }
        return true;
    }
}
