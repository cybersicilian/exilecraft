package com.cybersicilian.exile_core.matter;

import java.util.*;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.items.ItemStackHandler;
import net.neoforged.neoforge.items.wrapper.RecipeWrapper;
import static com.cybersicilian.exile.rules.matter.Laboratory.Phase;

/** Test real recipe lookups with the pack mixins applied. These probes do not certify a
 * powered cycle, chunk unload, or physical assembly. Only run on disposable GameTest worlds. */
final class MachineChecks {
    private MachineChecks() {}
    static void check(GameTestHelper h,UUID id) {
        var solid=SpecimenBlock.stack(id,Phase.BLOCK);
        var powder=SpecimenBlock.stack(id,Phase.POWDER);
        var melt=SpecimenBlock.stack(id,Phase.MELT);
        if (ModList.get().isLoaded("create")) Kinetic.check(h,solid,powder,melt);
        if (ModList.get().isLoaded("oritech")) {
            electric(h,"pulverizer_block",solid,powder);
            electric(h,"fragment_forge_block",solid,powder);
            electric(h,"foundry_block",powder,melt);
        }
    }

    private static final class Kinetic {
        static void check(GameTestHelper h,ItemStack solid,ItemStack powder,ItemStack melt) {
            var level=h.getLevel();
            var holder=new ItemStackHandler(1);
            var wrapper=new RecipeWrapper(holder);
            for (var type:List.of(com.simibubi.create.AllRecipeTypes.MILLING,com.simibubi.create.AllRecipeTypes.CRUSHING)) {
                holder.setStackInSlot(0,solid.copy());
                var recipe=type.find(wrapper,level).orElseThrow().value();
                h.assertTrue(recipe.matches(wrapper,level) && ItemStack.matches(recipe.getResultItem(level.registryAccess()),powder),
                        "Native mill returned another identity");
                holder.setStackInSlot(0,SpecimenBlock.stack(UUID.randomUUID(),Phase.BLOCK));
                h.assertTrue(!recipe.matches(wrapper,level) && type.find(wrapper,level).isEmpty(),"cached mill recipe reused another sample");
            }
            var press=new net.minecraft.world.item.crafting.SingleRecipeInput(melt);
            var cast=com.simibubi.create.AllRecipeTypes.PRESSING.find(press,level).orElseThrow().value();
            h.assertTrue(ItemStack.matches(cast.getResultItem(level.registryAccess()),solid),"press lost the cast");
        }
    }

    @SuppressWarnings("unchecked")
    private static void electric(GameTestHelper h,String block,ItemStack input,ItemStack expected) {
        var pos=new BlockPos(1,1,1);
        var type=BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("oritech:"+block)).orElseThrow();
        h.setBlock(pos,type);
        var machine=h.getBlockEntity(pos);
        try {
            Class<?> base=Class.forName("rearth.oritech.block.base.entity.MachineBlockEntity");
            Class<?> recipe=Class.forName("rearth.oritech.init.recipes.OritechRecipe");
            var inputView=base.getDeclaredMethod("getInputView");
            var outputView=base.getDeclaredMethod("getOutputView");
            var lookup=base.getDeclaredMethod("getRecipe");
            var fits=base.getDeclaredMethod("canOutputRecipe",recipe);
            var craft=base.getDeclaredMethod("craftItem",recipe,List.class,List.class);
            for (var m:List.of(inputView,outputView,lookup,fits,craft)) m.setAccessible(true);
            var in=(List<ItemStack>)inputView.invoke(machine);
            var out=(List<ItemStack>)outputView.invoke(machine);
            in.set(0,input.copy());
            var chosen=(RecipeHolder<?>)((Optional<?>)lookup.invoke(machine)).orElseThrow();
            out.set(0,SpecimenBlock.stack(UUID.randomUUID(),Phase.POWDER));
            h.assertTrue(Boolean.FALSE.equals(fits.invoke(machine,chosen.value())),"mixed specimen identities");
            out.set(0,ItemStack.EMPTY);
            h.assertTrue(Boolean.TRUE.equals(fits.invoke(machine,chosen.value())),"empty output blocked");
            craft.invoke(machine,chosen.value(),out,in);
            h.assertTrue(in.getFirst().isEmpty() && ItemStack.matches(out.getFirst(),expected),"wrong dry cycle");
            out.set(0,ItemStack.EMPTY);
        } catch (ReflectiveOperationException e) {
            h.fail("Oritech API changed for "+block+" · "+e);
        }
    }
}
