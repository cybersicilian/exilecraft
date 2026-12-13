package com.cybersicilian.exile_core.loot.find;

import com.cybersicilian.exile_core.ExileCore;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * Finds: how loot sits in the world (docs/loot-finds.md; Ian, 2026-12-11). Nothing a structure places is storage:
 * every chest, barrel, shulker box and other loot container a structure places becomes a find, searched per player
 * and take-only, which breaks into its breaker's share and rubble, never into a container. The four looks are
 * {@link FindBlock.Look}; which one a structure gets is {@code world/rewrite/LootHolds}. Finds have no item.
 */
public final class Finds {
    private Finds() {
    }

    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileCore.MODID);
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, ExileCore.MODID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ExileCore.MODID);

    /** One block per look: {@code exile_core:find_crate}, {@code find_sack}, {@code find_urn}, {@code find_coffer}, {@code find_spread}. */
    public static final Map<FindBlock.Look, DeferredBlock<FindBlock>> BLOCK = new EnumMap<>(FindBlock.Look.class);

    static {
        for (FindBlock.Look look : FindBlock.Look.values()) {
            BLOCK.put(look, BLOCKS.registerBlock("find_" + look.id, p -> new FindBlock(look, p),
                    BlockBehaviour.Properties.of().mapColor(look.color).sound(look.sound).strength(2.5f, 1200f)
                            .noOcclusion().pushReaction(PushReaction.BLOCK)));
        }
    }

    public static final Supplier<BlockEntityType<FindBlockEntity>> ENTITY = BLOCK_ENTITIES.register("find",
            () -> BlockEntityType.Builder.of(FindBlockEntity::new,
                    BLOCK.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));

    public static final DeferredHolder<MenuType<?>, MenuType<FindMenu>> MENU =
            MENUS.register("find", () -> new MenuType<>(FindMenu::new, FeatureFlags.VANILLA_SET));

    /** {@code #exile_core:finds/vault_stone}: dressed stone around a chest makes it a coffer (a vault, a crypt). */
    public static final TagKey<Block> VAULT_STONE = tag("finds/vault_stone");
    /** {@code #exile_core:finds/bedding}: wool, carpet, hay and beds around a chest make it a sack (a camp, a hold). */
    public static final TagKey<Block> BEDDING = tag("finds/bedding");
    /** {@code #exile_core:finds/as_coffer}: containers that are always a coffer (shulker boxes, crypt chests). */
    public static final TagKey<Block> AS_COFFER = tag("finds/as_coffer");
    /** {@code #exile_core:finds/as_sack}: containers that are always a sack (baskets, hide sacks). */
    public static final TagKey<Block> AS_SACK = tag("finds/as_sack");
    /** {@code #exile_core:finds/from}: storage a structure places that always becomes a find, loot or not. */
    public static final TagKey<Block> FROM = tag("finds/from");
    /** {@code #exile_core:finds/not_fixtures}: containers a structure may place that stay what they are when empty. */
    public static final TagKey<Block> NOT_FIXTURES = tag("finds/not_fixtures");

    private static TagKey<Block> tag(String path) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path));
    }

    /** The find block of a look. */
    public static FindBlock block(FindBlock.Look look) {
        return BLOCK.get(look).get();
    }

    public static void init(IEventBus modBus) {
        BLOCKS.register(modBus);
        BLOCK_ENTITIES.register(modBus);
        MENUS.register(modBus);
        NeoForge.EVENT_BUS.addListener(Fixtures::onDrops);
        // a chunk reached a player: their own view of every spread in it follows (what they have yet to take; #3324)
        NeoForge.EVENT_BUS.addListener((net.neoforged.neoforge.event.level.ChunkWatchEvent.Sent e) -> {
            for (net.minecraft.world.level.block.entity.BlockEntity be : e.getChunk().getBlockEntities().values()) {
                if (be instanceof FindBlockEntity find && find.spread()) find.show(e.getPlayer());
            }
        });
    }
}
