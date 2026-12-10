package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.phys.AABB;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Bounty Hunting's verbs that need no law (#1501). A named foe is a hostile with a name of its own: Exile Legends'
 * raid leaders, a captain someone named.
 * <ul>
 *   <li>Bonus: {@value #NAMED_FOE_DAMAGE} takes that share off a named foe's damage to you.</li>
 *   <li>No Escape: a named foe you've hit in the last minute can't slip away (Legends' leaders flee at dawn or when
 *       their band breaks; a pinned one fights on).</li>
 * </ul>
 * The poster unlocks, Bring Them In, Manacles, Retainer and the bounty coin wait on the law's board (#1427); Stakeout on Legends' camps (#1553).
 */
public final class Bounty {
    public static final String NO_ESCAPE = "bounty_hunting.no_escape", NAMED_FOE_DAMAGE = "bounty_hunting.damage_named_foes";
    /** On a named foe: the game time until which a No Escape hunter has it pinned. */
    static final String PINNED = "exile_pinned_until";
    static final int PIN_TICKS = 1200;
    public static final String DESCRIPTION = "bounty_hunting.description";
    public static final int TRAIL = 70;
    static final double SIGHT = 48;
    /** On a named foe: the last real player who hit it (Trail follows it after an escape). */
    static final String HUNTER = "exile_hunter";

    public Bounty() {}

    public static boolean namedFoe(Entity e) { return e instanceof Enemy && e.hasCustomName(); }

    public static boolean pinned(Entity foe) {
        return foe.getPersistentData().getLong(PINNED) > foe.level().getGameTime();
    }

    @SubscribeEvent
    public void onHurt(LivingIncomingDamageEvent e) {
        Entity by = e.getSource().getEntity();
        if (e.getEntity() instanceof ServerPlayer p && namedFoe(by)) {
            double off = Mth.clamp(ExileSkills.bonus(p, NAMED_FOE_DAMAGE), 0, 1);
            if (off > 0) e.setAmount((float) (e.getAmount() * (1 - off)));
        } else if (NicheActs.real(by) && namedFoe(e.getEntity())) {
            e.getEntity().getPersistentData().putUUID(HUNTER, by.getUUID());
            if (ExileSkills.has((ServerPlayer) by, NO_ESCAPE)) e.getEntity().getPersistentData().putLong(PINNED, e.getEntity().level().getGameTime() + PIN_TICKS);
        }
    }

    /** Description: every two seconds, a named foe within sight is marked for a hunter who knows it on sight. */
    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !ExileSkills.has(p, DESCRIPTION)) return;
        for (Entity foe : p.level().getEntities(p, new AABB(p.blockPosition()).inflate(SIGHT), Bounty::namedFoe)) {
            Cue.mark(p, foe.blockPosition());
        }
    }

    /** Trail: a named foe fled from a hunter (Bounty Hunting 70) who hit it: that hunter is shown its camp. */
    public static void escaped(Entity foe, BlockPos camp) {
        if (!(foe.level() instanceof ServerLevel level) || !foe.getPersistentData().hasUUID(HUNTER)) return;
        if (level.getServer().getPlayerList().getPlayer(foe.getPersistentData().getUUID(HUNTER)) instanceof ServerPlayer p
                && CrimeActs.level(p, "bounty_hunting") >= TRAIL) {
            Cue.mark(p, camp);
            p.displayClientMessage(net.minecraft.network.chat.Component.literal(
                    foe.getName().getString() + " fled toward " + camp.getX() + ", " + camp.getZ() + "."), true);
        }
    }
}
