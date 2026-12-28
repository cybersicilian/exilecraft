package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.compat.JournalShot;
import com.cybersicilian.exile_core.multiblock.ConstructionOrders;
import com.simibubi.create.content.schematics.cannon.LaunchedItem;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Check again at impact, including across chunk unloads. A spent shot cannot replace a late obstruction. */
@Mixin(value = LaunchedItem.class, remap = false)
abstract class JournalShotMixin implements JournalShot {
    @Unique private String exile$owner;
    @Unique private BlockSnapshot exile$before;

    @Override public void exile$builder(String name) { exile$owner = name; }

    @Inject(method = "serializeNBT", at = @At("RETURN"))
    private void exile$save(HolderLookup.Provider lookup, CallbackInfoReturnable<CompoundTag> ci) {
        if (exile$owner != null) ci.getReturnValue().putString("ExileJournalBuilder", exile$owner);
    }

    @Inject(method = "fromNBT", at = @At("RETURN"))
    private static void exile$load(CompoundTag tag, HolderLookup.Provider lookup, HolderGetter<Block> blocks,
                                  CallbackInfoReturnable<LaunchedItem> ci) {
        if (tag.contains("ExileJournalBuilder") && ci.getReturnValue() instanceof JournalShot shot)
            shot.exile$builder(tag.getString("ExileJournalBuilder"));
    }

    @Inject(method = "update", at = @At("HEAD"), cancellable = true)
    private void exile$impact(Level level, CallbackInfoReturnable<Boolean> ci) {
        var shot = (LaunchedItem) (Object) this;
        if (exile$owner == null || shot.ticksRemaining > 0 || !(level instanceof ServerLevel server)) return;
        if (!ConstructionOrders.canFire(server, exile$owner, shot.target)) {
            ci.setReturnValue(true);
            return;
        }
        exile$before = BlockSnapshot.create(server.dimension(), server, shot.target);
    }

    @Inject(method = "update", at = @At("RETURN"))
    private void exile$placed(Level level, CallbackInfoReturnable<Boolean> ci) {
        BlockSnapshot before = exile$before;
        exile$before = null;
        if (before == null || !(level instanceof ServerLevel server) || server.getBlockState(before.getPos()).isAir()) return;
        var builder = server.getServer().getPlayerList().getPlayerByName(exile$owner);
        if (builder == null || EventHooks.onBlockPlace(builder, before, Direction.UP)) before.restore(before.getFlags() | 2);
    }
}
