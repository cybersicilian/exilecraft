package com.cybersicilian.exile_frontier.boss.dreadlich;

import com.cybersicilian.exile_frontier.boss.fx.BossSound;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * A wraith of the Roll Call (docs/bosses/28-dread-lich.md § The memorable moment, § Adds; #3201): one pours out of
 * each grave as its lid slams open and drifts to the Lich. One that reaches him heals him 1%; shut its lid and it is
 * drawn back in. It has no blow and takes none: the only answer to it is its lid. Drawn as a trail of cold wisps until
 * its small box model is made.
 */
public class DreadWraithEntity extends Entity {
    /** Blocks a tick: a corner grave's wraith takes about seven seconds to reach the court's middle. */
    static final double SPEED = 0.08;
    static final String S_WRAITH = "entity.dread_lich.wraith";

    private @Nullable DreadLichEntity lich;
    private int grave = -1;

    public DreadWraithEntity(EntityType<? extends DreadWraithEntity> type, Level level) {
        super(type, level);
        noPhysics = true;
        setNoGravity(true);
    }

    /** A wraith out of grave {@code grave}, bound for {@code lich}. */
    static DreadWraithEntity pour(ServerLevel level, DreadLichEntity lich, int grave, Vec3 from) {
        DreadWraithEntity w = new DreadWraithEntity(DreadLichRegistry.DREAD_WRAITH.get(), level);
        w.lich = lich;
        w.grave = grave;
        w.setPos(from.x, from.y + 0.5, from.z);
        level.addFreshEntity(w);
        BossSound.play(level, from, S_WRAITH, 1.5F, GraveLidBlock.creak(net.minecraft.core.BlockPos.containing(from)));
        return w;
    }

    int grave() {
        return grave;
    }

    /** Its lid shut: it is drawn back into its grave. */
    void drawBack(ServerLevel level, Vec3 to) {
        Vec3 at = position();
        for (int k = 0; k <= 8; k++) {
            Vec3 p = at.lerp(to, k / 8.0);
            level.sendParticles(DreadLichRig.fx(DreadLichRig.P_WISP), p.x, p.y, p.z, 2, 0.1, 0.1, 0.1, 0.0);
        }
        discard();
    }

    @Override
    public void tick() {
        super.tick();
        if (!(level() instanceof ServerLevel level)) return;
        if (lich == null || !lich.isAlive()) {
            discard();
            return;
        }
        Vec3 to = lich.position().add(0.0, 2.5, 0.0), step = to.subtract(position());
        if (step.length() <= Math.max(SPEED, 1.0)) {
            lich.wraithHome(level, this);
            discard();
            return;
        }
        setPos(position().add(step.normalize().scale(SPEED)));
        if (tickCount % 2 == 0) {
            level.sendParticles(DreadLichRig.fx(DreadLichRig.P_WISP), getX(), getY(), getZ(), 2, 0.15, 0.25, 0.15, 0.0);
        }
    }

    @Override
    public boolean hurt(DamageSource source, float amount) {
        return false;
    }

    @Override
    public boolean isPickable() {
        return false;
    }

    @Override
    public boolean shouldBeSaved() {
        return false;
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
