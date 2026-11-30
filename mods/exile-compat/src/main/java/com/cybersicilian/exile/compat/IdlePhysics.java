package com.cybersicilian.exile.compat;

/** When a physics world has nothing to simulate, so stepping it is pure cost (#203). No Minecraft or Sable types. */
public final class IdlePhysics {
    private IdlePhysics() {
    }

    /** True when there is no rigid body to move: no sub-level, no free physics object and none waiting to wake. */
    public static boolean idle(int subLevels, int physicsObjects) {
        return subLevels == 0 && physicsObjects == 0;
    }
}
