package com.cybersicilian.terramity.entity.boss;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.MoveControl;

/**
 * Vanilla movement with a heavy turn (Terramity's {@code SlowRotMoveControl}): walking, the body swings toward its
 * goal 5° a tick at first, gathering up to 10° as it keeps moving, and the extra ebbs away while it stands. A big
 * boss can be outflanked.
 */
public class SlowTurnMoveControl extends MoveControl {
    private float extra;

    public SlowTurnMoveControl(Mob mob) {
        super(mob);
    }

    @Override
    public void tick() {
        extra = operation == Operation.MOVE_TO ? Math.min(1F, extra + 0.1F) : Math.max(0F, extra - 0.03F);
        super.tick();
    }

    @Override
    protected float rotlerp(float from, float to, float maxChange) {
        return super.rotlerp(from, to, Math.min(maxChange, 5F + extra * 5F));
    }
}
