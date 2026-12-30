package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.SpellContact;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellPreCastEvent;
import io.redspace.ironsspellbooks.api.spells.AbstractSpell;
import io.redspace.ironsspellbooks.damage.SpellDamageSource;
import io.redspace.ironsspellbooks.entity.spells.AbstractMagicProjectile;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.network.chat.Component;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;

/**
 * Perks on Iron's spells hitting or being cast near you (#2421). Loaded only with Iron's Spells, beside {@link ManaSkin}:
 * <ul>
 *   <li><b>Spellshock's Dead Air</b>: for two seconds after a spell hits you, no other spell can.</li>
 *   <li><b>Spellshock's Drink It In</b>: a spell you live through gives back five mana a point of its harm, up to a
 *       fifth of your bar.</li>
 *   <li><b>Magic's Prickle</b>: a spell cast within 16 blocks prickles your skin: a faint chime only you hear, from
 *       where it was cast.</li>
 * </ul>
 */
public final class SpellshockPerks implements SpellContact.School {
    public static final String DEAD_AIR = "spellshock.dead_air", DRINK_IT_IN = "spellshock.drink_it_in", PRICKLE = "magic.prickle";
    static final double PRICKLE_RANGE = 16;

    private SpellshockPerks() {}

    public static void init() {
        SpellContact.register(new SpellshockPerks());
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(SpellDamageEvent e) -> {
            if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer p && SpellContact.sheltered(p)) e.setAmount(0);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST,(SpellPreCastEvent e) -> {
            if (!e.isCanceled() && e.getEntity() instanceof ServerPlayer caster) SpellContact.casting(caster);
        });
        NeoForge.EVENT_BUS.addListener(SpellshockPerks::onCast);
    }

    public boolean hit(DamageSource source) { return source instanceof SpellDamageSource; }
    public boolean projectile(Projectile shot) { return shot instanceof AbstractMagicProjectile; }
    public boolean applying(Class<?> frame) {
        return AbstractSpell.class.isAssignableFrom(frame) || AbstractMagicProjectile.class.isAssignableFrom(frame);
    }
    public Component name(ServerPlayer p,DamageSource source) {
        var spell = ((SpellDamageSource)source).spell();
        return spell == null ? null : spell.getDisplayName(p);
    }
    public void turn(Projectile shot,ServerPlayer p,LivingEntity caster) {
        var magic = (AbstractMagicProjectile)shot;
        magic.setCursorHoming(false);
        if (magic.getHomingTarget()!=null) magic.setHomingTarget(caster);
    }

    private static void onCast(SpellOnCastEvent e) {
        LivingEntity caster = e.getEntity();
        for (var other : caster.level().players()) {
            if (!(other instanceof ServerPlayer p) || p == caster || p.distanceToSqr(caster) > PRICKLE_RANGE * PRICKLE_RANGE
                    || !NicheActs.real(p) || !ExileSkills.has(p, PRICKLE)) continue;
            p.connection.send(new ClientboundSoundPacket(net.minecraft.core.registries.BuiltInRegistries.SOUND_EVENT.wrapAsHolder(SoundEvents.AMETHYST_BLOCK_CHIME), SoundSource.PLAYERS,
                    caster.getX(), caster.getY(), caster.getZ(), 0.5F, 1.8F, p.getRandom().nextLong()));
        }
    }
}
