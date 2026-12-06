package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import io.redspace.ironsspellbooks.api.events.SpellDamageEvent;
import io.redspace.ironsspellbooks.api.events.SpellOnCastEvent;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.LivingEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.network.PacketDistributor;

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
public final class SpellshockPerks {
    public static final String DEAD_AIR = "spellshock.dead_air", DRINK_IT_IN = "spellshock.drink_it_in", PRICKLE = "magic.prickle";
    static final long DEAD_AIR_TICKS = 40;
    static final float MANA_PER_HARM = 5, MOST_SHARE = 0.2F;
    static final double PRICKLE_RANGE = 16;
    private static final String HIT_AT = "exile_spell_hit_at";

    private SpellshockPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, SpellshockPerks::onSpellHit);
        NeoForge.EVENT_BUS.addListener(SpellshockPerks::onCast);
    }

    private static void onSpellHit(SpellDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0 || !NicheActs.real(p)) return;
        var data = p.getPersistentData();
        long now = p.level().getGameTime();
        if (data.contains(HIT_AT) && now - data.getLong(HIT_AT) < DEAD_AIR_TICKS && ExileSkills.has(p, DEAD_AIR)) {
            e.setAmount(0);
            return;
        }
        data.putLong(HIT_AT, now);
        if (p.getHealth() <= e.getAmount() || !ExileSkills.has(p, DRINK_IT_IN)) return;
        MagicData magic = MagicData.getPlayerMagicData(p);
        double max = p.getAttributeValue(AttributeRegistry.MAX_MANA);
        float back = (float) Math.min(e.getAmount() * MANA_PER_HARM, max * MOST_SHARE);
        magic.setMana((float) Math.min(max, magic.getMana() + back));
        PacketDistributor.sendToPlayer(p, new SyncManaPacket(magic));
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
