package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile_core.company.Fellows;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.UUID;
import com.cybersicilian.exile_core.character.Characters;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.entity.player.CriticalHitEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingKnockBackEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Hugging's and Licking's perks (#2421). A hug and a lick are {@link NicheActs}' (sneak-use with an empty hand, on a
 * player or a block); it calls {@link #hugged} and {@link #licked}. The rest are sneak-uses of their own:
 * <ul>
 *   <li><b>Pep Talk</b>: a hug refills your friend's stamina.</li>
 *   <li><b>Long Embrace</b>: holding still together for two seconds mends an injured arm or leg.</li>
 *   <li><b>Shoulder to Cry On</b>: a hug clears your friend's fear and, with First Aid, numbs their wound pain for a
 *       minute (its morphine).</li>
 *   <li><b>Bear Hug</b>: sneak-use an empty hand on a foe (not a boss) and you hold it two seconds (once every ten).</li>
 *   <li><b>Frozen Pole</b>: lick ice and you stick fast three seconds: you can't move, and nothing can knock you back.</li>
 *   <li><b>Lick Your Wounds</b>: any lick stops a cut bleeding.</li>
 *   <li><b>Toad Lick</b>: sneak-use an empty hand on a frog for a ten-second vision in which hostiles within 32 blocks
 *       glow (once a minute).</li>
 *   <li><b>Tastes Like Victory</b>: within ten seconds of a kill, sneak-use your melee weapon in the air to lick it;
 *       your next melee hit lands as a critical (half again).</li>
 * </ul>
 */
public final class HugLickPerks {
    public static final String PEP_TALK = "hugging.pep_talk", LONG_EMBRACE = "hugging.long_embrace",
            SHOULDER = "hugging.shoulder_to_cry_on", BEAR_HUG = "hugging.bear_hug", FROZEN_POLE = "licking.frozen_pole",
            LICK_WOUNDS = "licking.lick_your_wounds", TOAD_LICK = "licking.toad_lick", VICTORY = "licking.tastes_like_victory";
    static final int HOLD = 40, HOLD_EVERY = 200, STUCK = 60, VISION = 200, VISION_EVERY = 1200, AFTER_KILL = 200, NUMB = 1200;
    static final float EMBRACE_KNIT = 4F, CRIT = 1.5F;
    static final double VISION_RANGE = 32;
    private static final String KILLED_AT = "exile_last_kill", PRIMED = "exile_victory_lick";
    private static final ResourceLocation MORPHINE = ResourceLocation.fromNamespaceAndPath("firstaid", "morphine");

    private record Anchor(java.util.UUID owner, BlockPos ice, Vec3 feet, long until) {}
    private static final WeakHashMap<ServerPlayer,Anchor> STUCK_TO = new WeakHashMap<>();

    private HugLickPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onUseEntity);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onUseItem);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::onKill);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::crit);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::projectile);
        NeoForge.EVENT_BUS.addListener(HugLickPerks::landed);
        ServerPerkTicks.add(e -> {
            var p = (ServerPlayer)e.getEntity();
            hold(p);
            embrace(p);
        });
    }

    private record Hold(UUID owner, UUID guest, Vec3 here, Vec3 there, long until) {}
    private static final WeakHashMap<ServerPlayer,List<Hold>> EMBRACES = new WeakHashMap<>();

    static boolean friend(ServerPlayer p, ServerPlayer q) {
        return q != null && q != p && q.level() == p.level() && p.isAlive() && q.isAlive() && !p.isSpectator()
                && !q.isSpectator() && !p.isSleeping() && !q.isSleeping() && p.distanceToSqr(q) <= 9
                && Fellows.sameParty(p,q) && p.hasLineOfSight(q);
    }

    private static void embrace(ServerPlayer p) {
        var holds = EMBRACES.get(p);
        if (holds == null) return;
        holds.removeIf(hold -> {
            var q = Characters.awake(p.server,hold.guest);
            if (!Characters.is(p,hold.owner) || !friend(p,q) || !ExileSkills.has(p,LONG_EMBRACE)
                    || !p.getMainHandItem().isEmpty() || !p.position().closerThan(hold.here,1)
                    || !q.position().closerThan(hold.there,1) || p.hurtTime>0 || q.hurtTime>0) return true;
            if (p.level().getGameTime() < hold.until) return false;
            if (mend(q) > 0) Cue.motes(p.serverLevel(),q.getEyePosition(),net.minecraft.core.particles.ParticleTypes.HEART,5,.25);
            return true;
        });
        if (holds.isEmpty()) EMBRACES.remove(p);
    }

    private static double mend(ServerPlayer q) {
        var body = ExileBody.health(q);
        if (body == null) return ExileBody.knit(q,EMBRACE_KNIT);
        BodyPart worst = null;
        for (var part : BodyPart.values()) {
            if (part.side == BodyPart.Side.NONE || body.fraction(part) >= 1) continue;
            if (worst == null || body.fraction(part) < body.fraction(worst)) worst = part;
        }
        return worst == null ? 0 : ExileBody.knit(q,worst,EMBRACE_KNIT);
    }

    /** Party support shared by direct hugs, Group Hug and Open Arms. */
    public static void hugged(ServerPlayer p, ServerPlayer friend) {
        if (!friend(p,friend)) return;
        if (ExileSkills.has(p, PEP_TALK)) Stamina.refill(friend);
        if (ExileSkills.has(p, LONG_EMBRACE)) {
            var holds = EMBRACES.computeIfAbsent(p,key -> new ArrayList<>());
            holds.removeIf(h -> Characters.is(friend,h.guest));
            holds.add(new Hold(Characters.id(p),Characters.id(friend),p.position(),friend.position(),p.level().getGameTime()+40));
        }
        if (ExileSkills.has(p, SHOULDER)) {
            clear(friend, "fear");
            BuiltInRegistries.MOB_EFFECT.getHolder(MORPHINE).ifPresent(h -> friend.addEffect(new MobEffectInstance(h, NUMB, 0)));
        }
    }

    /** A lick given (NicheActs, rationed there). */
    public static void licked(ServerPlayer p, BlockPos at, BlockState state) {
        if (ExileSkills.has(p, LICK_WOUNDS)) WardBonds.staunch(p);
        if (state.is(BlockTags.ICE) && ExileSkills.has(p, FROZEN_POLE)) {
            if (p.isPassenger()) return;
            STUCK_TO.put(p,new Anchor(Characters.id(p),at.immutable(),p.position(),p.level().getGameTime()+STUCK));
            hold(p);
            p.level().playSound(null, p.blockPosition(), SoundEvents.GLASS_HIT, SoundSource.PLAYERS, 1.0F, 1.6F);
        }
    }

    /** Takes off every effect whose id ends in {@code tail}. */
    private static void clear(LivingEntity who, String tail) {
        List<MobEffectInstance> off = new ArrayList<>();
        for (MobEffectInstance fx : who.getActiveEffects()) {
            if (fx.getEffect().unwrapKey().map(k -> k.location().getPath().endsWith(tail)).orElse(false)) off.add(fx);
        }
        for (MobEffectInstance fx : off) who.removeEffect(fx.getEffect());
    }

    /** Bear Hug and Toad Lick. */
    private static void onUseEntity(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || !p.isShiftKeyDown()
                || !e.getItemStack().isEmpty() || !NicheActs.real(p)) return;
        Entity target = e.getTarget();
        if (target instanceof Mob foe && foe instanceof Enemy && !foe.getType().is(Tags.EntityTypes.BOSSES)
                && foe.isAlive() && !p.isAlliedTo(foe) && !p.isSpectator() && p.hasLineOfSight(foe) && p.distanceToSqr(foe)<=9
                && ExileSkills.has(p, BEAR_HUG) && NicheActs.rationed(p, "bear_hug", HOLD_EVERY)) {
            foe.getNavigation().stop();
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, HOLD, 9), p);
            foe.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, HOLD, 9), p);
            p.level().playSound(null, foe.blockPosition(), SoundEvents.ARMOR_EQUIP_LEATHER.value(), SoundSource.PLAYERS, 1.0F, 0.6F);
        } else if (frog(target) && ExileSkills.has(p, TOAD_LICK) && NicheActs.rationed(p, "toad_lick", VISION_EVERY)) {
            p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, VISION / 2, 0, false, false));
            PerkAction.start(p,"ribbitVision",VISION);
            e.setCanceled(true);
            e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        }
    }

    private static boolean frog(Entity e) {
        return e.isAlive() && BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString().equals("ribbits:ribbit");
    }

    public static boolean vision(ServerPlayer p) { return PerkAction.active(p,"ribbitVision"); }

    /** Tastes Like Victory: the lick itself. */
    private static void onUseItem(PlayerInteractEvent.RightClickItem e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isShiftKeyDown() || e.getHand() != InteractionHand.MAIN_HAND
                || !NicheActs.real(p) || e.isCanceled()) return;
        var held = e.getItemStack();
        if (CombatEvents.classOf(held) == null && !CombatEvents.isGun(held)
                && !(held.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem)
                && !(held.getItem() instanceof net.minecraft.world.item.TridentItem)
                && !held.is(net.minecraft.tags.ItemTags.SWORDS) && !held.is(net.minecraft.tags.ItemTags.AXES)) return;
        var data = PerkAction.state(p);
        if (!data.contains(KILLED_AT) || p.level().getGameTime() - data.getLong(KILLED_AT) > AFTER_KILL || !ExileSkills.has(p, VICTORY)) return;
        data.remove(KILLED_AT);
        data.putBoolean(PRIMED, true);
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        p.level().playSound(null, p.blockPosition(), SoundEvents.GENERIC_EAT, SoundSource.PLAYERS, 0.6F, 1.4F);
    }

    private static void onKill(LivingDeathEvent e) {
        if (!e.isCanceled() && e.getSource().getEntity() instanceof ServerPlayer p && e.getEntity() != p && ExileSkills.has(p,VICTORY)) {
            PerkAction.state(p).putLong(KILLED_AT, p.level().getGameTime());
        }
    }

    private static boolean primed(ServerPlayer p) {
        return ExileSkills.has(p,VICTORY) && PerkAction.state(p).getBoolean(PRIMED);
    }

    private static void crit(CriticalHitEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !primed(p)) return;
        e.setCriticalHit(true);
        e.setDamageMultiplier(Math.max(e.getDamageMultiplier(),CRIT));
    }

    private static void projectile(LivingIncomingDamageEvent e) {
        if (e.isCanceled() || e.getAmount()<=0 || !(e.getSource().getEntity() instanceof ServerPlayer p)
                || !(e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.Projectile shot)
                || e.getEntity()==p || !primed(p)) return;
        if (!(shot instanceof net.minecraft.world.entity.projectile.AbstractArrow arrow && arrow.isCritArrow()))
            e.setAmount(e.getAmount()*CRIT);
    }

    // A failed swing must not spend the charge.
    private static void landed(LivingDamageEvent.Post e) {
        if (e.getNewDamage()>0 && e.getSource().getEntity() instanceof ServerPlayer p
                && e.getEntity()!=p && primed(p)) {
            var direct = e.getSource().getDirectEntity();
            if (direct instanceof net.minecraft.world.entity.projectile.Projectile) p.crit(e.getEntity());
            else if (direct!=p) return;
            PerkAction.state(p).remove(PRIMED);
        }
    }

    private static void hold(ServerPlayer p) {
        if (STUCK_TO.isEmpty()) return;
        var anchor = STUCK_TO.get(p);
        if (anchor == null) return;
        var feet = anchor.feet();
        if (p.level().getGameTime()>=anchor.until() || !Characters.is(p,anchor.owner()) || !p.isAlive()
                || p.isPassenger() || p.distanceToSqr(feet)>64 || !p.level().hasChunkAt(anchor.ice())
                || !p.level().getBlockState(anchor.ice()).is(BlockTags.ICE)
                || !p.level().noCollision(p,p.getBoundingBox().move(feet.subtract(p.position())))) {
            STUCK_TO.remove(p);
            return;
        }
        if (p.distanceToSqr(feet)>.0001) p.connection.teleport(feet.x,feet.y,feet.z,p.getYRot(),p.getXRot());
        p.setDeltaMovement(Vec3.ZERO);
        p.fallDistance=0;
        p.hurtMarked=true;
    }

    private static void onKnockback(LivingKnockBackEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && STUCK_TO.containsKey(p)) e.setCanceled(true);
    }
}
