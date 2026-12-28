package com.cybersicilian.exile_tinkers.artefact;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile.rules.artifact.AccessoryAffix;
import com.cybersicilian.exile.rules.artifact.ArtifactForm;
import com.cybersicilian.exile.rules.artifact.ArtifactProfile;
import com.cybersicilian.exile.rules.artifact.Part;
import com.cybersicilian.exile_core.artefact.Artefacts;
import com.cybersicilian.exile_core.artefact.HeirloomData;
import com.cybersicilian.exile_tinkers.prefab.LegendaryLoot;
import dev.shadowsoffire.apotheosis.affix.Affix;
import dev.shadowsoffire.apotheosis.affix.AffixHelper;
import dev.shadowsoffire.apotheosis.affix.ItemAffixes;
import dev.shadowsoffire.apotheosis.affix.AffixRegistry;
import dev.shadowsoffire.apotheosis.loot.LootRarity;
import dev.shadowsoffire.apotheosis.loot.RarityRegistry;
import dev.shadowsoffire.placebo.reload.DynamicHolder;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import slimeknights.tconstruct.library.materials.IMaterialRegistry;
import slimeknights.tconstruct.library.materials.MaterialRegistry;
import slimeknights.tconstruct.library.materials.definition.IMaterial;
import slimeknights.tconstruct.library.materials.definition.MaterialId;
import slimeknights.tconstruct.library.materials.definition.MaterialVariant;
import slimeknights.tconstruct.library.materials.definition.MaterialVariantId;
import slimeknights.tconstruct.library.materials.stats.MaterialStatsId;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.SlotType;
import slimeknights.tconstruct.library.tools.definition.module.material.ToolMaterialHook;
import slimeknights.tconstruct.library.tools.helper.ToolBuildHandler;
import slimeknights.tconstruct.library.tools.item.IModifiable;
import slimeknights.tconstruct.library.tools.nbt.MaterialNBT;
import slimeknights.tconstruct.library.tools.nbt.ToolStack;

/**
 * Runtime stats adapter for generated realm artifacts (#3287, part of #1425):
 *
 * <ul>
 *   <li>{@link ArtifactForm.Kind#LEGENDARY} ({@code BLADE}, {@code AXE}, {@code HELM}): builds a real Tinkers tool
 *       ({@code tconstruct:sword}, {@code tconstruct:hand_axe}, {@code tconstruct:plate_helmet}) from the rolled part
 *       materials, grades it under the prefab contract ({@link LegendaryLoot#grade}), caps its free upgrade slots to
 *       {@link ArtifactProfile#modifierSlots()} (1, or 2 from Act 6, below a crafted tool's 3), and applies its
 *       {@code exile_tinkers:artifact_<trait>} modifier.</li>
 *   <li>{@link ArtifactForm.Kind#ACCESSORY} ({@code RING}, {@code AMULET}): sets the Apotheosis rarity tier and
 *       applies the two rolled {@code exile_tinkers:accessory/attribute/<id>} affixes.</li>
 *   <li>{@link ArtifactForm.Kind#REGALIA} ({@code CROWN}, {@code CHALICE}, {@code IDOL}, {@code BANNER}, {@code BOOK},
 *       {@code INSTRUMENT}): applies the common-tier passive accessory affix (while {@code exile_legends}'s
 *       {@code RegaliaVerbs} drives its active verb).</li>
 * </ul>
 */
public final class ArtifactAdapter {
    /** Candidate Tinkers material ids per artifact material id, checked in order against {@link MaterialRegistry}. */
    private static final Map<String, List<String>> MATERIAL_MAP = Map.ofEntries(
            Map.entry("oak", List.of("tconstruct:wood#oak", "tconstruct:wood")),
            Map.entry("flint", List.of("tconstruct:flint")),
            Map.entry("stone", List.of("tconstruct:rock", "tconstruct:flint")),
            Map.entry("leather", List.of("tconstruct:leather", "exile_tinkers:rawhide")),
            Map.entry("cordage", List.of("exile_tinkers:cordage", "tconstruct:string", "tconstruct:vine")),
            Map.entry("copper", List.of("tconstruct:copper")),
            Map.entry("bellbronze", List.of("exile_tinkers:bellbronze", "tconstruct:bronze", "tconstruct:copper")),
            Map.entry("cast_iron", List.of("tconstruct:iron")),
            Map.entry("iron", List.of("tconstruct:iron")),
            Map.entry("brass", List.of("exile_tinkers:gale_brass", "tconstruct:copper")),
            Map.entry("starglass", List.of("exile_tinkers:starglass", "tconstruct:amethyst_bronze")),
            Map.entry("lead", List.of("tconstruct:lead", "tconstruct:iron")),
            Map.entry("silver", List.of("tconstruct:silver", "tconstruct:iron")),
            Map.entry("gold", List.of("tconstruct:gold", "tconstruct:rose_gold")),
            Map.entry("rose_gold", List.of("tconstruct:rose_gold", "tconstruct:gold")),
            Map.entry("electrum", List.of("tconstruct:electrum", "tconstruct:gold")),
            Map.entry("shardglass", List.of("exile_tinkers:shardglass", "tconstruct:amethyst_bronze")),
            Map.entry("amethyst", List.of("tconstruct:amethyst_bronze")),
            Map.entry("bronze", List.of("tconstruct:bronze", "tconstruct:copper")),
            Map.entry("steel", List.of("tconstruct:steel", "tconstruct:iron")),
            Map.entry("scorchsteel", List.of("exile_tinkers:scorchsteel", "tconstruct:steel")),
            Map.entry("obsidian", List.of("tconstruct:obsidian", "tconstruct:nahuatl")),
            Map.entry("manasteel", List.of("exile_tinkers:manasteel", "tconstruct:steel")),
            Map.entry("knightmetal", List.of("tconstruct:knightmetal", "tconstruct:steel")),
            Map.entry("cobalt", List.of("tconstruct:cobalt")),
            Map.entry("manyullyn", List.of("tconstruct:manyullyn")),
            Map.entry("terrasteel", List.of("exile_tinkers:terrasteel", "tconstruct:manyullyn")),
            Map.entry("elementium", List.of("exile_tinkers:elementium", "tconstruct:cobalt")),
            Map.entry("gravewax", List.of("tconstruct:necrotic_bone", "tconstruct:bone")),
            Map.entry("dreadvelvet", List.of("tconstruct:leather", "tconstruct:string")),
            Map.entry("starsteel", List.of("exile_tinkers:starsteel", "tconstruct:manyullyn")),
            Map.entry("adamant", List.of("exile_tinkers:adamant", "tconstruct:manyullyn")),
            Map.entry("enderite", List.of("exile_tinkers:enderite", "tconstruct:manyullyn")),
            Map.entry("dragon_bone", List.of("exile_tinkers:dragonbone", "tconstruct:bone")),
            Map.entry("moonhorn", List.of("exile_tinkers:moonhorn", "tconstruct:bone")),
            Map.entry("nullium", List.of("exile_tinkers:hollow_star", "exile_tinkers:enderite", "tconstruct:manyullyn"))
    );

    private static final List<String> FALLBACK_MATERIALS = List.of(
            "tconstruct:iron", "tconstruct:wood", "tconstruct:leather", "tconstruct:string", "tconstruct:copper");

    private ArtifactAdapter() {}

    /** Registers this adapter with {@link Artefacts#artifactAdapter}. */
    public static void register() {
        Artefacts.artifactAdapter(ArtifactAdapter::adapt);
        HeirloomData.registerGear(HeirloomDrops::roll);
    }

    /** Turns {@code base} into the real runtime stack described by {@code profile}. */
    public static ItemStack adapt(ItemStack base, ArtifactProfile profile, RandomSource random) {
        if (profile == null) return base;
        RandomSource rng = random != null ? random : RandomSource.create();
        return switch (profile.kind()) {
            case LEGENDARY -> buildLegendary(base, profile, rng);
            case ACCESSORY -> applyAccessoryAffixes(base, profile, rng, false);
            case REGALIA -> applyAccessoryAffixes(base, profile, rng, true);
        };
    }

    // ---- Legendary (Tinkers tool/armour) -----------------------------------------------------------------------

    private static ItemStack buildLegendary(ItemStack base, ArtifactProfile profile, RandomSource random) {
        ItemStack built = buildGear(legendaryItemId(profile.form()), profile, random);
        return built.isEmpty() ? base : built;
    }

    /** The native definition supplies the slot count, including fixed gear with no material slots. */
    static ItemStack buildGear(ResourceLocation itemId, ArtifactProfile profile, RandomSource random) {
        Item item = BuiltInRegistries.ITEM.get(itemId);
        if (!(item instanceof IModifiable modifiable) || !modifiable.getToolDefinition().isDataLoaded())
            return ItemStack.EMPTY;
        List<MaterialStatsId> requiredStats = ToolMaterialHook.stats(modifiable.getToolDefinition());
        IMaterialRegistry registry = MaterialRegistry.getInstance();
        List<MaterialVariant> materials = new ArrayList<>(requiredStats.size());
        for (int i = 0; i < requiredStats.size(); i++) {
            String matId = i < profile.parts().size()
                    ? profile.parts().get(i).materialId()
                    : profile.mainMaterialId();
            Part part = i < profile.parts().size() ? profile.parts().get(i).part() : profile.form().mainPart();
            var material = resolveMaterial(registry, matId, part, requiredStats.get(i));
            if (material.isEmpty()) return ItemStack.EMPTY;
            materials.add(material.get());
        }

        ItemStack built = ToolBuildHandler.buildItemFromMaterials(modifiable, new MaterialNBT(materials));
        if (built.isEmpty() || !ToolStack.isInitialized(built)) return ItemStack.EMPTY;

        // Prefab contract (gear call 10): grade as a found legendary.
        built = LegendaryLoot.grade(built, random);

        ToolStack tool = ToolStack.from(built);
        // Apply the generated artifact trait modifier (falling back to the form's verb id).
        ModifierId trait = ArtifactTraitModifiers.modifierId(profile.traitId());
        if (trait == null || !ArtifactTraitModifiers.knownTraitIds().contains(profile.traitId())) {
            trait = ArtifactTraitModifiers.modifierId("artifact_" + profile.form().verb.id());
        }
        if (trait != null && tool.getModifierLevel(trait) <= 0) {
            tool.addModifier(trait, 1);
        }

        // Enforce prefab contract modifierSlots (1 below Act 6, 2 from Act 6; below a crafted tool's 3).
        tool.rebuildStats();
        int desired = Math.max(1, profile.modifierSlots());
        int current = tool.getFreeSlots(SlotType.UPGRADE);
        if (current != desired) {
            tool.getPersistentData().addSlots(SlotType.UPGRADE, desired - current);
            tool.rebuildStats();
        }
        tool.updateStack(built);
        return built;
    }

    static ResourceLocation legendaryItemId(ArtifactForm form) {
        return switch (form) {
            case AXE -> ResourceLocation.fromNamespaceAndPath("tconstruct", "hand_axe");
            case HELM -> ResourceLocation.fromNamespaceAndPath("tconstruct", "plate_helmet");
            default -> ResourceLocation.fromNamespaceAndPath("tconstruct", "sword");
        };
    }

    private static java.util.Optional<MaterialVariant> resolveMaterial(IMaterialRegistry registry, String artifactMatId, Part part,
                                                   MaterialStatsId statId) {
        List<String> candidates = new ArrayList<>();
        List<String> mapped = MATERIAL_MAP.get(artifactMatId);
        if (mapped != null) candidates.addAll(mapped);
        candidates.add("exile_tinkers:" + artifactMatId);
        candidates.add("tconstruct:" + artifactMatId);
        if (part == Part.HANDLE || part == Part.FRAME) candidates.add("tconstruct:wood");
        if (part == Part.BINDING || part == Part.CLOTH) {
            candidates.add("exile_tinkers:cordage");
            candidates.add("tconstruct:string");
            candidates.add("tconstruct:leather");
        }
        candidates.addAll(FALLBACK_MATERIALS);

        for (String raw : candidates) {
            MaterialVariantId variantId = MaterialVariantId.tryParse(raw);
            if (variantId == null) continue;
            MaterialId matId = variantId.getId();
            if (registry.getMaterialStats(matId, statId).isPresent()) {
                return java.util.Optional.of(MaterialVariant.of(variantId));
            }
        }
        // A bowstring, crystal, maille or modded slot may accept none of the usual materials.
        // Prefer the earliest compatible material, with a stable tie-break for identical seeds.
        return registry.getAllMaterials().stream()
                .filter(m -> !m.equals(IMaterial.UNKNOWN) && registry.getMaterialStats(m.getIdentifier(), statId).isPresent())
                .min(java.util.Comparator.comparing(IMaterial::isHidden).thenComparingInt(IMaterial::getTier)
                        .thenComparing(m -> m.getIdentifier().toString()))
                .map(MaterialVariant::of);
    }

    // ---- Accessory & Regalia passive Apotheosis affixes --------------------------------------------------------

    private static ItemStack applyAccessoryAffixes(ItemStack base, ArtifactProfile profile, RandomSource random,
                                                   boolean regaliaPassive) {
        ItemStack stack = base;
        if (stack.isEmpty()) {
            Item heirloom = BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("exile_legends", "heirloom"));
            if (heirloom == null) return base;
            stack = new ItemStack(heirloom);
        }
        if (profile.affixes().isEmpty()) return stack;

        Scaling.Rarity targetRarity = regaliaPassive
                ? Scaling.Rarity.COMMON
                : AccessoryAffix.tier(profile.rarity());
        LootRarity rarity = resolveRarity(targetRarity);
        if (rarity != null) {
            AffixHelper.setRarity(stack, rarity);
        }

        Map<DynamicHolder<Affix>, Float> levels = new LinkedHashMap<>();
        for (ArtifactProfile.AffixSpec spec : profile.affixes()) {
            ResourceLocation affixId = ResourceLocation.tryParse(spec.affix().affixId());
            if (affixId == null) continue;
            DynamicHolder<Affix> holder = resolveAffixHolder(affixId);
            if (holder != null) {
                float level = regaliaPassive ? 0.25f : (0.5f + random.nextFloat() * 0.5f);
                levels.put(holder, level);
            }
        }
        if (!levels.isEmpty()) {
            writeAffixes(stack, levels);
        }
        return stack;
    }

    private static LootRarity resolveRarity(Scaling.Rarity tier) {
        String name = switch (AccessoryAffix.tier(tier)) {
            case COMMON -> "common";
            case UNCOMMON -> "uncommon";
            case RARE -> "rare";
            case EPIC -> "epic";
            case MYTHIC, ANCIENT -> "mythic";
        };
        LootRarity found = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", name));
        if (found == null) {
            found = RarityRegistry.INSTANCE.getValue(ResourceLocation.fromNamespaceAndPath("apotheosis", "common"));
        }
        return found;
    }

    private static DynamicHolder<Affix> resolveAffixHolder(ResourceLocation id) {
        return AffixRegistry.INSTANCE.getValue(id) == null ? null : AffixRegistry.INSTANCE.holder(id);
    }

    private static void writeAffixes(ItemStack stack, Map<DynamicHolder<Affix>, Float> levels) {
        ItemAffixes.Builder builder = ItemAffixes.EMPTY.toBuilder();
        levels.forEach(builder::put);
        AffixHelper.setAffixes(stack, builder.build());
    }
}
