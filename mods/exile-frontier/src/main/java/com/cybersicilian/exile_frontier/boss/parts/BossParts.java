package com.cybersicilian.exile_frontier.boss.parts;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationDefinition;
import net.saksolm.monsterexpansion.entity.animations.hitbox.AnimationPlayer;
import org.jetbrains.annotations.Nullable;

/**
 * A boss's body as Monster Expansion's monsters have it (Ian, 2026-12-03: "use the monster parts system"): hitboxes
 * that follow the bones of its GeckoLib model through every move, zones with their own hitzone (a weak spot takes
 * more, a crust plate less), and zones that break. Every zone has its own health, a share of the boss's, and cracks
 * by its own hits, chipping and ticking as it goes ({@link #level}, synced four bits a zone for the renderer's
 * cracks); at full damage it breaks (Ian, 2026-12-03: "When a piece is at full damage it should be destroyed"). It
 * shows its wear as it goes (cracked at a third taken, shattering at two thirds, then broken, {@link #wear}) and, once
 * broken, its second hitzone, or none, its hitbox gone with it. The boss answers a break in
 * {@link PartedBoss#onPartBroken}. Hits on a zone count against the boss's health times the hitzone, and the whole hit
 * against the zone's own health, so a plate breaks at its own pace however little it lets through.
 *
 * <p>Damage from nothing living (fire, lava, falls) and the boss's own globs and blasts don't land on parts: the boss
 * takes those on its own box as before. Until the model's files ship ({@link BedrockRig#get}) a boss has no hitboxes,
 * only its box.
 *
 * <p>Not only bosses: an ordinary monster with a body worth aiming at has the same parts through {@link PartedMob}
 * (Ian, 2026-12-03: "it should also have monster parts", of the Splinter Matriarch's brood). Here "the boss" is
 * whichever mob owns the parts; each base hands over its hooks as {@link PartHooks}.
 */
public final class BossParts {
    /**
     * A zone of the body. {@code hitzone} multiplies hits while whole; {@code share} is its health as a share of the
     * boss's, the whole blow counting against it, and once it is all taken the zone breaks (0: it never breaks);
     * {@code broken} multiplies hits once it has broken (0: it is destroyed, its hitbox with it); {@code debris} what
     * flies off it as it cracks and breaks (null: the boss's own, {@link Spec#debris}).
     */
    public record Zone(String name, float hitzone, float share, float broken, @Nullable BlockState debris) {
        /**
         * A weak spot: it takes {@code hitzone} times every blow, and like every part it is destroyed once its cracks
         * are full (Ian, 2026-12-03: "When a piece is at full damage it should be destroyed"), here after
         * {@link #WEAK_SPAN} of the boss's health has landed on it, and its hitbox goes with it.
         */
        public static Zone weak(String name, float hitzone) {
            return new Zone(name, hitzone, WEAK_SPAN, 0, null);
        }

        public static Zone breaks(String name, float hitzone, float share, float broken) {
            return new Zone(name, hitzone, share, broken, null);
        }

        /** The same zone, chipping {@code debris} (a glass part glass, a molten one magma) instead of the boss's own. */
        public Zone chips(BlockState debris) {
            return new Zone(name, hitzone, share, broken, debris);
        }

        public boolean breakable() {
            return share > 0;
        }
    }

    /** The most zones a mob may have: each has four bits of its {@link PartHooks#partCracks}, two longs. */
    public static final int MAX_ZONES = 32;
    /** A zone's crack level once broken; whole is 0, and 14 is about to break. */
    public static final int BROKEN = 15;
    /** How much a weak spot must take (as a share of the boss's health) to crack right through and be destroyed. */
    public static final float WEAK_SPAN = 0.2F;

    /** A hitbox on {@code bone}: a hit lands on the first of its {@code zones} not yet broken, else on the last. */
    public record Hitbox(String bone, List<String> zones) {
        public static Hitbox of(String bone, String... zones) {
            return new Hitbox(bone, List.of(zones.length == 0 ? new String[]{bone} : zones));
        }
    }

    /**
     * A boss's own solve for bones its clips don't place (a foot planted by IK, the body lowered so the legs reach), as
     * its model draws them: where {@code bone}'s hitbox middle stands, in blocks from the boss's feet in its own frame
     * (x to its left, y up, z ahead), given where its clips pose it ({@code posed}, the same frame). Return
     * {@code posed} to keep the clips' place.
     */
    @FunctionalInterface
    public interface Solver {
        Vec3 at(Mob boss, String bone, Vec3 posed);
    }

    /**
     * A boss's parts: its model ({@code exile_frontier:slag_regent} for {@code geo/entity/slag_regent.geo.json}), the
     * scale its renderer draws it at, its hitboxes and zones, how it sounds and crumbles as zones crack and break, and
     * its own {@link Solver} for bones its clips don't place (null for none).
     */
    public record Spec(ResourceLocation model, float scale, List<Hitbox> hitboxes, List<Zone> zones,
            BlockState debris, SoundEvent crack, SoundEvent shatter, @Nullable Solver solver) {
        public Spec(ResourceLocation model, float scale, List<Hitbox> hitboxes, List<Zone> zones,
                BlockState debris, SoundEvent crack, SoundEvent shatter) {
            this(model, scale, hitboxes, zones, debris, crack, shatter, null);
        }

        public Spec {
            if (zones.size() > MAX_ZONES) throw new IllegalArgumentException("over " + MAX_ZONES + " zones");
            Set<String> names = new HashSet<>();
            for (Zone z : zones) names.add(z.name());
            for (Hitbox h : hitboxes) {
                if (!names.containsAll(h.zones())) throw new IllegalArgumentException("unknown zone in " + h);
            }
        }
    }

    /** The mob's blow on itself past its own rules: the parted base's {@code super.hurt}. */
    public interface Own {
        boolean hurt(DamageSource source, float amount);
    }

    private final Mob boss;
    private final PartHooks<?> host;
    private final PartBlows blows;
    private final Spec spec;
    private final Map<String, Zone> zones = new HashMap<>();
    /** Each zone's place in the crack bits, in the order the spec lists them. */
    private final Map<String, Integer> slot = new HashMap<>();
    private final Map<String, Float> taken = new HashMap<>();
    private final Set<String> broken = new HashSet<>();
    private final BossPartEntity<?>[] entities;
    private @Nullable AnimationPlayer player;
    /** Moves cut short, easing off the hitboxes. */
    private final CutBlend cuts = new CutBlend();
    /** A second pose player that answers {@link #boneAt} without disturbing the hitboxes' own. */
    private @Nullable AnimationPlayer probe;
    /** Each hitbox bone's box in the model (Bedrock pixels), as the players' centre markers were built from. */
    private Map<String, AABB> centres = Map.of();
    private boolean noRig;

    BossParts(Mob boss, PartHooks<?> host, Spec spec) {
        this.boss = boss;
        this.host = host;
        this.blows = new PartBlows(this, boss);
        this.spec = spec;
        for (Zone z : spec.zones()) {
            zones.put(z.name(), z);
            slot.put(z.name(), slot.size());
        }
        entities = new BossPartEntity<?>[spec.hitboxes().size()];
    }

    public Spec spec() {
        return spec;
    }

    /**
     * A zone's crack level, as last synced: 0 whole, rising with every fifteenth of its share taken, 14 about to
     * break, {@link #BROKEN} broken.
     */
    public int level(String zone) {
        Integer at = slot.get(zone);
        if (at == null) return 0;
        long bits = boss.getEntityData().get(host.partCracks().get(at / 16));
        return (int) (bits >>> (at % 16 * 4)) & 15;
    }

    /** How far a zone has cracked, 0 whole to 1 about to break (1 once broken), for its drawn cracks. */
    public float crack(String zone) {
        return Math.min(1.0F, level(zone) / 14.0F);
    }

    /** A zone's wear, as last synced: 0 whole, 1 cracked (a third taken), 2 shattering (two thirds), 3 broken. */
    public int wear(String zone) {
        return wearOf(level(zone));
    }

    private static int wearOf(int level) {
        return level == BROKEN ? 3 : level >= 10 ? 2 : level >= 5 ? 1 : 0;
    }

    public boolean broken(String zone) {
        return wear(zone) == 3;
    }

    /**
     * Server: plays a clip of the model on the hitboxes, from its start (a no-op for clips the model hasn't got). A
     * move cuts the move before it smoothly, as the clients draw it ({@link CutBlend}).
     */
    public void play(String clip) {
        if (player != null) cuts.start(player, clip, false);
    }

    /**
     * Server: plays a clip on a track of its own under the moves, from its start (the Matriarch's hang, on her client
     * "orient" controller): no move cuts it, and it cuts none.
     */
    public void hold(String clip) {
        if (player != null) cuts.start(player, clip, true);
    }

    /** Server: stops a clip early (a looping one, or a move cut short), easing it off the hitboxes. */
    public void stop(String clip) {
        if (player != null) cuts.cut(player, clip);
    }

    /**
     * Server: breaks a zone outright with no blow behind it (a shed crust, a scripted break): with its sound, debris
     * and {@link PartedBoss#onPartBroken}, or {@code quiet}ly (a boss loading in a state that has it broken).
     */
    public void shatter(String zone, boolean quiet) {
        Zone z = zones.get(zone);
        if (z == null || !z.breakable() || broken.contains(zone)) return;
        if (quiet) {
            broken.add(zone);
            syncWear();
        } else {
            breakZone(z, null);
        }
    }

    /**
     * Server: makes a zone whole again, its cracks gone (a boss that regrows a limb, reforms or sheds a crust anew). Its
     * hitbox comes back on the next tick; its drawn bone shows again with the synced wear.
     */
    public void mend(String zone) {
        if (!zones.containsKey(zone)) return;
        boolean was = broken.remove(zone);
        if (taken.remove(zone) != null || was) syncWear();
    }

    /** The zone a hit on hitbox {@code i} lands on now. */
    private Zone zoneOf(int i) {
        Hitbox box = spec.hitboxes().get(i);
        for (String name : box.zones()) {
            if (!broken.contains(name)) return zones.get(name);
        }
        return zones.get(box.zones().getLast());
    }

    /** Which of the boss's hitboxes {@code part} is, or -1 (a stale one, or another boss's). */
    private int indexOf(BossPartEntity<?> part) {
        for (int i = 0; i < entities.length; i++) {
            if (entities[i] == part) return i;
        }
        return -1;
    }

    /** Where a blow on a hitbox lands: the zone it meets, that zone's hitzone now, and the hitbox's middle. */
    record Landing(Zone zone, float hitzone, Vec3 at) {}

    /** Server: where a blow by {@code source} on {@code part} lands, or null (no striker, the boss's own, a stale box). */
    @Nullable Landing land(BossPartEntity<?> part, DamageSource source) {
        Entity by = source.getEntity();
        int index = indexOf(part);
        if (by == null || by == boss || index < 0 || boss.level().isClientSide) return null;
        Zone zone = zoneOf(index);
        return new Landing(zone, broken.contains(zone.name()) ? zone.broken() : zone.hitzone(), part.getBoundingBox().getCenter());
    }

    /** Server: a hit on one of the boss's hitboxes. */
    boolean hurt(BossPartEntity<?> part, DamageSource source, float amount) {
        Landing landing = land(part, source);
        if (landing == null || !blows.hurtFromPart(source, amount * landing.hitzone(), landing.hitzone(), landing.at())) return false;
        wear(landing, amount, source);
        return true;
    }

    /**
     * Server: a blow on a part away from the body ({@link PartedBoss#partAway}: a bell out on the wing). It lands as a
     * blow on its hitbox would, through the boss's own rules, cracking that zone by its own hits.
     */
    public boolean hurtAway(String zone, DamageSource source, float amount) {
        Zone z = zones.get(zone);
        Entity by = source.getEntity();
        if (z == null || by == null || by == boss || boss.level().isClientSide || broken.contains(zone)) return false;
        Landing landing = new Landing(z, z.hitzone(), centreOf(z));
        if (!blows.hurtFromPart(source, amount * landing.hitzone(), landing.hitzone(), landing.at())) return false;
        wear(landing, amount, source);
        return true;
    }

    /**
     * Every blow on the mob, once its own rules have had it: the parted base's {@code hurt} ends here with its
     * {@code super.hurt} as {@code own} ({@link PartBlows#struck}).
     */
    public boolean struck(DamageSource source, float amount, Own own) {
        return blows.struck(source, amount, own);
    }

    /**
     * Server, after a blow has landed: the zone takes the whole blow and cracks by it, each part by its own hits, and
     * breaks once it has taken its share: a piece at full damage is destroyed.
     */
    void wear(Landing landing, float amount, DamageSource source) {
        Zone zone = landing.zone();
        if (broken.contains(zone.name())) return;
        amount *= Disjoint.on(source); // a Disjoint tool (Drawsteel, #3078) strikes the part harder; the body took no more
        int before = levelOf(zone);
        taken.merge(zone.name(), amount, Float::sum);
        if (zone.breakable() && taken.get(zone.name()) >= zone.share() * boss.getMaxHealth()) {
            breakZone(zone, source);
        } else if (levelOf(zone) > before) {
            crack(landing.at(), zone, before, levelOf(zone));
        }
        syncWear();
    }

    /**
     * Server: where a blow that met the boss's own box lands, when its line runs through one of the hitboxes: the
     * striker's aim for a blow in hand, a projectile's flight. A body box can hold a part inside it (the Regent's star
     * coal, the Orrery's storm glass), which no crosshair or arrow would otherwise reach. Null when the line meets none.
     */
    @Nullable Landing onLine(DamageSource source) {
        Vec3[] line = line(source);
        if (line == null) return null;
        BossPartEntity<?> nearest = null;
        double best = Double.MAX_VALUE;
        for (BossPartEntity<?> e : entities) {
            if (e == null || e.isRemoved()) continue;
            Optional<Vec3> at = e.getBoundingBox().clip(line[0], line[1]);
            if (at.isPresent() && at.get().distanceToSqr(line[0]) < best) {
                best = at.get().distanceToSqr(line[0]);
                nearest = e;
            }
        }
        return nearest == null ? null : land(nearest, source);
    }

    /** A blow's line, from and to, or null when it has none (a blast, a fall, the weather). */
    private static Vec3[] line(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct instanceof Projectile p) {
            Vec3 v = p.getDeltaMovement();
            if (v.lengthSqr() < 1.0E-6) return null;
            Vec3 dir = v.normalize();
            return new Vec3[]{p.position().subtract(dir.scale(2)), p.position().add(dir.scale(Math.max(4, v.length() * 2)))};
        }
        if (direct instanceof LivingEntity striker) {
            double reach = striker instanceof Player player ? player.entityInteractionRange() + 1 : 6;
            Vec3 eye = striker.getEyePosition();
            return new Vec3[]{eye, eye.add(striker.getViewVector(1F).scale(reach))};
        }
        return null;
    }

    /** Server: a zone's crack level (see {@link #level}): fifteenths of its share taken, {@link #BROKEN} once broken. */
    private int levelOf(Zone zone) {
        if (broken.contains(zone.name())) return BROKEN;
        if (!zone.breakable()) return 0;
        return Math.min(14, (int) (taken.getOrDefault(zone.name(), 0F) / (zone.share() * boss.getMaxHealth()) * 15));
    }

    private void syncWear() {
        long[] bits = new long[host.partCracks().size()];
        for (Map.Entry<String, Integer> e : slot.entrySet()) {
            int at = e.getValue();
            bits[at / 16] |= (long) levelOf(zones.get(e.getKey())) << (at % 16 * 4);
        }
        for (int i = 0; i < bits.length; i++) {
            EntityDataAccessor<Long> cracks = host.partCracks().get(i);
            if (boss.getEntityData().get(cracks) != bits[i]) boss.getEntityData().set(cracks, bits[i]);
        }
    }

    private BlockState debrisOf(Zone zone) {
        return zone.debris() != null ? zone.debris() : spec.debris();
    }

    private void breakZone(Zone zone, @Nullable DamageSource source) {
        broken.add(zone.name());
        syncWear();
        Vec3 at = centreOf(zone);
        if (boss.level() instanceof ServerLevel level) {
            level.playSound(null, at.x, at.y, at.z, spec.shatter(), SoundSource.HOSTILE, 2.5F, 0.6F);
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisOf(zone)), at.x, at.y, at.z, 60, 0.5, 0.5, 0.5, 0.25);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y, at.z, 12, 0.4, 0.4, 0.4, 0.04);
        }
        for (int i = 0; i < entities.length; i++) {
            if (entities[i] != null && gone(i)) entities[i].discard();
        }
        host.onPartBroken(zone.name(), at, source);
    }

    /**
     * A zone's cracks deepen where a blow landed: chips of it fly ({@link Zone#debris}) with a tick of the boss's crack
     * sound, higher the nearer it is to breaking; at a third and at two thirds taken the crack is loud and wide (and a
     * parted model shows its {@code _crack1} or {@code _crack2} bones there).
     */
    private void crack(Vec3 at, Zone zone, int before, int after) {
        if (!(boss.level() instanceof ServerLevel level)) return;
        boolean wider = wearOf(after) > wearOf(before);
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, debrisOf(zone)), at.x, at.y, at.z,
                wider ? 20 : 3 + 2 * (after - before), 0.3, 0.3, 0.3, 0.15);
        level.playSound(null, at.x, at.y, at.z, spec.crack(), SoundSource.HOSTILE, wider ? 1.5F : 0.45F,
                wider ? 0.55F : 0.8F + after * 0.05F);
    }

    /** Where a zone is now: where its part is away, else the middle of the first hitbox that carries it, else the boss's chest. */
    private Vec3 centreOf(Zone zone) {
        for (int i = 0; i < entities.length; i++) {
            if (!spec.hitboxes().get(i).zones().contains(zone.name())) continue;
            Vec3 away = host.partAway(spec.hitboxes().get(i).bone());
            if (away != null) return away;
            if (entities[i] != null) return entities[i].getBoundingBox().getCenter();
        }
        return boss.position().add(0, boss.getBbHeight() * 0.6, 0);
    }

    /** A hitbox whose every zone is broken and whose last breaks with nothing left (hitzone 0) is gone. */
    private boolean gone(int i) {
        List<String> names = spec.hitboxes().get(i).zones();
        return broken.containsAll(names) && zones.get(names.getLast()).broken() <= 0;
    }

    /** Server, every tick after the boss moves: poses the bones and puts each hitbox on its bone. */
    void tick() {
        tick(false);
    }

    /**
     * As {@link #tick()}; {@code held} through a boss's hit-stop ({@link PartedBoss#stopped}): its clips don't advance
     * and its bones keep their pose, as the clients hold its drawn clip, so the hitboxes stay on the bones drawn (#2162).
     */
    void tick(boolean held) {
        if (player == null) {
            if (noRig) return;
            BedrockRig rig = BedrockRig.get(spec.model());
            if (rig == null) {
                noRig = true;
                return;
            }
            build(rig);
        }
        // The walk while it moves, if the model has one; else the idle (a flying boss with no walk idles on the wing).
        boolean walking = player.getAnimation("walk") != null
                && Mth.lengthSquared(boss.getX() - boss.xo, boss.getZ() - boss.zo) > 1.0E-4;
        if (!held) {
            player.tick();
            cuts.tick(player);
            StancePose.pose(this, boss, player, cuts, walking);
        }
        float yaw = boss.yBodyRot * Mth.DEG_TO_RAD;
        for (int i = 0; i < entities.length; i++) {
            if (gone(i) || host.partAway(spec.hitboxes().get(i).bone()) != null) {
                // A zone broken quietly takes its hitbox too, and a part away from the body has none on it till it's back.
                if (entities[i] != null) entities[i].discard();
                entities[i] = null;
                continue;
            }
            BossPartEntity<?> part = entities[i];
            if (part == null || part.isRemoved()) {
                part = entities[i] = make(i);
                place(part, yaw);
                boss.level().addFreshEntity(part);
            } else {
                place(part, yaw);
            }
        }
    }

    private final Map<String, float[]> sizes = new HashMap<>();

    private void build(BedrockRig rig) {
        Set<String> bones = new HashSet<>();
        for (Hitbox h : spec.hitboxes()) bones.add(h.bone());
        centres = new HashMap<>();
        for (String bone : bones) {
            AABB box = rig.has(bone) ? rig.bounds(bone, without(bones, bone)) : null;
            if (box == null) continue;
            centres.put(bone, box);
            float s = spec.scale() / 16F;
            sizes.put(bone, new float[]{Math.max(0.4F, (float) Math.max(box.getXsize(), box.getZsize()) * s),
                    Math.max(0.4F, (float) box.getYsize() * s)});
        }
        player = rig.player(centres);
    }

    private static Set<String> without(Set<String> all, String one) {
        Set<String> out = new HashSet<>(all);
        out.remove(one);
        return out;
    }

    private BossPartEntity<?> make(int i) {
        String bone = spec.hitboxes().get(i).bone();
        float[] size = sizes.getOrDefault(bone, new float[]{0.4F, 0.4F});
        return host.hitbox(bone, size[0], size[1]);
    }

    private void place(BossPartEntity<?> part, float yaw) {
        if (!sizes.containsKey(part.bone())) {
            part.setPos(boss.getX(), boss.getY(), boss.getZ());
            return;
        }
        Vec3 local = fallen(player.getAbsolutePartPosition(part.bone() + BedrockRig.CENTRE)).scale(spec.scale());
        Vec3 own = new Vec3(-local.x, local.y, -local.z); // its own frame: x to its left, y up, z ahead
        if (spec.solver() != null) own = spec.solver().at(boss, part.bone(), own);
        Vec3 off = BodyTurn.apply(boss, own.yRot(-yaw), 1.0F); // on a wall: turned
        part.setPos(boss.getX() + off.x, boss.getY() + off.y - part.getBbHeight() / 2, boss.getZ() + off.z);
        part.setYRot(boss.getYRot());
    }

    /**
     * Where the middle of {@code bone}'s hitbox stands {@code tick} ticks into {@code clip}, posed by that clip alone,
     * with the boss where it is and facing as it faces now: a blow aimed by its clip's impact frame lands where the
     * model draws it, wherever the choreography swings it. Null until the hitboxes are built (the boss's first tick),
     * or when the clip or a hitbox on that bone is missing.
     */
    public @Nullable Vec3 boneAt(String clip, float tick, String bone) {
        if (player == null || !sizes.containsKey(bone)) return null;
        if (probe == null) {
            BedrockRig rig = BedrockRig.get(spec.model());
            if (rig == null) return null;
            probe = rig.player(centres);
        }
        if (probe.getAnimation(clip) == null) return null;
        probe.playAnimation(clip, 0.0F, true); // held: its tick stays where it is set
        probe.setAnimationTick(clip, tick);
        probe.tick(); // clears the last pose
        Vec3 local = fallen(probe.getAbsolutePartPosition(bone + BedrockRig.CENTRE)).scale(spec.scale());
        probe.stopAnimation(clip);
        Vec3 off = BodyTurn.apply(boss, new Vec3(-local.x, local.y, -local.z).yRot(-boss.yBodyRot * Mth.DEG_TO_RAD), 1.0F); // as place()
        return boss.position().add(off);
    }

    /**
     * A bone's place in the model (blocks, unscaled) as its fallen body lies ({@link Gait}), as its lost legs hang it
     * ({@link Sag}), or as it is while it stands whole.
     */
    private Vec3 fallen(Vec3 local) {
        if (!(boss instanceof Parted p)) return local;
        Gait gait = p.gait();
        if (gait != null) return gait.turn(local, 1.0F);
        Sag.Pose hang = Sag.target(p);
        return hang.none() ? local : hang.apply(local);
    }

    /**
     * Where the middle of {@code bone}'s hitbox stands now in the looping idle, as {@link #tick} poses it on the world
     * clock: where a part that leaves the body sets off from and comes home to. Null before the boss's first tick.
     */
    public @Nullable Vec3 restAt(String bone) {
        AnimationDefinition idle = player == null ? null : player.getAnimation("idle");
        if (idle == null) return null;
        double length = Math.max(1.0, idle.lengthInSeconds() * 20.0);
        return boneAt("idle", (float) (boss.level().getGameTime() % length), bone);
    }

    /** Every hitbox the boss has standing, for tests and tools. */
    public List<BossPartEntity<?>> hitboxes() {
        List<BossPartEntity<?>> out = new ArrayList<>();
        for (BossPartEntity<?> e : entities) {
            if (e != null && !e.isRemoved()) out.add(e);
        }
        return out;
    }

    void save(CompoundTag tag) {
        CompoundTag parts = new CompoundTag();
        for (Zone z : spec.zones()) {
            CompoundTag one = new CompoundTag();
            one.putFloat("Taken", taken.getOrDefault(z.name(), 0F));
            one.putBoolean("Broken", broken.contains(z.name()));
            parts.put(z.name(), one);
        }
        tag.put("Parts", parts);
    }

    void load(CompoundTag tag) {
        CompoundTag parts = tag.getCompound("Parts");
        for (String name : parts.getAllKeys()) {
            if (!slot.containsKey(name)) continue;
            taken.put(name, parts.getCompound(name).getFloat("Taken"));
            if (parts.getCompound(name).getBoolean("Broken")) broken.add(name);
        }
        syncWear();
    }
}
