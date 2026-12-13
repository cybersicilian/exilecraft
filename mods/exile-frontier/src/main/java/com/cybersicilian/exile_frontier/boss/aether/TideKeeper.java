package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundArc;
import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerRegistry;
import com.cybersicilian.exile_frontier.boss.layer.LayerShot;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Bogged;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Keeper of Tides (docs/bosses/aether-side-bosses.md § The Keeper of Tides; #734), laid over the tagged bogged.
 * Its verb is stranding it: standing in water it takes nothing (a hollow slap) and mends; lifted clear, shoved onto a
 * dry plinth or caught at the ebb it takes everything. This class floods the hall a block deep round four plinths and
 * runs the tide's clock (flood 300 ticks, ebb 160, each change rung 60 ticks ahead), the bog volley, the riptide
 * surge, the undertow at flood, the rain of arrows at the ebb, phase two's tidal wave and its two bogged, and the low
 * tide. Vanilla's brain walks it (so a shove, a lift and the water all act on it), without its bow: its arrows are
 * the fight's own.
 */
public final class TideKeeper extends KeeperFight {
    public static final String KIND = "keeper_of_tides";
    static final int FLOOD = 300, EBB = 160, EBB_SOLO = 240, REACH = 12;
    static final int[][] PLINTHS = {{6, 6}, {-6, 6}, {-6, -6}, {6, -6}};

    final FightBlocks.Laid water = built(Blocks.WATER);
    final FightBlocks.Laid plinths = built(Blocks.PRISMARINE_BRICKS);
    private final boolean[] plinthUp = new boolean[4];
    private final int[] strandedOn = new int[4];
    private final List<UUID> adds = new ArrayList<>();
    private final Map<UUID, Long> swept = new HashMap<>();
    boolean flooded;
    private int tide, floundering, lowTide = -1;
    private boolean lowDone;
    private long nextVolley, nextSurge, nextUndertow, nextRain, nextWave, nextAdds, nextSink;
    /** A tidal wave under way: where its front is, which way it runs, and when it began. */
    private @Nullable Vec3 waveDir;
    private double waveAt;

    public TideKeeper(UUID boss) {
        super(boss, BossEvent.BossBarColor.GREEN);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    int order() {
        return 1;
    }

    @Override
    int act() {
        return 6;
    }

    @Override
    float scale() {
        return 1.8F;
    }

    @Override
    boolean ownBrain() {
        return true;
    }

    @Override
    void woke(ServerLevel level, Mob mob, long now) {
        mob.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // no vanilla bow: it walks and its arrows are ours
        for (EquipmentSlot slot : new EquipmentSlot[] {EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            mob.setItemSlot(slot, ItemStack.EMPTY); // nor the cut Neptune armour
        }
        AttributeInstance heavy = mob.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        if (heavy != null) heavy.setBaseValue(0.25);
        for (int i = 0; i < 4; i++) plinth(level, i, true);
        flood(level, true);
        tide = 0;
        nextVolley = now + 60;
        nextUndertow = now + 200;
        nextRain = now + 80;
        nextWave = now + 300;
        nextAdds = now + 400;
        nextSink = now + 300;
    }

    private BlockPos plinthAt(int i) {
        return centre.offset(PLINTHS[i][0], 0, PLINTHS[i][1]);
    }

    private void plinth(ServerLevel level, int i, boolean up) {
        plinthUp[i] = up;
        for (BlockPos p : BlockPos.betweenClosed(plinthAt(i).offset(-1, 0, -1), plinthAt(i).offset(1, 0, 1))) {
            BlockPos at = p.immutable();
            if (up) {
                water.undo(level, at);
                build(level, plinths, at, Blocks.PRISMARINE_BRICKS.defaultBlockState());
            } else {
                plinths.undo(level, at);
                if (flooded) build(level, water, at, Blocks.WATER.defaultBlockState());
            }
        }
    }

    /** Which standing plinth {@code at} is on top of, or -1. */
    private int onPlinth(Vec3 at) {
        for (int i = 0; i < 4; i++) {
            if (!plinthUp[i]) continue;
            BlockPos p = plinthAt(i);
            if (Math.abs(at.x - (p.getX() + 0.5)) <= 1.6 && Math.abs(at.z - (p.getZ() + 0.5)) <= 1.6 && at.y >= floor() + 0.9) return i;
        }
        return -1;
    }

    /** Fills the hall's open floor a block deep, or drains it. */
    private void flood(ServerLevel level, boolean in) {
        flooded = in;
        if (!in) {
            water.undoAll(level);
            return;
        }
        for (int dx = -REACH; dx <= REACH; dx++) {
            for (int dz = -REACH; dz <= REACH; dz++) {
                BlockPos at = centre.offset(dx, 0, dz);
                if (level.getBlockState(at.below()).isAir()) continue; // never pour into a hole
                build(level, water, at, Blocks.WATER.defaultBlockState());
            }
        }
    }

    @Override
    void fight(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        boolean solo = in.size() <= 1, dissonant = dissonant(level);
        float health = health(mob);
        if (phase == 1 && health <= 0.5F) { // it calls the tide: two plinths sink
            phase = 2;
            BossSound.play(level, mob.position(), "boss.keeper.tide_bell", 4.0F, 0.7F);
            plinth(level, 1, false);
            plinth(level, 3, false);
        }
        if (phase == 2 && dissonant && health <= 0.25F) phase = 3;
        if (!lowDone && phase >= 2 && health <= (dissonant ? 0.1F : 0.25F)) {
            lowDone = true;
            lowTide = 0;
            dropBlows();
            flood(level, false);
            BossSound.play(level, mob.position(), "boss.keeper.strand", 4.0F, 0.8F);
        }
        if (mob.isInWater() && age % 20 == 0) mob.heal(mob.getMaxHealth() * 0.005F);
        if (floundering > 0 && --floundering == 0) mob.setNoAi(false);
        // shoved onto a plinth: stranded there, floundering, for 40 ticks
        int on = onPlinth(mob.position());
        if (on >= 0 && floundering == 0 && !mob.isInWater()) {
            floundering = 40;
            mob.setNoAi(true);
            BossSound.play(level, mob.position(), "boss.keeper.strand", 2.0F, 1.0F);
            if (hollow(level) && ++strandedOn[on] >= 2) { // the same plinth twice: it drowns the plinth
                strandedOn[on] = 0;
                int drowned = on;
                windup(30, new GroundMark(Vec3.atCenterOf(plinthAt(on)).add(0, 0.6, 0), 2.0, ParticleTypes.BUBBLE_POP), () -> {
                    plinth(level, drowned, false);
                    windup(400, null, () -> plinth(level, drowned, true));
                });
            }
        }
        if (lowTide >= 0) {
            low(level, mob, now, in);
            return;
        }
        // the tide's clock, each change rung 60 ticks ahead
        tide++;
        int span = flooded ? FLOOD : solo ? EBB_SOLO : EBB;
        if (tide == span - 60) BossSound.play(level, home(), "boss.keeper.tide_bell", 4.0F, flooded ? 1.0F : 1.3F);
        if (tide >= span) {
            tide = 0;
            flood(level, !flooded);
        }
        if (phase >= 3 && now >= nextSink) { // Dissonant: the plinths sink one by one
            nextSink = now + 300;
            for (int i = 0; i < 4; i++) {
                if (plinthUp[i]) {
                    plinth(level, i, false);
                    break;
                }
            }
        }
        wave(level, mob, now, in);
        if (in.isEmpty()) return;
        ServerPlayer target = in.get(level.random.nextInt(in.size()));
        if (now >= nextVolley && director.admit(target.getUUID(), now, 20)) {
            nextVolley = now + 60;
            volley(level, mob, target);
        }
        if (mob.isInWater() && floundering == 0 && now >= nextSurge) {
            for (ServerPlayer p : in) {
                if (p.distanceToSqr(mob) <= 36.0 && director.admit(p.getUUID(), now, 20)) {
                    nextSurge = now + 100;
                    surge(level, mob, p.position(), phase >= 3 ? 2 : 1);
                    break;
                }
            }
        }
        if (flooded && now >= nextUndertow && director.admit(null, now, 30)) {
            nextUndertow = now + 200;
            undertow(level, mob);
            if (in.size() >= 8) undertow(level, mob);
        }
        if (!flooded && now >= nextRain && director.admit(null, now, 25)) {
            nextRain = now + 80;
            rain(level, mob, target);
        }
        if (phase >= 2 && waveDir == null && now >= nextWave && director.admit(null, now, 40)) {
            nextWave = now + 400;
            startWave(level);
        }
        if (phase >= 2 && now >= nextAdds) {
            nextAdds = now + 400;
            adds.removeIf(id -> !(level.getEntity(id) instanceof Mob m) || !m.isAlive());
            for (int i = adds.size(); i < 2; i++) {
                Bogged add = EntityType.BOGGED.create(level);
                if (add == null) break;
                Vec3 at = home().add(i == 0 ? 9 : -9, 0, 0);
                add.moveTo(at.x, at.y, at.z, 0.0F, 0.0F);
                add.setItemSlot(EquipmentSlot.MAINHAND, ItemStack.EMPTY); // no vanilla arrows from the fight (#2065)
                level.addFreshEntity(add);
                adds.add(add.getUUID());
            }
        }
    }

    /** Three bog arrows at one player: 12% each and three seconds of poison. */
    private void volley(ServerLevel level, Mob mob, ServerPlayer target) {
        UUID id = target.getUUID();
        face(mob, target.position());
        for (int i = 0; i < 3; i++) {
            windup(20 + i * 5, null, () -> {
                if (!(level.getEntity(id) instanceof ServerPlayer quarry) || !quarry.isAlive()) return;
                Vec3 from = mob.getEyePosition();
                Vec3 way = quarry.position().add(0, 1.0, 0).subtract(from).normalize().scale(1.4);
                LayerShot.fire(level, LayerRegistry.BOG_ARROW.get(), from, way, 40).gravity(0.01).reach(0.3).trail(ParticleTypes.ITEM_SLIME)
                        .strikes(e -> e instanceof Player p && p.isAlive() && !p.isSpectator(), (shot, hit) -> {
                            Player p = (Player) hit;
                            if (strike(mob, p, "bog_arrow", 0.12F, true)) p.addEffect(new MobEffectInstance(MobEffects.POISON, 60));
                        });
            });
        }
    }

    /** The riptide surge: it sinks, bubbles run a lane 1.5 wide, and it surges down it. */
    private void surge(ServerLevel level, Mob mob, Vec3 toward, int chain) {
        Vec3 from = new Vec3(mob.getX(), floor(), mob.getZ());
        Vec3 flat = new Vec3(toward.x - from.x, 0, toward.z - from.z);
        Vec3 dir = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 to = from.add(dir.scale(9.0));
        GroundLane lane = new GroundLane(from, to, 1.5, ParticleTypes.BUBBLE_POP);
        windup(20, lane, () -> {
            for (ServerPlayer p : fighters(level)) {
                if (inLane(lane, p.position()) && Math.abs(p.getY() - floor()) <= 3.0) strike(mob, p, "keeper_surge", 0.25F, true);
            }
            if (inHall(to)) mob.teleportTo(to.x, mob.getY(), to.z);
            if (chain > 1 && !fighters(level).isEmpty()) surge(level, mob, fighters(level).get(0).position(), chain - 1);
        });
    }

    /** The undertow: a whirlpool opens and for 60 ticks the water drags everyone within eight blocks toward it. */
    private void undertow(ServerLevel level, Mob mob) {
        double angle = level.random.nextDouble() * Math.PI * 2;
        Vec3 drain = home().add(Math.cos(angle) * 7.0, 0, Math.sin(angle) * 7.0);
        windup(30, new GroundMark(drain, 1.5, ParticleTypes.BUBBLE_POP), () -> {
            for (int t = 1; t <= 60; t++) {
                windup(t, null, () -> {
                    if (!flooded) return;
                    for (ServerPlayer p : fighters(level)) {
                        double d = p.position().distanceToSqr(drain);
                        if (d > 64.0 || onPlinth(p.position()) >= 0 || !p.isInWater()) continue;
                        if (d <= 2.25) {
                            if (age % 20 == 0) strike(mob, p, "keeper_undertow", 0.15F, false);
                            continue;
                        }
                        Vec3 pull = drain.subtract(p.position()).multiply(1, 0, 1).normalize().scale(0.07);
                        p.push(pull.x, 0.0, pull.z);
                        p.hurtMarked = true;
                    }
                });
            }
        });
    }

    /** At the ebb: the stave points at the sky, a 90° cone is marked, and arrows fall across it. */
    private void rain(ServerLevel level, Mob mob, ServerPlayer target) {
        Vec3 at = new Vec3(mob.getX(), floor(), mob.getZ());
        float yaw = (float) Math.toDegrees(Math.atan2(-(target.getX() - at.x), target.getZ() - at.z));
        GroundArc cone = new GroundArc(at, yaw, 1.0, 13.0, 45.0, ParticleTypes.ITEM_SLIME);
        face(mob, target.position());
        windup(25, cone, () -> {
            for (int k = 0; k < 14; k++) {
                double r = 2.0 + level.random.nextDouble() * 11.0, a = Math.toRadians(yaw + level.random.nextDouble() * 90.0 - 45.0);
                LayerShot.fire(level, LayerRegistry.BOG_ARROW.get(), new Vec3(at.x - Math.sin(a) * r, floor() + 14.0, at.z + Math.cos(a) * r),
                        new Vec3(0, -1.4, 0), 12).trail(ParticleTypes.ITEM_SLIME);
            }
            windup(10, null, () -> {
                for (ServerPlayer p : fighters(level)) {
                    if (cone.contains(p.position()) && Math.abs(p.getY() - floor()) <= 4.0) strike(mob, p, "keeper_rain", 0.2F, true);
                }
            });
        });
    }

    /** The tidal wave's tell: the water draws back from one side, then a wave crosses the dome. */
    private void startWave(ServerLevel level) {
        double angle = level.random.nextInt(4) * Math.PI / 2;
        Vec3 dir = new Vec3(Math.cos(angle), 0, Math.sin(angle));
        Vec3 side = new Vec3(-dir.z, 0, dir.x);
        Vec3 edge = home().subtract(dir.scale(HALL));
        BossSound.play(level, edge, "boss.keeper.wave", 5.0F, 1.0F);
        windup(40, new GroundLane(edge.subtract(side.scale(HALL)), edge.add(side.scale(HALL)), 1.0, ParticleTypes.SPLASH), () -> {
            waveDir = dir;
            waveAt = -HALL;
            swept.clear();
        });
    }

    private void wave(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (waveDir == null) return;
        Vec3 dir = waveDir, side = new Vec3(-dir.z, 0, dir.x), mid = home().add(dir.scale(waveAt));
        for (double s = -HALL; s <= HALL; s += 1.0) {
            level.sendParticles(ParticleTypes.SPLASH, mid.x + side.x * s, floor() + 1.2, mid.z + side.z * s, 3, 0.2, 0.6, 0.2, 0.0);
        }
        for (ServerPlayer p : in) {
            double along = (p.getX() - home().x) * dir.x + (p.getZ() - home().z) * dir.z;
            if (Math.abs(along - waveAt) > 1.0 || onPlinth(p.position()) >= 0 || p.getY() > floor() + 2.2) continue;
            if (swept.putIfAbsent(p.getUUID(), now) == null) strike(mob, p, "keeper_wave", 0.1F, false);
            p.push(dir.x * 0.6, 0.1, dir.z * 0.6); // carried toward the far wall
            p.hurtMarked = true;
        }
        waveAt += 0.5;
        if (waveAt > HALL) waveDir = null;
    }

    /**
     * The low tide: the sea runs out and it stands stranded on dry stone, firing everything it has, while the water
     * comes back as a wall closing on the middle over 400 ticks. When the wall meets, the flood is back.
     */
    private void low(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        lowTide++;
        double ring = HALL * (1.0 - lowTide / 400.0);
        if (age % 2 == 0) {
            for (int k = 0; k < 40; k++) {
                double a = k * Math.PI / 20;
                level.sendParticles(ParticleTypes.SPLASH, home().x + Math.cos(a) * ring, floor() + 0.5 + lowTide / 100.0, home().z + Math.sin(a) * ring, 2, 0.2, 0.8, 0.2, 0.0);
            }
        }
        if (!in.isEmpty() && lowTide % 30 == 0) volley(level, mob, in.get(level.random.nextInt(in.size())));
        if (!in.isEmpty() && lowTide % 90 == 45) rain(level, mob, in.get(level.random.nextInt(in.size())));
        if (lowTide >= 400) {
            lowTide = -1;
            for (ServerPlayer p : in) { // the returning water lifts everyone off their feet
                p.push(0.0, 0.7, 0.0);
                p.hurtMarked = true;
            }
            BossSound.play(level, home(), "boss.keeper.wave", 5.0F, 0.8F);
            tide = 0;
            flood(level, true);
        }
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (dormant) return super.bossHurt(level, mob, source, amount);
        if (mob.isInWater()) { // the strand rule: in water, blows splash off
            BossSound.play(level, mob.position(), "boss.keeper.slap", 1.5F, 1.0F);
            level.sendParticles(ParticleTypes.SPLASH, mob.getX(), mob.getY() + 1.0, mob.getZ(), 12, 0.4, 0.6, 0.4, 0.0);
            return 0.0F;
        }
        return amount;
    }

    @Override
    void reset(ServerLevel level, @Nullable Mob mob) {
        water.undoAll(level);
        plinths.undoAll(level);
        flooded = false;
        for (int i = 0; i < 4; i++) {
            plinthUp[i] = false;
            strandedOn[i] = 0;
        }
        for (UUID id : adds) {
            if (level.getEntity(id) instanceof Mob add) add.discard();
        }
        adds.clear();
        waveDir = null;
        lowTide = -1;
        lowDone = false;
        floundering = 0;
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putBoolean("Flooded", flooded);
        tag.putInt("Tide", tide);
        tag.putBoolean("LowDone", lowDone);
        byte[] up = new byte[4];
        for (int i = 0; i < 4; i++) up[i] = (byte) (plinthUp[i] ? 1 : 0);
        tag.putByteArray("Plinths", up);
        water.save(tag, "Water");
        plinths.save(tag, "PlinthBlocks");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        flooded = tag.getBoolean("Flooded");
        tide = tag.getInt("Tide");
        lowDone = tag.getBoolean("LowDone");
        byte[] up = tag.getByteArray("Plinths");
        for (int i = 0; i < 4; i++) plinthUp[i] = i < up.length && up[i] != 0;
        water.load(tag, "Water");
        plinths.load(tag, "PlinthBlocks");
    }
}
