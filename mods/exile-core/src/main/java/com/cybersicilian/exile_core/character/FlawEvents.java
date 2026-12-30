package com.cybersicilian.exile_core.character;

import static com.cybersicilian.exile_core.character.FlawTrigger.Action.*;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.body.Needs;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.EnumMap;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CrossbowItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.living.LivingEntityUseItemEvent;
import net.neoforged.neoforge.event.entity.living.LivingEvent;
import net.neoforged.neoforge.event.entity.player.ArrowLooseEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Server only. Test only active verbs, and query surroundings only for terms reached in their gates. */
public final class FlawEvents {
    private static final WeakHashMap<ServerPlayer, Vec3> LAST = new WeakHashMap<>();

    private static final WeakHashMap<ServerPlayer, Review> REVIEWS = new WeakHashMap<>();
    private record Review(java.util.UUID character, String page) {}

    /** Leave the original lesson unclaimed. The same character can return to this passage for a second pass. */
    public static boolean needsReview(ServerPlayer p, String page) {
        if (p instanceof FakePlayer || p.isSpectator() || p.isCreative() || !Characters.created(p)) return false;
        var review = new Review(Characters.id(p), page);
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

    /** Called by WorkEvents after its claim, lifting and replant checks. */
    public static void broke(ServerPlayer p, BlockState before, BlockPos at) {
        fire(BREAK, new FlawFacts(p, before, at));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void place(BlockEvent.EntityPlaceEvent e) {
        if (e.getBlockSnapshot().getState() != e.getPlacedBlock() && e.getEntity() instanceof ServerPlayer p)
            fire(PLACE, new FlawFacts(p, e.getPlacedBlock(), e.getPos()));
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
        if (e.getEntity() instanceof ServerPlayer p
                && FlawTrigger.fires(e.hasAmmo(), e.getBow().getItem() instanceof CrossbowItem, e.getCharge()))
            fire(SHOT, new FlawFacts(p), e.getBow());
    }

    @SubscribeEvent
    public void wake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && p.isSleepingLongEnough()) woke(p);
    }

    public static void woke(ServerPlayer p) {
        fire(WAKE, new FlawFacts(p));
    }

    private static void fire(FlawTrigger.Action action, FlawFacts facts) {
        fire(action, facts, ItemStack.EMPTY);
    }

    private static void fire(FlawTrigger.Action action, FlawFacts facts, ItemStack launcher) {
        ServerPlayer p = facts.player;
        if (p instanceof FakePlayer || !p.isAlive() || p.isSpectator() || p.isCreative() || !Characters.created(p)) return;
        for (String id : Characters.verbs(p)) {
            FlawTrigger rule = CharacterTable.trigger(id);
            if (rule == null || rule.action() != action || !StrikeVerbs.ready(p, id)) continue;
            if (!rule.matches(action, facts::test)) continue;
            StrikeVerbs.spend(p, id, 160);
            apply(p, rule, launcher);
            if (StrikeVerbs.ready(p, "flaw_notice")) {
                StrikeVerbs.spend(p, "flaw_notice", 60);
                p.displayClientMessage(Component.literal(CharacterTable.flaws().get(id).name()), true);
            }
        }
        // Record only after evaluating both flaws so the current action never counts as its own predecessor.
        switch (action) {
            case JUMP -> StrikeVerbs.spend(p, "after_jump", 40);
            case HIT -> StrikeVerbs.spend(p, "after_hit", 40);
            case HURT -> StrikeVerbs.spend(p, "hurt_recent", 120);
            case BREAK -> StrikeVerbs.spend(p, "after_break", 40);
            case PLACE -> StrikeVerbs.spend(p, "after_place", 40);
            case EAT -> StrikeVerbs.spend(p, "after_eat", 600);
            default -> {}
        }
    }

    /** One modifier per statistic. Repeated costs refresh it without multiplying it. */
    private enum Penalty {
        REACH("short_reach", Attributes.BLOCK_INTERACTION_RANGE, -1.0 / 3),
        SWING("slow_swing", Attributes.ATTACK_SPEED, -1.0 / 3),
        JUMP("short_jump", Attributes.JUMP_STRENGTH, -0.2);

        final Holder<Attribute> attribute;
        final AttributeModifier modifier;

        Penalty(String id, Holder<Attribute> attribute,
                double amount) {
            this.attribute = attribute;
            modifier = new AttributeModifier(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "flaw/" + id),
                    amount, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        }

        void apply(ServerPlayer p) {
            StrikeVerbs.extend(p,key(),120);
            attach(p);
        }

        private String key() { return "penalty:" + name(); }

        private void attach(ServerPlayer p) {
            var stat = p.getAttribute(attribute);
            if (stat == null) return;
            stat.addOrUpdateTransientModifier(modifier);
            PENALTIES.computeIfAbsent(p, key -> new EnumMap<>(Penalty.class)).put(this,StrikeVerbs.until(p,key()));
        }

        private void detach(ServerPlayer p) {
            var stat = p.getAttribute(attribute);
            if (stat != null) stat.removeModifier(modifier.id());
        }
    }

    private static final WeakHashMap<ServerPlayer, EnumMap<Penalty, Long>> PENALTIES = new WeakHashMap<>();

    static void forget(ServerPlayer p) {
        LAST.remove(p);
        REVIEWS.remove(p);
        var active = PENALTIES.remove(p);
        if (active != null) active.keySet().forEach(penalty -> penalty.detach(p));
    }

    /** Rebuild transient modifiers from the incoming body's remaining time. Never restart a full penalty. */
    static void restore(ServerPlayer p) {
        if (p.isCreative() || p.isSpectator()) return;
        for (Penalty penalty : Penalty.values()) {
            if (!StrikeVerbs.ready(p,penalty.key())) penalty.attach(p);
        }
    }

    @SubscribeEvent
    public void expire(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer p)) return;
        var active = PENALTIES.get(p);
        if (active == null) return;
        long now = p.level().getGameTime();
        active.entrySet().removeIf(entry -> {
            if (now < entry.getValue() && p.isAlive() && !p.isCreative() && !p.isSpectator()) return false;
            entry.getKey().detach(p);
            return true;
        });
        if (active.isEmpty()) PENALTIES.remove(p);
    }

    private static void strain(ServerPlayer p, FlawTrigger rule) {
        Stamina.spend(p, Stamina.ROLL_COST);
        // A brief second trigger must not shorten a bad night's recovery.
        StrikeVerbs.extend(p, "flaw_strain", rule.lastingTicks());
    }

    static boolean strained(Player p) {
        return !StrikeVerbs.ready(p, "flaw_strain");
    }

    private static void apply(ServerPlayer p, FlawTrigger rule, ItemStack launcher) {
        // Earlier saves could grant a speed effect to a character immune to it.
        if ((rule.cost() == FlawTrigger.Cost.FATIGUE || rule.cost() == FlawTrigger.Cost.SLOW)
                && Characters.has(p, CharacterVerbs.SET_PACE)) {
            strain(p, rule);
            return;
        }
        switch (rule.cost()) {
            case REACH -> Penalty.REACH.apply(p);
            case MISSTEP -> Penalty.JUMP.apply(p);
            case STRAIN -> strain(p, rule);
            case RATIONS -> {
                if (Needs.off(p)) strain(p, rule);
                else ExileXp.of(p).calories().drain(rule.calories());
            }
            case RELOAD -> {
                if (!launcher.isEmpty() && !p.getCooldowns().isOnCooldown(launcher.getItem()))
                    p.getCooldowns().addCooldown(launcher.getItem(), 60);
            }
            case STUDY -> throw new IllegalStateException("Study belongs to reading");
            case WIND -> Stamina.spend(p, Stamina.ROLL_COST);
            case WEAK -> p.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 100));
            case FATIGUE -> p.addEffect(new MobEffectInstance(MobEffects.DIG_SLOWDOWN, rule.action() == WAKE ? 900 : 100));
            case SLOW -> p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN,
                    rule.action() == WAKE ? 400 : 80, 1));
            case DARK -> p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 120));
            case BLIND -> p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, 40));
            case DRIFT -> p.addEffect(new MobEffectInstance(MobEffects.LEVITATION, 25));
            case GUARD -> {
                if (p.isBlocking()) p.stopUsingItem();
                for (ItemStack hand : p.getHandSlots()) if (hand.getUseAnimation() == UseAnim.BLOCK)
                    p.getCooldowns().addCooldown(hand.getItem(), 80);
            }
            case STAGGER -> {
                if (com.cybersicilian.exile_core.skills.HornPerks.steady(p)) break;
                p.stopUsingItem();
                p.setSprinting(false);
                Stamina.spend(p, Stamina.ROLL_COST);
            }
            case LAG -> {
                p.resetAttackStrengthTicker();
                Penalty.SWING.apply(p);
            }
            case MARK -> {
                StrikeVerbs.reveal(p);
                int ticks = rule.lastingTicks();
                StrikeVerbs.extend(p, "flaw_beacon", ticks);
                p.addEffect(new MobEffectInstance(MobEffects.GLOWING, ticks));
            }
            case ALARM -> {
                StrikeVerbs.reveal(p);
                Stamina.spend(p, Stamina.ROLL_COST);
                p.level().playSound(null, p.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.7f, 0.7f);
                for (Monster mob : p.level().getEntitiesOfClass(Monster.class, p.getBoundingBox().inflate(16))) {
                    if (mob.distanceToSqr(p) <= 256 && mob.getTarget() == null && mob.canAttack(p)
                            && mob.getSensing().hasLineOfSight(p)) mob.setTarget(p);
                }
            }
        }
    }
}
