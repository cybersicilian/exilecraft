package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.contamination.LandContamination;
import com.cybersicilian.exile_core.food.GrownWhere;
import com.cybersicilian.exile_core.food.Vessels;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalRef;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.NonNullList;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * The soft Cooking gate on Farm & Charm's stove (#1085), as on the Farmer's Delight pot: a dish the pacing keys name
 * (Candlelight's stove dishes, fine dining) may botch for a cook below its level as it leaves the stove; the dish is
 * taken back from the output slot, its ingredients spent. The stove's {@code craft} takes the mod's own recipe class,
 * so the dish is read from the output slot (before and after) and its recipe found by result
 * ({@link Vessels#machineRecipe}). Only vanilla types are named; Pseudo, {@code require = 0}: skipped without the mod.
 * The dish carries what its ingredients carried, the toxin load (#2456) and the contamination load (#2797), pooled over
 * the output stack, whose match check ignores both so a loaded and a clean dish of a kind never stall the stove; a grill
 * slot's cooked item keeps its raw item's loads (#2811).
 */
@Pseudo
@Mixin(targets = "net.satisfy.farm_and_charm.core.block.entity.StoveBlockEntity")
abstract class StoveMealMixin extends BlockEntity {
    private static final ResourceLocation STOVE = ResourceLocation.fromNamespaceAndPath("farm_and_charm", "stove");

    private StoveMealMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Unique private boolean exile$lost;

    @Inject(method = "craft", at = @At("HEAD"))
    private void exile$reset(CallbackInfo ci, @Share("before") LocalRef<ItemStack> before) {
        before.set(null);
    }

    @Inject(method = "craft", at = @At(value = "INVOKE_ASSIGN",
            target = "Lnet/satisfy/farm_and_charm/core/block/entity/StoveBlockEntity;generateOutputItem(Lnet/satisfy/farm_and_charm/core/recipe/StoveRecipe;Lnet/minecraft/core/RegistryAccess;)Lnet/minecraft/world/item/ItemStack;"),
            cancellable = true)
    private void exile$outputBefore(CallbackInfo ci, @Share("before") LocalRef<ItemStack> before,
                                    @Share("slots") LocalRef<ItemStack[]> slots,
                                    @com.llamalad7.mixinextras.sugar.Local(ordinal=0) ItemStack dish) {
        if (level == null || level.isClientSide() || !((Object) this instanceof Container c)) return;
        var recipe = Vessels.machineRecipe(level, STOVE, dish);
        var outcome = recipe == null ? Vessels.Outcome.MADE : Vessels.outcome(this,recipe);
        exile$lost = outcome == Vessels.Outcome.LOST;
        if (outcome == Vessels.Outcome.SAVED) { ci.cancel(); return; }
        before.set(c.getItem(0).copy());
        ItemStack[] all = new ItemStack[c.getContainerSize()];   // what the craft takes is read off the slots after it
        for (int i = 0; i < all.length; i++) all[i] = c.getItem(i).copy();
        slots.set(all);
    }

    /** The dish's slot takes a dish whatever the loads of the one lying there; they pool after the craft (#2811). */
    @WrapOperation(method = {"canCraft", "craft"}, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;isSameItemSameComponents(Lnet/minecraft/world/item/ItemStack;Lnet/minecraft/world/item/ItemStack;)Z"))
    private boolean exile$sameButLoad(ItemStack a, ItemStack b, Operation<Boolean> same) {
        return same.call(GrownWhere.unloaded(a), GrownWhere.unloaded(b));
    }

    /** A grill slot's raw item cooked in place: the cooked one carries both its loads (#2811). */
    @WrapOperation(method = "tickGrill", require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/core/NonNullList;set(ILjava/lang/Object;)Ljava/lang/Object;"))
    private Object exile$grilledKeepsLoads(NonNullList<ItemStack> grill, int slot, Object cooked, Operation<Object> set) {
        ItemStack raw = grill.get(slot);
        if (cooked instanceof ItemStack done && done != raw) {
            List<ItemStack> from = List.of(raw);
            GrownWhere.carry(done, from);
            LandContamination.carryFrom(done, from);
        }
        return set.call(grill, slot, cooked);
    }

    @Inject(method = "craft", at = @At("RETURN"), require = 0)
    private void exile$dishMade(CallbackInfo ci, @Share("before") LocalRef<ItemStack> before,
                                @Share("slots") LocalRef<ItemStack[]> slots) {
        if (level == null || level.isClientSide() || before.get() == null || !((Object) this instanceof Container c)) return;
        ItemStack out = c.getItem(0);
        ItemStack was = before.get();
        int made = out.getCount() - (ItemStack.isSameItem(out, was) ? was.getCount() : 0);
        if (made <= 0) return;
        if (exile$lost) {
            out.shrink(made);
            return;
        }
        List<ItemStack> taken = taken(c, slots.get());
        GrownWhere.carryBatch(out, GrownWhere.total(taken), made);   // tainted ingredients taint the dish, pooled (#2811)
        LandContamination.carryBatch(out, LandContamination.total(taken), made);   // hot ones load it (#2811)
    }

    /** What the craft took from each ingredient slot (slot 0 is the dish's): the items gone from it, or the whole stack a remainder replaced. */
    @Unique
    private static List<ItemStack> taken(Container c, ItemStack[] was) {
        List<ItemStack> taken = new ArrayList<>();
        for (int i = 1; was != null && i < was.length && i < c.getContainerSize(); i++) {
            ItemStack now = c.getItem(i);
            if (was[i].isEmpty()) continue;
            int gone = ItemStack.isSameItem(was[i], now) ? was[i].getCount() - now.getCount() : was[i].getCount();
            if (gone > 0) taken.add(was[i].copyWithCount(gone));
        }
        return taken;
    }
}
