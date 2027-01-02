package com.cybersicilian.exile_core.mixin.compat;

import java.util.List;
import java.util.Set;
import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.Handle;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InsnNode;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.JumpInsnNode;
import org.objectweb.asm.tree.LabelNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;
import org.objectweb.asm.tree.VarInsnNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/**
 * Applies a compat mixin only when its mod is installed: the package under {@code mixin.compat} names the mod
 * ({@code pack} is Sophisticated Backpacks, {@code firstaid} First Aid New, {@code ae2} Applied
 * Energistics 2, {@code extendedae} ExtendedAE, {@code computercraft} CC: Tweaked, {@code goety} Goety, {@code jumpoverfences} Jump Over Fences,
 * {@code vitae} Neo Vitae, {@code botania} Botania, {@code celestech} CelesTech,
 * {@code weathering} Immersive Weathering, {@code moonlight} Moonlight (block sets: Every Compat, IW), {@code paraglider} Paragliders, {@code ars} Ars Nouveau,
 * {@code cif} Create: Integrated Farming, {@code create} Create, {@code irons} Iron's Spells 'n Spellbooks, {@code oritech} Oritech,
 * {@code sodium} Sodium, {@code flywheel} Flywheel: paint's draw paths, #1554; {@code iris} Iris: the globe's sky in
 * shader packs, docs/sky.md; {@code perception} Perception and {@code monsterexpansion} Monster Expansion: Bravery; {@code quark} Quark: its Extract keeps out of locked rows; {@code sereneseasons} Serene Seasons and {@code dynamictrees} Dynamic
 * Trees' reading of it: local seasons, #1786; {@code jei} JEI: its start held off the join, #3009; {@code chiselsandbits}
 * Chisels & Bits: canonical reflection signatures, #3076; {@code accessories} Accessories: dyed model-drawn pieces, #3181; {@code draconicevolution} Draconic Evolution and {@code avaritia} Re:Avaritia: their machines by hand, design-calls-endgame-1211.md § 5; {@code punchy} Punchy!: its reload parses only mapped models, #3079;
 * {@code ambientsounds}, {@code entityculling} and CelesTech sky rendering: reuse frame-loop data, #3709;
 * {@code fancymenu} defers the Compact resource picker index. {@code ferritecore} avoids empty copy buffers.
 * {@code species} avoids formatting unrelated model keys during reload (#3709).
 * {@code geckolib} GeckoLib: share immutable linear animation keys in both profiles, #3709;
 * {@code carryon} Carry On: reuse registry key names across wildcard rules in both profiles, #3709; {@code werewolves} Werewolves: its forms on each species, #3059; {@code supplementaries} Supplementaries: flags in the wind). Without this, a missing target class is a
 * load error. {@link #postApply} feeds {@link com.cybersicilian.exile_core.compat.MixinAudit}, which reports the
 * {@code require = 0} injectors that found nothing.
 */
public final class CompatMixinPlugin implements IMixinConfigPlugin {
    private static final String ASTIKOR = "com.cybersicilian.exile_core.mixin.compat.astikor.";
    private static final String PACK = "com.cybersicilian.exile_core.mixin.compat.pack.";
    private static final String FIRST_AID = "com.cybersicilian.exile_core.mixin.compat.firstaid.";
    private static final String ME_REQUESTER = "com.cybersicilian.exile_core.mixin.compat.merequester.";
    private static final String AE2 = "com.cybersicilian.exile_core.mixin.compat.ae2.";
    private static final String EXTENDEDAE = "com.cybersicilian.exile_core.mixin.compat.extendedae.";
    private static final String COMPUTERCRAFT = "com.cybersicilian.exile_core.mixin.compat.computercraft.";
    private static final String GOETY = "com.cybersicilian.exile_core.mixin.compat.goety.";
    private static final String JUMP_OVER_FENCES = "com.cybersicilian.exile_core.mixin.compat.jumpoverfences.";
    private static final String VITAE = "com.cybersicilian.exile_core.mixin.compat.vitae.";
    private static final String BOTANIA = "com.cybersicilian.exile_core.mixin.compat.botania.";
    private static final String WEATHERING = "com.cybersicilian.exile_core.mixin.compat.weathering.";
    private static final String EVERY_COMPAT = "com.cybersicilian.exile_core.mixin.compat.everycomp.";
    private static final String MOONLIGHT = "com.cybersicilian.exile_core.mixin.compat.moonlight.";
    private static final String CELESTECH = "com.cybersicilian.exile_core.mixin.compat.celestech.";
    private static final String ARS = "com.cybersicilian.exile_core.mixin.compat.ars.";
    private static final String PARAGLIDER = "com.cybersicilian.exile_core.mixin.compat.paraglider.";
    private static final String INCUBATION = "com.cybersicilian.exile_core.mixin.compat.incubation.";
    private static final String FARM_CHARM = "com.cybersicilian.exile_core.mixin.compat.farm_and_charm.";
    private static final String BURNT = "com.cybersicilian.exile_core.mixin.compat.burnt.";
    private static final String TANKS = "com.cybersicilian.exile_core.mixin.compat.betterfishtanks.";
    private static final String BREWERY = "com.cybersicilian.exile_core.mixin.compat.brewery.";
    private static final String CIF = "com.cybersicilian.exile_core.mixin.compat.cif.";
    private static final String CREATE = "com.cybersicilian.exile_core.mixin.compat.create.";
    private static final String IRONS = "com.cybersicilian.exile_core.mixin.compat.irons.";
    private static final String MENU_SCREENS = "com.cybersicilian.exile_core.mixin.compat.registry.MenuScreensMixin";
    private static final String REGISTRY_SUPPLIERS = "com.cybersicilian.exile_core.mixin.compat.registry.RegistrySuppliersMixin";
    private static final String BLOCK_SUPPLIERS = "com.cybersicilian.exile_core.mixin.compat.registry.BlockSuppliersMixin";
    private static final String ENTITY_SUPPLIERS = "com.cybersicilian.exile_core.mixin.compat.registry.EntitySuppliersMixin";
    private static final String PIECE_SUPPLIERS = "com.cybersicilian.exile_core.mixin.compat.registry.PieceSuppliersMixin";
    private static final String SCENE_SUPPLIERS = "com.cybersicilian.exile_core.mixin.compat.registry.SceneSuppliersMixin";
    private static final String ORITECH = "com.cybersicilian.exile_core.mixin.compat.oritech.";
    private static final String SODIUM = "com.cybersicilian.exile_core.mixin.compat.sodium.";
    private static final String FLYWHEEL = "com.cybersicilian.exile_core.mixin.compat.flywheel.";
    private static final String IRIS = "com.cybersicilian.exile_core.mixin.compat.iris.";
    private static final String PERCEPTION = "com.cybersicilian.exile_core.mixin.compat.perception.";
    private static final String MONSTER_EXPANSION = "com.cybersicilian.exile_core.mixin.compat.monsterexpansion.";
    private static final String QUARK = "com.cybersicilian.exile_core.mixin.compat.quark.";
    private static final String APOTHIC = "com.cybersicilian.exile_core.mixin.compat.apothic.";
    private static final String APOTHEOSIS = "com.cybersicilian.exile_core.mixin.compat.apotheosis.";
    private static final String IE = "com.cybersicilian.exile_core.mixin.compat.ie.";
    private static final String TFMG = "com.cybersicilian.exile_core.mixin.compat.tfmg.";

    private static final String SERENE_SEASONS = "com.cybersicilian.exile_core.mixin.compat.sereneseasons.";
    private static final String DYNAMIC_TREES = "com.cybersicilian.exile_core.mixin.compat.dynamictrees.";
    private static final String DT_TERRALITH = "com.cybersicilian.exile_core.mixin.compat.dtterralith.";
    private static final String DIESEL_GENERATORS = "com.cybersicilian.exile_core.mixin.compat.dieselgenerators.";
    private static final String OFFROAD = "com.cybersicilian.exile_core.mixin.compat.offroad.";
    private static final String EFFORTLESS = "com.cybersicilian.exile_core.mixin.compat.effortless.";
    private static final String JEI = "com.cybersicilian.exile_core.mixin.compat.jei.";
    private static final String CHISELS_AND_BITS = "com.cybersicilian.exile_core.mixin.compat.chiselsandbits.";
    private static final String ACCESSORIES = "com.cybersicilian.exile_core.mixin.compat.accessories.";
    private static final String DRACONIC = "com.cybersicilian.exile_core.mixin.compat.draconicevolution.";
    private static final String AVARITIA = "com.cybersicilian.exile_core.mixin.compat.avaritia.";
    private static final String CARRY_ON = "com.cybersicilian.exile_core.mixin.compat.carryon.";
    private static final String FANCYMENU = "com.cybersicilian.exile_core.mixin.compat.fancymenu.";
    private static final String FERRITECORE = "com.cybersicilian.exile_core.mixin.compat.ferritecore.";
    private static final String SPECIES = "com.cybersicilian.exile_core.mixin.compat.species.";
    private static final String GECKOLIB = "com.cybersicilian.exile_core.mixin.compat.geckolib.";
    private static final String PUNCHY = "com.cybersicilian.exile_core.mixin.compat.punchy.";
    private static final String SUPPLEMENTARIES = "com.cybersicilian.exile_core.mixin.compat.supplementaries.";
    private static final String WEREWOLVES = "com.cybersicilian.exile_core.mixin.compat.werewolves.";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.harvest.ReplantMixin"))
            return loaded("rightclickharvest", "4.7.2+1.21.1");
        if (mixinClassName.equals(JEI + "EnchantmentExamplesMixin")) return loaded("uei", "1.6.0") && loaded("jei");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.focus.AmbienceMixin"))
            return loaded("ambientsounds", "6.3.11");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.focus.WeatherMixin"))
            return loaded("particlerain", "4.0.4");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.focus.OrbTrailMixin"))
            return loaded("perception", "0.2.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.inventory.RefillSlotMixin"))
            return loaded("stackrefill", "6.2");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.inventory.MouseSlotMixin"))
            return loaded("mousetweaks", "2.26.1");
        if (LIGHT_SECTIONS.equals(mixinClassName))
            return frameOption("lightSections") && loaded("sable", "2.0.6") && loaded("flywheel", "1.0.6");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.doubledoors."))
            return loaded("doubledoors");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.sable.SharedPhysicsMixin"))
            return optimize("sableProperties", true) && loaded("sable", "2.0.6");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.voltaic.VoltaicTurnsMixin"))
            return optimize("voltaicTurns", true) && loaded("voltaic", "1.2.2");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.WallShapesMixin"))
            return optimize("wallShapes", false) && loaded("neoforge", "21.1.267")
                    && loaded("modernfix", "5.28.0+mc1.21.1") && loaded("the_sift", "2.0.6")
                    && loaded("ferritecore", "7.0.3") && loaded("lithium", "0.15.4+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.AxisMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.GridJoinMixin"))
            return optimize("voxelJoins", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.macaw.ChairRotationsMixin"))
            return optimize("chairRotations", false) && loaded("mcwfurnitures", "3.4.1")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.create_submarine.HullConfigMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.create_submarine.HullSyncMixin"))
            return optimize("hullSettings", true) && loaded("create_submarine", "3.4.8");
        if (mixinClassName.equals(MOONLIGHT + "SwapInputMixin"))
            return optimize("ingredientChecks", true) && loaded("moonlight", "1.21.1-3.8.5")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.IngredientCheckMixin"))
            return optimize("ingredientChecks", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.LocalDistanceMixin"))
            return compactOption("distance") && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.veil.VeilBufferAccess")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.veil.VeilDepthMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.veil.VeilLightsMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.veil.VeilOwnershipMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.veil.VeilBuffersMixin"))
            return optimize("veilBuffers", true) && loaded("veil", "4.3.2")
                    && loaded("sable", "2.0.6") && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TemplateMapMixin"))
            return optimize("templatePositions", true) && loaded("neoforge", "21.1.267")
                    && loaded("lithium", "0.15.4+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TemplateInputMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TemplatePositionMixin"))
            return optimize("templatePositions", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.RecipeTextMixin"))
            return optimize("recipeText", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TagBindingsMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TagSnapshotMixin"))
            return optimize("tagSets", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateIdMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateRegistryMixin"))
            return optimize("stateIds", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.BiomeColorAccess")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.BiomeColorMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.BiomeRgbMixin"))
            return frameOption("biomeColors") && loaded("alexscaves", "1.1.3");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.CavePostChainMixin"))
            return loaded("alexscaves", "1.1.3") && (optimize("caveEffects", false)
                    || optimize("caveSwap", true) && loaded("neoforge", "21.1.267"));
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.seamless.ScreenshotMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.seamless.LeaveImageMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.seamless.BlurInputMixin"))
            return optimize("caveSwap", true) && loaded("seamless_loading_screen", "2.2.1+1.21")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.watut.CaptureTargetMixin"))
            return optimize("caveSwap", true) && loaded("watut", "1.21.0-1.2.7") && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.lodestone.SceneDepthMixin"))
            return optimize("caveSwap", true) && loaded("lodestone", "1.8.2") && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.CaveSwapMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.ScreenEffectsMixin"))
            return optimize("caveSwap", true) && loaded("alexscaves", "1.1.3") && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.alexscaves.CaveTargetMixin"))
            return loaded("alexscaves", "1.1.3") && (optimize("caveEffects", false)
                    || sharedTrial("warmCaves") && optimize("caveSwap", true)
                    && loaded("neoforge", "21.1.267"));
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.ambientsounds.AirPocketScannerMixin"))
            return frameOption("airScan") && loaded("ambientsounds", "6.3.11");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.entityculling.CullingRulesMixin"))
            return frameOption("culling") && loaded("entityculling", "1.12.2");
        if (mixinClassName.equals(CELESTECH + "SkySpriteKeysMixin"))
            return frameOption("skyKeys") && loaded("celestech", "0.601.2");
        if (mixinClassName.startsWith(ASTIKOR)) return loaded("astikorcartsredux");
        if (mixinClassName.startsWith(PACK)) return loaded("sophisticatedbackpacks");
        if (mixinClassName.startsWith(FIRST_AID)) return loaded("firstaid");
        if (mixinClassName.startsWith(ME_REQUESTER)) return loaded("merequester") && loaded("ae2");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.jade.")) return loaded("jade");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.advanced."))
            return loaded("light_bulb_addon_create_crafts_and__addions");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.voltaic.VoltaicUnitsMixin"))
            return loaded("voltaic");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.propulsion."))
            return loaded("createpropulsion") && loaded("create");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.brandonscore."))
            return loaded("brandonscore");
        if (mixinClassName.startsWith(AE2)) return loaded("ae2");
        if (mixinClassName.startsWith(EXTENDEDAE)) return loaded("extendedae") && loaded("ae2");
        if (mixinClassName.startsWith(COMPUTERCRAFT)) return loaded("computercraft");
        if (mixinClassName.startsWith(GOETY)) return loaded("goety");
        if (mixinClassName.startsWith(JUMP_OVER_FENCES)) return loaded("jumpoverfences");
        if (mixinClassName.startsWith(VITAE)) return loaded("neovitae", "1.1.54");
        if (mixinClassName.startsWith(BOTANIA)) return loaded("botania");
        if (mixinClassName.startsWith(WEATHERING)) return loaded("immersive_weathering");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.tconstruct.MaterialModelsMixin"))
            return optimize("materialModels", false) && loaded("tconstruct", "1.21.1-3.12.1-v1.33-dev");
        if (mixinClassName.equals(EVERY_COMPAT + "RegistrationRulesMixin")
                || mixinClassName.equals(EVERY_COMPAT + "PendingRulesMixin"))
            return optimize("entryRules", true) && loaded("everycomp", "1.21-2.11.62");
        if (mixinClassName.equals(MOONLIGHT + "GeneratedFoldersMixin"))
            return optimize("generatedFolders", true) && loaded("moonlight", "1.21.1-3.8.5");
        if (mixinClassName.startsWith(MOONLIGHT)) return loaded("moonlight");
        if (mixinClassName.equals(CELESTECH + "CompactMeshMixin")
                || mixinClassName.equals(CELESTECH + "MachineUploadMixin"))
            return packColdAssets("meshes") && loaded("celestech", "0.601.2");
        if (mixinClassName.equals(CELESTECH + "CompactVertexMixin"))
            return optimize("vertex", true) && loaded("celestech", "0.601.2");
        if (mixinClassName.startsWith(CELESTECH)) return loaded("celestech");
        if (mixinClassName.equals(ARS + "BurnerInputMixin"))
            return loaded("ars_nouveau") && loaded("createarscompact", "1.20.6");
        if (mixinClassName.startsWith(ARS)) return loaded("ars_nouveau");
        if (mixinClassName.startsWith(PARAGLIDER)) return loaded("paraglider");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.hybrid_birds."))
            return loaded("hybrid_birds", "1.3.4");
        if (mixinClassName.startsWith(INCUBATION)) return loaded("incubation", "5.0.2");
        if (mixinClassName.startsWith(FARM_CHARM)) return loaded("farm_and_charm", "1.1.30");
        if (mixinClassName.startsWith(BURNT)) return loaded("burnt", "1.10.5.4");
        if (mixinClassName.startsWith(TANKS)) return loaded("betterfishtanks", "1.4.2");
        if (mixinClassName.startsWith(BREWERY)) return loaded("brewery") && loaded("brewinandchewin");
        if (mixinClassName.startsWith(CIF)) return loaded("create_integrated_farming");
        if (mixinClassName.equals(CREATE + "HorseCrankMixin"))
            return loaded("createhorsepower", "1.21.1-1.1.0") && loaded("create");
        if (mixinClassName.startsWith(CREATE)) return loaded("create");
        if (mixinClassName.startsWith(IRONS)) return loaded("irons_spellbooks");
        if (MENU_SCREENS.equals(mixinClassName))
            return sharedTrial("menuScreens") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.DeferredScreens.NeoForge.supported(targetClassName, CompatMixinPlugin::loaded);
        if (REGISTRY_SUPPLIERS.equals(mixinClassName))
            return sharedTrial("registrySuppliers") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.RegistrySuppliers.supported(targetClassName, CompatMixinPlugin::loaded);
        if (BLOCK_SUPPLIERS.equals(mixinClassName))
            return sharedTrial("blockSuppliers") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.RegistrySuppliers.BlockEntities.supported(targetClassName, CompatMixinPlugin::loaded);
        if (ENTITY_SUPPLIERS.equals(mixinClassName))
            return sharedTrial("entitySuppliers") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.RegistrySuppliers.Entities.supported(targetClassName, CompatMixinPlugin::loaded);
        if (PIECE_SUPPLIERS.equals(mixinClassName))
            return sharedTrial("pieceSuppliers") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.RegistrySuppliers.Pieces.supported(targetClassName, CompatMixinPlugin::loaded);
        if (SCENE_SUPPLIERS.equals(mixinClassName))
            return sharedTrial("sceneSuppliers") && loaded("neoforge", "21.1.267")
                    && com.cybersicilian.exile_core.compat.RegistrySuppliers.Scenes.supported(targetClassName, CompatMixinPlugin::loaded);
        if (mixinClassName.equals(ORITECH + "MirrorBeamMixin"))
            return loaded("oritech", "1.2.15");
        if (mixinClassName.equals(ORITECH + "DirectBeamMixin")
                || mixinClassName.equals(ORITECH + "OritechWireWorkMixin")
                || mixinClassName.equals(ORITECH + "OritechChillerMixin"))
            return loaded("oritech", "1.2.14");
        if (mixinClassName.equals(ORITECH + "DeferredScreensMixin"))
            return sharedTrial("deferredScreens")
                    && loaded("oritech", "1.2.14");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateCodecsMixin"))
            return sharedTrial("stateCodecs")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateSlotsMixin"))
            return sharedTrial("stateSlots") && loaded("neoforge", "21.1.267")
                    && loaded("modernfix", "5.28.0+mc1.21.1") && loaded("framedblocks", "10.6.3")
                    && loaded("moreculling", "1.0.11");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateTraitsMixin"))
            return (sharedTrial("stateTraits") || reactionsOnly() || lightingTrial())
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.ElementFacesMixin"))
            return sharedTrial("elementFaces") && loaded("neoforge", "21.1.267")
                    && loaded("everycomp", "1.21-2.11.62")
                    && loaded("handcrafted", "4.0.3") && loaded("the_sift", "2.0.6")
                    && loaded("ferritecore", "7.0.3") && loaded("moreculling", "1.0.11")
                    && loaded("sodium", "0.8.13+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.FaceOrderMixin"))
            return sharedTrial("faceOrder")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.SelectorCapacityMixin"))
            return sharedTrial("smallSelectors")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.startsWith(ORITECH)) return loaded("oritech");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StandaloneBc7Mixin"))
            return Boolean.getBoolean("exilecraft.compact") && Boolean.getBoolean("exilecraft.experiment.bc7")
                    && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals(SODIUM + "StripTickerMixin"))
            return Boolean.getBoolean("exilecraft.compact") && Boolean.getBoolean("exilecraft.experiment.ichor")
                    && loaded("sodium", "0.8.13+mc1.21.1") && loaded("the_sift", "2.0.6");
        if (mixinClassName.equals(FERRITECORE + "MultipartIndexMixin")
                || mixinClassName.equals(FERRITECORE + "MultipartReloadMixin"))
            return sharedTrial("multipartIndex") && loaded("ferritecore", "7.0.3")
                    && loaded("modernfix", "5.28.0+mc1.21.1");
        if (FACE_BYTES.equals(mixinClassName))
            return sharedTrial("faceBytes") && loaded("neoforge", "21.1.267")
                    && loaded("sodium", "0.8.13+mc1.21.1") && loaded("moreculling", "1.0.11")
                    && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(FERRITECORE + "QuadFacesMixin"))
            return sharedTrial("quadFaces") && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(FERRITECORE + "StateViewsMixin")
                || mixinClassName.equals(FERRITECORE + "ViewFactoryMixin"))
            return sharedTrial("stateViews") && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(FERRITECORE + "StateDefinitionMixin")
                || mixinClassName.equals(FERRITECORE + "StateMatrixMixin"))
            return sharedTrial("stateMatrix")
                    && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(SODIUM + "UploadPacingMixin"))
            return compactOption("framePacing") && loaded("sodium", "0.8.13+mc1.21.1");
        if (mixinClassName.equals(SODIUM + "AtlasBiasMixin"))
            return optimize("atlasRows", false) && !Boolean.getBoolean("exilecraft.fullAtlas")
                    && loaded("sodium", "0.8.13+mc1.21.1");
        if (mixinClassName.equals(SODIUM + "RegionBudgetMixin"))
            return optimize("terrainStart", false) && loaded("sodium", "0.8.13+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.SizeAudioMixin"))
            return optimize("soundSizes", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.AudioCacheMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.AudioBufferMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.AudioTeardownMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.AudioExitMixin"))
            return optimize("soundCache", true) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StreamLongSoundsMixin"))
            return optimize("streamLongSounds", false) && loaded("neoforge", "21.1.267");
        if (mixinClassName.equals(SODIUM + "SpareArenaAccess") || mixinClassName.equals(SODIUM + "SpareArenaMixin"))
            return compactOption("spareBuffers") && loaded("sodium", "0.8.13+mc1.21.1");
        if (mixinClassName.equals(SODIUM + "SurveyOverlayMixin"))
            return loaded("sodium_extra", "0.9.5+mc1.21.1");
        if (mixinClassName.startsWith(SODIUM)) return loaded("sodium");
        if (mixinClassName.startsWith(FLYWHEEL)) return loaded("flywheel");
        if (mixinClassName.equals(SPECIES + "CompactModelPrefixMixin"))
            return optimize("modelPrefix", true) && loaded("species", "4.1");
        if (mixinClassName.equals(FANCYMENU + "ScopeProbeMixin"))
            return frameOption("scopeProbe") && loaded("fancymenu", "3.11.0");
        if (mixinClassName.equals(SERENE_SEASONS + "DimensionNameMixin"))
            return frameOption("dimensionName") && loaded("sereneseasons", "10.1.0.9");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.fairylights.FastenerScanMixin"))
            return frameOption("fastenerScan") && loaded("fairylights", "8.0.16");
        if (mixinClassName.equals(FANCYMENU + "CompactPickerMixin"))
            return packColdAssets("locations") && loaded("fancymenu", "3.11.0");
        if (mixinClassName.equals(FERRITECORE + "PropertyLayoutMixin"))
            return optimize("propertyLayouts", true) && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(FERRITECORE + "ShapeCacheMixin")
                || mixinClassName.equals(FERRITECORE + "ShapeRowMixin"))
            return optimize("shapeCaches", true) && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.owo.DerivedComponentsMixin"))
            return optimize("emptyPatch", true) && loaded("owo", "0.12.15.6-beta.1+1.21");
        if (mixinClassName.equals(FERRITECORE + "CompactEmptyPatchMixin"))
            return optimize("emptyPatch", true) && loaded("ferritecore", "7.0.3");
        if (mixinClassName.equals(IRIS + "CompactSkyMixin"))
            return compactOption("sky") && loaded("iris", "1.8.14-beta.1+mc1.21.1");
        if (mixinClassName.startsWith(IRIS)) return loaded("iris");
        if (mixinClassName.startsWith(PERCEPTION)) return loaded("perception");
        if (mixinClassName.startsWith(MONSTER_EXPANSION)) return loaded("monsterexpansion");
        if (mixinClassName.equals(QUARK + "CompactTooltipMixin"))
            return optimize("tooltips", true) && loaded("quark", "4.1-489");
        if (mixinClassName.startsWith(QUARK)) return loaded("quark");
        if (mixinClassName.startsWith(APOTHIC)) return loaded("apothic_enchanting");
        if (mixinClassName.startsWith(APOTHEOSIS)) return loaded("apotheosis");
        if (mixinClassName.startsWith(IE)) return loaded("immersiveengineering");
        if (mixinClassName.startsWith(TFMG)) return loaded("tfmg");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.advanced.DuskLampMixin"))
            return loaded("light_bulb_addon_create_crafts_and__addions");
        if (mixinClassName.startsWith(SERENE_SEASONS)) return loaded("sereneseasons");
        if (mixinClassName.startsWith(DYNAMIC_TREES)) {   // the season provider needs Serene Seasons too; rooty soil (#2501) only DT
            return loaded("dynamictrees") && (mixinClassName.endsWith(".RootySoilNutrientsMixin") || loaded("sereneseasons"));
        }
        if (mixinClassName.startsWith(DT_TERRALITH)) return loaded("dtterralith");
        if (mixinClassName.startsWith(DIESEL_GENERATORS)) return loaded("createdieselgenerators");
        if (mixinClassName.startsWith(OFFROAD)) return loaded("offroad");
        if (mixinClassName.startsWith(EFFORTLESS)) return loaded("effortlessbuilding");
        if (mixinClassName.equals(JEI + "IngredientRowsMixin") || mixinClassName.equals(JEI + "RecipeGroupsMixin")
                || mixinClassName.equals(JEI + "RecipeListsMixin"))
            return optimize("recipeRows", true) && loaded("jei", "19.76.1.484");
        if (mixinClassName.startsWith(JEI + "farmersdelight.")) return loaded("jei") && loaded("farmersdelight");
        if (mixinClassName.startsWith(JEI)) return loaded("jei");
        if (mixinClassName.startsWith(CHISELS_AND_BITS + "samples."))
            return optimize("chiselSamples", false) && loaded("chiselsandbits", "21.1.40")
                    && loaded("scena", "21.1.27") && loaded("neoforge", "21.1.267");
        if (mixinClassName.startsWith(CHISELS_AND_BITS)) return loaded("chiselsandbits");
        if (mixinClassName.equals(ACCESSORIES + "SlotNameMixin"))
            return frameOption("slotNames") && loaded("accessories", "1.1.0-beta.54+1.21.1");
        if (SLOT_ORDER.equals(mixinClassName))
            return frameOption("slotOrder") && loaded("accessories_compat_layer", "0.1.13");
        if (mixinClassName.startsWith(ACCESSORIES)) return loaded("accessories");
        if (mixinClassName.equals(DRACONIC + "client.CrystalPonderMixin")) return loaded("draconicevolution") && loaded("ponder");
        if (mixinClassName.startsWith(DRACONIC)) return loaded("draconicevolution");
        if (mixinClassName.startsWith(AVARITIA)) return loaded("avaritia");
        // Decide before linking client classes. Recheck the pinned bakes and their consumers on upgrades.
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.decocraft.FurnitureIdentityMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.decocraft.FurnitureBakeMixin"))
            return optimize("decocraft", true) && optimize("furnitureTransforms", true) && loaded("decocraft", "3.0.11");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.decocraft.CompactTextureSourceMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.decocraft.CompactFurnitureMixin"))
            return optimize("decocraft", true) && loaded("decocraft", "3.0.11");
        if (mixinClassName.equals(GECKOLIB + "IndexedPlaybackMixin"))
            return optimize("animationKeys", true) && loaded("geckolib", "4.9.5");
        if (mixinClassName.equals(GECKOLIB + "StreamGeometryMixin"))
            return optimize("streamGeometry", true) && !Boolean.getBoolean("exilecraft.fullGeometryStrings")
                    && loaded("geckolib", "4.9.5");
        if (mixinClassName.startsWith(GECKOLIB)) return loaded("geckolib", "4.9.5");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.modernfix.BakeVariantsMixin"))
            return sharedTrial("bakeVariants") && loaded("modernfix", "5.28.0+mc1.21.1");
        if (mixinClassName.equals(BAKE_KEYS))
            return sharedTrial("bakeKeys") && loaded("modernfix", "5.28.0+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.modernfix.ModelIndexMixin")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.modernfix.ResourceAccess"))
            return optimize("modelPaths", true) && loaded("modernfix", "5.28.0+mc1.21.1");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.superbwarfare.AttachmentNameMixin"))
            return frameOption("attachmentNames") && loaded("superbwarfare", "0.8.9.2");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.superbwarfare.ClientLanguageAccess")
                || mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.superbwarfare.FallbackTextMixin"))
            return optimize("fallbackText", true) && loaded("superbwarfare", "0.8.9.2");
        if (mixinClassName.equals(CARRY_ON + "CompactRegistryNamesMixin"))
            return optimize("registryNames", true) && loaded("carryon", "2.2.6");
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.skinlayers.PaintedSkinMixin"))
            return loaded("skinlayers3d", "1.11.4");
        if (mixinClassName.equals(PUNCHY + "CompactTuningMixin"))
            return optimize("punchy", true) && loaded("punchy", "3.2c");
        if (mixinClassName.startsWith(PUNCHY)) return loaded("punchy");
        if (mixinClassName.endsWith(".bedspreads.BedspreadCountMixin"))
            return loaded("bedspreads", "7.0.0+1.21.1");
        if (mixinClassName.equals(SUPPLEMENTARIES + "BlackboardChalkMixin"))
            return loaded("supplementaries", "1.21.1-4.1.4") && loaded("chalk", "2.0.4");
        if (mixinClassName.startsWith(SUPPLEMENTARIES)) return loaded("supplementaries");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.vampirism."))
            return loaded("vampirism", "1.10.13");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.createaddition."))
            return loaded("createaddition", "1.7.2");
        if (mixinClassName.startsWith("com.cybersicilian.exile_core.mixin.compat.superbwarfare.Relay"))
            return loaded("superbwarfare", "0.8.9.2");
        if (mixinClassName.startsWith(WEREWOLVES)) return loaded("werewolves");
        return true;
    }

    // Loader selection happens before game settings exist. Explicit launcher choices override
    // the profile only. The mod version and the existing diagnostic bypasses still apply.
    private static boolean optimize(String key, boolean fallback) {
        return Boolean.parseBoolean(System.getProperty("exilecraft.optimize." + key, Boolean.toString(fallback)));
    }

    private static boolean frameOption(String key) {
        return optimize(key, true) && !Boolean.getBoolean("exilecraft.originalFrameLoops");
    }

    private static boolean lightingTrial() {
        return trialProfile() && "lighting".equals(System.getProperty("exilecraft.experiment.stateTraits"))
                && loaded("the_sift", "2.0.6");
    }

    private static boolean reactionsOnly() {
        return trialProfile() && "reactions".equals(System.getProperty("exilecraft.experiment.stateTraits"));
    }

    private static boolean trialProfile() {
        return Boolean.getBoolean("exilecraft.compact") || Boolean.getBoolean("exilecraft.experiment.shared");
    }

    private static boolean sharedTrial(String feature) {
        return trialProfile() && Boolean.getBoolean("exilecraft.experiment." + feature);
    }

    private static boolean compactOption(String key) {
        return optimize(key, Boolean.getBoolean("exilecraft.compact"));
    }

    private static boolean packColdAssets(String key) {
        return compactOption(key) && !Boolean.getBoolean("exilecraft.eagerClientAssets");
    }

    private static boolean loaded(String modId, String version) {
        var file = LoadingModList.get().getModFileById(modId);
        return file != null && file.getMods().stream().anyMatch(mod ->
                modId.equals(mod.getModId()) && version.equals(mod.getVersion().toString()));
    }

    private static boolean loaded(String modId) {
        return LoadingModList.get().getModFileById(modId) != null;
    }

    /** Registers the audit's Mixin extension, so it checks each target after MixinExtras's late injectors (#1413). */
    @Override public void onLoad(String mixinPackage) {
        try {
            com.cybersicilian.exile_core.compat.MixinAuditExtension.install();
        } catch (Throwable e) {
            // without it the audit checks its queued classes when read; it never stops the config loading
        }
    }
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}

    // Quark's field doesn't exist yet when Mixin resolves shadows. Validate every access
    // before moving initialization from both constructors and the reset to the getter.
    private static void deferTooltipMaps(ClassNode owner) {
        String field = "capturedAttributes", map = "Ljava/util/Map;";
        if (!owner.name.equals("net/minecraft/world/item/ItemStack") || (owner.access & Opcodes.ACC_FINAL) == 0
                || owner.fields.stream().noneMatch(f -> f.name.equals(field) && f.desc.equals(map)
                    && f.access == Opcodes.ACC_PRIVATE)) return;
        var constructors = new java.util.HashSet<>(Set.of("(Ljava/lang/Void;)V",
                "(Lnet/minecraft/world/level/ItemLike;ILnet/minecraft/core/component/PatchedDataComponentMap;)V"));
        MethodNode getter = null, reset = null, capture = null;
        FieldInsnNode read = null, potion = null;
        var writes = new java.util.HashMap<MethodNode, FieldInsnNode>();
        for (var method : owner.methods) {
            for (var op : method.instructions) {
                if (!(op instanceof FieldInsnNode f) || !owner.name.equals(f.owner) || !field.equals(f.name)) continue;
                if (!map.equals(f.desc)) return;
                if (f.getOpcode() == Opcodes.GETFIELD) {
                    if (method.access != Opcodes.ACC_PUBLIC || !(f.getPrevious() instanceof VarInsnNode receiver)
                            || receiver.getOpcode() != Opcodes.ALOAD || receiver.var != 0) return;
                    if (method.name.equals("quark$getCapturedAttributes") && method.desc.equals("()" + map)
                            && getter == null && straightLine(method, Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.ARETURN)) {
                        getter = method;
                        read = f;
                    } else if (method.name.equals("quark$capturePotionAttributes")
                            && method.desc.equals("(Ljava/util/List;)V") && capture == null) {
                        capture = method;
                        potion = f;
                    } else return;
                    continue;
                }
                if (f.getOpcode() != Opcodes.PUTFIELD || writes.put(method, f) != null
                        || !(f.getPrevious() instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESPECIAL
                        || !call.owner.equals("java/util/HashMap") || !call.name.equals("<init>") || !call.desc.equals("()V")
                        || call.getPrevious() == null || call.getPrevious().getOpcode() != Opcodes.DUP
                        || !(call.getPrevious().getPrevious() instanceof TypeInsnNode alloc)
                        || alloc.getOpcode() != Opcodes.NEW || !alloc.desc.equals(call.owner)
                        || !(alloc.getPrevious() instanceof VarInsnNode self) || self.getOpcode() != Opcodes.ALOAD || self.var != 0) return;
                if (method.name.equals("<init>") && constructors.remove(method.desc)) continue;
                if (reset != null || method.access != Opcodes.ACC_PRIVATE || !method.name.endsWith("$clearCapturedTooltip")
                        || !straightLine(method, Opcodes.ALOAD, Opcodes.NEW, Opcodes.DUP, Opcodes.INVOKESPECIAL,
                                Opcodes.PUTFIELD, Opcodes.RETURN)) return;
                reset = method;
            }
        }
        if (!constructors.isEmpty() || getter == null || reset == null || capture == null) return;

        // Synchronize only the two tiny field operations. Never hold a lock during potion collection
        // or a caller's map edits. Reset detaches any previously published views, as in Quark.
        getter.access |= Opcodes.ACC_SYNCHRONIZED;
        reset.access |= Opcodes.ACC_SYNCHRONIZED;
        var init = new InsnList();
        var ready = new LabelNode();
        init.add(new VarInsnNode(Opcodes.ALOAD, 0));
        init.add(read.clone(null));
        init.add(new JumpInsnNode(Opcodes.IFNONNULL, ready));
        for (var op : reset.instructions) {
            if (op.getOpcode() >= 0 && op.getOpcode() != Opcodes.RETURN) init.add(op.clone(null));
        }
        init.add(ready);
        getter.instructions.insert(init);
        getter.maxStack = Math.max(getter.maxStack, reset.maxStack);
        capture.instructions.set(potion, new MethodInsnNode(Opcodes.INVOKEVIRTUAL, owner.name, getter.name, getter.desc));
        writes.forEach((method, write) -> {
            var code = method.instructions;
            code.remove(write.getPrevious()); // <init>
            code.remove(write.getPrevious()); // DUP
            code.set(write.getPrevious(), new InsnNode(Opcodes.ACONST_NULL));
        });
    }

    private static boolean straightLine(MethodNode method, int... opcodes) {
        if (!method.tryCatchBlocks.isEmpty()) return false;
        int i = 0;
        for (var op : method.instructions) {
            if (op.getOpcode() < 0) continue;
            if (i == opcodes.length || op.getOpcode() != opcodes[i++]) return false;
            if (op instanceof VarInsnNode local && local.var != 0) return false;
        }
        return i == opcodes.length;
    }

    private static final String FACE_BYTES = "com.cybersicilian.exile_core.mixin.compat.neoforge.FaceBytesMixin";

    // Sodium's private flags come only from the three low bits of getQuadFlags. More Culling
    // caches unknown, false and true. Keep two independent byte stores so cache reset cannot
    // race a flags update. Do not alter the geometry, direction, normal or tint fields.
    private static void compactFace(ClassNode n) {
        String opacity = "moreculling$hasTranslucency";
        String sprite = "ca/fxco/moreculling/api/sprite/SpriteOpacity";
        String quad = "net/caffeinemc/mods/sodium/client/model/quad/";
        if (!n.name.equals("net/minecraft/client/renderer/block/model/BakedQuad")
                || !n.superName.equals("java/lang/Object") || n.fields.size() != 10) return;
        var fields = n.fields.stream().filter(f -> f.name.equals("flags") || f.name.equals(opacity)).toList();
        if (fields.size() != 2 || fields.get(0).name.equals(fields.get(1).name)) return;
        for (var f : fields) if (f.access != Opcodes.ACC_PRIVATE || f.signature != null || f.value != null
                || !f.desc.equals(f.name.equals("flags") ? "I" : "Ljava/lang/Boolean;")) return;

        var sites = new java.util.ArrayList<FieldInsnNode>();
        MethodNode read = null, reset = null;
        boolean init = false, getter = false;
        for (var m : n.methods) for (var op : m.instructions) {
            if (!(op instanceof FieldInsnNode f) || !f.owner.equals(n.name)) continue;
            if (f.name.equals("flags")) {
                if (!f.desc.equals("I")) return;
                if (f.getOpcode() == Opcodes.PUTFIELD && !init && m.name.endsWith("$init")
                        && f.getPrevious() instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKESTATIC
                        && call.owner.equals(quad + "properties/ModelQuadFlags") && call.name.equals("getQuadFlags")
                        && call.desc.equals("(L" + quad + "ModelQuadView;Lnet/minecraft/core/Direction;)I")) init = true;
                else if (f.getOpcode() == Opcodes.GETFIELD && !getter && m.name.equals("getFlags")
                        && m.desc.equals("()I") && straightLine(m, Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.IRETURN)) getter = true;
                else return;
            } else if (f.name.equals(opacity)) {
                if (!f.desc.equals("Ljava/lang/Boolean;")) return;
                if (m.name.equals("moreculling$getTextureTranslucency") && m.desc.equals("()Z")) read = m;
                else if (m.name.equals("moreculling$resetTranslucencyCache") && m.desc.equals("()V")) reset = m;
                else return;
            } else continue;
            sites.add(f);
        }
        if (!init || !getter || sites.size() != 6 || read == null || reset == null
                || !straightLine(reset, Opcodes.ALOAD, Opcodes.ACONST_NULL, Opcodes.PUTFIELD, Opcodes.RETURN)
                || !straightLine(read, Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.IFNONNULL,
                    Opcodes.ALOAD, Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.CHECKCAST, Opcodes.INVOKEINTERFACE,
                    Opcodes.INVOKESTATIC, Opcodes.DUP_X1, Opcodes.PUTFIELD, Opcodes.GOTO,
                    Opcodes.ALOAD, Opcodes.GETFIELD, Opcodes.INVOKEVIRTUAL, Opcodes.IRETURN)) return;
        var ops = new java.util.ArrayList<AbstractInsnNode>();
        for (var op : read.instructions) if (op.getOpcode() >= 0) ops.add(op);
        var box = (MethodInsnNode) ops.get(8);
        var unbox = (MethodInsnNode) ops.get(14);
        if (!((FieldInsnNode) ops.get(5)).name.equals("sprite")
                || !((TypeInsnNode) ops.get(6)).desc.equals(sprite)
                || !interfaceCall(ops.get(7), sprite, "moreculling$hasTranslucency", "()Z")
                || !box.owner.equals("java/lang/Boolean") || !box.name.equals("valueOf")
                || !box.desc.equals("(Z)Ljava/lang/Boolean;") || !unbox.owner.equals(box.owner)
                || !unbox.name.equals("booleanValue") || !unbox.desc.equals("()Z")
                || destination((JumpInsnNode) ops.get(2)) != ops.get(12)
                || destination((JumpInsnNode) ops.get(11)) != ops.get(14)) return;

        for (var f : fields) f.desc = "B";
        for (var f : sites) f.desc = "B";
        for (var op : reset.instructions) if (op.getOpcode() == Opcodes.ACONST_NULL) {
            reset.instructions.set(op, new InsnNode(Opcodes.ICONST_0));
            break;
        }
        // A single cache read serves both the hit test and the result, including during resets.
        // Misses run the exact same sprite call. The low bit is the answer. Bit 1 marks a filled cache.
        var code = read.instructions;
        code.clear();
        if (read.localVariables != null) read.localVariables.clear();
        var hit = new LabelNode();
        code.add(ops.get(0).clone(null));
        code.add(ops.get(1).clone(null));
        code.add(new InsnNode(Opcodes.DUP));
        code.add(new JumpInsnNode(Opcodes.IFNE, hit));
        code.add(new InsnNode(Opcodes.POP));
        for (int i = 3; i <= 7; i++) code.add(ops.get(i).clone(null));
        code.add(new InsnNode(Opcodes.ICONST_2));
        code.add(new InsnNode(Opcodes.IOR));
        code.add(ops.get(9).clone(null));
        code.add(ops.get(10).clone(null));
        code.add(hit);
        code.add(new org.objectweb.asm.tree.FrameNode(Opcodes.F_NEW, 1, new Object[]{n.name},
                1, new Object[]{Opcodes.INTEGER}));
        code.add(new InsnNode(Opcodes.ICONST_1));
        code.add(new InsnNode(Opcodes.IAND));
        code.add(new InsnNode(Opcodes.IRETURN));
        read.maxStack = 3;
    }

    private static AbstractInsnNode destination(JumpInsnNode jump) {
        AbstractInsnNode op = jump.label;
        while (op != null && op.getOpcode() < 0) op = op.getNext();
        return op;
    }

    private static final String LIGHT_SECTIONS = "com.cybersicilian.exile_core.mixin.compat.sable.LightSectionsMixin";

    // Sable scans 27 neighbours per changed section. Fold values().stream().anyMatch(...)
    // as one unit, retaining the original map and section operands. Fail open on shape drift.
    private static void directSectionCheck(ClassNode owner) {
        if (!owner.name.equals("dev/ryanhcode/sable/neoforge/compatibility/flywheel/SableFlywheelLightStorage")) return;
        String scenes = "it/unimi/dsi/fastutil/ints/Int2ObjectMap";
        String index = "it/unimi/dsi/fastutil/longs/Long2IntMap";
        String collection = "it/unimi/dsi/fastutil/objects/ObjectCollection";
        String descriptor = "(L" + scenes + ";J)Z";
        if (owner.methods.stream().noneMatch(m -> m.name.equals("exile$hasSection") && m.desc.equals(descriptor)
                && (m.access & Opcodes.ACC_STATIC) != 0)) return;
        for (var method : owner.methods) {
            if (!method.name.equals("updateLightSections") || !method.desc.equals("()V")) continue;
            var code = method.instructions;
            for (var op : code) {
                if (!(op instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.GETFIELD
                        || !field.owner.equals(owner.name) || !field.name.equals("scene2SectionArenaIndexMap")
                        || !field.desc.equals("L" + scenes + ";")
                        || !interfaceCall(field.getNext(), scenes, "values", "()L" + collection + ";")) continue;
                var values = field.getNext();
                var stream = values.getNext();
                if (!interfaceCall(stream, collection, "stream", "()Ljava/util/stream/Stream;")
                        || !(stream.getNext() instanceof VarInsnNode section) || section.getOpcode() != Opcodes.LLOAD
                        || !(section.getNext() instanceof InvokeDynamicInsnNode predicate)
                        || !predicate.name.equals("test") || !predicate.desc.equals("(J)Ljava/util/function/Predicate;")
                        || !predicate.bsm.getOwner().equals("java/lang/invoke/LambdaMetafactory")
                        || !predicate.bsm.getName().equals("metafactory") || predicate.bsmArgs.length != 3
                        || !(predicate.bsmArgs[1] instanceof Handle body) || body.getTag() != Opcodes.H_INVOKESTATIC
                        || !body.getOwner().equals(owner.name) || !body.getDesc().equals("(JL" + index + ";)Z")
                        || !interfaceCall(predicate.getNext(), "java/util/stream/Stream", "anyMatch",
                                "(Ljava/util/function/Predicate;)Z")) return;
                for (var test : owner.methods) {
                    if (!test.name.equals(body.getName()) || !test.desc.equals(body.getDesc())) continue;
                    var ops = java.util.Arrays.stream(test.instructions.toArray()).filter(i -> i.getOpcode() >= 0).toList();
                    if (ops.size() != 4 || !test.tryCatchBlocks.isEmpty()
                            || !(ops.get(0) instanceof VarInsnNode map) || map.getOpcode() != Opcodes.ALOAD || map.var != 2
                            || !(ops.get(1) instanceof VarInsnNode key) || key.getOpcode() != Opcodes.LLOAD || key.var != 0
                            || !interfaceCall(ops.get(2), index, "containsKey", "(J)Z")
                            || ops.get(3).getOpcode() != Opcodes.IRETURN) return;
                    code.set(predicate.getNext(), new MethodInsnNode(Opcodes.INVOKESTATIC, owner.name,
                            "exile$hasSection", descriptor));
                    code.remove(predicate);
                    code.remove(stream);
                    code.remove(values);
                    return;
                }
            }
        }
    }

    private static final String SLOT_ORDER = "com.cybersicilian.exile_core.mixin.compat.accessories_compat_layer.SlotOrderMixin";

    // Preserve the bridge's comparator and all mapping callbacks. Only fuse the exact
    // Set.stream().sorted(mapComparator.*Comparator()).iterator() factories in 0.1.13.
    private static void sortSlots(ClassNode owner) {
        String bridge = "io/wispforest/accessories_compat/utils/";
        if (!owner.name.equals(bridge + "ImmutableDelegatingMap")) return;
        String stream = "java/util/stream/Stream";
        for (var method : owner.methods) {
            String key = switch (method.name) {
                case "lambda$keySet$0" -> "keyComparator";
                case "lambda$entrySet$0", "lambda$values$0" -> "entryComparator";
                default -> null;
            };
            if (key == null || !method.desc.equals("(Ljava/util/Set;)Ljava/util/Iterator;")
                    || !method.tryCatchBlocks.isEmpty()) continue;
            var ops = new java.util.ArrayList<AbstractInsnNode>();
            for (var op : method.instructions) if (op.getOpcode() >= 0) ops.add(op);
            if (ops.size() != 8 || ops.get(0).getOpcode() != Opcodes.ALOAD || ((VarInsnNode) ops.get(0)).var != 1
                    || !interfaceCall(ops.get(1), "java/util/Set", "stream", "()Ljava/util/stream/Stream;")
                    || ops.get(2).getOpcode() != Opcodes.ALOAD || ((VarInsnNode) ops.get(2)).var != 0
                    || !(ops.get(3) instanceof FieldInsnNode field) || field.getOpcode() != Opcodes.GETFIELD
                    || !field.owner.equals(owner.name) || !field.name.equals("mapComparator")
                    || !field.desc.equals("L" + bridge + "MapComparator;")
                    || !(ops.get(4) instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKEVIRTUAL
                    || !call.owner.equals(bridge + "MapComparator") || !call.name.equals(key)
                    || !call.desc.equals("()Ljava/util/Comparator;")
                    || !interfaceCall(ops.get(5), stream, "sorted", "(Ljava/util/Comparator;)Ljava/util/stream/Stream;")
                    || !interfaceCall(ops.get(6), stream, "iterator", "()Ljava/util/Iterator;")
                    || ops.get(7).getOpcode() != Opcodes.ARETURN) continue;
            method.instructions.remove(ops.get(1));
            method.instructions.remove(ops.get(5));
            method.instructions.set(ops.get(6), new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/cybersicilian/exile_core/client/perf/SortedIterator", "sorted",
                    "(Ljava/util/Set;Ljava/util/Comparator;)Ljava/util/Iterator;", false));
        }
    }

    private static boolean interfaceCall(AbstractInsnNode op, String owner, String name, String desc) {
        return op instanceof MethodInsnNode call && call.getOpcode() == Opcodes.INVOKEINTERFACE
                && owner.equals(call.owner) && name.equals(call.name) && desc.equals(call.desc);
    }


    private static final String BAKE_KEYS = "com.cybersicilian.exile_core.mixin.compat.modernfix.BakeKeysMixin";

    // ModernFix writes an insertion-ordered Set, then publishes read-only views of it.
    // Change the allocation in place so the large original backing arrays never exist.
    private static void indexBakeKeys(ClassNode owner) {
        if (!owner.name.equals("org/embeddedt/modernfix/neoforge/dynresources/ModelBakeEventHelper")) return;
        String field = "topLevelModelLocations";
        if (owner.fields.stream().noneMatch(f -> field.equals(f.name) && f.desc.equals("Ljava/util/Set;")
                && f.access == (Opcodes.ACC_PRIVATE | Opcodes.ACC_FINAL))) return;
        String stock = "it/unimi/dsi/fastutil/objects/ObjectLinkedOpenHashSet";
        for (var method : owner.methods) {
            if (!method.name.equals("<init>") || !method.desc.equals("(Ljava/util/Map;)V")) continue;
            TypeInsnNode allocation = null;
            MethodInsnNode init = null;
            for (var op : method.instructions) {
                if (op instanceof TypeInsnNode type && type.getOpcode() == Opcodes.NEW && type.desc.equals(stock)) {
                    if (allocation != null || type.getNext() == null || type.getNext().getOpcode() != Opcodes.DUP) return;
                    allocation = type;
                }
                if (op instanceof MethodInsnNode call && call.owner.equals(stock)) {
                    if (allocation == null || init != null || call.getOpcode() != Opcodes.INVOKESPECIAL
                            || !call.name.equals("<init>") || !call.desc.equals("(I)V")
                            || !(call.getNext() instanceof FieldInsnNode write) || write.getOpcode() != Opcodes.PUTFIELD
                            || !write.owner.equals(owner.name) || !write.name.equals(field)
                            || !write.desc.equals("Ljava/util/Set;")) return;
                    init = call;
                }
            }
            if (init != null)
                allocation.desc = init.owner = "com/cybersicilian/exile_core/client/perf/ModelKeySet";
        }
    }

    // ModernFix merges a renamed redirect with the same descriptor as two vanilla methods.
    // Match its exact stack-listing sequence, never the other Set.copyOf calls. Stack type unchanged.
    private static void indexStateNames(ClassNode target) {
        InsnList targetCode = null;
        MethodInsnNode freeze = null;
        for (var method : target.methods) {
            if (!method.name.startsWith("redirect$") || !method.name.endsWith("$deferBlockStateLoad")
                    || !method.desc.equals("(Lnet/minecraft/server/packs/resources/ResourceManager;"
                            + "Ljava/util/concurrent/Executor;)Ljava/util/concurrent/CompletableFuture;")) continue;
            for (var insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call) || !call.owner.equals("java/util/Set")
                        || !call.name.equals("copyOf") || !call.desc.equals("(Ljava/util/Collection;)Ljava/util/Set;")
                        || !(call.getPrevious() instanceof MethodInsnNode keys) || !keys.owner.equals("java/util/Map")
                        || !keys.name.equals("keySet") || !(keys.getPrevious() instanceof MethodInsnNode list)
                        || !list.owner.equals("net/minecraft/resources/FileToIdConverter")
                        || !list.name.equals("listMatchingResourceStacks")) continue;
                if (freeze != null) return;
                targetCode = method.instructions;
                freeze = call;
            }
        }
        if (freeze != null) {
            targetCode.insert(freeze, new MethodInsnNode(Opcodes.INVOKESTATIC,
                    "com/cybersicilian/exile_core/client/perf/ModelFiles", "compactStates",
                    "(Ljava/util/Set;)Ljava/util/Set;", false));
        }
    }

    /** The pinned reader fills the list and passes it to ListTag. Resume at the first unread element. */
    private static void sizeTemplateLists(ClassNode owner) {
        for (var method : owner.methods) {
            if (!method.name.equals("loadList") || (method.access & Opcodes.ACC_STATIC) == 0
                    || !method.desc.equals("(Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/ListTag;")) continue;
            var ops = new java.util.ArrayList<AbstractInsnNode>();
            for (var op : method.instructions) if (op.getOpcode() >= 0) ops.add(op);
            // Guard both consumers before changing the concrete factory result to List.
            // The loop loads its element type, DataInput and accounter from the same locals.
            int i = ops.size() - 22;
            if (i < 2 || !(ops.get(i - 2) instanceof VarInsnNode type) || type.getOpcode() != Opcodes.ASTORE
                    || !(ops.get(i) instanceof MethodInsnNode factory) || factory.getOpcode() != Opcodes.INVOKESTATIC
                    || !factory.owner.equals("com/google/common/collect/Lists")
                    || !factory.name.equals("newArrayListWithCapacity") || !factory.desc.equals("(I)Ljava/util/ArrayList;")
                    || !(ops.get(i + 1) instanceof VarInsnNode list) || list.getOpcode() != Opcodes.ASTORE
                    || ops.get(i + 2).getOpcode() != Opcodes.ICONST_0 || ops.get(i + 3).getOpcode() != Opcodes.ISTORE
                    || !loads(ops.get(i + 7), list.var) || !loads(ops.get(i + 8), type.var)
                    || !loads(ops.get(i + 9), 0) || !loads(ops.get(i + 10), 1)
                    || !(ops.get(i + 11) instanceof MethodInsnNode load) || !load.owner.equals("net/minecraft/nbt/TagType")
                    || !load.name.equals("load") || !load.desc.equals("(Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/Tag;")
                    || !(ops.get(i + 12) instanceof MethodInsnNode add) || !add.owner.equals("java/util/List")
                    || !add.name.equals("add") || !add.desc.equals("(Ljava/lang/Object;)Z")
                    || !loads(ops.get(i + 18), list.var)
                    || !(ops.get(i + 20) instanceof MethodInsnNode init) || !init.owner.equals("net/minecraft/nbt/ListTag")
                    || !init.name.equals("<init>") || !init.desc.equals("(Ljava/util/List;B)V")) return;
            var code = method.instructions;
            code.insertBefore(factory, new VarInsnNode(Opcodes.ALOAD, type.var));
            code.insertBefore(factory, new VarInsnNode(Opcodes.ALOAD, 0));
            code.insertBefore(factory, new VarInsnNode(Opcodes.ALOAD, 1));
            factory.owner = "com/cybersicilian/exile_core/budget/TemplateInput";
            factory.name = "list";
            factory.desc = "(ILnet/minecraft/nbt/TagType;Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)Ljava/util/List;";
            code.insertBefore(ops.get(i + 2), new VarInsnNode(Opcodes.ALOAD, list.var));
            code.set(ops.get(i + 2), new MethodInsnNode(Opcodes.INVOKEINTERFACE, "java/util/List", "size", "()I", true));
            method.maxStack += 3;
            return;
        }
    }

    private static boolean loads(AbstractInsnNode op, int slot) {
        return op instanceof VarInsnNode var && var.getOpcode() == Opcodes.ALOAD && var.var == slot;
    }

    // Lithium replaces Maps.newHashMap with null and then builds a FastUtil map in
    // a generated handler. Match its complete body before changing the one call site.
    private static void sizeTemplateMaps(ClassNode owner) {
        String map = "it/unimi/dsi/fastutil/objects/Object2ObjectOpenHashMap";
        String factory = "(Ljava/util/Map;)Ljava/util/Map;";
        for (var method : owner.methods) {
            if (!method.name.equals("loadCompound") || (method.access & Opcodes.ACC_STATIC) == 0
                    || !method.desc.equals("(Ljava/io/DataInput;Lnet/minecraft/nbt/NbtAccounter;)Lnet/minecraft/nbt/CompoundTag;")) continue;
            for (var insn : method.instructions) {
                if (!(insn instanceof MethodInsnNode call) || call.getOpcode() != Opcodes.INVOKESTATIC
                        || !call.owner.equals(owner.name) || !call.name.endsWith("$useFasterCollection")
                        || !call.desc.equals(factory)) continue;
                for (var handler : owner.methods) {
                    if (!handler.name.equals(call.name) || !handler.desc.equals(factory)) continue;
                    var body = new java.util.ArrayList<AbstractInsnNode>();
                    for (var op : handler.instructions) if (op.getOpcode() >= 0) body.add(op);
                    if (body.size() != 4 || !(body.get(0) instanceof TypeInsnNode type)
                            || type.getOpcode() != Opcodes.NEW || !type.desc.equals(map)
                            || body.get(1).getOpcode() != Opcodes.DUP || !(body.get(2) instanceof MethodInsnNode init)
                            || init.getOpcode() != Opcodes.INVOKESPECIAL || !init.owner.equals(map)
                            || !init.name.equals("<init>") || !init.desc.equals("()V")
                            || body.get(3).getOpcode() != Opcodes.ARETURN) return;
                    method.instructions.insertBefore(call, new VarInsnNode(Opcodes.ALOAD, 1));
                    call.owner = "com/cybersicilian/exile_core/budget/TemplateInput";
                    call.name = "map";
                    call.desc = "(Ljava/util/Map;Lnet/minecraft/nbt/NbtAccounter;)Ljava/util/Map;";
                    method.maxStack++;
                    return;
                }
            }
        }
    }

    /** Queues the mixin for the audit logged at server start (#1383), checked once the target is finished (#1413). */
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TemplateMapMixin")
                && targetClassName.equals("net.minecraft.nbt.CompoundTag$1")) sizeTemplateMaps(targetClass);
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.TemplateMapMixin")
                && targetClassName.equals("net.minecraft.nbt.ListTag$1")) sizeTemplateLists(targetClass);
        if (mixinClassName.equals(FERRITECORE + "StateViewsMixin"))
            com.cybersicilian.exile_core.compat.StateViews.apply(targetClass);
        if (mixinClassName.equals(FERRITECORE + "ViewFactoryMixin"))
            com.cybersicilian.exile_core.compat.StateViews.factory(targetClass);
        if (mixinClassName.equals(QUARK + "CompactTooltipMixin")) deferTooltipMaps(targetClass);
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.MeasuredLabelsMixin"))
            com.cybersicilian.exile_core.compat.MeasuredLabels.apply(targetClass);
        if (FACE_BYTES.equals(mixinClassName)) compactFace(targetClass);
        if (LIGHT_SECTIONS.equals(mixinClassName)) directSectionCheck(targetClass);
        if (SLOT_ORDER.equals(mixinClassName)) sortSlots(targetClass);
        if (BAKE_KEYS.equals(mixinClassName)) indexBakeKeys(targetClass);
        if (MENU_SCREENS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.DeferredScreens.NeoForge.apply(targetClass);
        if (REGISTRY_SUPPLIERS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.RegistrySuppliers.apply(targetClass);
        if (BLOCK_SUPPLIERS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.RegistrySuppliers.BlockEntities.apply(targetClass);
        if (ENTITY_SUPPLIERS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.RegistrySuppliers.Entities.apply(targetClass);
        if (PIECE_SUPPLIERS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.RegistrySuppliers.Pieces.apply(targetClass);
        if (SCENE_SUPPLIERS.equals(mixinClassName))
            com.cybersicilian.exile_core.compat.RegistrySuppliers.Scenes.apply(targetClass);
        if (mixinClassName.equals(ORITECH + "DeferredScreensMixin")
                && targetClassName.equals("rearth.oritech.client.init.ModScreens"))
            com.cybersicilian.exile_core.compat.DeferredScreens.apply(targetClass);
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateSlotsMixin")
                && targetClassName.equals("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase"))
            com.cybersicilian.exile_core.compat.StateTraitLayout.Slots.apply(targetClass);
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.neoforge.StateTraitsMixin")
                && targetClassName.equals("net.minecraft.world.level.block.state.BlockBehaviour$BlockStateBase")) {
            if (reactionsOnly()) com.cybersicilian.exile_core.compat.StateTraitLayout.reactions(targetClass);
            else if (lightingTrial() && !sharedTrial("stateViews"))
                com.cybersicilian.exile_core.compat.StateTraitLayout.lighting(targetClass);
            else if (sharedTrial("stateTraits") || lightingTrial())
                com.cybersicilian.exile_core.compat.StateTraitLayout.apply(targetClass);
        }
        if (mixinClassName.equals("com.cybersicilian.exile_core.mixin.compat.modernfix.ModelIndexMixin")
                && targetClassName.equals("net.minecraft.client.resources.model.ModelManager")) indexStateNames(targetClass);
        try {
            com.cybersicilian.exile_core.compat.MixinAudit.applied(mixinClassName, mixinInfo.getClassNode(0), targetClass);
        } catch (RuntimeException e) {
            // the audit only reports; it never stops a class from loading
        }
    }
}
