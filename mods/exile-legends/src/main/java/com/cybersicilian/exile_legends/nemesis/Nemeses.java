package com.cybersicilian.exile_legends.nemesis;

import com.cybersicilian.exile.rules.NemesisRules;
import com.cybersicilian.exile.rules.NemesisRules.Promotion;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.ledger.WantedPage;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.factions.Faction;
import com.cybersicilian.exile_legends.factions.Factions;
import com.cybersicilian.exile_legends.hooks.ChronicleHooks;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * Nemesis killers runtime (#3376): when a Hollowed or bandit mob kills a player character, it takes a name from
 * {@link PeopleNames}, promotes by kill rank, claims one item from the fallen player, hunts that character, and lists
 * itself on the Ledger's Wanted page ({@link WantedPage}).
 */
public final class Nemeses {
    public static final String TAG_NEMESIS_ID = "exile_legends:nemesis_id";
    public static final String TAG_TARGET_CHAR = "exile_legends:nemesis_target";
    private static final ResourceLocation HEALTH_MOD = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "nemesis_rank");
    private static final int HUNT_CHECK_EVERY = 40;
    private static final double HUNT_RANGE_SQ = 64.0 * 64.0;

    private Nemeses() {}

    public static void init(IEventBus modBus) {
        WantedPage.install(Nemeses::entriesFor);
        modBus.addListener((RegisterGameTestsEvent e) -> e.register(NemesisGameTest.class));
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, Nemeses::onDeath);
        NeoForge.EVENT_BUS.addListener(Nemeses::onJoin);
        NeoForge.EVENT_BUS.addListener(Nemeses::onTick);
    }

    /** Entries shown on the Ledger's Wanted page for {@code player}'s active character. */
    public static List<WantedPage.Entry> entriesFor(ServerPlayer player) {
        if (player == null || player.server == null) return List.of();
        NemesisData data = NemesisData.get(player.server);
        return data.forCharacter(Characters.id(player)).stream()
                .map(r -> new WantedPage.Entry(
                        r.name,
                        r.rank.title(),
                        r.entityTypeId,
                        r.takenItemName,
                        r.targetCharacterName,
                        r.killedDay,
                        r.defeated))
                .toList();
    }

    public static boolean isNemesis(Entity entity) {
        return entity != null && entity.getPersistentData().hasUUID(TAG_NEMESIS_ID);
    }

    public static boolean isEligible(Mob mob) {
        if (mob == null) return false;
        String id = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        if (NemesisRules.isEligible(id)) return true;
        Optional<Faction> f = Factions.INSTANCE.ofMember(id);
        if (f.isPresent() && "exile_legends:hollowed".equals(f.get().id())) return true;
        return RaidManager.raider(mob);
    }

    private static void onDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        MinecraftServer server = level.getServer();
        if (victim instanceof ServerPlayer player && !(player instanceof FakePlayer)) {
            Entity killer = ChronicleHooks.killer(player, event.getSource());
            if (!(killer instanceof Mob mob) || !mob.isAlive() || !isEligible(mob)) return;
            promoteOnKill(level, server, mob, player);
        } else if (victim instanceof Mob dead && dead.getPersistentData().hasUUID(TAG_NEMESIS_ID)) {
            UUID id = dead.getPersistentData().getUUID(TAG_NEMESIS_ID);
            NemesisData data = NemesisData.get(server);
            data.get(id).ifPresent(r -> {
                r.defeated = true;
                data.setDirty();
            });
        }
    }

    private static void promoteOnKill(ServerLevel level, MinecraftServer server, Mob mob, ServerPlayer victim) {
        NemesisData data = NemesisData.get(server);
        UUID existingId = mob.getPersistentData().hasUUID(TAG_NEMESIS_ID)
                ? mob.getPersistentData().getUUID(TAG_NEMESIS_ID) : null;
        NemesisData.Record existing = existingId == null ? null : data.get(existingId).orElse(null);

        UUID charId = Characters.id(victim);
        String charName = Characters.name(victim);
        String entityId = BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()).toString();
        long day = ChronicleData.day(server);
        int turn = (int) Math.max(0, day / 30L);

        ItemStack taken = takeVictimsItem(victim);
        CompoundTag takenTag = saveItemTag(server, taken);
        String takenName = taken.isEmpty() ? "" : taken.getHoverName().getString();

        NemesisData.Record record;
        if (existing != null) {
            existing.kills += 1;
            existing.rank = NemesisRules.rankForKills(existing.kills);
            if (!taken.isEmpty()) {
                existing.takenItemTag = takenTag;
                existing.takenItemName = takenName;
            }
            existing.killedDay = day;
            existing.turn = turn;
            existing.defeated = false;
            record = existing;
        } else {
            int personId = data.allocatePersonId();
            long seed = mob.getUUID().getLeastSignificantBits() ^ server.overworld().getSeed() ^ day;
            Promotion p = NemesisRules.promote(PeopleNames.peoples(), seed, 0, personId, charId, entityId, turn);
            UUID nemesisId = UUID.randomUUID();
            record = new NemesisData.Record(
                    nemesisId,
                    p.personId().v(),
                    p.name(),
                    p.rank(),
                    p.kills(),
                    entityId,
                    charId,
                    charName,
                    takenTag,
                    takenName,
                    day,
                    turn,
                    false);
            mob.getPersistentData().putUUID(TAG_NEMESIS_ID, nemesisId);
        }
        mob.getPersistentData().putUUID(TAG_TARGET_CHAR, charId);
        data.put(record);
        applyIdentity(mob, record, taken);
    }

    private static void applyIdentity(Mob mob, NemesisData.Record record, ItemStack taken) {
        mob.setCustomName(Component.literal(NemesisRules.displayName(record.name, record.rank)));
        mob.setCustomNameVisible(true);
        mob.setPersistenceRequired();
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp != null) {
            hp.removeModifier(HEALTH_MOD);
            double extra = record.rank.healthFactor() - 1.0;
            if (extra > 0.0) {
                hp.addPermanentModifier(new AttributeModifier(HEALTH_MOD, extra, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
            }
            mob.setHealth(mob.getMaxHealth());
        }
        if (!taken.isEmpty()) {
            mob.setItemSlot(EquipmentSlot.MAINHAND, taken);
            mob.setDropChance(EquipmentSlot.MAINHAND, 1.0F);
        }
    }

    private static ItemStack takeVictimsItem(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (!main.isEmpty()) {
            ItemStack taken = main.copyWithCount(1);
            main.shrink(1);
            player.getInventory().setChanged();
            return taken;
        }
        ItemStack off = player.getOffhandItem();
        if (!off.isEmpty()) {
            ItemStack taken = off.copyWithCount(1);
            off.shrink(1);
            player.getInventory().setChanged();
            return taken;
        }
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty()) {
                ItemStack taken = s.copyWithCount(1);
                s.shrink(1);
                inv.setChanged();
                return taken;
            }
        }
        return ItemStack.EMPTY;
    }

    private static CompoundTag saveItemTag(MinecraftServer server, ItemStack stack) {
        if (stack.isEmpty()) return new CompoundTag();
        Tag saved = stack.copyWithCount(1).saveOptional(server.registryAccess());
        return saved instanceof CompoundTag c ? c : new CompoundTag();
    }

    private static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof Mob mob)) return;
        if (!mob.getPersistentData().hasUUID(TAG_NEMESIS_ID)) return;
        UUID id = mob.getPersistentData().getUUID(TAG_NEMESIS_ID);
        NemesisData.get(level.getServer()).get(id).ifPresent(record -> {
            ItemStack held = mob.getMainHandItem().isEmpty() ? record.takenStack(level.getServer().registryAccess()) : ItemStack.EMPTY;
            applyIdentity(mob, record, held);
        });
    }

    private static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % HUNT_CHECK_EVERY != 17) return;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.isSpectator() || !player.isAlive()) continue;
            UUID charId = Characters.id(player);
            for (Mob mob : player.serverLevel().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(64.0),
                    Nemeses::isNemesis)) {
                if (mob.getPersistentData().hasUUID(TAG_TARGET_CHAR)
                        && mob.getPersistentData().getUUID(TAG_TARGET_CHAR).equals(charId)
                        && mob.distanceToSqr(player) <= HUNT_RANGE_SQ) {
                    mob.setTarget(player);
                }
            }
        }
    }
}
