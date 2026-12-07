package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.compat.golems.Golems;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.SkillActs;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.InstrumentItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Summoning's <b>Whistle</b> (#2421): a goat horn is the whistle. Blown by a holder, every minion of theirs within
 * {@link #REACH} blocks (the constructs and the warband, {@code #exile_core:minions}) takes the call, by where the
 * holder looks:
 * <ul>
 *   <li><b>Hold</b> (crouching): each stands where it is (a construct takes Modular Golems' stand mode; a warband
 *       soldier keeps within {@link #KEEP} blocks of its spot).</li>
 *   <li><b>Send</b> (looking at a block more than {@link #NEAR} blocks off): each goes to guard that spot.</li>
 *   <li><b>Recall</b> (looking at the sky, or at the ground at your feet): each comes back and follows you.</li>
 * </ul>
 * The horn still plays its own call (and Performance's song, if any); a horn on its cooldown calls nothing.
 */
public final class ConstructWhistle {
    public static final String WHISTLE = "summoning.whistle";
    /** How far the call carries, and how far a send may point, in blocks. */
    static final double REACH = 32;
    /** A block looked at nearer than this is "here": the call is a recall. */
    static final double NEAR = 4;
    /** How far a held or sent warband soldier strays from its spot, in blocks. */
    static final int KEEP = 4;

    private ConstructWhistle() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ConstructWhistle::onHorn);
    }

    private static void onHorn(PlayerInteractEvent.RightClickItem e) {
        ItemStack horn = e.getItemStack();
        if (!(e.getEntity() instanceof ServerPlayer p) || !(horn.getItem() instanceof InstrumentItem)
                || p.getCooldowns().isOnCooldown(horn.getItem()) || !NicheActs.real(p) || !ExileSkills.has(p, WHISTLE)) return;
        List<Mob> minions = p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(REACH), m -> m.isAlive() && mine(m, p));
        if (minions.isEmpty()) return;
        if (p.isShiftKeyDown()) {
            for (Mob m : minions) keep(m, "STAND", m.blockPosition(), false);
            return;
        }
        HitResult look = p.pick(REACH, 0, false);
        if (look instanceof BlockHitResult hit && look.getType() == HitResult.Type.BLOCK
                && hit.getLocation().distanceTo(p.position()) > NEAR) {
            BlockPos spot = hit.getBlockPos().relative(hit.getDirection());
            for (Mob m : minions) keep(m, "GUARD", spot, true);
            Cue.mark(p, spot);
            return;
        }
        for (Mob m : minions) {
            if (Golems.command(m, "FOLLOW", p.blockPosition())) continue;
            if (!(m instanceof PathfinderMob walker)) continue;
            walker.clearRestriction();
            walker.getNavigation().moveTo(p, 1.1);
        }
    }

    /** Sets {@code m} to keep {@code spot}: a construct in Modular Golems' {@code mode}, a soldier by restriction. */
    private static void keep(Mob m, String mode, BlockPos spot, boolean walk) {
        if (Golems.command(m, mode, spot) || !(m instanceof PathfinderMob walker)) return;
        walker.restrictTo(spot, KEEP);
        if (walk) walker.getNavigation().moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, 1.1);
        else walker.getNavigation().stop();
    }

    private static boolean mine(Mob m, ServerPlayer p) {
        return m.getType().is(SkillActs.MINIONS) && m instanceof OwnableEntity o && p.getUUID().equals(o.getOwnerUUID());
    }
}
