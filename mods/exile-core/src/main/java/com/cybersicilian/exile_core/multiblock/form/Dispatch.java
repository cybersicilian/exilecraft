package com.cybersicilian.exile_core.multiblock.form;

import java.util.Optional;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Made;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/** A side chute uses the same sided inventories as automation. Never charge twice on a partial insertion. */
final class Dispatch {
    private Dispatch() {}

    @Nullable private static IItemHandler destination(FormedMachine m, Fittings.Site site) {
        var level = m.level();
        var side = level.getCapability(Capabilities.ItemHandler.BLOCK, site.at(), site.face().getOpposite());
        // A vertical chute can expose just its mouth. Only feed that face when it is clear.
        if (side != null || !level.getBlockState(site.at().above()).isAir()) return side;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, site.at(), net.minecraft.core.Direction.UP);
    }

    private static boolean room(@Nullable IItemHandler to, ItemStack stack) {
        return to != null && ItemHandlerHelper.insertItemStacked(to, stack.copy(), true).isEmpty();
    }

    private static void send(ServerLevel level, Fittings.Site site, IItemHandler to, ItemStack product) {
        ItemStack display = product.copy();
        var left = ItemHandlerHelper.insertItemStacked(to, product, false);
        // A handler which changed between simulation and commit must not void the remainder.
        if (!left.isEmpty()) Block.popResource(level, site.at().above(), left);
        Cue.made(level, site.at(), List.of(new Made.Piece(display, Vec3.atCenterOf(site.base()))), List.of(display));
    }

    /** A hand stroke uses the selected end. With no fixture the original hand operation is unchanged. */
    @Nullable static Why deliver(FormedMachine m, HandProcess.Result result, Player operator) {
        if (result instanceof HandProcess.Product && m.level() instanceof ServerLevel level) {
            var outlet = chute(m).orElse(null);
            if (outlet != null) {
                var to = destination(m, outlet);
                if (to == null || !room(to, result.display())) return Why.FULL;
                send(level, outlet, to, result.display());
                return null;
            }
        } else if (result instanceof HandProcess.Treatment && m.level() instanceof ServerLevel level) {
            var pad = Fittings.fitted(m, "patient").orElse(null);
            if (pad != null) {
                operator = patient(level, pad);
                if (operator == null) return Why.CHOOSE;
            }
        }
        return result.deliver(operator) ? null : Why.DONE;
    }

    /** Optional side dispatch. Only registered extraction faces participate. One item per second. */
    static void tick(FormedMasterBlockEntity m) {
        if (!(m.level() instanceof ServerLevel level) || m.knownLayout().isEmpty()) return;
        var site = Fittings.fitted(m, "dispatch").orElse(null);
        if (site == null || !level.isLoaded(site.base()) || !MachineSettings.running(m)) return;
        var from = FormedItemFaces.at(level, site.base());
        var to = destination(m, site);
        if (from == null || to == null) return;
        for (int slot = 0; slot < from.getSlots(); slot++) {
            var preview = from.extractItem(slot, 1, true);
            if (preview.isEmpty() || !room(to, preview)) continue;
            var extracted = from.extractItem(slot, 1, false);
            if (!extracted.isEmpty()) send(level, site, to, extracted);
            return;
        }
    }

    @Nullable static Player patient(ServerLevel level, Fittings.Site pad) {
        var patients = level.players().stream().filter(p -> p.isAlive() && !p.isSpectator()
                && p.isShiftKeyDown() && p.blockPosition().equals(pad.at())).limit(2).toList();
        return patients.size() == 1 ? patients.getFirst() : null;
    }

    static boolean accepts(FormedMachine m, Fittings.Site site, ItemStack product) {
        return room(destination(m, site), product);
    }

    static void deliver(ServerLevel level, FormedMachine m, Fittings.Site site, ItemStack product) {
        var to = destination(m, site);
        if (to == null) Block.popResource(level, site.at().above(), product);
        else send(level, site, to, product);
    }

    /** With Eject shut, manual products go to the operator and powered ones stay on the bed. */
    static Optional<Fittings.Site> chute(FormedMachine m) {
        return MachineSettings.ejects(m) ? Fittings.fitted(m, "deliver") : Optional.empty();
    }
}
