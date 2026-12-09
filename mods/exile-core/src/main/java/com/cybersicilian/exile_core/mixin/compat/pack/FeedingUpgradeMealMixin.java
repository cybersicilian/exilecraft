package com.cybersicilian.exile_core.mixin.compat.pack;

import com.cybersicilian.exile_core.compat.pack.PackMeals;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.p3pp3rf1y.sophisticatedcore.inventory.ITrackedContentsItemHandler;
import net.p3pp3rf1y.sophisticatedcore.upgrades.UpgradeWrapperBase;
import net.p3pp3rf1y.sophisticatedcore.upgrades.feeding.FeedingUpgradeItem;
import net.p3pp3rf1y.sophisticatedcore.upgrades.feeding.FeedingUpgradeWrapper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * The feeding upgrade picks a varied meal that fits the calorie reserve (#951, {@link PackMeals}) instead of the first
 * edible stack: it offers the pack's slots in {@link PackMeals#order} to Sophisticated's own per-stack feed, which keeps
 * its filter, hunger level and hurt rules. Sophisticated Core 1.5.43; applied only with Sophisticated Backpacks
 * ({@code CompatMixinPlugin}); {@code require = 0} so an update loses the rule, not the game. Extends the target's
 * superclass to reach its {@code storageWrapper}.
 */
@Mixin(value = FeedingUpgradeWrapper.class, remap = false)
abstract class FeedingUpgradeMealMixin extends UpgradeWrapperBase<FeedingUpgradeWrapper, FeedingUpgradeItem> {
    private FeedingUpgradeMealMixin() { super(null, null, null); }

    @Shadow
    private boolean tryFeedingStack(Level level, int hungerLevel, Player player, Integer slot, ItemStack stack,
                                    ITrackedContentsItemHandler inventory) { throw new AssertionError(); }

    @Inject(method = "tryFeedingFoodFromStorage", at = @At("HEAD"), cancellable = true, require = 0)
    private void exile$variedMeal(Level level, int hungerLevel, Player player, CallbackInfoReturnable<Boolean> ci) {
        if (!(player instanceof ServerPlayer sp)) return;
        ITrackedContentsItemHandler inv = storageWrapper.getInventoryForUpgradeProcessing();
        for (int slot : PackMeals.order(sp, inv)) {
            if (tryFeedingStack(level, hungerLevel, player, slot, inv.getStackInSlot(slot), inv)) {
                ci.setReturnValue(true);
                return;
            }
        }
        ci.setReturnValue(false);
    }
}
