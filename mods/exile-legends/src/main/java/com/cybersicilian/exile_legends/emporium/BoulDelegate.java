package com.cybersicilian.exile_legends.emporium;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** A non-saving stage actor. In particular, no inherited trade, greeting or ban. */
final class BoulDelegate extends RhevBoulEntity {
    private static final EntityDataAccessor<Integer> BEAT =
            SynchedEntityData.defineId(BoulDelegate.class, EntityDataSerializers.INT);
    BoulDelegate(EntityType<? extends BoulDelegate> type, Level level) {
        super(type, level);
        setNoAi(true);
        setSilent(true);
        setNoGravity(true);
        noPhysics = true;
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(BEAT, -1);
    }

    int beat() { return entityData.get(BEAT); }
    void beat(int index) { entityData.set(BEAT, index); }
    boolean frozen() { return beat() >= HouseRules.beat(HouseRules.FREEZE); }
    @Override public boolean hurt(DamageSource source, float amount) { return false; }
    @Override public boolean isPickable() { return false; }
    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) { return InteractionResult.FAIL; }
}
