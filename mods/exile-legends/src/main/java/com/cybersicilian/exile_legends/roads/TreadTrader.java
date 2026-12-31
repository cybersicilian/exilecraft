package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.resident.StockActs;
import com.cybersicilian.exile_wilderness.world.tread.FloorRoute;
import com.cybersicilian.exile_wilderness.world.tread.TreadFloor;
import com.cybersicilian.exile_wilderness.world.tread.TreadRoutes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/** One persistent travelling merchant per Tread road, with finite saved offers. */
public final class TreadTrader extends TravelerEntity {
    private BlockPos from, to;
    private int waypoint;
    private boolean reverse;

    public TreadTrader(EntityType<? extends TreadTrader> type, Level level) {
        super(type, level);
        setNoGravity(true);
    }

    void bind(TreadRoutes.Road road) { from = road.from(); to = road.to(); waypoint = 0; }
    @Override protected void registerGoals() {} // movement is constrained to validated floor points
    @Override public boolean isPushedByFluid() { return false; }

    @Override protected void customServerAiStep() {
        if (!(level() instanceof ServerLevel level) || from == null || to == null || isTrading()) {
            setDeltaMovement(Vec3.ZERO); return;
        }
        Optional<List<BlockPos>> route = TreadRoutes.get(level).route(reverse ? to : from, reverse ? from : to);
        if (route.isEmpty() || route.get().isEmpty()) { setDeltaMovement(Vec3.ZERO); return; }
        List<BlockPos> points = route.get();
        waypoint = Math.max(0, Math.min(waypoint, points.size() - 1));
        BlockPos target = points.get(waypoint);
        BlockPos previous = points.get(Math.max(0, waypoint - 1));
        TreadFloor floor = new TreadFloor(level, Integer.MIN_VALUE, Integer.MAX_VALUE, Integer.MIN_VALUE, Integer.MAX_VALUE);
        if (floor.check(point(previous), point(target)) != FloorRoute.Cell.OPEN) { setDeltaMovement(Vec3.ZERO); return; }
        double dx = target.getX() + 0.5 - getX(), dy = target.getY() - getY(), dz = target.getZ() + 0.5 - getZ();
        double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (distance < 0.45) {
            if (++waypoint >= points.size()) { reverse = !reverse; waypoint = 0; }
            setDeltaMovement(Vec3.ZERO);
        } else {
            double speed = Math.min(0.08, distance);
            setDeltaMovement(dx / distance * speed, dy / distance * speed, dz / distance * speed);
        }
    }

    private static FloorRoute.Point point(BlockPos p) { return new FloorRoute.Point(p.getX(), p.getY(), p.getZ()); }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading()) return InteractionResult.PASS;
        if (!level().isClientSide && hand == InteractionHand.MAIN_HAND && !getOffers().isEmpty()) {
            setTradingPlayer(player);
            openTradingScreen(player, getDisplayName(), 1);
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override protected void updateTrades() {
        // One saved stock per trader. Only coastal supplies any traveller can use, never a buyer's personal tier.
        supply("bait", 18, 4, 8);
        supply("net", 30, 1, 8);
        supply("line", 60, 1, 2);
    }

    private void supply(String slot, long price, int count, int uses) {
        var tag = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_legends", "tread/" + slot));
        for (var item : BuiltInRegistries.ITEM.getTagOrEmpty(tag)) {
            if (!StockActs.open(item.value(), 0)) continue;
            getOffers().add(new MerchantOffer(RoadsManager.coinCost(price), Optional.empty(),
                    new ItemStack(item.value(), count), uses, 0, 0F));
            return;
        }
    }

    @Override protected void rewardTradeXp(MerchantOffer offer) {} // no vanilla XP

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (from != null && to != null) { tag.putLong("TreadFrom", from.asLong()); tag.putLong("TreadTo", to.asLong()); }
        tag.putInt("TreadWaypoint", waypoint); tag.putBoolean("TreadReverse", reverse);
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("TreadFrom") && tag.contains("TreadTo")) {
            from = BlockPos.of(tag.getLong("TreadFrom")); to = BlockPos.of(tag.getLong("TreadTo"));
        }
        waypoint = tag.getInt("TreadWaypoint"); reverse = tag.getBoolean("TreadReverse");
        setNoGravity(true);
    }
}
