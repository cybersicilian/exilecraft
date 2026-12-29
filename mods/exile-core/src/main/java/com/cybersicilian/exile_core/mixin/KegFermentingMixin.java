package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile.rules.SkillGains;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.food.Vessels;
import com.cybersicilian.exile_core.food.larder.LastFerment;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Fermenting trains Cooking (docs/guns-and-brewing.md, Brewing). Brewin' and Chewin's keg returns true from
 * {@code processFermenting} only when a batch finishes; its {@code lastRecipeID} is that batch's recipe, whose result
 * item (for a fluid result, the drinks a full keg pours) goes to {@link Vessels#batchDone}. Only vanilla types are
 * named, so Exile Core needs no compile dependency. Pseudo: skipped without Brewin' and Chewin'; {@code require = 0}
 * so a renamed method only loses the XP. It hands the cellar its recipe ({@link LastFerment}, #2731).
 * A kindle drinker beside the keg is one more lit heat source in its count
 * ({@code Heat.kindled}, #1029): its {@code temp} local takes one step warmer as it is stored.
 */
@Pseudo
@Mixin(targets = "umpaz.brewinandchewin.common.block.entity.KegBlockEntity")
abstract class KegFermentingMixin extends BlockEntity implements LastFerment {
    @Shadow
    private ResourceLocation lastRecipeID;

    private KegFermentingMixin(BlockEntityType<?> type, BlockPos pos, BlockState state) { super(type, pos, state); }

    @Override
    public ResourceLocation exile$lastFerment() {
        return lastRecipeID;
    }

    /** The keg reads the recipe duration on each productive tick. Never advance a stalled batch. */
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "processFermenting", at = @At(value = "INVOKE",
            target = "Lumpaz/brewinandchewin/common/crafting/KegFermentingRecipe;getFermentTime()I"), require = 1)
    private int exile$duration(int ticks) {
        return SkillGains.faster(ticks, ExileSkills.bonus(Vessels.cookOf(this), "fermentation.keg_speed"));
    }

    @Inject(method = "processFermenting", at = @At("RETURN"), require = 0)
    private void exile$fermented(CallbackInfoReturnable<Boolean> cir) {
        if (!cir.getReturnValueZ() || level == null || level.isClientSide() || lastRecipeID == null) return;
        level.getRecipeManager().byKey(lastRecipeID).ifPresent(holder ->
                Vessels.batchDone(this, holder.value().getResultItem(level.registryAccess()), NicheMakes.FERMENT));
    }

    @ModifyVariable(method = "updateTemperature", at = @At("STORE"), name = "temp", require = 0)
    private int exile$kindled(int temp) {
        return level != null && com.cybersicilian.exile_core.heat.Heat.kindled(level, worldPosition) ? temp + 1 : temp;
    }
}
