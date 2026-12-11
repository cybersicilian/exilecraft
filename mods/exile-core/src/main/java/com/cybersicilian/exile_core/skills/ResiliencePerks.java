package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.Objects;
import java.util.WeakHashMap;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.UseAnim;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Resilience's hit perks (#2421; Hardiness keeps its passives): Callus. The second of two hits of one kind in a row
 * (one damage type from one kind of attacker) can't poison, burn or slow you. Grit (#1821): a hit can't break your
 * eating, drinking or bandaging ({@link #gritHolds}, asked by the pack's wind-up break, {@code ClassAccessories.interrupt}).
 * The rest wait in perk_status/deferred.json.
 */
public final class ResiliencePerks {
    public static final String CALLUS = "resilience.callus", GRIT = "resilience.grit";
    /** Two hits count as in a row when no other hit came between and the second came within this many ticks. */
    static final int IN_A_ROW = 200;

    /** The last hit each player took: its kind and when. */
    private static final Map<Player, Hit> LAST = new WeakHashMap<>();
    /** Players whose latest hit repeated the one before, with the tick it landed; its effects and fire are turned. */
    private static final Map<Player, Long> CALLUSED = new WeakHashMap<>();

    private record Hit(String kind, long at) {}

    private ResiliencePerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ResiliencePerks::onHurt);
        NeoForge.EVENT_BUS.addListener(ResiliencePerks::onEffect);
        NeoForge.EVENT_BUS.addListener(ResiliencePerks::onTick);
    }

    /** Grit: whether a hit must leave this one's eating, drinking or bandaging alone. */
    public static boolean gritHolds(LivingEntity e) {
        if (!(e instanceof ServerPlayer p) || !ExileSkills.has(p, GRIT)) return false;
        ItemStack using = p.getUseItem();
        UseAnim anim = using.getUseAnimation();
        return anim == UseAnim.EAT || anim == UseAnim.DRINK
                || BuiltInRegistries.ITEM.getKey(using.getItem()).getPath().contains("bandage");
    }

    /** A hit's kind: its damage type and the attacker's entity type (none for falls, fire and the like). */
    static String kind(DamageSource source) {
        String type = source.typeHolder().unwrapKey().map(k -> k.location().toString()).orElse("?");
        String by = source.getEntity() == null ? "" : BuiltInRegistries.ENTITY_TYPE.getKey(source.getEntity().getType()).toString();
        return type + "|" + by;
    }

    private static void onHurt(LivingDamageEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || e.getNewDamage() <= 0) return;
        long now = p.level().getGameTime();
        Hit hit = new Hit(kind(e.getSource()), now);
        Hit before = LAST.put(p, hit);
        if (before != null && Objects.equals(before.kind(), hit.kind()) && now - before.at() <= IN_A_ROW
                && ExileSkills.has(p, CALLUS)) {
            CALLUSED.put(p, now);
            p.clearFire();   // a burning blow (a flaming arrow, a blaze's charge) has already set its fire
        } else {
            CALLUSED.remove(p);
        }
    }

    private static boolean callused(Player p) {
        Long at = CALLUSED.get(p);
        return at != null && p.level().getGameTime() - at <= 1;
    }

    /** The repeated hit's poison, wither or slowing doesn't take (a cave spider's bite, a stray's arrow). */
    private static void onEffect(MobEffectEvent.Applicable e) {
        if (!(e.getEntity() instanceof Player p) || CALLUSED.isEmpty() || !callused(p)) return;
        MobEffect effect = e.getEffectInstance().getEffect().value();
        if (effect == MobEffects.POISON.value() || effect == MobEffects.WITHER.value() || effect == MobEffects.MOVEMENT_SLOWDOWN.value()) {
            e.setResult(MobEffectEvent.Applicable.Result.DO_NOT_APPLY);
        }
    }

    /** Fire a repeated hit sets after it lands (a zombie burning in the sun, a fire-aspect blade) is put out a tick on. */
    private static void onTick(PlayerTickEvent.Post e) {
        if (CALLUSED.isEmpty() || !(e.getEntity() instanceof ServerPlayer p) || !p.isOnFire() || !callused(p)) return;
        p.clearFire();
    }
}
