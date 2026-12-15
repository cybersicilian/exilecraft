package com.cybersicilian.exile_frontier.boss.aether;

import com.cybersicilian.exile_frontier.boss.GroundLane;
import com.cybersicilian.exile_frontier.boss.GroundMark;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The Keeper of the Meridian (docs/bosses/aether-side-bosses.md § The Keeper of the Meridian; #734), laid over the
 * tagged Aether valkyrie. Its verb is keeping a light on her: once struck she turns the dome to midnight, and from
 * then on she is solid only within five blocks of a lit ambrosium torch, placed or held in either hand; anywhere else
 * blows pass through her with a whisper. A placed torch she has stood in the light of for 60 ticks flickers and is
 * snuffed; held torches cannot be. This class runs the light rule ({@link #solid}), the snuffing and Darkfall, the
 * night lunge down its glowing lane, the meridian line, the blink, Midnight at half health (held light shrinks to
 * three blocks and the three Hours' stands become pools she cannot put out), the Eclipse, and Dawn when she falls.
 * The Aether's own brain flies her between our blows; it is off only while she darts a lane. The Aether's classes
 * are not named: she is found by her tag and her torches by their ids.
 */
public final class MeridianKeeper extends KeeperFight {
    public static final String KIND = "keeper_of_the_meridian";
    private static final ResourceLocation TORCH = ResourceLocation.fromNamespaceAndPath("aether", "ambrosium_torch");
    private static final ResourceLocation WALL_TORCH = ResourceLocation.fromNamespaceAndPath("aether", "ambrosium_wall_torch");
    private static final ResourceLocation DEPOT = ResourceLocation.fromNamespaceAndPath("create", "depot");

    enum State { CALM, NIGHTFALL, FIGHT, MIDNIGHT, LUNGE }

    State state = State.CALM;
    /** Placed torches near her, with how long each has had her in its light. */
    private final Map<BlockPos, Integer> torches = new HashMap<>();
    private final List<BlockPos> hours = new ArrayList<>();
    private final Map<UUID, Long> dimmed = new HashMap<>();
    private final Map<UUID, Vec3> stoodAt = new HashMap<>();
    private final Map<UUID, Integer> stoodFor = new HashMap<>();
    private long nextLunge, nextLine, nextBlink, nextEclipse, eclipseUntil, nextDim;
    private int turn;
    private Vec3 lungeTo = Vec3.ZERO;
    private @Nullable GroundLane lungeLane;
    private boolean lunging;

    public MeridianKeeper(UUID boss) {
        super(boss, BossEvent.BossBarColor.BLUE);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    int order() {
        return 3;
    }

    @Override
    int act() {
        return 7;
    }

    @Override
    float scale() {
        return 1.6F;
    }

    @Override
    boolean ownBrain() {
        return true;
    }

    private static boolean torch(BlockState state) {
        ResourceLocation id = BuiltInRegistries.BLOCK.getKey(state.getBlock());
        return TORCH.equals(id) || WALL_TORCH.equals(id);
    }

    private static boolean torch(ItemStack stack) {
        return !stack.isEmpty() && TORCH.equals(BuiltInRegistries.ITEM.getKey(stack.getItem()));
    }

    static boolean bears(Player player) {
        return torch(player.getMainHandItem()) || torch(player.getOffhandItem());
    }

    /** How far a held torch's light reaches now: 5 blocks (7 for a lone player), 3 after Midnight, 1 in an Eclipse. */
    double held(ServerLevel level, Player player, int players) {
        long now = level.getGameTime();
        if (now < eclipseUntil || dimmed.getOrDefault(player.getUUID(), Long.MIN_VALUE) > now) return 1.0;
        return phase >= 2 ? 3.0 : players <= 1 ? 7.0 : 5.0;
    }

    /** The light rule: whether {@code at} is in ambrosium light, placed, held, or (after Midnight) an Hour's pool. */
    boolean solid(ServerLevel level, Vec3 at, List<ServerPlayer> in) {
        for (ServerPlayer p : in) {
            double reach = held(level, p, in.size());
            if (bears(p) && p.position().distanceToSqr(at) <= reach * reach) return true;
        }
        for (BlockPos t : torches.keySet()) {
            if (Vec3.atCenterOf(t).distanceToSqr(at) <= 25.0) return true;
        }
        if (phase >= 2) {
            for (BlockPos h : hours) if (Vec3.atCenterOf(h).distanceToSqr(at) <= 16.0) return true;
        }
        return false;
    }

    @Override
    boolean keepsPlaced(ServerLevel level, BlockPos pos) {
        return torch(level.getBlockState(pos));
    }

    @Override
    void fight(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (state == State.CALM) return; // she waits until she is struck (the jar's rule)
        if (age % 40 == 0) {
            for (ServerPlayer p : in) p.addEffect(new MobEffectInstance(MobEffects.DARKNESS, 100, 0, false, false));
        }
        if (age % 10 == 0) {
            scan(level, mob, now, in);
            for (ServerPlayer p : in) { // held light: a soft glow round its bearer
                if (bears(p)) level.sendParticles(ParticleTypes.WAX_OFF, p.getX(), p.getY() + 1.0, p.getZ(), 2, 0.6, 0.6, 0.6, 0.0);
            }
            if (phase >= 2) {
                for (BlockPos h : hours) level.sendParticles(ParticleTypes.END_ROD, h.getX() + 0.5, h.getY() + 1.2, h.getZ() + 0.5, 2, 0.3, 0.3, 0.3, 0.0);
            }
        }
        if (phase >= 2 && hours.isEmpty() && age % 200 == 0) findHours(level);
        float health = health(mob);
        switch (state) {
            case NIGHTFALL -> {
                if (stateTicks == 1) BossSound.play(level, mob.position(), "boss.keeper.midnight", 4.0F, 1.0F);
                if (stateTicks >= 60) {
                    nextLunge = now + 70;
                    nextLine = now + 240;
                    nextBlink = now + 300;
                    state = State.FIGHT;
                }
            }
            case MIDNIGHT -> { // the last pane goes black; the Hours on their stands begin to glow
                if (stateTicks == 1) {
                    BossSound.play(level, mob.position(), "boss.keeper.midnight", 4.0F, 0.7F);
                    findHours(level);
                }
                if (stateTicks >= 80) {
                    phase = 2;
                    nextEclipse = now + 300;
                    state = State.FIGHT;
                }
            }
            case LUNGE -> {
                mob.setNoAi(true);
                if (glide(mob, lungeTo, 1.5) || stateTicks > 20) {
                    mob.setNoAi(false);
                    lunging = false;
                    state = State.FIGHT;
                } else if (lungeLane != null) {
                    for (ServerPlayer p : in) {
                        if (p.distanceToSqr(mob) <= 4.0 && inLane(lungeLane, p.position())) strike(mob, p, "keeper_lunge", 0.3F, true);
                    }
                }
            }
            case FIGHT -> {
                if (phase == 1 && health <= 0.5F) {
                    dropBlows();
                    lunging = false;
                    state = State.MIDNIGHT;
                    stateTicks = 0;
                    return;
                }
                if (phase == 2 && dissonant(level) && health <= 0.25F) {
                    phase = 3;
                    nextDim = now + 100;
                }
                blows(level, mob, now, in);
            }
            default -> {
            }
        }
    }

    private void blows(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (in.isEmpty() || lunging) return;
        boolean eclipse = now < eclipseUntil;
        if (now >= nextLunge) {
            ServerPlayer target = in.get(Math.floorMod(turn++, in.size()));
            if (director.admit(target.getUUID(), now, 25)) {
                nextLunge = now + (eclipse ? 40 : 70);
                lunge(level, mob, target.position(), 25);
            }
        }
        if (now >= nextLine && director.admit(null, now, 30)) {
            nextLine = now + 240;
            Vec3 a = new Vec3(mob.getX(), floor(), home().z - HALL), b = new Vec3(mob.getX(), floor(), home().z + HALL);
            GroundLane line = new GroundLane(a, b, 1.5, ParticleTypes.END_ROD);
            windup(30, line, () -> {
                for (ServerPlayer p : fighters(level)) {
                    if (inLane(line, p.position())) strike(mob, p, "keeper_line", 0.25F, true);
                }
            });
        }
        if (now >= nextBlink) blink(level, mob, now, in);
        // Darkfall: three or more placed torches lit within ten blocks of her
        int lit = 0;
        for (BlockPos t : torches.keySet()) if (Vec3.atCenterOf(t).distanceToSqr(mob.position()) <= 100.0) lit++;
        if (lit >= (in.size() <= 1 ? 2 : 3) && director.admit(null, now, 30)) {
            windup(30, new GroundMark(mob.position(), 4.0, ParticleTypes.SOUL_FIRE_FLAME), () -> {
                for (BlockPos t : new ArrayList<>(torches.keySet())) {
                    if (Vec3.atCenterOf(t).distanceToSqr(mob.position()) <= 100.0) snuff(level, t);
                }
                for (ServerPlayer p : fighters(level)) {
                    if (p.distanceToSqr(mob) <= 16.0) strike(mob, p, "keeper_darkfall", 0.15F, true);
                }
            });
        }
        if (phase >= 2 && now >= nextEclipse && director.admit(null, now, 40)) {
            nextEclipse = now + (in.size() >= 8 ? 300 : 400);
            BossSound.play(level, mob.position(), "boss.keeper.midnight", 4.0F, 0.5F);
            windup(40, null, () -> eclipseUntil = level.getGameTime() + 100);
        }
        if (phase >= 3 && now >= nextDim) { // Dissonant: her snuffing reaches a held torch, unless its bearer is in an Hour's pool
            nextDim = now + 200;
            List<ServerPlayer> bearers = new ArrayList<>();
            for (ServerPlayer p : in) if (bears(p)) bearers.add(p);
            if (!bearers.isEmpty()) {
                ServerPlayer p = bearers.get(level.random.nextInt(bearers.size()));
                windup(40, (lvl, progress) -> lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY() + 1.2, p.getZ(), 1, 0.3, 0.3, 0.3, 0.0), () -> {
                    for (BlockPos h : hours) if (Vec3.atCenterOf(h).distanceToSqr(p.position()) <= 16.0) return;
                    dimmed.put(p.getUUID(), level.getGameTime() + 200);
                    BossSound.play(level, p.position(), "boss.keeper.snuff", 2.0F, 1.0F);
                });
            }
        }
        if (hollow(level)) { // a light kept in one place: she strikes its bearer out of turn
            for (ServerPlayer p : in) {
                if (!bears(p)) continue;
                Vec3 was = stoodAt.get(p.getUUID());
                if (was != null && was.distanceToSqr(p.position()) <= 4.0) {
                    if (stoodFor.merge(p.getUUID(), 1, Integer::sum) >= 100 && director.admit(p.getUUID(), now, 25)) {
                        stoodFor.put(p.getUUID(), 0);
                        lunge(level, mob, p.position(), 25);
                        return;
                    }
                } else {
                    stoodAt.put(p.getUUID(), p.position());
                    stoodFor.put(p.getUUID(), 0);
                }
            }
        }
    }

    /** The night lunge: wing edges flare, a glowing lane 1.5 wide lies on the floor, and she darts it. */
    private void lunge(ServerLevel level, Mob mob, Vec3 at, int tell) {
        Vec3 from = new Vec3(mob.getX(), floor(), mob.getZ());
        Vec3 flat = new Vec3(at.x - from.x, 0, at.z - from.z);
        Vec3 dir = flat.lengthSqr() < 0.01 ? new Vec3(1, 0, 0) : flat.normalize();
        Vec3 to = from.add(dir.scale(Math.min(22.0, Math.sqrt(flat.lengthSqr()) + 3.0)));
        GroundLane lane = new GroundLane(from, to, 1.5, ParticleTypes.END_ROD);
        lunging = true;
        face(mob, to);
        BossSound.play(level, mob.position(), "boss.keeper.lunge_bell", 3.0F, 1.0F);
        windup(tell, lane, () -> {
            lungeLane = lane;
            lungeTo = new Vec3(to.x, mob.getY(), to.z);
            state = State.LUNGE;
            stateTicks = 0;
        });
    }

    /** The blink: motes in a two-block circle where she will appear, then a lunge on a 15-tick tell. */
    private void blink(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        if (in.isEmpty() || lunging || !director.admit(null, now, 20)) return;
        nextBlink = now + 300;
        ServerPlayer target = in.get(level.random.nextInt(in.size()));
        Vec3 behind = target.position().subtract(target.getLookAngle().multiply(1, 0, 1).normalize().scale(4.0));
        Vec3 at = inHall(behind) ? new Vec3(behind.x, floor(), behind.z) : home();
        lunging = true;
        windup(20, new GroundMark(at, 2.0, ParticleTypes.PORTAL), () -> {
            mob.teleportTo(at.x, at.y, at.z);
            if (target.isAlive()) lunge(level, mob, target.position(), 15);
            else lunging = false;
        });
    }

    /** Finds the placed torches near her and counts her time in each one's light; 60 ticks and it flickers and goes. */
    private void scan(ServerLevel level, Mob mob, long now, List<ServerPlayer> in) {
        BlockPos at = mob.blockPosition();
        Map<BlockPos, Integer> seen = new HashMap<>();
        for (BlockPos p : BlockPos.betweenClosed(at.offset(-10, -3, -10), at.offset(10, 4, 10))) {
            if (!torch(level.getBlockState(p))) continue;
            BlockPos t = p.immutable();
            boolean inLight = Vec3.atCenterOf(t).distanceToSqr(mob.position()) <= 25.0;
            seen.put(t, inLight ? torches.getOrDefault(t, 0) + 10 : 0);
        }
        torches.clear();
        torches.putAll(seen);
        for (Map.Entry<BlockPos, Integer> e : seen.entrySet()) {
            if (e.getValue() != 60) continue;
            BlockPos t = e.getKey();
            windup(25, (lvl, progress) -> lvl.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, t.getX() + 0.5, t.getY() + 0.7, t.getZ() + 0.5, 1, 0.05, 0.05, 0.05, 0.0),
                    () -> snuff(level, t));
        }
    }

    private void snuff(ServerLevel level, BlockPos t) {
        if (torch(level.getBlockState(t))) level.setBlock(t, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        torches.remove(t);
        level.sendParticles(ParticleTypes.SMOKE, t.getX() + 0.5, t.getY() + 0.6, t.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.01);
        BossSound.play(level, Vec3.atCenterOf(t), "boss.keeper.snuff", 1.5F, 1.0F);
    }

    /** The three Hour stands (Create depots) in the hall: the fixed lights she cannot put out. */
    private void findHours(ServerLevel level) {
        hours.clear();
        Block depot = BuiltInRegistries.BLOCK.getOptional(DEPOT).orElse(null);
        if (depot == null) return;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-18, -3, -18), centre.offset(18, 8, 18))) {
            if (level.getBlockState(p).is(depot) && hours.size() < 3) hours.add(p.immutable());
        }
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (dormant) return super.bossHurt(level, mob, source, amount);
        if (state == State.CALM) { // the first strike: she raises a hand and the dome goes dark
            state = State.NIGHTFALL;
            stateTicks = 0;
            return amount;
        }
        if (state == State.NIGHTFALL || state == State.MIDNIGHT) return 0.0F;
        if (!solid(level, mob.position(), fighters(level))) { // shrouded: the blow passes through her
            BossSound.play(level, mob.position(), "boss.keeper.whisper", 1.5F, 1.0F);
            level.sendParticles(ParticleTypes.SMOKE, mob.getX(), mob.getY() + 1.2, mob.getZ(), 8, 0.4, 0.8, 0.4, 0.0);
            nextBlink = Math.min(nextBlink, level.getGameTime() + 20);
            return 0.0F;
        }
        return amount;
    }

    @Override
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
        super.bossDied(level, mob, source);
        // Dawn: the meridian ring breaks open and the Aether's day pours back in.
        BossSound.play(level, mob.position(), "boss.keeper.dawn", 8.0F, 1.0F);
        level.sendParticles(ParticleTypes.END_ROD, home().x, floor() + 6.0, home().z, 300, HALL * 0.6, 5.0, HALL * 0.6, 0.02);
        for (ServerPlayer p : fighters(level)) {
            p.removeEffect(MobEffects.DARKNESS);
            p.removeEffect(MobEffects.BLINDNESS);
        }
    }

    @Override
    void reset(ServerLevel level, @Nullable Mob mob) {
        state = State.CALM;
        torches.clear();
        hours.clear();
        dimmed.clear();
        stoodAt.clear();
        stoodFor.clear();
        eclipseUntil = 0;
        lunging = false;
        if (mob != null) mob.setNoAi(dormant);
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putBoolean("Night", state != State.CALM);
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        state = tag.getBoolean("Night") ? State.FIGHT : State.CALM;
    }
}
