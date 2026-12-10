package com.cybersicilian.exile_core.compat.astikor;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import com.jusipat.astikorcartsredux.AstikorCartsRedux;
import com.mojang.serialization.Codec;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.properties.WoodType;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The wheelbarrow and the drawn-vehicle backend, loaded only with AstikorCarts (whose drawn-vehicle physics both
 * use). One item for every wood: the wood rides on the stack ({@link #WOOD}), each recipe sets it from its planks,
 * and the barrow takes it when set down. The woods are Astikor's eleven, so a barrow comes in every wood a cart does.
 */
public final class Wheelbarrows {
    public static final String MODID = "astikorcartsredux";
    private static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(Registries.ENTITY_TYPE, ExileCore.MODID);
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(ExileCore.MODID);
    private static final DeferredRegister.DataComponents COMPONENTS =
            DeferredRegister.createDataComponents(Registries.DATA_COMPONENT_TYPE, ExileCore.MODID);

    /** The wood a drawn vehicle is made of, by vanilla wood type name ("spruce", "dark_oak"). */
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<String>> WOOD = COMPONENTS.registerComponentType(
            "vehicle_wood", b -> b.persistent(Codec.STRING).networkSynchronized(ByteBufCodecs.STRING_UTF8));
    public static final DeferredHolder<EntityType<?>, EntityType<WheelbarrowEntity>> ENTITY = ENTITIES.register("wheelbarrow",
            () -> EntityType.Builder.<WheelbarrowEntity>of(WheelbarrowEntity::new, MobCategory.MISC)
                    .sized(1.0F, 0.8F).clientTrackingRange(10).build("wheelbarrow"));
    public static final DeferredItem<WheelbarrowItem> ITEM =
            ITEMS.registerItem("wheelbarrow", WheelbarrowItem::new, new Item.Properties().stacksTo(1));

    private Wheelbarrows() {}

    public static void init(IEventBus modBus) {
        ENTITIES.register(modBus);
        ITEMS.register(modBus);
        COMPONENTS.register(modBus);
        modBus.addListener(Wheelbarrows::tab);
        Vehicles.setBackend(new AstikorVehicles());
        net.neoforged.neoforge.common.NeoForge.EVENT_BUS.addListener(CartControls::onInteract);   // use the cart itself, Eco's way
        modBus.addListener((net.neoforged.neoforge.event.RegisterGameTestsEvent e) -> e.register(CartHaulGameTest.class));   // #912
        if (FMLEnvironment.dist == Dist.CLIENT) com.cybersicilian.exile_core.compat.astikor.client.WheelbarrowClient.init(modBus);
    }

    /** A wheelbarrow of this wood. */
    public static ItemStack stack(WoodType wood) {
        ItemStack stack = new ItemStack(ITEM.get());
        stack.set(WOOD.get(), wood.name());
        return stack;
    }

    /** The stack's wood; oak when none is set. */
    public static WoodType wood(ItemStack stack) {
        String name = stack.getOrDefault(WOOD.get(), WoodType.OAK.name());
        return WoodType.values().filter(w -> w.name().equals(name)).findFirst().orElse(WoodType.OAK);
    }

    private static void tab(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.TOOLS_AND_UTILITIES) return;
        for (WoodType wood : AstikorCartsRedux.VANILLA_WOOD_TYPES) event.accept(stack(wood));
    }
}
