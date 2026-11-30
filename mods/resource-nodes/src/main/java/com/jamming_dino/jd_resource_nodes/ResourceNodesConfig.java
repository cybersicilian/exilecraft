package com.jamming_dino.jd_resource_nodes;

import com.google.gson.Gson;
import com.jamming_dino.jd_resource_nodes.strain.NodeStrain;
import com.jamming_dino.jd_resource_nodes.strain.StrainRules;
import com.google.gson.GsonBuilder;
import net.minecraft.util.RandomSource;
import net.neoforged.fml.loading.FMLPaths;

import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class ResourceNodesConfig {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final File CONFIG_FILE = FMLPaths.CONFIGDIR.get().resolve("jd_resource_nodes.json").toFile();

    private static ResourceNodesConfig INSTANCE;

    // Regeneration tick settings - Single value for all tiers now
    public int regeneration_ticks = 600;

    // Pinger display settings
    public boolean text_enabled = true;

    // Silk Touch picks a node up as an item (lets players move nodes, including natural ones).
    // Friendsgiving fork (FORK.md, change 4): off by default, since a picked-up node would come back unstrained.
    public boolean silk_touch_pickup = false;
    public float text_scale = 1.0f;

    // Scanner settings
    public int scanner_radius = 128;

    // Friendsgiving fork (FORK.md, change 4): the V-key scanner is off; Satiscraftory's resource scanner finds nodes.
    public boolean scanner_enabled = false;

    // Friendsgiving fork (FORK.md, change 1): the strain rule's numbers (NodeStrain, StrainRules).
    public StrainConfig strain = new StrainConfig();
    private transient NodeStrain strainRule;

    // World generation: replace 1 in N generated ores with a random-tier node.
    public boolean ore_replacement_enabled = true;
    public int ore_replacement_chance = 1000;
    public int impure_weight = 60;
    public int normal_weight = 30;
    public int pure_weight = 10;

    // Optional map-pack custom nodes.
    public List<CustomNodeConfig> custom_nodes = new ArrayList<>();

    // Global (pack/server) node disable list.
    // Friendsgiving fork (FORK.md, change 4): emerald nodes are off (rule 8: emeralds are a gem, never a renewable).
    public List<String> disabled_nodes_global = new ArrayList<>(EMERALD_NODES);

    public static final List<String> EMERALD_NODES = List.of(
            "jd_resource_nodes:node_emerald_impure", "jd_resource_nodes:node_emerald_normal",
            "jd_resource_nodes:node_emerald_pure", "jd_resource_nodes:node_deepslate_emerald_impure",
            "jd_resource_nodes:node_deepslate_emerald_normal", "jd_resource_nodes:node_deepslate_emerald_pure");

    /** The strain rule built from the config (defaults if the file's numbers are nonsense). */
    public static NodeStrain strain() {
        ResourceNodesConfig config = INSTANCE != null ? INSTANCE : new ResourceNodesConfig();
        if (config.strainRule == null) {
            config.strainRule = new NodeStrain(config.strain == null ? StrainRules.DEFAULT : config.strain.toRules());
        }
        return config.strainRule;
    }

    public static boolean isScannerEnabled() {
        return INSTANCE != null && INSTANCE.scanner_enabled;
    }

    public static int getRegenerateTicks() {
        return INSTANCE.regeneration_ticks;
    }

    public static boolean isSilkTouchPickupEnabled() {
        return INSTANCE.silk_touch_pickup;
    }

    public static void setSilkTouchPickup(boolean enabled) {
        INSTANCE.silk_touch_pickup = enabled;
        save();
    }

    public static boolean isTextEnabled() {
        return INSTANCE.text_enabled;
    }

    public static float getTextScale() {
        return INSTANCE.text_scale;
    }

    public static int getScannerRadius() {
        return INSTANCE.scanner_radius;
    }

    public static boolean isOreReplacementEnabled() {
        return INSTANCE.ore_replacement_enabled;
    }

    public static int getOreReplacementChance() {
        return INSTANCE.ore_replacement_chance;
    }

    public static int[] getTierWeights() {
        return new int[]{INSTANCE.impure_weight, INSTANCE.normal_weight, INSTANCE.pure_weight};
    }

    public static ResourceNodeTier rollTier(RandomSource random) {
        int total = INSTANCE.impure_weight + INSTANCE.normal_weight + INSTANCE.pure_weight;
        if (total <= 0) return ResourceNodeTier.NORMAL;
        int roll = random.nextInt(total);
        if (roll < INSTANCE.impure_weight) return ResourceNodeTier.IMPURE;
        if (roll < INSTANCE.impure_weight + INSTANCE.normal_weight) return ResourceNodeTier.NORMAL;
        return ResourceNodeTier.PURE;
    }

    public static void setOreReplacement(boolean enabled, int chance, int impure, int normal, int pure) {
        INSTANCE.ore_replacement_enabled = enabled;
        INSTANCE.ore_replacement_chance = Math.max(1, chance);
        INSTANCE.impure_weight = Math.max(0, impure);
        INSTANCE.normal_weight = Math.max(0, normal);
        INSTANCE.pure_weight = Math.max(0, pure);
        save();
    }

    public static List<CustomNodeConfig> getCustomNodes() {
        return INSTANCE.custom_nodes;
    }

    public static List<String> getDisabledNodesGlobal() {
        return INSTANCE.disabled_nodes_global;
    }

    public static boolean isNodeGloballyEnabled(String blockId) {
        return !INSTANCE.disabled_nodes_global.contains(blockId);
    }

    public static void setNodeGloballyEnabled(String blockId, boolean enabled) {
        if (blockId == null || blockId.isBlank()) {
            return;
        }

        if (enabled) {
            INSTANCE.disabled_nodes_global.remove(blockId);
        } else if (!INSTANCE.disabled_nodes_global.contains(blockId)) {
            INSTANCE.disabled_nodes_global.add(blockId);
        }

        ResourceNodes.LOGGER.info("Set global node state: {} -> {}", blockId, enabled ? "ENABLED" : "DISABLED");
        save();
    }

    public static void addCustomNode(CustomNodeConfig config) {
        if (config == null) {
            return;
        }

        String incomingId = sanitizeId(config.id);
        for (int i = 0; i < INSTANCE.custom_nodes.size(); i++) {
            CustomNodeConfig existing = INSTANCE.custom_nodes.get(i);
            if (sanitizeId(existing.id).equals(incomingId)) {
                INSTANCE.custom_nodes.set(i, config);
                ResourceNodes.LOGGER.info("Updated custom node config id='{}'", incomingId);
                save();
                return;
            }
        }

        INSTANCE.custom_nodes.add(config);
        ResourceNodes.LOGGER.info("Added custom node config id='{}'", incomingId);
        save();
    }

    private static String sanitizeId(String id) {
        if (id == null) {
            return "";
        }
        return id.toLowerCase().replaceAll("[^a-z0-9_]+", "_");
    }

    public static void setRegenerateTicks(int ticks) {
        INSTANCE.regeneration_ticks = Math.max(1, Math.min(72000, ticks)); // Clamp 1-72000 (1 tick to 1 hour)
        save();
    }

    public static void setTextEnabled(boolean enabled) {
        INSTANCE.text_enabled = enabled;
        save();
    }

    public static void setTextScale(float scale) {
        INSTANCE.text_scale = Math.max(0.1f, Math.min(5.0f, scale)); // Clamp between 0.1 and 5.0
        save();
    }

    public static void setScannerRadius(int radius) {
        INSTANCE.scanner_radius = Math.max(16, Math.min(512, radius)); // Clamp between 16 (1 chunk) and 512 (32 chunks)
        save();
    }

    public static void load() {
        if (CONFIG_FILE.exists()) {
            try (FileReader reader = new FileReader(CONFIG_FILE)) {
                ResourceNodesConfig loaded = GSON.fromJson(reader, ResourceNodesConfig.class);

                if (loaded == null) {
                    INSTANCE = new ResourceNodesConfig();
                } else {
                    INSTANCE = loaded;

                    // Validate loaded values
                    if (INSTANCE.text_scale < 0.1f || INSTANCE.text_scale > 5.0f) {
                        INSTANCE.text_scale = 1.0f;
                    }
                    if (INSTANCE.regeneration_ticks < 1 || INSTANCE.regeneration_ticks > 72000) {
                        INSTANCE.regeneration_ticks = 600;
                    }
                    if (INSTANCE.scanner_radius < 16 || INSTANCE.scanner_radius > 512) {
                        INSTANCE.scanner_radius = 128;
                    }
                    if (INSTANCE.ore_replacement_chance < 1) {
                        INSTANCE.ore_replacement_chance = 1000;
                    }
                    INSTANCE.impure_weight = Math.max(0, INSTANCE.impure_weight);
                    INSTANCE.normal_weight = Math.max(0, INSTANCE.normal_weight);
                    INSTANCE.pure_weight = Math.max(0, INSTANCE.pure_weight);
                    if (INSTANCE.custom_nodes == null) {
                        INSTANCE.custom_nodes = new ArrayList<>();
                    } else {
                        Map<String, CustomNodeConfig> deduped = new LinkedHashMap<>();
                        for (CustomNodeConfig custom : INSTANCE.custom_nodes) {
                            deduped.put(sanitizeId(custom.id), custom);
                        }
                        INSTANCE.custom_nodes = new ArrayList<>(deduped.values());
                    }
                    if (INSTANCE.disabled_nodes_global == null) {
                        INSTANCE.disabled_nodes_global = new ArrayList<>(EMERALD_NODES);
                    }
                    if (INSTANCE.strain == null) {
                        INSTANCE.strain = new StrainConfig();
                    }
                }
                save();
            } catch (IOException e) {
                ResourceNodes.LOGGER.error("Failed to load config, using defaults.", e);
                INSTANCE = new ResourceNodesConfig();
                save();
            }
        } else {
            INSTANCE = new ResourceNodesConfig();
            save();
        }
    }

    public static void save() {
        try (FileWriter writer = new FileWriter(CONFIG_FILE)) {
            GSON.toJson(INSTANCE, writer);
            ResourceNodes.LOGGER.info("Saved config file: {}", CONFIG_FILE.getAbsolutePath());
        } catch (IOException e) {
            ResourceNodes.LOGGER.error("Failed to save config.", e);
        }
    }

    /** JSON form of {@link StrainRules}; field names are the config file's keys. */
    public static class StrainConfig {
        public int impure_reserve = StrainRules.DEFAULT.impureReserve();
        public int normal_reserve = StrainRules.DEFAULT.normalReserve();
        public int pure_reserve = StrainRules.DEFAULT.pureReserve();
        public int impure_yield = StrainRules.DEFAULT.impureYield();
        public int normal_yield = StrainRules.DEFAULT.normalYield();
        public int pure_yield = StrainRules.DEFAULT.pureYield();
        public double stretch = StrainRules.DEFAULT.stretch();
        public int pressurizer_rated_draw_fe = StrainRules.DEFAULT.ratedDrawFe();

        StrainRules toRules() {
            try {
                return new StrainRules(impure_reserve, normal_reserve, pure_reserve, impure_yield, normal_yield,
                        pure_yield, stretch, pressurizer_rated_draw_fe);
            } catch (IllegalArgumentException e) {
                ResourceNodes.LOGGER.error("Bad strain numbers in jd_resource_nodes.json ({}); using the defaults.", e.getMessage());
                return StrainRules.DEFAULT;
            }
        }
    }

    public static class CustomNodeConfig {
        public String id = "";
        public String category = "";
        public String purity_mode = "all";


        // Block visual when node is ready to mine.
        public String ready_block = "minecraft:stone";

        // Block visual while regenerating.
        public String regenerating_block = "minecraft:stone";

        // Main output used by scanner category display.
        public String output_item = "minecraft:raw_iron";

        // Uses existing node overlay textures, e.g. iron, diamond, nether_quartz.
        public String overlay_source = "iron";
    }
}