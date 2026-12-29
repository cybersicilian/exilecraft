package com.cybersicilian.exile_legends.emporium;

import com.cybersicilian.exile_core.cue.Talker;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The night shift, the day shift, and parts of the previous shift. Has no merchant inventory. */
public final class Meatboy extends PathfinderMob implements Talker {
    Meatboy(EntityType<? extends Meatboy> type, Level level) {
        super(type,level);
        setPersistenceRequired();
    }

    static AttributeSupplier.Builder attributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH,40).add(Attributes.MOVEMENT_SPEED,0);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(1,new LookAtPlayerGoal(this,Player.class,7F));
    }

    long visitSeed() {
        var visit = EmporiumData.get(((ServerLevel)level()).getServer()).visit;
        return visit == null ? 0 : visit.seed;
    }

    boolean current(ServerPlayer p) {
        return p.level()==level() && EmporiumRoom.inside(level()) && isAlive() && p.isAlive() && !p.isSpectator()
                && MeatLabRoom.LAB.contains(position()) && MeatLabRoom.LAB.contains(p.position()) && visitSeed()!=0;
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand==InteractionHand.MAIN_HAND && player instanceof ServerPlayer p && current(p)) MeatLab.open(this,p,0);
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override public void choose(ServerPlayer p, String id) {
        if (current(p)) MeatLab.answer(this,p,id);
    }

    @Override public boolean isPushable() { return false; }
    @Override public boolean isInvulnerableTo(DamageSource source) { return EmporiumRoom.inside(level()) || super.isInvulnerableTo(source); }
    @Override public boolean hurt(DamageSource source, float amount) {
        if (!EmporiumRoom.inside(level())) return super.hurt(source,amount);
        if (source.getEntity() instanceof ServerPlayer p) ShopWards.story(p,blockPosition());
        return false;
    }
}
