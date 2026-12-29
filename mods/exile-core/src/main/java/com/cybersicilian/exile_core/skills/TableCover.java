package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.lockpick.Locks;
import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.server.level.*;
import net.minecraft.sounds.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** A vertical tabletop intercepts only trajectories that cross it, regardless of whom the arrow targets. */
final class TableCover {
    private TableCover() {}
    private static final String END = "exile_table_until";
    private static final String BASE = "exile_table_base";

    static void init() {
        NeoForge.EVENT_BUS.addListener(TableCover::tick);
    }

    static boolean raise(ServerPlayer p, BlockPos base) {
        var l = p.serverLevel();
        var at = base.above();
        if (!PerkAction.allowed(p, base) || Locks.keepsOut(l, base, p) || !l.isEmptyBlock(at)
                || !l.getEntitiesOfClass(Display.BlockDisplay.class, new AABB(at).inflate(.1),
                        d -> d.getPersistentData().contains(END)).isEmpty()) return false;
        var panel = EntityType.BLOCK_DISPLAY.create(l);
        if (panel == null) return false;
        boolean alongX = p.getDirection().getStepX() == 0;
        panel.setPos(at.getX() + (alongX ? 0 : .4375), at.getY(), at.getZ() + (alongX ? .4375 : 0));
        var tag = panel.saveWithoutId(new CompoundTag());
        tag.put("block_state", NbtUtils.writeBlockState(Blocks.OAK_PLANKS.defaultBlockState()));
        var scale = new ListTag();
        scale.add(FloatTag.valueOf(alongX ? 1 : .125f));
        scale.add(FloatTag.valueOf(1));
        scale.add(FloatTag.valueOf(alongX ? .125f : 1));
        var transform = tag.getCompound("transformation");
        transform.put("scale", scale);
        tag.put("transformation", transform);
        panel.load(tag);
        var d = panel.getPersistentData();
        d.putLong(END, l.getGameTime() + 100);
        d.putLong(BASE, base.asLong());
        d.putBoolean("alongX", alongX);
        return l.addFreshEntity(panel);
    }

    static AABB cover(BlockPos b, boolean alongX) {
        return new AABB(b.above()).deflate(alongX ? 0 : .4375, 0, alongX ? .4375 : 0);
    }

    private static void tick(EntityTickEvent.Pre e) {
        if (!(e.getEntity() instanceof Display.BlockDisplay panel) || !(panel.level() instanceof ServerLevel l)
                || !panel.getPersistentData().contains(END)) return;
        var d = panel.getPersistentData();
        BlockPos base = BlockPos.of(d.getLong(BASE));
        if (l.getGameTime() >= d.getLong(END) || l.isEmptyBlock(base)) {
            panel.discard();
            return;
        }
        AABB box = cover(base, d.getBoolean("alongX"));
        for (var arrow : l.getEntitiesOfClass(AbstractArrow.class, box.inflate(6))) {
            var from = arrow.position();
            var end = from.add(arrow.getDeltaMovement());
            if (box.clip(from, end).isEmpty() && !box.contains(from)) continue;
            arrow.discard();
            l.playSound(null, base, SoundEvents.SHIELD_BLOCK, SoundSource.BLOCKS, .9f, 1);
        }
    }
}
