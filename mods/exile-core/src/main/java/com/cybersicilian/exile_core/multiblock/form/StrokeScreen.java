package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.multiblock.panel.MachinePanels;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** A wire insert is laced onto the permanent backing. Both the insert and
 * the rinse vessel remain real, recoverable items, independent of recipes. */
record StrokeScreen(Item mesh, int count, int percent, List<HandProcess> dry, List<HandProcess> wash) {
    static final String INSERT = "stroke_screen", VESSEL = "stroke_rinse";
    private static final String KEY = "exile_core.hand_process.screen.";

    static ItemStack stored(FormedMachine m, String key) {
        if (!m.data().contains(key)) return ItemStack.EMPTY;
        return ItemStack.parseOptional(m.level().registryAccess(), m.data().getCompound(key));
    }

    @Nullable private static StrokeScreen find(List<StrokeScreen> choices, ItemStack stack) {
        for (var option : choices) if (stack.is(option.mesh)) return option;
        return null;
    }

    @Nullable static HandProcess select(HandProcess host, FormedMachine m, ItemStack input) {
        var normal = host.select(input);
        if (!m.data().contains(INSERT)) return normal;
        var screen = stored(m, INSERT);
        var fit = find(host.screens(), screen);
        // A removed or changed supplier never silently upgrades a stored part.
        if (fit == null || screen.getCount() != fit.count) return null;
        if (stored(m, VESSEL).is(Items.WATER_BUCKET))
            for (var cut : fit.wash) if (input.is(cut.input())) return fit.timed(cut);
        for (var cut : fit.dry) if (input.is(cut.input())) return fit.timed(cut);
        return normal == null ? null : fit.timed(normal);
    }

    private HandProcess timed(HandProcess cut) {
        int ticks = (cut.recovery() * percent + 99) / 100;
        return new HandProcess(cut.input(), cut.cost(), cut.result(), ticks, List.of(), List.of(), cut.rinse());
    }

    private static boolean message(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(KEY + key, args), true);
        return true;
    }

    /** Plain use seats an insert or a full rinse vessel. Crouch with an empty
     * hand to retrieve the vessel first, then the wire. No virtual refund. */
    static boolean adjust(HandProcess host, FormedMachine m, String part, Player actor, ItemStack held, BlockPos at) {
        if (!part.equals("plate") || !(actor instanceof ServerPlayer p)
                || host.screens().isEmpty() && !m.data().contains(INSERT) && !m.data().contains(VESSEL)) return false;
        boolean take = held.isEmpty() && p.isShiftKeyDown();
        boolean rinse = held.is(Items.WATER_BUCKET);
        var insert = find(host.screens(), held);
        if (!take && !rinse && insert == null) return false;
        if (!p.isAlive() || p.isSpectator() || p.level() != m.level() || !p.canInteractWithBlock(at, .25)
                || !p.level().mayInteract(p, at) || !p.level().mayInteract(p, m.controllerPos())
                || p.getMainHandItem() != held) return true;
        if (host.progress(m) < 1 || m.data().getInt(HandProcess.ROTATION) > 0)
            return message(p, "busy");
        var vessel = stored(m, VESSEL);
        var fitted = stored(m, INSERT);
        if (take) {
            var key = m.data().contains(VESSEL) ? VESSEL : INSERT;
            var previous = stored(m, key);
            if (previous.isEmpty()) return message(p, "bare");
            m.data().remove(key);
            p.setItemInHand(InteractionHand.MAIN_HAND, previous);
            m.changed();
            return true;
        }
        if (rinse) {
            var seat = find(host.screens(), fitted);
            if (seat == null || seat.count != fitted.getCount() || seat.wash.isEmpty()) return message(p, "needed");
            if (!ItemStack.isSameItemSameComponents(held, new ItemStack(Items.WATER_BUCKET))
                    || held.getCount() != 1 || m.data().contains(VESSEL) && !vessel.is(Items.BUCKET))
                return message(p, "vessel");
        } else {
            if (held.getCount() < insert.count) return message(p, "cost", insert.count, held.getHoverName());
            if (m.data().contains(VESSEL)) return message(p, "vessel");
            if (m.data().contains(INSERT) && fitted.isEmpty() || fitted.is(held.getItem())) return message(p, "fitted");
        }
        int n = rinse ? 1 : insert.count;
        var old = rinse ? vessel : fitted;
        if (!old.isEmpty() && held.getCount() > n && p.getInventory().getFreeSlot() < 0) return message(p, "room");
        var next = held.copyWithCount(n);
        m.data().put(rinse ? VESSEL : INSERT, next.save(m.level().registryAccess()));
        held.shrink(n);
        if (!old.isEmpty()) {
            if (held.isEmpty()) p.setItemInHand(InteractionHand.MAIN_HAND, old);
            else MachinePanels.give(p, old);
        }
        m.changed();
        return rinse ? message(p, "filled") : message(p, "fitted");
    }

    static void spendRinse(FormedMachine m) {
        m.data().put(VESSEL, new ItemStack(Items.BUCKET).save(m.level().registryAccess()));
    }

    static void release(FormedMachine m) {
        var p = m.controllerPos();
        for (var key : List.of(INSERT, VESSEL)) {
            var held = stored(m, key);
            if (held.isEmpty()) continue;
            m.data().remove(key);
            Containers.dropItemStack(m.level(), p.getX() + .5, p.getY() + .5, p.getZ() + .5, held);
        }
    }
}
