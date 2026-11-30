package com.cybersicilian.exile_core.inventory;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.inventory.MenuType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/**
 * The pack's inventory ({@link ExileInventoryMenu}): its menu type, the worn pack's rows ({@link PackRows}), and the
 * request the client sends when the inventory key opens it. Creative and spectator players keep vanilla's.
 */
public final class ExileInventory {
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(Registries.MENU, ExileCore.MODID);
    public static final DeferredHolder<MenuType<?>, MenuType<ExileInventoryMenu>> MENU =
            MENUS.register("inventory", () -> IMenuTypeExtension.create(ExileInventoryMenu::new));

    /** The client asks for the inventory (the inventory key, or the accessory mod's own key). */
    public record Open() implements CustomPacketPayload {
        public static final Type<Open> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "open_inventory"));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Open> CODEC = StreamCodec.unit(new Open());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** The client asks for its own open rows sorted ({@link InventorySort}). */
    public record Sort() implements CustomPacketPayload {
        public static final Type<Sort> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "sort_rows"));
        public static final StreamCodec<io.netty.buffer.ByteBuf, Sort> CODEC = StreamCodec.unit(new Sort());

        @Override
        public Type<? extends CustomPacketPayload> type() { return TYPE; }
    }

    /** A worn pack that hosts the inventory in its own menu: opens it and says true, or says false. */
    @FunctionalInterface
    public interface PackHost {
        boolean open(ServerPlayer player, List<AccessorySlots.Place> column);
    }

    private static PackHost host = (player, column) -> false;

    private ExileInventory() {}

    /** Set by the backpack mod's adapter. */
    public static void host(PackHost packHost) {
        host = packHost;
    }

    public static void init(IEventBus modBus) {
        MENUS.register(modBus);
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1")
                .playToServer(Open.TYPE, Open.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) open(player);
                }))
                .playToServer(Sort.TYPE, Sort.CODEC, (msg, ctx) -> ctx.enqueueWork(() -> {
                    if (ctx.player() instanceof ServerPlayer player) InventorySort.ownRows(player);
                })));
    }

    /** Opens the inventory for a survival or adventure player. */
    public static void open(ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return;
        List<AccessorySlots.Place> column = AccessorySlots.column(player);
        if (host.open(player, column)) return;
        player.openMenu(new SimpleMenuProvider((id, inv, p) -> new ExileInventoryMenu(id, inv, column),
                Component.translatable("container.crafting")), buf -> AccessorySlots.Place.LIST.encode(buf, column));
    }
}
