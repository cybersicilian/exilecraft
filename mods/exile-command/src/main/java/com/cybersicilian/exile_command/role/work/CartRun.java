package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.work.goal.WorkGoal;
import com.cybersicilian.exile_command.compat.CommonsDistricts;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CommonsVehicles;
import com.cybersicilian.exile_command.role.Task;
import com.cybersicilian.exile_core.vehicle.VehicleKind;
import com.cybersicilian.exile_core.vehicle.Vehicles;
import java.util.Comparator;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.ModList;

/**
 * Townsfolk drawing hand carts and supply carts from the town yard inside {@link Hand}'s work loop (#1859, #2490 M6):
 * <ul>
 *   <li>{@code hand_cart}: fetches a free yard {@link VehicleKind#HAND_CART}, hauls it between the yard/market and a
 *       work site (or the town centre), lingers briefly, and wheels it back to its yard before unhitching.</li>
 *   <li>{@code supply_cart}: fetches a free yard {@link VehicleKind#SUPPLY_CART} and a tame town draft horse/donkey,
 *       hitches the cart to the draft animal, drives it along the road to a linked neighbour town, lingers briefly,
 *       and brings it home to the yard.</li>
 * </ul>
 * Kept lean: no cart is stocked with items a player could take for free.
 */
public final class CartRun extends Work {
    public static final String HAND_CART = "hand_cart";
    public static final String SUPPLY_CART = "supply_cart";
    private static final double SEARCH = 40.0;
    private static final double HITCH_REACH = 3.0;
    private static final double STOP_REACH = 4.0;
    private static final double TEAM_SPEED = 1.05;

    private enum Phase { FETCH, DELIVER, LINGER, RETURN }

    @Nullable private WorkGoal goal;
    private Phase phase = Phase.FETCH;
    private boolean supply;
    @Nullable private UUID cartId;
    @Nullable private UUID draftId;
    @Nullable private BlockPos yardPos;
    @Nullable private BlockPos destPos;
    private int linger;

    CartRun(PathfinderMob mob) {
        super(mob);
    }

    void use(WorkGoal goal) {
        this.goal = goal;
    }

    @Override
    protected boolean hops() {
        return true;
    }

    @Override
    public boolean find() {
        clearState();
        if (goal == null || !Vehicles.available() || !ModList.get().isLoaded("exile_commons")) return false;
        ServerLevel level = (ServerLevel) mob.level();
        if (!CommonsRoles.workPhase(level, mob)) return false;
        if (Vehicles.drawing(mob).isPresent()) return false;

        supply = SUPPLY_CART.equals(goal.place());
        VehicleKind kind = supply ? VehicleKind.SUPPLY_CART : VehicleKind.HAND_CART;
        Optional<Entity> cart = CommonsVehicles.findYardVehicle(level, mob, kind, SEARCH);
        if (cart.isEmpty()) return false;

        Optional<BlockPos> dest = destination(level, cart.get().blockPosition(), supply);
        if (dest.isEmpty()) return false;

        if (supply) {
            Optional<AbstractHorse> draft = CommonsVehicles.findDraftAnimal(level, cart.get(), SEARCH);
            if (draft.isEmpty()) return false;
            draftId = draft.get().getUUID();
        }
        cartId = cart.get().getUUID();
        yardPos = CommonsVehicles.yardOf(cart.get()).orElse(cart.get().blockPosition());
        destPos = dest.get();
        phase = Phase.FETCH;
        linger = Math.max(40, goal.lingerTicks());
        stuckAfter(Math.max(goal.stuckTicks(), 300));
        return true;
    }

    private Optional<BlockPos> destination(ServerLevel level, BlockPos from, boolean interTown) {
        if (interTown) return CommonsVehicles.linkedTownCenter(level, from);
        Optional<BlockPos> district = java.util.Arrays.stream(com.cybersicilian.exile.rules.district.DistrictKind.values())
                .flatMap(k -> CommonsDistricts.all(level, from, k).stream())
                .map(d -> d.cells.middle())
                .map(m -> new BlockPos(m[0], from.getY(), m[1]))
                .filter(p -> p.distSqr(from) >= 64.0)
                .max(Comparator.comparingDouble(p -> p.distSqr(from)));
        if (district.isPresent()) return district;
        return CommonsRoles.townCenter(level, from).filter(c -> c.distSqr(from) >= 16.0);
    }

    @Override
    public boolean tick() {
        ServerLevel level = (ServerLevel) mob.level();
        if (goal == null || cartId == null || yardPos == null || destPos == null) return false;
        if (!CommonsRoles.workPhase(level, mob)) return false;

        Entity cart = level.getEntity(cartId);
        if (cart == null || !cart.isAlive()) return false;

        AbstractHorse draft = null;
        if (supply) {
            Entity d = draftId == null ? null : level.getEntity(draftId);
            if (!(d instanceof AbstractHorse h) || !h.isAlive()) return false;
            draft = h;
        }
        Entity drawer = supply ? draft : mob;

        return switch (phase) {
            case FETCH -> tickFetch(cart, draft, drawer);
            case DELIVER -> tickTravel(destPos, draft, Phase.LINGER);
            case LINGER -> tickLinger();
            case RETURN -> tickReturn(cart, draft, drawer);
        };
    }

    private boolean tickFetch(Entity cart, @Nullable AbstractHorse draft, Entity drawer) {
        if (!Vehicles.parked(cart)) return false;
        if (!walk(cart.blockPosition(), HITCH_REACH)) return !lost();
        if (draft != null) {
            Vehicles.accustom(draft);
            if (draft.distanceTo(cart) > HITCH_REACH + 1.5) {
                draft.getNavigation().moveTo(cart.getX(), cart.getY(), cart.getZ(), TEAM_SPEED);
                return !lost();
            }
        } else {
            Vehicles.accustom(mob);
        }
        if (!Vehicles.hitch(cart, drawer)) return false;
        phase = Phase.DELIVER;
        return true;
    }

    private boolean tickTravel(BlockPos target, @Nullable AbstractHorse draft, Phase next) {
        if (draft != null) {
            if (draft.position().closerThan(Vec3.atBottomCenterOf(target), STOP_REACH + 2.0)) {
                draft.getNavigation().stop();
                phase = next;
                return true;
            }
            if (draft.getNavigation().isDone()) {
                draft.getNavigation().moveTo(target.getX() + 0.5, target.getY(), target.getZ() + 0.5, TEAM_SPEED);
            }
            walk(draft.blockPosition(), 3.0);
            return !lost();
        }
        if (!walk(target, STOP_REACH)) return !lost();
        phase = next;
        return true;
    }

    private boolean tickLinger() {
        if (--linger <= 0) phase = Phase.RETURN;
        return true;
    }

    private boolean tickReturn(Entity cart, @Nullable AbstractHorse draft, Entity drawer) {
        if (draft != null) {
            if (cart.position().closerThan(Vec3.atBottomCenterOf(yardPos), STOP_REACH + 2.0)) {
                draft.getNavigation().stop();
                Vehicles.unhitch(drawer);
                return false;
            }
            if (draft.getNavigation().isDone()) {
                draft.getNavigation().moveTo(yardPos.getX() + 0.5, yardPos.getY(), yardPos.getZ() + 0.5, TEAM_SPEED);
            }
            walk(draft.blockPosition(), 3.0);
            return !lost();
        }
        if (!walk(yardPos, STOP_REACH)) return !lost();
        Vehicles.unhitch(drawer);
        return false;
    }

    @Override
    public void stop() {
        super.stop();
        if (mob.level() instanceof ServerLevel level) {
            if (supply && draftId != null) {
                Entity d = level.getEntity(draftId);
                if (d != null) Vehicles.unhitch(d);
            } else {
                Vehicles.unhitch(mob);
            }
        }
        clearState();
    }

    private void clearState() {
        cartId = null;
        draftId = null;
        yardPos = null;
        destPos = null;
        phase = Phase.FETCH;
        supply = false;
        linger = 0;
    }

    @Override
    public Task task() {
        return Task.HAULING;
    }
}
