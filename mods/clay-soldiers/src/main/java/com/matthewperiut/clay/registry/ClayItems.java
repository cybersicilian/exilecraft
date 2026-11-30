package com.matthewperiut.clay.registry;

import com.matthewperiut.clay.ClayMod;
import com.matthewperiut.clay.entity.horse.HorseKind;
import com.matthewperiut.clay.entity.soldier.SoldierColour;
import com.matthewperiut.clay.item.DisruptorDispenserBehavior;
import com.matthewperiut.clay.item.DisruptorItem;
import com.matthewperiut.clay.item.DollDispenserBehavior;
import com.matthewperiut.clay.item.SpawnDollItem;
import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/** Doll items, the brick (burnt) dolls, the three disruptors, the two creative tabs and the dispenser behaviours. */
public final class ClayItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ClayMod.MOD_ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, ClayMod.MOD_ID);

    public static final DeferredItem<Item> BRICK_SOLDIER = ITEMS.register("soldier/brick", () -> new Item(misc()));
    public static final Map<SoldierColour, DeferredItem<SpawnDollItem>> SOLDIERS;
    public static final DeferredItem<Item> BRICK_HORSE = ITEMS.register("horse/brick", () -> new Item(misc()));
    /** One item per {@link HorseKind#ownsItem()} kind; the dirt item also places grass, mycelium and snow horses. */
    public static final Map<HorseKind, DeferredItem<SpawnDollItem>> HORSES;

    public static final DeferredItem<DisruptorItem> CLAY_DISRUPTOR =
            ITEMS.register("disruptor/clay", () -> new DisruptorItem(new Item.Properties().durability(32), false));
    public static final DeferredItem<DisruptorItem> TERRACOTTA_DISRUPTOR =
            ITEMS.register("disruptor/terracotta", () -> new DisruptorItem(new Item.Properties().durability(128), false));
    public static final DeferredItem<DisruptorItem> OBSIDIAN_DISRUPTOR =
            ITEMS.register("disruptor/obsidian", () -> new DisruptorItem(new Item.Properties().stacksTo(1), true));

    static {
        Map<SoldierColour, DeferredItem<SpawnDollItem>> soldiers = new EnumMap<>(SoldierColour.class);
        for (SoldierColour colour : SoldierColour.values()) {
            soldiers.put(colour, ITEMS.register(colour.registryPath(),
                    () -> new SpawnDollItem(() -> List.of(ClayEntities.soldier(colour)), dolls())));
        }
        SOLDIERS = Collections.unmodifiableMap(soldiers);

        Map<HorseKind, DeferredItem<SpawnDollItem>> horses = new EnumMap<>(HorseKind.class);
        for (HorseKind kind : HorseKind.values()) {
            if (kind.ownsItem()) {
                horses.put(kind, ITEMS.register(kind.itemPath(), () -> new SpawnDollItem(() -> horsesPlacedBy(kind), dolls())));
            }
        }
        HORSES = Collections.unmodifiableMap(horses);
    }

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> DOLLS_TAB = TABS.register("clay_group", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ClayMod.MOD_ID + ".clay_group"))
                    .icon(() -> new ItemStack(SOLDIERS.get(SoldierColour.CLAY).get()))
                    .displayItems((params, out) -> {
                        SOLDIERS.values().forEach(item -> out.accept(item.get()));
                        HORSES.values().forEach(item -> out.accept(item.get()));
                    })
                    .build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MISC_TAB = TABS.register("clay_misc_group", () ->
            CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup." + ClayMod.MOD_ID + ".clay_misc_group"))
                    .icon(() -> new ItemStack(SOLDIERS.get(SoldierColour.CLAY).get()))
                    .displayItems((params, out) -> {
                        out.accept(BRICK_SOLDIER.get());
                        out.accept(BRICK_HORSE.get());
                        out.accept(CLAY_DISRUPTOR.get());
                        out.accept(TERRACOTTA_DISRUPTOR.get());
                        out.accept(OBSIDIAN_DISRUPTOR.get());
                    })
                    .build());

    private ClayItems() {
    }

    public static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        TABS.register(modBus);
        modBus.addListener(ClayItems::commonSetup);
    }

    private static void commonSetup(FMLCommonSetupEvent event) {
        event.enqueueWork(() -> {
            DollDispenserBehavior dolls = new DollDispenserBehavior();
            SOLDIERS.values().forEach(item -> DispenserBlock.registerBehavior(item.get(), dolls));
            HORSES.values().forEach(item -> DispenserBlock.registerBehavior(item.get(), dolls));
            DisruptorDispenserBehavior disruptor = new DisruptorDispenserBehavior();
            DispenserBlock.registerBehavior(CLAY_DISRUPTOR.get(), disruptor);
            DispenserBlock.registerBehavior(TERRACOTTA_DISRUPTOR.get(), disruptor);
            DispenserBlock.registerBehavior(OBSIDIAN_DISRUPTOR.get(), disruptor);
        });
    }

    private static List<EntityType<?>> horsesPlacedBy(HorseKind itemKind) {
        List<EntityType<?>> types = new ArrayList<>();
        for (HorseKind kind : HorseKind.values()) {
            if (kind.itemPath().equals(itemKind.itemPath())) {
                types.add(ClayEntities.horse(kind));
            }
        }
        return types;
    }

    private static Item.Properties dolls() {
        return new Item.Properties().stacksTo(16);
    }

    private static Item.Properties misc() {
        return new Item.Properties().fireResistant().stacksTo(16);
    }
}
