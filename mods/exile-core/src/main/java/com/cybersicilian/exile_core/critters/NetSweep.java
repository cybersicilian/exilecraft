package com.cybersicilian.exile_core.critters;

import com.cybersicilian.exile_core.bestiary.CritterCatch;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/**
 * Foraging's Net Sweep (#2421): when a net swing catches a critter, every other critter within 3 blocks in front of
 * the catcher (a half-circle arc) is caught too, each into another empty net from the catcher's pack, for as long as
 * empty nets last. Fiery critters need fireproof nets, as for any catch; the rest stay free.
 */
public final class NetSweep {
    public static final String PERK = "foraging.net_sweep";
    static final double ARC_REACH = 3;

    private NetSweep() {}

    /** After {@code first} was netted: the rest of the arc, into spare nets. */
    static void sweep(Player player, LivingEntity first) {
        if (!(player instanceof ServerPlayer p) || !NicheActs.real(p)) return;
        boolean sweep = ExileSkills.has(p, PERK);
        // A normal catch already succeeds. Roll once for another real critter, never a copy.
        if (!sweep) {
            double chance = ExileSkills.bonus(p, "foraging.net_catch");
            if (chance <= 0 || p.getRandom().nextDouble() >= chance) return;
        }
        Vec3 eye = p.getEyePosition(), ahead = p.getLookAngle().multiply(1, 0, 1).normalize();
        for (LivingEntity c : p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(ARC_REACH),
                c -> c != first && CritterNet.catchable(p, c))) {
            Vec3 to = c.position().subtract(eye).multiply(1, 0, 1);
            if (to.length() > ARC_REACH || to.normalize().dot(ahead) < 0) continue;
            int slot = spareNet(p.getInventory(), c.fireImmune());
            if (slot < 0) continue;
            ItemStack nets = p.getInventory().getItem(slot);
            CritterCatch.watch(p, c);   // before the net takes it: a catch is a study
            ItemStack full = CritterNet.bag(nets, c);
            if (full.isEmpty()) continue;
            com.cybersicilian.exile_core.skills.CollectionBook.capture(p,full,c.blockPosition());
            nets.shrink(1);
            if (!p.getInventory().add(full)) p.drop(full, false);
            if (!sweep) return;
        }
    }

    /** A pack slot (not the main hand) holding an empty net fit for the critter, or -1. */
    private static int spareNet(Inventory inv, boolean fiery) {
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (i == inv.selected) continue;
            ItemStack s = inv.getItem(i);
            if (s.is(fiery ? CritterNet.FIREPROOF_NETS : CritterNet.NETS)) return i;
        }
        return -1;
    }
}
