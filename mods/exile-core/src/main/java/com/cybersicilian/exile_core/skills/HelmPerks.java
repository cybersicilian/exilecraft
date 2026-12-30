package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.network.protocol.game.ClientboundMoveVehiclePacket;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.LightLayer;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import com.cybersicilian.exile_core.sky.LocalSky;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.Boat;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The server authorizes manoeuvres. Only the local pilot simulates the oars. */
public final class HelmPerks {
    public static final String STEADY_DECK = "helm.steady_deck", MAN_OVERBOARD = "helm.man_overboard",
            DARK_RUNNING = "helm.dark_running", ICE_RUN = "helm.ice_run", HARD_ABOUT = "helm.hard_about";
    public static final String BRAKE = "helm.brake.";
    static final double DARK_SIGHT = 32;
    private record Brake(UUID pilot, UUID boat, long until, String perk) {}
    private static final Map<ServerPlayer,Brake> brakes = new WeakHashMap<>();

    private HelmPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HelmPerks::onTick);
        NeoForge.EVENT_BUS.addListener(HelmPerks::onTarget);
        NeoForge.EVENT_BUS.addListener(HelmPerks::onEffect);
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

    static boolean pilot(ServerPlayer p) {
        return p.getVehicle() instanceof Boat boat && boat.getControllingPassenger() == p && p.getRootVehicle() == boat;
    }

    static boolean braking(ServerPlayer p) {
        Brake b = brakes.get(p);
        return b != null && p.level().getGameTime() < b.until && pilot(p)
                && b.boat.equals(p.getVehicle().getUUID()) && b.pilot.equals(Characters.id(p)) && ExileSkills.has(p,b.perk);
    }

    static boolean manoeuvre(ServerPlayer p, boolean turn) {
        String perk = turn ? HARD_ABOUT : "helm.heave_to";
        if (!pilot(p) || !ExileSkills.has(p,perk)) return false;
        Entity boat = p.getVehicle();
        long until = p.level().getGameTime() + (turn ? 5 : 60);
        if (!braking(p) || brakes.get(p).until < until)
            brakes.put(p,new Brake(Characters.id(p),boat.getUUID(),until,perk));
        PerkAction.push(boat,boat.getDeltaMovement().multiply(0,1,0));
        FightSync.send(p,false);
        if (turn) {
            boat.setYRot(net.minecraft.util.Mth.wrapDegrees(boat.getYRot() + 180));
            p.connection.send(new ClientboundMoveVehiclePacket(boat));
        }
        Cue.done(p.serverLevel(),boat.blockPosition());
        return true;
    }

    private static boolean sickness(MobEffectInstance fx) {
        return fx.is(MobEffects.CONFUSION)
                || fx.getEffect().unwrapKey().map(k -> k.location().getPath().contains("seasick")).orElse(false);
    }

    private static void onEffect(MobEffectEvent.Applicable e) {
        if (e.getEntity() instanceof ServerPlayer p && aboard(p) && sickness(e.getEffectInstance()) && ExileSkills.has(p,STEADY_DECK))
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        if (brakes.containsKey(p)) {
            if (!braking(p)) {
                brakes.remove(p);
                FightSync.send(p,false);
            } else {
                Entity boat = p.getVehicle();
                boat.setDeltaMovement(0,boat.getDeltaMovement().y,0);
            }
        }
        if (p.tickCount%5==0) DarkVoyage.update(p);
        RescueLine.check(p);
        if (!aboard(p) || p.getActiveEffects().isEmpty() || !ExileSkills.has(p,STEADY_DECK)) return;
        for (var fx : List.copyOf(p.getActiveEffects())) if (sickness(fx)) p.removeEffect(fx.getEffect());
    }

    /** Carry speed through a turn without converting reverse travel to forward motion. */
    public static void carveIce(Boat boat) {
        Vec3 vel = boat.getDeltaMovement();
        double speed = vel.horizontalDistance();
        if (speed < 1e-5) return;
        double rad = Math.toRadians(boat.getYRot());
        double fx = -Math.sin(rad), fz = Math.cos(rad);
        if (vel.x * fx + vel.z * fz < -1e-6) speed = -speed;
        boat.setDeltaMovement(fx * speed,vel.y,fz * speed);
    }

    private static void onVisibility(LivingEvent.LivingVisibilityEvent e) {
        if (e.getLookingEntity() instanceof Mob m && hidden(e.getEntity(),m)) e.modifyVisibility(0);
    }

    private static void onTarget(LivingChangeTargetEvent e) {
        if (e.getEntity() instanceof Mob m && hidden(e.getNewAboutToBeSetTarget(),m)) e.setCanceled(true);
    }

    /** Check the entire crew, including held lights and the block light at each seat. */
    static boolean hidden(LivingEntity crew, Mob watcher) {
        if (crew == null || crew.level().isClientSide || !aboard(crew)
                || crew.distanceToSqr(watcher) <= DARK_SIGHT * DARK_SIGHT) return false;
        return dark(crew.getVehicle());
    }

    static boolean dark(Entity boat) {
        if (!(boat.getControllingPassenger() instanceof ServerPlayer pilot) || !ExileSkills.has(pilot,DARK_RUNNING)
                || !LocalSky.isNightAt(boat.level(),boat.blockPosition()) || illuminated(boat)) return false;
        for (Entity rider : boat.getPassengers()) {
            if (illuminated(rider) || rider instanceof LivingEntity r && (lit(r.getMainHandItem()) || lit(r.getOffhandItem())))
                return false;
        }
        return true;
    }

    private static boolean illuminated(Entity e) {
        return e.isOnFire() || e.isCurrentlyGlowing() || e.level().getBrightness(LightLayer.BLOCK,e.blockPosition()) > 0;
    }

    /** A held light: any block that gives off light. */
    static boolean lit(ItemStack s) {
        return s.getItem() instanceof BlockItem b && b.getBlock().defaultBlockState().getLightEmission() > 0;
    }
}
