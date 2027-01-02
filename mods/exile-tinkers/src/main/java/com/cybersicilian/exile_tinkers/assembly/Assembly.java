package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Putting tools together by hand (Ian, 2026-11-29: "you have to put it all together and part of the quality is how
 * well it all lines up and is assembled"). Tools and weapons are no longer built in the Tinker Station's menu
 * ({@code mixin/ToolBuildingRecipeMixin}); instead:
 * <ol>
 *   <li>Use a part on the top or side of a bench ({@code #exile_tinkers:assembly_benches}: the Tinker Station, the
 *       Tinkers anvils, a crafting stump) to lay it down ({@link AssemblyEvents}); use more parts on it to lay them
 *       beside it. When they make a tool, its ghost shows; use it with an empty hand to turn to another tool the same
 *       parts make.</li>
 *   <li>Strike it with a hammer. The first strike seats the head, wherever the sway had it; each strike after drives it
 *       one step and pushes it away from the side it lands on; the last locks it ({@code Fitting} in the rules
 *       library). The tool pops up.</li>
 *   <li>The tool's grade is half its parts' grades, half the fit ({@code ToolGrade}), and both show on it: a grade
 *       overlay, and a gap or shim at the joint for a loose fit ({@code forge/ForgedTools}).</li>
 * </ol>
 * Sneak-use the laid parts with an empty hand to take them back. One call, {@link #register}.
 */
public final class Assembly {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileTinkers.MODID);

    /** What parts can be laid on to put a tool together. */
    public static final TagKey<Block> BENCHES = TagKey.create(Registries.BLOCK, ExileTinkers.id("assembly_benches"));

    /** Parts laid on a bench, being put together. Never an item. */
    public static final DeferredBlock<AssemblyBlock> ASSEMBLY = BLOCKS.registerBlock("assembly", AssemblyBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(0.2F).sound(SoundType.WOOD)
                    .noOcclusion().noLootTable().pushReaction(PushReaction.DESTROY));
    public static final Supplier<BlockEntityType<AssemblyBlockEntity>> ASSEMBLY_ENTITY =
            BLOCK_ENTITIES.register("assembly",
                    () -> BlockEntityType.Builder.of(AssemblyBlockEntity::new, ASSEMBLY.get()).build(null));

    private Assembly() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        com.cybersicilian.exile_core.skills.OddmentPerks.registerRig(com.cybersicilian.exile_tinkers.station.ToolBrace::rig);
        ToolPlans.register(TrimPlans.INSTANCE);
        ToolPlans.register(com.cybersicilian.exile_tinkers.station.ArrowPlans.INSTANCE);
        ToolPlans.register(com.cybersicilian.exile_tinkers.station.Salvage.INSTANCE);   // salvage is assembly backwards (#2415)
        // High: before the Tinker Station (or a stump) takes the sneak-use.
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, AssemblyEvents::onRightClickBlock);
    }
}
