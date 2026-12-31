package com.cybersicilian.exile_core.mixin.compat.ae2;

import appeng.api.crafting.IPatternDetails;
import appeng.api.crafting.PatternDetailsHelper;
import appeng.util.inv.AppEngInternalInventory;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.compat.CompatAttachments;
import com.cybersicilian.exile_core.compat.PatternSlot;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import appeng.api.networking.IGridNode;
import appeng.api.networking.ticking.TickRateModulation;
import appeng.api.stacks.KeyCounter;
import appeng.blockentity.crafting.IMolecularAssemblerSupportedPattern;
import appeng.blockentity.crafting.MolecularAssemblerBlockEntity;
import com.cybersicilian.exile_core.compat.MachineRuns;
import com.cybersicilian.exile_core.compat.ae2.Ae2Patterns;
import com.cybersicilian.exile_core.compat.ae2.AssemblyPattern;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Learned patterns in AE2's molecular assembler (#2575, as Create's crafter, #2570): it runs a crafting pattern only if
 * its owner knows the recipe's pattern ({@link MachineRuns#mayRun}). Two doors, checked against AE2 19.2.20:
 * <ul>
 *   <li>{@code pushPattern}, where a pattern provider (AE2's or ExtendedAE's) hands it a job: refused, the provider keeps
 *   the ingredients and the job waits, as with a busy assembler.</li>
 *   <li>{@code tickingRequest}'s call to {@code assemble}, where it crafts, which also covers a pattern placed in its own
 *   slot and fed by hoppers: refused, the ingredients stay in its grid and it tries again later.</li>
 * </ul>
 * Both regular and expanded grids require the learned recipe; smithing and stonecutting patterns pass, as
 * {@code Patterns} gates crafting recipes only. {@code require = 0}: an AE2 update leaves the assembler ungated.
 */
@Mixin(value = MolecularAssemblerBlockEntity.class, remap = false)
abstract class AssemblerPatternMixin implements PatternSlot {
    @Shadow @Final private AppEngInternalInventory patternInv;
    @Shadow @Final private AppEngInternalInventory gridInv;
    @Shadow private boolean forcePlan;
    @Shadow private double progress;
    @Unique private static final String EXILE$SPARE = "exile_second_pattern";

    @Unique
    private ItemStack exile$spare(BlockEntity be) {
        var tag = be.getPersistentData();
        if (!tag.contains(EXILE$SPARE)) return ItemStack.EMPTY;
        return ItemStack.parseOptional(be.getLevel().registryAccess(), tag.getCompound(EXILE$SPARE));
    }

    @Override
    public boolean exile$pattern(ServerPlayer p, ItemStack hand) {
        var be = (BlockEntity) (Object) this;
        if (!be.hasData(CompatAttachments.MACHINE_OWNER)
                || !Characters.id(p).equals(be.getData(CompatAttachments.MACHINE_OWNER))) return false;
        var spare = exile$spare(be);
        if (spare.isEmpty()) {
            if (hand.isEmpty() || !patternInv.isItemValid(0, hand)
                    || !(PatternDetailsHelper.decodePattern(hand, be.getLevel()) instanceof IMolecularAssemblerSupportedPattern pattern)
                    || !exile$may(pattern)) return false;
            spare = hand.copyWithCount(1);
            be.getPersistentData().put(EXILE$SPARE, spare.save(p.registryAccess()));
            if (!p.getAbilities().instabuild) hand.shrink(1);
        } else if (RoleMaterials.writingSurface(hand)) {
            be.getPersistentData().remove(EXILE$SPARE);
            if (!p.getInventory().add(spare)) p.drop(spare, false);
        } else if (hand.isEmpty()) {
            var active = patternInv.getStackInSlot(0);
            if (forcePlan || !gridInv.isEmpty() || progress > 0
                    || !(PatternDetailsHelper.decodePattern(spare, be.getLevel()) instanceof IMolecularAssemblerSupportedPattern pattern)
                    || !exile$may(pattern)) {
                Cue.no(p, be.getBlockPos());
                return true;
            }
            if (active.isEmpty()) be.getPersistentData().remove(EXILE$SPARE);
            else be.getPersistentData().put(EXILE$SPARE, active.save(p.registryAccess()));
            patternInv.setItemDirect(0, spare);
        } else return false;
        be.setChanged();
        Cue.done(p.serverLevel(), be.getBlockPos());
        return true;
    }

    @Inject(method = "addAdditionalDrops", at = @At("TAIL"))
    private void exile$recover(Level level, BlockPos pos, List<ItemStack> drops, CallbackInfo ci) {
        var spare = exile$spare((BlockEntity) (Object) this);
        if (!spare.isEmpty()) drops.add(spare);
    }

    @Inject(method = "clearContent", at = @At("TAIL"))
    private void exile$clear(CallbackInfo ci) {
        ((BlockEntity) (Object) this).getPersistentData().remove(EXILE$SPARE);
    }

    @Shadow
    private IMolecularAssemblerSupportedPattern myPlan;

    @Inject(method = "pushPattern", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$patternOnPush(IPatternDetails details, KeyCounter[] inputs, Direction ejectionDirection,
                                     CallbackInfoReturnable<Boolean> cir) {
        if (!Ae2Patterns.mayPush((BlockEntity) (Object) this, details, inputs)) cir.setReturnValue(false);
    }

    // A locally inserted pattern can be supplied by hoppers. Restore single-item slots on removal.
    @Inject(method = "recalculatePlan", at = @At("RETURN"))
    private void exile$inputLimits(CallbackInfo ci) {
        for (int i = 0; i < 9; i++)
            gridInv.setMaxStackSize(i, myPlan instanceof AssemblyPattern assembly ? assembly.slotLimit(i) : 1);
    }

    @Inject(method = "tickingRequest", require = 0, cancellable = true, at = @At(value = "INVOKE",
            target = "Lappeng/blockentity/crafting/IMolecularAssemblerSupportedPattern;assemble(Lnet/minecraft/world/item/crafting/CraftingInput;Lnet/minecraft/world/level/Level;)Lnet/minecraft/world/item/ItemStack;"))
    private void exile$patternOnCraft(IGridNode node, int ticksSinceLastCall, CallbackInfoReturnable<TickRateModulation> cir) {
        if (!exile$may(myPlan)) cir.setReturnValue(TickRateModulation.SLOWER);
    }

    private boolean exile$may(IPatternDetails details) {
        return Ae2Patterns.mayRun((BlockEntity) (Object) this, details);
    }
}
