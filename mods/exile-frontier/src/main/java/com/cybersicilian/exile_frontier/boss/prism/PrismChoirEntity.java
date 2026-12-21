package com.cybersicilian.exile_frontier.boss.prism;

import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirRig.Act;
import com.cybersicilian.exile_frontier.boss.prism.PrismChoirRig.Bellwise;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Prism Choir, Blinding Hymn (docs/bosses/19-prism-choir.md): the Reach boss of the Prism, a ring of eight
 * mouth-up crystal bells round a hanging prism heart with the Key of Light inside. Its verb is the group's: <b>return
 * the song</b>, turning each mirror a beam lands on home so the beam goes back into the bell that sang it.
 *
 * <p>Slice 1 (this class): the body, its parts ({@link PrismChoirRig#PARTS}: eight bells and the heart), its synced
 * state (which bells sing, unvoiced, the heart freed), its three phases and their beats (the Ring Remembers at
 * {@link #CHOIR}, the hoop's shatter at {@link #OCTAVE}), its descend as summon and omen, its death and flag, and its
 * finisher (Held Note, {@link PrismChoirFinisher}). It hangs anchored where it was called and never moves.
 *
 * <p>Slice 2 (#3101): the Belfry's mirrors ({@link PrismBelfry}, {@link ChoirMirrorBlock}), the beam rules
 * ({@link LightBeam}), every beam it sings ({@link ChoirBeams}), the song of phases 1 and 2 ({@link PrismChoirSong}),
 * the Octave ({@link PrismChoirOctave}) and the Heart ({@link PrismChoirHeart}); its damage taken by voice; the leash.
 *
 * <p>#3199: called by a Mended Fork lodged in a tuning stone ({@link MendedForkItem}, {@link TuningStoneBlock}), it
 * gives the fork back when the fight resets and spends it when it falls; in a Dissonant world the bare heart splits
 * three ways at 15% (phase 4, {@link PrismChoirDiscord}); a block placed on the Belfry floor clouds and stops one
 * beam ({@link PrismBelfry#placed}); the Flare is a white wash on the screen of whoever faced it ({@link #WASH}).
 */
public class PrismChoirEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/prism_choir";
    /** Health shares where its phases begin: the Choir (phase 2) and the Octave into the Heart (phase 3). */
    static final float CHOIR = 0.65F, OCTAVE = 0.30F;
    /** Hollow's seal round the Belfry floor (radius 24). */
    static final double SEAL = 26.0;

    private static final EntityDataAccessor<Byte> SINGING =
            SynchedEntityData.defineId(PrismChoirEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> UNVOICED =
            SynchedEntityData.defineId(PrismChoirEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HEART_FREE =
            SynchedEntityData.defineId(PrismChoirEntity.class, EntityDataSerializers.BOOLEAN);

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    /** Where it was called (the tuning stone's column): it hangs here. */
    private @Nullable Vec3 anchor;
    /** The Belfry floor's top under it, once found. */
    private int floorY = Integer.MIN_VALUE;
    private final PrismBelfry belfry = new PrismBelfry();
    private final ChoirBeams beams = new ChoirBeams(this, belfry);
    private final PrismChoirSong song = new PrismChoirSong(this, belfry, beams);
    private final PrismChoirHeart heart = new PrismChoirHeart(this, belfry, beams, song.octave());
    /** Ticks it reels (a returned Keynote or Lighthouse, the Octave's stun): it takes 150%. */
    private int reelLeft;
    /** Ticks nobody has been within {@link #LEASH} of it. */
    private int alone;
    /** Nobody within this many blocks for {@link #ALONE_TICKS} and it rises out of the oculus: the fight resets. */
    static final double LEASH = 32.0, FIGHT = 28.0;
    static final int ALONE_TICKS = 200;
    /** The tuning stone its fork is lodged in, when a Mended Fork called it. */
    private @Nullable BlockPos stone;
    /**
     * The Flare's wash, as an entity event sent only to the players it washes: their client draws white over the
     * screen, fading over 60 ticks ({@code client/PrismFlareOverlay} sets {@link #washHook}).
     */
    public static final byte WASH = 92;
    /** Client: what a {@link #WASH} event does. Set by the client's overlay; nothing on a server. */
    public static Runnable washHook = () -> {};

    public PrismChoirEntity(EntityType<? extends PrismChoirEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.WHITE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
        setNoGravity(true);
    }

    /** Level 90 in the 85-95 band; the plan's 3600 before Exile Core's level scaling and the group formula. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 40500.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.0)
                .add(Attributes.ATTACK_DAMAGE, 18.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return PrismChoirRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SINGING, (byte) 0);
        builder.define(UNVOICED, false);
        builder.define(HEART_FREE, false);
    }

    // ---- its state, read by its model ----

    /** Client and server: whether bell {@code n} is singing (its band glows). */
    public boolean singing(int n) {
        return (entityData.get(SINGING) >> n & 1) != 0;
    }

    /** Client and server: unvoiced after a returned beam (sunk low, clappers dim, taking 150%). */
    public boolean unvoiced() {
        return entityData.get(UNVOICED);
    }

    /** Client and server: the hoop is broken and only the heart remains (phase 3). */
    public boolean heartFree() {
        return entityData.get(HEART_FREE);
    }

    /** Client: whether bell {@code n} is gone (shattered by its own light, or in the Octave). */
    public boolean bellGone(int n) {
        return parts().broken(PrismChoirRig.bell(n));
    }

    /** A Mended Fork is lodged in the tuning stone at {@code pos}: it goes back there on a reset. */
    public void setStone(BlockPos pos) {
        stone = pos.immutable();
    }

    PrismBelfry belfry() {
        return belfry;
    }

    ChoirBeams beams() {
        return beams;
    }

    PrismChoirSong song() {
        return song;
    }

    PrismChoirHeart heart() {
        return heart;
    }

    /** Ticks it still reels: it starts nothing and takes 150%. */
    int reelLeft() {
        return reelLeft;
    }

    /** The fight ends without a kill: every beam stops, the echo bells drop off and the Belfry lowers. */
    void endFight(ServerLevel level) {
        beams.stopAll(level);
        EchoBellEntity.dropAll(level, position());
        belfry.lower(level); // the mirrors sink, and every clouded block shatters
    }

    /** Dissonant's Discord: the heart is split three ways. */
    public boolean discord() {
        return heart.discord().split();
    }

    // ---- what the fight (slice 2) calls ----

    /** Bell {@code n} starts or stops singing; starting plays its aim on every client and its hitbox. */
    void sing(int n, boolean on) {
        byte mask = entityData.get(SINGING);
        entityData.set(SINGING, (byte) (on ? mask | 1 << n : mask & ~(1 << n)));
        if (on) act(Bellwise.HYMN_AIM, n);
    }

    /** A returned beam cracks bell {@code n}; {@code silence} shatters it for the rest of the fight. */
    void crack(int n, boolean silence) {
        act(Bellwise.CRACK, n);
        if (silence) parts().shatter(PrismChoirRig.bell(n), false);
    }

    /** Unvoiced, or voiced again by the Rising Chord. */
    void unvoice(boolean on) {
        entityData.set(UNVOICED, on);
        act(on ? Act.UNVOICED : Act.RISING_CHORD);
    }

    /** Plays one of its clips everywhere: on every client by its event, and on its hitboxes here. */
    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    void act(Bellwise kind, int bell) {
        level().broadcastEntityEvent(this, kind.event(bell));
        parts().play(kind.clip(bell));
    }

    // ---- its fight ----

    /** Hung over the tuning stone: nothing pushes it, it never falls. */
    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    public boolean causeFallDamage(float distance, float multiplier, DamageSource source) {
        return false;
    }

    @Override
    public void knockback(double strength, double x, double z) {
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level)) return;
        // Called by a fork in a tuning stone, it hangs over the stone and the Belfry's floor is what the stone stands on,
        // whatever is built over it; called any other way, it finds the floor under where it is.
        if (anchor == null) {
            anchor = stone != null ? new Vec3(stone.getX() + 0.5, stone.getY() + 1.0 + PrismChoirRig.ALOFT, stone.getZ() + 0.5)
                    : aloft(position());
        }
        if (floorY == Integer.MIN_VALUE) floorY = stone != null ? stone.getY() - 1 : floor(anchor);
        if (position().distanceToSqr(anchor) > 1.0E-4) setPos(anchor); // anchored: it never drifts off its stone
        setDeltaMovement(Vec3.ZERO);
        if (reelLeft > 0) reelLeft--;
        if (revealing()) return;
        if (!belfry.raised() && floorY != Integer.MIN_VALUE) belfry.raise(level, anchor, floorY);
        belfry.tick(level);
        if (leash(level)) return;
        phases();
        if (phase() >= 3 && !heartFree() && !song.octave().running() && !song.octave().done()) {
            song.octave().start(level); // loaded mid-Octave: it begins again
        }
        List<Player> fighters = level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(FIGHT, 12.0, FIGHT),
                p -> !p.isSpectator() && !p.isCreative() && p.isAlive());
        if (heartFree()) heart.tick(level, fighters);
        else song.tick(level, fighters);
    }

    /** Nobody near for {@link #ALONE_TICKS}: it rises out of the oculus and the Belfry lowers. True when it went. */
    private boolean leash(ServerLevel level) {
        boolean near = !level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(LEASH),
                p -> !p.isSpectator() && p.isAlive()).isEmpty();
        alone = near ? 0 : alone + 1;
        if (alone < ALONE_TICKS) return false;
        endFight(level);
        if (stone != null) TuningStoneBlock.giveBack(level, stone); // the fork comes back, and the stone rests
        BossSound.play(level, position(), PrismChoirRig.S_DESCEND, 3.0F, 1.4F);
        discard();
        return true;
    }

    /** Damage taken by voice (plan § Attacks): voiced, 30% plus 5% a silenced bell (at most 70%); unvoiced or
     * reeling, 150%; the bare heart, 100%. */
    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide || source.is(net.minecraft.tags.DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return super.hurt(source, amount);
        }
        if (heart.discord().split() && level() instanceof ServerLevel level) {
            // Split three ways: the blow lands on one shard, whole if it is lit and a fifth if not.
            Vec3 from = source.getEntity() != null ? source.getEntity().position() : source.getSourcePosition();
            float share = heart.discord().aim(from);
            float before = getHealth();
            boolean landed = super.hurt(source, amount * share);
            if (landed) heart.discord().took(level, before - getHealth());
            return landed;
        }
        float scale;
        if (reelLeft > 0 || (!heartFree() && unvoiced())) scale = 1.5F;
        else if (heartFree()) scale = 1.0F;
        else scale = Math.min(0.70F, 0.30F + 0.05F * song.silencedCount());
        return super.hurt(source, amount * scale);
    }

    /** The Flare washes {@code player}'s sight white: the event goes to them alone. */
    void wash(net.minecraft.server.level.ServerPlayer player) {
        player.connection.send(new net.minecraft.network.protocol.game.ClientboundEntityEventPacket(this, WASH));
    }

    /** It reels {@code ticks}: it starts nothing and takes 150%. */
    void reelFor(int ticks) {
        reelLeft = Math.max(reelLeft, ticks);
        reel(ticks);
    }

    /** The Octave's end: the hoop breaks and the heart hangs free; {@code stun} ticks of reel if every beam came home. */
    void breakHoop(int stun) {
        if (!(level() instanceof ServerLevel level)) return;
        act(Act.SHATTER);
        BossSound.play(level, position(), PrismChoirRig.S_SHATTER, 4.0F, 1.0F);
        entityData.set(HEART_FREE, true);
        entityData.set(UNVOICED, false);
        entityData.set(SINGING, (byte) 0);
        Vec3 at = position();
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), at.x, at.y + 1.5, at.z, 80, 3.5, 0.6, 3.5, 0.15);
        BossImpact.shake(level, at, 32.0, 0.5F, 20);
        if (stun > 0) reelFor(stun);
    }

    private void phases() {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= CHOIR) setPhase(2);
        else if (phase() < 3 && share <= OCTAVE) setPhase(3);
        else if (phase() == 3 && heartFree() && share <= PrismChoirDiscord.AT && !windingUp()
                && level().getServer() != null && Resonance.dissonant(level().getServer())) setPhase(4);
    }

    /**
     * Phase 2, the Ring Remembers: the bells turn over and toll once in the Tolling Ring's voice, and the rim mirrors
     * rise. Phase 3: the Octave ({@link PrismChoirOctave}), whose cascade breaks the hoop ({@link #breakHoop}).
     */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        entityData.set(SINGING, (byte) 0);
        if (to == 2) {
            beams.stopAll(level);
            act(Act.INVERT);
            windup(PrismChoirRig.INVERT_TICKS, () -> {});
            BossSound.play(level, position(), PrismChoirRig.S_TOLL, 4.0F, 0.5F);
            belfry.raiseRim(level); // the rim mirrors grind up and every shard shatters
            return;
        }
        if (to == 4) {
            // Dissonant's Discord: the heart cracks along its band into three shards that drift apart.
            beams.stopAll(level);
            act(Act.SPLIT);
            windup(PrismChoirDiscord.SPLIT_TICKS, () -> {});
            BossSound.play(level, position(), PrismChoirRig.S_SPLIT, 4.0F, 1.0F);
            heart.discord().start(level);
            return;
        }
        EchoBellEntity.dropAll(level, position()); // the clinging echo bells drop off as the Octave begins
        song.octave().start(level); // the Octave: its cascade breaks the hoop (breakHoop)
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_SHARD), at.x, at.y, at.z, 24, 0.5, 0.6, 0.5, 0.12);
        level.sendParticles(PrismChoirRig.fx(PrismChoirRig.P_GLINT), at.x, at.y, at.z, 10, 0.4, 0.4, 0.4, 0.05);
        if (PrismChoirRig.BELLS.contains(zone)) act(Act.STAGGER); // a bell gone: the ring lurches and rights itself
    }

    /** The top of the first solid floor under {@code at} (searched 24 blocks down), as a block y. */
    private int floor(Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        for (int i = 0; i < 24; i++, pos.move(0, -1, 0)) {
            if (!level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) return pos.getY();
        }
        return BlockPos.containing(at).getY() - 5;
    }

    /** Where it hangs: {@code at}, lifted so its lowest point is {@link PrismChoirRig#ALOFT} blocks over the first
     * solid floor below (searched 16 blocks down), as its clips are drawn; never lowered. */
    private Vec3 aloft(Vec3 at) {
        BlockPos.MutableBlockPos pos = BlockPos.containing(at).mutable();
        for (int i = 0; i < 16; i++, pos.move(0, -1, 0)) {
            if (!level().getBlockState(pos).getCollisionShape(level(), pos).isEmpty()) {
                double floor = pos.getY() + level().getBlockState(pos).getCollisionShape(level(), pos).max(Direction.Axis.Y);
                return new Vec3(at.x, Math.max(at.y, floor + PrismChoirRig.ALOFT), at.z);
            }
        }
        return at;
    }

    /** The reveal: it comes down through the oculus, the bells turning upright one by one. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.DESCEND);
        if (level() instanceof ServerLevel level) BossSound.play(level, position(), PrismChoirRig.S_DESCEND, 4.0F, 1.0F);
        if (ticks < PrismChoirRig.DESCEND_TICKS) windup(PrismChoirRig.DESCEND_TICKS, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.DESCEND.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            beams.stopAll(server);
            EchoBellEntity.dropAll(server, position());
            belfry.lower(server);
            if (stone != null) TuningStoneBlock.spend(server, stone); // the fork is spent only on a kill
            BossSound.play(server, position(), PrismChoirRig.S_DEATH, 4.0F, 1.0F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.prism_choir.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return PrismChoirRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (id == WASH) {
            if (level().isClientSide) washHook.run();
            return;
        }
        if (!PrismChoirRig.play(this, id)) super.handleEntityEvent(id);
    }

    /** The hoop is 7.25 blocks across. */
    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(4.0, 2.0, 4.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (anchor != null) {
            tag.putDouble("AnchorX", anchor.x);
            tag.putDouble("AnchorY", anchor.y);
            tag.putDouble("AnchorZ", anchor.z);
        }
        tag.putBoolean("HeartFree", heartFree());
        tag.putInt("FloorY", floorY);
        belfry.save(tag);
        song.save(tag);
        heart.discord().save(tag);
        if (stone != null) tag.putLong("Stone", stone.asLong());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.contains("AnchorX")) anchor = new Vec3(tag.getDouble("AnchorX"), tag.getDouble("AnchorY"), tag.getDouble("AnchorZ"));
        entityData.set(HEART_FREE, tag.getBoolean("HeartFree"));
        if (tag.contains("FloorY")) floorY = tag.getInt("FloorY");
        belfry.load(tag);
        song.load(tag);
        heart.discord().load(tag);
        stone = tag.contains("Stone") ? BlockPos.of(tag.getLong("Stone")) : null;
        setNoGravity(true);
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        PrismChoirRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
