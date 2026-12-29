package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Talk;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

final class RhevTalk {
    private RhevTalk() {}
    private static final String KEY = "message.exile_legends.rhev.";

    static boolean counter(BlockPos p) {
        return (p.getY() == EmporiumRoom.FLOOR + 1 || p.getY() == EmporiumRoom.FLOOR + 2) &&
                ((p.getZ() == -EmporiumRoom.D + 2 && Math.abs(p.getX()) <= EmporiumRoom.W)
                        || (Math.abs(p.getX()) == 11 && p.getZ() >= -1 && p.getZ() <= 4));
    }

    static boolean current(RhevBoulEntity rhev, ServerPlayer player) {
        if (!EmporiumRoom.inside(player.serverLevel()) || player.isSpectator() || !player.isAlive()
                || MeatLabRoom.LAB.contains(rhev.position()) != MeatLabRoom.LAB.contains(player.position())
                || rhev.level() != player.level() || !rhev.isAlive()) return false;
        var visit = EmporiumData.get(player.serverLevel().getServer()).visit;
        return visit != null && rhev.stockSeed == visit.seed;
    }

    static void browse(ServerPlayer player, net.minecraft.world.phys.Vec3 hit) {
        var level = player.serverLevel();
        var traders = level.getEntitiesOfClass(RhevBoulEntity.class, EmporiumRoom.ROOM);
        if (traders.isEmpty()) return;
        var rhev = traders.getFirst();
        if (!current(rhev, player)) return;
        int index = EmporiumLayout.nearest(hit.x, hit.z);
        var offers = rhev.getOffers();
        if (index >= 0 && index < offers.size()) {
            if (offers.get(index).isOutOfStock()) Cue.say(rhev, rhev.line("gone", 3));
            else BoulMarket.send(rhev, player, index, "");
        } else if (player.distanceToSqr(rhev) <= Talk.REACH * Talk.REACH) {
            open(rhev, player, rhev.line("counter", 3));
        }
    }

    static Component pitch(RhevBoulEntity rhev, ItemStack stack) {
        if (stack.is(EmporiumInit.LAWN_FLAMINGO_ITEM.get())) return Component.translatable(KEY + "flamingo");
        if (stack.is(EmporiumInit.DISCO_BALL_ITEM.get())) return Component.translatable(KEY + "disco");
        if (stack.is(EmporiumInit.KAZOO.get())) return Component.translatable(KEY + "kazoo");
        return Component.translatable(KEY + "pitch." + rhev.getRandom().nextInt(6), stack.getHoverName());
    }

    static void open(RhevBoulEntity rhev, ServerPlayer player, Component line) {
        var options = new ArrayList<Talk.Option>();
        if (rhev.getOffers().stream().anyMatch(o -> !o.isOutOfStock())) options.add(option("shop"));
        if (!rhev.gallery().isEmpty()) options.add(option("heirlooms"));
        options.add(option("lab"));
        options.add(option("door"));
        options.add(option("rumour"));
        Talk.open(player, rhev, line, options);
    }

    private static Talk.Option option(String id) {
        return new Talk.Option(id, Component.translatable(KEY + "ask." + id));
    }

    static void answer(RhevBoulEntity rhev, ServerPlayer player, String id) {
        switch (id) {
            case "shop" -> rhev.trade(player);
            case "lab" -> MeatLab.enter(rhev, player);
            case "door" -> open(rhev, player, rhev.line("doors", 4));
            case "rumour" -> open(rhev, player, rhev.line("rumour", 6));
            case "heirlooms" -> {
                List<ItemStack> gallery = rhev.gallery();
                if (gallery.isEmpty()) return;
                int index = rhev.getRandom().nextInt(gallery.size());
                open(rhev, player, Component.translatable(KEY + "case." + index, gallery.get(index).getHoverName()));
            }
        }
    }
}
