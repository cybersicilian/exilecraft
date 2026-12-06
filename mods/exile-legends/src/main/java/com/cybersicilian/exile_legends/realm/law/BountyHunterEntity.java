package com.cybersicilian.exile_legends.realm.law;

import com.cybersicilian.exile.rules.crime.Heat;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.law.watch.Dungeon;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/**
 * A court's bounty hunter (docs/crime/realm.md): sent with a band after one outlaw of that court on open land. It
 * closes in and fights; its quarry can give up by using it, and a blow that would kill them takes them alive instead
 * ({@link Hunters}). It holds back while the quarry stands in a town (the watch has them there) and goes home when the
 * warrant is served or cleared, or the quarry stays out of reach long enough. Drawn like the road's travellers.
 */
public class BountyHunterEntity extends PathfinderMob implements Wearer {
    /** Ticks the band keeps after a quarry it cannot reach before it turns back: five minutes. */
    static final int GIVE_UP_TICKS = 6_000;
    /** How near the quarry must be for the band to count them in reach. */
    private static final double REACH = 96;
    /** How near the hunter is when it calls out whose court sent it. */
    private static final double HAIL = 16;

    @Nullable private UUID court;
    @Nullable private UUID quarry;
    private int lost;
    private boolean hailed;

    public BountyHunterEntity(EntityType<? extends BountyHunterEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.MOVEMENT_SPEED, 0.33)
                .add(Attributes.FOLLOW_RANGE, 48.0).add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.ARMOR, 4.0)
                .add(Attributes.KNOCKBACK_RESISTANCE, 0.2);
    }

    /** Sets this hunter on {@code quarry} (a character id) for {@code court}. */
    void hunt(UUID court, UUID quarry) {
        this.court = court;
        this.quarry = quarry;
    }

    @Nullable
    UUID court() {
        return court;
    }

    boolean hunts(UUID character) {
        return character.equals(quarry);
    }

    boolean hunts(Player p) {
        return quarry != null && Characters.is(p, quarry);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.15, true));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> e instanceof Player p && hunts(p) && !Hunters.inTown((ServerLevel) level(), p.blockPosition())));
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (tickCount % 20 != 0) return;
        ServerLevel level = (ServerLevel) level();
        Courts.Court c = court == null ? null : Hunters.court(court);
        if (c == null || quarry == null || Dungeon.serving(level.getServer(), quarry)
                || Law.warrant(level, c.id(), quarry) < Heat.OUTLAW) {
            discard();   // taken, served, cleared, or a court this server no longer knows: the band goes home
            return;
        }
        ServerPlayer p = Characters.awake(level.getServer(), quarry);
        boolean near = p != null && p.level() == level && p.distanceToSqr(this) < REACH * REACH;
        if (near && Hunters.inTown(level, p.blockPosition())) {
            setTarget(null);
            near = false;
        }
        if (near && getTarget() == null) getNavigation().moveTo(p, 1.0);
        if (near && !hailed && p.distanceToSqr(this) < HAIL * HAIL) {
            hailed = true;
            Cue.say(this, Component.translatable("exile_legends.hunter.found", c.name()));
        }
        lost = near ? 0 : lost + 20;
        if (lost >= GIVE_UP_TICKS) {
            Cue.say(this, Component.translatable("exile_legends.hunter.lost"));
            discard();
        }
    }

    /** The quarry gives themself up by using a hunter: off to the court's dungeon. */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;   // the server decides
        if (hand != InteractionHand.MAIN_HAND || !hunts(sp)) return InteractionResult.PASS;
        return Hunters.take(sp, this) ? InteractionResult.SUCCESS : InteractionResult.PASS;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;   // the band turns back on its own
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    @Override
    public String outfit() {
        return "bounty_hunter";
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (court != null) tag.putUUID("Court", court);
        if (quarry != null) tag.putUUID("Quarry", quarry);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        court = tag.hasUUID("Court") ? tag.getUUID("Court") : null;
        quarry = tag.hasUUID("Quarry") ? tag.getUUID("Quarry") : null;
    }
}
