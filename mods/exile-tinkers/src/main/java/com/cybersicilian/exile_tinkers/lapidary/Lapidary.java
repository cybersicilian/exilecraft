package com.cybersicilian.exile_tinkers.lapidary;

import com.cybersicilian.exile.rules.gemcutting.LapGrid;
import com.cybersicilian.exile_core.bestiary.GemStacks;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Gemcutting (#683; docs/gemcutting-and-jewelry.md § "Rough stones" and "The lapidary wheel"): Apotheosis gems come
 * rough and are cut by hand on the lapidary wheel, in place of the Gem Cutting Table's menu. The rule is
 * {@link LapGrid} in {@code libs/exile-rules} (tested); the numbers are data ({@link LapTable}). A gem is read and
 * written through Apotheosis's own components by their codecs (Exile Core's {@link GemStacks}), so nothing here needs
 * Apotheosis's classes. Kept in its own package: one call, {@link #register}.
 */
public final class Lapidary {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileTinkers.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileTinkers.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileTinkers.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileTinkers.MODID);

    /** On a gem cut on the wheel; a gem without it is rough. */
    public static final Supplier<DataComponentType<GemCut>> CUT = COMPONENTS.registerComponentType("cut",
            b -> b.persistent(GemCut.CODEC).networkSynchronized(GemCut.STREAM));
    /** On a rough stone lifted off the wheel part-cut: the work so far. */
    public static final Supplier<DataComponentType<LapGrid.Work>> WORK = COMPONENTS.registerComponentType("lap_work",
            b -> b.persistent(LapWork.CODEC).networkSynchronized(LapWork.STREAM));

    public static final DeferredBlock<LapidaryWheelBlock> WHEEL = BLOCKS.registerBlock("lapidary_wheel",
            LapidaryWheelBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(2.0F)
                    .sound(SoundType.STONE).noOcclusion());
    public static final DeferredItem<BlockItem> WHEEL_ITEM = ITEMS.registerSimpleBlockItem(WHEEL);
    public static final Supplier<BlockEntityType<LapidaryWheelBlockEntity>> WHEEL_ENTITY =
            BLOCK_ENTITIES.register("lapidary_wheel",
                    () -> BlockEntityType.Builder.of(LapidaryWheelBlockEntity::new, WHEEL.get()).build(null));

    private static final ResourceLocation GEM = ResourceLocation.fromNamespaceAndPath(GemStacks.APOTHEOSIS, "gem");
    private static final ResourceLocation DUST = ResourceLocation.fromNamespaceAndPath(GemStacks.APOTHEOSIS, "gem_dust");

    private Lapidary() {
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        GemPowder.register(ITEMS);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(new LapTable()));
    }

    /** Whether {@code stack} is an Apotheosis gem, rough or cut. */
    public static boolean isGem(ItemStack stack) {
        return !stack.isEmpty() && GEM.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    /** Whether {@code stack} is a rough stone: a gem nobody has cut. */
    public static boolean isRough(ItemStack stack) {
        return isGem(stack) && !GemCut.is(stack);
    }

    /** Which gem a stack is ({@code apotheosis:core/warlord}). */
    public static Optional<String> gemId(ItemStack stack) {
        return GemStacks.gem(stack);
    }

    public static Optional<LapGrid.Purity> purity(ItemStack stack) {
        return GemStacks.purity(stack).flatMap(LapGrid.Purity::byId);
    }

    /** A rough stone of {@code gem} at {@code purity}; empty without Apotheosis. */
    public static ItemStack rough(String gem, LapGrid.Purity purity) {
        return GemStacks.stack(gem, purity.id());
    }

    /** {@code gem} at another purity, everything else on it kept. */
    public static ItemStack atPurity(ItemStack gem, LapGrid.Purity purity) {
        ItemStack out = gemId(gem).map(id -> rough(id, purity)).orElse(ItemStack.EMPTY);
        if (out.isEmpty()) {
            return gem.copy();
        }
        ItemStack kept = gem.copy();
        kept.applyComponents(out.getComponentsPatch());
        return kept;
    }

    /** Gem dust: what a shattered stone leaves. Empty without Apotheosis. */
    public static ItemStack dust(int count) {
        return BuiltInRegistries.ITEM.getOptional(DUST).map(i -> new ItemStack(i, count)).orElse(ItemStack.EMPTY);
    }

    static Item dustItem() {
        return BuiltInRegistries.ITEM.getOptional(DUST).orElse(net.minecraft.world.item.Items.AIR);
    }
}
