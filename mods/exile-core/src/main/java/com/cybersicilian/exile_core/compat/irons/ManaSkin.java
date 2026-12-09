package com.cybersicilian.exile_core.compat.irons;

import com.cybersicilian.exile_core.skills.ExileSkills;
import io.redspace.ironsspellbooks.api.magic.MagicData;
import io.redspace.ironsspellbooks.api.registry.AttributeRegistry;
import io.redspace.ironsspellbooks.network.SyncManaPacket;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * Channeling's Mana Skin (#2421): while the mana bar is full, the first blow of a fight (none taken in the last
 * {@link #FIGHT_GAP} ticks) is paid in mana, {@link #MANA_PER_HEALTH} a point of health; what the bar can't pay still
 * lands. Loaded only with Iron's Spells, beside {@link IronsMana}.
 */
public final class ManaSkin {
    public static final String PERK = "channeling.mana_skin";
    /** Ticks without a blow after which the next one starts a new fight. */
    static final long FIGHT_GAP = 200;
    static final float MANA_PER_HEALTH = 10;

    private static final Map<UUID, Long> LAST_BLOW = new ConcurrentHashMap<>();

    private ManaSkin() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ManaSkin::onHurt);
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> LAST_BLOW.remove(e.getEntity().getUUID()));
    }

    private static void onHurt(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getAmount() <= 0) return;
        long now = p.level().getGameTime();
        Long last = LAST_BLOW.put(p.getUUID(), now);
        if (last != null && now - last < FIGHT_GAP || !ExileSkills.has(p, PERK)) return;
        MagicData data = MagicData.getPlayerMagicData(p);
        double max = p.getAttributeValue(AttributeRegistry.MAX_MANA);
        if (max <= 0 || data.getMana() < max - 0.5) return;
        float cost = e.getAmount() * MANA_PER_HEALTH;
        float paid = Math.min(cost, data.getMana());
        data.setMana(data.getMana() - paid);
        PacketDistributor.sendToPlayer(p, new SyncManaPacket(data));
        e.setAmount(e.getAmount() * (1 - paid / cost));
        p.level().playSound(null, p.blockPosition(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 0.8f, 1.4f);
    }
}
