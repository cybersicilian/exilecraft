package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.ResidentDefinitions;
import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.economy.CommodityRegistry;
import java.util.ArrayList;
import com.cybersicilian.exile_commons.town.ServiceGate;
import com.cybersicilian.exile_commons.town.Townsperson;
import java.util.List;
import java.util.Optional;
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
import net.minecraft.world.entity.ai.goal.AvoidEntityGoal;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsRestrictionGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;

/** The world representation of a Commons person. The settlement ledger owns their state. */
public class TownspersonEntity extends PathfinderMob {
    private static final EntityDataAccessor<String> SPECIALIST =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    private static final EntityDataAccessor<String> SKIN =
            SynchedEntityData.defineId(TownspersonEntity.class, EntityDataSerializers.STRING);
    private static BiConsumer<TownspersonEntity, Player> boundInteraction = (person, player) -> {};
    @Nullable private BlockPos home;
    private boolean bound;

    public TownspersonEntity(EntityType<? extends TownspersonEntity> type, Level level) {
        super(type, level);
        ((GroundPathNavigation) getNavigation()).setCanOpenDoors(true);
        getNavigation().setCanFloat(true);
        setPersistenceRequired();
    }

    /** Allows a content mod to handle captive interactions without making Commons depend on it. */
    public static void setBoundInteraction(BiConsumer<TownspersonEntity, Player> handler) {
        boundInteraction = handler;
    }

    public static AttributeSupplier.Builder createAttributes() {
        return createMobAttributes().add(Attributes.MAX_HEALTH, 40.0)
                .add(Attributes.MOVEMENT_SPEED, 0.5).add(Attributes.FOLLOW_RANGE, 24.0);
    }

    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(SPECIALIST, "");
        builder.define(SKIN, "");
    }

    @Override protected void registerGoals() {
        goalSelector.addGoal(0, new FloatGoal(this));
        goalSelector.addGoal(1, new AvoidEntityGoal<>(this, Monster.class, 8.0F, 0.6, 0.75));
        goalSelector.addGoal(2, new OpenDoorGoal(this, true));
        goalSelector.addGoal(3, new MoveTowardsRestrictionGoal(this, 0.6));
        goalSelector.addGoal(4, new WaterAvoidingRandomStrollGoal(this, 0.5));
        goalSelector.addGoal(5, new LookAtPlayerGoal(this, Player.class, 6.0F));
        goalSelector.addGoal(6, new RandomLookAroundGoal(this));
    }

    private void identify(ResourceLocation id, ResidentDefinition definition) {
        entityData.set(SPECIALIST, id.toString());
        entityData.set(SKIN, definition.skin().map(Object::toString).orElse(""));
        setCustomName(Component.literal(definition.name()));
        setCustomNameVisible(true);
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

    public void setHome(BlockPos pos) {
        home = pos.immutable();
        restrictTo(home, 12);
    }

    public Optional<ResourceLocation> residentId() {
        return Optional.ofNullable(ResourceLocation.tryParse(entityData.get(SPECIALIST)));
    }

    public Optional<ResourceLocation> skin() {
        String value = entityData.get(SKIN);
        return value.isEmpty() ? Optional.empty() : Optional.ofNullable(ResourceLocation.tryParse(value));
    }

    private Optional<SettlementData.Town> town(ServerLevel level) {
        for (SettlementData.Town town : SettlementData.get(level.getServer()).towns()) {
            if (town.settlement.person(getUUID()).isPresent()) return Optional.of(town);
        }
        return Optional.empty();
    }

    private Optional<Townsperson> person(ServerLevel level) {
        for (SettlementData.Town town : SettlementData.get(level.getServer()).towns()) {
            Optional<Townsperson> person = town.settlement.person(getUUID());
            if (person.isPresent()) return person;
        }
        return Optional.empty();
    }

    @Override public InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (!(level() instanceof ServerLevel server)) return InteractionResult.sidedSuccess(true);
        if (bound) {
            boundInteraction.accept(this, player);
            return InteractionResult.sidedSuccess(false);
        }
        Optional<Townsperson> person = person(server);
        int relationship = person.map(p -> p.relationship(player.getUUID())).orElse(0);
        ResidentDefinition definition = residentId().map(ResidentDefinitions::get).orElse(null);
        ServiceGate.Context context = new ServiceGate.Context() {
            public int relationship() { return relationship; }
            public boolean objectiveDone(String objective) { return false; }
            public double daysOfStock(String commodity) {
                return town(server).flatMap(t -> CommodityRegistry.defaults().get(commodity)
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
        if (ServiceGate.firstUnmet(conditions, context).isPresent()) {
            player.sendSystemMessage(Component.literal(getDisplayName().getString() + " refuses service."));
            return InteractionResult.sidedSuccess(false);
        }
        if (definition != null && !definition.dialogue().greet().isEmpty()) {
            String line = definition.dialogue().greet().get(random.nextInt(definition.dialogue().greet().size()));
            player.sendSystemMessage(Component.literal("<" + definition.name() + "> ").append(Component.translatable(line)));
        }
        return InteractionResult.sidedSuccess(false);
    }

    @Override public boolean hurt(DamageSource source, float amount) {
        boolean hurt = super.hurt(source, amount);
        if (hurt && source.getEntity() instanceof Player player && level() instanceof ServerLevel server) {
            person(server).ifPresent(person -> {
                person.feel(player.getUUID(), Relationship.Event.HARMED);
                SettlementData.get(server.getServer()).setDirty();
            });
        }
        return hurt;
    }

    @Override protected void customServerAiStep() {
        super.customServerAiStep();
        if (home != null && tickCount % 100 == 0 && distanceToSqr(home.getX() + 0.5, home.getY(), home.getZ() + 0.5) > 48 * 48
                && level().getNearestPlayer(this, 24.0) == null) {
            teleportTo(home.getX() + 0.5, home.getY(), home.getZ() + 0.5);
        }
    }

    @Override public boolean removeWhenFarAway(double distance) { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        tag.putString("Resident", entityData.get(SPECIALIST));
        tag.putString("Skin", entityData.get(SKIN));
        tag.putBoolean("Bound", bound);
        if (home != null) tag.putLong("Home", home.asLong());
    }

    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        entityData.set(SPECIALIST, tag.getString("Resident"));
        entityData.set(SKIN, tag.getString("Skin"));
        bound = tag.getBoolean("Bound");
        if (tag.contains("Home")) setHome(BlockPos.of(tag.getLong("Home")));
    }
}
