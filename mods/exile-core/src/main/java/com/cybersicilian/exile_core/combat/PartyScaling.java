package com.cybersicilian.exile_core.combat;

import com.cybersicilian.exile.rules.Scaling;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.PlayerData;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * Party-size health for bosses that have no scaling of their own (#642): third-party bosses such as Legendary
 * Monsters', and the vanilla bosses until their reworks (#562). Any entity in {@code #exile_core:party_scaled}
 * (by default {@code #c:bosses} plus Legendary Monsters' bosses and minibosses) is scaled the first time a player
 * hurts it: the players within {@link #RADIUS} blocks are counted and its max health becomes
 * {@link Scaling#partyHealthFactor} times its own, keeping its share of health. The factor only ever rises, so a
 * friend who joins mid-fight is counted on the next hit and one who leaves changes nothing. The factor is a saved
 * attribute modifier, so it survives a reload. A boss that scales itself is listed in
 * {@code #exile_core:scales_itself}, which wins over {@code party_scaled} (a tag can't take an entry back out of
 * {@code #c:bosses}); it may call {@link #scale} with its own count.
 */
public final class PartyScaling {
    public static final TagKey<EntityType<?>> SCALED = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "party_scaled"));
    public static final TagKey<EntityType<?>> SCALES_ITSELF = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "scales_itself"));
    public static final ResourceLocation MODIFIER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "party_health");
    /** Who counts as in the fight: players this close to the boss when a player hurts it. */
    public static final double RADIUS = 48.0;

    private PartyScaling() {}

    static void onIncomingDamage(LivingIncomingDamageEvent event) {
        LivingEntity boss = event.getEntity();
        if (boss.level().isClientSide() || !(event.getSource().getEntity() instanceof Player)
                || !boss.getType().is(SCALED) || boss.getType().is(SCALES_ITSELF)) {
            return;
        }
        int players = boss.level().getEntitiesOfClass(Player.class, boss.getBoundingBox().inflate(RADIUS),
                p -> p.isAlive() && !p.isSpectator()).size();
        scale(boss, Scaling.partyHealthFactor(players, PlayerData.CFG));
    }

    /** Raises the boss's party factor to {@code factor}, keeping its share of health; never lowers it. */
    public static void scale(LivingEntity boss, double factor) {
        AttributeInstance hp = boss.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) {
            return;
        }
        AttributeModifier old = hp.getModifier(MODIFIER);
        if (factor - 1 <= (old == null ? 0 : old.amount()) + 1.0E-6) {
            return;
        }
        float share = boss.getHealth() / boss.getMaxHealth();
        hp.addOrReplacePermanentModifier(new AttributeModifier(MODIFIER, factor - 1,
                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        boss.setHealth(share * boss.getMaxHealth());
    }
}
