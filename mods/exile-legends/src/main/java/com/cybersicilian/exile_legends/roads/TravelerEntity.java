package com.cybersicilian.exile_legends.roads;

import com.cybersicilian.exile_commons.look.Wearer;
import java.util.EnumSet;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.LookAtTradingPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.TradeWithPlayerGoal;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.Heightmap;

/**
 * The walker a {@link Traveler} becomes when a player is near: a peddler (trades from its cargo), a refugee group or
 * a pilgrim group. It walks the line to the record's destination; {@link RoadsManager} keeps the record in step,
 * removes the walker when nobody is near, and settles arrivals and robberies. Wide water on the road it crosses in a
 * boat ({@link Ferry}, #1968). Drawn by Commons' folk renderer: the look comes from the merchant's (or the traveler's)
 * id, the outfit from the role, and a merchant carries a pack.
 *
 * <p>The story's people stand in the same body (#1660, #1699): a figure of the ledger at their court, the actors of a
 * road scene. Such a walker has no traveler record; it is {@link #cast} with a key the story knows it by, wears a
 * guise of {@code exile_looks/travellers.json}, stays where it was put until it is told to walk, and what is said to
 * it or done to it goes to {@link com.cybersicilian.exile_legends.story.StoryActors}.
 */
public class TravelerEntity extends AbstractVillager implements Wearer {
    private static final EntityDataAccessor<String> ROLE =
            SynchedEntityData.defineId(TravelerEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<Optional<UUID>> LOOK =
            SynchedEntityData.defineId(TravelerEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final EntityDataAccessor<String> GUISE =
            SynchedEntityData.defineId(TravelerEntity.class, EntityDataSerializers.STRING);

    @Nullable
    double escortSpeed; // refreshed only while a real escort walks alongside
    private UUID travelerId;
    /** The story's key for someone cast ({@code figure:<person>}, a scene's actor); null for a traveler. */
    @Nullable private String actor;
    /** Someone cast walks to their goal only while this is set; else they stay where they stand. */
    private boolean walking;
    private double goalX, goalZ;
    /** The road walked (this session only: walkers loaded from disk are refused); null walks the straight line. */
    @Nullable private com.cybersicilian.exile_commons.town.Route route;
    private double lastX, lastZ;
    /** Game time until which a roadblock holds this walker where it stands ({@link RoadAgent#blocked}); not saved. */
    private long haltUntil;

    public TravelerEntity(EntityType<? extends TravelerEntity> type, Level level) {
        super(type, level);
        getNavigation().setCanFloat(true);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0)
                .add(Attributes.MOVEMENT_SPEED, 0.5)
                .add(Attributes.FOLLOW_RANGE, 32.0);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ROLE, Traveler.Role.PEDDLER.name());
        builder.define(LOOK, Optional.empty());
        builder.define(GUISE, "");
    }

    @Override
    protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new TradeWithPlayerGoal(this));
        goalSelector.addGoal(1, new LookAtTradingPlayerGoal(this));
        goalSelector.addGoal(1, new PanicGoal(this, 0.7));
        goalSelector.addGoal(2, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 0.6, 0.75));
        goalSelector.addGoal(3, new WalkRoadGoal());
        goalSelector.addGoal(4, new LookAtPlayerGoal(this, Player.class, 6.0F));
    }

    /** Makes this walker the given traveler; a merchant's walker looks like them and bears their name. */
    public void bind(Traveler t, @Nullable Merchant merchant) {
        travelerId = t.id;
        entityData.set(ROLE, t.role.name());
        entityData.set(LOOK, Optional.of(merchant != null ? merchant.id : t.id));
        goalX = t.toX;
        goalZ = t.toZ;
        route = t.route;
        if (merchant != null) {
            setCustomName(Component.translatable("entity.exile_legends.merchant.named", merchant.name));
            setCustomNameVisible(false);
            return;
        }
        if (t.walker != null) { // someone who walked out alone goes by their own name and look
            if (!t.folk.isEmpty()) entityData.set(LOOK, Optional.of(t.folk.get(0)));
            setCustomName(Component.literal(t.walker));
            setCustomNameVisible(false);
            return;
        }
        String key = switch (t.role) {
            case PEDDLER -> "entity.exile_legends.peddler.named";
            case REFUGEE -> "entity.exile_legends.refugees.named";
            case PILGRIM -> "entity.exile_legends.pilgrims.named";
            case ENVOY -> "entity.exile_legends.envoy.named";
        };
        setCustomName(Component.translatable(key, t.fromName, t.people));
        setCustomNameVisible(false);
    }

    /**
     * Makes this walker one of the story's people: known to it by {@code key}, dressed as {@code guise}, looking as
     * {@code look} seeds, named, and standing where it is until {@link #walkTo}.
     */
    public void cast(String key, String guise, UUID look, Component name) {
        actor = key;
        travelerId = null;
        walking = false;
        entityData.set(GUISE, guise);
        entityData.set(LOOK, Optional.of(look));
        goalX = getX();
        goalZ = getZ();
        setCustomName(name);
        setCustomNameVisible(false);
        setPersistenceRequired();
    }

    /** The story's key for this walker, if it was cast. */
    public Optional<String> actor() {
        return Optional.ofNullable(actor);
    }

    /** Someone cast sets out for a place (an escort's charge, a courier coming up the road). */
    public void walkTo(double x, double z) {
        goalX = x;
        goalZ = z;
        walking = true;
    }

    public Optional<UUID> travelerId() {
        return Optional.ofNullable(travelerId);
    }

    public Traveler.Role role() {
        try {
            return Traveler.Role.valueOf(entityData.get(ROLE));
        } catch (IllegalArgumentException e) {
            return Traveler.Role.PEDDLER;
        }
    }

    @Override
    public UUID lookSeed() {
        return entityData.get(LOOK).orElse(getUUID());
    }

    @Override
    public String outfit() {
        String guise = entityData.get(GUISE);
        if (!guise.isEmpty()) return guise;
        return switch (role()) {
            case PEDDLER -> "merchant";
            case REFUGEE -> "refugee";
            case PILGRIM -> "pilgrim";
            case ENVOY -> "envoy";
        };
    }

    @Override
    public ItemStack backItem() {
        if (!entityData.get(GUISE).isEmpty()) return ItemStack.EMPTY;
        return switch (role()) {
            case PEDDLER -> PACK;
            case REFUGEE -> BUNDLE;
            case PILGRIM -> ItemStack.EMPTY;
            case ENVOY -> CASKET;
        };
    }

    private static final ItemStack PACK = new ItemStack(Items.BARREL);
    private static final ItemStack BUNDLE = new ItemStack(Items.BUNDLE);
    /** An envoy's gift, carried on the back (#1918). */
    private static final ItemStack CASKET = new ItemStack(Items.CHEST);

    @Override
    public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!isAlive() || isTrading()) return super.mobInteract(player, hand);
        if (!level().isClientSide && level() instanceof ServerLevel server) {
            if (actor != null) {   // one of the story's people: what is said goes to the story
                if (hand == InteractionHand.MAIN_HAND && player instanceof net.minecraft.server.level.ServerPlayer sp) {
                    com.cybersicilian.exile_legends.story.StoryActors.spoke(server, this, sp);
                }
                return InteractionResult.SUCCESS;
            }
            if (HoldUp.draw(server, this, player)) return InteractionResult.SUCCESS;   // stand and deliver (#1501)
            RoadsManager.talk(server, this, player);
            // Offers are made fresh for each customer: the pack has changed, and goodwill sets their prices.
            offers = new MerchantOffers();
            RoadsManager.fillOffers(server, this, offers, player);
            if (role() == Traveler.Role.PEDDLER && !getOffers().isEmpty()) {
                setTradingPlayer(player);
                openTradingScreen(player, getDisplayName(), 1);
            }
        }
        return InteractionResult.sidedSuccess(level().isClientSide);
    }

    @Override
    protected void updateTrades() {
        if (level() instanceof ServerLevel server) RoadsManager.fillOffers(server, this, getOffers(), getTradingPlayer());
    }

    @Override
    protected void rewardTradeXp(MerchantOffer offer) {
        // No vanilla XP in this pack; the sale comes out of the record's cargo.
        if (level() instanceof ServerLevel server) RoadsManager.sold(server, this, offer, getTradingPlayer());
    }

    public boolean showProgressBar() {
        return false;
    }

    @Nullable
    @Override
    public AgeableMob getBreedOffspring(ServerLevel level, AgeableMob otherParent) {
        return null;
    }

    public SoundEvent getNotifyTradeSound() {
        return SoundEvents.WANDERING_TRADER_YES;
    }

    protected SoundEvent getTradeUpdatedSound(boolean yes) {
        return yes ? SoundEvents.WANDERING_TRADER_YES : SoundEvents.WANDERING_TRADER_NO;
    }

    @Override
    protected SoundEvent getAmbientSound() {
        return isTrading() ? SoundEvents.WANDERING_TRADER_TRADE : SoundEvents.WANDERING_TRADER_AMBIENT;
    }

    @Override
    protected void customServerAiStep() {
        super.customServerAiStep();
        if (travelerId != null && level() instanceof ServerLevel server) {
            net.minecraft.world.entity.vehicle.Boat ferry = Ferry.boat(this);
            if (ferry != null && !isTrading()) Ferry.steer(this, ferry);
            if (tickCount % 5 == 0 && !isTrading()) Ferry.tend(server, this);
        }
        if (travelerId != null && CaravanWork.detour(this)) return;
        if (isPassenger()) return; // afloat: what follows is for walking
        if (actor != null && !walking) return; // someone cast stays where they were put
        // Stuck on a fence or a cliff: when no one stands close enough to see, step a little way down the road.
        if (tickCount % 200 == 0) {
            double moved = Math.hypot(getX() - lastX, getZ() - lastZ);
            lastX = getX();
            lastZ = getZ();
            if (moved < 1.0 && !halted() && !isTrading() && level().getNearestPlayer(this, 16.0) == null) {
                double[] step = ahead(12);
                int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) step[0], (int) step[1]);
                teleportTo(step[0], y, step[1]);
                if (level() instanceof ServerLevel server) Ferry.tend(server, this); // set down on water: a boat at once
            }
        }
    }

    /** Something lies across the road (Highway Robbery's Roadblock, #1501): stand here until {@code until}. */
    void halt(long until) {
        haltUntil = until;
        getNavigation().stop();
    }

    /** Whether a roadblock still holds this walker. */
    boolean halted() {
        return level().getGameTime() < haltUntil;
    }

    /** Within a couple of blocks of the destination. */
    boolean arrived() {
        return Math.hypot(goalX - getX(), goalZ - getZ()) <= 2;
    }

    /** A point {@code ahead} blocks further along the road to the goal (or the goal itself if nearer). */
    double[] ahead(double ahead) {
        if (route != null && route.length() > 0) {
            double f = route.fractionAt(getX(), getZ());
            if (f < 0.999) return route.at(f + ahead / route.length());
        }
        double dx = goalX - getX(), dz = goalZ - getZ();
        double d = Math.hypot(dx, dz);
        if (d <= ahead) return new double[] {goalX, goalZ};
        return new double[] {getX() + dx / d * ahead, getZ() + dz / d * ahead};
    }

    @Override
    public void die(DamageSource source) {
        super.die(source);
        if (!(level() instanceof ServerLevel server)) return;
        if (actor != null) com.cybersicilian.exile_legends.story.StoryActors.fell(server, this, source);
        else RoadsManager.fell(server, this, source);
    }

    @Override
    public void remove(RemovalReason reason) {
        // Taken off the road or killed: its boat goes too. Unloaded with its chunk, the saved boat is refused on load.
        if (reason.shouldDestroy() && Ferry.boat(this) != null) getVehicle().discard();
        super.remove(reason);
    }

    @Override
    public boolean removeWhenFarAway(double distance) {
        return false; // RoadsManager takes the walker away and keeps the record
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (travelerId != null) tag.putUUID("Traveler", travelerId);
        tag.putString("Role", entityData.get(ROLE));
        tag.putString("Guise", entityData.get(GUISE));
        if (actor != null) {
            tag.putString("Actor", actor);
            tag.putBoolean("Walking", walking);
        }
        entityData.get(LOOK).ifPresent(u -> tag.putUUID("Look", u));
        tag.putDouble("GoalX", goalX);
        tag.putDouble("GoalZ", goalZ);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        travelerId = tag.hasUUID("Traveler") ? tag.getUUID("Traveler") : null;
        entityData.set(ROLE, tag.getString("Role"));
        entityData.set(GUISE, tag.getString("Guise"));
        actor = tag.contains("Actor") ? tag.getString("Actor") : null;
        walking = tag.getBoolean("Walking");
        if (tag.hasUUID("Look")) entityData.set(LOOK, Optional.of(tag.getUUID("Look")));
        goalX = tag.getDouble("GoalX");
        goalZ = tag.getDouble("GoalZ");
    }

    /** Walks toward the destination in short legs along the road. */
    private final class WalkRoadGoal extends Goal {
        WalkRoadGoal() {
            setFlags(EnumSet.of(Flag.MOVE));
        }

        @Override
        public boolean canUse() {
            return (travelerId != null || walking) && !halted() && !isTrading() && !isPassenger() && getNavigation().isDone() && !arrived();
        }

        @Override
        public boolean canContinueToUse() {
            return !isTrading() && !isPassenger() && !getNavigation().isDone();
        }

        @Override
        public void start() {
            double[] p = ahead(16);
            int y = level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, (int) Math.floor(p[0]), (int) Math.floor(p[1]));
            getNavigation().moveTo(p[0], y, p[1], 0.6 * (1 + escortSpeed));
        }
    }
}
