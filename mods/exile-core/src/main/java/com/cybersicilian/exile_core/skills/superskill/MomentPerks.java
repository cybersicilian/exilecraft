package com.cybersicilian.exile_core.skills.superskill;

import com.cybersicilian.exile_core.event.CombatEvents;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.monster.SpellcasterIllager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingShieldBlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Combat's and Magic's perks that answer a moment: a weapon swap (Shake It Off), a blow blocked (Reprisal), a still
 * crouch on bare ground (Shed) and a caster's wind-up (Counterspell).
 */
public final class MomentPerks {
    static final String SHAKE_IT_OFF = "combat.shake_it_off", REPRISAL = "combat.reprisal", SHED = "magic.shed",
            COUNTERSPELL = "magic.counterspell";
    static final int REPRISAL_TICKS = 100, SHED_STILL = 40, SHED_EVERY = 1200;
    /** What a stagger or a daze puts on you, which Shake It Off throws off. */
    static final List<net.minecraft.core.Holder<net.minecraft.world.effect.MobEffect>> STAGGERS = List.of(MobEffects.MOVEMENT_SLOWDOWN,
            MobEffects.WEAKNESS, MobEffects.CONFUSION, MobEffects.BLINDNESS);

    /** Reprisal's opening: the weapon kind you blocked with, until when. */
    private record Opening(String kind, long until) {}

    private record Weapon(int slot, net.minecraft.world.item.Item item) {}
    private final Map<Player, Weapon> slot = new WeakHashMap<>();
    private static final Map<Player, Opening> openings = new WeakHashMap<>();
    private final Map<Player, Long> stillSince = new WeakHashMap<>(), shedReady = new WeakHashMap<>();

    /** A weapon's kind: blade, blunt or polearm, or the item itself for anything else. */
    static String kind(ItemStack held) {
        String k = CombatEvents.meleeKind(held);
        return k != null ? k : held.isEmpty() ? "fist" : BuiltInRegistries.ITEM.getKey(held.getItem()).toString();
    }

    @SubscribeEvent
    public void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !SuperPerks.has(p, SHAKE_IT_OFF) && !SuperPerks.has(p, SHED)) return;
        ItemStack held = p.getMainHandItem();
        if (SuperPerks.has(p, SHAKE_IT_OFF) && (CombatEvents.meleeKind(held) != null || CombatEvents.isGun(held)
                || held.getItem() instanceof net.minecraft.world.item.ProjectileWeaponItem)) {
            Weapon was = slot.get(p);
            if (was == null || was.slot != p.getInventory().selected || was.item != held.getItem()) {
                slot.put(p, new Weapon(p.getInventory().selected, held.getItem()));
                if (was != null) for (var effect : STAGGERS) p.removeEffect(effect);
            }
        } else slot.remove(p);
        shed(p);
    }

    /** Shed: crouch still on bare earth or stone for two seconds and one harmful effect drains out, once a minute. */
    private void shed(ServerPlayer p) {
        boolean still = p.isCrouching() && p.onGround() && p.getDeltaMovement().horizontalDistanceSqr() < 1e-4;
        BlockState under = p.level().getBlockState(BlockPos.containing(p.getX(), p.getY() - 0.1, p.getZ()));
        if (!still || !(under.is(BlockTags.DIRT) || under.is(BlockTags.BASE_STONE_OVERWORLD) || under.is(BlockTags.SAND))
                || !SuperPerks.has(p, SHED)) {
            stillSince.remove(p);
            return;
        }
        long now = p.level().getGameTime();
        long since = stillSince.computeIfAbsent(p, k -> now);
        if (now - since < SHED_STILL || shedReady.getOrDefault(p, 0L) > now) return;
        for (MobEffectInstance i : List.copyOf(p.getActiveEffects())) {
            if (i.getEffect().value().isBeneficial() || !p.removeEffect(i.getEffect())) continue;
            shedReady.put(p, now + SHED_EVERY);
            p.level().playSound(null, p.blockPosition(), SoundEvents.ROOTED_DIRT_PLACE, SoundSource.PLAYERS, 0.8F, 0.7F);
            return;
        }
    }

    /** Shield, staff and roll all open the same counter. Resolve it once, after defensive checks. */
    public static void defended(ServerPlayer p) {
        if (SuperPerks.has(p,REPRISAL))
            openings.put(p,new Opening(kind(p.getMainHandItem()),p.level().getGameTime()+REPRISAL_TICKS));
    }

    public static boolean unguardable(net.minecraft.world.damagesource.DamageSource source) {
        if (!(source.getEntity() instanceof ServerPlayer p) || source.getDirectEntity()!=p) return false;
        Opening o=openings.get(p);
        return o!=null && o.until()>=p.level().getGameTime() && !o.kind().equals(kind(p.getMainHandItem()))
                && SuperPerks.has(p,REPRISAL);
    }

    @SubscribeEvent(priority=net.neoforged.bus.api.EventPriority.LOWEST)
    public void onBlock(LivingShieldBlockEvent e) {
        if(unguardable(e.getDamageSource())) e.setBlocked(false);
        else if(e.getBlocked() && e.getEntity() instanceof ServerPlayer p)defended(p);
    }

    @SubscribeEvent
    public void spent(net.neoforged.neoforge.event.entity.living.LivingDamageEvent.Post e) {
        if(e.getNewDamage()>0 && unguardable(e.getSource()))openings.remove(e.getSource().getEntity());
    }

    /** Counterspell: hit an evoker or illusioner while it readies a spell and the spell fizzles. */
    @SubscribeEvent
    public void onHit(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof SpellcasterIllager caster) || !caster.isCastingSpell()
                || !SuperPerks.has(e.getSource().getEntity(), COUNTERSPELL)) return;
        // Stopping the running goals drops the wind-up; the spell goal set its own cooldown when it started.
        caster.goalSelector.getAvailableGoals().stream().filter(g -> g.isRunning()).toList().forEach(g -> g.stop());
        caster.level().playSound(null, caster.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.HOSTILE, 0.8F, 1.4F);
    }
}
