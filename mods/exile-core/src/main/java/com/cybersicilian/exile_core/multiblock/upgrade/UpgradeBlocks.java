package com.cybersicilian.exile_core.multiblock.upgrade;

import com.cybersicilian.exile_core.progress.CreativeSections;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.service.ServiceCore;
import com.cybersicilian.exile_core.multiblock.service.ServicePorts;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's own machine upgrades and machine cores before Oritech's (#2404; docs/plans/multiblock-upgrades.md
 * § Grades): one block per kind per grade act, brass at Act 1, bronze at Act 3 and cobalt at Act 5 (each its age's
 * core material), with Oritech's addons the Act 7 grade. What each does is data ({@code exile/machine_upgrades/
 * grades.json}); these are only the blocks. An upgrade block has Oritech's {@code addon_used} property, so
 * {@link MachineUpgrades#mark} lights it while it counts (a faint glow). The extender comes in one grade: it has no
 * figure to grow. A core is a frame block that sets the machine's reach (quality) and lifts its grade, so a machine
 * built at one act can take a later grade's upgrades.
 */
public final class UpgradeBlocks {
    private UpgradeBlocks() {}

    /** Lit while the upgrade counts on a machine; the same name as Oritech's, which {@link MachineUpgrades#mark} sets. */
    public static final BooleanProperty ADDON_USED = BooleanProperty.create("addon_used");

    /** A grade: its act and the metal that frames it. */
    public record Grade(int act, String metal, MapColor color) {}

    public static final List<Grade> GRADES = List.of(new Grade(1, "brass", MapColor.GOLD),
            new Grade(3, "bronze", MapColor.COLOR_ORANGE), new Grade(5, "cobalt", MapColor.COLOR_BLUE));
    /** The kinds that come in every grade; the extender comes once ({@link #EXTENDER}). */
    public static final List<String> GRADED_KINDS = List.of("speed", "efficiency", "capacity", "processing", "yield");

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final List<DeferredItem<BlockItem>> TAB = new ArrayList<>();
    private static final List<DeferredBlock<ServiceCore>> CORES = new ArrayList<>();
    private static final List<DeferredBlock<UpgradeBlock>> UPGRADES = new ArrayList<>();

    /** An upgrade block that stands against a machine. */
    public static final class UpgradeBlock extends Block {
        public UpgradeBlock(BlockBehaviour.Properties props) {
            super(props);
            registerDefaultState(stateDefinition.any().setValue(ADDON_USED, false));
        }

        @Override
        protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
            b.add(ADDON_USED);
        }
    }

    /** {@code exile_core:<metal>_<kind>_upgrade}. */
    public static String upgradeId(Grade g, String kind) { return g.metal() + "_" + kind + "_upgrade"; }

    /** {@code exile_core:<metal>_machine_core}. */
    public static String coreId(Grade g) { return g.metal() + "_machine_core"; }

    private static DeferredBlock<UpgradeBlock> upgrade(String id, MapColor color) {
        DeferredBlock<UpgradeBlock> block = BLOCKS.registerBlock(id, UpgradeBlock::new, BlockBehaviour.Properties.of()
                .mapColor(color).strength(3.0f, 6.0f).sound(SoundType.METAL).requiresCorrectToolForDrops()
                .lightLevel(s -> s.getValue(ADDON_USED) ? 4 : 0));
        TAB.add(ITEMS.registerSimpleBlockItem(block));
        UPGRADES.add(block);
        return block;
    }

    public static final DeferredBlock<UpgradeBlock> EXTENDER = upgrade("upgrade_extender", MapColor.METAL);

    static {
        for (Grade g : GRADES) {
            for (String kind : GRADED_KINDS) upgrade(upgradeId(g, kind), g.color());
            var core = BLOCKS.registerBlock(coreId(g), ServiceCore::new, BlockBehaviour.Properties.of()
                    .mapColor(g.color()).strength(4.0f, 8.0f).sound(SoundType.METAL).requiresCorrectToolForDrops());
            CORES.add(core);
            TAB.add(ITEMS.registerSimpleBlockItem(core));
        }
    }

    /** Every upgrade block registered here, the extender first. */
    public static List<DeferredBlock<UpgradeBlock>> upgrades() { return Collections.unmodifiableList(UPGRADES); }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener((net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent e) ->
                ServicePorts.register(e, CORES.stream().map(core -> core.get()).toArray(Block[]::new)));
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeSections.MACHINERY) return;
            for (DeferredItem<BlockItem> item : TAB) e.accept(item);
        });
    }
}
