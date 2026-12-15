package com.cybersicilian.exile.compat.trains;

import com.cybersicilian.exile.compat.ExileCompat;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;
import systems.alexander.bellsandwhistles.block.custom.MetalBogieStepsBlock;
import systems.alexander.bellsandwhistles.block.custom.MetalGrabRailsBlock;
import systems.alexander.bellsandwhistles.block.custom.PilotBlock;

/**
 * Bells & Whistles' metal train parts in every pack metal it lacks (#958): the pilot (cowcatcher), the bogie steps and
 * the grab bars, its own block classes and properties (its {@code ModBlocks}) on textures recoloured to each metal's
 * ramp, recipes as its copper ones with the metal's tags. Its door steps are cut (Train Parts' steps), so not made here.
 */
public final class MetalTrainParts {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCompat.MOD_ID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCompat.MOD_ID);
    /** Each part's block name suffix and its block, as Bells & Whistles builds its copper one. */
    private static final List<Part> PARTS = List.of(
            new Part("pilot", () -> new PilotBlock(BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK).noOcclusion())),
            new Part("bogie_steps", () -> new MetalBogieStepsBlock(ladder())),
            new Part("grab_rails", () -> new MetalGrabRailsBlock(ladder())));
    static final List<DeferredBlock<Block>> REGISTERED = new ArrayList<>();

    private record Part(String suffix, Supplier<Block> make) {}

    private MetalTrainParts() {}

    public static void install(IEventBus modBus, List<TrainPartsTable.Metal> metals) {
        for (TrainPartsTable.Metal metal : metals) {
            for (Part part : PARTS) {
                String name = metal.metal() + "_" + part.suffix();
                DeferredBlock<Block> block = BLOCKS.register(name, part.make());
                ITEMS.registerSimpleBlockItem(block);
                REGISTERED.add(block);
            }
        }
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        TrainTabs.after(modBus, ResourceLocation.fromNamespaceAndPath("bellsandwhistles", "copper_pilot"), REGISTERED);
    }

    private static BlockBehaviour.Properties ladder() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.LADDER).sound(SoundType.METAL).noOcclusion();
    }
}
