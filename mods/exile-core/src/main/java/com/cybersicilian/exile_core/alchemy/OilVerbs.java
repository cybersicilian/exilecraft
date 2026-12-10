package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;

/**
 * The weapon oils whose on-hit is a verb, not a mob effect (#718; roster {@code on_hit: {custom: true}}). Called from
 * {@link AlchemyEvents} for each coated hit; silver's extra bite is taken before the damage lands.
 * <ul>
 *   <li>numbing: the struck limb goes weak, so its next blows land soft (Weakness).</li>
 *   <li>sapping: a struck caster loses Resonance from the one bar.</li>
 *   <li>hooked: the target is pulled toward you.</li>
 *   <li>shatter: a raised shield is knocked down for three seconds.</li>
 *   <li>silver: the undead, and players in a silver-bane form (werewolf, vampire), take half again (silver's bane).</li>
 *   <li>sleep: the third hit on a beast puts it to sleep, for taming or penning.</li>
 * </ul>
 */
public final class OilVerbs {
    static final int NUMB_TICKS = 60, SHATTER_TICKS = 60, SLEEP_TICKS = 20 * 30, SLEEP_HITS = 3;
    static final float SAP_PER_GRADE = 5f, HOOK = 0.6f, SILVER = 1.5f;
    /** Beasts hit with sleep oil: hits so far. */
    private static final Map<LivingEntity, Integer> DROWSY = new WeakHashMap<>();

    /** One coated hit by {@code attacker} on {@code target}. */
    static void hit(LivingEntity attacker, LivingEntity target, AlchemyComponents.Coating coating) {
        int grade = coating.grade();
        switch (coating.effect()) {
            case "numbing_oil" -> target.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, NUMB_TICKS * grade, grade - 1));
            case "sapping_oil" -> {
                if (target instanceof ServerPlayer p && Spellcraft.body() != SpellBody.NONE) Spellcraft.body().addMana(p, -SAP_PER_GRADE * grade);
            }
            case "hooked_oil" -> target.knockback(HOOK, target.getX() - attacker.getX(), target.getZ() - attacker.getZ());
            case "shatter_oil" -> shatter(target);
            case "sleep_oil" -> {
                if (!(target instanceof Animal beast)) return;
                int n = DROWSY.merge(beast, 1, Integer::sum);
                if (n < SLEEP_HITS) return;
                DROWSY.remove(beast);
                beast.setTarget(null);
                beast.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, SLEEP_TICKS, 9));
                beast.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, SLEEP_TICKS, 9));
            }
            default -> ReagentOils.hit(attacker, target, coating);   // verdigris, leaden and pinch oils (#2190)
        }
    }

    /** A raised shield goes down, and can't come up again for three seconds. */
    private static void shatter(LivingEntity target) {
        if (!target.isBlocking()) return;
        ItemStack shield = target.getUseItem();
        target.stopUsingItem();
        if (target instanceof Player p) p.getCooldowns().addCooldown(shield.getItem(), SHATTER_TICKS);
        target.level().broadcastEntityEvent(target, (byte) 30);   // the shield-break sound
    }

    private static boolean silver(AlchemyComponents.Coating c) { return c != null && c.effect().equals("silver_oil"); }

    @SubscribeEvent
    public void onIncoming(LivingIncomingDamageEvent e) {
        AlchemyComponents.Coating c = ProjectileCoatings.biting(e.getSource());   // a blade's, or a coated shot's
        AlchemyComponents.Coating second = ProjectileCoatings.carriedSecond(e.getSource().getDirectEntity());   // Poisoner (#2929)
        if ((silver(c) || silver(second))
                && (e.getEntity().getType().is(EntityTypeTags.UNDEAD) || com.cybersicilian.exile_core.forms.Forms.silverBane(e.getEntity()))) {
            e.setAmount(e.getAmount() * SILVER);
            e.getEntity().getPersistentData().putLong(com.cybersicilian.exile_core.skills.WerewolfHunt.SILVER_STRUCK, e.getEntity().level().getGameTime());   // Silverscar (#2421)
        }
    }
}
