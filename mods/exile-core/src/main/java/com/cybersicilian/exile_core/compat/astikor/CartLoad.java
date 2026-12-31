package com.cybersicilian.exile_core.compat.astikor;

/**
 * A goods cart's load as a share of what it carries, 0 to 1, kept in the entity's synced data so the client draws the
 * pile to match (mixin on AbstractCargoCart, {@link CargoHolds}). Astikor's own cargo only names four kinds of goods.
 */
public interface CartLoad {
    float exile$load();

    void exile$setLoad(float share);

    /** Drawn vehicles settle the ground already covered before the cargo changes weight. */
    interface Travel {
        void exile$settleHaul();
    }
}
