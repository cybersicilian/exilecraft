package com.cybersicilian.exile_tinkers.compat;

import com.cybersicilian.exile_frontier.boss.Tethers;
import com.cybersicilian.exile_frontier.foundry.FoundryStone;
import com.cybersicilian.exile_frontier.foundry.FoundryBarrierBlock;
import com.cybersicilian.exile_tinkers.modifier.Passkey;
import com.cybersicilian.exile_tinkers.modifier.Unbinding;

/** The only class that names Exile Frontier types; loaded only when Frontier is present. */
final class FrontierCompat {
    private FrontierCompat() {
    }

    static void registerBreaker() {
        FoundryStone.registerBreaker(FoundryBreakers::isBreaker);
    }

    /** Frontier's keyed barriers (the Cast Lock, the hangar lock) open to a Passkey tool; a Keeper's Seal is no lock (#3002). */
    static void registerLocks() {
        Passkey.registerLock(s -> s.getBlock() instanceof FoundryBarrierBlock b && b.keyed(),
                (level, pos, state) -> FoundryBarrierBlock.open(level, pos, state.getBlock()));
    }

    /** A helmet with the tinted lens set in keeps the Prism Choir's Flare off its wearer (#3454). */
    static void registerTintedLens() {
        com.cybersicilian.exile_frontier.boss.prism.TintedLensItem.wornBy(com.cybersicilian.exile_tinkers.modifier.TintedLens::wears);
    }

    /** The Matriarch's strand pegs aren't living, so Frontier asks Tinkers which tools unbind (#2050). */
    static void registerUnbinder() {
        Tethers.registerUnbinder(Unbinding::on);
    }

    /** Frontier's breakable parts ask which tools are Disjoint: Drawsteel's trait (#3078). */
    static void registerDisjoint() {
        com.cybersicilian.exile_frontier.boss.parts.Disjoint.registerTool(com.cybersicilian.exile_tinkers.modifier.Disjoint::on);
    }


    static void registerHollowFittings() {
        com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear.registerFittings(
                com.cybersicilian.exile_tinkers.modifier.HollowFittings::soles,
                com.cybersicilian.exile_tinkers.modifier.HollowFittings::lined);
    }

    static boolean springBoots(net.minecraft.world.entity.player.Player player) {
        return com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear.tensium(player);
    }

    static boolean compare(net.minecraft.world.entity.player.Player player, net.minecraft.world.item.ItemStack candidate,
            String draw, String heat) {
        var result = com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear.compare(player, candidate);
        return result.draw().name().equals(draw) && result.heat().name().equals(heat);
    }

    static boolean protection(net.minecraft.world.entity.player.Player player, boolean draw, boolean heat,
            boolean arc, boolean glare) {
        var result = com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear.protection(player);
        return result.draw() == draw && result.heat() == heat && result.arc() == arc && result.glare() == glare;
    }

    static boolean heatLining(net.minecraft.world.entity.player.Player player) {
        return com.cybersicilian.exile_frontier.boss.hollowstar.HollowGear.lined(player);
    }
}
