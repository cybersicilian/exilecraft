package com.cybersicilian.exile_tinkers.modifier;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.impl.NoLevelsModifier;
import slimeknights.tconstruct.library.tools.helper.ModifierUtil;

/**
 * Rewake, the Archon's Dissonant-only drop (#3454; docs/bosses/22-archon.md § Resonance modes): his fight is won by
 * choosing where the Count puts you back, and this keeps the lesson. Once every {@value #EVERY} ticks, a hit that
 * would take the wearer under a fifth of their health instead puts them back where and as they were
 * {@value #BACK} ticks before (place, facing, health, burning), and nothing lands on them for {@value #GRACE}
 * ticks. Its one role is to undo a hit. Set from its own modifier crystal, one level, on a chestplate.
 */
public final class RewakeModifier extends NoLevelsModifier {
    static final int EVERY = 2400, BACK = 60, GRACE = 20;
    static final float UNDER = 0.2F;
    private static final String NEXT = "exile_tinkers:rewake_next";

    /** How a wearer was at one tick. */
    record Was(ResourceKey<Level> level, Vec3 at, float yaw, float pitch, float health, int fire, long tick) {}

    /** Each wearer's last {@link #BACK} ticks, oldest first; server thread only. */
    private static final Map<UUID, ArrayDeque<Was>> TRAIL = new HashMap<>();

    public static void register() {
        NeoForge.EVENT_BUS.addListener(RewakeModifier::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(RewakeModifier::onDamage);
        NeoForge.EVENT_BUS.addListener(RewakeModifier::onLogout);
    }

    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        TRAIL.remove(event.getEntity().getUUID());
    }

    static boolean wears(Player p) {
        ItemStack chest = p.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && ModifierUtil.getModifierLevel(chest, TinkersModifiers.REWAKE) > 0;
    }

    /** Whether a hit of {@code damage} takes someone with {@code health} of {@code max} under the fifth. */
    static boolean takesUnder(float health, float damage, float max) {
        return health - damage < max * UNDER;
    }

    static void onPlayerTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        if (!p.isAlive() || !wears(p)) {
            TRAIL.remove(p.getUUID());
            return;
        }
        ArrayDeque<Was> trail = TRAIL.computeIfAbsent(p.getUUID(), k -> new ArrayDeque<>());
        long now = p.level().getGameTime();
        // Another world is another trail: nobody is put back through a portal.
        if (!trail.isEmpty() && !trail.peekLast().level().equals(p.level().dimension())) trail.clear();
        trail.addLast(new Was(p.level().dimension(), p.position(), p.getYRot(), p.getXRot(), p.getHealth(),
                p.getRemainingFireTicks(), now));
        while (trail.size() > BACK + 1) trail.removeFirst();
    }

    static void onDamage(LivingDamageEvent.Pre event) {
        if (!(event.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        if (event.getSource().is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return;
        if (!takesUnder(p.getHealth(), event.getNewDamage(), p.getMaxHealth()) || !wears(p)) return;
        long now = level.getGameTime();
        if (p.getPersistentData().getLong(NEXT) > now) return;
        ArrayDeque<Was> trail = TRAIL.get(p.getUUID());
        Was was = trail == null ? null : trail.peekFirst();
        if (was == null || !was.level().equals(level.dimension())) return;
        p.getPersistentData().putLong(NEXT, now + EVERY);
        event.setNewDamage(0.0F);
        level.sendParticles(ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
        p.stopRiding();
        p.teleportTo(level, was.at().x, was.at().y, was.at().z, was.yaw(), was.pitch());
        p.setHealth(Math.min(p.getMaxHealth(), Math.max(p.getHealth(), was.health())));
        p.setRemainingFireTicks(was.fire());
        p.fallDistance = 0.0F;
        p.invulnerableTime = Math.max(p.invulnerableTime, GRACE + 10); // hurts are ignored above 10: 20 clear ticks
        trail.clear();
        level.sendParticles(ParticleTypes.SNOWFLAKE, was.at().x, was.at().y + 1.0, was.at().z, 20, 0.3, 0.6, 0.3, 0.02);
        level.playSound(null, was.at().x, was.at().y, was.at().z, SoundEvents.GLASS_BREAK, SoundSource.PLAYERS, 0.8F, 0.7F);
    }
}
