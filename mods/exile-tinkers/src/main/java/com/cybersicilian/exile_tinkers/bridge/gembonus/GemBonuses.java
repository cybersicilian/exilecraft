package com.cybersicilian.exile_tinkers.bridge.gembonus;

import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.world.weather.Sky;
import dev.shadowsoffire.apotheosis.socket.gem.bonus.GemBonus;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.EntityMountEvent;
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * The hooks behind Exile Tinkers' custom gem bonus types (#1511): registers their codecs into Apotheosis's
 * {@link GemBonus#CODEC} map and runs the events they ride on. Gems in {@code docs/progression/gems.json} with
 * {@code bonus: hook} pick their verb by naming one of the types in data. Only gems worn in armour slots or held in the
 * main hand count (Curios jewellery is not scanned yet).
 */
public final class GemBonuses {
    /** Seconds between the worn-gem passes. */
    public static final int PASS_TICKS = 20;
    /** How long a worn effect lingers past a pass; Night Vision flickers below 200 ticks, so it is longer. */
    public static final int WORN_DURATION = 260;
    static final ResourceLocation DAY_ID = id("gem_day");
    static final ResourceLocation NIGHT_ID = id("gem_night");

    private GemBonuses() {
    }

    private static ResourceLocation id(String path) {
        return ResourceLocation.fromNamespaceAndPath("exile_tinkers", path);
    }

    /** Registers the codecs and the global hooks; call once at common setup. */
    public static void register() {
        GemBonus.CODEC.register(id("effect_ward"), EffectWardBonus.CODEC);
        GemBonus.CODEC.register(id("worn_effect"), WornEffectBonus.CODEC);
        GemBonus.CODEC.register(id("by_daylight"), ByDaylightBonus.CODEC);
        GemBonus.CODEC.register(id("sight"), SightBonus.CODEC);
        GemBonus.CODEC.register(id("aura"), AuraBonus.CODEC);
        GemBonus.CODEC.register(id("calm"), CalmBonus.CODEC);
        GemBonus.CODEC.register(id("mount_ward"), MountWardBonus.CODEC);
        GemBonus.CODEC.register(id("storm_call"), StormCallBonus.CODEC);
        GemBonus.CODEC.register(id("skill_xp"), SkillXpBonus.CODEC);
        GemBonus.CODEC.register(id("resonant"), ResonantBonus.CODEC);
        ExileXp.boost(GemBonuses::skillXpFactor);
        ExileServices.dampSight(GemBonuses::sightFactor);
    }

    /** The factor on a player's skill XP from worn Scholar gems. */
    public static double skillXpFactor(ServerPlayer player) {
        double f = 1;
        for (var w : WornGems.of(player, SkillXpBonus.class)) {
            f += w.value();
        }
        return f;
    }

    /** The factor on how well {@code observer} notices {@code target} from the target's worn Unseen gems. */
    public static double sightFactor(LivingEntity observer, LivingEntity target) {
        double cut = 0;
        for (var w : WornGems.of(target, SightBonus.class)) {
            cut += w.value();
        }
        return Math.max(0, 1 - cut);
    }

    /** One pass over a player's worn gems: worn effects, the day/night attribute and always-on auras. */
    public static void pass(Player player) {
        for (var w : WornGems.of(player, WornEffectBonus.class)) {
            if (w.bonus().when().holds(player)) {
                player.addEffect(new MobEffectInstance(w.bonus().effect(), WORN_DURATION, (int) w.value(), true, false));
            }
        }
        for (AttributeInstance a : player.getAttributes().getSyncableAttributes()) {
            a.removeModifier(DAY_ID);
            a.removeModifier(NIGHT_ID);
        }
        boolean day = player.level().isDay();
        for (var w : WornGems.of(player, ByDaylightBonus.class)) {
            var attribute = day ? w.bonus().day() : w.bonus().night();
            AttributeInstance inst = player.getAttribute(attribute);
            if (inst != null) {
                ResourceLocation key = day ? DAY_ID : NIGHT_ID;
                double amount = w.value() + (inst.getModifier(key) == null ? 0 : inst.getModifier(key).amount());
                inst.removeModifier(key);
                inst.addTransientModifier(new AttributeModifier(key, amount, w.bonus().operation()));
            }
        }
        for (var w : WornGems.of(player, AuraBonus.class)) {
            if (!w.bonus().onHurt()) {
                w.bonus().pulse(player, w.gem().purity());
            }
        }
    }

    @SubscribeEvent
    public static void onTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!player.level().isClientSide && player.tickCount % PASS_TICKS == 0) {
            pass(player);
        }
    }

    /** Effect ward: a listed effect isn't applied to a wearer whose gem guards it (at the gem's chance). */
    @SubscribeEvent
    public static void onEffect(MobEffectEvent.Applicable event) {
        LivingEntity who = event.getEntity();
        if (who.level().isClientSide) {
            return;
        }
        for (var w : WornGems.of(who, EffectWardBonus.class)) {
            if (w.bonus().guards(event.getEffectInstance().getEffect()) && who.getRandom().nextFloat() < w.value()) {
                event.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
                return;
            }
        }
    }

    /** Calm: a neutral mob doesn't take a calm wearer as its target unless the wearer is who hurt it. */
    @SubscribeEvent
    public static void onTarget(LivingChangeTargetEvent event) {
        if (event.getEntity() instanceof Mob mob && mob instanceof NeutralMob
                && event.getNewAboutToBeSetTarget() instanceof Player wearer
                && mob.getLastHurtByMob() != wearer && !WornGems.of(wearer, CalmBonus.class).isEmpty()) {
            event.setCanceled(true);
        }
    }

    /** Mount ward: a mount carrying a wearer takes less harm. */
    @SubscribeEvent
    public static void onMountHurt(LivingIncomingDamageEvent event) {
        float cut = 0;
        for (var rider : event.getEntity().getPassengers()) {
            if (rider instanceof LivingEntity who) {
                cut = Math.max(cut, WornGems.max(who, MountWardBonus.class));
            }
        }
        if (cut > 0) {
            event.setAmount(event.getAmount() * (1 - Math.min(cut, 1)));
        }
    }

    /** Mount ward: nothing throws the wearer from the saddle; sneaking still gets down. */
    @SubscribeEvent
    public static void onDismount(EntityMountEvent event) {
        if (event.isDismounting() && event.getEntityMounting() instanceof Player rider && !rider.isShiftKeyDown()
                && event.getEntityBeingMounted().isAlive() && WornGems.max(rider, MountWardBonus.class) > 0) {
            event.setCanceled(true);
        }
    }

    /** Storm call: in a thunderstorm a critical hit calls lightning down on the target. */
    @SubscribeEvent
    public static void onCrit(CriticalHitEvent event) {
        Player player = event.getEntity();
        if (!event.isVanillaCritical() || !(player.level() instanceof ServerLevel level) || !Sky.thunderingNear(level, player.blockPosition())) {
            return;
        }
        for (var w : WornGems.of(player, StormCallBonus.class)) {
            if (player.getRandom().nextFloat() < w.value()) {
                strike(level, event.getTarget());
                return;
            }
        }
    }

    private static void strike(ServerLevel level, net.minecraft.world.entity.Entity target) {
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
        if (bolt != null) {
            bolt.moveTo(target.position());
            level.addFreshEntity(bolt);
        }
    }
}
