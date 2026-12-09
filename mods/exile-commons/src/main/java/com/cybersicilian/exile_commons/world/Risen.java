package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_core.net.ToClient;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingConversionEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * A townsperson a zombie kills rises as zombie townsfolk (Ian, #1815): a vanilla zombie villager with their id, so
 * their own face, that carries their ledger record. Struck down, they are dead for good; cured, they go back to their
 * town as they were. A specialist doesn't rise: they return to their town by themselves. The hungry dead ({@link #HUNTERS})
 * hunt townsfolk as vanilla's hunt villagers.
 */
@EventBusSubscriber(modid = ExileCommons.MOD_ID)
public final class Risen {
    /** What becomes of the risen, for other mods to hear. */
    public interface Listener {
        /** They were struck down (or are gone): dead where they fell. */
        default void fell(ServerLevel level, BlockPos at, UUID id) {
        }

        /** They were cured, and are back on their town's ledger. */
        default void cured(ServerLevel level, Settlement town, Townsperson person) {
        }
    }

    private record Rising(UUID town, Townsperson person) {
    }

    /** Entity types that hunt townsfolk: no one's summons, and not the piglins that only answer a blow. */
    public static final TagKey<EntityType<?>> HUNTERS = TagKey.create(Registries.ENTITY_TYPE, ExileCommons.id("hunts_townsfolk"));
    private static final String KEY = ExileCommons.MOD_ID + ":risen", TOWN = "town", PERSON = "person", TRADE = "trade", SPECIES = "species";
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    /** The one dying now: their own death takes them off the ledger before they rise. */
    private static Rising rising;
    /** Client: the trades of the risen in sight. */
    private static final Map<UUID, String> TRADES = new ConcurrentHashMap<>(), SPECIES_SEEN = new ConcurrentHashMap<>();

    private Risen() {
    }

    public static void listen(Listener listener) {
        LISTENERS.add(listener);
    }

    /** Whether the townsperson dying now will rise. */
    public static boolean rising(UUID id) {
        return rising != null && rising.person.id.equals(id);
    }

    /** Client: the trade a risen townsperson had, if this is one. */
    public static Optional<String> species(UUID id) {
        return Optional.ofNullable(SPECIES_SEEN.get(id));
    }

    public static Optional<String> trade(UUID id) {
        return Optional.ofNullable(TRADES.get(id));
    }

    private static boolean rises(TownspersonEntity t, DamageSource source) {
        return !t.isBound() && t.residentId().isEmpty() && source.getEntity() instanceof Zombie;
    }

    /** At the priority vanilla's zombies hunt villagers, and through walls as they do. */
    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof Mob m && m.getType().is(HUNTERS)) {
            m.targetSelector.addGoal(3, new NearestAttackableTargetGoal<>(m, TownspersonEntity.class, false));
        }
    }

    /** Before the ledger lets them go. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onDying(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TownspersonEntity t) || !(t.level() instanceof ServerLevel level)) return;
        rising = null;
        if (!rises(t, event.getSource())) return;
        t.town(level).ifPresent(town -> town.settlement.person(t.getUUID())
                .ifPresent(p -> rising = new Rising(town.settlement.id, p)));
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDead(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof TownspersonEntity t) || !(t.level() instanceof ServerLevel level)
                || !rising(t.getUUID())) return;
        Rising r = rising;
        rising = null;
        ZombieVillager z = EntityType.ZOMBIE_VILLAGER.create(level);
        if (z == null) {
            LISTENERS.forEach(l -> l.fell(level, t.blockPosition(), r.person.id));
            return;
        }
        CompoundTag tag = new CompoundTag();
        tag.putUUID(TOWN, r.town);
        tag.put(PERSON, SettlementData.savePerson(r.person));
        tag.putString(TRADE, t.outfit());
        tag.putString(SPECIES, t.species());   // they rise as themselves, whatever they were (#2102)
        z.getPersistentData().put(KEY, tag);
        z.setUUID(t.getUUID());
        z.copyPosition(t);
        z.setYHeadRot(t.getYHeadRot());
        z.setBaby(t.isBaby());
        z.setPersistenceRequired();
        ResourceLocation village = ResourceLocation.tryParse(t.village());
        if (village != null && !t.village().isEmpty()) z.setVillagerData(z.getVillagerData().setType(BuiltInRegistries.VILLAGER_TYPE.get(village)));
        if (t.hasCustomName()) z.setCustomName(t.getCustomName());
        t.discard(); // first: the zombie takes their id
        if (!level.addFreshEntity(z)) {
            LISTENERS.forEach(l -> l.fell(level, t.blockPosition(), r.person.id));
            return;
        }
        level.levelEvent(null, 1026, t.blockPosition(), 0);
    }

    /** Dead, or gone for good: whoever keeps the dead takes it from here. */
    @SubscribeEvent
    public static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getEntity() instanceof ZombieVillager z)) return;
        if (event.getLevel().isClientSide()) {
            TRADES.remove(z.getUUID());
            SPECIES_SEEN.remove(z.getUUID());
            return;
        }
        Entity.RemovalReason why = z.getRemovalReason();
        if (why == null || !why.shouldDestroy() || !z.getPersistentData().contains(KEY)
                || !(event.getLevel() instanceof ServerLevel level)) return;
        BlockPos at = z.blockPosition();
        UUID id = z.getUUID();
        // next tick: the level is in the middle of removing them
        level.getServer().tell(new TickTask(level.getServer().getTickCount(), () -> LISTENERS.forEach(l -> l.fell(level, at, id))));
    }

    /** The cure, for one whose town still stands: themselves again rather than a villager. */
    @SubscribeEvent
    public static void onCure(LivingConversionEvent.Pre event) {
        if (event.getOutcome() != EntityType.VILLAGER || !(event.getEntity() instanceof ZombieVillager z)
                || !(z.level() instanceof ServerLevel level) || !z.getPersistentData().contains(KEY)) return;
        CompoundTag tag = z.getPersistentData().getCompound(KEY);
        SettlementData data = SettlementData.get(level.getServer());
        Optional<SettlementData.Town> found = data.town(tag.getUUID(TOWN));
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (found.isEmpty() || e == null) return; // a stranger then, as any cured villager is (VillagerConversion)
        event.setCanceled(true);
        SettlementData.Town town = found.get();
        Settlement s = town.settlement;
        Townsperson person = SettlementData.loadPerson(tag.getCompound(PERSON));
        s.people.add(person);
        if (person.housed && person.ownsBedroom) s.freeBedrooms = Math.max(0, s.freeBedrooms - 1);
        z.getPersistentData().remove(KEY); // not struck down
        z.dropPreservedEquipment();
        e.setUUID(person.id);
        e.setHome(town.center);
        e.setOutfit(person.profession);
        e.setVillage(town.village);
        e.setChild(person.isChild(s.day));
        e.setSpecies(TownFolk.species(level.getServer(), town, person));
        e.copyPosition(z);
        if (z.hasCustomName()) e.setCustomName(z.getCustomName());
        z.discard();
        if (!level.addFreshEntity(e)) person.spawnPending = true;
        level.levelEvent(null, 1027, z.blockPosition(), 0);
        data.setDirty();
        LISTENERS.forEach(l -> l.cured(level, s, person));
    }

    @SubscribeEvent
    public static void onTrack(PlayerEvent.StartTracking event) {
        if (event.getTarget() instanceof ZombieVillager z && z.getPersistentData().contains(KEY)
                && event.getEntity() instanceof ServerPlayer player) {
            CompoundTag tag = z.getPersistentData().getCompound(KEY);
            ToClient.send(player, new Trade(z.getUUID(), tag.getString(TRADE), tag.getString(SPECIES)));
        }
    }

    /**
     * Server to client: the trade a risen townsperson had (a villager's professions don't hold every trade) and their
     * species ("" for one risen before species were kept, drawn as the default).
     */
    public record Trade(UUID id, String trade, String species) implements CustomPacketPayload {
        public static final Type<Trade> TYPE = new Type<>(ExileCommons.id("risen_trade"));
        public static final StreamCodec<ByteBuf, Trade> CODEC = StreamCodec.composite(
                UUIDUtil.STREAM_CODEC, Trade::id, ByteBufCodecs.STRING_UTF8, Trade::trade, ByteBufCodecs.STRING_UTF8, Trade::species, Trade::new);

        @Override
        public Type<Trade> type() {
            return TYPE;
        }
    }

    @EventBusSubscriber(modid = ExileCommons.MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    static final class Net {
        private Net() {
        }

        @SubscribeEvent
        static void register(RegisterPayloadHandlersEvent event) {
            event.registrar("1").playToClient(Trade.TYPE, Trade.CODEC, (p, ctx) -> {
                TRADES.put(p.id(), p.trade());
                if (!p.species().isEmpty()) SPECIES_SEEN.put(p.id(), p.species());
            });
        }
    }
}
