package com.cybersicilian.exile_wilderness.world;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.cybersicilian.exile_wilderness.world.landform.LandformFeature;
import com.cybersicilian.exile_wilderness.world.rings.RingFilter;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.placement.PlacementModifierType;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class WildFeatures {
    public static final DeferredRegister<Feature<?>> FEATURES = DeferredRegister.create(Registries.FEATURE, ExileWilderness.MODID);

    public static final DeferredHolder<Feature<?>, RedwoodFeature> REDWOOD = FEATURES.register("redwood", RedwoodFeature::new);
    /** The microbiomes' one feature (#503): a landform drawn from data (LandformConfig). */
    public static final DeferredHolder<Feature<?>, LandformFeature> LANDFORM = FEATURES.register("landform", LandformFeature::new);
    /** A rich ore deposit under its surface tell (#1271): what a Satiscraftory miner is worth placing on. */
    public static final DeferredHolder<Feature<?>, DepositFeature> DEPOSIT = FEATURES.register("deposit", DepositFeature::new);
    /** Surface ore samples over shallow veins (#793): the Act 0 ore cue, Exile Core's loose_<ore> blocks. */
    public static final DeferredHolder<Feature<?>, OreSampleFeature> ORE_SAMPLE = FEATURES.register("ore_sample", OreSampleFeature::new);
    /** A gem pocket (#1513): a lit vug in a gem home's rock, with Exile Core's crystal nests of that gem. */
    public static final DeferredHolder<Feature<?>, GemPocketFeature> GEM_POCKET = FEATURES.register("gem_pocket", GemPocketFeature::new);
    /** A biome's own ground without a surface rule (#1659): layers, strata and dunes drawn from data (GroundCoverConfig). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.ground.GroundCoverFeature> GROUND_COVER =
            FEATURES.register("ground_cover", com.cybersicilian.exile_wilderness.world.ground.GroundCoverFeature::new);
    /** Moss on rocks' and thick trunks' shaded side (#1785). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.moss.ShadeMossFeature> SHADE_MOSS =
            FEATURES.register("shade_moss", com.cybersicilian.exile_wilderness.world.moss.ShadeMossFeature::new);
    /** The barrier reef's crest, lagoon and drop-off (#1782). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.reef.BarrierReefFeature> BARRIER_REEF =
            FEATURES.register("barrier_reef", com.cybersicilian.exile_wilderness.world.reef.BarrierReefFeature::new);
    /** Rock pools on level shores (#1782). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.reef.TidePoolFeature> TIDE_POOL =
            FEATURES.register("tide_pool", com.cybersicilian.exile_wilderness.world.reef.TidePoolFeature::new);
    /** Tidewater over the Tidal Flats (docs/oceans.md wave 2). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.sea.TideFlatFeature> TIDE_FLAT =
            FEATURES.register("tide_flat", com.cybersicilian.exile_wilderness.world.sea.TideFlatFeature::new);
    /** The globe's layer seams (#1574): bedrock turned to seam where a floor or roof opens onto another layer. */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.globe.LayerSeamFeature> LAYER_SEAMS =
            FEATURES.register("layer_seams", com.cybersicilian.exile_wilderness.world.globe.LayerSeamFeature::new);
    /** A burrow down into the hive, MineTorio's biter world (2026-12-03): the Outlands' nests that are its doors. */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.globe.BurrowFeature> BURROW =
            FEATURES.register("burrow", com.cybersicilian.exile_wilderness.world.globe.BurrowFeature::new);

    /** The region's own rock in place of plain stone (#1775, rock.CountryRock). */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.rock.CountryRockFeature> COUNTRY_ROCK =
            FEATURES.register("country_rock", com.cybersicilian.exile_wilderness.world.rock.CountryRockFeature::new);
    /** Stepped Blue Pearl shrines and cantilevered ledges in the Larvikite Caverns. */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature> LARVIKITE_SHRINE =
            FEATURES.register("larvikite_shrine", () -> new com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature(
                    net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC,
                    com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature.Kind.LARVIKITE));
    /** Ruined classical marble colonnades and symposium galleries in the Marble Galleries. */
    public static final DeferredHolder<Feature<?>, com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature> MARBLE_GALLERY =
            FEATURES.register("marble_gallery", () -> new com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature(
                    net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration.CODEC,
                    com.cybersicilian.exile_wilderness.world.cavern.CavernChamberFeature.Kind.MARBLE));

    public static final DeferredRegister<PlacementModifierType<?>> PLACEMENTS =
            DeferredRegister.create(Registries.PLACEMENT_MODIFIER_TYPE, ExileWilderness.MODID);
    /** Holds a placed feature to a ring and those beyond it. */
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<RingFilter>> RING_FILTER =
            PLACEMENTS.register("ring", () -> () -> RingFilter.CODEC);
    /** Holds a placed feature to regions of some rocks (#1775). */
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<com.cybersicilian.exile_wilderness.world.rock.RockFilter>> ROCK_FILTER =
            PLACEMENTS.register("country_rock", () -> () -> com.cybersicilian.exile_wilderness.world.rock.RockFilter.CODEC);
    /** Places a feature at the drainage plan's springs or small lakes, not by chance (#1580, #1582). */
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<com.cybersicilian.exile_wilderness.world.drainage.PlanWaterPlacement>> PLAN_WATER =
            PLACEMENTS.register("plan_water", () -> () -> com.cybersicilian.exile_wilderness.world.drainage.PlanWaterPlacement.CODEC);
    /** Tries a feature at the seed-time ore plan's spot for an ore, not by a rarity roll (#1674). */
    public static final DeferredHolder<PlacementModifierType<?>, PlacementModifierType<OrePlanPlacement>> ORE_PLAN =
            PLACEMENTS.register("ore_plan", () -> () -> OrePlanPlacement.CODEC);

    private WildFeatures() {
    }
}
