package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.FoundingCrew;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.TownEvents;
import com.cybersicilian.exile_core.house.Houses;
import com.cybersicilian.exile_core.storage.InventoryLock;
import java.util.Comparator;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.ai.village.poi.PoiManager;
import net.minecraft.world.entity.ai.village.poi.PoiRecord;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BedBlock;

/** A single signed invitation. Find a real cot and quote an exact stack before changing either. */
public final class CampInvitations {
    public static final int RADIUS = 12;
    private static final TagKey<Item> MEALS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath("exile_commons", "commodities/meals"));

    private CampInvitations() {}

    public record Offer(int left, int beds, long bed, String food, boolean space, boolean builder) {
        public boolean ready() { return left > 0 && beds > 0 && !food.isEmpty() && space; }
    }

    public static boolean stands(ServerLevel level, SettlementData.Town town) {
        return town.charteredBy != null && town.dimension.equals(level.dimension().location().toString())
                && level.hasChunkAt(town.center) && level.getBlockState(town.center).is(CommonsRegistries.CHARTER.get())
                && !Settlement.SHUT.test(town.settlement);
    }

    @Nullable
    static BlockPos landing(ServerLevel level, BlockPos center) {
        for (BlockPos pos : BlockPos.withinManhattan(center, 3, 1, 3)) {
            if (pos.equals(center) || !level.hasChunkAt(pos) || !level.getWorldBorder().isWithinBounds(pos)) continue;
            if (level.isEmptyBlock(pos) && level.isEmptyBlock(pos.above())
                    && level.getBlockState(pos.below()).isFaceSturdy(level, pos.below(), Direction.UP)) return pos.immutable();
        }
        return null;
    }

    static boolean spare(ServerLevel level, SettlementData.Town town, BlockPos pos) {
        if (!level.hasChunkAt(pos) || !town.contains(level, pos)) return false;
        var state = level.getBlockState(pos);
        if (!(state.getBlock() instanceof BedBlock) || state.getValue(BedBlock.OCCUPIED)
                || Houses.isHomeBed(level, pos) || !level.isEmptyBlock(pos.above())) return false;
        if (level.players().stream().anyMatch(p -> p.getRespawnDimension() == level.dimension()
                && pos.equals(p.getRespawnPosition()))) return false;
        if (town.settlement.people.stream().anyMatch(p -> p.bed != null && p.bed == pos.asLong())) return false;
        for (var room : town.placedRooms) {
            if (!room.holds(pos)) continue;
            if (room.owner() != null || !room.freeBed()) return false;
            if (!com.cybersicilian.exile_commons.town.RoomVerbs.lodges(
                    com.cybersicilian.exile_commons.room.RoomType.byId(room.type()))
                    && town.settlement.people.stream().anyMatch(p -> p.bed != null && room.holds(BlockPos.of(p.bed)))) return false;
        }
        return true;
    }

    /** A standing Charter can admit one pioneer without property. No cot, stores or equipment are credited. */
    public static boolean pioneer(ServerPlayer player, SettlementData.Town town, long revision) {
        var level = player.serverLevel();
        var s = town.settlement;
        if (!stands(level, town) || !StockOrders.maySign(player, town) || landing(level, town.center) == null) return false;
        var id = UUID.randomUUID();
        if (!s.crew.pioneer(s, id, revision)) return false;
        SettlementData.get(player.server).setDirty();
        TownEvents.arrived(s, s.person(id).orElseThrow());
        return true;
    }

    public static boolean plainMeal(ItemStack stack) {
        return stack.is(MEALS) && stack.getComponentsPatch().isEmpty() && !stack.hasCraftingRemainingItem();
    }

    private static ItemStack ration(ServerPlayer player) {
        var items = player.getInventory().items;
        for (int i = 0; i < items.size(); i++) {
            ItemStack stack = items.get(i);
            if (stack.getCount() >= FoundingCrew.MEALS && plainMeal(stack)
                    && !InventoryLock.isLocked(player, i)) return stack;
        }
        return ItemStack.EMPTY;
    }

    public static Offer quote(ServerPlayer player, SettlementData.Town town) {
        var level = player.serverLevel();
        var s = town.settlement;
        if (!stands(level, town) || !StockOrders.maySign(player, town) || s.crew.remaining(s) == 0)
            return new Offer(0, 0, 0, "", false, false);
        var beds = level.getPoiManager().getInRange(h -> h.is(PoiTypes.HOME), town.center, RADIUS, PoiManager.Occupancy.HAS_SPACE)
                .map(PoiRecord::getPos).filter(p -> spare(level, town, p))
                .sorted(Comparator.<BlockPos>comparingDouble(town.center::distSqr).thenComparingLong(BlockPos::asLong))
                .limit(FoundingCrew.LIMIT).toList();
        var food = ration(player);
        return new Offer(s.crew.remaining(s), beds.size(), beds.isEmpty() ? 0 : beds.getFirst().asLong(),
                food.isEmpty() ? "" : BuiltInRegistries.ITEM.getKey(food.getItem()).toString(),
                landing(level, town.center) != null,
                s.crew.arrivals().isEmpty() && !s.jobs.closed("builder") && s.jobs.posts("builder") == 0);
    }

    /** Must run on the server thread. A stale offer or failed claim consumes nothing. */
    public static boolean invite(ServerPlayer player, SettlementData.Town town, long revision, long bed, String food, boolean builder) {
        var s = town.settlement;
        if (revision != s.crew.revision()) return false;
        var offer = quote(player, town);
        if (!offer.ready() || offer.bed() != bed || !offer.food().equals(food) || offer.builder() != builder) return false;
        var level = player.serverLevel();
        BlockPos at = BlockPos.of(bed);
        var ration = ration(player);
        UUID id = UUID.randomUUID();
        if (level.getPoiManager().take(h -> h.is(PoiTypes.HOME), (h, p) -> p.equals(at), at, 1).isEmpty()) return false;
        if (!s.crew.admit(s, id, bed, revision)) {
            level.getPoiManager().release(at);
            return false;
        }
        ration.shrink(FoundingCrew.MEALS);
        player.getInventory().setChanged();
        if (town.placedRooms.stream().anyMatch(r -> r.freeBed() && r.holds(at))) {
            s.freeBedrooms = Math.max(0, s.freeBedrooms - 1);
            s.freeBeds = Math.max(0, s.freeBeds - 1);
        }
        SettlementData.get(player.server).setDirty();
        TownEvents.arrived(s, s.person(id).orElseThrow());
        return true;
    }
}
