package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.artifact.Artifact;
import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.ArtifactGenerator;
import com.cybersicilian.exile.rules.artifact.ArtifactMaterials;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile.rules.artifact.ArtifactRequest;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.jewel.Jewelry;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.loot.LootCategory;
import java.util.List;
import java.util.Optional;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Runtime stats adapter GameTests (#3287, part of #1425): a found heirloom blade/axe/helm becomes a real Tinkers tool
 * with its rolled materials, reduced modifier slots and artifact trait; a found ring/amulet carries its two accessory
 * affixes; a found crown carries its common-tier passive affix.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class ArtifactAdapterGameTest {
    private ArtifactAdapterGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 400)
    public static void everyModifiableCanDropAsAnInitializedHeirloom(GameTestHelper h) {
        var server = h.getLevel().getServer();
        var find = new com.cybersicilian.exile_core.artefact.HeirloomData.Find(server, 10, id -> 10);
        var pool = HeirloomDrops.pool(find);
        var registry = net.minecraft.core.registries.BuiltInRegistries.ITEM;
        var profile = ArtifactProfile.of(ArtifactGenerator.generate(new ArtifactRequest(
                37L, Optional.of(ArtifactForm.BLADE), 3, "Arin", "Fen", 9, List.of()), ArtifactMaterials.all()));
        int count = 0;
        for (Item item : registry) {
            if (!(item instanceof IModifiable tool)) continue;
            var id = registry.getKey(item);
            h.assertTrue(pool.contains(id), "missing from the final act pool " + id);
            var built = ArtifactAdapter.buildGear(id, profile, net.minecraft.util.RandomSource.create(17));
            h.assertTrue(built.is(item) && built.getCount() == 1 && ToolStack.isInitialized(built),
                    "failed to build a single initialized " + id);
            var slots = slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook.stats(tool.getToolDefinition());
            var materials = ToolStack.from(built).getMaterials();
            h.assertTrue(slots.size() == materials.size(), "incorrect part count on " + id);
            for (int i = 0; i < slots.size(); i++)
                h.assertTrue(slimeknights.tconstruct.library.materials.MaterialRegistry.getInstance()
                        .getMaterialStats(materials.get(i).getId(), slots.get(i)).isPresent(), "incompatible part on " + id);
            count++;
        }
        h.assertTrue(count > 0 && count == pool.size(), "every registered equipment type exactly once");
        var early = new com.cybersicilian.exile_core.artefact.HeirloomData.Find(server, 1, id -> 8);
        h.assertTrue(!HeirloomDrops.pool(early).contains(net.minecraft.resources.ResourceLocation.parse("tconstruct:slime_wings")),
                "early loot respects the wings' act");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void inheritanceKeepsToolAndDeed(GameTestHelper h) {
        var donor = new ItemStack(Items.GOAT_HORN);
        net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                donor, tag -> {
                    tag.putInt("exile_heirloom", 17);
                    tag.putString("exile_heirloom_form", "INSTRUMENT");
                    tag.putString("exile_heirloom_power", "THUNDER/WAR");
                    tag.putBoolean("unrelated", true);
                });
        var design = com.cybersicilian.exile_core.artefact.HeirloomData.style(donor).orElseThrow();
        var source = new HeirloomPlans();
        int count = 0;
        for (Item item : net.minecraft.core.registries.BuiltInRegistries.ITEM) {
            if (!(item instanceof IModifiable)) continue;
            var target = new ItemStack(item);
            var pair = List.of(donor, target);
            var plan = source.plans(h.getLevel(), pair).getFirst();
            var result = plan.build();
            h.assertTrue(com.cybersicilian.exile_core.artefact.HeirloomData.style(result).orElseThrow().equals(design),
                    "the same jewel fits the new tool");
            h.assertTrue(result.is(item) && !target.has(net.minecraft.core.component.DataComponents.CUSTOM_NAME),
                    "preview uses a copy");
            h.assertTrue(HeirloomPlans.wear(result) == com.cybersicilian.exile.rules.artifact.ArtRecipe.Wear.BATTERED,
                    "battle damage survives transfer");
            var data = result.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA).copyTag();
            h.assertTrue(data.getInt("exile_heirloom") == 17 && !data.contains("unrelated")
                    && data.getString("exile_heirloom_power").equals("THUNDER/WAR"), "only lineage transfers");
            h.assertTrue(source.plans(h.getLevel(), List.of(donor, result)).isEmpty(), "no double binding");
            count++;
        }
        h.assertTrue(count > 0, "Tinkers gear is registered");

        // A native item with an existing token can inherit without tool parts or generated artwork.
        var nativeItem = new ItemStack(Items.COMPASS);
        var mark = new Artefacts.Mark(ExileTinkers.id("test_compass"), Optional.of(java.util.UUID.randomUUID()));
        nativeItem.set(Artefacts.MARK.get(), mark);
        var heir = source.plans(h.getLevel(), List.of(donor, nativeItem)).getFirst().build();
        h.assertTrue(heir.is(Items.COMPASS) && Artefacts.mark(heir).orElseThrow().equals(mark)
                && !source.starts(heir), "native heirloom preserves its claim and cannot be consumed");
        h.assertTrue(com.cybersicilian.exile_core.artefact.HeirloomData.read(heir).equals(
                com.cybersicilian.exile_core.artefact.HeirloomData.read(donor))
                && com.cybersicilian.exile_core.artefact.HeirloomData.style(heir).isEmpty(),
                "native heirloom carries its power without generated art");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void foundBladeIsTinkersToolWithMaterialsSlotsAndTrait(GameTestHelper h) {
        Artifact blade = ArtifactGenerator.generate(
                new ArtifactRequest(42L, Optional.of(ArtifactForm.BLADE), 2, "Maren", "Ashford", -120, List.of()), ArtifactMaterials.all());
        ArtifactProfile profile = ArtifactProfile.of(blade);

        ItemStack adapted = Artefacts.adaptArtifact(new ItemStack(Items.IRON_SWORD), profile, h.getLevel().getRandom());
        h.assertTrue(adapted.getItem() instanceof IModifiable && ToolStack.isInitialized(adapted),
                "found heirloom blade becomes an initialized Tinkers tool");
        ToolStack tool = ToolStack.from(adapted);
        h.assertTrue(tool.getMaterials().size() == 3, "blade carries three part materials");
        h.assertTrue(tool.getFreeSlots(SlotType.UPGRADE) == profile.modifierSlots(),
                "early blade carries 1 upgrade slot, got " + tool.getFreeSlots(SlotType.UPGRADE));
        ModifierId trait = ArtifactTraitModifiers.modifierId(profile.traitId());
        h.assertTrue(trait != null && tool.getModifierLevel(trait) == 1,
                "blade carries its generated artifact trait " + profile.traitId());

        // Act 6+ legendary axe and helm carry 2 modifier slots.
        Artifact axe = ArtifactGenerator.generate(
                new ArtifactRequest(99L, Optional.of(ArtifactForm.AXE), 7, "Torin", "Coldwater", -40, List.of()), ArtifactMaterials.all());
        ItemStack axeStack = Artefacts.adaptArtifact(ItemStack.EMPTY, ArtifactProfile.of(axe), h.getLevel().getRandom());
        h.assertTrue(ToolStack.isInitialized(axeStack) && ToolStack.from(axeStack).getFreeSlots(SlotType.UPGRADE) == 2,
                "Act 7 heirloom axe carries 2 upgrade slots");

        Artifact helm = ArtifactGenerator.generate(
                new ArtifactRequest(105L, Optional.of(ArtifactForm.HELM), 4, "Bran", "Stonehall", -80, List.of()), ArtifactMaterials.all());
        ItemStack helmStack = Artefacts.adaptArtifact(ItemStack.EMPTY, ArtifactProfile.of(helm), h.getLevel().getRandom());
        h.assertTrue(ToolStack.isInitialized(helmStack) && ToolStack.from(helmStack).getMaterials().size() == 2,
                "heirloom helm becomes a 2-part Tinkers plate helmet");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void foundRingCarriesTwoAccessoryAffixes(GameTestHelper h) {
        Artifact ring = ArtifactGenerator.generate(
                new ArtifactRequest(77L, Optional.of(ArtifactForm.RING), 4, "Sera", "Greymantle", -210, List.of()), ArtifactMaterials.all());
        ArtifactProfile profile = ArtifactProfile.of(ring);

        ItemStack adapted = Artefacts.adaptArtifact(accessory(h, Jewelry.RING.get()), profile, h.getLevel().getRandom());
        h.assertTrue(AffixHelper.hasAffixes(adapted), "adapted heirloom ring carries Apotheosis affixes");
        h.assertTrue(AffixHelper.getAffixes(adapted).size() == 2,
                "adapted heirloom ring carries exactly two accessory affixes, got " + AffixHelper.getAffixes(adapted).size());
        h.assertTrue(AffixHelper.getRarity(adapted).isBound(), "adapted heirloom ring carries an Apotheosis rarity");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void foundCrownCarriesCommonPassiveAffix(GameTestHelper h) {
        Artifact crown = ArtifactGenerator.generate(
                new ArtifactRequest(123L, Optional.of(ArtifactForm.CROWN), 5, "Vael", "Alder", -150, List.of()), ArtifactMaterials.all());
        ArtifactProfile profile = ArtifactProfile.of(crown);

        ItemStack adapted = Artefacts.adaptArtifact(accessory(h, Jewelry.CIRCLET.get()), profile, h.getLevel().getRandom());
        h.assertTrue(AffixHelper.hasAffixes(adapted), "adapted heirloom crown carries its passive affix");
        h.assertTrue(AffixHelper.getAffixes(adapted).size() == 1,
                "adapted heirloom crown carries one passive affix, got " + AffixHelper.getAffixes(adapted).size());
        h.succeed();
    }

    /**
     * A base the accessory affixes can sit on. In the pack the base is {@code exile_legends:heirloom}, which is in
     * {@code #exile_tinkers:accessories}; Legends is not on this run, so one of this mod's own jewels stands in. The
     * tests used a gold nugget and a golden helmet, which are no accessory: the affixes list only the
     * {@code exile_tinkers:accessory} category, and Apotheosis reads an item's affixes through that filter, so on those
     * bases it read none (GameTest first run, 2026-12-14).
     */
    private static ItemStack accessory(GameTestHelper h, Item item) {
        ItemStack base = new ItemStack(item);
        h.assertTrue(!LootCategory.forItem(base).isNone(), "the base is an accessory to Apotheosis: " + base);
        return base;
    }
}
