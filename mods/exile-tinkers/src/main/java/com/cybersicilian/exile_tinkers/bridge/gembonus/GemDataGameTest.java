package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import dev.shadowsoffire.apotheosis.socket.gem.GemRegistry;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;

/**
 * The roster's new gems as data (#1509; written by tools/progression/gen_gem_data.py): every one loads, and a spell
 * gem's resonant bonus counts only where electrum carries it.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class GemDataGameTest {
    /** The new gem kinds in docs/progression/gems.json: 30 combat, 13 spell, 13 hook. */
    static final int NEW_GEMS = 56;
    /** The spell gems give Iron's Spellbooks' attributes, so their files load only with it ({@code neoforge:conditions}). */
    static final int SPELL_GEMS = 13;
    /** Autunite's file carries the same condition on Alex's Caves. */
    static final int ALEXS_CAVES_GEMS = 1;

    private GemDataGameTest() {
    }

    @GameTest(template = "empty")
    public static void everyNewGemLoads(GameTestHelper helper) {
        List<ResourceLocation> ours = GemRegistry.INSTANCE.getKeys().stream()
                .filter(k -> k.getNamespace().equals(ExileTinkers.MODID) && !k.getPath().startsWith("test/")).toList();
        // Fourteen of the files carry a mod_loaded condition, so the count that should load is the roster less the
        // gems of a mod this run does not have: all 56 in the pack, 42 in a dev run with neither mod.
        int spell = ModList.get().isLoaded("irons_spellbooks") ? SPELL_GEMS : 0;
        int caves = ModList.get().isLoaded("alexscaves") ? ALEXS_CAVES_GEMS : 0;
        int expected = NEW_GEMS - SPELL_GEMS - ALEXS_CAVES_GEMS + spell + caves;
        helper.assertTrue(ours.size() == expected, expected + " new gems load, got " + ours.size() + ": " + ours);
        helper.assertTrue(ours.stream().filter(k -> k.getPath().startsWith("spell/")).count() == spell,
                spell + " spell gems");
        helper.assertTrue(ours.contains(ExileTinkers.id("single/autunite")) == (caves == 1),
                "autunite loads with Alex's Caves and only with it");
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void resonanceNeedsElectrum(GameTestHelper helper) {
        helper.assertTrue(ResonantBonus.carries(sword(helper, "tconstruct:electrum")), "an electrum build carries Resonance");
        helper.assertTrue(!ResonantBonus.carries(sword(helper, "tconstruct:iron")), "an iron build does not");
        helper.assertTrue(!ResonantBonus.carries(new ItemStack(Items.IRON_HELMET)), "nor plain gear");
        helper.succeed();
    }

    private static ItemStack sword(GameTestHelper helper, String head) {
        ResourceLocation id = ResourceLocation.fromNamespaceAndPath("tconstruct", "sword");
        helper.assertTrue(BuiltInRegistries.ITEM.get(id) instanceof IModifiable, "Tinkers' sword");
        return ToolBuildHandler.buildItemFromMaterials((IModifiable) BuiltInRegistries.ITEM.get(id),
                new MaterialNBT(List.of(variant(head), variant("tconstruct:wood"), variant("tconstruct:wood"))));
    }

    private static MaterialVariant variant(String id) {
        return MaterialVariant.of(MaterialVariantId.parse(id));
    }
}
