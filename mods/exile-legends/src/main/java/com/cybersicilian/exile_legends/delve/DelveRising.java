package com.cybersicilian.exile_legends.delve;

import com.cybersicilian.exile.rules.story.delve.Delve;
import com.cybersicilian.exile.rules.story.delve.DelveLayout;
import com.cybersicilian.exile.rules.story.delve.Halls;
import com.cybersicilian.exile.rules.story.delve.Restless;
import com.cybersicilian.exile.rules.story.delve.Rising;
import com.cybersicilian.exile_legends.ExileLegends;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.VaultBlock;
import net.minecraft.world.level.block.entity.vault.VaultBlockEntity;
import net.minecraft.world.level.block.entity.vault.VaultConfig;
import net.minecraft.world.level.storage.loot.LootTable;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;
import java.util.UUID;

/**
 * A delve's dead rise when the living come in ({@link Rising}, #2346): the trial chambers' fight, folded into the delve
 * (Ian, 2026-12-10; vanilla trial chambers are switched off). The first time a player stands in a burial room whose dead
 * are restless, each named dead climbs out of their own grave, in the body their death and the years give them, named
 * as their headstone is; a party brings nameless dead besides. When the last of them lies down, every player who stood
 * in the delve meanwhile gets a grave key, and the delve's strongbox (a vault, in the hoard or the deepest risen room)
 * opens once for each of them, with goods of the delve's band. A room rises once; laid, it stays laid.
 */
public final class DelveRising {
    /** Persistent int array {site, room} on a risen dead. */
    public static final String TAG = "exile_legends:delve_rising";
    /** Custom-data key on a grave key: the site whose strongbox it opens. */
    static final String KEY = "exile_grave_key";
    private static final int EVERY = 10;
    /** Grave Robbing's level for Barrow King. */
    static final int BARROW_KING = 99;
    private static final double OPENS = 4.0, CLOSES = 4.5;   // vanilla vault ranges

    private DelveRising() {
    }

    public static void init() {
        NeoForge.EVENT_BUS.addListener((LevelTickEvent.Post e) -> {
            if (e.getLevel() instanceof ServerLevel level && DelvePlots.inside(level) && level.getGameTime() % EVERY == 0) {
                look(level);
            }
        });
        NeoForge.EVENT_BUS.addListener(DelveRising::fell);
    }

    /** Wakes rooms players have stepped into, and counts everyone in a delve toward its risings under way. */
    private static void look(ServerLevel level) {
        Map<Integer, List<ServerPlayer>> bySite = new HashMap<>();
        Map<DelveRisings.At, List<ServerPlayer>> byRoom = new HashMap<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            Optional<DelvePlots.InRoom> in = DelvePlots.at(level, p.blockPosition());
            OptionalInt site = in.isPresent() ? OptionalInt.of(in.get().site()) : DelvePlots.siteAt(level, p.blockPosition());
            if (site.isEmpty()) continue;
            bySite.computeIfAbsent(site.getAsInt(), k -> new ArrayList<>()).add(p);
            in.ifPresent(r -> byRoom.computeIfAbsent(new DelveRisings.At(r.site(), r.room()), k -> new ArrayList<>()).add(p));
        }
        if (bySite.isEmpty()) return;
        DelveRisings state = DelveRisings.get(level.getServer());
        bySite.forEach((site, ps) -> state.stood(site, ps.stream().map(ServerPlayer::getUUID).toList()));
        byRoom.forEach((at, ps) -> {
            if (state.untouched(at)) wake(level, state, at, bySite.get(at.site()));
        });
    }

    /** The room's dead rise before the party in the delve, if they are restless. */
    private static void wake(ServerLevel level, DelveRisings state, DelveRisings.At at, List<ServerPlayer> party) {
        MinecraftServer server = level.getServer();
        Optional<DelvePlanned> planned = DelveData.get(server).delve(at.site());
        Optional<DelveLayout> layout = DelvePlots.layout(server, at.site());
        Optional<BlockPos> origin = DelvePlots.origin(server, at.site());
        if (planned.isEmpty() || layout.isEmpty() || origin.isEmpty()) return;
        if (Rising.wave(planned.get().risen(), at.room()).isEmpty()) return;
        if (barrowKing(level, state, at, planned.get(), party)) return;
        int walking = raise(level, origin.get(), planned.get(), layout.get(), at, party.size());
        state.rose(at, walking, party.stream().map(ServerPlayer::getUUID).toList());
    }

    /**
     * Barrow King (Grave Robbing 99, #1553): the lord's room, the delve's master tomb, opens without waking its dead
     * when everyone in the delve is a Barrow King. The room is laid as if its dead had been put down: each of the
     * party gets the grave key the fight would have paid, dropped where they stand. True when it lay still.
     */
    private static boolean barrowKing(ServerLevel level, DelveRisings state, DelveRisings.At at, DelvePlanned planned,
                                      List<ServerPlayer> party) {
        Optional<Restless.Risen> lord = Rising.lord(planned.delve(), planned.risen());
        if (lord.isEmpty() || lord.get().room() != at.room() || party.isEmpty()) return false;
        for (ServerPlayer p : party) {
            if (com.cybersicilian.exile_core.event.CrimeActs.level(p, "grave_robbing") < BARROW_KING) return false;
        }
        state.rose(at, 0, party.stream().map(ServerPlayer::getUUID).toList());
        for (ServerPlayer p : party) {
            ItemEntity drop = new ItemEntity(level, p.getX(), p.getY() + 0.5, p.getZ(), key(at.site()));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        level.playSound(null, party.get(0).blockPosition(), SoundEvents.TRIAL_SPAWNER_EJECT_ITEM, SoundSource.BLOCKS, 1.0F, 0.6F);
        return true;
    }

    /**
     * A din in a delve (its puzzle gate forced, #3158): every restless room nobody has yet woken rises at once, before
     * whoever is in the delve. How many rooms woke.
     */
    static int rouse(ServerLevel level, int site) {
        MinecraftServer server = level.getServer();
        Optional<DelvePlanned> planned = DelveData.get(server).delve(site);
        if (planned.isEmpty()) return 0;
        List<ServerPlayer> party = new ArrayList<>();
        for (ServerPlayer p : level.players()) {
            if (p.isSpectator() || p.isCreative()) continue;
            OptionalInt in = DelvePlots.siteAt(level, p.blockPosition());
            if (in.isPresent() && in.getAsInt() == site) party.add(p);
        }
        DelveRisings state = DelveRisings.get(server);
        int woke = 0;
        for (Rising.Wave w : Rising.waves(planned.get().risen())) {
            DelveRisings.At at = new DelveRisings.At(site, w.room());
            if (!state.untouched(at)) continue;
            wake(level, state, at, party);
            woke++;
        }
        return woke;
    }

    /**
     * Raises a room's dead in the plot at {@code origin} before a party of {@code party}: each named dead beside their
     * grave (the lord crowned), the nameless out of the passages' niches, then out of the earth. How many walk.
     */
    static int raise(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout, DelveRisings.At at,
                     int party) {
        Optional<Rising.Wave> wave = Rising.wave(planned.risen(), at.room());
        if (wave.isEmpty()) return 0;
        List<Restless.Risen> named = wave.get().named();
        Optional<Restless.Risen> lord = Rising.lord(planned.delve(), planned.risen());
        int walking = 0;
        for (Restless.Risen r : named) {
            Optional<BlockPos> stand = graveOf(planned, layout, r).flatMap(g -> beside(level, origin, layout, g, 0));
            if (stand.isPresent() && rise(level, stand.get(), planned, at, r, true, lord.equals(Optional.of(r)))) {
                walking++;
            }
        }
        // the nameless burst from the niches of the passages into the room, then from the earth by the graves
        List<Halls.Niche> niches = layout.halls().niches().stream()
                .filter(n -> touches(layout.corridors().get(n.corridor()), at.room())).toList();
        int nameless = Rising.nameless(named.size(), party);
        for (int i = 0; i < nameless; i++) {
            Restless.Risen like = named.get(i % named.size());
            int skip = 1 + i;
            Optional<BlockPos> stand;
            if (i < niches.size()) {
                Halls.Niche n = niches.get(i);
                level.destroyBlock(origin.offset(n.at().x(), n.at().y(), n.at().z()), false);
                stand = Optional.of(origin.offset(n.before().x(), n.before().y(), n.before().z()));
            } else {
                stand = graveOf(planned, layout, like).flatMap(g -> beside(level, origin, layout, g, skip));
            }
            if (stand.isPresent() && rise(level, stand.get(), planned, at, like, false, false)) walking++;
        }
        return walking;
    }

    /** One dead up at {@code p}; false when there was no room to stand. */
    private static boolean rise(ServerLevel level, BlockPos p, DelvePlanned planned, DelveRisings.At at,
                                Restless.Risen r, boolean named, boolean lord) {
        Mob mob = body(Rising.body(r.death(), planned.delve().decay())).create(level);
        if (mob == null) return false;
        mob.moveTo(p.getX() + 0.5, p.getY(), p.getZ() + 0.5, level.getRandom().nextFloat() * 360F, 0F);
        if (!level.noCollision(mob)) return false;
        EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(p), MobSpawnType.TRIAL_SPAWNER, null);
        bare(mob);
        if (named) {
            String name = planned.names().get((long) r.dead().v());
            if (name != null && !name.isBlank()) mob.setCustomName(Component.literal(name.strip()));
            wrath(mob, r.wrath());
        }
        if (lord) DelveLord.crown(mob);
        mob.getPersistentData().putIntArray(TAG, new int[] {at.site(), at.room()});
        level.addFreshEntity(mob);
        BlockPos earth = p.below();
        level.levelEvent(2001, earth, Block.getId(level.getBlockState(earth)));   // the earth breaks open
        level.playSound(null, p, SoundEvents.ROOTED_DIRT_BREAK, SoundSource.HOSTILE, 1.0F, 0.7F);
        return true;
    }

    /** True when a passage leads into or out of the room. */
    private static boolean touches(DelveLayout.Corridor c, int room) {
        return c.from() == room || c.to() == room;
    }

    private static EntityType<? extends Mob> body(Rising.Body b) {
        return switch (b) {
            case FLESH -> EntityType.ZOMBIE;
            case BONES -> EntityType.SKELETON;
            case MOULDERED -> EntityType.BOGGED;
            case DROWNED -> EntityType.DROWNED;
        };
    }

    /** The dead keep what they hold to fight with, never armour, and drop none of it (no vanilla gear, rule 7). */
    private static void bare(Mob mob) {
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.HUMANOID_ARMOR) mob.setItemSlot(slot, ItemStack.EMPTY);
            mob.setDropChance(slot, 0F);
        }
        mob.setCanPickUpLoot(false);
        mob.setPersistenceRequired();
    }

    /** Uneasy dead are slow to it; vengeful ones hunt fast and hit hard. */
    private static void wrath(Mob mob, Restless.Wrath wrath) {
        switch (wrath) {
            case UNEASY -> mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, -1, 0, false, false));
            case RESTLESS -> { }
            case VENGEFUL -> {
                mob.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SPEED, -1, 0, false, false));
                mob.addEffect(new MobEffectInstance(MobEffects.DAMAGE_BOOST, -1, 0, false, false));
            }
        }
    }

    /** The cell of a risen dead's headstone. */
    private static Optional<DelveLayout.Cell> graveOf(DelvePlanned planned, DelveLayout layout, Restless.Risen r) {
        Optional<Delve.Room> room = planned.delve().room(r.room());
        if (room.isEmpty()) return Optional.empty();
        List<Delve.Content> contents = room.get().contents();
        return layout.things().stream()
                .filter(t -> t.room() == r.room() && t.index() >= 0 && t.index() < contents.size()
                        && contents.get(t.index()).equals(r.grave()))
                .map(DelveLayout.Thing::at).findFirst();
    }

    /** A free cell beside a grave, two blocks of air on a floor, {@code skip} free cells in (so the nameless stand apart). */
    private static Optional<BlockPos> beside(ServerLevel level, BlockPos origin, DelveLayout layout, DelveLayout.Cell g,
                                             int skip) {
        Optional<DelveLayout.Box> box = layout.roomAt(g);
        int seen = 0;
        for (int ring = 1; ring <= 3; ring++) {
            for (int dx = -ring; dx <= ring; dx++) {
                for (int dz = -ring; dz <= ring; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != ring) continue;
                    DelveLayout.Cell c = new DelveLayout.Cell(g.x() + dx, g.y(), g.z() + dz);
                    if (box.isPresent() && !box.get().contains(c)) continue;
                    BlockPos p = origin.offset(c.x(), c.y(), c.z());
                    if (!level.isEmptyBlock(p) || !level.isEmptyBlock(p.above())
                            || level.getBlockState(p.below()).isAir()) continue;
                    if (seen++ >= skip) return Optional.of(p);
                }
            }
        }
        return Optional.empty();
    }

    /** The last of a room's dead lies down: a grave key for each player who stood in the delve meanwhile. */
    private static void fell(LivingDeathEvent e) {
        if (!(e.getEntity().level() instanceof ServerLevel level)) return;
        CompoundTag data = e.getEntity().getPersistentData();
        if (!data.contains(TAG, Tag.TAG_INT_ARRAY)) return;
        int[] a = data.getIntArray(TAG);
        if (a.length != 2) return;
        Set<UUID> owed = DelveRisings.get(level.getServer()).fell(new DelveRisings.At(a[0], a[1]));
        if (owed.isEmpty()) return;
        DelveQuests.onDeadFell(level, a[0], e.getSource().getEntity());
        BlockPos at = e.getEntity().blockPosition();
        for (int i = 0; i < owed.size(); i++) {
            ItemEntity drop = new ItemEntity(level, at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, key(a[0]));
            drop.setDefaultPickUpDelay();
            level.addFreshEntity(drop);
        }
        level.playSound(null, at, SoundEvents.TRIAL_SPAWNER_EJECT_ITEM, SoundSource.BLOCKS, 1.0F, 0.8F);
    }

    /** A grave key: it opens only its own delve's strongbox. */
    static ItemStack key(int site) {
        ItemStack s = new ItemStack(Items.TRIAL_KEY);
        s.set(DataComponents.ITEM_NAME, Component.translatable("exile_legends.item_name.grave_key"));
        CustomData.update(DataComponents.CUSTOM_DATA, s, t -> t.putInt(KEY, site));
        return s;
    }

    /**
     * The delve's strongbox, set down by the builder: a vault in the hoard or the deepest room whose dead rise, keyed to
     * this delve's grave keys, sharing out the delve's gear of its band ({@link Rising#strongboxGrade}). None in a delve
     * whose dead lie still.
     */
    static void strongbox(ServerLevel level, BlockPos origin, DelvePlanned planned, DelveLayout layout) {
        OptionalInt room = Rising.strongbox(planned.delve(), planned.risen());
        if (room.isEmpty()) return;
        Optional<DelveLayout.Box> box = layout.box(room.getAsInt());
        Optional<ResourceKey<LootTable>> table = share(level.getServer(), Rising.strongboxGrade(planned.delve()));
        if (box.isEmpty() || table.isEmpty()) return;
        DelveLayout.Box b = box.get();
        int cx = (b.min().x() + b.max().x()) / 2, cz = (b.min().z() + b.max().z()) / 2;
        List<DelveLayout.Cell> cells = new ArrayList<>();
        for (int x = b.min().x() + 1; x < b.max().x(); x++) {
            for (int z = b.min().z() + 1; z < b.max().z(); z++) cells.add(new DelveLayout.Cell(x, b.min().y(), z));
        }
        cells.sort(Comparator.comparingInt(c -> Math.abs(c.x() - cx) + Math.abs(c.z() - cz)));
        for (DelveLayout.Cell c : cells) {
            BlockPos p = origin.offset(c.x(), c.y(), c.z());
            if (!level.isEmptyBlock(p) || !level.isEmptyBlock(p.above()) || level.getBlockState(p.below()).isAir()) continue;
            // faces the way in: +z runs inward, so its front looks back along -z
            level.setBlock(p, Blocks.VAULT.defaultBlockState().setValue(VaultBlock.FACING, Direction.NORTH), Block.UPDATE_CLIENTS);
            if (level.getBlockEntity(p) instanceof VaultBlockEntity vault) {
                vault.setConfig(new VaultConfig(table.get(), OPENS, CLOSES, key(planned.site()), Optional.empty()));
                vault.setChanged();
            }
            return;
        }
    }

    /** The nearest delve gear table at or below {@code grade}. */
    private static Optional<ResourceKey<LootTable>> share(MinecraftServer server, int grade) {
        for (int act = Math.max(0, grade); act >= 0; act--) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileLegends.MOD_ID, "delve/goods/gear/act_" + act);
            ResourceKey<LootTable> key = ResourceKey.create(Registries.LOOT_TABLE, id);
            if (server.reloadableRegistries().getLootTable(key) != LootTable.EMPTY) return Optional.of(key);
        }
        return Optional.empty();
    }
}
