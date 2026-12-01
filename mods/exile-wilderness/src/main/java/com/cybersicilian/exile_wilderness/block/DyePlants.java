package com.cybersicilian.exile_wilderness.block;

import com.cybersicilian.exile_wilderness.ExileWilderness;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.BushBlock;
import net.minecraft.world.level.block.FlowerPotBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

/**
 * The eighteen rare dye plants (docs/dyes.md, "Rare dye plants", #1536) and cochineal (#1533). Each plant is one block
 * that drops itself, plus its potted form: no crop, seeds or growth. It roots only on its block tag
 * {@code exile_wilderness:dye_plant_ground/<id>} and grows in rare patches in the biomes of
 * {@code exile_wilderness:dye_plant/<id>}; tools/gen_dye_plants.py writes both, with the models, loot and worldgen,
 * from docs/progression/dyes.json, whose ids these are. Shares {@link WildBlocks}' registers.
 */
public final class DyePlants {
    /** dyes.json's rare_plants, in its order. */
    private static final String[] IDS = {"pearlrush", "gildleaf", "four_oclock", "wispbell", "nightsedge", "prismheath",
            "duskthorn", "mirage_lily", "dunebell", "weepwort", "ochrebloom", "rimebloom", "brimstone_thistle", "ghostbriar",
            "nightglory", "ashpetal", "soulwick", "starwort"};

    public static final Map<String, DeferredBlock<PlantBlock>> PLANTS = new LinkedHashMap<>();
    public static final Map<String, DeferredBlock<FlowerPotBlock>> POTTED = new LinkedHashMap<>();

    /** Scale insects brushed off Blooming Nature's prickly pear (a loot modifier): the red dyestuff, carmine. */
    public static final DeferredItem<Item> COCHINEAL = WildBlocks.ITEMS.registerSimpleItem("cochineal");

    static {
        for (String id : IDS) {
            int light = light(id);
            TagKey<Block> ground = TagKey.create(Registries.BLOCK, ExileWilderness.id("dye_plant_ground/" + id));
            DeferredBlock<PlantBlock> plant = WildBlocks.BLOCKS.register(id, () -> new PlantBlock(ground,
                    BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().sound(SoundType.GRASS)
                            .lightLevel(s -> light).offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY)));
            WildBlocks.ITEMS.registerSimpleBlockItem(plant);
            PLANTS.put(id, plant);
            POTTED.put(id, WildBlocks.BLOCKS.register("potted_" + id, () -> new FlowerPotBlock(
                    () -> (FlowerPotBlock) Blocks.FLOWER_POT, plant,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.FLOWER_POT).lightLevel(s -> light))));
        }
    }

    /** The glowing ones give a little light. */
    private static int light(String id) {
        return switch (id) {
            case "wispbell" -> 5;
            case "nightsedge" -> 3;
            case "ashpetal" -> 7;
            case "soulwick", "starwort" -> 6;
            default -> 0;
        };
    }

    /** Lets the empty flower pot take each plant (common setup, on the main thread). */
    public static void registerPots() {
        POTTED.forEach((id, pot) -> ((FlowerPotBlock) Blocks.FLOWER_POT).addPlant(ExileWilderness.id(id), pot));
    }

    /** Loads this class, so its blocks and items join WildBlocks' registers before they are registered. */
    public static void bootstrap() {
    }

    /** A rare plant: a flower-sized bush that survives only on its own ground tag. */
    public static final class PlantBlock extends BushBlock {
        public static final MapCodec<PlantBlock> CODEC = RecordCodecBuilder.mapCodec(i -> i.group(
                TagKey.codec(Registries.BLOCK).fieldOf("ground").forGetter((PlantBlock b) -> b.ground),
                propertiesCodec()).apply(i, PlantBlock::new));
        private static final VoxelShape SHAPE = box(3.0, 0.0, 3.0, 13.0, 13.0, 13.0);
        private final TagKey<Block> ground;

        public PlantBlock(TagKey<Block> ground, Properties properties) {
            super(properties);
            this.ground = ground;
        }

        @Override
        protected MapCodec<PlantBlock> codec() {
            return CODEC;
        }

        public TagKey<Block> ground() {
            return ground;
        }

        @Override
        protected boolean mayPlaceOn(BlockState state, BlockGetter level, BlockPos pos) {
            return state.is(ground);
        }

        @Override
        protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
            Vec3 offset = state.getOffset(level, pos);
            return SHAPE.move(offset.x, offset.y, offset.z);
        }
    }

    private DyePlants() {
    }
}
