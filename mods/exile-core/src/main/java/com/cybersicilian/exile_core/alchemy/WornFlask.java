package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.accessory.AccessoryPool;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The worn flask (#1176; docs/progression/terraria/player-power.md, thin spot 5): a flask worn in the accessory pool
 * drinks one of its own charges when its wearer needs it, as Terraria's quick-heal and mana flower fire by themselves.
 * A flask that heals is drunk when a part of the body falls below a quarter of its health (without First Aid, when
 * health does); one that gives mana, when the bar is all but empty. It is the same flask with the same charges, and
 * its drink time is the same cooldown on every flask ({@link QuickDrink#quaff}), so wearing one is no faster than
 * drinking by hand and can't be chained; a heal still flowing, or mana not yet taken, waits before the next. The
 * flask goes in the pool by the {@code exile_core:accessories} tag. Checked twice a second.
 */
public final class WornFlask {
    /** A part below this share of its health calls for a healing flask. */
    static final double LOW_PART = 0.25;
    /** A mana bar at or below this share is empty enough for a mana flask. */
    static final double LOW_MANA = 0.05;
    private static final int EVERY = 10;

    private WornFlask() {}

    /** What the wearer is short of now: health, mana, or both. */
    record Need(boolean life, boolean mana) {
        static final Need NONE = new Need(false, false);

        boolean any() { return life || mana; }
    }

    static void init() { NeoForge.EVENT_BUS.addListener(WornFlask::tick); }

    private static void tick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        if (p.isSpectator() || !p.isAlive() || p.getCooldowns().isOnCooldown(AlchemyRegistry.FLASK.get())) return;
        List<ItemStack> worn = AccessoryPool.worn(p);
        if (worn.isEmpty()) return;
        Need need = need(p);
        if (!need.any()) return;
        for (ItemStack s : worn) {
            if (QuickDrink.drinkable(s) && answers(BrewItem.brew(s), need)) {
                QuickDrink.quaff(p, s);   // in its slot: a charge off, the drink time as the flask cooldown
                return;
            }
        }
    }

    /** What the player is short of, leaving out what a flask already drunk is still giving. */
    static Need need(ServerPlayer p) {
        AlchemyData d = AlchemyEffects.data(p);
        boolean life = !d.healing() && lowPart(p);
        float max = Spellcraft.body().maxMana(p);
        boolean mana = !d.manaWaiting() && max > 0 && Spellcraft.body().mana(p) <= max * LOW_MANA;
        return new Need(life, mana);
    }

    /** Any part of the body under a quarter of its health; without part health, the whole under a quarter. */
    static boolean lowPart(ServerPlayer p) {
        BodyHealth body = ExileBody.health(p);
        if (body == null) return p.getHealth() < p.getMaxHealth() * LOW_PART;
        for (BodyPart part : BodyPart.values()) {
            if (body.fraction(part) < LOW_PART) return true;
        }
        return false;
    }

    /** Whether the brew gives what is needed: a heal for low health, mana for an empty bar. Sludge answers nothing. */
    static boolean answers(AlchemyComponents.Brew brew, Need need) {
        if (brew == null || brew.sludge() || !need.any()) return false;
        for (AlchemyComponents.BrewEffect e : brew.effects()) {
            AlchemyTables.EffectSpec spec = AlchemyTables.effect(e.id());
            if (spec == null) continue;
            if ((need.life() && spec.heal() > 0) || (need.mana() && spec.mana() > 0)) return true;
        }
        return false;
    }
}
