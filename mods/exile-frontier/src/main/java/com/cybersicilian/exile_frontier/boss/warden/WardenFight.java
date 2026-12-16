package com.cybersicilian.exile_frontier.boss.warden;

import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.FightBlocks;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.layer.LayerFight;
import com.cybersicilian.exile_frontier.boss.layer.LayerFights;
import com.cybersicilian.exile_frontier.boss.sense.NoiseField;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import org.joml.Vector3f;

/**
 * The Warden, Listening Dark (docs/bosses/09-warden.md; #2292): Act 6's fight, laid over vanilla's Warden
 * ({@link LayerFight}). The Sculk Tuning Bell calls it up in the Hushed City's plaza; from then on vanilla's brain is
 * off (no anger, no Darkness, no digging away) and this class walks it, poses it and picks what it does. Its verb is
 * passing the noise: it is blind and goes for the loudest thing it hears ({@link NoiseField}), so the group decides
 * who is loud. This class is the fight's frame: the call, the noise each player makes and how it shows, the arena's
 * fight blocks (placed blocks the city takes back, shriekers, lanterns, the sculk flood, listener buds), the phases and
 * the Stalk, the reset and the fall. {@link WardenMoves} holds the attacks.
 */
public final class WardenFight extends LayerFight {
    public static final String KIND = "warden";
    /** The tag on the bell's Warden, so a shrieker's Warden is never taken for it. */
    public static final String TAG = "exile_frontier.listening_dark";
    public static final String FLAG = "boss/warden";
    static final double ARENA = 22.0, PRESENT = 30.0, BUD_REACH = 5.0;
    static final int HEIGHT = 18, FLOOD = 14, BELL_AGAIN = 1200, PLACED_FOR = 200;
    static final float SCALE = 1.25F;
    /** The bell's Warden's solo max health, set on it at {@link #summon} and read by tools/progression/yardstick.py:
     *  inside Act 6's boss window (7779-15558; Ian's Q1, 2026-12-16; vanilla's 500 before). Party scaling (the
     *  party_scaled tag) multiplies it. A Warden a shrieker calls keeps vanilla's 500. */
    static final double MAX_HEALTH = 8000.0;
    static final DustParticleOptions TEAL = new DustParticleOptions(new Vector3f(0.32F, 0.9F, 0.91F), 1.2F);
    static final DustParticleOptions BONE = new DustParticleOptions(new Vector3f(0.91F, 0.88F, 0.8F), 1.2F);
    static final TagKey<Block> MUFFLES = TagKey.create(Registries.BLOCK, ExileFrontier.id("muffles_noise"));
    private static final ResourceKey<Structure> HUSHED_CITY = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "hushed_city"));
    private static final ResourceKey<Structure> ANCIENT_CITY = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.withDefaultNamespace("ancient_city"));
    private static final ResourceLocation LOOT = ExileFrontier.id("entities/warden");

    enum State { EMERGE, HUNT, ROAR, VEXED, LISTEN, STALK, DIG, RISE, LEAVE }

    final NoiseField noise = new NoiseField();
    final WardenMoves moves = new WardenMoves(this);
    State state = State.EMERGE;
    int stateTicks;
    /** Where it came up, on the frame's side of the bell: where it goes back to open its ribs. */
    Vec3 home = Vec3.ZERO;
    boolean buds75, stalked, third;
    /** What its hurt is multiplied by until {@link #bonusUntil} (a frustrated Listen, the open heart after a clean Stalk). */
    float bonus = 1.0F;
    long bonusUntil, bellDarkUntil, nextBudAt;
    private @Nullable Runnable afterRoar;
    private int blocked;
    private @Nullable Vec3 riseAt;

    /** Blocks players set down in the arena: the city takes each back as sculk vein. */
    final FightBlocks.Laid placed = new FightBlocks.Laid((level, pos, early) -> {
        BlockState below = level.getBlockState(pos.below());
        boolean stands = below.isFaceSturdy(level, pos.below(), Direction.UP);
        level.setBlock(pos, stands ? Blocks.SCULK_VEIN.defaultBlockState()
                .setValue(MultifaceBlock.getFaceProperty(Direction.DOWN), true) : Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 8, 0.3, 0.3, 0.3, 0.02);
    });
    /** Shriekers and listener buds the fight put down: gone when it ends. */
    final FightBlocks.Laid shriekers = new FightBlocks.Laid((level, pos, early) -> clearIf(level, pos, Blocks.SCULK_SHRIEKER));
    final FightBlocks.Laid buds = new FightBlocks.Laid((level, pos, early) -> clearIf(level, pos, WardenRegistry.LISTENER_BUD.get()));
    /** What the Stalk took: the plaza's lanterns, and the floor the sculk flooded, each with what stood there. */
    final Map<BlockPos, BlockState> lanterns = new LinkedHashMap<>(), flooded = new LinkedHashMap<>();
    private final List<BlockPos> lanternsToGo = new ArrayList<>();

    private final Map<UUID, Vec3> lastAt = new HashMap<>();
    private final Map<UUID, Boolean> grounded = new HashMap<>();
    private final Map<UUID, Integer> sprinting = new HashMap<>(), quietFor = new HashMap<>();
    private final Map<UUID, Boolean> muffled = new HashMap<>();
    /** Who moved out of turn this tick (a step un-sneaked, a jump, a blow): what a Listen and the Stalk hear. */
    final Map<UUID, Boolean> stirred = new HashMap<>();
    /** How far each player moved this tick, seen from above (the Stalk hears even a sneak, close by). */
    final Map<UUID, Double> movedBy = new HashMap<>();

    public WardenFight(UUID boss) {
        super(boss, BossEvent.BossBarColor.BLUE, BossEvent.BossBarOverlay.NOTCHED_10, ARENA + 1.0);
    }

    @Override
    public String kind() {
        return KIND;
    }

    @Override
    protected double reach() {
        return PRESENT;
    }

    int floorY() {
        return centre.getY();
    }

    // ---- the call ---------------------------------------------------------------------------------------------------

    /** Whether a bell at {@code pos} stands in the Hushed City (or vanilla's ancient city, where a pack keeps it). */
    static boolean inCity(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, h -> h.is(HUSHED_CITY)).isValid()
                || level.structureManager().getStructureWithPieceAt(pos, h -> h.is(ANCIENT_CITY)).isValid();
    }

    /** The fight a bell at {@code pos} is the centre of, if one runs. */
    static @Nullable WardenFight ofBell(ServerLevel level, BlockPos pos) {
        for (LayerFight f : LayerFights.of(level).all()) {
            if (f instanceof WardenFight w && w.centre.equals(pos)) return w;
        }
        return null;
    }

    /** Brings the Warden up before the bell at {@code bell} and starts its fight. Null if it could not be made. */
    public static @Nullable WardenFight summon(ServerLevel level, BlockPos bell) {
        Warden warden = EntityType.WARDEN.create(level);
        if (warden == null) return null;
        Vec3 spot = emergence(level, bell);
        float yaw = (float) (Mth.atan2(bell.getZ() + 0.5 - spot.z, bell.getX() + 0.5 - spot.x) * Mth.RAD_TO_DEG) - 90.0F;
        warden.moveTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        warden.finalizeSpawn(level, level.getCurrentDifficultyAt(BlockPos.containing(spot)), MobSpawnType.TRIGGERED, null);
        warden.setNoAi(true);
        warden.setPersistenceRequired();
        warden.addTag(TAG);
        base(warden, Attributes.SCALE, SCALE);
        base(warden, Attributes.ARMOR, 10.0);
        base(warden, Attributes.ARMOR_TOUGHNESS, 4.0);
        base(warden, Attributes.MAX_HEALTH, MAX_HEALTH);
        warden.setHealth(warden.getMaxHealth());
        level.addFreshEntity(warden);
        WardenFight fight = new WardenFight(warden.getUUID());
        fight.centre = bell.immutable();
        fight.home = spot;
        fight.placeShriekers(level);
        LayerFights.of(level).begin(fight);
        return fight;
    }

    private static void base(Mob mob, net.minecraft.core.Holder<net.minecraft.world.entity.ai.attributes.Attribute> attribute, double value) {
        AttributeInstance at = mob.getAttribute(attribute);
        if (at != null) at.setBaseValue(value);
    }

    /** Six blocks from the bell toward the listening frame (the nearest reinforced deepslate), or north with none. */
    static Vec3 emergence(ServerLevel level, BlockPos bell) {
        BlockPos frame = null;
        double best = Double.MAX_VALUE;
        for (BlockPos p : BlockPos.betweenClosed(bell.offset(-16, 0, -16), bell.offset(16, 4, 16))) {
            if (!level.getBlockState(p).is(Blocks.REINFORCED_DEEPSLATE)) continue;
            double d = p.distSqr(bell);
            if (d < best) {
                best = d;
                frame = p.immutable();
            }
        }
        Vec3 dir = frame == null ? new Vec3(0, 0, -1)
                : new Vec3(frame.getX() - bell.getX(), 0, frame.getZ() - bell.getZ()).normalize();
        if (dir.lengthSqr() < 0.5) dir = new Vec3(0, 0, -1);
        double x = bell.getX() + 0.5 + dir.x * 6.0, z = bell.getZ() + 0.5 + dir.z * 6.0;
        return new Vec3(x, GroundTell.surface(level, x, bell.getY(), z), z);
    }

    /** Four shriekers stand round the plaza: the missing ones are put on the compass points, to go with the fight. */
    private void placeShriekers(ServerLevel level) {
        int have = 0;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-18, -2, -18), centre.offset(18, 4, 18))) {
            if (level.getBlockState(p).is(Blocks.SCULK_SHRIEKER)) have++;
        }
        for (Direction d : Direction.Plane.HORIZONTAL) {
            if (have >= 4) break;
            BlockPos at = BlockPos.containing(centre.getX() + 0.5 + d.getStepX() * 14, 0, centre.getZ() + 0.5 + d.getStepZ() * 14);
            double y = GroundTell.surface(level, at.getX() + 0.5, centre.getY(), at.getZ() + 0.5);
            BlockPos on = BlockPos.containing(at.getX(), y + 0.01, at.getZ());
            if (!level.getBlockState(on).canBeReplaced()) continue;
            shriekers.place(level, on, Blocks.SCULK_SHRIEKER.defaultBlockState(), Long.MAX_VALUE);
            have++;
        }
    }

    /** The shriekers standing round the plaza, the fight's own and the city's, in compass order from north. */
    List<BlockPos> shriekersNear(ServerLevel level) {
        List<BlockPos> out = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-18, -2, -18), centre.offset(18, 4, 18))) {
            if (level.getBlockState(p).is(Blocks.SCULK_SHRIEKER)) out.add(p.immutable());
        }
        out.sort((a, b) -> Double.compare(bearing(a), bearing(b)));
        return out;
    }

    private double bearing(BlockPos p) {
        return Mth.atan2(p.getX() - centre.getX(), -(p.getZ() - centre.getZ()));
    }

    private static void clearIf(ServerLevel level, BlockPos pos, Block block) {
        if (level.getBlockState(pos).is(block)) level.setBlock(pos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
    }

    // ---- the tick ---------------------------------------------------------------------------------------------------

    void enter(State next) {
        state = next;
        stateTicks = 0;
    }

    boolean solo(ServerLevel level) {
        return fighters(level).size() <= 1;
    }

    @Override
    protected void run(ServerLevel level, Mob mob, long now) {
        if (!(mob instanceof Warden warden)) return;
        stateTicks++;
        placed.tick(level);
        List<ServerPlayer> in = fighters(level);
        listen(level, warden, in, now);
        moves.tickMarks(level, warden, now);
        switch (state) {
            case EMERGE -> {
                if (stateTicks >= 134) {
                    warden.setPose(Pose.STANDING);
                    enter(State.HUNT);
                    moves.lastListen = now;
                }
            }
            case HUNT -> hunt(level, warden, in, now);
            case ROAR -> {
                if (stateTicks >= 84) {
                    warden.setPose(Pose.STANDING);
                    enter(State.HUNT);
                    Runnable then = afterRoar;
                    afterRoar = null;
                    if (then != null) then.run();
                }
            }
            case VEXED -> {
                if (now >= bonusUntil) {
                    warden.setPose(Pose.STANDING);
                    enter(State.HUNT);
                }
            }
            case LISTEN -> moves.listenTick(level, warden, in, now);
            case STALK -> moves.stalkTick(level, warden, in, now);
            case DIG -> {
                if (stateTicks >= 100 && riseAt != null) {
                    warden.setPos(riseAt.x, riseAt.y, riseAt.z);
                    warden.setPose(Pose.EMERGING);
                    level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_EMERGE, SoundSource.HOSTILE, 3.0F, 1.0F);
                    enter(State.RISE);
                }
            }
            case RISE -> {
                if (stateTicks >= 40) {
                    warden.setPose(Pose.STANDING);
                    moves.shove(level, warden, warden.position(), 1.5, 0.6);
                    enter(State.HUNT);
                }
            }
            case LEAVE -> {
                if (stateTicks >= 100) {
                    LayerFights.of(level).cool(centre, now + BELL_AGAIN);
                    warden.discard();
                    LayerFights.of(level).end(level, boss);
                }
            }
        }
        if (now % 20 == 0) heartbeat(level, warden, in);
        stirred.clear(); // blows land between ticks, so what stirred is read first and cleared last
    }

    /** Roars for 84 ticks, not to be hurt, then does {@code then}. */
    void roar(ServerLevel level, Warden warden, @Nullable Runnable then) {
        dropBlows();
        moves.cancel();
        warden.setPose(Pose.ROARING);
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_ROAR, SoundSource.HOSTILE, 3.0F, 1.0F);
        afterRoar = then;
        enter(State.ROAR);
    }

    private void hunt(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        float left = health(warden);
        if (!buds75 && left <= 0.75F) {
            buds75 = true;
            roar(level, warden, () -> growBuds(level, 2));
            return;
        }
        if (!stalked && left <= 0.5F) {
            stalked = true;
            moves.startStalk(level, warden, in, now);
            return;
        }
        if (!third && left <= 0.25F && dissonant(level)) {
            third = true;
            phase = 3;
            roar(level, warden, () -> moves.othersideAnswers(level));
            return;
        }
        if (buds75 && now >= nextBudAt && buds.size() < budCap(in.size())) {
            growBuds(level, 1);
        }
        moves.huntTick(level, warden, in, now);
    }

    int budCap(int players) {
        boolean late = phase >= 2;
        if (players <= 1) return late ? 2 : 1;
        if (players >= 8) return late ? 6 : 3;
        return late ? 4 : 2;
    }

    /** Sprouts up to {@code count} listener buds at radius 10, under the cap. */
    void growBuds(ServerLevel level, int count) {
        int cap = budCap(fighters(level).size());
        for (int i = 0; i < count && buds.size() < cap; i++) {
            for (int tries = 0; tries < 12; tries++) {
                double a = level.random.nextDouble() * Math.PI * 2.0;
                double x = centre.getX() + 0.5 + Math.cos(a) * 10.0, z = centre.getZ() + 0.5 + Math.sin(a) * 10.0;
                BlockPos on = BlockPos.containing(x, GroundTell.surface(level, x, floorY(), z) + 0.01, z);
                if (!level.getBlockState(on).canBeReplaced() || buds.has(on)) continue;
                buds.place(level, on, WardenRegistry.LISTENER_BUD.get().defaultBlockState(), Long.MAX_VALUE);
                level.playSound(null, on, SoundEvents.SCULK_CATALYST_BLOOM, SoundSource.HOSTILE, 1.5F, 0.8F);
                break;
            }
        }
        nextBudAt = level.getGameTime() + (phase >= 2 ? 600 : 800);
    }

    // ---- noise ------------------------------------------------------------------------------------------------------

    /** A noise a player made: added to their noise, and in the Heart a Sound Mark where they made it. */
    public void noisy(ServerLevel level, Player player, float amount) {
        if (state == State.EMERGE || state == State.LEAVE) return;
        UUID id = player.getUUID();
        if (WardenRegistry.silent(player)) return;
        float heard = amount;
        if (phase >= 2 && level.getBlockState(player.getOnPos()).is(Blocks.SCULK) && flooded.containsKey(player.getOnPos())) heard *= 1.5F;
        noise.add(id, heard);
        stirred.put(id, true);
        if (amount >= 8.0F) moves.mark(level, player, level.getGameTime());
    }

    /** Each player's noise this tick, and what the Warden hears of it. */
    private void listen(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        movedBy.clear();
        for (ServerPlayer p : in) {
            UUID id = p.getUUID();
            Vec3 was = lastAt.put(id, p.position());
            boolean onGround = p.onGround();
            Boolean wasGrounded = grounded.put(id, onGround);
            double moved = was == null ? 0.0 : Math.hypot(p.getX() - was.x, p.getZ() - was.z);
            movedBy.put(id, moved);
            boolean soft = level.getBlockState(p.getOnPos()).is(BlockTags.DAMPENS_VIBRATIONS);
            boolean silent = WardenRegistry.silent(p);
            if (wasGrounded != null && wasGrounded != onGround && !p.isCrouching() && !silent) {
                noise.add(id, soft ? 3.0F : 6.0F); // a jump, or a landing
                stirred.put(id, true);
            }
            if (p.isCrouching() || moved < 0.02) {
                noise.quiet(id, 1.0F);
                sprinting.put(id, 0);
            } else if (!silent) {
                stirred.put(id, true);
                if (p.isSprinting()) {
                    int run = sprinting.merge(id, 1, Integer::sum);
                    if (run % 20 == 0) noisy(level, p, soft ? 4.0F : 8.0F);
                } else {
                    sprinting.put(id, 0);
                    noise.add(id, soft ? 0.075F : 0.15F);
                }
            }
            if (now % 10 == 0) muffled.put(id, muffledPath(level, p.getEyePosition(), warden.getEyePosition()));
            if (now % 5 == 0) ripple(level, p, warden);
            if (hollow(level) && state == State.HUNT) sniffOut(level, warden, p, now);
        }
        lastAt.keySet().retainAll(ids(in));
    }

    private static java.util.Set<UUID> ids(List<ServerPlayer> in) {
        java.util.Set<UUID> out = new java.util.HashSet<>();
        for (ServerPlayer p : in) out.add(p.getUUID());
        return out;
    }

    /** What the Warden hears now: the loudest source, with the buds' doubling, height and what muffles the way. */
    @Nullable NoiseField.Source hear(ServerLevel level, Warden warden, List<ServerPlayer> in, long now) {
        Map<UUID, Vec3> where = new HashMap<>();
        Map<UUID, Double> gain = new HashMap<>();
        Map<UUID, Boolean> flat = new HashMap<>();
        for (ServerPlayer p : in) {
            if (flat(p.position()) > (ARENA + 2.0) * (ARENA + 2.0)) continue; // past the plaza: it will not follow
            UUID id = p.getUUID();
            where.put(id, p.position());
            double g = 1.0;
            boolean byBud = nearBud(p.position());
            if (byBud) g *= 2.0;
            if (p.getY() > floorY() + 4.0) g *= 2.0;
            if (Boolean.TRUE.equals(muffled.get(id))) g *= 0.5;
            gain.put(id, g);
            flat.put(id, byBud);
        }
        return noise.hear(warden.position(), where, id -> gain.getOrDefault(id, 1.0), id -> flat.getOrDefault(id, false), now);
    }

    boolean nearBud(Vec3 at) {
        for (BlockPos b : buds.positions()) {
            if (b.distToCenterSqr(at) <= BUD_REACH * BUD_REACH) return true;
        }
        return false;
    }

    /** Whether wool, carpet or soundproof glass stands between a noise and the Warden's ear. */
    private static boolean muffledPath(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 step = to.subtract(from);
        int n = Math.min(32, (int) step.length());
        if (n <= 0) return false;
        step = step.scale(1.0 / n);
        Vec3 at = from;
        for (int i = 0; i < n; i++) {
            at = at.add(step);
            if (level.getBlockState(BlockPos.containing(at)).is(MUFFLES)) return true;
        }
        return false;
    }

    /** A player's noise, drawn for everyone as ripples round their feet: teal, bone-white on the one it hears. */
    private void ripple(ServerLevel level, ServerPlayer p, Warden warden) {
        float n = noise.noise(p.getUUID());
        if (n < 2.0F) return;
        NoiseField.Source held = noise.held();
        boolean heard = held != null && p.getUUID().equals(held.player());
        double r = 0.4 + n / NoiseField.MAX * 1.2;
        int points = 6 + (int) (n / 12.0F);
        for (int i = 0; i < points; i++) {
            double a = i * Math.PI * 2.0 / points + level.getGameTime() * 0.05;
            level.sendParticles(heard ? BONE : TEAL, p.getX() + Math.cos(a) * r, p.getY() + 0.05, p.getZ() + Math.sin(a) * r,
                    1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    /** The fight's clock: its heartbeat, close in the ear of the one it hears, and the buds' pulse. */
    private void heartbeat(ServerLevel level, Warden warden, List<ServerPlayer> in) {
        NoiseField.Source held = noise.held();
        for (ServerPlayer p : in) {
            if (state == State.STALK || (held != null && p.getUUID().equals(held.player()))) {
                p.playNotifySound(SoundEvents.WARDEN_HEARTBEAT, SoundSource.HOSTILE, 2.0F, 1.0F);
            }
        }
        for (BlockPos b : buds.positions()) {
            level.sendParticles(TEAL, b.getX() + 0.5, b.getY() + 0.7, b.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.0);
            BossSound.play(level, Vec3.atCenterOf(b), "boss.warden.bud_pulse", 0.6F, 1.0F);
        }
    }

    /** Hollow: a player near it who stays silent too long is sniffed out. */
    private void sniffOut(ServerLevel level, Warden warden, ServerPlayer p, long now) {
        UUID id = p.getUUID();
        if (p.distanceToSqr(warden) > 100.0 || noise.noise(id) >= 10.0F) {
            quietFor.put(id, 0);
            return;
        }
        if (quietFor.merge(id, 1, Integer::sum) < 100) return;
        quietFor.put(id, 0);
        moves.face(warden, p.position());
        warden.setPose(Pose.SNIFFING);
        level.playSound(null, p.blockPosition(), SoundEvents.WARDEN_SNIFF, SoundSource.HOSTILE, 2.0F, 1.0F);
        windup(40, null, () -> {
            if (state == State.HUNT) warden.setPose(Pose.STANDING);
            if (p.isAlive()) noise.expose(id, 60.0F);
        });
    }

    // ---- the bell, blocks and hits ----------------------------------------------------------------------------------

    /** A player rang the bell mid-fight: a decoy at the bell, then its tongue goes dark. False while it is dark. */
    boolean bellRung(ServerLevel level, long now) {
        if (now < bellDarkUntil) return false;
        noise.decoy(Vec3.atCenterOf(centre), 80.0F, now, 60);
        bellDarkUntil = now + (solo(level) ? 120 : 200);
        if (state == State.STALK) moves.bellInStalk();
        return true;
    }

    @Override
    public void placed(ServerLevel level, BlockPos pos, @Nullable Entity by) {
        if (flat(Vec3.atCenterOf(pos)) > ARENA * ARENA || pos.getY() < floorY() - 4 || pos.getY() > floorY() + HEIGHT) return;
        if (level.getBlockState(pos).is(WardenRegistry.SCULK_TUNING_BELL.get())) return;
        placed.lay(pos, level.getGameTime() + PLACED_FOR);
        level.sendParticles(ParticleTypes.SCULK_CHARGE_POP, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 6, 0.3, 0.3, 0.3, 0.01);
        if (by instanceof Player player) noisy(level, player, 40.0F);
    }

    @Override
    public boolean mayBreak(ServerLevel level, BlockPos pos, Player by) {
        if (pos.equals(centre)) return false; // the bell stays
        if (flat(Vec3.atCenterOf(pos)) > ARENA * ARENA) return true;
        if (buds.forget(pos)) {
            noisy(level, by, 12.0F); // killing a bud is loud
            nextBudAt = level.getGameTime() + (phase >= 2 ? 600 : 800);
            return true;
        }
        if (shriekers.has(pos)) return false;
        noisy(level, by, placed.forget(pos) ? 12.0F : 40.0F);
        return true;
    }

    @Override
    public float bossHurt(ServerLevel level, Mob mob, DamageSource source, float amount) {
        if (state == State.EMERGE || state == State.ROAR || state == State.STALK || state == State.DIG
                || state == State.RISE || state == State.LEAVE) {
            return 0.0F;
        }
        float out = amount;
        long now = level.getGameTime();
        if (now < bonusUntil) out *= bonus;
        if (source.getEntity() instanceof Player player) {
            boolean shot = source.getDirectEntity() instanceof Projectile;
            noisy(level, player, shot ? 8.0F : 12.0F);
            if (phase >= 2 && moves.onHeart(mob, source)) out *= 1.5F; // the open heart, from the front at chest height
        }
        return out;
    }

    @Override
    public float playerHurt(ServerLevel level, ServerPlayer player, DamageSource source, float amount) {
        // Being hit clears you: a blow of a fifth of your health zeroes your noise and it cannot hear you for 40 ticks.
        if (source.getEntity() != null && source.getEntity().getUUID().equals(boss) && amount >= player.getMaxHealth() * 0.2F) {
            noise.clear(player.getUUID(), level.getGameTime(), 40);
            moves.graced(player.getUUID(), level.getGameTime());
        }
        return amount;
    }

    @Override
    protected void emptied(ServerLevel level, Mob mob) {
        if (state == State.LEAVE || state == State.EMERGE) return;
        dropBlows();
        moves.cancel();
        mob.setPose(Pose.DIGGING);
        level.playSound(null, mob.blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 1.0F);
        enter(State.LEAVE);
    }

    /** Its quarry is under the floor or walled off: it digs and comes up under where it last heard them. */
    void digTo(ServerLevel level, Warden warden, Vec3 at) {
        dropBlows();
        moves.cancel();
        double x = at.x, z = at.z;
        double max = ARENA - 1.0, d = Math.sqrt(flat(at));
        if (d > max) {
            x = centre.getX() + 0.5 + (x - centre.getX() - 0.5) * max / d;
            z = centre.getZ() + 0.5 + (z - centre.getZ() - 0.5) * max / d;
        }
        riseAt = new Vec3(x, GroundTell.surface(level, x, Math.max(at.y, floorY()), z), z);
        warden.setPose(Pose.DIGGING);
        level.playSound(null, warden.blockPosition(), SoundEvents.WARDEN_DIG, SoundSource.HOSTILE, 3.0F, 1.0F);
        enter(State.DIG);
    }

    /** One step of its walk toward {@code to}, held to the plaza. False when it could not move (a wall, a drop). */
    boolean walk(ServerLevel level, Warden warden, Vec3 to, double speed) {
        Vec3 from = warden.position();
        Vec3 dir = new Vec3(to.x - from.x, 0.0, to.z - from.z);
        double left = dir.length();
        if (left < 0.05) return true;
        dir = dir.scale(Math.min(speed, left) / left);
        double x = from.x + dir.x, z = from.z + dir.z;
        if (flat(new Vec3(x, 0, z)) > ARENA * ARENA) return false;
        double y = GroundTell.surface(level, x, from.y + 0.5, z);
        BlockPos feet = BlockPos.containing(x, y + 0.01, z);
        boolean open = level.getBlockState(feet).getCollisionShape(level, feet).isEmpty()
                && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
        if (Math.abs(y - from.y) > 1.1 || !open) {
            blocked++;
            return false;
        }
        blocked = 0;
        warden.setPos(x, y, z);
        moves.face(warden, to);
        return true;
    }

    int blockedFor() {
        return blocked;
    }

    void unblock() {
        blocked = 0;
    }

    // ---- the Stalk's fight blocks -----------------------------------------------------------------------------------

    /** Notes the plaza's soul lanterns, to blow out four a second. */
    void findLanterns(ServerLevel level) {
        lanternsToGo.clear();
        int r = (int) ARENA;
        for (BlockPos p : BlockPos.betweenClosed(centre.offset(-r, -2, -r), centre.offset(r, HEIGHT, r))) {
            BlockState s = level.getBlockState(p);
            if (s.is(Blocks.SOUL_LANTERN) || s.is(Blocks.LANTERN)) lanternsToGo.add(p.immutable());
        }
    }

    /** Blows out the next lantern, if any is left. */
    void snuffLantern(ServerLevel level) {
        if (lanternsToGo.isEmpty()) return;
        BlockPos p = lanternsToGo.remove(lanternsToGo.size() - 1);
        BlockState s = level.getBlockState(p);
        if (!s.is(Blocks.SOUL_LANTERN) && !s.is(Blocks.LANTERN)) return;
        lanterns.put(p, s);
        level.setBlock(p, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
        level.sendParticles(ParticleTypes.SMOKE, p.getX() + 0.5, p.getY() + 0.5, p.getZ() + 0.5, 6, 0.1, 0.1, 0.1, 0.01);
        level.playSound(null, p, SoundEvents.CANDLE_EXTINGUISH, SoundSource.BLOCKS, 2.0F, 0.6F);
    }

    /** Floods the floor's ring at {@code radius} blocks from its feet (the bell's side) with sculk. */
    void floodRing(ServerLevel level, int radius) {
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                if ((int) Math.round(Math.hypot(dx, dz)) != radius) continue;
                for (int dy = 2; dy >= -3; dy--) {
                    BlockPos p = centre.offset(dx, dy, dz);
                    BlockState s = level.getBlockState(p);
                    if (s.isAir() || !s.isCollisionShapeFullBlock(level, p)) continue;
                    BlockState over = level.getBlockState(p.above());
                    if (over.isCollisionShapeFullBlock(level, p.above())) continue;
                    if (s.is(Blocks.SCULK) || s.hasBlockEntity() || s.is(BlockTags.DAMPENS_VIBRATIONS)
                            || s.is(Blocks.REINFORCED_DEEPSLATE) || s.is(Blocks.BEDROCK) || over.is(BlockTags.WOOL_CARPETS)) {
                        break;
                    }
                    flooded.put(p.immutable(), s);
                    level.setBlock(p, Blocks.SCULK.defaultBlockState(), Block.UPDATE_CLIENTS);
                    break;
                }
            }
        }
        level.playSound(null, centre, SoundEvents.SCULK_BLOCK_SPREAD, SoundSource.HOSTILE, 1.5F, 0.8F);
    }

    /** The carapace is gone and the ribs stand open: the Heart. */
    void openHeart(ServerLevel level, Warden warden) {
        phase = 2;
        base(warden, Attributes.ARMOR, 4.0);
        Vec3 chest = warden.position().add(0.0, warden.getBbHeight() * 0.6, 0.0);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.BONE_BLOCK.defaultBlockState()),
                chest.x, chest.y, chest.z, 60, 0.6, 0.6, 0.6, 0.1);
        level.sendParticles(TEAL, chest.x, chest.y, chest.z, 30, 0.3, 0.3, 0.3, 0.0);
        BossSound.play(level, chest, "boss.warden.heart_crack", 3.0F, 1.0F);
    }

    // ---- the end ----------------------------------------------------------------------------------------------------

    @Override
    public void bossDied(ServerLevel level, Mob mob, DamageSource source) {
        drop(level, mob, source, LOOT, mob.position());
        Resonance.bossFell(level.getServer(), FLAG);
    }

    @Override
    public void ended(ServerLevel level) {
        super.ended(level);
        moves.cancel();
        placed.undoAll(level);
        shriekers.undoAll(level);
        buds.undoAll(level);
        flooded.forEach((pos, was) -> {
            if (level.isLoaded(pos) && level.getBlockState(pos).is(Blocks.SCULK)) level.setBlock(pos, was, Block.UPDATE_CLIENTS);
        });
        flooded.clear();
        lanterns.forEach((pos, was) -> {
            if (level.isLoaded(pos) && level.getBlockState(pos).isAir()) level.setBlock(pos, was, Block.UPDATE_CLIENTS);
        });
        lanterns.clear();
        noise.reset();
    }

    @Override
    public CompoundTag save(HolderLookup.Provider registries) {
        CompoundTag tag = super.save(registries);
        tag.putString("State", state.name());
        tag.putInt("StateTicks", stateTicks);
        tag.putDouble("HomeX", home.x);
        tag.putDouble("HomeY", home.y);
        tag.putDouble("HomeZ", home.z);
        tag.putBoolean("Buds75", buds75);
        tag.putBoolean("Stalked", stalked);
        tag.putBoolean("Third", third);
        tag.putLong("NextBud", nextBudAt);
        placed.save(tag, "Placed");
        shriekers.save(tag, "Shriekers");
        buds.save(tag, "Buds");
        tag.put("Flooded", states(flooded));
        tag.put("Lanterns", states(lanterns));
        noise.save(tag, "Noise");
        return tag;
    }

    @Override
    public void load(CompoundTag tag, HolderLookup.Provider registries) {
        super.load(tag, registries);
        try {
            state = State.valueOf(tag.getString("State"));
        } catch (IllegalArgumentException e) {
            state = State.HUNT;
        }
        // A set piece cut by a reload is not picked up mid-step: it hunts again, and the Stalk's blocks are already down.
        if (state == State.LISTEN || state == State.STALK || state == State.ROAR || state == State.VEXED
                || state == State.DIG || state == State.RISE) {
            state = State.HUNT;
        }
        stateTicks = tag.getInt("StateTicks");
        home = new Vec3(tag.getDouble("HomeX"), tag.getDouble("HomeY"), tag.getDouble("HomeZ"));
        buds75 = tag.getBoolean("Buds75");
        stalked = tag.getBoolean("Stalked");
        third = tag.getBoolean("Third");
        nextBudAt = tag.getLong("NextBud");
        placed.load(tag, "Placed");
        shriekers.load(tag, "Shriekers");
        buds.load(tag, "Buds");
        states(tag.getList("Flooded", Tag.TAG_COMPOUND), flooded, registries);
        states(tag.getList("Lanterns", Tag.TAG_COMPOUND), lanterns, registries);
        noise.load(tag, "Noise");
    }

    private static ListTag states(Map<BlockPos, BlockState> map) {
        ListTag list = new ListTag();
        map.forEach((pos, state) -> {
            CompoundTag one = new CompoundTag();
            one.putLong("Pos", pos.asLong());
            one.put("State", NbtUtils.writeBlockState(state));
            list.add(one);
        });
        return list;
    }

    private static void states(ListTag list, Map<BlockPos, BlockState> into, HolderLookup.Provider registries) {
        into.clear();
        for (Tag t : list) {
            CompoundTag one = (CompoundTag) t;
            into.put(BlockPos.of(one.getLong("Pos")),
                    NbtUtils.readBlockState(registries.lookupOrThrow(Registries.BLOCK), one.getCompound("State")));
        }
    }
}
