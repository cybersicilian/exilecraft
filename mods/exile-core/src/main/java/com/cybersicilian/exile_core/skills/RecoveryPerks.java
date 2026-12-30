package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.body.BodyPart;
import com.cybersicilian.exile.rules.body.BodyHealth;
import com.cybersicilian.exile_core.body.ExileBody;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * Recovery's perks (#2421), the body mending on its own ({@link ExileBody#knit}), checked every second:
 * <ul>
 *   <li><b>Put Your Feet Up</b>: sitting (in a seat or on a mount at rest) within 4 blocks of a lit fire knits half a
 *       heart every five seconds.</li>
 *   <li><b>Scab Over</b>: standing still, bleeding runs down three times as fast.</li>
 *   <li><b>Walk It Off</b>: with a hurt leg, every second you walk knits a little.</li>
 *   <li><b>Warm Blood</b>: in the cold (where snow falls), you knit half a heart every five seconds.</li>
 *   <li><b>Back for More</b>: the first time you're whole again after a fight, your stamina fills.</li>
 * </ul>
 */
public final class RecoveryPerks {
    public static final String FEET_UP = "recovery.put_your_feet_up", SCAB_OVER = "recovery.scab_over",
            WALK_IT_OFF = "recovery.walk_it_off", WARM_BLOOD = "recovery.warm_blood", BACK_FOR_MORE = "recovery.back_for_more";
    static final float SLOW_KNIT = 1F, WALK_KNIT = 0.25F;
    static final int FIRE_REACH = 4, SCAB = 40;
    private static final String KEY = "exile_recovery";

    private RecoveryPerks() {}

    public static void init() {
        ServerPerkTicks.add(RecoveryPerks::onTick);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, RecoveryPerks::onHurt);
    }

    private static CompoundTag data(ServerPlayer p) {
        CompoundTag root = p.getPersistentData();
        if (!root.contains(KEY)) root.put(KEY, new CompoundTag());
        return root.getCompound(KEY);
    }

    /** Back for More: a blow from a foe opens a fight. */
    private static void onHurt(LivingIncomingDamageEvent e) {
        if (!e.isCanceled() && e.getAmount() > 0 && e.getEntity() instanceof ServerPlayer p && e.getSource().getEntity() != null
                && e.getSource().getEntity() != p && NicheActs.real(p)) data(p).putBoolean("fought", true);
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % 20 != 0 || !NicheActs.real(p)) return;
        CompoundTag d = data(p);
        boolean hurt = p.getHealth() < p.getMaxHealth() || hurtLeg(p) || hurtAnywhere(p);
        boolean slow = p.tickCount % 100 == 0;
        if (slow && hurt && p.isPassenger() && nearFire(p) && ExileSkills.has(p, FEET_UP)) ExileBody.knit(p, SLOW_KNIT);
        if (slow && hurt && coldHere(p) && ExileSkills.has(p, WARM_BLOOD)) ExileBody.knit(p, SLOW_KNIT);
        if (p.onGround() && !p.isPassenger() && d.contains("walked") && p.walkDist - d.getFloat("walked") > 1
                && hurtLeg(p) && ExileSkills.has(p, WALK_IT_OFF)) {
            var body = ExileBody.health(p);
            BodyPart leg = body.fraction(BodyPart.LEFT_LEG) <= body.fraction(BodyPart.RIGHT_LEG)
                    ? BodyPart.LEFT_LEG : BodyPart.RIGHT_LEG;
            ExileBody.knit(p, leg, WALK_KNIT);
        }
        d.putFloat("walked", p.walkDist);
        if (StillnessPerks.stillTicks(p) >= 20 && ExileSkills.has(p, SCAB_OVER)) scab(p);
        if (d.getBoolean("fought") && !hurt) {
            d.remove("fought");
            if (ExileSkills.has(p, BACK_FOR_MORE)) Stamina.refill(p);
        }
    }

    private static boolean hurtLeg(ServerPlayer p) {
        BodyHealth body = ExileBody.health(p);
        return body != null && (body.fraction(BodyPart.LEFT_LEG) < 1 || body.fraction(BodyPart.RIGHT_LEG) < 1);
    }

    private static boolean hurtAnywhere(ServerPlayer p) {
        BodyHealth body = ExileBody.health(p);
        if (body == null) return false;
        for (BodyPart part : BodyPart.values()) if (body.fraction(part) < 1) return true;
        return false;
    }

    private static boolean nearFire(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        for (BlockPos q : BlockPos.betweenClosed(at.offset(-FIRE_REACH, -2, -FIRE_REACH), at.offset(FIRE_REACH, 2, FIRE_REACH))) {
            BlockState s = p.level().getBlockState(q);
            if (s.is(BlockTags.FIRE) || s.is(BlockTags.CAMPFIRES) && s.getValue(CampfireBlock.LIT)) return true;
        }
        return false;
    }

    private static boolean coldHere(ServerPlayer p) {
        BlockPos at = p.blockPosition();
        return p.level().getBiome(at).value().coldEnoughToSnow(at);
    }

    /** Scab Over: two more seconds of any bleeding (an effect whose id ends in "bleeding") wear off. */
    private static void scab(ServerPlayer p) {
        List<MobEffectInstance> bleeding = new ArrayList<>();
        for (MobEffectInstance fx : p.getActiveEffects()) {
            if (fx.getEffect().unwrapKey().map(k -> k.location().getPath().endsWith("bleeding")).orElse(false)) bleeding.add(fx);
        }
        for (MobEffectInstance fx : bleeding) {
            p.removeEffect(fx.getEffect());
            int left = fx.getDuration() - SCAB;
            if (left > 0) p.addEffect(new MobEffectInstance(fx.getEffect(), left, fx.getAmplifier(), fx.isAmbient(), fx.isVisible(), fx.showIcon()));
        }
    }
}
