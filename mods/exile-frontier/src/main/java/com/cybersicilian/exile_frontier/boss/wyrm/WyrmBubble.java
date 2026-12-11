package com.cybersicilian.exile_frontier.boss.wyrm;

import com.cybersicilian.exile_frontier.boss.wyrm.CrucibleWyrmEntity.Blow;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A blown bubble of molten glass (docs/bosses/17-crucible-wyrm.md § Phase 2, Blown Bubble; #3145): three blocks
 * across, it floats at one player at {@link #SPEED} blocks a tick and bursts after {@link #LIFE} ticks or on touching
 * anyone, {@link #BURST} blocks round (20%). Any hit pops it early, where it is: shoot it before it reaches you.
 * Drawn in particles until its own model; never saved.
 */
public class WyrmBubble extends Entity {
    static final double SPEED = 0.15, BURST = 4.0, TOUCH = 1.8;
    static final int LIFE = 120;
    static final float WEIGHT = 0.67F;

    private @Nullable UUID wyrm, target;

    public WyrmBubble(EntityType<? extends WyrmBubble> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    static void blow(ServerLevel level, CrucibleWyrmEntity wyrm, Vec3 from, Player target) {
        WyrmBubble b = FrontierRegistries.WYRM_BUBBLE.get().create(level);
        if (b == null) return;
        b.wyrm = wyrm.getUUID();
        b.target = target.getUUID();
        b.moveTo(from);
        level.addFreshEntity(b);
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel server)) return;
        Player p = target == null ? null : server.getPlayerByUUID(target);
        if (p != null && p.isAlive()) {
            Vec3 to = p.position().add(0.0, 1.0, 0.0).subtract(position());
            double len = to.length();
            setDeltaMovement(len < 1.0E-3 ? Vec3.ZERO : to.scale(Math.min(SPEED, len) / len));
        }
        setPos(position().add(getDeltaMovement()));
        if (tickCount % 2 == 0) {
            server.sendParticles(WyrmRig.fx(WyrmRig.P_EMBER), getX(), getY(), getZ(), 6, 1.0, 1.0, 1.0, 0.0);
        }
        boolean touched = !server.getEntitiesOfClass(Player.class, getBoundingBox().inflate(TOUCH - 1.5),
                pl -> pl.isAlive() && !pl.isSpectator()).isEmpty();
        if (touched || tickCount >= LIFE) burst(server);
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        if (level() instanceof ServerLevel server && !isRemoved()) burst(server); // any hit pops it where it is
        return true;
    }

    @Override
    public boolean isPickable() {
        return true;
    }

    private void burst(ServerLevel level) {
        if (isRemoved()) return;
        level.sendParticles(WyrmRig.fx(WyrmRig.P_SPLASH), getX(), getY(), getZ(), 60, 2.0, 2.0, 2.0, 0.3);
        level.playSound(null, getX(), getY(), getZ(), SoundEvents.GLASS_BREAK, SoundSource.HOSTILE, 2.0F, 0.7F);
        Entity owner = wyrm == null ? null : level.getEntity(wyrm);
        if (owner instanceof CrucibleWyrmEntity w) {
            for (Player p : level.getEntitiesOfClass(Player.class, getBoundingBox().inflate(BURST))) {
                if (p.distanceTo(this) <= BURST) w.strike(p, Blow.BUBBLE, WEIGHT, 0.0);
            }
        }
        discard();
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
    }
}
