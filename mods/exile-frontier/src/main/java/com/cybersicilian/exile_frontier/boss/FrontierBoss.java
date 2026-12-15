package com.cybersicilian.exile_frontier.boss;

import com.cybersicilian.exile_core.bestiary.Bestiary;
import com.cybersicilian.exile_core.music.ExileMusic;
import com.cybersicilian.exile_core.music.MusicLayer;
import com.cybersicilian.exile_core.scene.Scenes;
import com.cybersicilian.exile_core.trial.FightLog;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.passive.Passive;
import com.cybersicilian.exile_frontier.boss.passive.Passives;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The shared core of Frontier's bosses (#560, first slice): the synced phase (saved, at least 1), the boss bar
 * (darkened sky, titled with the Resonance mode, shown to whoever sees the boss, filled by health), Hollow's
 * {@link ArenaSeal}, the {@link AttackDirector} (tell cap, landing spacing, per-player grace, group scaling, #892),
 * persistence (never despawns, no vanilla XP), and its presentation (Ian, 2026-12-03): the reveal, the music and the
 * bestiary page a kill fills.
 * <ul>
 *   <li><b>Reveal</b> ({@link #reveal}): the summon or first sight plays the boss's reveal scene,
 *       {@code data/exile_frontier/exile/scenes/<boss>_reveal.json} ({@code docs/score-and-scenes.md}, R), to every
 *       player near; the boss turns to face them, plays its own wake animation ({@link #onReveal}) and is held for the
 *       scene: still, unhurt, starting nothing. The fight starts on the scene's last beat.</li>
 *   <li><b>Music</b> ({@link #musicTrack}): its theme is pushed as a Boss layer from the reveal's first frame, so the
 *       reveal is cut to it, and while it hunts; a hard stop on its death.</li>
 *   <li><b>Fall</b> ({@link #fallScene}): the killing blow plays its fall scene to everyone near, in place of the kill
 *       cam's boss shot (F in {@code docs/score-and-scenes.md}).</li>
 *   <li><b>Bestiary</b>: one kill fills its whole page for everyone who fought it ({@link Bestiary#fill}).</li>
 *   <li><b>Beats</b>: a phase change is a moment ({@link #phaseBeat}), its death plays out ({@link #deathBeat}) and ends
 *       its own way ({@link #deathEnd}); its blows shake the camera and stop on a hit ({@link BossImpact}).</li>
 *   <li><b>Wreck and passives</b> (Ian, 2026-12-07; {@code docs/bosses/wreck-and-passives.md}): what it breaks and
 *       scorches goes through its {@link #wreck}, mended in full when the fight ends without a kill and only in the
 *       arena's built stone when it falls; what it does on its own, at rest or in the fight, is its
 *       {@link #passiveList passives}, run here every tick it is not held.</li>
 * </ul>
 * Each boss keeps its own attacks, phases, death and drops; BossArena and Telegraph join here as the plan in
 * {@code docs/bosses/README.md} extracts them.
 */
public abstract class FrontierBoss extends Monster {
    protected static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(FrontierBoss.class, EntityDataSerializers.INT);
    /** Whether it holds a wind-up's facing ({@link #windingUp}), so clients draw its body on that facing at once too. */
    private static final EntityDataAccessor<Boolean> HOLDING =
            SynchedEntityData.defineId(FrontierBoss.class, EntityDataSerializers.BOOLEAN);

    protected final ServerBossEvent bossEvent;
    /** Hollow seals the fight in (#183). */
    protected final ArenaSeal seal;
    /** The fairness rules its attacks ask first, and its group scaling (#892). */
    protected final AttackDirector director = new AttackDirector();
    /** Its seize-and-kill on a spent player, if {@link BossFinishers} gives it one (docs/bosses/finishers.md). */
    private final BossFinisher finisher = new BossFinisher(this);
    /** What it has broken and scorched, to mend (a subclass names its levers to spare in its constructor). */
    private final BossWreck wreck = new BossWreck(this);
    /** Its passives, built on first use (a subclass's fields are not set while this constructor runs). */
    private @Nullable Passives passives;

    /** Who sees the reveal and hears the music: players this near. */
    static final double PRESENT = 48;
    /** Ticks between a reveal being asked for and its start: the new boss reaches every watcher's client first. */
    static final int REVEAL_DELAY = 3;
    private int revealIn = -1;
    private int revealing;
    private boolean revealed;
    private String lastScore;
    private final Set<UUID> scored = new HashSet<>();
    /** Blows wound up and not yet landed (see {@link #windup}). */
    private final List<Windup> windups = new ArrayList<>();
    /** The way the boss faced when its blows began winding up: it keeps facing so until they land. */
    private float windupYaw;
    /** Ticks a hit-stop still holds its body, AI and wind-ups ({@link BossImpact#hitStop}). */
    private int stopped;

    private static final class Windup {
        int ticks;
        final int total;
        final Runnable land;
        final @Nullable GroundTell mark;
        /** Its key in a recorded fight ({@link FightLog#windup}), 0 when nobody records. */
        final int logged;

        Windup(int ticks, Runnable land, @Nullable GroundTell mark, int logged) {
            this.ticks = ticks;
            this.total = ticks;
            this.land = land;
            this.mark = mark;
            this.logged = logged;
        }
    }

    // Boss trials (docs/bosses/trials.md): every Frontier boss is a boss to the fight log, with its mode and phase.
    static {
        FightLog.recognise(FrontierBoss.class::isInstance);
        FightLog.describe((e, ctx) -> {
            if (!(e instanceof FrontierBoss boss)) return;
            ctx.addProperty("phase", boss.phase());
            if (e.getServer() != null) ctx.addProperty("resonance", Resonance.mode(e.getServer()).id());
            ctx.addProperty("tells_cap", AttackDirector.CAP);
            ctx.addProperty("form", boss.form().id()); // base, or starborn for a boss that has returned (#3380)
        });
    }

    /**
     * A blow's name for the fight log: the method that wound it up ({@code VohrAttacks.greatReap}), past this class,
     * the bosses' {@code windUp} relays and lambdas (named for the method they are in). Null for a {@code reel} (a stagger, not a blow).
     */
    private static @Nullable String blowName() {
        return StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE).walk(frames -> {
            for (StackWalker.StackFrame f : (Iterable<StackWalker.StackFrame>) frames::iterator) {
                String method = f.getMethodName();
                if (f.getDeclaringClass() == FrontierBoss.class) {
                    if (method.equals("reel")) return null;
                    continue;
                }
                if (method.equalsIgnoreCase("windup") || method.equalsIgnoreCase("windupFor")) continue;
                if (method.startsWith("lambda$")) {
                    int end = method.indexOf('$', 7);
                    method = end > 7 ? method.substring(7, end) : method;
                }
                return f.getDeclaringClass().getSimpleName() + "." + method;
            }
            return null;
        });
    }

    protected FrontierBoss(EntityType<? extends FrontierBoss> type, Level level, BossEvent.BossBarColor color,
            BossEvent.BossBarOverlay overlay, double sealRadius) {
        super(type, level);
        bossEvent = (ServerBossEvent) new ServerBossEvent(getDisplayName(), color, overlay).setDarkenScreen(true);
        seal = new ArenaSeal(sealRadius);
        xpReward = 0; // No vanilla XP in this pack; Exile Core grants character XP on boss kills.
        setPersistenceRequired();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PHASE, 1);
        builder.define(HOLDING, false);
    }

    /** The boss bar, for tests. */
    ServerBossEvent bossBar() {
        return bossEvent;
    }

    /**
     * Shows or hides its own bar: an engine mustered into the Concord's fight fights under the Concord's one bar
     * ({@code boss/concord/Muster}, #2074).
     */
    public void barShown(boolean shown) {
        bossEvent.setVisible(shown);
    }

    public AttackDirector director() {
        return director;
    }

    /** Its finisher: a boss's verb calls {@link BossFinisher#free} where it lands. */
    public BossFinisher finisher() {
        return finisher;
    }

    /** What it breaks and scorches, and mends ({@link BossWreck}). */
    public BossWreck wreck() {
        return wreck;
    }

    /**
     * Its passives ({@code docs/bosses/wreck-and-passives.md}): what it does on its own every tick it stands, at rest or
     * in the fight, with no wind-up. Called once; default none.
     */
    protected List<Passive> passiveList() {
        return List.of();
    }

    /** Its passives, as {@link #passiveList} built them. */
    public final Passives passives() {
        if (passives == null) {
            List<Passive> list = passiveList();
            passives = list.isEmpty() ? Passives.NONE : new Passives(list);
        }
        return passives;
    }

    /** Whether it may start a finisher now; false through a stand-down of its own (guttering, quenched). */
    protected boolean canFinish() {
        return true;
    }

    /**
     * The clip a finisher's beat plays: {@code clip} as its spec names it ({@link BossFinisher.Clips}), or the boss's
     * own twin of it for the stance it is in (the Dread Queen's standing clips, #3113). Read on both sides.
     */
    protected @Nullable String finisherClip(@Nullable String clip) {
        return clip;
    }

    /**
     * The bosses whose bodies its finisher is done with (the Concord's crane and worm): each beat plays their own
     * {@code shared_<beat>} clips too ({@link BossFinisher#SHARED_MARK}). None by default. Server side.
     */
    protected List<FrontierBoss> finisherPartners() {
        return List.of();
    }

    /** A finisher turned it to its mark: it keeps that facing, as through a wind-up. */
    void faceFor(float yaw) {
        if (windups.isEmpty()) windupYaw = yaw;
    }

    /**
     * Which form it fights in: the one the world first met, or Starborn for a beaten boss that has returned after the
     * Seal ({@link Tempering}, #3380). The fight log records it, so a boss trial keeps the two apart.
     */
    public com.cybersicilian.exile.rules.boss.Tempered.Form form() {
        return com.cybersicilian.exile.rules.boss.Tempered.Form.BASE;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    protected void setPhase(int phase) {
        int was = phase();
        if (FightLog.watched(this)) FightLog.phase(this, phase);
        entityData.set(PHASE, phase);
        // a change in the fight, not a load (tickCount is 0 while a saved boss is read)
        if (phase != was && tickCount > 0 && isAlive() && !level().isClientSide) phaseBeat(was, phase);
    }

    // The fight's beats (Ian, 2026-12-03: fights that don't feel flat). Each boss overrides them for its own.

    /** Ticks the default phase beat staggers the boss, and how far its shake reaches. */
    private static final int PHASE_REEL = 20;
    private static final double PHASE_SHAKE = 32.0;

    /**
     * Server, when {@link #setPhase} changes the phase: makes the change a moment. Default: a short stagger
     * ({@link #reel}), a shake ({@link BossImpact#shake}) and a roar, its own ambient call deepened (a ravager's roar for
     * a boss with none). Override for the boss's own beat; call {@code super.phaseBeat(from, to)} for the default too.
     */
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        reel(PHASE_REEL);
        BossImpact.shake(level, position(), PHASE_SHAKE, 0.55F, 24);
        SoundEvent roar = getAmbientSound();
        playSound(roar != null ? roar : BossSound.event("boss.phase_roar"), 4.0F, 0.6F);
    }

    /** Server, every tick of its death ({@code deathTime} counts up from 1 to {@link #deathTicks}). Default: none. */
    protected void deathBeat(int deathTime) {}

    /**
     * Server, at {@link #deathTicks}, just before it is removed: its end. Default: a heavy collapse (a big shake, a
     * burst of the boss's own particles through its body, a deep boom) in place of vanilla's puff of dust. Override for
     * the boss's own end.
     */
    protected void deathEnd(ServerLevel level) {
        BossImpact.shake(level, getBoundingBox().getCenter(), 40.0, 0.8F, 30);
        BossImpact.burst(level, BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath(), getBoundingBox(), 12);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE.value(), getSoundSource(), 2.5F, 0.45F);
    }

    /** A heavy blow connected ({@link BossImpact#hitStop}): its body, AI and wind-ups hold this long (or longer). */
    void stopFor(int ticks) {
        stopped = Math.max(stopped, ticks);
    }

    /** True while a hit-stop holds it. */
    public boolean stopped() {
        return stopped > 0;
    }

    /**
     * GeckoLib's clock for its clips (a boss model's {@code GeoEntity.getTick}, which this stands in for): its age, held
     * through a hit-stop on the client ({@link ImpactNet#clock}).
     */
    public double getTick(Object entity) {
        return ImpactNet.clock.applyAsDouble(this);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        director.tick(this);
        if (isAlive()) finisher.tick((ServerLevel) level());
        if (isAlive()) passives().tick(this, (ServerLevel) level());
        if (tickCount % 20 == 0) score(getTarget() != null);
        if (windingUp()) hold();
    }

    /**
     * Holds a wind-up's ground and facing: no steps, and its yaw, body and head all on the way the blow was aimed, not
     * at the target. The yaw too: the move control turns the yaw toward its next step, and vanilla's body control sets
     * the body to the yaw whenever the boss moves (the end of a stride, a shove), so a held body alone swung back off its
     * mark and the blow, aimed from that body, went wide (the Slag Regent's pummel).
     */
    private void hold() {
        getNavigation().stop();
        getMoveControl().setWantedPosition(getX(), getY(), getZ(), 0.0);
        setYRot(windupYaw);
        setYHeadRot(windupYaw);
        setYBodyRot(windupYaw);
        Vec3 ahead = position().add(Vec3.directionFromRotation(0.0F, windupYaw).scale(4.0));
        getLookControl().setLookAt(ahead.x, getEyeY(), ahead.z);
    }

    /**
     * While it holds a wind-up's facing, its body keeps to its yaw, here and on every client ({@link #HOLDING}), rather
     * than easing after its head over a second as vanilla's body control does, so the model draws the blow where it lands.
     */
    @Override
    protected float tickHeadTurn(float yRot, float animStep) {
        if (!(level().isClientSide ? entityData.get(HOLDING) : windingUp())) return super.tickHeadTurn(yRot, animStep);
        yBodyRot = getYRot();
        return animStep;
    }

    /**
     * A fair blow: its clip starts now and the blow itself lands {@code ticks} later, on the clip's impact frame, so a
     * player who reads the wind-up can step out of it. The boss holds its ground and its facing while it winds up, so a
     * blow aimed from the clip lands where the clip draws it; a blow still winding when the boss dies never lands.
     */
    protected void windup(int ticks, Runnable land) {
        windup(ticks, null, land);
    }

    /**
     * A {@link #windup(int, Runnable) fair blow} {@code mark}ed on the ground while it winds up: its spot
     * ({@link GroundMark}) or its lane ({@link GroundLane}).
     */
    protected void windup(int ticks, @Nullable GroundTell mark, Runnable land) {
        if (windups.isEmpty()) windupYaw = yBodyRot;
        windups.add(new Windup(ticks, land, mark, FightLog.watched(this) ? FightLog.windup(this, blowName(), ticks) : 0));
        hold(); // at once: a blow started in its own AI step would otherwise take that tick's step and turn after it
    }

    /**
     * It reels {@code ticks} (a limb just lost, {@code Limbs}): it holds its ground and facing and starts nothing, as
     * through a wind-up with no blow at its end. A blow already winding still lands.
     */
    public void reel(int ticks) {
        if (ticks > 0 && isAlive()) windup(ticks, () -> {});
    }

    /**
     * Every blow still winding up is called off: none lands and its mark goes (it has fallen mid-swing, {@code Gait}).
     * Anyone it holds in a finisher is let go.
     */
    public void dropBlows() {
        windups.clear();
        finisher.free();
    }

    /** True while a blow winds up, or a finisher marks, holds or staggers it: it starts nothing new. */
    public boolean windingUp() {
        return !windups.isEmpty() || finisher.busy();
    }

    /**
     * Asks for the reveal, once in this boss's life: a summon calls it on spawning the boss, a boss that waits in its
     * hall on its first target. Starts {@link #REVEAL_DELAY} ticks later.
     */
    public void reveal() {
        if (revealed || level().isClientSide) return;
        revealed = true;
        revealIn = REVEAL_DELAY;
    }

    /** True while the reveal holds the boss: still, unhurt, starting nothing. */
    public boolean revealing() {
        return revealIn > 0 || revealing > 0;
    }

    /**
     * The boss's own part in its reveal, on the scene's first frame: its wake animation. {@code ticks} is how long the
     * longest view lasts (shorter than the scene when everyone has seen it: then a short call suits better).
     */
    protected void onReveal(int ticks) {}

    /**
     * Client: plays the boss's summon clip from its first frame, with the client cues its model reads off the summon
     * (the Ring's tolls, the Orrery's flash and held idle), just as its reveal's cue does. A boss omen calls it on the
     * copy it draws ({@code boss/omen/BossOmenBlockEntity}). False for a boss with no summon clip.
     */
    public boolean playSummon() {
        return false;
    }

    /** The boss's theme in {@code docs/music.md} ("B07"), or null when another system plays its music. */
    protected @Nullable String musicTrack() {
        return switch (BuiltInRegistries.ENTITY_TYPE.getKey(getType()).getPath()) {
            case "tolling_ring" -> "B01";
            case "ooze_regent" -> "B02";
            case "thrummother" -> "B04";
            case "mossback_engine" -> "B05";
            case "gleam_consort" -> "B12";
            case "sapper_leviathan" -> "B13";
            case "crane_foreman" -> "B14";
            case "iron_harrier" -> "B15";
            case "escapement" -> "B16";
            case "crucible_wyrm" -> "B17";
            case "arc_tyrant" -> "B18";
            case "prism_choir" -> "B19";
            case "hollow_star" -> "B20";
            case "remembered_fall", "broken_chord", "first_voice" -> "B21";
            case "archon" -> "B22";
            default -> null;
        };
    }

    /** The reveal scene's id: {@code exile_frontier:<boss>_reveal}. */
    protected ResourceLocation revealScene() {
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(getType());
        return ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, type.getPath() + "_reveal");
    }

    /**
     * The fall scene's id (#1257; {@code docs/score-and-scenes.md}, F): {@code exile_frontier:<boss>_fall} when the boss
     * has its own, else the template {@code exile_frontier:boss_fall}, the kill cam's boss shot made longer.
     */
    protected ResourceLocation fallScene() {
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(getType());
        ResourceLocation own = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, type.getPath() + "_fall");
        return Scenes.exists(own) ? own : FALL_TEMPLATE;
    }

    /** The template fall, for a boss with no fall of its own. */
    static final ResourceLocation FALL_TEMPLATE = ResourceLocation.fromNamespaceAndPath(ExileFrontier.MOD_ID, "boss_fall");

    /**
     * Plays the fall to everyone near, anchored where it died and facing as it faced; its death clip plays out under
     * it. Everyone watching is held for it (nothing left in the arena can hurt them). It replaces the kill cam's boss
     * shot ({@link BossScenes} tells the kill cam so).
     */
    private void playFall(ServerLevel level) {
        ResourceLocation scene = fallScene();
        if (!Scenes.exists(scene)) return;
        List<ServerPlayer> near = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < PRESENT * PRESENT);
        if (near.isEmpty()) return;
        Scenes.play(scene, Scenes.Anchor.at(position(), getYRot()), near,
                () -> afterFall(level, near.stream().filter(p -> !p.hasDisconnected()).toList()));
    }

    /**
     * Server, when its fall scene ends for everyone who watched it (#1257: the Hollow Star's fall rolls the credits).
     * {@code audience} are those who watched and are still here. Default: none.
     */
    protected void afterFall(ServerLevel level, List<ServerPlayer> audience) {}

    /** True when its fall scene stands in for the kill cam's boss shot. */
    public boolean hasFall() {
        return Scenes.exists(fallScene());
    }

    private void startReveal(ServerLevel level) {
        List<ServerPlayer> near = level.getPlayers(p -> p.isAlive() && !p.isSpectator() && p.distanceToSqr(this) < PRESENT * PRESENT);
        if (!near.isEmpty()) {
            Vec3 c = Vec3.ZERO;
            for (ServerPlayer p : near) c = c.add(p.position());
            c = c.scale(1.0 / near.size());
            float yaw = (float) (Mth.atan2(c.z - getZ(), c.x - getX()) * Mth.RAD_TO_DEG) - 90.0F;
            setYRot(yaw);
            yRotO = yaw;
            setYBodyRot(yaw);
            setYHeadRot(yaw);
        }
        score(true);
        FightLog.engage(this);
        FightLog.note(this, "reveal", null);
        ResourceLocation prelude = preludeScene();
        if (prelude != null && Scenes.exists(prelude)) {
            // The prelude runs first (a war engine waking in its hangar), and its end plays the reveal itself, so the
            // reveal skips its inhale. Held the whole while: the reveal's own length takes over when it starts.
            revealing = Scenes.play(prelude, revealAnchor(), near, () -> {
                if (isAlive() && level() == level) playReveal(near.stream().filter(p -> !p.hasDisconnected()).toList());
            }) + 2;
            return;
        }
        playReveal(near);
    }

    private void playReveal(List<ServerPlayer> near) {
        ResourceLocation scene = revealScene();
        revealing = Scenes.exists(scene) && !near.isEmpty() ? Scenes.play(scene, revealAnchor(), near, null) : 0;
        onReveal(revealing);
    }

    /**
     * Where its reveal stands: where it is, facing the group. It follows the boss when {@link #revealFollows}, so a
     * line the scene says ({@code "say"}) comes from it.
     */
    private Scenes.Anchor revealAnchor() {
        Scenes.Anchor at = Scenes.Anchor.at(position(), getYRot());
        return revealFollows() ? at.following(this) : at;
    }

    /** True when its reveal follows it and may give it a line to say; it is held still, so the frame stays put. */
    protected boolean revealFollows() {
        return false;
    }

    /**
     * A scene played before its reveal, ending where the reveal begins (#1257: S3 The Engine Wakes, for the war
     * engines in their hangars), or null for none.
     */
    protected @Nullable ResourceLocation preludeScene() {
        return null;
    }

    @Override
    public void aiStep() {
        if (stopped > 0 && !level().isClientSide) {
            stopped--; // a hit-stop: no step, no AI, its wind-ups wait (the clients hold its clips as long)
            director.hold(); // and the landings its director spaces wait with them (#2162)
            return;
        }
        if (level() instanceof ServerLevel level) {
            if (revealIn > 0 && --revealIn == 0) {
                revealIn = -1;
                startReveal(level);
            } else if (revealing > 0) {
                revealing--;
            }
            if (!windups.isEmpty() && isAlive()) {
                for (Windup w : windups) {
                    if (w.mark != null && w.ticks % 3 == 0) w.mark.draw(level, 1.0 - (double) w.ticks / w.total);
                }
                List<Windup> ready = new ArrayList<>();
                windups.removeIf(w -> --w.ticks <= 0 && ready.add(w));
                for (Windup w : ready) FightLog.land(this, w.logged, w.land);
            }
        }
        super.aiStep();
        if (!level().isClientSide) entityData.set(HOLDING, windingUp());
    }

    /** Held for the reveal: no goals, no attacks, no steps (gravity still holds). */
    @Override
    protected boolean isImmobile() {
        return super.isImmobile() || revealing();
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        return super.isInvulnerableTo(source) || (revealing() && !source.is(DamageTypeTags.BYPASSES_INVULNERABILITY));
    }

    /** Pushes the theme to the players near while {@code on}, and lets it go for anyone it no longer reaches. */
    private void score(boolean on) {
        String track = musicTrack();
        if (track == null || !(level() instanceof ServerLevel level)) return;
        // Start with the complete reveal. The Keeper has its own continuous Foundry recording.
        if (phase() > 1 && !track.equals("B06")) {
            track += ".phase" + Math.min(phase(), (track.equals("B20") || track.equals("B24")) ? 4 : 3);
        }
        boolean changed = !track.equals(lastScore);
        lastScore = track;
        String key = musicKey();
        for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) < PRESENT * PRESENT)) {
            if (on && (scored.add(p.getUUID()) || changed)) {
                ExileMusic.push(p, MusicLayer.BOSS, key, ExileMusic.track(track));
            }
        }
        scored.removeIf(id -> {
            ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
            boolean keep = on && p != null && p.level() == level && p.distanceToSqr(this) < PRESENT * PRESENT;
            if (!keep && p != null) ExileMusic.pop(p, MusicLayer.BOSS, key);
            return !keep;
        });
    }

    private void unscore(int fade) {
        if (level() instanceof ServerLevel level) {
            for (UUID id : scored) {
                ServerPlayer p = level.getServer().getPlayerList().getPlayer(id);
                if (p != null) ExileMusic.pop(p, MusicLayer.BOSS, musicKey(), fade);
            }
        }
        scored.clear();
    }

    private String musicKey() {
        return ExileFrontier.MOD_ID + ":boss/" + getStringUUID();
    }

    /** The music stops on the killing blow, and everyone near who fought it has its whole page. */
    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel level) {
            finisher.end(); // a held player drops when it falls
            passives().end(this, level, true);
            wreck.mend(level, false); // a won fight keeps its scars; the arena's built stone comes back
            unscore(0);
            playFall(level);
            ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(getType());
            for (ServerPlayer p : level.getPlayers(p -> p.distanceToSqr(this) < PRESENT * PRESENT
                    && (bossEvent.getPlayers().contains(p) || p == source.getEntity()))) {
                Bestiary.fill(p, type);
            }
        }
    }

    /** Ticks its body stays after the killing blow, so a death clip plays out; vanilla's is 20. */
    protected int deathTicks() {
        return 20;
    }

    @Override
    protected void tickDeath() {
        ++deathTime;
        if (level() instanceof ServerLevel level && !isRemoved()) {
            deathBeat(deathTime);
            if (deathTime >= deathTicks()) {
                deathEnd(level); // its own end, never vanilla's puff of dust
                remove(RemovalReason.KILLED);
            }
        }
    }

    @Override
    public void remove(RemovalReason reason) {
        if (!isDeadOrDying()) unscore(-1);
        if (!level().isClientSide) finisher.end();
        if (reason.shouldDestroy() && !isDeadOrDying() && level() instanceof ServerLevel level) {
            passives().end(this, level, false); // a wipe or a discard: the next try meets the ground as it was
            wreck.mend(level, true);
        }
        super.remove(reason);
    }

    /** Client: a finisher's beat plays the boss's clip for it ({@link BossFinisher#MARK} to {@link BossFinisher#BREAK}). */
    @Override
    public void handleEntityEvent(byte id) {
        if (!BossFinisher.onEvent(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public void startSeenByPlayer(ServerPlayer player) {
        super.startSeenByPlayer(player);
        bossEvent.setName(Resonance.barName(this));
        bossEvent.addPlayer(player);
    }

    @Override
    public void stopSeenByPlayer(ServerPlayer player) {
        super.stopSeenByPlayer(player);
        bossEvent.removePlayer(player);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putInt("Phase", phase());
        tag.putBoolean("Revealed", revealed);
        wreck.save(tag, "Wreck");
        passives().save(tag, "Passives");
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhase(Math.max(1, tag.getInt("Phase")));
        revealed = tag.getBoolean("Revealed");
        wreck.load(tag, "Wreck", BuiltInRegistries.BLOCK.asLookup());
        passives().load(tag, "Passives");
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
