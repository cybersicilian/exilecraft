package com.cybersicilian.exile_core.multiblock.service;

import com.cybersicilian.exile.rules.multiblock.upgrade.Upgrade;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeEffect;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeSearch;
import com.cybersicilian.exile.rules.multiblock.upgrade.UpgradeStats;
import com.cybersicilian.exile_core.multiblock.MultiblockControllerBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedPartBlockEntity;
import java.util.ArrayList;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

/** Horizontal chain, from outside in: core, observer looking at the exact face, host.
 * No graph traversal, chunk tickets or extra block entities. */
public record ServiceLink(BlockPos core, BlockPos target, Direction side, ResourceLocation host) {
    static final Direction[] SIDES = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    static ResourceLocation id(BlockState state) { return BuiltInRegistries.BLOCK.getKey(state.getBlock()); }

    public static ResourceLocation host(ServerLevel level, BlockPos pos) {
        if (!level.isLoaded(pos)) return null;
        var be = level.getBlockEntity(pos);
        if (be instanceof FormedPartBlockEntity p) {
            var master = p.masterPos();
            if (!level.isLoaded(master)) return null;
            be = level.getBlockEntity(master);
            if (!(be instanceof FormedMasterBlockEntity)) return null;
        }
        if (be instanceof FormedMasterBlockEntity m) {
            if (m.knownLayout().isEmpty()) return null;
            var group = m.spec().group();
            return group.isEmpty() ? m.definition() : ResourceLocation.fromNamespaceAndPath(m.definition().getNamespace(), group);
        }
        if (be instanceof MultiblockControllerBlockEntity c) return c.isFormed() ? c.definitionId() : null;
        return id(level.getBlockState(pos));
    }

    public static boolean isolated(ServerLevel level, BlockPos pos) {
        var lever = level.getBlockState(pos.above());
        return lever.is(Blocks.LEVER) && lever.getValue(net.minecraft.world.level.block.LeverBlock.POWERED);
    }

    public static boolean supports(ResourceLocation host) { return ServiceBook.current().hosts().contains(host); }

    public static ServiceLink from(ServerLevel level, BlockPos core, Direction side) {
        if (side == null || !side.getAxis().isHorizontal() || !level.isLoaded(core)
                || !(level.getBlockState(core).getBlock() instanceof ServiceCore) || isolated(level, core)) return null;
        var eye = core.relative(side.getOpposite());
        if (!level.isLoaded(eye)) return null;
        var state = level.getBlockState(eye);
        if (ServiceEye.target(state) != side.getOpposite()) return null;
        var at = eye.relative(side.getOpposite());
        var id = host(level, at);
        return id != null && ServiceBook.current().hosts().contains(id) ? new ServiceLink(core.immutable(), at, side, id) : null;
    }

    static ServiceBook.Tier tier(ServerLevel level, BlockPos core) {
        return ServiceBook.current().tier(id(level.getBlockState(core)));
    }

    ServiceBook.Module module(ServerLevel level) {
        var cap = core.above();
        return level.isLoaded(cap) ? ServiceBook.current().match(host, id(level.getBlockState(cap))) : null;
    }

    ServiceBook.Tier effectiveTier(ServerLevel level, ServiceBook.Module module) {
        var base = tier(level, core);
        var yard = ServiceYards.plan(this, module);
        var fit = yard == null ? ServiceYards.Installed.NONE : yard.inspect(level, this);
        boolean boosted = ServiceBoost.remaining(level, this, module) > 0;
        return effectiveTier(base, fit, boosted);
    }

    /** The guide and installed link apply the same tier limits to an evaluated yard. */
    static ServiceBook.Tier effectiveTier(ServiceBook.Tier base, ServiceYards.Installed fit, boolean boosted) {
        if (!fit.built() && !boosted) return base;
        double scale = base.scale() + fit.scaleBonus() + (boosted ? 1 : 0);
        int units = base.units() + fit.unitBonus();
        return new ServiceBook.Tier(Math.min(4, scale), Math.min(4, units),
                Math.max(0, units - 4), boosted ? Math.clamp(scale - 4, 0, .25) : 0);
    }

    /** Called only for an observer in the existing perimeter scan. An adjacent machine cannot borrow another face. */
    public static Upgrade attachment(ServerLevel level, BlockPos eye, BlockState state, Set<UpgradeSearch.Pos> cells) {
        Direction into = ServiceEye.target(state);
        if (into == null) return null;
        var target = eye.relative(into);
        if (!cells.contains(new UpgradeSearch.Pos(target.getX(), target.getY(), target.getZ()))) return null;
        var link = from(level, eye.relative(into.getOpposite()), into.getOpposite());
        var module = link == null ? null : link.module(level);
        return module == null ? null : module.at(link.effectiveTier(level, module));
    }

    /** Oritech owns its addon slots. Read only our outside service heads, never its addon list. */
    public static UpgradeStats external(BlockEntity controller) {
        if (!(controller.getLevel() instanceof ServerLevel level)) return UpgradeStats.NONE;
        var pos = controller.getBlockPos();
        if (!ServiceBook.current().hosts().contains(id(controller.getBlockState()))) return UpgradeStats.NONE;
        ArrayList<UpgradeEffect> effects = null;
        for (var side : SIDES) {
            var eye = pos.relative(side);
            if (!level.isLoaded(eye) || !ServiceEye.isEye(level.getBlockState(eye))) continue;
            var link = from(level, eye.relative(side), side);
            var module = link == null ? null : link.module(level);
            if (module != null) {
                if (effects == null) effects = new ArrayList<>(2);
                effects.add(module.at(link.effectiveTier(level, module)).effect());
            }
        }
        return com.cybersicilian.exile_core.multiblock.form.RackBanks.apply(level,pos,
                effects == null ? UpgradeStats.NONE : UpgradeStats.of(effects));
    }
}
