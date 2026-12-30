package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.world.weather.Sky;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.monster.Creeper;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;

/**
 * Perks on storms and their lightning (#2421):
 * <ul>
 *   <li><b>Storm Chasing's Thunderclap</b>: in a thunderstorm, under open sky, sneak-use an empty hand and lightning
 *       strikes the block you look at, within 64 blocks (once per storm).</li>
 *   <li><b>Storm Chasing's Charged Up</b>: a creeper within 4 blocks of a strike you called turns charged.</li>
 *   <li><b>Grounding's Lightning Rod</b>: in a thunderstorm, with a melee blade in hand under open sky, the next
 *       natural strike within 96 blocks comes to you instead (once a minute).</li>
 * </ul>
 */
public final class StormPerks {
    public static final String THUNDERCLAP = "storm_chasing.thunderclap", CHARGED_UP = "storm_chasing.charged_up",
            LIGHTNING_ROD = "grounding.lightning_rod";
    static final double CLAP_REACH = 64, CREEPERS = 4, ROD_REACH = 96;
    static final int ROD_EVERY = 1200;

    private StormPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(StormPerks::onBolt);
    }

    private static boolean storm(ServerPlayer p) {
        return Sky.thunderingNear(p.level(), p.blockPosition()) && p.level().canSeeSky(p.blockPosition());
    }

    // Vanilla uses the same front ID for all storms. Track a continuous storm across
    // logins and restarts. For moving weather, use each front's stable ID even after it moves.
    private static java.util.OptionalLong unused(ServerPlayer p, long[] spent) {
        var level=p.serverLevel();
        if (!Sky.local(level)) {
            var data=FieldMarks.get(level);
            if (data.thunderStart==0) {
                data.thunderStart=Math.max(1,level.getGameTime());
                data.setDirty();
            }
            return java.util.Arrays.stream(spent).anyMatch(t->t==data.thunderStart)
                    ? java.util.OptionalLong.empty() : java.util.OptionalLong.of(data.thunderStart);
        }
        var b=p.blockPosition();
        return Sky.storms(level,b,256).stream()
                .filter(s->s.kind().soaks() && s.covers(b.getX()+.5,b.getZ()+.5))
                .mapToLong(s->s.id()).filter(id->java.util.Arrays.stream(spent).noneMatch(t->t==id)).findFirst();
    }

    /** A Thunderclap: StrikeVerbs relays a crouched, empty-handed use at nothing in a thunderstorm here. */
    public static void clap(ServerPlayer p, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND || !p.isShiftKeyDown() || !p.getMainHandItem().isEmpty() || !storm(p)
                || !NicheActs.real(p) || !ExileSkills.has(p, THUNDERCLAP)) return;
        Vec3 eye = p.getEyePosition();
        BlockHitResult hit = p.level().clip(new ClipContext(eye, eye.add(p.getLookAngle().scale(CLAP_REACH)),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        if (hit.getType()!=HitResult.Type.BLOCK || !p.level().hasChunkAt(hit.getBlockPos())) return;
        var memory=PerkAction.state(p);
        String key="clap/"+p.level().dimension().location()+(Sky.local(p.level())?"/front":"/global");
        long[] spent=memory.getLongArray(key);
        var front=unused(p,spent);
        if (front.isEmpty()) return;
        LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(p.level());
        if (bolt == null) return;
        bolt.moveTo(Vec3.atBottomCenterOf(hit.getBlockPos().above()));
        bolt.setCause(p);
        if (!p.level().addFreshEntity(bolt)) return;
        long[] updated=Sky.local(p.level()) ? java.util.Arrays.copyOf(spent,spent.length+1) : new long[1];
        updated[updated.length-1]=front.getAsLong();
        memory.putLongArray(key,updated);
        if (ExileSkills.has(p, CHARGED_UP) && p.level() instanceof ServerLevel level) {
            for (Creeper c : level.getEntitiesOfClass(Creeper.class, bolt.getBoundingBox().inflate(CREEPERS), c -> c.isAlive() && !c.isPowered())) {
                c.thunderHit(level, bolt);
            }
        }
    }

    /** Lightning Rod: a natural bolt (no cause) about to land turns toward a rod-holder. */
    private static void onBolt(EntityJoinLevelEvent e) {
        if (e.loadedFromDisk() || !(e.getEntity() instanceof LightningBolt bolt) || bolt.getCause() != null
                || !(e.getLevel() instanceof ServerLevel level) || !Sky.thunderingNear(level, bolt.blockPosition())) return;
        for (ServerPlayer p : level.players()) {
            if (p.distanceToSqr(bolt) > ROD_REACH * ROD_REACH || !storm(p) || CombatEvents.classOf(p.getMainHandItem()) != Skill.WARRIOR
                    || !com.cybersicilian.exile_core.world.weather.SkyHooks.conductive(p.getMainHandItem())
                    || !NicheActs.real(p) || !ExileSkills.has(p, LIGHTNING_ROD) || !PerkAction.ready(p, "lightning_rod", ROD_EVERY)) continue;
            bolt.moveTo(p.getX(), p.getY(), p.getZ());
            return;
        }
    }
}
