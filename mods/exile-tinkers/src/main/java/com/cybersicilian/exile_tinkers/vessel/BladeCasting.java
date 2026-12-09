package com.cybersicilian.exile_tinkers.vessel;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.spellcraft.deck.DeckRuntime;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;

/**
 * Channeling's Battlemage perks for a blade in one hand and a wand in the other (#2421); a staff wants both hands, so
 * only a wand in the off hand counts.
 * <ul>
 *   <li><b>Rune Strike</b>: a melee hit that lands releases the off-hand wand's next cast, if it's ready.</li>
 *   <li><b>Spellblade</b>: while the wand is still cooling down, every third melee hit readies it at once.</li>
 * </ul>
 */
public final class BladeCasting {
    public static final String RUNE_STRIKE = "channeling.rune_strike", SPELLBLADE = "channeling.spellblade";
    static final int CHARGE_HITS = 3;
    private static final String HITS = "exile_spellblade_hits";

    private BladeCasting() {}

    public static void onHit(LivingDamageEvent.Post e) {
        if (!(e.getSource().getEntity() instanceof ServerPlayer p) || e.getSource().getDirectEntity() != p || e.getEntity() == p
                || e.getNewDamage() <= 0 || !NicheActs.real(p)) return;
        ItemStack off = p.getOffhandItem();
        if (!(off.getItem() instanceof VesselItem wand) || wand.staff()) return;
        if (p.getCooldowns().isOnCooldown(wand)) {
            if (!ExileSkills.has(p, SPELLBLADE)) return;
            int hits = p.getPersistentData().getInt(HITS) + 1;
            if (hits >= CHARGE_HITS) {
                p.getCooldowns().removeCooldown(wand);
                hits = 0;
            }
            p.getPersistentData().putInt(HITS, hits);
        } else if (ExileSkills.has(p, RUNE_STRIKE)) {
            DeckRuntime.use(p, InteractionHand.OFF_HAND, wand.stats(off));
        }
    }
}
