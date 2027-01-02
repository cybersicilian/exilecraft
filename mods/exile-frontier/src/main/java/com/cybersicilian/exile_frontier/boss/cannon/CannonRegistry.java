package com.cybersicilian.exile_frontier.boss.cannon;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import com.cybersicilian.exile_frontier.registry.LoreItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The Stellar Cannon's working parts (#1962, docs/stellar-cannon.md): the frame built from the three war engines'
 * cores, which sits on the crown, holds the Starlit Lens and fires; the four Reach keys the chargers take; and the
 * star-matter tag that wakes a charger. The chargers themselves are the lodestone cradles Exile Wilderness lays on the
 * crown ({@link CannonChargers}); no block of ours replaces them. Kept apart from {@code FrontierRegistries}, as the
 * bosses' registers are; {@code ExileFrontier} calls {@link #register}.
 */
public final class CannonRegistry {
    static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(ExileFrontier.MOD_ID);
    static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileFrontier.MOD_ID);

    /** Star matter (CelesTech's materia estelar, broken from stars by the Portable Stellar Cannon) wakes a charger. */
    public static final TagKey<Item> STAR_MATTER = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "star_matter"));
    /** The Starlit Lens (#2284, the Reaches' lane registers it): set in the frame before the Cannon can fire. */
    public static final ResourceLocation STARLIT_LENS = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "starlit_lens");

    /** The Cannon's frame: the three cores in a tungsten cage. Placed on the crown it is the gun's firing seat. */
    public static final DeferredBlock<CannonFrameBlock> CANNON_FRAME = BLOCKS.register("cannon_frame",
            () -> new CannonFrameBlock(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_CYAN)
                    .strength(50.0F, 1200.0F).sound(SoundType.HEAVY_CORE).lightLevel(s ->
                            s.getValue(CannonFrameBlock.LENS) ? 15 : 4)));
    public static final DeferredItem<BlockItem> CANNON_FRAME_ITEM = ITEMS.registerSimpleBlockItem(CANNON_FRAME,
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());

    public static final DeferredItem<Item> INFINITE_POTENTIAL = ITEMS.registerSimpleItem("infinite_potential",
            new Item.Properties().rarity(Rarity.EPIC).fireResistant());

    /** The four keys, by {@link CannonKey}. */
    public static final Map<CannonKey, DeferredItem<Item>> KEYS = keys();
    public static final DeferredItem<Item> KEY_OF_MOTION = KEYS.get(CannonKey.MOTION);
    public static final DeferredItem<Item> KEY_OF_HEAT = KEYS.get(CannonKey.HEAT);
    public static final DeferredItem<Item> KEY_OF_CURRENT = KEYS.get(CannonKey.CURRENT);
    public static final DeferredItem<Item> KEY_OF_LIGHT = KEYS.get(CannonKey.LIGHT);

    private CannonRegistry() {
    }

    private static Map<CannonKey, DeferredItem<Item>> keys() {
        Map<CannonKey, DeferredItem<Item>> out = new EnumMap<>(CannonKey.class);
        for (CannonKey k : CannonKey.values()) {
            out.put(k, ITEMS.registerItem(k.path(), LoreItem::new,
                    new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
        }
        return Map.copyOf(out);
    }

    public static void register(IEventBus modBus) {
        BLOCKS.register(modBus);
        ITEMS.register(modBus);
        modBus.addListener(CannonRegistry::tab);
        modBus.addListener(CannonFeed::register);
        NeoForge.EVENT_BUS.register(CannonChargers.class);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTab() != FrontierRegistries.TAB.get()) return;
        event.accept(CANNON_FRAME_ITEM.get());
        event.accept(INFINITE_POTENTIAL.get());
        for (CannonKey k : CannonKey.values()) {
            event.accept(KEYS.get(k).get());
        }
    }
}
