package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_wilderness.world.tread.FloorRoute;
import com.cybersicilian.exile_wilderness.world.tread.TreadFloor;
import com.cybersicilian.exile_wilderness.world.tread.TreadRoutes;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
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
    @Override public boolean canBreatheUnderwater() { return true; }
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
        getOffers().add(new MerchantOffer(RoadsManager.coinCost(18), Optional.empty(), new ItemStack(Items.SEA_PICKLE, 2), 8, 0, 0F));
        getOffers().add(new MerchantOffer(RoadsManager.coinCost(30), Optional.empty(), new ItemStack(Items.PRISMARINE_SHARD, 3), 8, 0, 0F));
        getOffers().add(new MerchantOffer(RoadsManager.coinCost(80), Optional.empty(), new ItemStack(Items.NAUTILUS_SHELL), 2, 0, 0F));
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
