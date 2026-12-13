package com.cybersicilian.exile_legends.thanok;

import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.factions.OrderLineAdapter;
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
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerLevelAccessor;

/**
 * One of Thanok's collared hands (#2267): a Runehand, drawn by the one character engine in that people's form.
 * Chained, it keeps within its chain's length of where it stands. Once its gang's post is broken ({@link #rise}) it
 * goes for the overseers. Spoken to, it says how things stand: that is how a stranger learns what the posts are for.
 */
public class BondsmanEntity extends PathfinderMob implements Wearer {
    private static final int CHAIN = 5;

    @Nullable private BlockPos post;
    private boolean risen;

    public BondsmanEntity(EntityType<? extends BondsmanEntity> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes().add(Attributes.MAX_HEALTH, 24.0).add(Attributes.MOVEMENT_SPEED, 0.28)
                .add(Attributes.FOLLOW_RANGE, 24.0).add(Attributes.ATTACK_DAMAGE, 4.0).add(Attributes.ARMOR, 2.0);
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(2, new MeleeAttackGoal(this, 1.1, true));
        goalSelector.addGoal(4, new MoveTowardsRestrictionGoal(this, 0.7));
        goalSelector.addGoal(5, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(6, new LookAtPlayerGoal(this, Player.class, 6.0F));
        targetSelector.addGoal(1, new NearestAttackableTargetGoal<>(this, OverseerEntity.class, 10, true, false,
                e -> risen && e instanceof OverseerEntity o && !o.routed()));
    }

    @Override
    public SpawnGroupData finalizeSpawn(ServerLevelAccessor level, DifficultyInstance difficulty, MobSpawnType type,
                                        @Nullable SpawnGroupData data) {
        post = blockPosition();
        restrictTo(post, CHAIN);
        return super.finalizeSpawn(level, difficulty, type, data);
    }

    boolean risen() {
        return risen;
    }

    /** The chain is off. */
    void rise() {
        risen = true;
        clearRestriction();
    }

    /** The rising was sold (#3460): taken back and chained where it stood before. */
    void chain() {
        if (!risen) return;
        risen = false;
        setTarget(null);
        if (post != null) restrictTo(post, CHAIN);
    }

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer sp)) return InteractionResult.SUCCESS;
        if (hand != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ThanokState state = ThanokState.get(sp.server);
        if (state.sold()) {
            // Sold: there is no plan left to tell, and the one who sold it gets no word at all.
            Cue.say(this, Component.translatable("exile_legends.thanok.bondsman."
                    + (state.informer(Characters.id(sp)) ? "informer" : "sold")));
            return InteractionResult.SUCCESS;
        }
        String line = state.free() ? "free_after" : risen ? "risen"
                : state.unchained() >= ThanokRising.GANGS_TO_RISE ? "enough" : "plea";
        Cue.say(this, Component.translatable("exile_legends.thanok.bondsman." + line));
        if (!state.free()) ThanokRising.heard(sp);
        OrderLineAdapter.completeBeat(sp, ThanokRising.ORDER, "warrens", null);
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
        return "miner";
    }

    @Override
    public String species() {
        return ThanokRising.SPECIES;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (post != null) tag.put("Post", NbtUtils.writeBlockPos(post));
        tag.putBoolean("Risen", risen);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        post = NbtUtils.readBlockPos(tag, "Post").orElse(null);
        risen = tag.getBoolean("Risen");
        if (post != null && !risen) restrictTo(post, CHAIN);
    }
}
