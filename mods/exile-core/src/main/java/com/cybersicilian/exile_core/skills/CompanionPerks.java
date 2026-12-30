package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.animal.Wolf;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Perks on the animals you ride and pet (#2421). A pet is NicheActs' (sneak-use with an empty hand on an animal); this
 * class also marks who petted it.
 * <ul>
 *   <li><b>Riding's Bond</b>: the living mount you ride is downed instead of killed (once a day each): it stays on one
 *       health, throws you, and limps for a minute.</li>
 *   <li><b>Petting's Pack Leader</b>: wolves you've petted, wild or tame, within 16 blocks go for whatever you strike
 *       and whatever strikes you.</li>
 *   <li><b>Petting's Emotional Support</b>: with an animal you've petted within 4 blocks, fear and tiredness wear off
 *       you (any effect whose id ends in "fear" or "tired", and mining fatigue).</li>
 * </ul>
 */
public final class CompanionPerks {
    public static final String BOND = "riding.bond", PACK_LEADER = "petting.pack_leader", SUPPORT = "petting.emotional_support";
    static final double PACK = 16, BESIDE = 4;
    static final int LIMP = 1200;
    private static final String PETTED_BY = "exile_petted_by", DOWNED_DAY = "exile_bond_downed";

    private CompanionPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CompanionPerks::onPet);
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, CompanionPerks::onDeath);
        NeoForge.EVENT_BUS.addListener(CompanionPerks::onHit);
        NeoForge.EVENT_BUS.addListener(CompanionPerks::onTick);
    }

    private static void onPet(PlayerInteractEvent.EntityInteract e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getHand() == InteractionHand.MAIN_HAND && p.isShiftKeyDown()
                && e.getItemStack().isEmpty() && e.getTarget() instanceof Animal a && NicheActs.real(p)) {
            a.getPersistentData().putUUID(PETTED_BY, p.getUUID());
        }
    }

    public static boolean trusts(LivingEntity mob, net.minecraft.world.entity.player.Player p) {
        return PerkAction.active(mob,"calm") && PerkAction.state(mob).hasUUID("friend")
                && PerkAction.state(mob).getUUID("friend").equals(p.getUUID());
    }

    private static boolean pettedBy(LivingEntity a, ServerPlayer p) {
        var d = a.getPersistentData();
        return d.hasUUID(PETTED_BY) && d.getUUID(PETTED_BY).equals(p.getUUID());
    }

    /** Bond. */
    private static void onDeath(LivingDeathEvent e) {
        LivingEntity mount = e.getEntity();
        if (e.isCanceled() || !(mount.getControllingPassenger() instanceof ServerPlayer p) || !(mount instanceof Animal)
                || !NicheActs.real(p) || !ExileSkills.has(p, BOND)) return;
        long day = mount.level().getDayTime() / 24000L;
        var d = mount.getPersistentData();
        if (d.contains(DOWNED_DAY) && d.getLong(DOWNED_DAY) == day) return;
        d.putLong(DOWNED_DAY, day);
        e.setCanceled(true);
        mount.setHealth(1.0F);
        mount.ejectPassengers();
        MountCare.home((Animal) mount,p);
        mount.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, LIMP, 2));
        mount.level().playSound(null, mount.blockPosition(), SoundEvents.HORSE_HURT, SoundSource.NEUTRAL, 1.0F, 0.6F);
    }

    /** Pack Leader: a blow given or taken. */
    private static void onHit(LivingIncomingDamageEvent e) {
        LivingEntity hit = e.getEntity();
        if (e.getAmount() <= 0 || hit.level().isClientSide()) return;
        if (e.getSource().getEntity() instanceof ServerPlayer p && hit != p) rally(p, hit);
        if (hit instanceof ServerPlayer p && e.getSource().getEntity() instanceof LivingEntity foe && foe != p) rally(p, foe);
    }

    private static void rally(ServerPlayer p, LivingEntity foe) {
        if (foe instanceof Wolf || !NicheActs.real(p) || !ExileSkills.has(p, PACK_LEADER)) return;
        for (Wolf w : p.level().getEntitiesOfClass(Wolf.class, p.getBoundingBox().inflate(PACK),
                w -> w.isAlive() && !w.isOrderedToSit() && pettedBy(w, p) && (!w.isTame() || w.isOwnedBy(p)))) {
            w.setTarget(foe);
        }
    }

    /** Emotional Support, every two seconds. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 40 != 0 || !NicheActs.real(p) || !ExileSkills.has(p, SUPPORT)) return;
        if (p.level().getEntitiesOfClass(Animal.class, p.getBoundingBox().inflate(BESIDE), a -> a.isAlive() && pettedBy(a, p)).isEmpty()) return;
        List<MobEffectInstance> off = new ArrayList<>();
        for (MobEffectInstance fx : p.getActiveEffects()) {
            boolean worn = fx.getEffect().value() == MobEffects.DIG_SLOWDOWN.value() || fx.getEffect().unwrapKey()
                    .map(k -> k.location().getPath().endsWith("fear") || k.location().getPath().endsWith("tired")).orElse(false);
            if (worn) off.add(fx);
        }
        for (MobEffectInstance fx : off) p.removeEffect(fx.getEffect());
    }
}
