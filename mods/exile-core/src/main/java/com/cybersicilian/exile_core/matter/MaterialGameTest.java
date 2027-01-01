package com.cybersicilian.exile_core.matter;

import com.cybersicilian.exile.rules.matter.*;
import com.cybersicilian.exile.rules.multiblock.BlockInfo;
import com.cybersicilian.exile.rules.multiblock.BlockMatcher;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.chemistry.MakeupData;
import com.mojang.authlib.GameProfile;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingInput;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class MaterialGameTest {
    private static Material sample(String block) {
        return MakeupData.material(ResourceLocation.parse(block)).orElseThrow();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void compositionAndRoleControls(GameTestHelper h) {
        Material crystal=sample("minecraft:quartz_block");
        Material glass=sample("minecraft:glass");
        Material stone=sample("minecraft:sandstone");
        h.assertTrue(crystal.makeup().elements().equals(glass.makeup().elements())
                && glass.makeup().elements().equals(stone.makeup().elements()),"silica controls");
        h.assertTrue(crystal.affinity()>glass.affinity() && stone.sorption()>glass.sorption(),"form matters");
        Material copper=sample("minecraft:copper_block");
        Material patina=sample("minecraft:oxidized_copper");
        h.assertTrue(copper.conductivity()>patina.conductivity(),"patina impedes contact");
        if (MaterialBlocks.ENABLED) {
            var impeller=MakeupData.assembly(ResourceLocation.parse("exile_core:acid_impeller"));
            h.assertTrue(impeller.coverage()>0 && impeller.coverage()<1,"fixed stock only on the impeller");
            var gap=MakeupData.assembly(ResourceLocation.parse("exile_core:arc_gap"));
            h.assertTrue(gap.coverage()>0 && gap.equals(MakeupData.assembly(ResourceLocation.parse("exile_core:tuned_arc_gap"))),
                    "tuning preserves the paid structure");
            h.assertTrue(MakeupData.assembly(ResourceLocation.parse("exile_core:no_part")).coverage()==0,
                    "unknowns receive no machine credit");
            h.assertTrue(MakeupData.constituents(ResourceLocation.parse("exile_core:acid_impeller")).contains("Pb"),
                    "the scan sees structural lead");
            var silver=sample("chemlib:silver_metal_block");
            h.assertTrue(copper.conductivity()==silver.conductivity(),"matched electrical controls");
            Material lining=sample("tconstruct:seared_bricks");
            h.assertTrue(lining.canLine(.7,.3) && lining.insulation()>sample("minecraft:bricks").insulation(),
                    "high-performance lining");
            var core=BlockMatcher.parse("ae2:quartz_block");
            h.assertTrue(core.matches(BlockInfo.of("ae2:quartz_block")) && !core.matches(BlockInfo.of(lining.id())),
                    "an eligible lining cannot satisfy an exact core slot");
        }
        h.succeed();
    }

    private static ItemStack ingredient(String key) {
        if (!key.startsWith("#"))
            return new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse(key)));
        var tag=TagKey.create(Registries.ITEM,ResourceLocation.parse(key.substring(1)));
        return new ItemStack(BuiltInRegistries.ITEM.getTag(tag).orElseThrow().iterator().next().value());
    }

    private static boolean matches(GameTestHelper h,String path,int width,List<ItemStack> slots) {
        var id=ResourceLocation.parse("exile_core:"+path);
        var input=CraftingInput.of(width,slots.size()/width,slots);
        var level=h.getLevel();
        return level.getRecipeManager().getRecipesFor(RecipeType.CRAFTING,input,level).stream()
                .anyMatch(holder->holder.id().equals(id));
    }

    /** Require the actual recipient recipes on the combined pack, including Create, AE2 and Oritech. */
    @GameTest(template="empty",batch="material_interactions")
    public static void physicalSubstitutionCannotReplaceASignature(GameTestHelper h) {
        var cell=new ArrayList<>(List.of(ingredient("#c:nuggets/electrum"),ingredient("exile_core:flask_body"),
                ingredient("#c:nuggets/electrum")));
        h.assertTrue(matches(h,"resonance_cell",1,cell),"native cell with electrum contacts");
        cell.set(0,ingredient("minecraft:copper_ingot"));
        h.assertTrue(!matches(h,"resonance_cell",1,cell),"conductivity cannot replace the contact");
        var coil=new ArrayList<>(List.of(ingredient("#c:wires/copper"),ingredient("create:fluid_pipe"),
                ingredient("#c:wires/copper"),ingredient("ae2:charged_certus_quartz_crystal"),
                ingredient("oritech:magnetic_coil"),ingredient("ae2:charged_certus_quartz_crystal"),
                ingredient("#c:plates/copper"),ingredient("create:copper_casing"),ingredient("#c:plates/copper")));
        h.assertTrue(matches(h,"resonance_coil",3,coil),"combined coil recipe and charged Certus");
        for (String wrong:List.of("minecraft:quartz","create:copper_casing","minecraft:glass")) {
            coil.set(3,ingredient(wrong));
            h.assertTrue(!matches(h,"resonance_coil",3,coil),"missing one charged crystal with "+wrong);
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void wirePaintIsNotStock(GameTestHelper h) {
        if (MaterialBlocks.ENABLED) {
            var p=new net.minecraft.core.BlockPos(1,1,1);
            h.setBlock(p,com.cybersicilian.exile_core.wiring.Wiring.BUNDLE.get());
            var tile=(com.cybersicilian.exile_core.wiring.WireBundleBlockEntity)h.getBlockEntity(p);
            tile.add(com.cybersicilian.exile.rules.wiring.WireColour.RED);
            var kind=com.cybersicilian.exile_core.wiring.FacadeKind.PLAIN;
            tile.setFacade(net.minecraft.world.level.block.Blocks.COPPER_BLOCK.defaultBlockState(),kind);
            var first=MaterialBlocks.surface(h.getLevel(),h.absolutePos(p),h.getBlockState(p)).orElseThrow();
            tile.setFacade(net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),kind);
            var second=MaterialBlocks.surface(h.getLevel(),h.absolutePos(p),h.getBlockState(p)).orElseThrow();
            h.assertTrue(first.equals(second) && first.conductivity()==0,"a borrowed pattern changes no material");
            tile.setFacade(net.minecraft.world.level.block.Blocks.GLASS.defaultBlockState(),
                    com.cybersicilian.exile_core.wiring.FacadeKind.HARDENED);
            h.assertTrue(MaterialBlocks.surface(h.getLevel(),h.absolutePos(p),h.getBlockState(p))
                    .orElseThrow().form()==Material.Form.ROCK,"paid jacket changes the exposed layer");
        }
        h.succeed();
    }

    @GameTest(template="empty",batch="material_interactions")
    public static void copyArchiveAndProtectResearch(GameTestHelper h) {
        var level=h.getLevel();
        var a=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ObserverA"));
        var b=FakePlayerFactory.get(level,new GameProfile(UUID.randomUUID(),"ObserverB"));
        var archive=new MaterialArchive(new CompoundTag());
        archive.record(a,"private trial");
        var t=sample("minecraft:copper_block").contact(sample("minecraft:quartz_pillar"),true,18,50).orElseThrow();
        archive.research().observe(t,true,(q,json,schema)->CompletableFuture.completedFuture(
                Optional.of(Map.of("response","COUPLE"))),Runnable::run);
        var data=archive.save(new CompoundTag(),level.registryAccess());
        var copy=new MaterialArchive(data.copy());
        h.assertTrue(copy.note(a,0).equals("private trial") && copy.note(b,0).isEmpty(),"only the observer remembers");
        h.assertTrue(Material.pulse(copy.research().read(t)).coupled()==40,"shared world outcome");
        h.assertTrue(copy.research().rollback() && archive.research().revision()==1,"independent copy");
        h.succeed();
    }
}
