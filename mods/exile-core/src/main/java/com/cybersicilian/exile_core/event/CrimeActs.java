package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.crime.Crime;
import com.cybersicilian.exile.rules.crime.CrimeKind;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.BiPredicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.FireChargeItem;
import net.minecraft.world.item.FlintAndSteelItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.scores.Team;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerContainerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;

/**
 * The crime niche skills that need no law yet (#1501, docs/progression/skills-niche-6.md): Looting (searching a foe
 * your side killed), Plundering and Grave Robbing (carrying goods off from a hostile camp's or a crypt's containers),
 * Arson (setting a hostile camp alight, or, once the law owns rooms, someone else's room) and Bounty Hunting (a named
 * raid leader hunted down, credited by Exile Legends). Which skill an act trains, and how much, is data
 * ({@code exile/act_xp/crime.json}). Nothing ticks: a fallen foe is kept for 30 seconds and pruned when the next one
 * falls or is searched, and a container's contents are judged once, when its menu closes.
 *
 * <p>Co-op: none of these acts on a player. Bodies are only ever mobs ({@code #exile_core:niche/searchable}), camps
 * and crypts are worldgen or Legends' raiders', and a fire in a player's home trains nothing and reports nothing.
 */
public final class CrimeActs {
    public static final ResourceLocation LOOT_BODY = id("loot_body"), PLUNDER = id("plunder"), GRAVE_ROB = id("grave_rob"),
            ARSON = id("arson"), BOUNTY = id("bounty");
    /** Armed humanoids whose pockets are worth turning out. */
    public static final TagKey<EntityType<?>> SEARCHABLE = TagKey.create(Registries.ENTITY_TYPE, id("niche/searchable"));
    /** Hostile camps, pirate ships and raider forts: their stores are plunder, and setting them alight is no crime. */
    public static final TagKey<Structure> CAMPS = TagKey.create(Registries.STRUCTURE, id("niche/hostile_camps"));
    /** Crypts, tombs and graveyards: their coffins and chests hold grave goods. */
    public static final TagKey<Structure> CRYPTS = TagKey.create(Registries.STRUCTURE, id("niche/crypts"));

    static final long BODY_TICKS = 600, ARSON_GAP = 200;
    static final double SEARCH_REACH = 2.5, WITNESS_RADIUS = 16;
    static final int MAX_BODIES = 64, ITEMS_PER_LEVEL = 8, MAX_LEVEL = 8, PENDING = -1;
    /** On a container's block entity: the players who have already carried goods off from it. */
    static final String TAKERS = "exile_taken_by";

    /** A fallen foe that can still be searched: where, when, by whose side, and what its pockets hold. */
    record Body(ResourceKey<Level> dim, Vec3 at, long tick, UUID killer, @Nullable String team, ResourceLocation type,
                List<ItemStack> pockets) {}

    /** A container a player right-clicked ({@code carried} {@link #PENDING}), then what they carried when it opened. */
    record Opening(ResourceKey<Level> dim, BlockPos pos, long tick, int carried) {}

    private static final Deque<Body> BODIES = new ArrayDeque<>();
    private static final Map<UUID, Opening> OPENINGS = new HashMap<>();

    /** Exile Legends' raid leaders' camps (none without it): hostile camps no structure tag knows. */
    private static volatile BiPredicate<ServerLevel, BlockPos> leaderCamp = (level, pos) -> false;

    public static void provideLeaderCamps(BiPredicate<ServerLevel, BlockPos> camps) { leaderCamp = camps; }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    static boolean inCamp(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, CAMPS).isValid() || leaderCamp.test(level, pos);
    }

    // ---- Looting ------------------------------------------------------------------------------------------------

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onKill(LivingDeathEvent e) {
        if (e.isCanceled() || !NicheActs.real(e.getSource().getEntity())) return;
        LivingEntity dead = e.getEntity();
        if (dead.getType().is(SEARCHABLE) && dead.level() instanceof ServerLevel level) {
            fell(level, dead, e.getSource(), (ServerPlayer) e.getSource().getEntity());
        }
    }

    /**
     * Keeps a fallen foe for 30 seconds with its pockets rolled now: {@code exile_core:pockets/<namespace>/<path>}
     * when the pack defines one for its kind, else its own loot table once more.
     */
    public static void fell(ServerLevel level, LivingEntity dead, DamageSource source, ServerPlayer killer) {
        if (!level.getGameRules().getBoolean(GameRules.RULE_DOMOBLOOT)) return;
        prune(level.getGameTime());
        if (BODIES.size() >= MAX_BODIES) BODIES.pollFirst();
        Team team = killer.getTeam();
        ResourceLocation type = BuiltInRegistries.ENTITY_TYPE.getKey(dead.getType());
        BODIES.addLast(new Body(level.dimension(), dead.position(), level.getGameTime(), killer.getUUID(),
                team == null ? null : team.getName(), type, pockets(level, dead, source, killer, type)));
    }

    private static List<ItemStack> pockets(ServerLevel level, LivingEntity dead, DamageSource source, ServerPlayer killer,
                                           ResourceLocation type) {
        var tables = level.getServer().reloadableRegistries();
        LootTable table = tables.getLootTable(ResourceKey.create(Registries.LOOT_TABLE,
                id("pockets/" + type.getNamespace() + "/" + type.getPath())));
        if (table == LootTable.EMPTY) table = tables.getLootTable(dead.getLootTable());
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, dead)
                .withParameter(LootContextParams.ORIGIN, dead.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, source)
                .withOptionalParameter(LootContextParams.ATTACKING_ENTITY, source.getEntity())
                .withOptionalParameter(LootContextParams.DIRECT_ATTACKING_ENTITY, source.getDirectEntity())
                .withParameter(LootContextParams.LAST_DAMAGE_PLAYER, killer)
                .withLuck(killer.getLuck())
                .create(LootContextParamSets.ENTITY);
        return List.copyOf(table.getRandomItems(params));
    }

    private static void prune(long now) {
        while (!BODIES.isEmpty() && now - BODIES.peekFirst().tick() > BODY_TICKS) BODIES.pollFirst();
    }

    /** Sneak-use, empty-handed, by a fresh body: search it (and lick nothing). Any other use of a container is noted. */
    @SubscribeEvent
    public void onUseBlock(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        ServerPlayer p = (ServerPlayer) e.getEntity();
        boolean bare = e.getHand() == InteractionHand.MAIN_HAND && p.isShiftKeyDown() && e.getItemStack().isEmpty();
        if (bare && search(p, level, e.getPos())) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
        } else if (level.getBlockEntity(e.getPos()) != null) {
            OPENINGS.put(p.getUUID(), new Opening(level.dimension(), e.getPos().immutable(), level.getGameTime(), PENDING));
        }
    }

    /** Turns out the pockets of the freshest body within reach of {@code at} that this player's side felled. */
    public static boolean search(ServerPlayer p, ServerLevel level, BlockPos at) {
        prune(level.getGameTime());
        Vec3 spot = Vec3.atCenterOf(at);
        for (Iterator<Body> it = BODIES.descendingIterator(); it.hasNext(); ) {
            Body b = it.next();
            if (!b.dim().equals(level.dimension()) || b.at().distanceTo(spot) > SEARCH_REACH || !ourSide(p, b)) continue;
            it.remove();
            for (ItemStack s : b.pockets()) {
                ItemStack left = s.copy();
                if (!p.getInventory().add(left)) p.drop(left, false);
            }
            level.playSound(null, at, SoundEvents.BUNDLE_REMOVE_ONE, SoundSource.PLAYERS, 0.8F, 0.9F);
            NicheActs.credit(p, LOOT_BODY, b.type(), 0);
            return true;
        }
        return false;
    }

    private static boolean ourSide(Player p, Body b) {
        Team mine = p.getTeam();
        return b.killer().equals(p.getUUID()) || b.team() != null && mine != null && b.team().equals(mine.getName());
    }

    // ---- Plundering and Grave Robbing -------------------------------------------------------------------------

    /** A menu opened the tick a container was right-clicked: if it stands in a camp or a crypt, count what's carried. */
    @SubscribeEvent
    public void onOpen(PlayerContainerEvent.Open e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !(p.level() instanceof ServerLevel level)) return;
        Opening o = OPENINGS.remove(p.getUUID());
        if (o == null || o.tick() != level.getGameTime() || !o.dim().equals(level.dimension())) return;
        if (stores(level, o.pos()) != null) OPENINGS.put(p.getUUID(), new Opening(o.dim(), o.pos(), o.tick(), carried(p)));
    }

    /** The menu closed: whatever the player carries now beyond what they came with was carried off. */
    @SubscribeEvent
    public void onClose(PlayerContainerEvent.Close e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getContainer() == p.inventoryMenu) return;
        Opening o = OPENINGS.remove(p.getUUID());
        if (o == null || o.carried() == PENDING || !(p.level() instanceof ServerLevel level) || !o.dim().equals(level.dimension())) return;
        int gained = carried(p) + e.getContainer().getCarried().getCount() - o.carried();
        ResourceLocation act = stores(level, o.pos());
        if (gained > 0 && act != null) carriedOff(p, level, o.pos(), act, gained);
    }

    /** What taking from a container at {@code pos} trains: a crypt's grave goods, a hostile camp's plunder, or nothing. */
    static @Nullable ResourceLocation stores(ServerLevel level, BlockPos pos) {
        if (level.structureManager().getStructureWithPieceAt(pos, CRYPTS).isValid()) return GRAVE_ROB;
        return inCamp(level, pos) ? PLUNDER : null;
    }

    /** The first goods this player carries off from this container train {@code act}; level is the items by eights. */
    public static void carriedOff(ServerPlayer p, ServerLevel level, BlockPos pos, ResourceLocation act, int items) {
        BlockEntity be = level.getBlockEntity(pos);
        if (be == null) return;
        CompoundTag data = be.getPersistentData();
        ListTag takers = data.getList(TAKERS, Tag.TAG_INT_ARRAY);
        Tag me = NbtUtils.createUUID(p.getUUID());
        if (takers.contains(me)) return;
        takers.add(me);
        data.put(TAKERS, takers);
        be.setChanged();
        NicheActs.credit(p, act, null, Math.min(MAX_LEVEL, items / ITEMS_PER_LEVEL));
    }

    private static int carried(Player p) {
        Inventory inv = p.getInventory();
        int n = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) n += inv.getItem(i).getCount();
        return n;
    }

    // ---- Arson ---------------------------------------------------------------------------------------------------

    /** Flint and steel or a fire charge set against a flammable block (Firemaking trains as well, in NicheActs). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLight(PlayerInteractEvent.RightClickBlock e) {
        if (e.isCanceled() || !(e.getLevel() instanceof ServerLevel level) || !NicheActs.real(e.getEntity())) return;
        Item held = e.getItemStack().getItem();
        if (!(held instanceof FlintAndSteelItem || held instanceof FireChargeItem)) return;
        Direction face = e.getFace() == null ? Direction.UP : e.getFace();
        BlockState state = level.getBlockState(e.getPos());
        if (state.isFlammable(level, e.getPos(), face) && BaseFireBlock.canBePlacedAt(level, e.getPos().relative(face), face)) {
            setAlight((ServerPlayer) e.getEntity(), level, e.getPos());
        }
    }

    /**
     * A fire set to the flammable block at {@code pos}. A hostile camp's trains Arson and is no crime; a room the law
     * says someone else owns trains it and reports {@link CrimeKind#ARSON} with whoever sees. A player's home counts
     * for nothing. True when it was arson.
     */
    public static boolean setAlight(ServerPlayer p, ServerLevel level, BlockPos pos) {
        if (NicheActs.homeOwnerAt(level, pos).isPresent()) return false;
        boolean camp = inCamp(level, pos);
        Optional<UUID> owner = camp ? Optional.empty() : ExileServices.crimes().ownerOf(level, pos);
        if (!camp && owner.map(p.getUUID()::equals).orElse(true)) return false;
        owner.ifPresent(o -> ExileServices.crimes().report(level, pos, Crime.of(CrimeKind.ARSON, p.getUUID(), o, 0),
                ExileServices.sight().witnesses(level, p, WITNESS_RADIUS).stream().map(LivingEntity::getUUID).toList()));
        if (NicheActs.rationed(p, "arson", ARSON_GAP)) {
            NicheActs.credit(p, ARSON, BuiltInRegistries.BLOCK.getKey(level.getBlockState(pos).getBlock()), 0);
        }
        return true;
    }

    // ---- Bounty Hunting (Exile Legends) ------------------------------------------------------------------------

    /**
     * A named raid leader hunted down by {@code hunter} (Legends' raid leader death, the kill that drops its trophy).
     * {@code returns} is how many raids it led before; one that escaped and came back pays more. Until the law's
     * board (#1427) carries wanted posters, the kill is the claim.
     */
    public static void bountyHunted(@Nullable Player hunter, int returns) {
        NicheActs.credit(hunter, BOUNTY, null, Math.max(0, returns));
    }

    // ---- housekeeping -------------------------------------------------------------------------------------------

    @SubscribeEvent
    public void onLogout(PlayerEvent.PlayerLoggedOutEvent e) { OPENINGS.remove(e.getEntity().getUUID()); }

    @SubscribeEvent
    public void onStopped(ServerStoppedEvent e) {
        BODIES.clear();
        OPENINGS.clear();
    }
}
