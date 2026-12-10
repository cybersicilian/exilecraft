package com.cybersicilian.exile_legends.raids.invasion;

import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.factions.Factions;
import com.cybersicilian.exile_legends.raids.RaidManager;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * War banners (docs/invasions-and-defense.md, What invasions leave behind; decided by Ian, 2026-11-29; #1909). Every
 * invasion's standard-bearer drops its banner: a black banner named for the invasion and marked with its id. Hung
 * inside a town (placed, wall or standing), it stops the nightly bands of the force whose faction musters that
 * invasion at that town ({@link #stops}); the invasion itself still comes back. One of each kind counts per town.
 * Hung banners are noted when placed and checked again whenever their chunk is loaded, so no world scans. A hung war
 * banner also teaches: within {@link #REVEAL_RADIUS} blocks of it the bestiary shows its invasion's members'
 * weaknesses and resistances, as a mounted trophy does ({@link #revealsNear}, #3191).
 */
public final class WarBanners {
    /** Custom-data key: the invasion a war banner was won from. */
    static final String TAG = "exile_legends_war_banner";

    private WarBanners() {
    }

    /** The war banner of {@code def}: kept on the banner block when hung, back on the item when broken. */
    public static ItemStack stack(InvasionDefinition def) {
        ItemStack s = new ItemStack(Items.BLACK_BANNER);
        CompoundTag tag = new CompoundTag();
        tag.putString(TAG, def.id());
        CustomData.set(DataComponents.CUSTOM_DATA, s, tag);
        s.set(DataComponents.CUSTOM_NAME, Component.translatableWithFallback("item.exile_legends.war_banner",
                "War Banner of %s", def.name()));
        s.set(DataComponents.RARITY, Rarity.UNCOMMON);
        return s;
    }

    /** The invasion a war banner's custom data names, if it is one. */
    static Optional<String> invasion(CustomData data) {
        if (data == null) return Optional.empty();
        CompoundTag t = data.copyTag();
        return t.contains(TAG) ? Optional.of(t.getString(TAG)) : Optional.empty();
    }

    /** The invasion of a war banner hung at {@code be}, if it is one. */
    static Optional<String> hung(BlockEntity be) {
        return be instanceof BannerBlockEntity banner ? invasion(banner.components().get(DataComponents.CUSTOM_DATA))
                : Optional.empty();
    }

    /** A war banner hung inside a town is noted against that town. */
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos pos = event.getPos();
        Optional<String> inv = hung(level.getBlockEntity(pos));
        if (inv.isEmpty()) return;
        SettlementData.get(level.getServer()).townAt(level, pos).ifPresent(t -> {
            InvasionData data = InvasionData.get(level.getServer());
            data.banners.computeIfAbsent(t.settlement.id, u -> new HashMap<>()).put(pos.asLong(), inv.get());
            data.setDirty();
        });
    }

    /**
     * Whether a war banner hung at {@code town} stops the nightly bands of {@code force}: one won from an invasion its
     * faction musters. A noted banner whose chunk is loaded and no longer holds it is forgotten.
     */
    public static boolean stops(MinecraftServer server, UUID town, String force) {
        Optional<String> faction = Factions.INSTANCE.ofForce(force).map(f -> f.id());
        if (faction.isEmpty()) return false;
        InvasionData data = InvasionData.get(server);
        Map<Long, String> hung = data.banners.get(town);
        if (hung == null || hung.isEmpty()) return false;
        ServerLevel level = SettlementData.get(server).town(town).map(t -> RaidManager.level(server, t.dimension)).orElse(null);
        boolean stops = false;
        for (Iterator<Map.Entry<Long, String>> it = hung.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Long, String> e = it.next();
            BlockPos pos = BlockPos.of(e.getKey());
            if (level != null && level.isLoaded(pos) && !hung(level.getBlockEntity(pos)).map(e.getValue()::equals).orElse(false)) {
                it.remove(); // taken down, broken or burnt
                data.setDirty();
                continue;
            }
            if (Factions.INSTANCE.ofInvasion(e.getValue()).map(f -> f.id().equals(faction.get())).orElse(false)) stops = true;
        }
        return stops;
    }

    /** How near a hung war banner a player must stand for the bestiary to show its foes' weaknesses (#3191). */
    public static final int REVEAL_RADIUS = 16;

    /**
     * Whether a war banner hung in a town within {@link #REVEAL_RADIUS} blocks of the player was won from an invasion
     * whose faction counts {@code species} among its members. Installed beside the trophy wards
     * ({@code ExileServices.addWeaknessReveal}), so the bestiary page shows that member's weaknesses while the player
     * stands near and hides them again when they walk away.
     */
    public static boolean revealsNear(ServerPlayer player, ResourceLocation species) {
        MinecraftServer server = player.getServer();
        if (server == null) return false;
        InvasionData data = InvasionData.get(server);
        if (data.banners.isEmpty()) return false;
        ServerLevel here = player.serverLevel();
        String member = species.toString();
        double reach = (double) REVEAL_RADIUS * REVEAL_RADIUS;
        SettlementData towns = SettlementData.get(server);
        for (Map.Entry<UUID, Map<Long, String>> town : data.banners.entrySet()) {
            boolean sameWorld = towns.town(town.getKey()).map(t -> RaidManager.level(server, t.dimension) == here).orElse(false);
            if (!sameWorld) continue;
            for (Map.Entry<Long, String> hung : town.getValue().entrySet()) {
                if (BlockPos.of(hung.getKey()).distToCenterSqr(player.position()) > reach) continue;
                if (Factions.INSTANCE.ofInvasion(hung.getValue()).map(f -> f.members().contains(member)).orElse(false)) return true;
            }
        }
        return false;
    }
}
