package com.cybersicilian.exile_core.lockpick;

import com.cybersicilian.exile.rules.lockpick.LockRules;
import com.cybersicilian.exile.rules.lockpick.LockTier;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.mojang.serialization.Codec;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.scores.PlayerTeam;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Where the locks are and who they keep out (#1431). A lock is a record on its chunk (no block variants, so every
 * wood's door, trapdoor and gate and every container takes one alike), keyed by the door's lower half. A double chest
 * is locked when either half is.
 *
 * <p>Besides fitted locks, a door or container the law says someone owns ({@code ExileServices.crimes().ownerOf}) is
 * locked at night as a town iron lock. Commons has no room-to-owner map yet, so the law (#1427) either answers
 * {@code ownerOf} for town rooms or fits town locks itself with {@link #fitTownLock}.
 */
public final class Locks {
    /** How long a picked lock stays open to its picker, in ticks (a minute). */
    public static final long PASS_TICKS = 1200;

    private static final DeferredRegister<AttachmentType<?>> TYPES =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    private static final Codec<Map<Long, LockRecord>> CODEC = LockRecord.At.CODEC.listOf().xmap(list -> {
        Map<Long, LockRecord> m = new HashMap<>();
        for (LockRecord.At at : list) m.put(at.pos(), at.lock());
        return m;
    }, m -> m.entrySet().stream().map(e -> new LockRecord.At(e.getKey(), e.getValue())).toList());

    /** Per chunk: fitted locks by position. Saved only when it holds one. */
    public static final Supplier<AttachmentType<Map<Long, LockRecord>>> LOCKS = TYPES.register("locks",
            () -> AttachmentType.<Map<Long, LockRecord>>builder(() -> new HashMap<>()).serialize(CODEC, m -> !m.isEmpty()).build());

    /** A different character, dimension or replacement lock needs its own pass. */
    private record Pass(UUID character, net.minecraft.resources.ResourceKey<Level> world, long pos, LockRecord lock) {}
    private static final Map<UUID, Map<Pass, Long>> PASSES = new ConcurrentHashMap<>();

    private Locks() {}

    static void init(IEventBus modBus) {
        TYPES.register(modBus);
    }

    /** A door, trapdoor, fence gate, or any block that holds items. */
    public static boolean lockable(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof DoorBlock || s.getBlock() instanceof TrapDoorBlock || s.getBlock() instanceof FenceGateBlock)
            return true;
        if (!s.hasBlockEntity()) return false;
        return level.getBlockEntity(pos) instanceof Container
                || level.getCapability(Capabilities.ItemHandler.BLOCK, pos, s, null, null) != null;
    }

    /** The position a lock on {@code pos} is kept under: a door's lower half. */
    public static BlockPos key(Level level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER) return pos.below();
        return pos.immutable();
    }

    /** The lock on {@code pos}: a fitted one, else the law's town lock on an owned door or container, else none. */
    public static Optional<LockRecord> at(ServerLevel level, BlockPos pos) {
        BlockPos k = key(level, pos);
        Optional<LockRecord> fitted = fitted(level, k);
        if (fitted.isEmpty()) {
            BlockPos other = otherChestHalf(level, k);
            if (other != null) fitted = fitted(level, other);
        }
        if (fitted.isPresent()) return fitted;
        if (!lockable(level, k)) return Optional.empty();
        return ExileServices.crimes().ownerOf(level, k).map(owner -> new LockRecord(owner, LockTier.IRON,
                isPlayer(level, owner), true, k.asLong() ^ owner.getMostSignificantBits()));
    }

    private static Optional<LockRecord> fitted(ServerLevel level, BlockPos k) {
        LevelChunk c = level.getChunkAt(k);
        if (!c.hasData(LOCKS)) return Optional.empty();
        LockRecord r = c.getData(LOCKS).get(k.asLong());
        if (r != null && !lockable(level, k)) {   // the door or chest is gone: so is its lock
            c.getData(LOCKS).remove(k.asLong());
            c.setUnsaved(true);
            return Optional.empty();
        }
        return Optional.ofNullable(r);
    }

    private static BlockPos otherChestHalf(ServerLevel level, BlockPos pos) {
        BlockState s = level.getBlockState(pos);
        if (!(s.getBlock() instanceof ChestBlock) || s.getValue(ChestBlock.TYPE) == ChestType.SINGLE) return null;
        Direction d = ChestBlock.getConnectedDirection(s);
        return pos.relative(d);
    }

    /** Fits a lock (replacing any there); returns the one it replaced. */
    public static Optional<LockRecord> fit(ServerLevel level, BlockPos pos, LockRecord lock) {
        BlockPos k = key(level, pos);
        LevelChunk c = level.getChunkAt(k);
        LockRecord was = c.getData(LOCKS).put(k.asLong(), lock);
        c.setUnsaved(true);
        return Optional.ofNullable(was);
    }

    /**
     * The law's hook (#1427): a townsperson's, house's or settlement's lock on a door or container of theirs, shut at
     * night. Commons calls this for each owned room's doors and containers once it knows which rooms are whose.
     */
    public static void fitTownLock(ServerLevel level, BlockPos pos, UUID owner, LockTier tier) {
        fit(level, pos, new LockRecord(owner, tier, false, true, level.random.nextLong()));
    }

    /** Takes the fitted lock off {@code pos}; returns it. */
    public static Optional<LockRecord> remove(ServerLevel level, BlockPos pos) {
        BlockPos k = key(level, pos);
        Optional<LockRecord> r = fitted(level, k);
        if (r.isEmpty()) {
            BlockPos other = otherChestHalf(level, k);
            if (other != null && fitted(level, other).isPresent()) k = other;
            else return Optional.empty();
        }
        LevelChunk c = level.getChunkAt(k);
        LockRecord was = c.getData(LOCKS).remove(k.asLong());
        c.setUnsaved(true);
        return Optional.ofNullable(was);
    }

    /** Whether {@code player} holds the key: the owner, a member of the owner's house (docs/companies.md), or someone on the owner's team. */
    public static boolean keyHolder(ServerLevel level, LockRecord lock, ServerPlayer player) {
        if (Characters.is(player, lock.owner())) return true;
        if (!lock.player()) return false;
        UUID account = Characters.account(level.getServer(), lock.owner());   // teams are the account's
        if (account.equals(player.getUUID())) return false;   // the account's other sleepers hold no key (Ian, 1 Dec)
        if (com.cybersicilian.exile_core.company.Fellows.housemate(player, lock.owner())) return true;   // a house's locks are all its members'
        PlayerTeam mine = player.getTeam();
        if (mine == null || com.cybersicilian.exile_core.company.PartyTeams.ours(mine)) return false;   // a party's team shares no keys (#3013)
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(account);
        if (online != null) return mine.equals(online.getTeam());
        return level.getServer().getProfileCache() != null && level.getServer().getProfileCache().get(account)
                .map(profile -> mine.equals(level.getScoreboard().getPlayersTeam(profile.getName()))).orElse(false);
    }

    /** Whether the lock on {@code pos} keeps {@code player} out right now. */
    public static boolean keepsOut(ServerLevel level, BlockPos pos, ServerPlayer player) {
        Optional<LockRecord> lock = at(level, pos);
        return lock.isPresent() && keepsOut(level, pos, lock.get(), player);
    }

    static boolean keepsOut(ServerLevel level, BlockPos pos, LockRecord lock, ServerPlayer player) {
        if (player.isCreative() || player.isSpectator()) return false;
        if (!LockRules.shut(lock.nightly(), level.getDayTime())) return false;
        if (keyHolder(level, lock, player)) return false;
        if (com.cybersicilian.exile_core.skills.FieldSociety.invited(player, pos, lock)) return false;
        return passUntil(level, player, pos, lock) == 0;
    }

    /** Lets {@code player} through the lock at {@code pos} until game time {@code until} (they picked it). */
    public static void grantPass(ServerLevel level, ServerPlayer player, BlockPos pos, long until) {
        at(level,pos).ifPresent(lock -> PASSES.computeIfAbsent(player.getUUID(), u -> new ConcurrentHashMap<>())
                .put(new Pass(Characters.id(player),level.dimension(),key(level,pos).asLong(),lock),until));
    }

    public static long passUntil(ServerLevel level, ServerPlayer player, BlockPos pos) {
        return at(level,pos).map(lock -> passUntil(level,player,pos,lock)).orElse(0L);
    }

    private static long passUntil(ServerLevel level, ServerPlayer player, BlockPos pos, LockRecord lock) {
        var mine = PASSES.get(player.getUUID());
        if (mine == null) return 0;
        mine.values().removeIf(until -> until < level.getGameTime());
        BlockPos k = key(level,pos);
        UUID who = Characters.id(player);
        Long until = mine.get(new Pass(who,level.dimension(),k.asLong(),lock));
        BlockPos other = otherChestHalf(level,k);
        if (other != null) {
            var paired = mine.get(new Pass(who,level.dimension(),other.asLong(),lock));
            if (paired != null && (until == null || paired > until)) until = paired;
        }
        return until == null ? 0 : until;
    }

    static void forget(UUID player) {
        PASSES.remove(player);
    }

    /** A UUID the server knows as a player's (online or in its profile cache). */
    public static boolean isPlayer(ServerLevel level, UUID id) {
        var server = level.getServer();
        if (!Characters.account(server, id).equals(id)) return true;   // a sleeper in the register
        if (server.getPlayerList().getPlayer(id) != null) return true;
        return server.getProfileCache() != null && server.getProfileCache().get(id).isPresent();
    }

    /** Every lock fitted in a chunk (for tools and tests). */
    public static List<LockRecord> inChunk(LevelChunk chunk) {
        return chunk.hasData(LOCKS) ? List.copyOf(chunk.getData(LOCKS).values()) : List.of();
    }
}
