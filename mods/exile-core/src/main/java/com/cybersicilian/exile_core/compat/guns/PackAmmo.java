package com.cybersicilian.exile_core.compat.guns;

import com.cybersicilian.exile.rules.ChargeCell;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gear.ChargeCells;
import com.cybersicilian.exile_core.inventory.PackRows;
import com.cybersicilian.exile_core.net.ToClient;
import com.nukateam.ntgl.common.data.WeaponData;
import com.nukateam.ntgl.common.foundation.item.WeaponItem;
import com.nukateam.ntgl.common.util.util.InventoryUtil;
import com.nukateam.ntgl.common.util.util.WeaponStateHelper;
import io.redspace.irons_artifice.item.BulletContainerItem;
import io.redspace.irons_artifice.item.GunItem;
import io.redspace.irons_artifice.utils.IronsArtificeTags;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.ToIntFunction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModList;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** PackRows is server-only. Send just the matching round counts, even when the pack menu is closed. */
@EventBusSubscriber(modid = ExileCore.MODID)
public final class PackAmmo {
    private static final boolean IRONS = ModList.get().isLoaded("irons_artifice");
    private static final boolean NTGL = ModList.get().isLoaded("ntgl");
    private static final Map<ServerPlayer, Counts> SENT = new WeakHashMap<>();
    private static final Map<Player, Counts> RECEIVED = new WeakHashMap<>();
    public static final ResourceLocation BULLETS = id("bullets"), CELLS = id("charge_cell");
    private static final ResourceLocation NONE = id("none");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path);
    }

    private record Counts(ResourceLocation main, int first, ResourceLocation off, int second)
            implements CustomPacketPayload {
        static final Type<Counts> TYPE = new Type<>(id("pack_ammo"));
        static final StreamCodec<FriendlyByteBuf, Counts> CODEC = StreamCodec.of((b, v) -> {
            b.writeResourceLocation(v.main);
            b.writeVarInt(v.first);
            b.writeResourceLocation(v.off);
            b.writeVarInt(v.second);
        }, b -> new Counts(b.readResourceLocation(), b.readVarInt(), b.readResourceLocation(), b.readVarInt()));
        @Override public Type<Counts> type() { return TYPE; }
    }

    @EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Network {
        @SubscribeEvent
        public static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(Counts.TYPE, Counts.CODEC,
                    (msg, ctx) -> ctx.enqueueWork(() -> RECEIVED.put(ctx.player(), msg)));
        }
    }

    public static int stored(Player player, ResourceLocation ammo) {
        Counts v = RECEIVED.get(player);
        if (v == null) return 0;
        return ammo.equals(v.main) ? v.first : ammo.equals(v.off) ? v.second : 0;
    }

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || p.tickCount % 5 != 0) return;
        Filter first = filter(p, p.getMainHandItem());
        Filter second = filter(p, p.getOffhandItem());
        if (first == null && second == null) {
            SENT.remove(p);
            return;
        }
        IItemHandler pack = PackRows.of(p);
        Counts counts = new Counts(first == null ? NONE : first.id, count(pack, first),
                second == null ? NONE : second.id, count(pack, second));
        if (!counts.equals(SENT.get(p)) && ToClient.send(p, counts)) SENT.put(p, counts);
    }

    private record Filter(ResourceLocation id, ToIntFunction<ItemStack> rounds) {}

    private static int count(IItemHandler pack, Filter filter) {
        if (pack == null || filter == null) return 0;
        int sum = 0;
        for (int i = 0; i < pack.getSlots(); i++) {
            ItemStack stack = pack.getStackInSlot(i);
            if (!stack.isEmpty()) sum += filter.rounds.applyAsInt(stack);
        }
        return sum;
    }

    private static Filter filter(ServerPlayer player, ItemStack gun) {
        if (gun.isEmpty()) return null;
        if (IRONS && Iron.matches(gun)) return ChargeCells.firesCells(gun)
                ? new Filter(CELLS, s -> ChargeCell.rounds(ChargeCells.charge(s)))
                : new Filter(BULLETS, Iron::rounds);
        return NTGL ? Create.filter(player, gun) : null;
    }

    private static class Iron {
        static boolean matches(ItemStack gun) { return gun.getItem() instanceof GunItem; }
        static int rounds(ItemStack stack) {
            if (stack.getItem() instanceof BulletContainerItem) return BulletContainerItem.count(stack);
            return stack.is(IronsArtificeTags.AMMO) ? stack.getCount() : 0;
        }
    }

    private static class Create {
        static Filter filter(ServerPlayer player, ItemStack gun) {
            if (!(gun.getItem() instanceof WeaponItem)) return null;
            var data = new WeaponData(gun, player);
            var ammo = WeaponStateHelper.getCurrentAmmo(data);
            if (ammo == null || WeaponStateHelper.isAmmoIgnored(data)) return null;
            return new Filter(ammo.getId(), s -> InventoryUtil.isAmmo(s, ammo) ? ammo.getValue(s) * s.getCount() : 0);
        }
    }
}
