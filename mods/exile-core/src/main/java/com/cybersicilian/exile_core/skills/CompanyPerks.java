package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Perks shared with whoever is near (#2421):
 * <ul>
 *   <li><b>Carousing's Toast</b>: what an alcoholic drink ({@code #exile_core:drinks/alcoholic}) does to you, it does
 *       to every other player within 8 blocks, as a round shared.</li>
 *   <li><b>Pest Control's Pied Piper</b>: play any instrument and the vermin ({@code #exile_core:vermin}) within 16
 *       blocks follow you for ten seconds, harmless.</li>
 *   <li><b>Cursed's Pass It On</b>: give a binding piece to a ready ally without forcing them to wear it.</li>
 * </ul>
 */
public final class CompanyPerks {
    public static final String TOAST = "carousing.toast", PIED_PIPER = "pest_control.pied_piper", PASS_IT_ON = "cursed.pass_it_on";
    static final double TOAST_REACH = 8, PIPE_REACH = 16;
    static final int PIPING = 200;

    /** Toast: each drinker's effects as they raised the mug. */
    private static final Map<UUID, Map<Holder<MobEffect>, Integer>> BEFORE = new ConcurrentHashMap<>();
    /** Pied Piper: each following pest's piper and until when. */
    private record Piping(ServerPlayer piper, long until) {}
    private static final Map<Mob, Piping> FOLLOWING = new WeakHashMap<>();

    private CompanyPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(CompanyPerks::onStart);
        NeoForge.EVENT_BUS.addListener(CompanyPerks::onFinish);
        NeoForge.EVENT_BUS.addListener(CompanyPerks::onServerTick);
    }

    private static void onStart(LivingEntityUseItemEvent.Start e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !TavernPerks.round(e.getItem()) || !ExileSkills.has(p, TOAST)) return;
        Map<Holder<MobEffect>, Integer> had = new HashMap<>();
        for (MobEffectInstance fx : p.getActiveEffects()) had.put(fx.getEffect(), fx.getDuration());
        BEFORE.put(p.getUUID(), had);
    }

    private static void onFinish(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !TavernPerks.round(e.getItem())) return;
        TavernPerks.shared(p);
        Map<Holder<MobEffect>, Integer> had = BEFORE.remove(p.getUUID());
        if (had == null || !NicheActs.real(p) || !ExileSkills.has(p, TOAST)) return;
        for (MobEffectInstance fx : java.util.List.copyOf(p.getActiveEffects())) {
            if (fx.getDuration() <= had.getOrDefault(fx.getEffect(), -1)) continue;   // not from this drink
            for (ServerPlayer mate : p.level().getEntitiesOfClass(ServerPlayer.class, p.getBoundingBox().inflate(TOAST_REACH), o -> o != p && o.distanceToSqr(p) <= TOAST_REACH * TOAST_REACH && TavernPerks.drinking(o))) {
                mate.addEffect(new MobEffectInstance(fx), p);
            }
        }
    }

    static void pipe(ServerPlayer p) {
        if (!NicheActs.real(p) || !ExileSkills.has(p, PIED_PIPER)) return;
        long until = p.level().getGameTime() + PIPING;
        for (Mob m : p.level().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(PIPE_REACH), m -> m.isAlive() && m.getType().is(com.cybersicilian.exile_core.character.OddVerbs.VERMIN))) {
            m.setTarget(null);
            FOLLOWING.put(m, new Piping(p, until));
        }
    }

    private static void onServerTick(ServerTickEvent.Post e) {
        if (FOLLOWING.isEmpty() || e.getServer().getTickCount() % 10 != 0) return;
        for (Iterator<Map.Entry<Mob, Piping>> it = FOLLOWING.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<Mob, Piping> f = it.next();
            Mob m = f.getKey();
            ServerPlayer piper = f.getValue().piper();
            if (!m.isAlive() || piper.isRemoved() || m.level() != piper.level() || m.level().getGameTime() > f.getValue().until()) {
                it.remove();
                continue;
            }
            m.setTarget(null);
            if (m.distanceToSqr(piper) > 4) m.getNavigation().moveTo(piper, 1.1);
        }
    }

    private static EquipmentSlot bound(ServerPlayer p) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() != EquipmentSlot.Type.HUMANOID_ARMOR) continue;
            var worn=p.getItemBySlot(slot);
            if (!worn.isEmpty() && EnchantmentHelper.has(worn, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE)) return slot;
        }
        return null;
    }

    static void registerHandoff() {
        PerkAction.add("cursed.pass_it_on", "an empty hand, binding gear and a willing ally", "Aim at a crouching party member with an empty main hand. Pass them one bound piece, boots first.",
                c -> c.h.isEmpty() && c.ally() && c.target.isShiftKeyDown()
                        && ((ServerPlayer)c.target).getMainHandItem().isEmpty() && bound(c.p)!=null,
                c -> {
                    var friend=(ServerPlayer)c.target;
                    var slot=bound(c.p);
                    if (slot==null || !friend.getMainHandItem().isEmpty() || !friend.isAlive()) return false;
                    var worn=c.p.getItemBySlot(slot);
                    c.p.setItemSlot(slot,ItemStack.EMPTY);
                    friend.setItemInHand(InteractionHand.MAIN_HAND,worn);
                    PerkAction.sound(c.p,SoundEvents.ENCHANTMENT_TABLE_USE,.5f);
                    return true;
                });
    }
}
