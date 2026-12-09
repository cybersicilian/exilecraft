package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.Toxins;
import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.larder.TankLoads;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.fluids.FluidStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArg;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Brewin' and Chewin's keg keeps both loads (#2811): what its inputs carried, the toxin load ({@link GrownWhere}) and
 * the contamination load ({@link LandContamination}), goes onto what it ferments. The inputs' loads are read as
 * {@code processFermenting} takes one of each ({@code extractItem}). An item result joins the output slot with the
 * slot's own loads, so it merges, and the slot's loads are pooled over it after; a drink result waits in the tank as
 * servings ({@link TankLoads}, saved with the keg), and every drink {@code fluidExtract} pours (by hand, at the tap,
 * or a worker's cup, {@code KegWork}) is stamped with one serving's loads before the keg compares it with its output
 * slot. Drinks poured back in pool with the tank. Only vanilla and NeoForge types are named; Pseudo and
 * {@code require = 0}: skipped without the mod. A keg broken while it holds a drink keeps the loads on its item
 * ({@code writeDrink}, which the mod's {@code copy_drink} loot function and the picked block both write, and which the
 * placed keg reads back through {@code loadAdditional}); fluid a pipe or {@code FluidUtil} moves through the keg's tank
 * capability outside a pour or a ferment pools as clean servings or, run dry, resets the loads
 * ({@link TankLoads#piped}, the tank's change callback, #2820). Fluid a pipe draws off carries one serving's loads on
 * the stack, and loaded fluid piped in pools them ({@link TankLoads.Vessel}, asked by the tank, {@code KegTankLoadsMixin},
 * #2825), so a keg cannot launder a drink through another.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.block.entity.KegBlockEntity")
abstract class KegLoadsMixin extends BlockEntity implements TankLoads.Vessel {
    @Unique
    private final TankLoads exile$tank = new TankLoads();
    /** The inputs taken by the batch finishing this tick, and the output slot's count before its item result. */
    @Unique
    private Toxins.Load exile$taint = Toxins.Load.NONE;
    @Unique
    private double exile$load;
    @Unique
    private int exile$outBefore = -1;
    @Unique
    private boolean exile$brewedFluid;
    /** Depth of the keg's own moves (a ferment, a pour), whose tank changes they account for themselves. */
    @Unique
    private int exile$busy;
    /** The tank's mB as last seen, to tell what a pipe moved (#2820). */
    @Unique
    private int exile$lastMb;
    /** Fluid a pipe is putting in right now, with whatever loads it carries (#2825). */
    @Unique
    private FluidStack exile$pipedIn = FluidStack.EMPTY;

    private KegLoadsMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    /** The keg's six slots as live stacks (slot 5 its output). */
    @Shadow
    public abstract NonNullList<ItemStack> getDroppableInventory();

    @Inject(method = "processFermenting", at = @At("HEAD"), require = 0)
    private void exile$batchStarts(CallbackInfoReturnable<Boolean> cir) {
        exile$busy++;
        exile$taint = Toxins.Load.NONE;
        exile$load = 0;
        exile$outBefore = -1;
        exile$brewedFluid = false;
    }

    /** Each input item the finished batch takes adds its loads. */
    @ModifyExpressionValue(method = "processFermenting", require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/container/AbstractedItemHandler;extractItem(IIZ)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$takesInput(ItemStack taken) {
        List<ItemStack> one = List.of(taken);
        exile$taint = exile$taint.plus(GrownWhere.total(one));
        exile$load += LandContamination.total(one);
        return taken;
    }

    /** An item result goes in with the output slot's loads, so a loaded and a clean batch merge (pooled at RETURN). */
    @ModifyArg(method = "processFermenting", index = 1, require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/container/AbstractedItemHandler;insertItem(ILnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$resultLikeOutput(ItemStack result) {
        ItemStack out = getDroppableInventory().get(5);
        boolean merges = !out.isEmpty()
                && ItemStack.isSameItemSameComponents(GrownWhere.unloaded(out), GrownWhere.unloaded(result));
        exile$outBefore = merges ? out.getCount() : 0;
        return merges ? out.copyWithCount(result.getCount()) : result;
    }

    @Inject(method = "processFermenting", require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/container/AbstractedFluidTank;setAbstractedFluid(Lumpaz/brewinandchewin/common/utility/AbstractedFluidStack;)V"))
    private void exile$brewsFluid(CallbackInfoReturnable<Boolean> cir) {
        exile$brewedFluid = true;
    }

    @Inject(method = "processFermenting", at = @At("RETURN"), require = 0)
    private void exile$batchDone(CallbackInfoReturnable<Boolean> cir) {
        exile$busy = Math.max(0, exile$busy - 1);
        if (level == null || level.isClientSide()) return;
        exile$lastMb = TankLoads.tank(level, worldPosition).getAmount();
        if (!cir.getReturnValueZ()) return;
        if (exile$outBefore >= 0) {
            ItemStack out = getDroppableInventory().get(5);
            int made = out.getCount() - exile$outBefore;
            GrownWhere.carryBatch(out, exile$taint, made);
            LandContamination.carryBatch(out, exile$load, made);
        }
        if (exile$brewedFluid) exile$tank.brewed(TankLoads.tank(level, worldPosition), exile$taint, exile$load);
        exile$outBefore = -1;
    }

    /** The tank and the container before a pour or a fill. */
    @Inject(method = "fluidExtract", at = @At("HEAD"), require = 0)
    private void exile$beforePour(ItemStack slotIn, int max, boolean inGui, boolean creative,
                                  CallbackInfoReturnable<List<ItemStack>> cir,
                                  @Share("tank") LocalRef<FluidStack> tank, @Share("in") LocalRef<ItemStack> in) {
        exile$busy++;
        if (level == null || level.isClientSide()) return;
        tank.set(TankLoads.tank(level, worldPosition).copy());
        in.set(slotIn.copy());
    }

    /** The drink a pour makes carries one serving's loads, so the keg compares and stacks it as it is. */
    @ModifyExpressionValue(method = "fluidExtract", require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/crafting/KegPouringRecipe;assemble(Lumpaz/brewinandchewin/common/utility/KegRecipeWrapper;Lnet/minecraft/core/HolderLookup$Provider;)Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack exile$servingLoads(ItemStack drink) {
        if (level == null || level.isClientSide()) return drink;
        return exile$tank.stamp(drink, TankLoads.tank(level, worldPosition));
    }

    /** Drinks poured back in pool with the tank's servings; a tank run dry forgets its loads. */
    @Inject(method = "fluidExtract", at = @At("RETURN"), require = 0)
    private void exile$afterPour(ItemStack slotIn, int max, boolean inGui, boolean creative,
                                 CallbackInfoReturnable<List<ItemStack>> cir,
                                 @Share("tank") LocalRef<FluidStack> tank, @Share("in") LocalRef<ItemStack> in) {
        exile$busy = Math.max(0, exile$busy - 1);
        if (level == null || level.isClientSide() || tank.get() == null || in.get() == null) return;
        FluidStack now = TankLoads.tank(level, worldPosition);
        exile$lastMb = now.getAmount();
        if (now.isEmpty()) {
            exile$tank.reset();
            return;
        }
        int before = tank.get().getAmount();
        int poured = in.get().getCount() - slotIn.getCount();
        if (now.getAmount() > before && poured > 0) exile$tank.filled(now, before, in.get(), poured);
    }

    @Inject(method = "saveAdditional", at = @At("RETURN"), require = 0)
    private void exile$saveLoads(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        exile$tank.save(tag);
    }

    @Inject(method = "loadAdditional", at = @At("RETURN"), require = 0)
    private void exile$loadLoads(CompoundTag tag, HolderLookup.Provider provider, CallbackInfo ci) {
        exile$tank.load(tag);
        // the tank as NeoForge's FluidTank saved it, under the keg's "FluidTank" (no level yet while a chunk loads)
        exile$lastMb = FluidStack.parseOptional(provider, tag.getCompound("FluidTank").getCompound("Fluid")).getAmount();
    }

    /** The drink a broken (or picked) keg keeps on its item carries its servings' loads (#2820). */
    @Inject(method = "writeDrink", at = @At("RETURN"), require = 0)
    private void exile$drinkKeepsLoads(CompoundTag tag, HolderLookup.Provider provider,
                                       CallbackInfoReturnable<CompoundTag> cir) {
        exile$tank.save(cir.getReturnValue());
    }

    /** The tank's change callback runs {@link #exile$tankChanged} first, then the mod's own (its auto-pour). */
    @ModifyArg(method = "createFluidTank", index = 1, require = 0, at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/platform/BnCPlatformHelper;createKegTank(JLjava/lang/Runnable;)Lumpaz/brewinandchewin/common/container/AbstractedFluidTank;"))
    private Runnable exile$watchTank(Runnable onChanged) {
        return () -> {
            exile$tankChanged();
            onChanged.run();
        };
    }

    /** The keg's tank asks this keg as a pipe moves fluid through it (#2825). */
    @Inject(method = "createFluidTank", at = @At("RETURN"), require = 0)
    private void exile$ownTank(CallbackInfoReturnable<Object> cir) {
        if (cir.getReturnValue() instanceof TankLoads.Piped tank) tank.exile$vessel(this);
    }

    @Override
    public FluidStack exile$outgoing(FluidStack contents) {
        if (exile$busy > 0 || level == null || level.isClientSide()) return contents;
        return exile$tank.stamp(contents, contents);
    }

    @Override
    public void exile$incoming(FluidStack in) {
        exile$pipedIn = in;
    }

    /**
     * Fluid moved through the capability, not by a pour or a ferment: pool it with the servings, clean or as the loads
     * it was drawn off with (#2825), or reset (#2820).
     */
    @Unique
    private void exile$tankChanged() {
        if (exile$busy > 0 || level == null || level.isClientSide()) return;
        FluidStack now = TankLoads.tank(level, worldPosition);
        exile$tank.piped(now, exile$lastMb, exile$pipedIn);
        exile$lastMb = now.getAmount();
    }
}
