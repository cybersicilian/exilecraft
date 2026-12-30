package com.cybersicilian.exile_command.role.work;

import com.cybersicilian.exile.rules.district.DistrictKind;
import com.cybersicilian.exile_command.compat.CommonsRoles;
import com.cybersicilian.exile_command.compat.CoreStores;
import com.cybersicilian.exile_command.compat.CoreWork;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;

/** The actual drops from one cut. A district out crate receives them first, otherwise their maker hauls them. */
final class Harvest {
    final CommonsRoles.Home home;
    private Optional<BlockPos> crate;
    final List<ItemStack> pack = new ArrayList<>();
    private CrewDepot.Stop stop;

    Harvest(CommonsRoles.Home home, Optional<BlockPos> crate) {
        this.home = home;
        this.crate = crate;
    }

    void collect(ServerLevel level, BlockPos at, ItemStack stack) {
        for (ItemStack held : pack) {
            if (stack.isEmpty()) return;
            if (!ItemStack.isSameItemSameComponents(held, stack)) continue;
            int n = Math.min(stack.getCount(), held.getMaxStackSize() - held.getCount());
            if (n > 0) {
                held.grow(n);
                stack.shrink(n);
            }
        }
        while (!stack.isEmpty() && pack.size() < Hauler.CARRY) pack.add(stack.split(stack.getMaxStackSize()));
        if (!stack.isEmpty()) DistrictStock.output(level, Optional.empty(), at, stack);
    }

    static boolean shares(DistrictKind kind) {
        return kind == DistrictKind.MINE || kind == DistrictKind.WOODLOT || kind == DistrictKind.FIELD;
    }

    /** Only an existing, chalked output on this town's productive ground may change hands. */
    static boolean output(ServerLevel level, CommonsRoles.Home home, BlockPos pos) {
        if (!CoreStores.publicHost(level, pos) || !CoreWork.isOutCrate(level, pos)
                || CommonsRoles.townCenter(level, pos).filter(home.hall()::equals).isEmpty()) return false;
        return com.cybersicilian.exile_command.compat.CommonsDistricts.at(level, pos)
                .filter(d -> shares(d.kind)).isPresent();
    }

    Optional<BlockPos> relay(ServerLevel level) {
        return pack.isEmpty() ? Optional.empty() : crate.filter(at -> output(level, home, at));
    }

    /** Try one handoff after reaching the crate. Anything refused stays in this worker's pack. */
    int handoff(ServerLevel level, boolean reached) {
        var at = relay(level);
        crate = Optional.empty();
        if (!reached || at.isEmpty()) return 0;
        int count = pack.stream().mapToInt(ItemStack::getCount).sum();
        pack.replaceAll(stack -> CoreWork.fill(level, at.get(), stack));
        pack.removeIf(ItemStack::isEmpty);
        HaulBoard.strike(level, home.hall());
        return count - pack.stream().mapToInt(ItemStack::getCount).sum();
    }

    CrewDepot.Stop destination(ServerLevel level) {
        if (stop == null) stop = pack.isEmpty() ? CrewDepot.hall(home)
                : CrewDepot.route(level, home, pack.getFirst()).orElse(CrewDepot.hall(home));
        return stop;
    }

    /** On interruption the goods stay at the worker's feet, marked for another hand of the same town. */
    int unload(ServerLevel level, PathfinderMob mob, boolean arrived) {
        int delivered = 0;
        for (ItemStack stack : pack) {
            int before = stack.getCount();
            ItemStack left = arrived ? destination(level).put(level, stack, false) : stack;
            delivered += before - left.getCount();
            if (!left.isEmpty()) WorkLoad.putDown(mob, left, home.town());
        }
        pack.clear();
        CrewSupply.changed(level, home.town());
        HaulBoard.strike(level, home.hall());
        return delivered;
    }
}
