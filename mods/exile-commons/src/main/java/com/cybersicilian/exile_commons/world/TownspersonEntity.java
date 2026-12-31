package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile.rules.work.job.WorkRota.SupplyTrip;
import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import java.util.ArrayList;
import com.cybersicilian.exile_commons.town.ServiceGate;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiConsumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import com.cybersicilian.exile_core.skills.Hosting;
import net.minecraft.world.entity.ai.goal.target.HurtByTargetGoal;
import net.minecraft.world.entity.ai.village.poi.PoiTypes;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import com.cybersicilian.exile_commons.town.Duties;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.trading.Merchant;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;

/**
 * The world representation of a Commons person. The settlement ledger owns their state; the entity shows it: a look
 * chosen from their id and trade ({@link Wearer}, drawn by FolkRenderer), and a day spent at work, at the square and
 * in a bed they claim ({@link FolkDay}). A worker keeps shop for their trade ({@link TownShop}) as a vanilla
 * {@link Merchant}, so their own trade window and Fuzs' Trading Post both reach it; whoever they refuse service is
 * refused there too.
 */
public class TownspersonEntity extends PathfinderMob implements Wearer, Merchant, com.cybersicilian.exile_core.cue.Talker {
    private static final EntityDataAccessor<String> SPECIALIST =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> OUTFIT =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> VILLAGE =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    /** Their species, as their town's ledger gives it ({@code TownFolk}); "" draws a Human. */
    private static final EntityDataAccessor<String> SPECIES =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    /** A body their definition gives them: {@link #SLENDER}, {@link #BROAD}, or 0 for the one their id gives. */
    private static final EntityDataAccessor<Byte> BUILD =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.BYTE);
    private static final EntityDataAccessor<Boolean> CHILD =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.BOOLEAN);
    private static final byte SLENDER = 1, BROAD = 2;
    private static BiConsumer<TownspersonEntity, Player> boundInteraction = (person, player) -> {};
    /** Guards take on enemies this close to the town's centre. */
    public static final int GUARD_RANGE = 40;
    @Nullable private BlockPos home;
    @Nullable private BlockPos bed;
    @Nullable private UUID migrationTown;
    private boolean bound;
    /** Keeps a post away from town (#2746): home is the post, and the day never takes them into town. */
    private boolean keepsPost;
    private final FolkDay day = new FolkDay(this);
    private Showing showing;
    /** Stopped to talk to another townsperson (#1903); made in {@link #registerGoals}. */
    private Chatting chatting;
    /** The watch's eye when they are a guard (law/watch); made in {@link #registerGoals}, which runs before field init. */
    private com.cybersicilian.exile_commons.law.watch.GuardWatch watch;
    private com.cybersicilian.exile_commons.law.watch.GuardMarch march;
    @Nullable private Player customer;
    @Nullable private TownShop.Stall stall;

    public TownspersonEntity(EntityType<? extends TownspersonEntity> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        getNavigation().setCanFloat(true);
        setPersistenceRequired();
    }

    /** A gilled person retains air while submerged; species is saved with the body. */
    @Override public void baseTick() {
        if (com.cybersicilian.exile.rules.sea.WaterBreathers.eligible(species())) setAirSupply(getMaxAirSupply());
        super.baseTick();
    }

    /** Allows a content mod to handle captive interactions without making Commons depend on it. */
    public static void setBoundInteraction(BiConsumer<TownspersonEntity, Player> handler) {
        boundInteraction = handler;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 24.0)
                .add(Attributes.ATTACK_DAMAGE, 2.0); // fists, for when a command post sends them to fight
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPECIALIST, "");
        builder.define(OUTFIT, "");
        builder.define(VILLAGE, "");
        builder.define(SPECIES, "");
        builder.define(BUILD, (byte) 0);
        builder.define(CHILD, false);
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(0, new TownCall(this));
        showing = new Showing(this);
        goalSelector.addGoal(1, showing);
        watch = new com.cybersicilian.exile_commons.law.watch.GuardWatch(this);
        goalSelector.addGoal(1, watch.goal());
        march = new com.cybersicilian.exile_commons.law.watch.GuardMarch(this);
        goalSelector.addGoal(1,march);
        goalSelector.addGoal(1, new MeleeAttackGoal(this, 0.8, true) {
            @Override public boolean canUse() { return fights() && super.canUse(); }
            @Override public boolean canContinueToUse() { return watch.intercepting() || getTarget()!=null && getTarget().isAlive()
                    && march.defending(getTarget().blockPosition()) || super.canContinueToUse(); }
        });
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 0.6, 0.75) {
            @Override public boolean canUse() { return !fights() && super.canUse(); }
        });
        targetSelector.addGoal(1, new HurtByTargetGoal(this) {
            @Override public boolean canUse() { return fights() && super.canUse(); }
        });
        targetSelector.addGoal(2, new NearestAttackableTargetGoal<>(this, Mob.class, 5, true, false,
                e -> isGuard() && e instanceof Enemy && home != null
                        && (e.blockPosition().closerThan(home, GUARD_RANGE) || march.defending(e.blockPosition()))));
        targetSelector.addGoal(2, watch.hunt());
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(2, new MigrationGoal());
        chatting = new Chatting(this);
        goalSelector.addGoal(2, chatting);
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private void identify(ResourceLocation id, ResidentDefinition definition) {
        entityData.set(SPECIALIST, id.toString());
        build(definition);
        definition.profession().ifPresent(this::setOutfit);
        setCustomName(Component.literal(definition.name()));
        setCustomNameVisible(true);
    }

    private void build(ResidentDefinition definition) {
        entityData.set(BUILD, definition.slim().map(slender -> slender ? SLENDER : BROAD).orElse((byte) 0));
        setSpecies(definition.species().orElse(null));
    }

    public void become(ResourceLocation id, ResidentDefinition definition, BlockPos homePos) {
        identify(id, definition);
        setHome(homePos);
    }

    public void bind(ResourceLocation id, ResidentDefinition definition) {
        identify(id, definition);
        bound = true;
        setNoAi(true);
        setInvulnerable(true);
    }

    public boolean isBound() { return bound; }

    /** Their showing of a player's home, {@link Showing#on} or not. */
    public Showing showing() { return showing; }

    /** Their talk with another townsperson ({@link Chatting#on} or not, #1903). */
    public Chatting chatting() { return chatting; }

    /** Makes {@code post} their home for good: the day keeps them within {@link FolkDay#POST_REACH} of it. */
    public void keepPost(BlockPos post) {
        keepsPost = true;
        setHome(post);
    }

    public boolean keepsPost() { return keepsPost; }

    public void setHome(BlockPos pos) {
        home = pos.immutable();
        restrictTo(home, 12);
    }

    public Optional<ResourceLocation> residentId() {
        return Optional.ofNullable(ResourceLocation.tryParse(entityData.get(SPECIALIST)));
    }

    @Override public String person() { return entityData.get(SPECIALIST); }

    @Override public boolean slender() {
        byte build = entityData.get(BUILD);
        return build == 0 ? Looks.female(lookSeed()) : build == SLENDER;
    }

    @Override public UUID lookSeed() { return getUUID(); }

    /** The person's trade as the ledger knows it ("" for none): their outfit, work site and tool. */
    @Override public String outfit() { return entityData.get(OUTFIT); }

    @Override public String village() { return entityData.get(VILLAGE); }

    @Override public String species() {
        String s = entityData.get(SPECIES);
        return s.isEmpty() ? Looks.HUMAN : s;
    }

    public void setSpecies(@Nullable String species) {
        entityData.set(SPECIES, species == null ? "" : species);
    }

    /** The village type whose accent this person wears (#453), from their town; null or "" for none. */
    public void setVillage(@Nullable String village) {
        entityData.set(VILLAGE, village == null ? "" : village);
    }

    public void setOutfit(@Nullable String profession) {
        entityData.set(OUTFIT, profession == null ? "" : profession);
    }

    @Nullable public BlockPos home() { return home; }

    /** On a duty that fights: the town watch. */
    public boolean isGuard() { return !bound && !isBaby() && Duties.watches(outfit()); }

    /**
     * Stands and fights rather than fleeing: a guard, or a hand serving a day-hire contract (#2516), guard or companion.
     * A hand answers whoever attacks them or their employer and, on an aggressive stance, goes after enemies
     * ({@link HiredHands}); the town's own patrol near home stays the guards' alone.
     */
    public boolean fights() {
        return isGuard() || level() instanceof ServerLevel sl &&
                (HiredHands.serving(sl.getServer(), getUUID()) || Hosting.defending(this));
    }

    /** Visits cannot pull staff off a post, a supply run, an escort or a conversation. */
    public boolean freeToVisit() {
        return isAlive() && !isBaby() && !bound && !keepsPost && !isSleeping() && !isPassenger() && !isMigrating()
                && !march.active() && !showing.on() && customer == null && listener == null && !heldFrom(null)
                && getTarget() == null && !fights() && !onSupplyTrip();
    }

    /** A child of the town (the ledger's {@code Townsperson#isChild}): drawn and sized as vanilla draws a baby. */
    @Override public boolean isBaby() { return entityData.get(CHILD); }

    public void setChild(boolean child) { entityData.set(CHILD, child); }

    @Override public void onSyncedDataUpdated(EntityDataAccessor<?> key) {
        super.onSyncedDataUpdated(key);
        if (CHILD.equals(key)) refreshDimensions(); // half height while a child, on both sides
    }

    @Nullable public BlockPos bed() { return bed; }

    void setBed(@Nullable BlockPos pos) {
        if (bed != null && !bed.equals(pos) && level() instanceof ServerLevel server) {
            // Breaking the bed removes its ticket first. Releasing a missing POI throws in a populated section.
            var poi = server.getPoiManager();
            if (poi.getType(bed).filter(type -> type.is(PoiTypes.HOME)).isPresent()) poi.release(bed);
        }
        bed = pos == null ? null : pos.immutable();
        // Their town's record keeps the bed too, so their bedroom stays theirs while their body is unloaded.
        if (level() instanceof ServerLevel server) person(server).ifPresent(p -> p.bed = bed == null ? null : bed.asLong());
    }

    Optional<SettlementData.Town> town(ServerLevel level) {
        return SettlementData.get(level.getServer()).resident(getUUID()).map(SettlementData.Resident::town);
    }

    // Talk (TownTalk): who is talking to them, so they stand still and face them until the box closes.
    @Nullable private Player listener;
    private long listenUntil;
    private long nextGesture;
    @Nullable private UUID looming;

    public boolean freeToRespond(net.minecraft.server.level.ServerPlayer p, UUID town) {
        return !march.active() && !isMigrating() && !showing.on() && listener == null && customer == null && !heldFrom(p) && !HiredHands.serving(p.server,getUUID()) && watch.available(p,town);
    }
    public boolean marchTo(net.minecraft.server.level.ServerPlayer p,UUID town,BlockPos camp) {
        return freeToRespond(p,town) && march.startFor(camp);
    }
    public boolean intercept(net.minecraft.server.level.ServerPlayer p, UUID town, Mob raider) {
        return freeToRespond(p,town) && watch.intercept(raider);
    }

    public boolean escort(net.minecraft.server.level.ServerPlayer p,BlockPos door) { return watch.escort(p,door); }
    public void investigate(net.minecraft.server.level.ServerPlayer p,BlockPos at,long ticks) { watch.investigate(p,at,ticks); }
    public void forgetQuestion(net.minecraft.server.level.ServerPlayer p) { watch.forgetQuestion(p); }

    public boolean attend(net.minecraft.server.level.ServerPlayer p) {
        if (customer!=null || !standingOver(p) || heldFrom(p)) return false;
        looming=com.cybersicilian.exile_core.character.Characters.id(p);
        var other=chatting().with();
        chatting().end();
        if (other!=null && other.chatting().with()==this) other.chatting().end();
        listenTo(p);
        getLookControl().setLookAt(p);
        return true;
    }

    private boolean standingOver(net.minecraft.server.level.ServerPlayer p) {
        return p.isAlive() && !p.isSpectator() && p.level()==level() && !p.isShiftKeyDown() && !p.isPassenger()
                && !isSleeping() && (isPassenger() || getPose()==net.minecraft.world.entity.Pose.SITTING)
                && distanceToSqr(p)<=9 && p.getEyeY()>=getEyeY() && p.hasLineOfSight(this)
                && com.cybersicilian.exile_core.skills.ExileSkills.has(p,"intimidation.loom");
    }

    boolean heldFrom(@Nullable Player visitor) {
        if (looming==null || !(level() instanceof ServerLevel server)) return false;
        var owner=com.cybersicilian.exile_core.character.Characters.awake(server.getServer(),looming);
        if (owner!=null && standingOver(owner)) return owner!=visitor;
        looming=null;
        return false;
    }

    boolean occupied() {
        return listener != null || customer != null || level().getGameTime() < nextGesture || heldFrom(null);
    }

    void pauseGestures(int ticks) {
        nextGesture = level().getGameTime() + ticks;
    }

    /** A scheduled trip may legitimately cross the stray radius. Its own walking watchdog handles failure. */
    private boolean onSupplyTrip() {
        for (var goal : goalSelector.getAvailableGoals()) {
            if (goal.getGoal() instanceof SupplyTrip trip && SupplyTrip.active(goal.isRunning(), trip)) return true;
        }
        return false;
    }

    boolean busyMoving() {
        return goalSelector.getAvailableGoals().stream().anyMatch(g -> g.isRunning()
                && g.getPriority() <= 2 && g.getFlags().contains(Goal.Flag.MOVE));
    }

    /** Talks to {@code player} for the next half minute (null ends it). */
    void listenTo(@Nullable Player player) {
        listener = player;
        listenUntil = level().getGameTime() + 600;
    }

    @Override public net.minecraft.nbt.CompoundTag diaryPortrait() {
        var face = com.cybersicilian.exile_commons.look.FolkFace.of(this, isBaby());
        return com.cybersicilian.exile_commons.look.FolkFace.CODEC.encodeStart(net.minecraft.nbt.NbtOps.INSTANCE, face)
                .result().filter(net.minecraft.nbt.CompoundTag.class::isInstance)
                .map(net.minecraft.nbt.CompoundTag.class::cast).orElse(null);
    }

    @Override public Component diaryDescription(net.minecraft.server.level.ServerPlayer player) {
        var description = Component.empty();
        var kin = com.cybersicilian.exile_core.character.CharacterTable.species().get(species());
        if (kin != null) description.append(kin.name());
        if (!outfit().isBlank()) {
            if (kin != null) description.append(" · ");
            description.append(Component.translatableWithFallback("exile_commons.trade." + outfit(), outfit().replace('_', ' ')));
        }
        talkTown(player.serverLevel()).map(t -> t.settlement.name).filter(n -> !n.isBlank()).ifPresent(n -> {
            if (!description.getSiblings().isEmpty()) description.append(" · ");
            description.append(n);
        });
        return description;
    }

    @Override public void choose(net.minecraft.server.level.ServerPlayer player, String option) {
        if (watch.choose(player, option)) {   // a guard's stop holds the box, its Close included (law/watch)
            listener = null;
            return;
        }
        TownTalk.choose(player, this, option);
    }

    Optional<SettlementData.Town> talkTown(ServerLevel level) { return town(level); }

    Optional<Townsperson> talkPerson(ServerLevel level) { return person(level); }

    boolean refusesTalk(ServerLevel level, Player player) { return refuses(level, player); }

    private Optional<Townsperson> person(ServerLevel level) {
        return SettlementData.get(level.getServer()).resident(getUUID()).map(SettlementData.Resident::person);
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(level() instanceof ServerLevel server)) return InteractionResult.sidedSuccess(true);
        if (bound) {
            boundInteraction.accept(this, player);
            return InteractionResult.sidedSuccess(false);
        }
        if (player instanceof net.minecraft.server.level.ServerPlayer stopped && watch.interact(stopped)) {
            return InteractionResult.sidedSuccess(false);   // a guard stopping the wanted (law/watch)
        }
        if (heldFrom(player)) return InteractionResult.FAIL;
        // A rescued resident lodging at the Wake Hall: their board of towns to move to (#2483).
        if (player instanceof net.minecraft.server.level.ServerPlayer lodgerHost
                && com.cybersicilian.exile_commons.resident.Lodgings.interact(server, this, lodgerHost)) {
            return InteractionResult.sidedSuccess(false);
        }
        if (checkRefusal(server, player)) return InteractionResult.sidedSuccess(false);
        Optional<SettlementData.Town> home = town(server);
        if (home.isPresent() && player instanceof net.minecraft.server.level.ServerPlayer commissioner && residentId()
                .map(id -> com.cybersicilian.exile_commons.commission.Commissions.interact(server, home.get(), id, this, commissioner))
                .orElse(false)) {
            return InteractionResult.sidedSuccess(false);
        }
        // Talking opens the box with their line and buttons (TownTalk), as Terraria's townsfolk talk.
        if (player instanceof net.minecraft.server.level.ServerPlayer sp && !isSleeping()) {
            if (hand == InteractionHand.MAIN_HAND && TavernMeals.serve(sp,this))return InteractionResult.SUCCESS;
            if (hand == InteractionHand.MAIN_HAND && TownGestures.tryUse(sp, this)) return InteractionResult.SUCCESS;
            TownTalk.greet(sp, this);
            if (!isBaby()) TownGestures.hint(sp);
        }
        return InteractionResult.sidedSuccess(false);
    }

    /** True when this person won't serve the player: hostile, or a service gate of theirs is unmet. */
    boolean checkRefusal(ServerLevel server, Player player) {
        if (TownShop.shunned(player)) {   // grimy and sick (#909): say so, or the click looks like it did nothing
            Cue.say(this, Component.translatable("exile_commons.refusal.say.shunned"));
            return true;
        }
        Optional<ServiceGate.Condition> refusal = refusal(server, player);
        town(server).ifPresent(t -> {
            SettlementData data = SettlementData.get(server.getServer());
            if (refusal.isPresent()) {
                ServiceGate.Condition condition = refusal.get();
                data.recordRefusal(Characters.id(player), t.settlement.id, getUUID(), condition.reasonKey(), condition.detail());
            } else data.clearRefusal(Characters.id(player), t.settlement.id, getUUID());
        });
        refusal.ifPresent(condition -> {   // in their own voice; the Ledger line (#26) says who, why and what to do
            UUID townId = town(server).map(t -> t.settlement.id).orElse(getUUID());
            Cue.say(this, RefusalNotes.said(server.getServer(), Characters.id(player),
                    new SettlementData.Refusal(townId, getUUID(), condition.reasonKey(), condition.detail())));
        });
        return refusal.isPresent();
    }

    /** True when this person won't serve the player: grimy and sick, hostile, or a service gate of theirs is unmet. */
    private boolean refuses(ServerLevel server, Player player) {
        return TownShop.shunned(player) || refusal(server, player).isPresent();
    }

    private Optional<ServiceGate.Condition> refusal(ServerLevel server, Player player) {
        Optional<Townsperson> person = person(server);
        int relationship = person.map(p -> p.relationship(Characters.id(player))).orElse(0);
        ResidentDefinition definition = residentId().map(ResidentDefinitions::get).orElse(null);
        ServiceGate.Context context = new ServiceGate.Context() {
            public int relationship() { return relationship; }
            public boolean objectiveDone(String objective) { return player instanceof net.minecraft.server.level.ServerPlayer sp && ServiceObjectives.done(sp, objective); }
            public double daysOfStock(String commodity) {
                return town(server).flatMap(t -> DailyTick.goods.get(commodity)
                        .map(t.settlement::daysOfStock)).orElse(0.0);
            }
        };
        List<ServiceGate.Condition> conditions = new ArrayList<>();
        if (definition != null) for (ResidentDefinition.Service gate : definition.service()) {
            switch (gate.kind()) {
                case "min_relationship" -> {
                    try {
                        conditions.add(new ServiceGate.MinRelationship(Relationship.Level.valueOf(
                                gate.level().orElse("NEUTRAL").toUpperCase(java.util.Locale.ROOT))));
                    } catch (IllegalArgumentException e) {
                        conditions.add(new ServiceGate.MinRelationship(Relationship.Level.DEVOTED));
                    }
                }
                case "ledger_objective" -> conditions.add(new ServiceGate.LedgerObjective(gate.objective().orElse("")));
                case "town_stock" -> conditions.add(new ServiceGate.TownStock(gate.commodity().orElse(""), gate.amount()));
                case "not_hostile" -> conditions.add(ServiceGate.NOT_HOSTILE);
                default -> conditions.add(new ServiceGate.LedgerObjective("unknown_service_gate"));
            }
        }
        Optional<ServiceGate.Condition> unmet = ServiceGate.firstUnmet(conditions, context);
        if (unmet.isPresent() && player instanceof net.minecraft.server.level.ServerPlayer sp && com.cybersicilian.exile_core.skills.TradePerks
                .waives(sp, getUUID(), unmet.get() instanceof ServiceGate.MinRelationship)) return Optional.empty();   // Trade's Beloved, Persuade (#2421)
        return unmet;
    }

    // Merchant: the shop this person keeps (TownShop). Offers are priced afresh for each visit and held while it lasts.

    @Override public void setTradingPlayer(@Nullable Player player) {
        customer = player;
        if (player == null) stall = null;
        else if (level() instanceof ServerLevel server && !bound) {
            stall = TownShop.reopen(server, getUUID(), stall, player); // priced for this customer
            if (refuses(server, player)) stall.offers().forEach(MerchantOffer::setToOutOfStock); // a Trading Post too
        }
    }

    /** Add the fence’s limited supplies to this visit only. Ordinary ware settlement tracks purchases. */
    public boolean showShelf(net.minecraft.server.level.ServerPlayer p,UUID townId) {
        if (!(level() instanceof ServerLevel level) || customer!=p || stall==null || bound || refuses(level,p)
                || !com.cybersicilian.exile_core.skills.ExileSkills.has(p,"fencing.hand_sign")) return false;
        var town=town(level).orElse(null);
        if (town==null || !town.settlement.id.equals(townId)
                || com.cybersicilian.exile_commons.law.fence.Fences.fenceIn(level,townId).filter(getUUID()::equals).isEmpty()
                || town.settlement.person(getUUID()).filter(person->!TownShop.closed(level,town,person)).isEmpty()) return false;
        var ink=new ItemStack(net.minecraft.world.item.Items.INK_SAC);
        var paper=new ItemStack(RoleMaterials.PARCHMENT.get(),3);
        TownShop.sellWare(stall,town,ink,"fence/ink",2,8,TownShop.markup(p),false);
        TownShop.sellWare(stall,town,paper,"fence/paper",2,6,TownShop.markup(p),false);
        return true;
    }

    @Nullable @Override public Player getTradingPlayer() { return customer; }

    /** The stall this visit trades from, or null with no customer (a haggled deal is written into it, #2280). */
    @Nullable TownShop.Stall stall() { return stall; }

    @Override public MerchantOffers getOffers() {
        if (!(level() instanceof ServerLevel server) || bound) return stall != null ? stall.offers() : new MerchantOffers();
        if (stall == null || (customer == null && stall.builtAt() != server.getGameTime())) stall = TownShop.open(server, getUUID(), customer);
        else if (customer != null) TownShop.check(server, getUUID(), stall);   // what storage can move right now
        return stall.offers();
    }

    @Override public void overrideOffers(MerchantOffers offers) {} // client side only; a townsperson's client never trades

    @Override public void notifyTrade(MerchantOffer offer) {
        offer.increaseUses();
        if (level() instanceof ServerLevel server && stall != null) TownShop.settle(server, getUUID(), stall, offer, customer);
    }

    @Override public void notifyTradeUpdated(ItemStack stack) {}

    @Override public int getVillagerXp() { return 0; }

    @Override public void overrideXp(int xp) {}

    @Override public boolean showProgressBar() { return false; }

    @Override public SoundEvent getNotifyTradeSound() { return SoundEvents.ITEM_PICKUP; }

    @Override public boolean isClientSide() { return level().isClientSide; }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof TownspersonEntity attacker && attacker != this
                && level() instanceof ServerLevel server) {
            person(server).ifPresent(victim -> {
                victim.feel(attacker.getUUID(), Relationship.Event.HARMED);
                SettlementData.get(server.getServer()).setDirty();
            });
        }
        if (hurt && source.getEntity() instanceof Player player && level() instanceof ServerLevel server) {
            person(server).ifPresent(person -> {
                person.feel(Characters.id(player), Relationship.Event.HARMED);
                SettlementData.get(server.getServer()).setDirty();
            });
        }
        return hurt;
    }

    /** Where something keeps them while awake, not saved: whoever sets it keeps setting it (a drinker's tavern, #1720). */
    @Nullable private BlockPos haunt;

    @Nullable BlockPos haunt() { return haunt; }

    public void setHaunt(@Nullable BlockPos pos) { haunt = pos; }

    /** Begin a persistent journey; ownership moves only after the person reaches the destination. */
    public void migrateTo(UUID town) {
        migrationTown = town;
        setBed(null);
        clearRestriction();
    }

    public boolean isMigrating() { return migrationTown != null; }

    /** The town they are walking to, or null while they stay put. */
    @Nullable public UUID migrationTown() { return migrationTown; }

    private final class MigrationGoal extends Goal {
        MigrationGoal() { setFlags(java.util.EnumSet.of(Flag.MOVE)); }
        @Override public boolean canUse() { return migrationTown != null && customer == null && listener == null; }
        @Override public boolean canContinueToUse() { return canUse(); }
        @Override public void tick() {
            if (!(level() instanceof ServerLevel server) || migrationTown == null) return;
            SettlementData data = SettlementData.get(server.getServer());
            var destination = data.town(migrationTown);
            if (destination.isEmpty() || !destination.get().dimension.equals(server.dimension().location().toString())) {
                migrationTown = null;
                if (home != null) restrictTo(home, 12);
                return;
            }
            var target = destination.get();
            if (blockPosition().distSqr(target.center) <= 12 * 12) {
                for (var source : data.towns()) {
                    if (source == target) continue;
                    var person = source.settlement.remove(getUUID());
                    if (person.isPresent()) {
                        com.cybersicilian.exile_commons.town.TownEvents.left(source.settlement, person.get(), "migrated");
                        person.get().housed = false;
                        person.get().ownsBedroom = true; // a grown child leaving home gets a room of their own there
                        target.settlement.people.add(person.get());
                        target.settlement.freeBedrooms--;
                        data.setDirty();
                        break;
                    }
                }
                migrationTown = null;
                setHome(target.center);
                getNavigation().stop();
            } else if (tickCount % 40 == 0) {
                double dx = target.center.getX() + 0.5 - getX();
                double dz = target.center.getZ() + 0.5 - getZ();
                double scale = Math.min(1, 16 / Math.max(1, Math.hypot(dx, dz)));
                int x = (int) Math.floor(getX() + dx * scale), z = (int) Math.floor(getZ() + dz * scale);
                int y = server.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z);
                getNavigation().moveTo(x + 0.5, y, z + 0.5, 0.6);
            }
        }
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (customer != null && (!customer.isAlive() || customer.isRemoved())) setTradingPlayer(null);
        if (looming!=null && !heldFrom(null)) listener=null;
        if (listener != null && (!listener.isAlive() || level().getGameTime() > listenUntil)) listener = null;
        Player facing = customer != null ? customer : listener;
        if (facing != null) {
            getNavigation().stop(); // stand still for the customer, or whoever is talking to them
            getLookControl().setLookAt(facing);
        } else if (!bound && !isMigrating() && !march.active() && level() instanceof ServerLevel server
                && !Hosting.atDinner(this)) day.tick(server);
        if (tickCount % 20 == 0) Hosting.visit(this);
        if (!isMigrating() && !showing.on() && !march.active() && home != null && !isSleeping() && tickCount % 100 == 0 && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 48 * 48
                && level().getNearestPlayer(this, 24.0) == null && !onSupplyTrip()) {
            teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        }
        if (level() instanceof ServerLevel server) watch.tick(server);
        if (tickCount % 200 == 37 && level() instanceof ServerLevel server) followLedger(server);
        if (!bound && !isSleeping() && !isMigrating() && customer == null && tickCount % 200 == getId() % 200
                && level() instanceof ServerLevel server) ResidentAccounts.invite(server, this);
    }

    /**
     * A body whose ledger says they live in another town sets out for it (#2324): the economy's database moved them at
     * its dawn, while nobody was near. Only for a town whose day the database runs, in this dimension; someone bound,
     * keeping a post or already on the way stays as they are.
     */
    private void followLedger(ServerLevel server) {
        if (bound || keepsPost || isMigrating() || home == null) return;
        SettlementData.Town town = town(server).orElse(null);
        if (town != null && com.cybersicilian.exile_commons.town.Settlement.DAY_RUN.test(town.settlement)
                && server.dimension().location().toString().equals(town.dimension)
                && !town.contains(server, home) && !town.contains(server, blockPosition())) {
            migrateTo(town.settlement.id);
        }
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public void remove(RemovalReason reason) {
        if (reason.shouldDestroy()) setBed(null); // dead or discarded: the bed is free for someone else
        setTradingPlayer(null); // closes an open trade window
        super.remove(reason);
    }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        march.save(tag);
        tag.putString("Resident", entityData.get(SPECIALIST));
        tag.putBoolean("Bound", bound);
        tag.putString("Outfit", outfit());
        if (!village().isEmpty()) tag.putString("Village", village());
        if (!entityData.get(SPECIES).isEmpty()) tag.putString("Species", entityData.get(SPECIES));
        if (isBaby()) tag.putBoolean("Child", true);
        if (home != null) tag.putLong("Home", home.asLong());
        if (keepsPost) tag.putBoolean("KeepsPost", true);
        if (bed != null) tag.putLong("Bed", bed.asLong());
        if (migrationTown != null) tag.putUUID("MigrationTown", migrationTown);
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        march.load(tag);
        entityData.set(SPECIALIST, tag.getString("Resident"));
        bound = tag.getBoolean("Bound");
        entityData.set(OUTFIT, tag.getString("Outfit"));
        entityData.set(VILLAGE, tag.getString("Village"));
        entityData.set(SPECIES, tag.getString("Species"));
        residentId().map(ResidentDefinitions::get).ifPresent(this::build); // theirs to say, so never saved
        entityData.set(CHILD, tag.getBoolean("Child"));
        if (tag.contains("Home")) setHome(BlockPos.of(tag.getLong("Home")));
        keepsPost = tag.getBoolean("KeepsPost");
        if (tag.contains("Bed")) bed = BlockPos.of(tag.getLong("Bed"));
        if (tag.hasUUID("MigrationTown")) migrateTo(tag.getUUID("MigrationTown"));
    }
}
