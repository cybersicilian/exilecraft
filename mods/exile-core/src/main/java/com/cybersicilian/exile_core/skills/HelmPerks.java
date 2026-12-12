package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Helm's perks that need no ship mod of their own (#2421). "Aboard" is riding a boat, or any vehicle whose id names a
 * boat or a ship (the ship mods' seats).
 * <ul>
 *   <li><b>Steady Deck</b>: aboard, nausea and seasickness wear off at once.</li>
 *   <li><b>Man Overboard</b>: aboard, use a lead on a player in the water and they're hauled into a free seat, or
 *       pulled to your side when the boat is full. The lead isn't used up.</li>
 *   <li><b>Dark Running</b>: at night, aboard with no light in anyone's hand on board, nothing more than 32 blocks
 *       off can see you.</li>
 * </ul>
 * Ice Run (boat steering is worked out on the steering player's client) and Hard About (a ship mod's controls) wait in
 * perk_status/deferred.json.
 */
public final class HelmPerks {
    public static final String STEADY_DECK = "helm.steady_deck", MAN_OVERBOARD = "helm.man_overboard",
            DARK_RUNNING = "helm.dark_running", ICE_RUN = "helm.ice_run", HARD_ABOUT = "helm.hard_about";
    static final int EVERY = 10;
    static final double DARK_SIGHT = 32, HAUL = 0.6;

    private HelmPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HelmPerks::onTick);
        NeoForge.EVENT_BUS.addListener(HelmPerks::onUseEntity);
        NeoForge.EVENT_BUS.addListener(HelmPerks::onVisibility);
    }

    /** Riding a boat or a ship's seat. Smuggling's Rum Run reads it too. */
    public static boolean aboard(Entity e) {
        Entity v = e.getVehicle();
        if (v == null) return false;
        if (v instanceof Boat) return true;
        String path = BuiltInRegistries.ENTITY_TYPE.getKey(v.getType()).getPath();
        return path.contains("boat") || path.contains("ship");
    }

    /** Steady Deck (nausea/seasickness), Ice Run (sharp boat carving on ice), Hard About (pivot on the spot). */
    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !aboard(p)) return;
        Entity vessel = p.getVehicle();
        if (vessel != null && vessel.getControllingPassenger() == p && NicheActs.real(p)) {
            if (vessel instanceof Boat boat && p.level().getBlockState(boat.blockPosition().below()).is(net.minecraft.tags.BlockTags.ICE)
                    && ExileSkills.has(p, ICE_RUN)) {
                carveIce(boat);
            }
            if (p.isShiftKeyDown() && vessel.getDeltaMovement().horizontalDistance() < 0.15 && ExileSkills.has(p, HARD_ABOUT)) {
                hardAbout(vessel, p);
            }
        }
        if (p.tickCount % EVERY != 0 || !ExileSkills.has(p, STEADY_DECK)) return;
        List<MobEffectInstance> off = new ArrayList<>();
        for (MobEffectInstance fx : p.getActiveEffects()) {
            if (fx.is(MobEffects.CONFUSION) || fx.getEffect().unwrapKey().map(k -> k.location().getPath().contains("seasick")).orElse(false)) {
                off.add(fx);
            }
        }
        for (MobEffectInstance fx : off) p.removeEffect(fx.getEffect());
    }

    /** Ice Run: aligns boat horizontal drift along its forward heading so it turns sharply on ice. */
    static void carveIce(Boat boat) {
        Vec3 vel = boat.getDeltaMovement();
        double speed = Math.hypot(vel.x, vel.z);
        if (speed < 0.05) return;
        float rad = boat.getYRot() * ((float) Math.PI / 180F);
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        boat.setDeltaMovement(fx * speed, vel.y, fz * speed);
        boat.hurtMarked = true;
    }

    /** Hard About: pivots a stationary boat/ship smoothly toward the helmsman's look yaw without drifting. */
    static void hardAbout(Entity vessel, ServerPlayer helm) {
        float diff = net.minecraft.util.Mth.wrapDegrees(helm.getYRot() - vessel.getYRot());
        if (Math.abs(diff) < 2F) return;
        float step = net.minecraft.util.Mth.clamp(diff, -12F, 12F);
        vessel.setYRot(vessel.getYRot() + step);
        vessel.setDeltaMovement(0, vessel.getDeltaMovement().y, 0);
        vessel.hurtMarked = true;
    }

    /** Man Overboard: a lead thrown from aboard to a player in the water. */
    private static void onUseEntity(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !e.getItemStack().is(Items.LEAD)
                || !(e.getTarget() instanceof Player friend) || friend == p || !friend.isInWater() || friend.isPassenger()
                || !aboard(p) || !NicheActs.real(p) || !ExileSkills.has(p, MAN_OVERBOARD)) return;
        Entity boat = p.getVehicle();
        if (!friend.startRiding(boat, false)) {
            Vec3 pull = p.position().subtract(friend.position()).normalize().scale(HAUL);
            friend.setDeltaMovement(pull.x, Math.max(pull.y, 0.3), pull.z);
            friend.hurtMarked = true;
        }
        p.level().playSound(null, friend.blockPosition(), SoundEvents.LEASH_KNOT_PLACE, SoundSource.PLAYERS, 1.0F, 1.0F);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    /** Dark Running: an unlit boat at night can't be seen from beyond 32 blocks. */
    private static void onVisibility(LivingEvent.LivingVisibilityEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getLookingEntity() == null || !aboard(p) || !LocalSky.isNightAt(p.level(), p.blockPosition())
                || p.distanceToSqr(e.getLookingEntity()) <= DARK_SIGHT * DARK_SIGHT || !ExileSkills.has(p, DARK_RUNNING)) return;
        for (Entity aboard : p.getVehicle().getPassengers()) {
            if (aboard instanceof Player crew && (lit(crew.getMainHandItem()) || lit(crew.getOffhandItem()))) return;
        }
        e.modifyVisibility(0);
    }

    /** A held light: any block that gives off light. */
    static boolean lit(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().getLightEmission() > 0;
    }
}
