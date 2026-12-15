package com.cybersicilian.terramity.item;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.PortEntities;
import java.util.function.Consumer;
import java.util.function.Supplier;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Plain items the port keeps (block items live in PortBlocks). tools/keep.json "items" lists the same ids. */
public final class PortItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Terramity.MOD_ID);

    /** Shed by fairies now and then; the fairystone's ingredient. */
    public static final DeferredItem<Item> FAIRY_DUST = ITEMS.registerSimpleItem("fairy_dust", new Item.Properties());

    /** Lunar shard rained down by the Moondrill Cannon; four craft into four Moonstone blocks (#3263). */
    public static final DeferredItem<Item> MOONSTONE_ROCK = ITEMS.registerSimpleItem("moonstone_rock", new Item.Properties());

    /** A cave gnome's hat, bought for a diamond: the key that calls Gob at the golden gnome statue. Upstream's id. */
    public static final DeferredItem<Item> RED_GNOME_HAT = ITEMS.registerSimpleItem("red_gnome_hat_helmet",
            new Item.Properties().stacksTo(1));

    public static final DeferredItem<DeferredSpawnEggItem> CAVE_GNOME_EGG =
            egg("cave_gnome_spawn_egg", PortEntities.CAVE_GNOME, 0x0099FF, 0xFF3333);
    public static final DeferredItem<DeferredSpawnEggItem> ROYAL_GNOME_EGG =
            egg("royal_gnome_spawn_egg", PortEntities.ROYAL_GNOME, 0x006600, 0x0099FF);
    public static final DeferredItem<DeferredSpawnEggItem> GOB_EGG = egg("gob_spawn_egg", PortEntities.GOB, 0xCCCC00, 0x336600);

    /** Opens a spire keyhole's door group, or calls the Trial Guardian at its padlock; spent either way. */
    public static final DeferredItem<Item> SPIRE_KEY = ITEMS.registerSimpleItem("spire_key", new Item.Properties().stacksTo(1));
    public static final DeferredItem<DeferredSpawnEggItem> TRIAL_GUARDIAN_EGG =
            egg("trial_guardian_spawn_egg", PortEntities.TRIAL_GUARDIAN, 0x00CCCC, 0x999999);
    public static final DeferredItem<DeferredSpawnEggItem> DUNGEON_EFFIGY_EGG =
            egg("dungeon_effigy_spawn_egg", PortEntities.DUNGEON_EFFIGY, 0xCCCCCC, 0x00FFFF);
    public static final DeferredItem<DeferredSpawnEggItem> DUNGEON_SENTRY_EGG =
            egg("dungeon_sentry_spawn_egg", PortEntities.DUNGEON_SENTRY, 0xCCCCCC, 0x00CCCC);

    public static final DeferredItem<DeferredSpawnEggItem> SUPER_SNIFFER_EGG =
            egg("super_sniffer_spawn_egg", PortEntities.SUPER_SNIFFER, 0x821E21, 0xFFDA31);
    public static final DeferredItem<DeferredSpawnEggItem> ULTRA_SNIFFER_EGG =
            egg("ultra_sniffer_spawn_egg", PortEntities.ULTRA_SNIFFER, 0x821E27, 0x33CCFF);

    private PortItems() {
    }

    private static DeferredItem<DeferredSpawnEggItem> egg(String id, Supplier<? extends EntityType<? extends Mob>> type,
                                                          int primary, int secondary) {
        return ITEMS.register(id, () -> new DeferredSpawnEggItem(type, primary, secondary, new Item.Properties()));
    }

    /** For the creative tab. */
    public static void accept(Consumer<ItemStack> out) {
        ITEMS.getEntries().forEach(holder -> out.accept(new ItemStack(holder.get())));
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
    }
}
