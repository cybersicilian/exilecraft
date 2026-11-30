package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crafting.client.CraftingClient;
import com.mojang.serialization.Codec;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Crafting at Act 0 (design: Crafting, The grid; issue #20): your own grid shrinks to one cell, a log in it makes a
 * crafting stump, and the stump's 2x2 grows to 3x3 a coin-bought cell at a time. Recipes are assigned to stations by
 * data ({@link StationAssignments}), and the recipe-card rack crafts from storage in reach ({@link RecipeRack}).
 * Registered from ExileCore's constructor with one call.
 */
public final class CraftingRegistry {
    private CraftingRegistry() {}

    /**
     * Every wood with a stump (logical completion): vanilla's eleven, then the pack's own. A stump block is registered
     * even when the wood's mod is absent; its recipe carries a mod_loaded condition. Third-party woods: #20 follow-up.
     */
    public static final List<String> WOODS = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove",
            "cherry", "crimson", "warped", "bamboo", "redwood");

    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    public static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** A stump's owned cells (a {@link com.cybersicilian.exile.rules.CraftGrid} bit set), kept on the item when broken. */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<Long>> CELLS =
            COMPONENTS.registerComponentType("craft_cells", b -> b.persistent(Codec.LONG).networkSynchronized(ByteBufCodecs.VAR_LONG));

    public static final Map<String, DeferredBlock<CraftingStumpBlock>> STUMPS = new LinkedHashMap<>();
    public static final Map<String, DeferredItem<BlockItem>> STUMP_ITEMS = new LinkedHashMap<>();

    static {
        for (String wood : WOODS) {
            SoundType sound = switch (wood) {
                case "crimson", "warped" -> SoundType.NETHER_WOOD;
                case "bamboo" -> SoundType.BAMBOO_WOOD;
                default -> SoundType.WOOD;
            };
            DeferredBlock<CraftingStumpBlock> block = BLOCKS.registerBlock(wood + "_crafting_stump", CraftingStumpBlock::new,
                    BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(sound).noOcclusion());
            STUMPS.put(wood, block);
            STUMP_ITEMS.put(wood, ITEMS.registerSimpleBlockItem(block));
        }
    }

    /**
     * The kitchen's prep table (food tab: Building a kitchen): the stump's grid on a butcher's block, working by the
     * {@code exile_core:prep_table} station file, which claims every dish recipe, trains Cooking and stamps each dish.
     * It is the kitchen's {@code prep} appliance, and the surface the cook's hand tools work on ({@code food/kitchen/Handwork}).
     */
    public static final DeferredBlock<CraftingStumpBlock> PREP_TABLE = BLOCKS.registerBlock("prep_table",
            p -> new CraftingStumpBlock(p, StationAssignments.PREP),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0f).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> PREP_TABLE_ITEM = ITEMS.registerSimpleBlockItem(PREP_TABLE);

    public static final Supplier<BlockEntityType<CraftingStumpBlockEntity>> STUMP_BE = BLOCK_ENTITIES.register("crafting_stump",
            () -> BlockEntityType.Builder.of(CraftingStumpBlockEntity::new, java.util.stream.Stream.concat(
                    STUMPS.values().stream().map(DeferredBlock::get), java.util.stream.Stream.of(PREP_TABLE.get()))
                    .toArray(Block[]::new)).build(null));

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener((BuildCreativeModeTabContentsEvent e) -> {
            if (e.getTabKey() != CreativeModeTabs.FUNCTIONAL_BLOCKS) return;
            for (DeferredItem<BlockItem> item : STUMP_ITEMS.values()) e.accept(item.get());
            e.accept(PREP_TABLE_ITEM.get());
        });
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToClient(RackPayloads.Cards.TYPE, RackPayloads.Cards.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> CraftingClient.openRack(msg)))
                .playToServer(RackPayloads.Pick.TYPE, RackPayloads.Pick.CODEC,
                        (msg, ctx) -> ctx.enqueueWork(() -> {
                            if (ctx.player() instanceof ServerPlayer sp) RecipeRack.pick(sp, msg);
                        })));
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> { e.register(RecipeRackGameTest.class); e.register(com.cybersicilian.exile_core.crafting.rules.RecipeRulesGameTest.class); });
        NeoForge.EVENT_BUS.register(new CraftingEvents());
        NeoForge.EVENT_BUS.register(new CraftingTableIngredients());
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> e.addListener(StationAssignments.INSTANCE));
        if (FMLEnvironment.dist == Dist.CLIENT) CraftingClient.init(modBus);
    }
}
