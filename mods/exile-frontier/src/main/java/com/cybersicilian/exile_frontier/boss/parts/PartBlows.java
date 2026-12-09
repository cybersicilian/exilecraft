package com.cybersicilian.exile_frontier.boss.parts;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import net.saksolm.monsterexpansion.entity.util.DamageTypes;
import net.saksolm.monsterexpansion.network.DamageIndicatorPacket;

/**
 * How a blow lands on a parted mob ({@link BossParts}): on a hitbox it runs through the mob's own {@code hurt} times
 * that part's hitzone; on the mob's own box it finds the part its line meets; either way the striker sees Monster
 * Expansion's damage number where it landed. Shared by every parted base, so a boss and a brood spider take blows
 * alike.
 */
final class PartBlows {
    private final BossParts parts;
    private final Mob boss;
    /** While a part's blow runs through the mob's own {@code hurt}: its hitzone (else -1) and where it landed. */
    private float landingHitzone = -1;
    private Vec3 landingAt = Vec3.ZERO;

    PartBlows(BossParts parts, Mob boss) {
        this.parts = parts;
        this.boss = boss;
    }

    /** A part's hit, already times its hitzone, through the mob's own {@code hurt} (armour, draught, phases). */
    boolean hurtFromPart(DamageSource source, float amount, float hitzone, Vec3 at) {
        landingHitzone = hitzone;
        landingAt = at;
        try {
            return boss.hurt(source, amount);
        } finally {
            landingHitzone = -1;
        }
    }

    /**
     * Every blow on the mob, once its own rules (its subclass's {@code hurt}) have had it: the parted base's
     * {@code hurt} ends here with its {@code super.hurt} as {@code own}. A blow on its own box whose line runs through
     * one of its hitboxes lands on that part ({@link BossParts#onLine}): a body box can hold a part inside it, which no
     * crosshair or arrow would reach. It lands here, past the subclass, so its rules apply once. Every hit that lands
     * shows Monster Expansion's damage number to the player who struck it, larger and brighter on a weak spot.
     */
    boolean struck(DamageSource source, float amount, BossParts.Own own) {
        if (landingHitzone < 0 && !boss.level().isClientSide) {
            BossParts.Landing landing = parts.onLine(source);
            if (landing != null) {
                landingHitzone = landing.hitzone();
                landingAt = landing.at();
                try {
                    boolean hit = shown(source, amount * landing.hitzone(), own);
                    if (hit) parts.wear(landing, amount, source);
                    return hit;
                } finally {
                    landingHitzone = -1;
                }
            }
        }
        return shown(source, amount, own);
    }

    private boolean shown(DamageSource source, float amount, BossParts.Own own) {
        boolean hit = own.hurt(source, amount);
        if (hit && source.getEntity() instanceof ServerPlayer player) {
            boolean onPart = landingHitzone >= 0;
            Vec3 at = onPart ? landingAt : boss.position().add(0, boss.getBbHeight() * 0.6, 0);
            PacketDistributor.sendToPlayer(player, new DamageIndicatorPacket(Math.round(amount * 10) / 10F, 0,
                    DamageTypes.ElementType.NONE, shownHitzone(onPart ? landingHitzone : 1F), at));
        }
        return hit;
    }

    /**
     * Our hitzones (0.5 a hard plate, 1 plain, 2 a weak spot) on Monster Expansion's number scale (0.15 hard, about
     * 0.4 plain, 0.85 weak), which sizes and lights the number.
     */
    static float shownHitzone(float hitzone) {
        return 0.15F + 0.7F * Mth.clamp((hitzone - 0.5F) / 1.5F, 0F, 1F);
    }
}
