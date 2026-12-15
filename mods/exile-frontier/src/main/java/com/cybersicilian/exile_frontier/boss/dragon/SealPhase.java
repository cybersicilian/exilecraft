package com.cybersicilian.exile_frontier.boss.dragon;

import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.entity.boss.enderdragon.phases.AbstractDragonPhaseInstance;
import net.minecraft.world.entity.boss.enderdragon.phases.EnderDragonPhase;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

/**
 * The one phase the Seal's dragon is ever in (docs/bosses/11-ender-dragon.md § Build plan): vanilla's own flight, with
 * where it flies decided by {@link DragonSeal} instead of vanilla's holding pattern, strafes and landings. With no
 * target it hangs where it is, and the fight sets its place itself (the coil, the crash, the grounding, a stoop's
 * dive). It never counts as sitting, so arrows are not turned aside and vanilla's quarter-health take-off is never
 * tripped. Made on both sides: a client knows a dragon's phase by its number.
 */
public class SealPhase extends AbstractDragonPhaseInstance {
    private @Nullable Vec3 target;
    private float speed = 0.6F;

    public SealPhase(EnderDragon dragon) {
        super(dragon);
    }

    /** Flies it toward {@code to} (null: hang in place), climbing or falling at up to {@code speed}. */
    public void fly(@Nullable Vec3 to, float speed) {
        this.target = to;
        this.speed = speed;
    }

    @Override
    public @Nullable Vec3 getFlyTargetLocation() {
        return target;
    }

    @Override
    public float getFlySpeed() {
        return speed;
    }

    @Override
    public EnderDragonPhase<SealPhase> getPhase() {
        return DragonRegistry.SEAL_PHASE;
    }
}
