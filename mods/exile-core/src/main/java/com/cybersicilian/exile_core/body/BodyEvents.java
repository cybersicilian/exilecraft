package com.cybersicilian.exile_core.body;

import com.cybersicilian.exile_core.net.ToClient;

import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyPenalties;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.body.Treatments;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.RoomClimates;
import java.util.Map;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import com.cybersicilian.exile_core.house.Sleep;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The body's once-a-second update (Design tab: The body; Sickness): Vitality sets part maxima, hits spoil bandages,
 * untreated wounds turn infected, rest heals, sicknesses wear off, penalties are applied as attribute modifiers, and
 * the HUD gets what changed. A bed in a good home heals the torso and cures lung sickness.
 */
public final class BodyEvents {
    static final ResourceLocation LEGS = id("legs");
    static final ResourceLocation SWING = id("swing");
    static final ResourceLocation WORK = id("work");

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "body/" + path);
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (player.tickCount % 20 != 0 || !player.isAlive()) return;
        update(player);
    }

    @SubscribeEvent
    public void onHurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof ServerPlayer player && event.getNewDamage() > 0) {
            ExileBody.data(player).lastHurtTick = player.level().getGameTime();
        }
    }

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ExileBody.data(player).last = null;
    }

    @SubscribeEvent
    public void onRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) ExileBody.data(player).last = null;
    }

    @SubscribeEvent
    public void onSleepFinished(SleepFinishedTimeEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            if (!player.isSleeping()) continue;
            HerbalCare.sleep(player);
            // Room protection is local. The home score travels with the player and needs a separate bed check.
            boolean atHome = player.getSleepingPos().filter(pos -> Sleep.sleptAtHome(player, pos)).isPresent();
            double home = atHome ? ExileXp.of(player).homeScore() : 0;
            BodyHealth body = ExileBody.health(player);
            if (body != null) {
                double healed = Treatments.bed(body, home, ExileBody.cfg());
                if (healed > 0) ExileBody.backend.heal(player, BodyPart.TORSO, (float) healed);
            }
            if (atHome && Treatments.goodHome(home, ExileBody.cfg())) ExileBody.cure(player, Sickness.Cure.GOOD_HOME_BED);
            if (RoomClimates.inRoom(level, player.blockPosition()) != null) {
                ExileBody.cure(player, Sickness.Cure.SEALED_ROOM_BED);  // the bends sleep off in any sealed room (#1170)
            }
        }
    }

    static void update(ServerPlayer player) {
        BodyData d = ExileBody.data(player);
        HerbalCare.tick(player, d.medicine);
        long now = player.level().getGameTime();
        BodyHealth body = ExileBody.backend.read(player);
        if (body != null) {
            int bonus = ExileBody.limbBonus(player);
            for (BodyPart p : BodyPart.values()) {
                int want = BodyHealth.maxHealth(p, bonus, ExileBody.cfg());
                if (body.max(p) != want) {
                    ExileBody.backend.setMax(player, p, want);
                    body.setMax(p, want);
                }
            }
            if (d.previous != null) {
                for (BodyPart p : BodyPart.values()) {
                    if (body.health(p) < d.previous.health(p) - 1e-3) {
                        d.wounds.hit(p);
                        d.lastHurtTick = now;
                    }
                }
            }
            if (d.wounds.tick(body, 1, ExileBody.cfg(), () ->
                    SicknessSources.warded(player, Sickness.INFECTION) ? 0 : Characters.sicknessScale(player, Sickness.INFECTION)
                            * HerbalCare.susceptibility(d.medicine))) {
                ExileBody.sicken(player, Sickness.INFECTION);
            }
            double since = (now - d.lastHurtTick) / 20.0;
            Map<BodyPart, Double> healed = Treatments.rest(body, d.wounds, 1, since, d.penalties.healing()
                    * (d.medicine.active(com.cybersicilian.exile.rules.body.Herbalism.Herb.GOLDENROD) ? 1.5 : 1), ExileBody.cfg());
            healed.forEach((p, h) -> ExileBody.backend.heal(player, p, h.floatValue()));
            d.previous = body.copy();
        }
        for (Sickness s : d.sicknesses.tick(1)) {
            ExileBody.feel(player, false);   // over it: the body figure clears; the Ledger's Body page names what it was
        }
        BodyHealth view = body != null ? body : BodyHealth.full(0, ExileBody.cfg());
        d.penalties = BodyPenalties.of(view, d.sicknesses, ExileBody.cfg(),
                com.cybersicilian.exile_core.skills.GritPerks.relief(player,view));
        apply(player, d.penalties);
        sync(player, d, body);
    }

    static void apply(ServerPlayer player, BodyPenalties p) {
        modify(player, Attributes.MOVEMENT_SPEED, LEGS, p.moveSpeed() - 1);
        modify(player, Attributes.ATTACK_DAMAGE, SWING, p.swing() - 1);
        modify(player, Attributes.BLOCK_BREAK_SPEED, WORK, p.work() - 1);
        if (!p.sprint() && player.isSprinting()) player.setSprinting(false);
        if (p.dropOffhand()) {
            ItemStack off = player.getOffhandItem();
            if (!off.isEmpty()) {
                player.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
                player.drop(off, true);
            }
        }
        if (p.nausea() && !HerbalCare.settled(ExileBody.data(player).medicine) && !player.hasEffect(MobEffects.CONFUSION) && player.getRandom().nextInt(20) == 0) {
            player.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 160, 0, false, false, true));
        }
    }

    private static void modify(ServerPlayer player, Holder<Attribute> attribute, ResourceLocation id, double amount) {
        AttributeInstance inst = player.getAttribute(attribute);
        if (inst == null) return;
        AttributeModifier old = inst.getModifier(id);
        var operation = AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL;
        if (Math.abs(amount) < 1e-4) {
            if (old != null) inst.removeModifier(id);
        } else if (old == null || old.amount() != amount || old.operation() != operation) {
            inst.addOrUpdateTransientModifier(new AttributeModifier(id, amount, operation));
        }
    }

    static void sync(ServerPlayer player, BodyData d, BodyHealth body) {
        float[] f = new float[BodyPart.values().length];
        int bandaged = 0;
        int splinted = 0;
        for (BodyPart p : BodyPart.values()) {
            f[p.ordinal()] = body == null ? 1f : (float) body.fraction(p);
            if (d.wounds.bandaged(p)) bandaged |= 1 << p.ordinal();
            if (d.wounds.splinted(p)) splinted |= 1 << p.ordinal();
        }
        int sick = BodySync.conditions(d.sicknesses);
        BodyPenalties p = d.penalties;
        BodySync msg = new BodySync(body != null, f, bandaged, splinted, sick, (float) p.visionBlur(), !p.sprint(),
                p.nausea() && !HerbalCare.settled(d.medicine), d.medicine.load(), d.medicine.mask());
        if (msg.sameAs(d.last)) return;
        d.last = msg;
        ToClient.send(player, msg);
    }
}
