package com.cybersicilian.exile_core.mixin.compat.create;

import com.cybersicilian.exile_core.matter.SpecimenMachines;
import com.cybersicilian.exile.rules.matter.SpecimenProcesses.*;
import com.simibubi.create.AllRecipeTypes;
import com.simibubi.create.content.kinetics.crusher.CrushingRecipe;
import com.simibubi.create.content.kinetics.millstone.MillingRecipe;
import com.simibubi.create.content.kinetics.press.PressingRecipe;
import com.simibubi.create.content.processing.recipe.StandardProcessingRecipe;
import java.util.Optional;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.crafting.*;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.common.crafting.DataComponentIngredient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The native millstone caches its last recipe. A strict component ingredient prevents a
 * subsequent capsule with the same item and a different reference from using the old output. */
@Mixin(value=AllRecipeTypes.class,remap=false)
abstract class SpecimenRecipeMixin {
    @Inject(method="find",at=@At("RETURN"),cancellable=true)
    private void exile$sample(RecipeInput input,Level world,CallbackInfoReturnable<Optional<RecipeHolder<?>>> cir) {
        if (!com.cybersicilian.exile_core.matter.MaterialBlocks.ENABLED) return;
        if (cir.getReturnValue().isPresent() || !(world instanceof ServerLevel level) || input.size()==0) return;
        var type=(AllRecipeTypes)(Object)this;
        if (type!=AllRecipeTypes.MILLING && type!=AllRecipeTypes.CRUSHING && type!=AllRecipeTypes.PRESSING) return;
        var stack=input.getItem(0);
        if (!SpecimenMachines.sample(stack)) return;
        var station=type==AllRecipeTypes.PRESSING?Station.PRESS:Station.MILL;
        var quote=SpecimenMachines.quote(level,stack,station,Conditions.COLD);
        if (quote.isEmpty()) return;
        var id=ResourceLocation.fromNamespaceAndPath("exile_core","specimen/"+type.name().toLowerCase(java.util.Locale.ROOT));
        var ingredient=DataComponentIngredient.of(true,stack.copyWithCount(1));
        var out=quote.get().result();
        Recipe<?> recipe;
        if (type==AllRecipeTypes.MILLING)
            recipe=new StandardProcessingRecipe.Builder<MillingRecipe>(MillingRecipe::new,id).require(ingredient).output(out).duration(120).build();
        else if (type==AllRecipeTypes.CRUSHING)
            recipe=new StandardProcessingRecipe.Builder<CrushingRecipe>(CrushingRecipe::new,id).require(ingredient).output(out).duration(120).build();
        else recipe=new StandardProcessingRecipe.Builder<PressingRecipe>(PressingRecipe::new,id).require(ingredient).output(out).build();
        cir.setReturnValue(Optional.of(new RecipeHolder<>(id,recipe)));
    }
}
