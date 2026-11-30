package com.cybersicilian.exile_frontier.boss;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;

/**
 * The shared core of Frontier's bosses (#560, first slice): the synced phase (saved, at least 1), the boss bar
 * (darkened sky, titled with the Resonance mode, shown to whoever sees the boss, filled by health), Hollow's
 * {@link ArenaSeal}, the {@link AttackDirector} (tell cap, landing spacing, per-player grace, group scaling, #892),
 * and persistence (never despawns, no vanilla XP). Each boss keeps its own attacks, phases, death and drops;
 * BossArena and Telegraph join here as the plan in {@code docs/bosses/README.md} extracts them.
 */
public abstract class FrontierBoss extends Monster {
    protected static final EntityDataAccessor<Integer> PHASE =
            SynchedEntityData.defineId(FrontierBoss.class, EntityDataSerializers.INT);

    protected final ServerBossEvent bossEvent;
    /** Hollow seals the fight in (#183). */
    protected final ArenaSeal seal;
    /** The fairness rules its attacks ask first, and its group scaling (#892). */
    protected final AttackDirector director = new AttackDirector();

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
    }

    /** The boss bar, for tests. */
    ServerBossEvent bossBar() {
        return bossEvent;
    }

    public AttackDirector director() {
        return director;
    }

    public int phase() {
        return entityData.get(PHASE);
    }

    protected void setPhase(int phase) {
        entityData.set(PHASE, phase);
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        bossEvent.setProgress(getHealth() / getMaxHealth());
        seal.tick(this, Resonance.hollow(level().getServer()));
        director.tick(this);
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
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        setPhase(Math.max(1, tag.getInt("Phase")));
        if (hasCustomName()) {
            bossEvent.setName(Resonance.barName(this));
        }
    }
}
