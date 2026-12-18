package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The boss spoils' melee verbs (#3594, {@code docs/progression/boss_spoils.json} "born"): the born trait of a boss's
 * melee arm, each a hit hook as the Artefacts' are ({@link HitVerb}). A verb that goes on after the blow keeps its
 * state on the struck foe, under {@link #STATE}, and is finished from the game events below.
 */
final class SpoilMeleeVerbs {
    private static final String STATE = "exile_tinkers:spoil_verbs";
    private static final String SUNK = "sunk", STING_UNTIL = "sting_until", TAP_UNTIL = "tap_until", DUG = "dug",
            DUG_UNTIL = "dug_until";
    /** Knell: a fall of this many blocks rings; foes this near are thrown up at this speed. */
    private static final float KNELL_FALL = 1.5f, KNELL_UP = 0.7f;
    private static final double KNELL_REACH = 4.0;
    /** Thrum Sting: the sting stays this long and hurts this much each time the foe swings. */
    private static final int STING_TICKS = 200;
    private static final float STING_HURT = 3f;
    /** Tapping Bar: slag runs from the wound this long. */
    private static final int TAP_TICKS = 100;
    /** Sapper's Pick: blows within this long of each other count toward the third. */
    private static final int DUG_TICKS = 100;
    /** Skid Mace: an airborne foe is thrown this hard along the blow. */
    private static final double SKID_THROW = 1.2;
    /** Stoop Dagger: extra harm for each block fallen, up to this many blocks. */
    private static final float STOOP_PER_BLOCK = 1f, STOOP_MOST = 20f;
    /** Discord Mace: another foe this near takes the blow too. */
    private static final double DISCORD_REACH = 2.5;

    static final ModifierId KNELL = ArtefactVerbs.verb("knell", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (attacker.fallDistance < KNELL_FALL) return;
            for (LivingEntity near : around(target, attacker, KNELL_REACH)) {
                near.push(0, KNELL_UP, 0);
                near.hurtMarked = true;
            }
            target.push(0, KNELL_UP, 0);
            target.hurtMarked = true;
        }
    });
    static final ModifierId SUNK_BLOW = ArtefactVerbs.verb("sunk_blow", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            state(target).putFloat(SUNK, dealt);
        }
    });
    static final ModifierId LEFT_STING = ArtefactVerbs.verb("left_sting", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            state(target).putLong(STING_UNTIL, target.level().getGameTime() + STING_TICKS);
        }
    });
    static final ModifierId SLAG_TAP = ArtefactVerbs.verb("slag_tap", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            state(target).putLong(TAP_UNTIL, target.level().getGameTime() + TAP_TICKS);
            target.igniteForTicks(TAP_TICKS);
        }
    });
    static final ModifierId ROOT_CUT = ArtefactVerbs.verb("root_cut", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.removeEffect(MobEffects.REGENERATION)) attacker.heal(dealt);
        }
    });
    static final ModifierId SKID = ArtefactVerbs.verb("skid", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (target.onGround()) return;
            Vec3 away = target.position().subtract(attacker.position()).multiply(1, 0, 1);
            if (away.lengthSqr() < 1.0e-4) return;
            away = away.normalize().scale(SKID_THROW);
            target.push(away.x, 0.2, away.z);
            target.hurtMarked = true;
        }
    });
    static final ModifierId DUG_IN = ArtefactVerbs.verb("dug_in", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            CompoundTag s = state(target);
            long now = target.level().getGameTime();
            int count = now <= s.getLong(DUG_UNTIL) ? s.getInt(DUG) + 1 : 1;
            if (count >= 3) {   // the third blow on the spot: the armour took nothing off it
                again(target, attacker, Math.max(0f, (float) context.getAttacker().getAttributeValue(
                        net.minecraft.world.entity.ai.attributes.Attributes.ATTACK_DAMAGE) - dealt));
                count = 0;
            }
            s.putInt(DUG, count);
            s.putLong(DUG_UNTIL, now + DUG_TICKS);
        }
    });
    static final ModifierId STOOP = ArtefactVerbs.verb("stoop", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            if (attacker.getY() <= target.getY() || attacker.fallDistance <= 0f) return;
            again(target, attacker, Math.min(attacker.fallDistance, STOOP_MOST) * STOOP_PER_BLOCK);
        }
    });
    static final ModifierId BEAD_BREAK = ArtefactVerbs.verb("bead_break", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            boolean aboard = attacker.getRootVehicle() == target.getRootVehicle()
                    || attacker.onGround() && attacker.getBoundingBox().move(0, -0.2, 0).intersects(target.getBoundingBox());
            if (aboard && !context.isCritical()) again(target, attacker, dealt * 0.5f);   // what a critical adds
        }
    });
    static final ModifierId DISCORD = ArtefactVerbs.verb("discord", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            List<LivingEntity> beside = around(target, attacker, DISCORD_REACH);
            again(beside.isEmpty() ? target : beside.get(0), attacker, dealt);
        }
    });

    private SpoilMeleeVerbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(SpoilMeleeVerbs::onHurt);
        NeoForge.EVENT_BUS.addListener(SpoilMeleeVerbs::onTick);
    }

    /** A foe carrying a sunk blow or a sting pays for it when its own attack lands. */
    private static void onHurt(LivingIncomingDamageEvent event) {
        if (!(event.getSource().getEntity() instanceof LivingEntity foe) || foe.level().isClientSide
                || !foe.getPersistentData().contains(STATE)) {
            return;
        }
        CompoundTag s = state(foe);
        float sunk = s.getFloat(SUNK);
        if (sunk > 0f) {
            s.remove(SUNK);
            again(foe, null, sunk);
        }
        if (foe.level().getGameTime() <= s.getLong(STING_UNTIL)) again(foe, null, STING_HURT);
    }

    /** A tapped foe leaves fire where it walks. */
    private static void onTick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity foe) || !(foe.level() instanceof ServerLevel level)
                || !foe.getPersistentData().contains(STATE)) {
            return;
        }
        if (level.getGameTime() > state(foe).getLong(TAP_UNTIL) || foe.tickCount % 4 != 0) return;
        BlockPos at = foe.blockPosition();
        if (level.isEmptyBlock(at) && BaseFireBlock.canBePlacedAt(level, at, foe.getDirection())) {
            level.setBlockAndUpdate(at, BaseFireBlock.getState(level, at));
        }
    }

    private static CompoundTag state(LivingEntity who) {
        CompoundTag root = who.getPersistentData();
        if (!root.contains(STATE)) root.put(STATE, new CompoundTag());
        return root.getCompound(STATE);
    }

    /** The other living foes within {@code reach} of {@code centre}, nearest first; never {@code attacker}. */
    private static List<LivingEntity> around(LivingEntity centre, LivingEntity attacker, double reach) {
        List<LivingEntity> near = centre.level().getEntitiesOfClass(LivingEntity.class,
                centre.getBoundingBox().inflate(reach), e -> e != centre && e != attacker && e.isAlive()
                        && !e.isAlliedTo(attacker));
        near.sort((a, b) -> Double.compare(a.distanceToSqr(centre), b.distanceToSqr(centre)));
        return near;
    }

    /** A second, separate harm of {@code amount} to {@code target}, credited to {@code by} when there is one. */
    private static void again(LivingEntity target, LivingEntity by, float amount) {
        if (amount <= 0f || !target.isAlive()) return;
        target.invulnerableTime = 0;
        target.hurt(by == null ? target.damageSources().magic() : target.damageSources().indirectMagic(by, by), amount);
    }
}
