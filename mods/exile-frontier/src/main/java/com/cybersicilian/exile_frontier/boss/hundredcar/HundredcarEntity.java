package com.cybersicilian.exile_frontier.boss.hundredcar;

import com.cybersicilian.exile.rules.boss.TrainPath;
import com.cybersicilian.exile.rules.boss.TrainRules;
import com.cybersicilian.exile.rules.boss.TrainSet;
import com.cybersicilian.exile.rules.boss.TrainSet.Doing;
import com.cybersicilian.exile.rules.boss.TrainSet.Event;
import com.cybersicilian.exile.rules.boss.TrainSet.Piece;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.BossLoot;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarDrive.Mode;
import com.cybersicilian.exile_frontier.boss.hundredcar.HundredcarRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.Disjoint;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Hundredcar, Endless Burrower (docs/bosses/30-hundredcar.md, #3078): a train of a hundred cars that swims the
 * ground. Its verb is <b>cut it short</b>: a coupling can be broken only while it is bent open, a cut length under
 * twelve cars stalls and burns out (taking its cars' share of the one bar with it), and a longer one turns its lead
 * car's cutter out and becomes a second train. So the group cuts near the tail, where the amber lamps burn.
 *
 * <p>This entity is the head, and it owns the whole train ({@link TrainSet}): every car is a position on its piece's
 * path, not an entity. Each running piece has a head that steers ({@link HundredcarDrive}); the entity rides the
 * first of them. Cars within {@link #NEAR} blocks of a player and out of the ground get a box to strike
 * ({@link HundredcarCarEntity}); the clients are told each piece's head a tick and run the same paths
 * ({@link HundredcarView}). It swims through whatever it meets without changing it, and breaks only what is not the
 * ground ({@code #exile_frontier:hundredcar_swims}, leaves, logs and plants aside).
 *
 * <p>Phase one, the Survey: Breach, Run the Line and its Hairpin, Lens Fire, Spoil Cast. At half the bar the Coil
 * (the longest train rings the group and draws tight; any cut breaks it). Phase two, the Bore: a quarter faster,
 * Double Breach, sweeping lenses, Undercut. Dissonant's third phase at a quarter: stalled pieces crawl for a tail
 * and couple back on. Hollow runs its tail deep after two burnouts in a phase, and walls the leash.
 *
 * <p>Not compiled, never booted (#3078). Its numbers are flat until a playtest.
 */
public class HundredcarEntity extends PartedBoss implements GeoEntity, BossLoot.Fight {
    public static final String FLAG = "boss/hundredcar";
    /** What it swims through without changing: the ground. Anything else it touches breaks and drops. */
    public static final TagKey<Block> SWIMS = TagKey.create(Registries.BLOCK, ExileFrontier.id("hundredcar_swims"));

    /** The leash round the charge, ticks it waits with nobody in it, and how near a player a car needs a box. */
    static final double LEASH = 96.0, NEAR = 32.0;
    static final int LEAVE_TICKS = 300;
    /** Blocks over natural ground, and ticks there, that draw a Breach; how high a Breach reaches. */
    static final double HIGH = 10.0;
    static final int HIGH_TICKS = 40;
    /** Ticks between attacks (the plan's table), and between any two tells. */
    static final int BREACH_EVERY = 160, RUN_EVERY = 220, LENS_EVERY = 120, SPOIL_EVERY = 140, UNDERCUT_EVERY = 200,
            TELL_GAP = 20;
    static final int RUN_TELL = 30, HAIRPIN_TELL = 20, LENS_TELL = 30, LENS_FIRE = 20, SPOIL_TELL = 20, UNDERCUT_TICKS = 40,
            SLAM_TELL = 24, COIL_HOLD = 100, COIL_LENS_EVERY = 60;
    /** Blocks a tick: swimming, on a run; a breach's and the rise's pull down. */
    static final double CRUISE = 0.55, RUN = 1.1, CRAWL = 0.15, FALL = 0.06, RISE_FALL = 0.03, RISE_SPEED = 0.8;
    static final double DEPTH = 5.0, BREACH_DEPTH = 6.0, RUN_LONG = 40.0, HAIRPIN_R = 3.0, UNDERCUT_R = 6.0, LENS_REACH = 24.0;
    static final float SPENT_FLOOR = 0.0F;

    /** Its blows, each its own damage type ({@code exile_frontier:hundredcar_<name>}), weighed against the Breach. */
    enum Blow {
        BREACH(0.22), RUN(0.18), HAIRPIN(0.14), LENS(0.12), SPOIL(0.10), SLAM(0.16), UNDERCUT(0.16), GRIND(0.08);

        final float weight;
        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("hundredcar_" + name().toLowerCase(Locale.ROOT)));

        Blow(double share) {
            this.weight = (float) (share / 0.22);
        }
    }

    /** One lens charging or firing: its car, the way it aims, how long it has run and whom it has struck. */
    private static final class Beam {
        final Piece piece;
        final int car;
        final Vec3 aim;
        int ticks;
        final Set<UUID> struck = new HashSet<>();

        Beam(Piece piece, int car, Vec3 aim) {
            this.piece = piece;
            this.car = car;
            this.aim = aim;
        }
    }

    /** One hopper's cast: the car that tips, where its rubble falls, how long its shadow has shown. */
    private static final class Cast {
        final Piece piece;
        final int car;
        final Vec3 at;
        int ticks;

        Cast(Piece piece, int car, Vec3 at) {
            this.piece = piece;
            this.car = car;
            this.at = at;
        }
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private @Nullable TrainSet set;
    /** A save's pieces, read before there is a level to lay them in; {@link #relay} lays them and clears this (#3459). */
    private @Nullable ListTag savedPieces;
    private final Map<Piece, Integer> ids = new IdentityHashMap<>();
    private final Map<Piece, HundredcarDrive> drives = new IdentityHashMap<>();
    private final Set<Piece> relaid = new HashSet<>();
    private final Map<Long, HundredcarCarEntity> boxes = new HashMap<>();
    private final List<Beam> beams = new ArrayList<>();
    private final List<Cast> casts = new ArrayList<>();
    private final Map<UUID, Integer> high = new HashMap<>();
    private @Nullable Piece lead;
    private @Nullable Vec3 charge;
    private @Nullable UUID drawn;
    private int nextId, away, quiet = TELL_GAP, coilHeld;
    private int breachIn = BREACH_EVERY / 2, runIn = RUN_EVERY / 2, lensIn = LENS_EVERY, spoilIn = SPOIL_EVERY, undercutIn = UNDERCUT_EVERY;
    private boolean coiled, reboxed;

    public HundredcarEntity(EntityType<? extends HundredcarEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.RED, BossEvent.BossBarOverlay.NOTCHED_10, LEASH);
        noPhysics = true;
        setNoGravity(true);
    }

    /** Act 7's side boss, fought at level 52; flat numbers until a playtest. Its attack damage is the Breach's (22%). */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 12000.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 6.0)
                .add(Attributes.FOLLOW_RANGE, 96.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 11.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return HundredcarRig.PARTS;
    }

    // ---- the call ----

    /**
     * A Sounding Charge was struck at {@code at}: the train lies under the ground 40 blocks off, thumps answer the
     * charge, and the head breaches, arcs over the charge and dives. Null where it cannot be made.
     */
    public static @Nullable HundredcarEntity call(ServerLevel level, BlockPos at) {
        HundredcarEntity head = HundredcarRegistry.HUNDREDCAR.get().create(level);
        if (head == null) return null;
        Vec3 c = Vec3.atBottomCenterOf(at);
        double a = level.getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 off = new Vec3(Math.cos(a), 0.0, Math.sin(a));
        Vec3 start = c.add(off.scale(40.0));
        start = new Vec3(start.x, head.surface(level, start.x, start.z, c.y) - 8.0, start.z);
        head.charge = c;
        head.moveTo(start.x, start.y, start.z, 0.0F, 0.0F);
        head.begin(level, start, off.scale(-1.0), TrainRules.WHOLE, Mode.THUMP);
        head.setPersistenceRequired();
        level.addFreshEntity(head);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.hundredcar.summoned"), false);
        return head;
    }

    /** Lays a whole train of {@code cars} straight behind {@code start}, its head running {@code way}. */
    private void begin(ServerLevel level, Vec3 start, Vec3 way, int cars, Mode mode) {
        TrainPath path = new TrainPath(cars);
        path.lay(point(start), way.x, 0.0, way.z);
        set = new TrainSet(path, false, Resonance.hollow(level.getServer()));
        ids.clear();
        drives.clear();
        boxes.values().forEach(Entity::discard);
        boxes.clear();
        Piece whole = set.pieces().get(0);
        ids.put(whole, nextId++);
        HundredcarDrive drive = new HundredcarDrive(whole, start, way);
        drive.way = new Vec3(way.x, 0.0, way.z).normalize();
        drive.go(mode);
        drives.put(whole, drive);
        lead = whole;
        relaid.add(whole);
    }

    private static TrainPath.Point point(Vec3 v) {
        return new TrainPath.Point(v.x, v.y, v.z);
    }

    private static Vec3 vec(TrainPath.Point p) {
        return new Vec3(p.x(), p.y(), p.z());
    }

    // ---- what the fight asks ----

    @Nullable TrainSet train() {
        return set;
    }

    Vec3 charge() {
        return charge != null ? charge : position();
    }

    /** Players in the fight: within the leash of the charge. */
    List<Player> players() {
        Vec3 c = charge();
        return level().getEntitiesOfClass(Player.class, new AABB(c, c).inflate(LEASH, 256.0, LEASH),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative() && flat(p.position(), c) <= LEASH);
    }

    @Override
    public int fighters() {
        return Math.max(1, players().size());
    }

    private static double flat(Vec3 a, Vec3 b) {
        double dx = a.x - b.x, dz = a.z - b.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    /** The ground's top at (x, z), or {@code or} where the chunk is not loaded. */
    private double surface(ServerLevel level, double x, double z, double or) {
        int bx = Mth.floor(x), bz = Mth.floor(z);
        if (!level.hasChunk(bx >> 4, bz >> 4)) return or;
        return level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, bx, bz);
    }

    private @Nullable Piece pieceOf(int id) {
        for (Map.Entry<Piece, Integer> e : ids.entrySet()) if (e.getValue() == id) return e.getKey();
        return null;
    }

    private boolean rising() {
        HundredcarDrive d = lead != null ? drives.get(lead) : null;
        return d != null && (d.mode == Mode.THUMP || d.mode == Mode.RISE);
    }

    private boolean coiling(Piece piece) {
        HundredcarDrive d = drives.get(piece);
        return d != null && d.mode == Mode.COIL;
    }

    private boolean surfaced(Piece piece) {
        HundredcarDrive d = drives.get(piece);
        return d != null && d.surfaced();
    }

    /** Where car {@code n} of {@code piece} is: on its path, Hollow's deep tail under it. */
    Vec3 carAt(Piece piece, int n) {
        TrainPath.Point p = piece.path().car(n);
        double under = set != null ? set.under(piece, n, surfaced(piece)) : 0.0;
        return new Vec3(p.x(), p.y() - under, p.z());
    }

    /** Whether a car at {@code at} is inside the ground: no box, no lens, no hopper. */
    private boolean buried(ServerLevel level, Vec3 at) {
        BlockPos top = BlockPos.containing(at.x, at.y + 0.9, at.z);
        return level.getBlockState(top).isSolidRender(level, top);
    }

    // ---- blows on it ----

    /** A blow lands unless the summon holds it, or it comes from outside the leash. */
    private boolean takesBlows(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) return true;
        if (rising()) return false;
        Entity from = source.getEntity();
        return from == null || flat(from.position(), charge()) <= LEASH;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || source.is(DamageTypes.IN_WALL) || source.is(DamageTypes.DROWN)
                || source.is(DamageTypes.CRAMMING) || source.is(DamageTypeTags.IS_FALL);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || !takesBlows(source)) return false;
        return super.hurt(source, amount);
    }

    /** A petal struck off: the crown shudders, and every Breach after it tells two ticks longer. */
    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.broadcastEntityEvent(this, Act.STAGGER.event);
        HundredcarRig.sound(level, at, HundredcarRig.S_SHRIEK, 3.0F, 1.4F);
    }

    /** Its crown drops as it was at the kill: the petals struck off stay off (#3459). */
    @Override
    public @Nullable ItemEntity spawnAtLocation(ItemStack stack, float offsetY) {
        if (stack.is(HundredcarRegistry.HUNDREDCAR_CROWN.get())) {
            boolean[] whole = new boolean[HundredcarRig.PETALS];
            for (int i = 0; i < whole.length; i++) whole[i] = !parts().broken(HundredcarRig.petal(i));
            HundredcarCrownBlock.stamp(stack, whole);
        }
        return super.spawnAtLocation(stack, offsetY);
    }

    int brokenPetals() {
        int n = 0;
        for (int i = 0; i < HundredcarRig.PETALS; i++) if (parts().broken(HundredcarRig.petal(i))) n++;
        return n;
    }

    /**
     * A blow on a car's box. Plating takes a quarter. A coupling's pins take the blow only while it stands open (bent
     * past its angle, or anywhere in the Coil): shut, it clangs. Whatever dealt the blow counts; it never asks who.
     */
    boolean hurtCar(HundredcarCarEntity box, DamageSource source, float amount) {
        if (!(level() instanceof ServerLevel level) || set == null || !isAlive() || !takesBlows(source)) return false;
        Piece piece = pieceOf(box.piece());
        if (piece == null || box.index() >= piece.cars()) return false;
        Vec3 at = box.position().add(0.0, 1.0, 0.0);
        double share = amount / getMaxHealth();
        if (piece.doing() == Doing.CRAWLS) { // Dissonant: finish the burnout before it couples back on
            events(level, set.hitCrawler(piece, share));
            sparks(level, at, 4);
            return true;
        }
        if (!box.coupling()) {
            sparks(level, at, 2);
            takeBar(amount * HundredcarRig.PLATING_HIT, source);
            return true;
        }
        boolean coil = coiling(piece);
        if (!exposed(piece, box.index(), coil)) {
            HundredcarRig.sound(level, at, HundredcarRig.S_CLANG, 1.0F, 1.5F);
            level.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 3, 0.2, 0.2, 0.2, 0.05); // no damage
            return false;
        }
        sparks(level, at, 8);
        // Tail length controls the high/low note. Wear only changes its rattle within that band.
        float note = set.amber(piece, box.index()) ? 1.75F : 0.75F;
        HundredcarRig.sound(level, at, HundredcarRig.S_CLATTER, 0.8F, note + piece.wear(box.index()) * 0.1F);
        // the pins are a breakable part: a Disjoint tool (Drawsteel) strikes them half again as hard
        events(level, set.hitPins(piece, box.index(), share * Disjoint.on(source), TrainRules.PIN_SHARE, coil));
        return true;
    }

    private void sparks(ServerLevel level, Vec3 at, int n) {
        level.sendParticles(HundredcarRig.fx(HundredcarRig.P_SPARK), at.x, at.y, at.z, n, 0.3, 0.3, 0.3, 0.1);
    }

    /** {@code amount} off the one bar (plating chipped, cars burned out); it falls when the bar is spent. */
    private void takeBar(float amount, @Nullable DamageSource source) {
        if (!isAlive() || amount <= 0.0F) return;
        if (source != null && source.getEntity() instanceof Player p) setLastHurtByPlayer(p);
        float left = Math.max(SPENT_FLOOR, getHealth() - amount);
        setHealth(left);
        if (left <= 0.0F) {
            DamageSource last = source != null ? source : getLastDamageSource();
            die(last != null ? last : damageSources().generic());
        }
    }

    // ---- what the train does ----

    /** What a tick or a blow did to the pieces: played, and the pieces' heads kept in step. */
    private void events(ServerLevel level, List<Event> events) {
        if (set == null) return;
        for (Event e : events) {
            Piece piece = e.piece();
            TrainPath path = piece.path();
            Vec3 at = path.head() != null ? vec(path.at(path.length() + TrainPath.SPACING / 2.0)) : position();
            switch (e.kind()) {
                case CUT -> { // a drawbar parts: the train lurches, and whoever it held is dropped
                    HundredcarRig.sound(level, at, HundredcarRig.S_SHRIEK, 5.0F, 0.8F);
                    sparks(level, at, 30);
                    BossImpact.shake(level, at, 24.0, 0.5F, 12);
                    dropBlows();
                    if (piece == lead) level.broadcastEntityEvent(this, Act.STAGGER.event);
                    for (HundredcarDrive d : drives.values()) if (d.mode == Mode.COIL) endCoil(level, d, true);
                    relaid.addAll(set.pieces());
                    reboxed = false;
                }
                case STALLED -> {
                    drives.remove(piece);
                    ids.computeIfAbsent(piece, p -> nextId++);
                    HundredcarRig.sound(level, vec(path.head()), HundredcarRig.S_LID, 4.0F, 0.6F);
                }
                case TURNED_OUT -> {
                    ids.computeIfAbsent(piece, p -> nextId++);
                    HundredcarRig.sound(level, vec(path.head()), HundredcarRig.S_GRIND, 4.0F, 1.3F);
                }
                case BURNING -> HundredcarRig.sound(level, vec(path.head()), HundredcarRig.S_CRACK, 4.0F, 0.6F);
                case BURNED_OUT -> {
                    for (int n = 0; n < piece.cars(); n++) {
                        Vec3 car = vec(path.car(n));
                        level.sendParticles(HundredcarRig.fx(HundredcarRig.P_SPOIL), car.x, car.y, car.z, 6, 0.8, 0.8, 0.8, 0.1);
                        level.sendParticles(ParticleTypes.LARGE_SMOKE, car.x, car.y, car.z, 2, 0.5, 0.5, 0.5, 0.02);
                    }
                    forget(piece);
                }
                case RECOUPLED -> { // Dissonant: it reached a tail, and that train is whole again by its cars
                    Piece onto = nearestTail(vec(path.head()));
                    if (onto != null && set.join(onto, e.cars())) {
                        relaid.add(onto);
                        HundredcarRig.sound(level, vec(path.head()), HundredcarRig.S_CLATTER, 4.0F, 0.7F);
                    }
                    forget(piece);
                }
            }
        }
        if (!events.isEmpty()) reboxed = false;
    }

    private void forget(Piece piece) {
        ids.remove(piece);
        drives.remove(piece);
        relaid.remove(piece);
        beams.removeIf(b -> b.piece == piece);
        casts.removeIf(c -> c.piece == piece);
    }

    /** The running train whose tail is nearest {@code at}. */
    private @Nullable Piece nearestTail(Vec3 at) {
        if (set == null) return null;
        Piece best = null;
        double near = Double.MAX_VALUE;
        for (Piece p : set.pieces()) {
            if (!p.runs()) continue;
            double d = vec(p.path().car(p.cars() - 1)).distanceToSqr(at);
            if (d < near) {
                near = d;
                best = p;
            }
        }
        return best;
    }

    /** Every running piece has a head; a piece that has just turned out rears and slams its cut. */
    private void heads(ServerLevel level) {
        if (set == null) return;
        drives.keySet().removeIf(p -> !set.pieces().contains(p) || !p.runs());
        for (Piece p : set.pieces()) {
            ids.computeIfAbsent(p, q -> nextId++);
            if (!p.runs() || drives.containsKey(p)) continue;
            TrainPath.Point facing = p.path().facing(0);
            Vec3 at = vec(p.path().head());
            HundredcarDrive d = new HundredcarDrive(p, at, facing != null ? vec(facing) : new Vec3(0.0, 0.0, 1.0));
            d.mark = at;
            d.go(Mode.SLAM_TELL);
            drives.put(p, d);
            HundredcarRig.sound(level, at, HundredcarRig.S_GRIND, 4.0F, 0.8F);
        }
        if (lead == null || !drives.containsKey(lead)) { // the head piece is gone: it rides the longest that runs
            lead = set.longest();
            if (lead != null) level.broadcastEntityEvent(this, Act.REAR.event);
        }
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        if (set == null) relay(level);
        TrainSet train = set;
        if (train == null) return;
        List<Player> ps = players();
        away = ps.isEmpty() ? away + 1 : 0;
        if (away >= LEAVE_TICKS && !rising()) {
            leave(level);
            return;
        }
        events(level, train.tick(Math.max(1, ps.size())));
        double burned = train.drain();
        if (burned > 0.0) takeBar((float) (burned * getMaxHealth()), null);
        if (isAlive() && train.pieces().isEmpty()) takeBar(getHealth(), null); // nothing left to cut
        if (!isAlive()) return;
        heads(level);
        phases(level, ps);
        quiet++;
        for (HundredcarDrive d : new ArrayList<>(drives.values())) steer(level, d, ps);
        crawl();
        if (!rising()) {
            attacks(level, ps);
            lenses(level, ps);
            spoil(level, ps);
            heights(level, ps);
        }
        ride();
        boxes(level, ps);
        if (tickCount % 4 == 0) breakWhatIsNotGround(level);
        if (Resonance.hollow(level.getServer())) wall(level);
        sync(level, false);
    }

    /**
     * A saved Hundredcar comes back in its pieces (#3459): each as long as it was, doing what it was doing, laid
     * straight behind where its head was, the way that head ran. A running piece cruises; the head rides the one it
     * rode. The pins' blows and the bends of the path are not kept. False when the save holds no piece.
     */
    private boolean restore(ServerLevel level) {
        ListTag saved = savedPieces;
        savedPieces = null;
        if (saved == null || saved.isEmpty()) return false;
        TrainSet back = TrainSet.restored(phase() >= 3, Resonance.hollow(level.getServer()));
        ids.clear();
        drives.clear();
        boxes.values().forEach(Entity::discard);
        boxes.clear();
        lead = null;
        Doing[] doings = Doing.values();
        for (int i = 0; i < saved.size(); i++) {
            CompoundTag t = saved.getCompound(i);
            int cars = t.getInt("Cars");
            if (cars < 1) continue;
            Vec3 at = new Vec3(t.getDouble("X"), t.getDouble("Y"), t.getDouble("Z"));
            Vec3 way = new Vec3(t.getDouble("WayX"), 0.0, t.getDouble("WayZ"));
            if (way.lengthSqr() < 1.0E-6) way = new Vec3(1.0, 0.0, 0.0);
            way = way.normalize();
            TrainPath path = new TrainPath(cars);
            path.lay(point(at), way.x, 0.0, way.z);
            Piece piece = back.restore(path, doings[Mth.clamp(t.getInt("Doing"), 0, doings.length - 1)], t.getInt("Ticks"));
            ids.put(piece, nextId++);
            relaid.add(piece);
            if (!piece.runs()) continue;
            HundredcarDrive drive = new HundredcarDrive(piece, at, way);
            drive.way = way;
            drive.go(Mode.CRUISE);
            drives.put(piece, drive);
            if (t.getBoolean("Lead")) lead = piece;
        }
        if (back.pieces().isEmpty()) return false;
        set = back;
        if (lead == null) lead = back.longest();
        return true;
    }

    /** Else (an older save, or one with no piece) it comes back as one train under its charge, as long as what is left of its bar. */
    private void relay(ServerLevel level) {
        if (restore(level)) return;
        Vec3 c = charge();
        int cars = Mth.clamp(Mth.ceil(TrainRules.WHOLE * getHealth() / getMaxHealth()), TrainRules.MIN_DIG, TrainRules.WHOLE);
        Vec3 start = new Vec3(c.x, surface(level, c.x, c.z, c.y) - DEPTH, c.z);
        begin(level, start, new Vec3(1.0, 0.0, 0.0), cars, Mode.CRUISE);
    }

    private void phases(ServerLevel level, List<Player> ps) {
        if (set == null || rising()) return;
        if (phase() == 1 && TrainRules.coils(getHealth(), getMaxHealth(), coiled)) startCoil(level, ps);
        if (phase() == 2 && getHealth() <= getMaxHealth() * 0.25F && Resonance.dissonant(level.getServer())) {
            setPhase(3);
            set.recouples(true); // Dissonant's third phase: stalled pieces crawl for a tail
            set.phase();
        }
    }

    // ---- the heads ----

    private double pace() {
        return phase() >= 2 ? TrainRules.BORE_SPEED : 1.0;
    }

    private @Nullable Player quarry(HundredcarDrive d, List<Player> ps) {
        if (d.quarry != null) for (Player p : ps) if (p.getUUID().equals(d.quarry)) return p;
        if (ps.isEmpty()) return null;
        Player p = ps.get(getRandom().nextInt(ps.size()));
        d.quarry = p.getUUID();
        return p;
    }

    /** One tick of one head. */
    private void steer(ServerLevel level, HundredcarDrive d, List<Player> ps) {
        d.ticks++;
        switch (d.mode) {
            case THUMP -> {
                if (d.ticks % 20 == 1) {
                    HundredcarRig.sound(level, charge(), HundredcarRig.S_THUMP, 4.0F, 1.0F - d.ticks / 120.0F);
                    BossImpact.shake(level, charge(), 48.0, 0.3F + d.ticks / 200.0F, 10);
                }
                if (d.ticks >= HundredcarRig.THUMP_TICKS) {
                    d.lift = RISE_FALL * HundredcarRig.RISE_TICKS / 2.0;
                    d.go(Mode.RISE);
                    level.broadcastEntityEvent(this, Act.RISE.event);
                    HundredcarRig.sound(level, d.pos, HundredcarRig.S_RUMBLE, 6.0F, 0.7F);
                }
            }
            case RISE -> {
                d.to(d.pos.add(d.way.scale(RISE_SPEED)).add(0.0, d.lift, 0.0));
                d.lift -= RISE_FALL;
                crest(level, d.pos);
                if (d.ticks >= HundredcarRig.RISE_TICKS) d.go(Mode.CRUISE);
            }
            case CRUISE -> {
                Player q = quarry(d, ps);
                Vec3 round = q != null ? q.position() : charge();
                d.orbit += 0.03;
                double r = q != null ? 14.0 : 8.0;
                double gx = round.x + Math.cos(d.orbit) * r, gz = round.z + Math.sin(d.orbit) * r;
                double gy = Math.min(surface(level, gx, gz, round.y), round.y + 1.0) - DEPTH;
                d.toward(new Vec3(gx, gy, gz), CRUISE * pace(), 5.0);
                if (d.ticks % 4 == 0) crest(level, d.pos);
                if (d.ticks % 200 == 0) d.quarry = null; // it changes whom it circles
            }
            case BREACH_TELL -> {
                Vec3 under = d.mark.add(0.0, -BREACH_DEPTH, 0.0);
                if (d.pos.distanceToSqr(under) > 1.0) d.toward(under, Math.min(1.2, Math.sqrt(d.pos.distanceToSqr(under))), 30.0);
                ring(level, d.mark, 1.5, 12);
                if (d.ticks % 6 == 1) HundredcarRig.sound(level, d.mark, HundredcarRig.S_GRIND, 3.0F, 0.6F + d.ticks / 40.0F);
                if (d.ticks >= TrainRules.breachTell(d.piece == lead ? brokenPetals() : 0)) breach(level, d);
            }
            case BREACH -> {
                d.to(d.pos.add(d.way).add(0.0, d.lift, 0.0));
                d.lift -= FALL;
                for (LivingEntity v : victims(level, d.pos, 2.2)) {
                    if (d.struck.add(v.getUUID())) strike(v, Blow.BREACH, 0.6);
                }
                if (d.ticks % 2 == 0) crest(level, d.pos);
                if (d.lift < 0.0 && d.pos.y < d.mark.y - BREACH_DEPTH) afterBreach(level, d, ps);
            }
            case RUN_TELL -> {
                double top = surface(level, d.pos.x, d.pos.z, d.pos.y) + 0.5;
                d.toward(new Vec3(d.pos.x + d.way.x, top, d.pos.z + d.way.z), 0.3, 8.0);
                if (d.ticks % 3 == 0) furrow(level, d);
                if (d.ticks % 10 == 1) HundredcarRig.sound(level, d.pos, HundredcarRig.S_CLATTER, 3.0F, 0.8F + d.ticks / 60.0F);
                if (d.ticks >= RUN_TELL) {
                    d.mark = d.pos;
                    d.go(Mode.RUN);
                }
            }
            case RUN -> {
                Vec3 next = d.pos.add(d.way.scale(RUN * pace()));
                d.to(new Vec3(next.x, surface(level, next.x, next.z, d.pos.y - 0.5) + 0.5, next.z));
                for (LivingEntity v : victims(level, d.pos, 1.8)) {
                    if (d.struck.add(v.getUUID())) {
                        strike(v, Blow.RUN, 0.2);
                        v.knockback(1.2, -d.way.x, -d.way.z);
                    }
                }
                if (flat(d.pos, d.mark) >= RUN_LONG) d.go(d.piece == lead ? Mode.HAIRPIN_TELL : Mode.CRUISE); // only the first train hairpins
            }
            case HAIRPIN_TELL -> { // the head lifts and swings wide
                Vec3 side = new Vec3(-d.way.z, 0.0, d.way.x);
                d.to(d.pos.add(d.way.scale(0.4)).add(side.scale(-0.15)).add(0.0, 0.1, 0.0));
                if (d.ticks >= HAIRPIN_TELL) d.go(Mode.HAIRPIN);
            }
            case HAIRPIN -> { // back on itself, six wide, and down
                double turn = Math.toDegrees(0.6 / HAIRPIN_R);
                Vec3 side = new Vec3(-d.way.z, 0.0, d.way.x);
                Vec3 flatDir = new Vec3(d.dir.x, 0.0, d.dir.z);
                Vec3 want = d.ticks * turn < 180.0 ? HundredcarDrive.turned(flatDir.lengthSqr() < 1.0E-6 ? d.way : flatDir.normalize(), side, turn)
                        : d.way.scale(-1.0).add(0.0, -0.5, 0.0).normalize();
                d.dir = d.ticks * turn < 180.0 ? want : HundredcarDrive.turned(d.dir, want, 6.0);
                d.to(d.pos.add(d.dir.scale(0.6)));
                for (LivingEntity v : victims(level, d.pos, 2.0)) {
                    if (d.struck.add(v.getUUID())) strike(v, Blow.HAIRPIN, 0.3);
                }
                if (d.ticks * turn >= 180.0 && d.pos.y < surface(level, d.pos.x, d.pos.z, d.pos.y) - DEPTH + 1.0) d.go(Mode.CRUISE);
                else if (d.ticks > 120) d.go(Mode.CRUISE);
            }
            case UNDERCUT -> {
                double a = d.orbit + d.ticks * (Math.PI * 2.0 / UNDERCUT_TICKS);
                d.to(new Vec3(d.mark.x + Math.cos(a) * UNDERCUT_R, d.mark.y - 2.0, d.mark.z + Math.sin(a) * UNDERCUT_R));
                crest(level, d.pos);
                if (d.ticks % 8 == 1) HundredcarRig.sound(level, d.pos, HundredcarRig.S_GRIND, 3.0F, 0.9F);
                if (d.ticks >= UNDERCUT_TICKS) {
                    ring(level, d.mark, UNDERCUT_R, 60);
                    BossImpact.shake(level, d.mark, 16.0, 0.6F, 10);
                    for (LivingEntity v : victims(level, d.mark, UNDERCUT_R)) {
                        if (v.getY() > d.mark.y + 1.5) continue; // jumped on the beat it closed
                        strike(v, Blow.UNDERCUT, 0.95);
                    }
                    d.go(Mode.CRUISE);
                }
            }
            case COIL -> coil(level, d);
            case SLAM_TELL -> {
                ring(level, d.mark, 3.0, 10);
                if (d.ticks == 1 && d.piece == lead) level.broadcastEntityEvent(this, Act.REAR.event);
                if (d.ticks >= SLAM_TELL) {
                    if (d.piece == lead) level.broadcastEntityEvent(this, Act.SLAM.event);
                    BossImpact.shake(level, d.mark, 20.0, 0.6F, 10);
                    for (LivingEntity v : victims(level, d.mark, 3.0)) strike(v, Blow.SLAM, 0.4);
                    d.go(Mode.CRUISE);
                }
            }
            case LEAVE -> d.toward(d.pos.add(0.0, -40.0, 0.0), 1.0, 10.0);
        }
    }

    /** The head erupts through the ring: whoever stands in it is bitten and thrown, and the arc begins. */
    private void breach(ServerLevel level, HundredcarDrive d) {
        double high = 20.0 + getRandom().nextDouble() * 10.0 + BREACH_DEPTH;
        d.lift = Math.sqrt(2.0 * FALL * high);
        double air = 2.0 * d.lift / FALL;
        Vec3 flatDir = new Vec3(d.dir.x, 0.0, d.dir.z);
        double a = getRandom().nextDouble() * Math.PI * 2.0;
        Vec3 heading = flatDir.lengthSqr() > 0.05 ? flatDir.normalize() : new Vec3(Math.cos(a), 0.0, Math.sin(a));
        d.way = heading.scale(15.0 / air);
        d.go(Mode.BREACH);
        if (d.piece == lead) level.broadcastEntityEvent(this, Act.BITE.event);
        HundredcarRig.sound(level, d.mark, HundredcarRig.S_RUMBLE, 5.0F, 1.0F);
        BossImpact.shake(level, d.mark, 24.0, 0.7F, 14);
        level.sendParticles(HundredcarRig.fx(HundredcarRig.P_SPOIL), d.mark.x, d.mark.y + 0.5, d.mark.z, 40, 1.5, 0.5, 1.5, 0.3);
        for (LivingEntity v : victims(level, d.mark, 2.5)) {
            if (d.struck.add(v.getUUID())) strike(v, Blow.BREACH, 1.0);
        }
    }

    /** The dive after a breach: the Bore breaches again under a second player (alone, the same one, later). */
    private void afterBreach(ServerLevel level, HundredcarDrive d, List<Player> ps) {
        d.way = new Vec3(d.way.x, 0.0, d.way.z).normalize();
        if (d.again > 0 && !ps.isEmpty()) {
            d.again--;
            Player next = null;
            for (Player p : ps) if (!p.getUUID().equals(d.quarry)) next = p;
            if (next == null) next = ps.get(0);
            d.quarry = next.getUUID();
            d.mark = next.position();
            d.go(Mode.BREACH_TELL);
            // the second ring's tell starts after the plan's delay: 40 ticks on, 60 alone
            d.ticks = -TrainRules.doubleBreachDelay(ps.size()) + TrainRules.BREACH_TELL;
            if (d.piece == lead) level.broadcastEntityEvent(this, Act.CROWN_OPEN.event);
            return;
        }
        d.go(Mode.CRUISE);
    }

    // ---- the attacks' starts ----

    private @Nullable HundredcarDrive freeHead(boolean first) {
        HundredcarDrive leadDrive = lead != null ? drives.get(lead) : null;
        if (leadDrive != null && leadDrive.free()) return leadDrive;
        if (first) return null;
        for (HundredcarDrive d : drives.values()) if (d.free()) return d;
        return null;
    }

    private void attacks(ServerLevel level, List<Player> ps) {
        if (ps.isEmpty()) return;
        breachIn--;
        runIn--;
        if (phase() >= 2) undercutIn--;
        if (quiet < TELL_GAP) return;
        if (breachIn <= 0 || drawn != null) {
            HundredcarDrive d = freeHead(false);
            if (d != null) {
                Player q = null;
                if (drawn != null) for (Player p : ps) if (p.getUUID().equals(drawn)) q = p;
                if (q == null) q = ps.get(getRandom().nextInt(ps.size()));
                drawn = null;
                d.quarry = q.getUUID();
                d.mark = q.position();
                d.again = phase() >= 2 ? 1 : 0;
                d.go(Mode.BREACH_TELL);
                if (d.piece == lead) level.broadcastEntityEvent(this, Act.CROWN_OPEN.event);
                breachIn = (int) (BREACH_EVERY / pace());
                quiet = 0;
                return;
            }
        }
        if (runIn <= 0) {
            HundredcarDrive d = freeHead(false);
            if (d != null) {
                Player q = ps.get(getRandom().nextInt(ps.size()));
                Vec3 to = new Vec3(q.getX() - d.pos.x, 0.0, q.getZ() - d.pos.z);
                d.way = to.lengthSqr() > 1.0E-3 ? to.normalize() : new Vec3(d.dir.x, 0.0, d.dir.z).normalize();
                d.go(Mode.RUN_TELL);
                runIn = (int) (RUN_EVERY / pace());
                quiet = 0;
                return;
            }
        }
        if (phase() >= 2 && undercutIn <= 0) {
            HundredcarDrive d = freeHead(false);
            if (d != null) {
                Player q = ps.get(getRandom().nextInt(ps.size()));
                d.quarry = q.getUUID();
                d.mark = q.position();
                d.orbit = Math.atan2(d.pos.z - d.mark.z, d.pos.x - d.mark.x);
                d.go(Mode.UNDERCUT);
                undercutIn = UNDERCUT_EVERY;
                quiet = 0;
            }
        }
    }

    /** Anyone more than ten blocks over the ground for two seconds draws the next Breach, under them. */
    private void heights(ServerLevel level, List<Player> ps) {
        high.keySet().removeIf(id -> ps.stream().noneMatch(p -> p.getUUID().equals(id)));
        for (Player p : ps) {
            boolean up = p.getY() > surface(level, p.getX(), p.getZ(), p.getY()) + HIGH;
            int ticks = up ? high.merge(p.getUUID(), 1, Integer::sum) : 0;
            if (!up) high.remove(p.getUUID());
            if (ticks >= HIGH_TICKS && drawn == null) {
                drawn = p.getUUID();
                high.put(p.getUUID(), 0);
            }
        }
    }

    /** Lens Fire: up to three cars out of the ground and near a player light their lenses, aim, and fire. */
    private void lenses(ServerLevel level, List<Player> ps) {
        if (set == null) return;
        Piece ring = null;
        for (HundredcarDrive d : drives.values()) if (d.mode == Mode.COIL) ring = d.piece;
        if (--lensIn <= 0 && !ps.isEmpty() && (quiet >= TELL_GAP || ring != null)) {
            lensIn = ring != null ? COIL_LENS_EVERY : (int) (LENS_EVERY / pace());
            int most = ring != null ? 6 : TrainRules.lenses(ps.size());
            for (Piece piece : set.pieces()) {
                if (!piece.runs() || ring != null && piece != ring) continue;
                int step = ring != null ? 4 : 1; // in the Coil, from every fourth car, inward
                for (int n = 1 + getRandom().nextInt(4); n < piece.cars() && most > 0; n += step + (ring != null ? 0 : getRandom().nextInt(6))) {
                    Vec3 at = carAt(piece, n);
                    if (buried(level, at)) continue;
                    Player near = null;
                    for (Player p : ps) if (p.position().distanceToSqr(at) <= LENS_REACH * LENS_REACH
                            && (near == null || p.distanceToSqr(at) < near.distanceToSqr(at))) near = p;
                    if (near == null) continue;
                    Vec3 aim = near.getEyePosition().subtract(at);
                    if (aim.lengthSqr() < 1.0) continue;
                    beams.add(new Beam(piece, n, aim.normalize()));
                    HundredcarRig.sound(level, at, HundredcarRig.S_WHINE, 2.5F, 0.8F);
                    most--;
                }
            }
            if (ring == null) quiet = 0;
        }
        for (Iterator<Beam> it = beams.iterator(); it.hasNext();) {
            Beam b = it.next();
            if (++b.ticks > LENS_TELL + LENS_FIRE || b.car >= b.piece.cars() || !b.piece.runs()) {
                it.remove();
                continue;
            }
            Vec3 from = carAt(b.piece, b.car);
            Vec3 aim = b.aim;
            if (phase() >= 2) { // the Bore: each line swings through thirty degrees, and the beam follows the arc
                double swing = Math.toRadians(-15.0 + 30.0 * b.ticks / (LENS_TELL + LENS_FIRE));
                double c = Math.cos(swing), s = Math.sin(swing);
                aim = new Vec3(aim.x * c - aim.z * s, aim.y, aim.x * s + aim.z * c);
            }
            Vec3 to = from.add(aim.scale(LENS_REACH));
            BlockHitResult hit = level.clip(new ClipContext(from.add(aim.scale(1.5)), to, ClipContext.Block.COLLIDER,
                    ClipContext.Fluid.NONE, this));
            Vec3 end = hit.getType() == HitResult.Type.MISS ? to : hit.getLocation();
            boolean firing = b.ticks > LENS_TELL;
            if (firing || b.ticks % 3 == 0) {
                double len = from.distanceTo(end);
                for (double at = 1.5; at < len; at += firing ? 0.5 : 2.0) {
                    Vec3 p = from.add(aim.scale(at));
                    level.sendParticles(HundredcarRig.fx(HundredcarRig.P_BEAM), p.x, p.y, p.z, 1, 0.0, 0.0, 0.0, 0.0);
                }
            }
            if (!firing) continue;
            if (b.ticks == LENS_TELL + 1) {
                HundredcarRig.sound(level, from, HundredcarRig.S_CRACK, 3.0F, 1.4F);
                if (hit.getType() == HitResult.Type.BLOCK && breakable(level, hit.getBlockPos())) {
                    level.destroyBlock(hit.getBlockPos(), true); // a set block takes one beam and breaks
                }
            }
            for (LivingEntity v : victims(level, from.add(end).scale(0.5), from.distanceTo(end) / 2.0 + 1.0)) {
                if (off(v.getBoundingBox().getCenter(), from, end) <= 0.8 && b.struck.add(v.getUUID())) strike(v, Blow.LENS, 0.0);
            }
        }
    }

    /** How far {@code p} is from the segment a to b. */
    private static double off(Vec3 p, Vec3 a, Vec3 b) {
        Vec3 ab = b.subtract(a);
        double len = ab.lengthSqr();
        double t = len < 1.0E-9 ? 0.0 : Mth.clamp(p.subtract(a).dot(ab) / len, 0.0, 1.0);
        return p.distanceTo(a.add(ab.scale(t)));
    }

    /** Spoil Cast: cars out of the ground tip their hoppers; rubble falls on the shadows. */
    private void spoil(ServerLevel level, List<Player> ps) {
        if (set == null) return;
        if (--spoilIn <= 0 && !ps.isEmpty() && quiet >= TELL_GAP) {
            spoilIn = (int) (SPOIL_EVERY / pace());
            int most = 2 + ps.size();
            for (Piece piece : set.pieces()) {
                if (!piece.runs()) continue;
                for (int n = 2 + getRandom().nextInt(5); n < piece.cars() && most > 0; n += 3 + getRandom().nextInt(5)) {
                    Vec3 at = carAt(piece, n);
                    if (buried(level, at)) continue;
                    Player near = null;
                    for (Player p : ps) if (p.position().distanceToSqr(at) <= LENS_REACH * LENS_REACH) near = p;
                    if (near == null) continue;
                    Vec3 on = near.position().add((getRandom().nextDouble() - 0.5) * 4.0, 0.0, (getRandom().nextDouble() - 0.5) * 4.0);
                    casts.add(new Cast(piece, n, on));
                    HundredcarRig.sound(level, at, HundredcarRig.S_LID, 2.0F, 1.0F);
                    most--;
                }
            }
            quiet = 0;
        }
        for (Iterator<Cast> it = casts.iterator(); it.hasNext();) {
            Cast c = it.next();
            c.ticks++;
            if (c.ticks < SPOIL_TELL) {
                if (c.ticks % 2 == 0) level.sendParticles(ParticleTypes.SMOKE, c.at.x, c.at.y + 0.1, c.at.z, 4, 0.6, 0.0, 0.6, 0.0);
                continue;
            }
            level.sendParticles(HundredcarRig.fx(HundredcarRig.P_SPOIL), c.at.x, c.at.y + 3.0, c.at.z, 30, 0.6, 1.5, 0.6, 0.05);
            for (LivingEntity v : victims(level, c.at, 1.5)) strike(v, Blow.SPOIL, 0.0);
            it.remove();
        }
    }

    // ---- the Coil ----

    private void startCoil(ServerLevel level, List<Player> ps) {
        if (set == null) return;
        Piece longest = set.longest();
        HundredcarDrive d = longest != null ? drives.get(longest) : null;
        if (d == null || ps.isEmpty()) return;
        if (!d.free()) return; // it finishes what it is doing first
        coiled = true;
        double cx = 0.0, cz = 0.0;
        for (Player p : ps) {
            cx += p.getX() / ps.size();
            cz += p.getZ() / ps.size();
        }
        d.coil = new TrainRules.Coil(cx, cz, longest.cars(), Math.atan2(d.pos.z - cz, d.pos.x - cx), 0.9);
        d.mark = new Vec3(cx, surface(level, cx, cz, d.pos.y), cz);
        d.go(Mode.COIL);
        coilHeld = 0;
        lensIn = COIL_LENS_EVERY;
        HundredcarRig.sound(level, d.mark, HundredcarRig.S_RUMBLE, 6.0F, 0.5F);
        relaid.add(longest);
    }

    private void coil(ServerLevel level, HundredcarDrive d) {
        TrainRules.Coil ring = d.coil;
        if (ring == null) {
            d.go(Mode.CRUISE);
            return;
        }
        double[] xz = ring.step();
        double top = surface(level, xz[0], xz[1], d.pos.y - 0.5) + 0.5;
        double y = d.pos.y + Mth.clamp(top - d.pos.y, -0.8, 0.8);
        d.to(new Vec3(xz[0], y, xz[1]));
        if (ring.closed()) { // inside its inner turn the spiral grinds
            if (coilHeld % 20 == 0) {
                for (LivingEntity v : victims(level, d.mark, TrainRules.COIL_INNER)) strike(v, Blow.GRIND, 0.0);
                HundredcarRig.sound(level, d.mark, HundredcarRig.S_GRIND, 4.0F, 0.5F);
            }
            if (++coilHeld >= COIL_HOLD) endCoil(level, d, false);
        }
    }

    /** The Coil ends: drawn out, or broken by a cut (a ring with a gap cannot draw tight, and its head runs a line). */
    private void endCoil(ServerLevel level, HundredcarDrive d, boolean cut) {
        d.coil = null;
        if (cut) {
            Vec3 flatDir = new Vec3(d.dir.x, 0.0, d.dir.z);
            d.way = flatDir.lengthSqr() > 1.0E-6 ? flatDir.normalize() : new Vec3(0.0, 0.0, 1.0);
            d.mark = d.pos;
            d.go(Mode.RUN);
        } else {
            d.go(Mode.CRUISE);
        }
        relaid.add(d.piece);
        if (phase() == 1) {
            setPhase(2); // the Bore
            if (set != null) set.phase();
        }
    }

    // ---- what it does to the world: a crest, never a tunnel ----

    /** The ground heaves over a head: dust and that block's own break particles. No block changes. */
    private void crest(ServerLevel level, Vec3 at) {
        double top = surface(level, at.x, at.z, at.y);
        if (at.y > top + 1.0) return;
        BlockPos under = BlockPos.containing(at.x, top - 1.0, at.z);
        BlockState ground = level.getBlockState(under);
        if (!ground.isAir()) {
            level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), at.x, top + 0.1, at.z, 6, 1.0, 0.1, 1.0, 0.05);
        }
        boolean deep = set != null && set.deepTail();
        level.sendParticles(deep ? HundredcarRig.AMBER : HundredcarRig.fx(HundredcarRig.P_DUST), at.x, top + 0.3, at.z, 3, 0.9, 0.2, 0.9, 0.02);
    }

    private void ring(ServerLevel level, Vec3 at, double r, int n) {
        for (int i = 0; i < n; i++) {
            double a = getRandom().nextDouble() * Math.PI * 2.0;
            level.sendParticles(HundredcarRig.fx(HundredcarRig.P_DUST), at.x + Math.cos(a) * r, at.y + 0.15, at.z + Math.sin(a) * r, 1, 0.1, 0.0, 0.1, 0.0);
        }
    }

    private void furrow(ServerLevel level, HundredcarDrive d) {
        for (double at = 2.0; at <= RUN_LONG; at += 2.0) {
            double x = d.pos.x + d.way.x * at, z = d.pos.z + d.way.z * at;
            level.sendParticles(HundredcarRig.fx(HundredcarRig.P_DUST), x, surface(level, x, z, d.pos.y) + 0.2, z, 1, 0.3, 0.0, 0.3, 0.0);
        }
    }

    /** Whether the block at {@code pos} is not the ground and can be broken: something set there. */
    private boolean breakable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        return !state.isAir() && !state.is(SWIMS) && !state.canBeReplaced() && !state.is(BlockTags.LEAVES)
                && !state.is(BlockTags.LOGS) && state.getFluidState().isEmpty() && state.getDestroySpeed(level, pos) >= 0.0F;
    }

    /** Its body breaks what is not the ground where it touches it, and that drops: a wall is a speed bump. */
    private void breakWhatIsNotGround(ServerLevel level) {
        List<AABB> bodies = new ArrayList<>();
        bodies.add(getBoundingBox());
        for (HundredcarCarEntity box : boxes.values()) if (!box.coupling()) bodies.add(box.getBoundingBox());
        for (AABB body : bodies) {
            for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(body.minX, body.minY, body.minZ),
                    BlockPos.containing(body.maxX, body.maxY, body.maxZ))) {
                if (breakable(level, pos)) level.destroyBlock(pos.immutable(), true);
            }
        }
    }

    /** Hollow: a soft blue-white wall at the leash's edge that lets nobody leave until the fight ends. */
    private void wall(ServerLevel level) {
        Vec3 c = charge();
        for (ServerPlayer p : level.getPlayers(q -> q.isAlive() && !q.isSpectator() && !q.isCreative())) {
            double out = flat(p.position(), c);
            if (out < LEASH - 10.0 || out > LEASH + 12.0) continue;
            double a = Math.atan2(p.getZ() - c.z, p.getX() - c.x);
            if (tickCount % 4 == 0) {
                for (int i = -4; i <= 4; i++) {
                    double b = a + i * 0.012;
                    level.sendParticles(p, HundredcarRig.WALL, false, c.x + Math.cos(b) * LEASH, p.getY() + 1.0 + (i & 1), c.z + Math.sin(b) * LEASH,
                            1, 0.0, 0.6, 0.0, 0.0);
                }
            }
            if (out > LEASH - 0.5 && out < LEASH + 6.0) {
                p.teleportTo(c.x + Math.cos(a) * (LEASH - 1.5), p.getY(), c.z + Math.sin(a) * (LEASH - 1.5));
                p.setDeltaMovement(Vec3.ZERO);
                p.hurtMarked = true;
            }
        }
    }

    /** Dissonant: a crawling piece drags itself toward the nearest train's tail. */
    private void crawl() {
        if (set == null) return;
        for (Piece p : set.pieces()) {
            if (p.doing() != Doing.CRAWLS) continue;
            Vec3 head = vec(p.path().head());
            Piece onto = nearestTail(head);
            if (onto == null) continue;
            Vec3 to = vec(onto.path().car(onto.cars() - 1)).subtract(head);
            if (to.lengthSqr() < 2.25) continue;
            p.path().advance(point(head.add(to.normalize().scale(CRAWL))));
        }
    }

    // ---- victims ----

    /** Whatever living stands within {@code r} of {@code at} and is not a monster: players, their beasts and servants. */
    private List<LivingEntity> victims(ServerLevel level, Vec3 at, double r) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(at, at).inflate(r),
                e -> e != this && e.isAlive() && !(e instanceof Enemy) && !e.isSpectator()
                        && !(e instanceof Player p && p.isCreative()) && e.getBoundingBox().getCenter().distanceToSqr(at) <= (r + 0.6) * (r + 0.6));
    }

    private void strike(LivingEntity victim, Blow blow, double up) {
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        float unit = (float) getAttributeValue(Attributes.ATTACK_DAMAGE);
        if (victim.hurt(source, unit * blow.weight) && up > 0.0) {
            victim.setDeltaMovement(victim.getDeltaMovement().x, up, victim.getDeltaMovement().z);
            victim.hurtMarked = true;
        }
    }

    // ---- the head entity, the cars' boxes, the clients ----

    /** The entity rides the first train's head, facing as it runs. */
    private void ride() {
        HundredcarDrive d = lead != null ? drives.get(lead) : null;
        if (d == null) return;
        setPos(d.pos.x, d.pos.y - getBbHeight() / 2.0, d.pos.z);
        setDeltaMovement(Vec3.ZERO);
        float yaw = (float) (Mth.atan2(-d.dir.x, d.dir.z) * Mth.RAD_TO_DEG);
        float pitch = (float) (-Math.asin(Mth.clamp(d.dir.y, -1.0, 1.0)) * Mth.RAD_TO_DEG);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        setXRot(pitch);
    }

    private static long key(int piece, int index, boolean coupling) {
        return (long) piece << 20 | (long) index << 1 | (coupling ? 1L : 0L);
    }

    /** A box on every car near a player and out of the ground, and on the coupling behind it; none anywhere else. */
    private void boxes(ServerLevel level, List<Player> ps) {
        if (set == null) return;
        if (!reboxed || tickCount % 5 == 0) {
            reboxed = true;
            Set<Long> want = new HashSet<>();
            for (Piece piece : set.pieces()) {
                Integer id = ids.get(piece);
                if (id == null) continue;
                for (int n = piece == lead ? 1 : 0; n < piece.cars(); n++) {
                    Vec3 at = carAt(piece, n);
                    boolean near = false;
                    for (Player p : ps) if (p.position().distanceToSqr(at) <= NEAR * NEAR) near = true;
                    if (!near || buried(level, at)) continue;
                    want.add(key(id, n, false));
                    if (n < piece.path().couplings()) want.add(key(id, n, true));
                }
            }
            boxes.entrySet().removeIf(e -> {
                if (want.contains(e.getKey()) && !e.getValue().isRemoved()) return false;
                e.getValue().discard();
                return true;
            });
            for (long k : want) {
                if (boxes.containsKey(k)) continue;
                Piece piece = pieceOf((int) (k >> 20));
                if (piece == null) continue;
                HundredcarCarEntity box = HundredcarCarEntity.on(this, (int) (k >> 20), (int) (k >> 1 & 0x7FFFF), (k & 1L) != 0L);
                if (box == null) continue;
                place(box, piece);
                level.addFreshEntity(box);
                boxes.put(k, box);
            }
        }
        for (HundredcarCarEntity box : boxes.values()) {
            Piece piece = pieceOf(box.piece());
            if (piece != null && box.index() < piece.cars()) place(box, piece);
        }
    }

    private void place(HundredcarCarEntity box, Piece piece) {
        Vec3 at = carAt(piece, box.index());
        if (box.coupling() && box.index() < piece.path().couplings()) {
            Vec3 next = carAt(piece, box.index() + 1);
            at = at.add(next).scale(0.5);
        }
        box.setPos(at.x, at.y - box.getBbHeight() / 2.0, at.z);
    }

    private boolean exposed(Piece piece, int n, boolean coil) {
        return piece.doing() != Doing.BURNS && piece.doing() != Doing.CRAWLS && set.open(piece, n, coil);
    }

    /** Only announce a hittable box on the surface. A rendered head has no box on its first coupling. */
    private BitSet exposedPins(ServerLevel level, Piece piece, int id, boolean coil, int deepFrom, boolean stalled) {
        BitSet pins = new BitSet();
        if (stalled || rising() || boxes.isEmpty() || !isAlive()) return pins;
        for (int n = piece == lead ? 1 : 0; n + 1 < deepFrom; n++) {
            HundredcarCarEntity box = boxes.get(key(id, n, true));
            if (box == null || box.isRemoved() || level.getEntity(box.getId()) != box) continue;
            if (exposed(piece, n, coil)) pins.set(n);
        }
        return pins;
    }

    private static byte[] bits(BitSet set) {
        return set.isEmpty() ? new byte[0] : set.toByteArray();
    }

    /** Tells every client that tracks the head where each piece's head is; a piece laid afresh is sent whole. */
    private void sync(ServerLevel level, boolean stalled) {
        if (set == null) return;
        List<HundredcarView.PieceState> states = new ArrayList<>();
        for (Piece piece : set.pieces()) {
            Integer id = ids.get(piece);
            TrainPath.Point head = piece.path().head();
            if (id == null || head == null) continue;
            BitSet lens = new BitSet(), lids = new BitSet();
            for (Beam b : beams) if (b.piece == piece) lens.set(b.car);
            for (Cast c : casts) if (c.piece == piece) lids.set(c.car);
            boolean whole = relaid.remove(piece) || (tickCount + id * 7) % HundredcarView.RELAY == 0;
            int deepFrom = set.deepTail() && piece.runs() && !surfaced(piece) ? Math.max(0, piece.cars() - TrainSet.DEEP_CARS) : piece.cars();
            boolean coil = coiling(piece);
            BitSet pins = exposedPins(level, piece, id, coil, deepFrom, stalled);
            states.add(new HundredcarView.PieceState(id, piece.cars(), (byte) (stalled ? Doing.STALLS : piece.doing()).ordinal(),
                    coil, deepFrom, head.x(), head.y(), head.z(),
                    whole ? HundredcarView.PieceState.layout(piece.path()) : new float[0], bits(lens),
                    HundredcarView.indicators(lids, pins, piece::wear)));
        }
        PacketDistributor.sendToPlayersTrackingEntity(this, new HundredcarView.Sync(getId(), states));
    }

    // ---- the leash, its finisher, its end ----

    /** Nobody in the leash for fifteen seconds: it dives and leaves, and the charge lies on the ground, whole. */
    private void leave(ServerLevel level) {
        Vec3 c = charge();
        level.addFreshEntity(new ItemEntity(level, c.x, c.y + 0.5, c.z, new ItemStack(HundredcarRegistry.SOUNDING_CHARGE_ITEM.get())));
        HundredcarRig.sound(level, position(), HundredcarRig.S_RUMBLE, 4.0F, 0.5F);
        discard();
    }

    /** Overrun needs the head that carries the crown, swimming free. */
    @Override
    protected boolean canFinish() {
        HundredcarDrive d = lead != null ? drives.get(lead) : null;
        return super.canFinish() && d != null && d.free();
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel level)) return;
        beams.clear();
        casts.clear();
        sync(level, true); // every car stalls where it lies
        HundredcarRig.sound(level, position(), HundredcarRig.S_SHRIEK, 6.0F, 0.5F);
        FoundryData.get(level.getServer()).setFlag(FLAG);
        Resonance.bossFell(level.getServer(), FLAG);
        level.getServer().getPlayerList().broadcastSystemMessage(
                Component.translatable("exile_frontier.boss.hundredcar.defeated"), false);
    }

    @Override
    protected int deathTicks() {
        return HundredcarRig.DEATH_TICKS;
    }

    /** The cars stall in a chain from the tail to the head: smoke runs up the train as it dies. */
    @Override
    protected void deathBeat(int deathTime) {
        if (!(level() instanceof ServerLevel level) || set == null || deathTime % 2 != 0) return;
        for (Piece piece : set.pieces()) {
            int n = piece.cars() - 1 - deathTime * piece.cars() / HundredcarRig.DEATH_TICKS;
            if (n < 0 || n >= piece.cars() || piece.path().head() == null) continue;
            Vec3 at = carAt(piece, n);
            level.sendParticles(ParticleTypes.LARGE_SMOKE, at.x, at.y + 1.0, at.z, 3, 0.5, 0.3, 0.5, 0.02);
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!level().isClientSide) {
            boxes.values().forEach(Entity::discard);
            boxes.clear();
            if (level() instanceof ServerLevel) PacketDistributor.sendToPlayersTrackingEntity(this, new HundredcarView.Sync(getId(), List.of()));
        } else {
            HundredcarView.forget(getId());
        }
        super.remove(reason);
    }

    // ---- plumbing ----

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!HundredcarRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    /** The train is a hundred and fifty blocks of it: never culled by the head's own box. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(160.0);
    }

    @Override
    public boolean shouldRenderAtSqrDistance(double distance) {
        return true;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (charge != null) {
            tag.putDouble("ChargeX", charge.x);
            tag.putDouble("ChargeY", charge.y);
            tag.putDouble("ChargeZ", charge.z);
        }
        tag.putBoolean("Coiled", coiled);
        if (set != null) { // every piece: how long, what it is doing, where its head is and the way it runs
            ListTag pieces = new ListTag();
            for (Piece p : set.pieces()) {
                TrainPath.Point head = p.path().head(), facing = p.path().facing(0);
                if (head == null) continue;
                CompoundTag t = new CompoundTag();
                t.putInt("Cars", p.cars());
                t.putInt("Doing", p.doing().ordinal());
                t.putInt("Ticks", p.ticks());
                t.putDouble("X", head.x());
                t.putDouble("Y", head.y());
                t.putDouble("Z", head.z());
                HundredcarDrive d = drives.get(p);
                t.putDouble("WayX", d != null ? d.dir.x : facing != null ? facing.x() : 1.0);
                t.putDouble("WayZ", d != null ? d.dir.z : facing != null ? facing.z() : 0.0);
                t.putBoolean("Lead", p == lead);
                pieces.add(t);
            }
            tag.put("Pieces", pieces);
        } else if (savedPieces != null) {
            tag.put("Pieces", savedPieces.copy()); // saved again before it was ever laid
        }
    }

    /** The pieces are read here and laid by {@link #relay} on the first server tick (#3459). */
    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("ChargeX")) charge = new Vec3(tag.getDouble("ChargeX"), tag.getDouble("ChargeY"), tag.getDouble("ChargeZ"));
        coiled = tag.getBoolean("Coiled");
        if (tag.contains("Pieces", Tag.TAG_LIST)) savedPieces = tag.getList("Pieces", Tag.TAG_COMPOUND);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        HundredcarRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
