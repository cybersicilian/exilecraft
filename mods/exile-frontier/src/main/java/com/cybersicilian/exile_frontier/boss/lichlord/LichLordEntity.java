package com.cybersicilian.exile_frontier.boss.lichlord;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.boss.BossArena;
import com.cybersicilian.exile_frontier.boss.BossImpact;
import com.cybersicilian.exile_frontier.boss.GroundTell;
import com.cybersicilian.exile_frontier.boss.Resonance;
import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import com.cybersicilian.exile_frontier.boss.lichlord.LichLordRig.Act;
import com.cybersicilian.exile_frontier.boss.parts.BossParts;
import com.cybersicilian.exile_frontier.boss.parts.PartedBoss;
import com.cybersicilian.exile_frontier.foundry.FoundryData;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.BossEvent;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;
import software.bernie.geckolib.animatable.GeoEntity;
import software.bernie.geckolib.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

/**
 * The Lich Lord, Unmourned King (docs/bosses/33-lich-lord.md): an Act 6 side boss, lord of the Fortress of Solitude.
 * His verb is the group's: <b>never stand alone</b>. Every blow of his is halved on a player who is Kept
 * ({@link Company}: something on their side within five blocks), and each player who is Alone on his court heals him
 * ({@link #HEED} of his health a second each).
 *
 * <p>Phases: the Audience (to {@link #EXILE}); the Exile (the cuirass cracks off and bares the phylactery, Banish
 * begins, and every lieutenant still alive answers, {@link Lieutenant#muster}; to {@link #SOLITUDE}); the Solitude
 * (the asking hand breaks, which ends Grasp; the set piece, {@link #beginSolitude}; Banish marks two); Dissonant's
 * fourth at {@link #DISSONANT} (No Company But Mine: for {@link #NO_COMPANY} ticks only players and prisoners keep
 * you). While anyone is banished he is Unanswered and takes half; found in the Solitude he is Bereft and takes double.
 * Attacks in {@link LichLordAttacks}; his rig, a stand-in on the Dread Lich's model, in {@link LichLordRig}; his
 * finisher, Forgotten ({@link LichLordFinisher}), is broken by anyone on the held player's side stepping close.
 *
 * <p>A lieutenant's Signet in the throne calls him onto the Pale Court ({@link PaleCourt#call}); the boss call or a
 * spawn egg brings him where it is used, with no court: there Banish throws its player clear of him and nothing is
 * recalled.
 */
public class LichLordEntity extends PartedBoss implements GeoEntity {
    public static final String FLAG = "boss/lich_lord";
    static final float EXILE = 0.65F, SOLITUDE = 0.30F, DISSONANT = 0.15F;
    static final float HEED = 0.005F, UNANSWERED = 0.5F, BEREFT_HIT = 2.0F, KEPT = 0.5F;
    static final float SOLITUDE_BLOW = 30.0F, SOLITUDE_HEAL = 0.05F, RECALL_COST = 0.25F;
    /** Attack damage is a fifth of an on-band player's health; a blow's figure is its share in percent. */
    static final float UNIT = 20.0F;
    /** Hollow's seal forms round wherever he first takes a target, and must still hold the oubliette islet inside it. */
    static final double LEASH = PaleCourt.RADIUS + 2.0, SEAL = PaleCourt.RADIUS * 2.0 + PaleCourt.ISLET + 8.0, PRESENT = PaleCourt.PRESENT;
    static final int RESET = 300, SOLITUDE_TICKS = 240, FOUND_BEREFT = 40, MOST_BEREFT = 160, NO_COMPANY = 160,
            RECALL_EVERY = 200, ISLET_BRIDGE_TICKS = 200, NIGHT = 120;
    static final double FOUND_WITHIN = 2.0, FETCHED_WITHIN = 5.0;
    private static final float TURN = 6.0F;
    private static final double APPROACH = 8.0;

    enum Blow {
        LANCE, SUNDER, GRASP, BANISH, SOLITUDE, MASS_GRAVE;

        final ResourceKey<DamageType> type = ResourceKey.create(Registries.DAMAGE_TYPE,
                ExileFrontier.id("lich_lord_" + name().toLowerCase(Locale.ROOT)));
    }

    private final AnimatableInstanceCache geoCache = GeckoLibUtil.createInstanceCache(this);
    private final BossArena arena = new BossArena(LEASH);
    private final LichLordAttacks attacks = new LichLordAttacks(this);
    /** The Pale Court he was called onto: its middle tile, the way the throne faces, and the throne. Null off a court. */
    private @Nullable BlockPos court;
    private Direction facing = Direction.SOUTH;
    private @Nullable BlockPos throne;
    private int empty;
    private int bereft;
    /** The Solitude running: ticks into it, or -1; who has been found; the Bereft it has earned. */
    private int solitude = -1;
    private final Set<UUID> found = new HashSet<>();
    private int bereftEarned;
    private boolean solitudeDone;
    private boolean mustered;
    private int noCompany;
    private int night;
    private final Set<UUID> banished = new HashSet<>();
    /** The oubliette's bridge growing: ticks into it, or -1. */
    private int isletBridge = -1;
    private final Map<UUID, Long> recalled = new HashMap<>();
    private final Set<UUID> fought = new HashSet<>();

    public LichLordEntity(EntityType<? extends LichLordEntity> type, Level level) {
        super(type, level, BossEvent.BossBarColor.PURPLE, BossEvent.BossBarOverlay.NOTCHED_10, SEAL);
    }

    /** Level 52, an Act 6 side boss above the Dread Lich. Attack damage is {@link #UNIT} percent, his blows' unit. */
    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 3200.0)
                .add(Attributes.ARMOR, 12.0)
                .add(Attributes.ARMOR_TOUGHNESS, 4.0)
                .add(Attributes.ATTACK_DAMAGE, 18.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0)
                .add(Attributes.MOVEMENT_SPEED, 0.16)
                .add(Attributes.FOLLOW_RANGE, 48.0)
                .add(Attributes.STEP_HEIGHT, 1.0);
    }

    @Override
    protected BossParts.Spec partSpec() {
        return LichLordRig.PARTS;
    }

    @Override
    protected void registerGoals() {
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, false));
    }

    /** Called onto a Pale Court: its middle tile, the throne's facing and the throne. */
    void hold(BlockPos court, Direction facing, BlockPos throne) {
        this.court = court;
        this.facing = facing;
        this.throne = throne;
        arena.setCentre(court.above());
    }

    public void setCentre(BlockPos centre) {
        arena.setCentre(centre);
    }

    // ---- what his attacks ask ----

    boolean busy() {
        return windingUp() || solitude >= 0 || bereft > 0;
    }

    @Nullable BlockPos court() {
        return court;
    }

    Direction facing() {
        return facing;
    }

    boolean night() {
        return night > 0;
    }

    void beginNight() {
        night = NIGHT;
    }

    /** Whether {@code p} is Kept: under No Company But Mine only players and prisoners count. */
    boolean kept(Player p) {
        return Company.kept(p, Company.REACH, noCompany > 0);
    }

    /** The players here, the most alone first: the Alone before the Kept, and among each the farthest from anyone. */
    List<Player> mostAlone() {
        List<Player> all = players(PRESENT);
        Map<Player, Double> apart = new HashMap<>();
        for (Player p : all) {
            double nearest = 64.0;
            for (Player o : all) if (o != p) nearest = Math.min(nearest, o.distanceTo(p));
            apart.put(p, (kept(p) ? 0.0 : 1000.0) + nearest);
        }
        all.sort(Comparator.comparingDouble((Player p) -> -apart.get(p)));
        return all;
    }

    void face(Vec3 at) {
        double dx = at.x - getX(), dz = at.z - getZ();
        if (dx * dx + dz * dz < 1.0E-4) return;
        float yaw = (float) (Mth.atan2(dz, dx) * Mth.RAD_TO_DEG) - 90.0F;
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
    }

    /** The sceptre's head, where the Pale Lance leaves him. */
    Vec3 sceptreAt() {
        Vec3 right = Vec3.directionFromRotation(0.0F, getYRot() + 90.0F);
        return position().add(right.scale(1.0)).add(Vec3.directionFromRotation(0.0F, getYRot()).scale(0.6)).add(0.0, 5.3 * LichLordRig.SCALE, 0.0);
    }

    void windUp(int ticks, @Nullable GroundTell mark, Runnable land) {
        windup(ticks, mark, land);
    }

    void act(Act act) {
        level().broadcastEntityEvent(this, act.event);
        parts().play(act.clip);
    }

    List<Player> players(double radius) {
        return new ArrayList<>(level().getEntitiesOfClass(Player.class, getBoundingBox().inflate(radius, 16.0, radius),
                p -> p.isAlive() && !p.isSpectator() && !p.isCreative()));
    }

    /** A blow of {@code share} percent of an on-band player's health; half on a Kept player. Whether it landed. */
    boolean strike(LivingEntity victim, Blow blow, float share, Vec3 away, double strength) {
        float weight = share / UNIT;
        if (victim instanceof Player p && kept(p)) weight *= KEPT;
        DamageSource source = new DamageSource(level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(blow.type), this);
        if (!victim.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * weight)) return false;
        Vec3 flat = new Vec3(away.x, 0.0, away.z);
        if (strength > 0.0 && flat.lengthSqr() > 1.0E-4) {
            victim.knockback(strength, -flat.x, -flat.z);
            victim.hurtMarked = true;
        }
        return true;
    }

    // ---- Banish ----

    boolean banishedAny() {
        return !banished.isEmpty();
    }

    boolean isBanished(Player p) {
        return banished.contains(p.getUUID());
    }

    /** Throws {@code p} to the oubliette (off a court: 20 blocks clear of him) and leaves him Unanswered. */
    void banish(ServerLevel level, Player p) {
        Vec3 to;
        if (court != null) {
            to = Vec3.atBottomCenterOf(PaleCourt.islet(court, facing).above());
            if (isletBridge < 0) isletBridge = 0;
        } else {
            Vec3 out = p.position().subtract(position()).multiply(1.0, 0.0, 1.0);
            out = out.lengthSqr() < 1.0E-4 ? new Vec3(1.0, 0.0, 0.0) : out.normalize();
            to = position().add(out.scale(PaleCourt.ISLET)).add(0.0, 0.2, 0.0);
        }
        level.sendParticles(LichLordRig.CRIMSON, p.getX(), p.getY() + 1.0, p.getZ(), 24, 0.3, 0.8, 0.3, 0.0);
        p.teleportTo(to.x, to.y, to.z);
        p.fallDistance = 0.0F;
        banished.add(p.getUUID());
        BossSound.play(level, to, LichLordRig.S_BANISH, 3.0F, 1.0F);
    }

    /** Whether {@code p} is back from exile: on the court (off one: within 12 of him), or fetched by another player. */
    private boolean answered(Player p) {
        if (court != null) {
            double dx = p.getX() - (court.getX() + 0.5), dz = p.getZ() - (court.getZ() + 0.5);
            if (dx * dx + dz * dz <= (PaleCourt.RADIUS + 1.0) * (PaleCourt.RADIUS + 1.0) && p.getY() >= court.getY()) return true;
        } else if (p.distanceToSqr(this) <= 144.0) {
            return true;
        }
        for (Player o : players(PRESENT + PaleCourt.ISLET)) {
            if (o != p && !banished.contains(o.getUUID()) && o.distanceToSqr(p) <= FETCHED_WITHIN * FETCHED_WITHIN) return true;
        }
        return false;
    }

    private void tickBanished(ServerLevel level) {
        if (banished.isEmpty() && isletBridge < 0) return;
        for (Iterator<UUID> it = banished.iterator(); it.hasNext(); ) {
            Player p = level.getPlayerByUUID(it.next());
            if (p == null || !p.isAlive() || p.level() != level || answered(p)) it.remove();
        }
        if (court == null) return;
        List<BlockPos> bridge = PaleCourt.isletBridge(court, facing);
        if (banished.isEmpty()) { // everyone is answered: the oubliette's bridge falls away
            for (BlockPos tile : bridge) {
                if (level.getBlockState(tile).is(LichLordRegistry.COURT_RIB.get())) level.setBlock(tile, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
            }
            isletBridge = -1;
        } else if (isletBridge >= 0 && isletBridge <= ISLET_BRIDGE_TICKS) {
            int laid = bridge.size() * isletBridge / ISLET_BRIDGE_TICKS;
            for (int i = 0; i < laid; i++) {
                BlockPos tile = bridge.get(i);
                if (level.getBlockState(tile).isAir()) {
                    level.setBlock(tile, LichLordRegistry.COURT_RIB.get().defaultBlockState(), Block.UPDATE_CLIENTS);
                    level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), tile.getX() + 0.5, tile.getY() + 1.0, tile.getZ() + 0.5, 6, 0.3, 0.2, 0.3, 0.02);
                }
            }
            isletBridge++;
        }
    }

    // ---- blows on him ----

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level().isClientSide) return super.hurt(source, amount);
        if (solitude >= 0) return false; // the court is out: nothing falls, on either side
        if (!banished.isEmpty()) amount *= UNANSWERED;
        if (bereft > 0) amount *= BEREFT_HIT;
        return super.hurt(source, amount);
    }

    // ---- his fight ----

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (!(level() instanceof ServerLevel level) || revealing()) return;
        attacks.tickHazards(level);
        tickBanished(level);
        courtRules(level);
        if (noCompany > 0) noCompany--;
        if (night > 0) night--;
        ServerPlayer held = finisher().held();
        if (held != null && Company.kept(held, LichLordFinisher.FREES, false)) finisher().free();
        if (bereft > 0 && --bereft == 0) act(Act.RECOVER);
        if (solitude >= 0) {
            tickSolitude(level);
            return;
        }
        if (resetIfEmpty(level)) return;
        if (tickCount % 20 == 0) heed(level);
        if (busy()) return;
        phases(level);
        if (solitude >= 0) return;
        if (arena.pullHome(this)) return;
        LivingEntity target = getTarget();
        if (target != null && target.isAlive()) approach(target);
        attacks.tick(level);
    }

    private void approach(LivingEntity target) {
        float want = (float) (Mth.atan2(target.getZ() - getZ(), target.getX() - getX()) * Mth.RAD_TO_DEG) - 90.0F;
        float yaw = Mth.approachDegrees(getYRot(), want, TURN);
        setYRot(yaw);
        setYBodyRot(yaw);
        setYHeadRot(yaw);
        if (distanceTo(target) <= APPROACH) getNavigation().stop();
        else if (tickCount % 10 == 0) getNavigation().moveTo(target, 0.8);
    }

    /** Heed: each player Alone on his ground feeds him, and the ash streaming from them to him shows it. */
    private void heed(ServerLevel level) {
        int alone = 0;
        for (Player p : players(LEASH + 2.0)) {
            if (kept(p) || isBanished(p)) continue;
            alone++;
            Vec3 from = p.position().add(0.0, 1.0, 0.0), to = position().add(0.0, 3.0, 0.0);
            for (int i = 1; i <= 6; i++) {
                Vec3 at = from.lerp(to, i / 7.0);
                level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), at.x, at.y, at.z, 1, 0.05, 0.05, 0.05, 0.0);
            }
        }
        if (alone > 0 && getHealth() < getMaxHealth()) heal(getMaxHealth() * HEED * alone);
    }

    /** The court's own rules: who has fought here, and Recall for whoever leaves by the edge. */
    private void courtRules(ServerLevel level) {
        if (court == null || tickCount % 5 != 0) return;
        double cx = court.getX() + 0.5, cz = court.getZ() + 0.5;
        boolean hollow = Resonance.hollow(level.getServer());
        long now = level.getGameTime();
        for (ServerPlayer p : level.players()) {
            if (!p.isAlive() || p.isSpectator() || p.isCreative()) continue;
            double dx = p.getX() - cx, dz = p.getZ() - cz, flat = Math.sqrt(dx * dx + dz * dz);
            if (flat <= PaleCourt.RADIUS + 1.0 && p.getY() >= court.getY()) fought.add(p.getUUID());
            if (!fought.contains(p.getUUID()) || p.getY() >= court.getY() - 3.0 || flat > PaleCourt.RADIUS + PaleCourt.ISLET + 30.0) continue;
            Long last = recalled.get(p.getUUID());
            if (!hollow && last != null && now - last < RECALL_EVERY) continue; // fell again too soon: the drop is the drop
            recalled.put(p.getUUID(), now);
            double out = PaleCourt.RADIUS - 3.0, scale = flat < 1.0E-3 ? 0.0 : out / flat;
            p.teleportTo(cx + dx * scale, court.getY() + 1.0, cz + dz * scale);
            p.fallDistance = 0.0F;
            p.setDeltaMovement(Vec3.ZERO);
            p.hurtMarked = true;
            p.setHealth(Math.max(1.0F, p.getHealth() - p.getMaxHealth() * RECALL_COST));
            level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), p.getX(), p.getY() + 1.0, p.getZ(), 20, 0.3, 0.8, 0.3, 0.02);
            BossSound.play(level, p.position(), LichLordRig.S_BANISH, 2.0F, 1.4F);
        }
    }

    private void phases(ServerLevel level) {
        float share = getHealth() / getMaxHealth();
        if (phase() < 2 && share <= EXILE) {
            setPhase(2);
        } else if (phase() < 3 && share <= SOLITUDE) {
            setPhase(3);
            if (!solitudeDone) beginSolitude(level);
        } else if (phase() < 4 && share <= DISSONANT && Resonance.dissonant(level.getServer())) {
            setPhase(4);
        }
    }

    /** Each phase's beat: the Exile cracks the cuirass off and calls his lieutenants; the Solitude breaks the asking hand. */
    @Override
    protected void phaseBeat(int from, int to) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(LichLordRig.fx(LichLordRig.P_FIRE), getX(), getY() + 4.0, getZ(), 40, 0.8, 1.2, 0.8, 0.04);
        BossImpact.shake(level, position(), 28.0, 0.4F, 16);
        switch (to) {
            case 2 -> {
                if (!parts().broken(LichLordRig.CUIRASS)) parts().shatter(LichLordRig.CUIRASS, false);
                if (!mustered) {
                    mustered = true;
                    if (Lieutenant.muster(level, this, court != null ? court : blockPosition().below()) > 0) {
                        Cue.say(this, Component.translatable("exile_frontier.boss.lich_lord.muster"));
                    }
                }
            }
            case 3 -> {
                if (!parts().broken(LichLordRig.ASKING_HAND)) parts().shatter(LichLordRig.ASKING_HAND, false);
            }
            default -> {
                noCompany = NO_COMPANY; // No Company But Mine
                Cue.say(this, Component.translatable("exile_frontier.boss.lich_lord.no_company"));
                reel(30);
            }
        }
    }

    // ---- the Solitude ----

    /**
     * The Solitude, once, at {@link #SOLITUDE}: he kneels and the court goes out. Every player is blind and sees the
     * others, and the prisoners, only as far lights (they glow through the dark). For {@link #SOLITUDE_TICKS} ticks no
     * blow falls on anyone. A player who comes within {@link #FOUND_WITHIN} blocks of another, or of a prisoner, is
     * found: their dark lifts and he is Bereft {@link #FOUND_BEREFT} ticks longer (to {@link #MOST_BEREFT}). At the end
     * each player still alone takes {@link #SOLITUDE_BLOW} percent and heals him {@link #SOLITUDE_HEAL}. The gibbets
     * open as it starts, so a player who came alone has a light to walk to.
     */
    private void beginSolitude(ServerLevel level) {
        solitudeDone = true;
        dropBlows();
        attacks.clearWalls(level);
        solitude = 0;
        found.clear();
        bereftEarned = 0;
        act(Act.SOLITUDE);
        BossSound.play(level, position(), LichLordRig.S_SOLITUDE, 4.0F, 0.6F);
        if (court != null) {
            for (BlockPos gibbet : PaleCourt.gibbets(court)) GibbetBlock.release(level, gibbet, level.getBlockState(gibbet));
        } else if (level.getEntitiesOfClass(CourtPrisoner.class, getBoundingBox().inflate(PRESENT)).isEmpty()) {
            CourtPrisoner prisoner = LichLordRegistry.COURT_PRISONER.get().create(level);
            if (prisoner != null) {
                Vec3 at = position().add(Vec3.directionFromRotation(0.0F, getYRot() + 180.0F).scale(10.0));
                prisoner.moveTo(at.x, getY(), at.z, 0.0F, 0.0F);
                level.addFreshEntity(prisoner);
            }
        }
        for (Player p : players(PRESENT)) {
            p.addEffect(new MobEffectInstance(MobEffects.BLINDNESS, SOLITUDE_TICKS + 20, 0, false, false));
            p.addEffect(new MobEffectInstance(MobEffects.GLOWING, SOLITUDE_TICKS + 20, 0, false, false));
        }
        for (CourtPrisoner prisoner : level.getEntitiesOfClass(CourtPrisoner.class, getBoundingBox().inflate(PRESENT))) {
            prisoner.addEffect(new MobEffectInstance(MobEffects.GLOWING, SOLITUDE_TICKS + 20, 0, false, false));
        }
    }

    private void tickSolitude(ServerLevel level) {
        solitude++;
        List<Player> here = players(PRESENT);
        if (solitude % 5 == 0) {
            for (Player p : here) {
                if (found.contains(p.getUUID()) || !Company.kept(p, FOUND_WITHIN, true)) continue;
                found.add(p.getUUID());
                p.removeEffect(MobEffects.BLINDNESS);
                bereftEarned = Math.min(MOST_BEREFT, bereftEarned + FOUND_BEREFT);
                BossSound.play(level, p.position(), LichLordRig.S_FOUND, 2.0F, 1.2F);
                level.sendParticles(LichLordRig.fx(LichLordRig.P_FIRE), p.getX(), p.getY() + 1.0, p.getZ(), 16, 0.4, 0.6, 0.4, 0.02);
            }
        }
        boolean all = !here.isEmpty() && here.stream().allMatch(p -> found.contains(p.getUUID()));
        if (!all && solitude < SOLITUDE_TICKS) return;
        solitude = -1;
        for (Player p : here) {
            p.removeEffect(MobEffects.BLINDNESS);
            p.removeEffect(MobEffects.GLOWING);
            if (found.contains(p.getUUID())) continue;
            DamageSource source = new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE)
                    .getHolderOrThrow(Blow.SOLITUDE.type), this);
            p.hurt(source, (float) getAttributeValue(Attributes.ATTACK_DAMAGE) * SOLITUDE_BLOW / UNIT); // alone: never halved
            heal(getMaxHealth() * SOLITUDE_HEAL);
        }
        found.clear();
        if (bereftEarned > 0) {
            bereft = bereftEarned;
            act(Act.BEREFT);
            BossSound.play(level, position(), LichLordRig.S_BEREFT, 3.0F, 1.0F);
            BossImpact.shake(level, position(), 20.0, 0.5F, 14);
        } else {
            act(Act.RECOVER);
        }
    }

    private boolean resetIfEmpty(ServerLevel level) {
        empty = players(PRESENT).isEmpty() ? empty + 1 : 0;
        if (empty < RESET) return false;
        attacks.clearWalls(level);
        if (court != null) PaleCourt.sink(level, court); // the signet stays in the throne: a bare hand there calls him again
        discard();
        return true;
    }

    @Override
    protected void onPartBroken(String zone, Vec3 at, @Nullable DamageSource source) {
        if (!(level() instanceof ServerLevel level)) return;
        level.sendParticles(LichLordRig.fx(LichLordRig.P_ASH), at.x, at.y, at.z, 24, 0.4, 0.4, 0.4, 0.06);
        if (source != null && isAlive() && solitude < 0 && bereft <= 0) {
            dropBlows();
            act(Act.STAGGER);
            reel(LichLordRig.STAGGER_TICKS);
        }
        BossSound.play(level, at, LichLordRig.S_CRACK, 2.5F, LichLordRig.CROWN.equals(zone) ? 1.5F : 0.7F);
    }

    /** The reveal: he stands up over the rise clip. */
    @Override
    protected void onReveal(int ticks) {
        act(Act.RISE);
        if (level() instanceof ServerLevel level) BossSound.play(level, position(), LichLordRig.S_RISE, 3.0F, 0.7F);
        if (ticks < LichLordRig.RISE_TICKS) windup(LichLordRig.RISE_TICKS, null, () -> {});
    }

    @Override
    public boolean playSummon() {
        handleEntityEvent(Act.RISE.event);
        return true;
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (level() instanceof ServerLevel server) {
            attacks.clearWalls(server);
            banished.clear();
            if (throne != null) LichThroneBlock.spend(server, throne); // a kill spends the signet; the court stands
            for (Player p : players(PRESENT)) {
                p.removeEffect(MobEffects.BLINDNESS);
                p.removeEffect(MobEffects.DARKNESS);
            }
            BossSound.play(server, position(), LichLordRig.S_DEATH, 3.0F, 0.7F);
            FoundryData.get(server.getServer()).setFlag(FLAG);
            Resonance.bossFell(server.getServer());
            server.getServer().getPlayerList().broadcastSystemMessage(
                    Component.translatable("exile_frontier.boss.lich_lord.defeated"), false);
        }
    }

    @Override
    protected int deathTicks() {
        return LichLordRig.DEATH_TICKS;
    }

    @Override
    public void handleEntityEvent(byte id) {
        if (!LichLordRig.play(this, id)) super.handleEntityEvent(id);
    }

    @Override
    public AABB getBoundingBoxForCulling() {
        return getBoundingBox().inflate(2.0, 2.0, 2.0);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        arena.save(tag);
        if (court != null) tag.put("LordCourt", NbtUtils.writeBlockPos(court));
        if (throne != null) tag.put("LordThrone", NbtUtils.writeBlockPos(throne));
        tag.putInt("LordFacing", facing.get2DDataValue());
        tag.putBoolean("LordSolitudeDone", solitudeDone);
        tag.putBoolean("LordMustered", mustered);
        tag.putBoolean("LordMassGrave", attacks.learned());
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        arena.load(tag);
        court = NbtUtils.readBlockPos(tag, "LordCourt").orElse(null);
        throne = NbtUtils.readBlockPos(tag, "LordThrone").orElse(null);
        facing = Direction.from2DDataValue(tag.getInt("LordFacing"));
        solitudeDone = tag.getBoolean("LordSolitudeDone");
        mustered = tag.getBoolean("LordMustered");
        attacks.learn(tag.getBoolean("LordMassGrave"));
    }

    // ---- GameTests ----

    void solitudeForTest() {
        if (level() instanceof ServerLevel level) beginSolitude(level);
    }

    boolean inSolitude() {
        return solitude >= 0;
    }

    boolean bereft() {
        return bereft > 0;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        LichLordRig.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return geoCache;
    }
}
