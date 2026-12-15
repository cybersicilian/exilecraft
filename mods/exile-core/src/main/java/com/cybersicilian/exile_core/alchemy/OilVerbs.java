package com.cybersicilian.exile_core.alchemy;

import com.cybersicilian.exile_core.spellcraft.SpellBody;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import com.cybersicilian.exile_core.ExileCore;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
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
 *   <li>gilt: the struck creature is gilded for ten seconds; killed while gilded, it drops its coin again, half
 *       as much again per grade (Ian, 2026-12-11, #2928: "Mint coin from kills", his one exception to "coins can't
 *       be made"). Only coin the kill already dropped is added to, so a kill that pays nothing (a farm's, a
 *       beast's) still pays nothing.</li>
 * </ul>
 */
public final class OilVerbs {
    static final int NUMB_TICKS = 60, SHATTER_TICKS = 60, SLEEP_TICKS = 20 * 30, SLEEP_HITS = 3;
    static final float SAP_PER_GRADE = 5f, HOOK = 0.6f, SILVER = 1.5f;
    /** How long a gilt-oiled hit leaves its target gilded. */
    static final int GILT_TICKS = 200;
    /** Persistent data on a gilded creature: the game time its gilding wears off, and the oil's grade. */
    static final String GILT_UNTIL = "exile_gilt_until", GILT_GRADE = "exile_gilt_grade";
    /** The money beads by gem ({@code #exile_core:coins/<gem>}); Exile Commons fills them, Core never names its items. */
    private static final List<TagKey<Item>> COINS = List.of(coins("garnet"), coins("topaz"), coins("sapphire"), coins("diamond"));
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
            case "gilt_oil" -> gild(target, grade);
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

    private static TagKey<Item> coins(String gem) {
        return TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "coins/" + gem));
    }

    /** Gilds {@code target} for {@link #GILT_TICKS}; a stronger oil's grade is never lowered by a weaker one. */
    static void gild(LivingEntity target, int grade) {
        long now = target.level().getGameTime();
        int held = gilded(target, now);
        target.getPersistentData().putLong(GILT_UNTIL, now + GILT_TICKS);
        target.getPersistentData().putInt(GILT_GRADE, Math.max(held, Math.max(1, grade)));
        if (target.level() instanceof net.minecraft.server.level.ServerLevel level) {   // the gilding shows: a glint of gold
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.WAX_ON, target.getX(), target.getY(0.5), target.getZ(),
                    6, target.getBbWidth() / 2, target.getBbHeight() / 4, target.getBbWidth() / 2, 0);
        }
    }

    /** The grade of the gilding on {@code target} at {@code now}, or 0 when it has none or it has worn off. */
    static int gilded(LivingEntity target, long now) {
        return target.getPersistentData().getLong(GILT_UNTIL) > now ? target.getPersistentData().getInt(GILT_GRADE) : 0;
    }

    /** How many more beads a gilded kill adds to a stack of {@code count}: half as much again per grade, rounded up. */
    static int giltExtra(int count, int grade) {
        return count <= 0 || grade <= 0 ? 0 : (count * grade + 1) / 2;
    }

    static boolean isCoin(ItemStack stack) {
        for (TagKey<Item> tag : COINS) if (stack.is(tag)) return true;
        return false;
    }

    /** Runs last, after the kill's own coin is among the drops (Exile Commons' {@code CoinDrops}). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onDrops(LivingDropsEvent e) {
        LivingEntity dead = e.getEntity();
        if (dead.level().isClientSide() || dead instanceof Player) return;
        int grade = gilded(dead, dead.level().getGameTime());
        if (grade <= 0) return;
        List<ItemEntity> more = new ArrayList<>();
        for (ItemEntity drop : e.getDrops()) {
            ItemStack stack = drop.getItem();
            if (!isCoin(stack)) continue;
            int extra = giltExtra(stack.getCount(), grade);
            while (extra > 0) {
                int n = Math.min(extra, stack.getMaxStackSize());
                more.add(new ItemEntity(dead.level(), drop.getX(), drop.getY(), drop.getZ(), stack.copyWithCount(n)));
                extra -= n;
            }
        }
        e.getDrops().addAll(more);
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
