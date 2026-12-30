package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.data.ExileAttachments;
import com.cybersicilian.exile_core.explosive.ThrownCharge;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.level.ExplosionEvent;

public final class ChargeMarks {
    private static final String FACING = "exile_shaped_direction";
    private ChargeMarks() {}

    public static ItemStack snuffed() {
        var item = new ItemStack(Items.TNT);
        PerkAction.mark(item, "snuffed", "1");
        return item;
    }

    public static void placed(ServerLevel level, BlockPos pos, ItemStack item) {
        if (!item.is(Items.TNT) || !PerkAction.marked(item, "snuffed")
                || !level.getBlockState(pos).is(Blocks.TNT)) return;
        var chunk = level.getChunkAt(pos);
        chunk.getData(ExileAttachments.SNUFFED).put(pos.asLong(), 1L);
        chunk.setUnsaved(true);
    }

    public static void removed(LevelChunk chunk, BlockPos pos) {
        var marks = chunk.getExistingDataOrNull(ExileAttachments.SNUFFED.get());
        if (marks != null && marks.remove(pos.asLong()) != 0) chunk.setUnsaved(true);
    }

    static boolean snuffed(ServerLevel level, BlockPos pos) {
        var marks = level.getChunkAt(pos).getExistingDataOrNull(ExileAttachments.SNUFFED.get());
        return marks != null && marks.containsKey(pos.asLong());
    }

    static boolean forward(Direction facing, Vec3 offset) {
        return offset.x * facing.getStepX() + offset.y * facing.getStepY() + offset.z * facing.getStepZ() > 0;
    }

    static void shape(PrimedTnt charge, Direction facing) {
        charge.getPersistentData().putString(FACING, facing.getName());
        charge.setDeltaMovement(0, 0, 0);
    }

    /** Keep vanilla resistance, exposure, entity damage, knockback and all other detonation listeners. */
    static void blast(ExplosionEvent.Detonate event) {
        if (!(event.getExplosion().getDirectSourceEntity() instanceof PrimedTnt charge)) return;
        var facing = Direction.byName(charge.getPersistentData().getString(FACING));
        if (facing == null) return;
        var origin = event.getExplosion().center();
        event.getAffectedBlocks().removeIf(pos -> !forward(facing, pos.getCenter().subtract(origin)));
        event.getAffectedEntities().removeIf(e -> !forward(facing, e.getBoundingBox().getCenter().subtract(origin)));
    }

    static boolean near(ServerLevel level, BlockPos at) {
        for (var pos : BlockPos.betweenClosed(at.offset(-2, -2, -2), at.offset(2, 2, 2)))
            if (pos.distSqr(at) <= 4 && level.hasChunkAt(pos) && level.getBlockState(pos).is(Blocks.TNT)) return true;
        return !level.getEntities((net.minecraft.world.entity.Entity) null, new AABB(at).inflate(2),
                e -> (e instanceof ThrownCharge || e instanceof PrimedTnt) && e.isAlive()
                        && e.distanceToSqr(at.getCenter()) <= 4).isEmpty();
    }

    static boolean flag(PerkAction c) {
        var at = c.b.relative(c.face);
        if (!PerkAction.allowed(c.p, at) || Locks.keepsOut(c.l, at, c.p) || !c.l.isEmptyBlock(at)
                || !near(c.l, at)) return false;
        var hit = new BlockHitResult(c.b.getCenter().relative(c.face, .5), c.face, c.b, false);
        if (!c.h.useOn(new UseOnContext(c.p, InteractionHand.MAIN_HAND, hit)).consumesAction()
                || !banner(c.l, at)) return false;
        FieldWays.pin(c.p, "Charge", at);
        for (var q : Fellows.partyAwake(c.p))
            if (q != c.p && q.level() == c.l) FieldWays.pin(q, "Charge", at);
        return true;
    }

    static boolean banner(ServerLevel level, BlockPos pos) {
        var state = level.getBlockState(pos);
        return state.is(Blocks.RED_BANNER) || state.is(Blocks.RED_WALL_BANNER);
    }
}
