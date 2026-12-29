package com.cybersicilian.exile_core.character;

import static com.cybersicilian.exile_core.character.FlawTrigger.Action.*;

import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/** Server only. Test only active verbs, and query surroundings only for terms reached in their gates. */
public final class FlawEvents {
    private static final WeakHashMap<ServerPlayer, Vec3> LAST = new WeakHashMap<>();

    private static final WeakHashMap<ServerPlayer, Review> REVIEWS = new WeakHashMap<>();
    private record Review(java.util.UUID character, String page) {}

    /** Leave the original lesson unclaimed. The same character can return to this passage for a second pass. */
    public static boolean needsReview(ServerPlayer p, String page) {
        if (p instanceof FakePlayer || p.isSpectator() || p.isCreative() || !Characters.created(p)) return false;
        var review = new Review(p.getData(Characters.DATA).id, page);
        var facts = new FlawFacts(p);
        facts.reread = review.equals(REVIEWS.get(p));
        boolean waiting = false;
        for (String id : Characters.verbs(p)) {
            var rule = CharacterTable.trigger(id);
            if (rule == null || !rule.matches(READ, facts::test)) continue;
            var flaw = CharacterTable.flaws().get(id);
            if (StrikeVerbs.ready(p, id)) {
                p.sendSystemMessage(Component.literal(flaw.name() + " — " + flaw.text()));
                StrikeVerbs.spend(p, id, 60);
            }
            waiting = true;
        }
        if (waiting) REVIEWS.put(p, review);
        return waiting;
    }

    static void travel(ServerPlayer p) {
        Vec3 previous = LAST.put(p, p.position());
        if (previous != null && previous.distanceToSqr(p.position()) >= 0.04) fire(STEP, new FlawFacts(p));
    }

    @SubscribeEvent
    public void jump(LivingEvent.LivingJumpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) fire(JUMP, new FlawFacts(p));
    }

    @SubscribeEvent
    public void damage(LivingDamageEvent.Post e) {
        if (e.getNewDamage() <= 0) return;
        var src = e.getSource();
        if (e.getEntity() instanceof ServerPlayer p)
            fire(HURT, new FlawFacts(p, src.getEntity(), src, e.getNewDamage()));
        if (src.getEntity() instanceof ServerPlayer p && e.getEntity() != p)
            fire(HIT, new FlawFacts(p, e.getEntity(), src, e.getNewDamage()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void kill(LivingDeathEvent e) {
        if (e.getSource().getEntity() instanceof ServerPlayer p && p != e.getEntity())
            fire(KILL, new FlawFacts(p, e.getEntity(), e.getSource(), 0));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void dig(BlockEvent.BreakEvent e) {
        if (e.getPlayer() instanceof ServerPlayer p) fire(BREAK, new FlawFacts(p, e.getState(), e.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void place(BlockEvent.EntityPlaceEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) fire(PLACE, new FlawFacts(p, e.getPlacedBlock(), e.getPos()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void touch(PlayerInteractEvent.RightClickBlock e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getHand() == InteractionHand.MAIN_HAND)
            fire(USE, new FlawFacts(p, p.level().getBlockState(e.getPos()), e.getPos()));
    }

    static void meal(ServerPlayer p, ItemStack stack) {
        fire(EAT, new FlawFacts(p, stack));
    }

    @SubscribeEvent
    public void drink(LivingEntityUseItemEvent.Finish e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getItem().getUseAnimation() == UseAnim.DRINK)
            fire(DRINK, new FlawFacts(p, e.getItem()));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void loose(ArrowLooseEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.hasAmmo() && e.getCharge() >= 3) fire(SHOT, new FlawFacts(p));
    }

    @SubscribeEvent
    public void wake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) fire(WAKE, new FlawFacts(p));
    }

    private static void fire(FlawTrigger.Action action, FlawFacts facts) {
        ServerPlayer p = facts.player;
        if (p instanceof FakePlayer || !p.isAlive() || p.isSpectator() || p.isCreative() || !Characters.created(p)) return;
        for (String id : Characters.verbs(p)) {
            FlawTrigger rule = CharacterTable.trigger(id);
            if (rule == null || rule.action() != action || !StrikeVerbs.ready(p, id)) continue;
            if (!rule.matches(action, facts::test)) continue;
            StrikeVerbs.spend(p, id, 160);
            apply(p, rule.cost());
            if (StrikeVerbs.ready(p, "flaw_notice")) {
                StrikeVerbs.spend(p, "flaw_notice", 60);
                p.displayClientMessage(Component.literal(CharacterTable.flaws().get(id).name()), true);
            }
        }
        // Record only after evaluating both flaws so the current action never counts as its own predecessor.
        switch (action) {
            case HIT -> StrikeVerbs.spend(p, "after_hit", 40);
            case HURT -> StrikeVerbs.spend(p, "hurt_recent", 120);
            case BREAK -> StrikeVerbs.spend(p, "after_break", 40);
            case PLACE -> StrikeVerbs.spend(p, "after_place", 40);
            case EAT -> StrikeVerbs.spend(p, "after_eat", 600);
            default -> {}
        }
    }

    private static void apply(ServerPlayer p, FlawTrigger.Cost cost) {
        switch (cost) {
            case STUDY -> throw new IllegalStateException("Study belongs to reading");
            case WIND -> Stamina.spend(p, Stamina.ROLL_COST);
            case WEAK -> p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
            case FATIGUE -> p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 100));
            case SLOW -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 1));
            case DARK -> p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120));
            case BLIND -> p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
            case DRIFT -> p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25));
            case GUARD -> {
                if (p.isBlocking()) p.stopUsingItem();
                for (ItemStack hand : p.getHandSlots()) if (hand.getUseAnimation() == UseAnim.BLOCK)
                    p.getCooldowns().addCooldown(hand.getItem(), 80);
            }
            case STAGGER -> {
                p.stopUsingItem();
                p.setSprinting(false);
                Stamina.spend(p, Stamina.ROLL_COST);
            }
            case LAG -> {
                p.resetAttackStrengthTicker();
                p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, 60, 1));
            }
            case MARK -> {
                StrikeVerbs.reveal(p);
                StrikeVerbs.spend(p, "flaw_beacon", 120);
                p.addEffect(new MobEffectInstance(MobEffects.GLOWING, 120));
            }
            case ALARM -> {
                StrikeVerbs.reveal(p);
                p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.7f, 0.7f);
                for (Monster mob : p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(16))) {
                    if (mob.distanceToSqr(p) <= 256 && mob.getTarget() == null && mob.canAttack(p)
                            && mob.getSensing().hasLineOfSight(p)) mob.setTarget(p);
                }
            }
        }
    }
}
