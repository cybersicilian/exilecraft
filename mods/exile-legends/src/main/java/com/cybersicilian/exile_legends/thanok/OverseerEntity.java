package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * An overseer of Thanok (#2267): Kaplan's keeper of the collars. Keeps a post; tells a stranger the fee; goes for
 * anyone who strikes it, who has unchained a gang ({@link ThanokRising#wanted}), and for any gang that is up. When
 * the rising is won it breaks and leaves ({@link #rout}).
 *
 * <p>One who has heard the collared hands' plan is offered the hall's price for it, and asked again, leaning in,
 * sells the rising ({@link ThanokRising#inform}, #3460). A <b>factor</b> ({@code exile_legends:factor}, the same
 * keeper in a merchant's clothes) keeps the overseers' counter ({@link OverseerShop}): Thanok's ore, iron and coal for
 * coin, a day's stock at a time. Neither deals with the collared people's kin.
 */
public class OverseerEntity extends PathfinderMob implements Wearer {
    private static final int POST_RADIUS = 10;
    /** Ticks a routed overseer runs before it is gone. */
    private static final int ROUT_TICKS = 400;

    @Nullable private BlockPos post;
    private int leaving = -1;
    /** Who was last told the hall's price for the rising, and until which tick it stands. Not kept across a save. */
    @Nullable private UUID offeredTo;
    private long offerUntil;
    /** A factor's counter for {@link #waresDay}: restocked when the day turns. Not kept across a save. */
    @Nullable private MerchantOffers wares;
    private long waresDay = -1;

    public OverseerEntity(EntityType<? extends OverseerEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 30.0).add(Attributes.MOVEMENT_SPEED, 0.3)
                .add(Attributes.FOLLOW_RANGE, 32.0).add(Attributes.ATTACK_DAMAGE, 5.0).add(Attributes.ARMOR, 6.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.8));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.6));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 8.0F));
        targetSelector.addGoal(1, new HurtByTargetGoal(this));
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Player.class, 10, true, false,
                e -> !routed() && e instanceof Player p && ThanokRising.wanted(p)));
        targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(this, BondsmanEntity.class, 10, true, false,
                e -> !routed() && e instanceof BondsmanEntity b && b.risen()));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type,
                                        @Nullable SpawnGroupData data) {
        post = blockPosition();
        restrictTo(post, POST_RADIUS);
        return super.finalizeSpawn(level, difficulty, type, data);
    }

    boolean routed() {
        return leaving >= 0;
    }

    /** The rising is won: drop the fight and go. */
    void rout() {
        if (leaving < 0) leaving = ROUT_TICKS;
        setTarget(null);
        clearRestriction();
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (leaving < 0) return;
        if (getTarget() != null) setTarget(null);
        if (--leaving <= 0) discard();
    }

    /** Whether this one keeps the overseers' counter. */
    public boolean factor() {
        return getType() == ThanokInit.FACTOR.get();
    }

    /** Whether the hall's price for the rising still stands for this character. */
    boolean offered(UUID character, long now) {
        return character.equals(offeredTo) && now <= offerUntil;
    }

    void offer(UUID character, long until) {
        offeredTo = character;
        offerUntil = until;
    }

    /** A factor's counter today; empty for an overseer who keeps none. */
    MerchantOffers wares() {
        long day = level().getDayTime() / 24000L;
        if (wares == null || waresDay != day) {
            wares = factor() ? ThanokWares.INSTANCE.counter() : new MerchantOffers();
            waresDay = day;
        }
        return wares;
    }

    /**
     * Asked, an overseer names the terms; a factor opens its counter; one who has heard the plan is named the hall's
     * price for it. The collared people's kin get none of these.
     */
    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND || routed() || getTarget() == sp) return InteractionResult.PASS;
        if (ThanokRising.runehand(sp)) {
            Cue.say(this, Component.translatable("exile_legends.thanok.overseer.runehand"));
            return InteractionResult.SUCCESS;
        }
        if (ThanokRising.mayInform(sp) && (!factor() || sp.isShiftKeyDown())) {
            ThanokRising.inform(sp, this);
            return InteractionResult.SUCCESS;
        }
        if (factor()) {
            if (!OverseerShop.open(this, sp)) Cue.say(this, Component.translatable("exile_legends.thanok.factor.shut"));
            return InteractionResult.SUCCESS;
        }
        boolean friend = ThanokState.get(sp.server).informer(Characters.id(sp));
        Cue.say(this, Component.translatable(friend ? "exile_legends.thanok.overseer.friend"
                : "exile_legends.thanok.overseer.terms"));
        return InteractionResult.SUCCESS;
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false;
    }

    @Override
    public UUID lookSeed() {
        return getUUID();
    }

    @Override
    public String outfit() {
        return factor() ? "merchant" : "guard";
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.put("Post", NbtUtils.writeBlockPos(post));
        tag.putInt("Leaving", leaving);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        post = NbtUtils.readBlockPos(tag, "Post").orElse(null);
        leaving = tag.contains("Leaving") ? tag.getInt("Leaving") : -1;
        if (post != null && leaving < 0) restrictTo(post, POST_RADIUS);
    }
}
