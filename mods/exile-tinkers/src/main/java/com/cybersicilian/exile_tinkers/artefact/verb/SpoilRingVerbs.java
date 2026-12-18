package com.cybersicilian.exile_tinkers.artefact.verb;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import slimeknights.tconstruct.library.modifiers.ModifierId;
import slimeknights.tconstruct.library.tools.context.ToolAttackContext;
import slimeknights.tconstruct.library.tools.nbt.IToolStackView;

/**
 * The Tolling Ring's spoils beside its mace (#3594): the Bellfounder's Bow, the Beat Wand and the Chime Whip. Each
 * keeps the Ring's own lesson, a beat you act on: the bow's toll lands a beat after the arrow, the wand counts four
 * and the whip's bell rings three seconds on.
 */
final class SpoilRingVerbs {
    /** Bellfounder's Bow: the toll comes this long after the arrow lands, this wide, for this much, to foes on the ground. */
    private static final int TOLL_DELAY = 12;
    private static final double TOLL_REACH = 3.5;
    private static final float TOLL_HURT = 6f;
    /** Beat Wand: a tick every this many game ticks; the fourth is the beat, and a cast within this long of it doubles. */
    private static final int BEAT_TICK = 15, BEAT_COUNT = 4, BEAT_WINDOW = 5;
    private static final String ON_BEAT = "exile_tinkers:on_beat";
    /** Chime Whip: the bell rings this long after the crack; summons this near answer. */
    private static final int CHIME_DELAY = 60;
    private static final double CHIME_REACH = 24.0;
    private static final String CHIME_AT = "exile_tinkers:chime_at", CHIME_BY = "exile_tinkers:chime_by";

    static final ModifierId BELLFOUNDER = ArtefactVerbs.marker("bellfounder");
    static final ModifierId BEAT = ArtefactVerbs.marker("fourth_beat");
    static final ModifierId CHIME = ArtefactVerbs.verb("chime", () -> new HitVerb() {
        @Override
        void hit(IToolStackView tool, ToolAttackContext context, LivingEntity attacker, LivingEntity target, float dealt) {
            CompoundTag data = target.getPersistentData();
            data.putLong(CHIME_AT, target.level().getGameTime() + CHIME_DELAY);
            data.putUUID(CHIME_BY, attacker.getUUID());
            CHIMED.add(target);
        }
    });

    /** A toll waiting to land. */
    private record Toll(ServerLevel level, Vec3 at, long when, UUID by) {}

    private static final List<Toll> TOLLS = new ArrayList<>();
    private static final List<LivingEntity> CHIMED = new ArrayList<>();

    private SpoilRingVerbs() {}

    static void load() {}

    static void register() {
        NeoForge.EVENT_BUS.addListener(SpoilRingVerbs::onImpact);
        NeoForge.EVENT_BUS.addListener(SpoilRingVerbs::onLevelTick);
        NeoForge.EVENT_BUS.addListener(SpoilRingVerbs::onPlayerTick);
        NeoForge.EVENT_BUS.addListener(SpoilRingVerbs::onJoin);
        NeoForge.EVENT_BUS.addListener(SpoilRingVerbs::onHurt);
    }

    private static void onImpact(ProjectileImpactEvent event) {
        Entity arrow = event.getProjectile();
        if (!(arrow.level() instanceof ServerLevel level) || !ArtefactVerbs.stamped(arrow, BELLFOUNDER)) return;
        if (arrow.getPersistentData().getBoolean(ON_BEAT)) return;   // one toll an arrow
        arrow.getPersistentData().putBoolean(ON_BEAT, true);
        UUID by = event.getProjectile().getOwner() == null ? null : event.getProjectile().getOwner().getUUID();
        TOLLS.add(new Toll(level, event.getRayTraceResult().getLocation(), level.getGameTime() + TOLL_DELAY, by));
    }

    private static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        for (Iterator<Toll> it = TOLLS.iterator(); it.hasNext();) {
            Toll toll = it.next();
            if (toll.level() != level || now < toll.when()) continue;
            it.remove();
            Entity by = toll.by() == null ? null : level.getEntity(toll.by());
            level.playSound(null, toll.at().x, toll.at().y, toll.at().z, SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 1f, 0.8f);
            for (LivingEntity foe : level.getEntitiesOfClass(LivingEntity.class,
                    AABB.ofSize(toll.at(), TOLL_REACH * 2, 3, TOLL_REACH * 2), e -> e.isAlive() && e != by && e.onGround()
                            && (by == null || !e.isAlliedTo(by)))) {
                foe.hurt(by == null ? level.damageSources().magic() : level.damageSources().indirectMagic(by, by), TOLL_HURT);
            }
        }
        for (Iterator<LivingEntity> it = CHIMED.iterator(); it.hasNext();) {
            LivingEntity foe = it.next();
            if (foe.level() != level) continue;
            CompoundTag data = foe.getPersistentData();
            if (!foe.isAlive() || !data.hasUUID(CHIME_BY)) {
                it.remove();
                continue;
            }
            if (now < data.getLong(CHIME_AT)) continue;
            it.remove();
            UUID by = data.getUUID(CHIME_BY);
            data.remove(CHIME_BY);
            level.playSound(null, foe.getX(), foe.getY(), foe.getZ(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.8f, 1.6f);
            for (Mob summon : level.getEntitiesOfClass(Mob.class, foe.getBoundingBox().inflate(CHIME_REACH),
                    m -> m.isAlive() && m != foe && m instanceof OwnableEntity owned && by.equals(owned.getOwnerUUID()))) {
                summon.doHurtTarget(foe);
            }
        }
    }

    /** The wand ticks while held: three soft ticks and a beat. */
    private static void onPlayerTick(PlayerTickEvent.Post event) {
        var player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || level.getGameTime() % BEAT_TICK != 0
                || ArtefactVerbs.held(player, BEAT).isEmpty()) {
            return;
        }
        boolean beat = level.getGameTime() / BEAT_TICK % BEAT_COUNT == 0;
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.NOTE_BLOCK_HAT.value(),
                SoundSource.PLAYERS, beat ? 0.9f : 0.3f, beat ? 1.6f : 1.0f);
    }

    /** A bolt cast within the window round the beat is marked as on it. */
    private static void onJoin(EntityJoinLevelEvent event) {
        Entity bolt = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !ArtefactVerbs.stamped(bolt, BEAT)) return;
        long into = level.getGameTime() % ((long) BEAT_TICK * BEAT_COUNT);
        if (into <= BEAT_WINDOW || into >= (long) BEAT_TICK * BEAT_COUNT - BEAT_WINDOW) {
            bolt.getPersistentData().putBoolean(ON_BEAT, true);
        }
    }

    private static void onHurt(LivingIncomingDamageEvent event) {
        Entity direct = event.getSource().getDirectEntity();
        if (direct != null && ArtefactVerbs.stamped(direct, BEAT) && direct.getPersistentData().getBoolean(ON_BEAT)) {
            event.setAmount(event.getAmount() * 2f);
        }
    }
}
