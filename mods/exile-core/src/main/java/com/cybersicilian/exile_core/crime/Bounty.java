package com.cybersicilian.exile_core.crime;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import net.minecraft.server.level.ServerPlayer;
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
 * The poster unlocks, Bring Them In, Manacles, Retainer and the bounty coin wait on the law's board (#1427); Trail,
 * Stakeout and Description on Legends' camps (#1553).
 */
public final class Bounty {
    public static final String NO_ESCAPE = "bounty_hunting.no_escape", NAMED_FOE_DAMAGE = "bounty_hunting.damage_named_foes";
    /** On a named foe: the game time until which a No Escape hunter has it pinned. */
    static final String PINNED = "exile_pinned_until";
    static final int PIN_TICKS = 1200;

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
        } else if (NicheActs.real(by) && namedFoe(e.getEntity()) && ExileSkills.has((ServerPlayer) by, NO_ESCAPE)) {
            e.getEntity().getPersistentData().putLong(PINNED, e.getEntity().level().getGameTime() + PIN_TICKS);
        }
    }
}
