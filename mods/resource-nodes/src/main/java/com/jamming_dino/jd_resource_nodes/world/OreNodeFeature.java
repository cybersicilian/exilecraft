package com.jamming_dino.jd_resource_nodes.world;

import com.jamming_dino.jd_resource_nodes.CustomResourceNodeDefinition;
import com.jamming_dino.jd_resource_nodes.ResourceNodeTier;
import com.jamming_dino.jd_resource_nodes.ResourceNodes;
import com.jamming_dino.jd_resource_nodes.ResourceNodesConfig;
import com.jamming_dino.jd_resource_nodes.block.ResourceNodeBlock;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderSet;
import net.minecraft.core.RegistryCodecs;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.neoforged.neoforge.registries.DeferredBlock;

/**
 * One node per placement: picks one block of the listed ores in the placement's chunk, at random, and turns it into
 * that ore's node, its purity rolled from the config's weights. Where and how often is the placed feature's business
 * (a rarity filter, a pack's ring or biome filter), so the mod carries no world layout. Built-in and custom nodes
 * both count; a custom node is found by its configured {@code ready_block} id, so it works whatever order the blocks
 * registered in. Friendsgiving fork (FORK.md, change 7); upstream's {@link OreToNodeFeature} is the global 1-in-N rule.
 *
 * <pre>{"type": "jd_resource_nodes:ore_node", "config": {"ores": ["minecraft:iron_ore", "#c:ores/tin"]}}</pre>
 */
public class OreNodeFeature extends Feature<OreNodeFeature.Config> {
    public record Config(HolderSet<Block> ores) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                RegistryCodecs.homogeneousList(Registries.BLOCK).fieldOf("ores").forGetter(Config::ores)
        ).apply(i, Config::new));
    }

    private static volatile Map<ResourceLocation, Map<ResourceNodeTier, Block>> nodesByOre;

    public OreNodeFeature() {
        super(Config.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        WorldGenLevel level = context.level();
        RandomSource random = context.random();
        HolderSet<Block> ores = context.config().ores();
        ChunkAccess chunk = level.getChunk(context.origin());
        int minX = chunk.getPos().getMinBlockX();
        int minZ = chunk.getPos().getMinBlockZ();

        // Reservoir sampling: every matching block is equally likely, in one pass and no list.
        BlockPos.MutableBlockPos picked = null;
        BlockState pickedState = null;
        int seen = 0;
        LevelChunkSection[] sections = chunk.getSections();
        for (int s = 0; s < sections.length; s++) {
            LevelChunkSection section = sections[s];
            if (section.hasOnlyAir() || !section.maybeHas(state -> state.is(ores))) continue;
            int baseY = chunk.getSectionYFromSectionIndex(s) << 4;
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        BlockState state = section.getBlockState(x, y, z);
                        if (!state.is(ores) || random.nextInt(++seen) != 0) continue;
                        if (picked == null) picked = new BlockPos.MutableBlockPos();
                        picked.set(minX + x, baseY + y, minZ + z);
                        pickedState = state;
                    }
                }
            }
        }
        if (picked == null) return false;

        Map<ResourceNodeTier, Block> tiers = nodesByOre().get(BuiltInRegistries.BLOCK.getKey(pickedState.getBlock()));
        if (tiers == null || tiers.isEmpty()) return false;
        Block node = tiers.getOrDefault(ResourceNodesConfig.rollTier(random), tiers.values().iterator().next());
        if (!ResourceNodesConfig.isNodeGloballyEnabled(BuiltInRegistries.BLOCK.getKey(node).toString())) return false;
        return level.setBlock(picked, node.defaultBlockState(), Block.UPDATE_CLIENTS);
    }

    /** Ore block id to its node in each purity: built-in nodes by their ore, custom nodes by their ready block id. */
    static Map<ResourceLocation, Map<ResourceNodeTier, Block>> nodesByOre() {
        if (nodesByOre == null) {
            Map<String, ResourceLocation> customOre = new HashMap<>();
            for (ResourceNodesConfig.CustomNodeConfig c : ResourceNodesConfig.getCustomNodes()) {
                CustomResourceNodeDefinition d = CustomResourceNodeDefinition.fromConfig(c);
                if (d != null) customOre.put("node_custom_" + d.id() + "_", d.readyBlockId());
            }
            Map<ResourceLocation, Map<ResourceNodeTier, Block>> map = new HashMap<>();
            for (DeferredBlock<ResourceNodeBlock> entry : ResourceNodes.REGISTERED_NODES) {
                ResourceNodeBlock node = entry.get();
                String path = entry.getId().getPath();
                String prefix = path.substring(0, path.length() - node.getTier().getSerializedName().length());
                ResourceLocation ore = path.startsWith("node_custom_") ? customOre.get(prefix)
                        : BuiltInRegistries.BLOCK.getKey(node.getOriginalOre());
                if (ore != null) map.computeIfAbsent(ore, k -> new EnumMap<>(ResourceNodeTier.class)).put(node.getTier(), node);
            }
            nodesByOre = map;
        }
        return nodesByOre;
    }
}
