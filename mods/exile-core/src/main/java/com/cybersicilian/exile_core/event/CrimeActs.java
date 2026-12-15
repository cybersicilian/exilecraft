package com.cybersicilian.exile_core.event;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.crime.Arson;
import com.cybersicilian.exile_core.crime.Bounty;
import com.cybersicilian.exile_core.crime.Graves;
import com.cybersicilian.exile_core.crime.Looting;
import com.cybersicilian.exile_core.crime.Stores;
import com.cybersicilian.exile_core.skills.ExileSkills;
import java.util.function.BiPredicate;
import java.util.function.Predicate;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.IEventBus;

/**
 * The crime niche skills that need no law yet (#1501, docs/progression/skills-niche-6.md): the acts, the places they
 * happen, and Exile Legends' way in. The skills themselves live in {@code crime/}: {@link Looting} (searching a foe your
 * side felled), {@link Stores} (Plundering and Grave Robbing: carrying goods off from a hostile camp's or a crypt's
 * containers), {@link Graves} (the dead a robbed grave wakes), {@link Arson} (a hostile camp set alight, or once the
 * law owns rooms, someone else's) and {@link Bounty} (named raid leaders, credited by Legends). Which skill an act
 * trains, and how much, is data ({@code exile/act_xp/crime.json}).
 *
 * <p>Nothing ticks per player beyond Arson's Pyromaniac check every two seconds: a fallen foe is kept until it is
 * searched or its window passes, a container is judged when its menu closes, and a fire at its lighting.
 * Co-op: none of these acts on a player. Bodies are only ever mobs, camps and crypts are worldgen or Legends', and a
 * fire in a player's home trains nothing and reports nothing.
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

    /** Exile Legends' raid leaders' camps (none without it): hostile camps no structure tag knows. */
    private static volatile BiPredicate<ServerLevel, BlockPos> leaderCamp = (level, pos) -> false;
    /** Exile Legends' delves (none without it): tombs no structure tag knows, whose graves are grave goods (#1553). */
    private static volatile BiPredicate<ServerLevel, BlockPos> tomb = (level, pos) -> false;
    /** Exile Legends' camps whose raid leader is dead (none without it): Plundering's First Pick (#1553). */
    private static volatile BiPredicate<ServerLevel, BlockPos> fallenCamp = (level, pos) -> false;
    /** Told of every first take of plunder from a store (Exile Legends counts them by the camp's force, #1553). */
    private static final java.util.List<java.util.function.BiConsumer<ServerPlayer, BlockPos>> PLUNDER_HEARD =
            new java.util.concurrent.CopyOnWriteArrayList<>();

    private CrimeActs() {}

    /** Registers the crime skills' listeners on the game bus. */
    public static void init(IEventBus game) {
        game.register(new Looting());
        game.register(new Stores());
        game.register(new Graves());
        game.register(new Arson());
        game.register(new Bounty());
    }

    public static void provideLeaderCamps(BiPredicate<ServerLevel, BlockPos> camps) { leaderCamp = camps; }

    /** Exile Legends' delves are crypts too: their graves and hoards train Grave Robbing (#1553). */
    public static void provideTombs(BiPredicate<ServerLevel, BlockPos> tombs) { tomb = tombs; }

    /** Exile Legends names the camps whose leader has fallen: their stores are First Pick's (#1553). */
    public static void provideFallenCamps(BiPredicate<ServerLevel, BlockPos> camps) { fallenCamp = camps; }

    /** Whether {@code pos} lies in a camp whose raid leader is dead. */
    public static boolean inFallenCamp(ServerLevel level, BlockPos pos) { return fallenCamp.test(level, pos); }

    /** Hears every first take of plunder from a store: the taker and the store's spot. */
    public static void onPlunder(java.util.function.BiConsumer<ServerPlayer, BlockPos> heard) { PLUNDER_HEARD.add(heard); }

    /** {@code p} carried plunder off from the store at {@code pos} for the first time. */
    public static void plundered(ServerPlayer p, BlockPos pos) {
        for (java.util.function.BiConsumer<ServerPlayer, BlockPos> heard : PLUNDER_HEARD) heard.accept(p, pos);
    }

    /** Exile Legends' raid bands (none without it): raiders whose fall Looting's Battlefield reaches. */
    public static void provideRaiders(Predicate<Entity> raiders) { Looting.provideRaiders(raiders); }

    static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, path); }

    /** A crime skill's level, by id; 0 when the pack has no such skill. */
    public static int level(ServerPlayer p, String skill) {
        return Skill.byId(skill).map(s -> ExileSkills.level(p, s)).orElse(0);
    }

    public static boolean inCamp(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, CAMPS).isValid() || leaderCamp.test(level, pos);
    }

    public static boolean inCrypt(ServerLevel level, BlockPos pos) {
        return level.structureManager().getStructureWithPieceAt(pos, CRYPTS).isValid() || tomb.test(level, pos);
    }

    /** What taking from a container at {@code pos} trains: a crypt's grave goods, a hostile camp's plunder, or nothing. */
    public static @Nullable ResourceLocation stores(ServerLevel level, BlockPos pos) {
        if (inCrypt(level, pos)) return GRAVE_ROB;
        return inCamp(level, pos) ? PLUNDER : null;
    }

    /**
     * A named raid leader hunted down by {@code hunter} (Legends' raid leader death, the kill that drops its trophy).
     * {@code returns} is how many raids it led before; one that escaped and came back pays more. Until the law's
     * board (#1427) carries wanted posters, the kill is the claim.
     */
    public static void bountyHunted(@Nullable Player hunter, int returns) {
        NicheActs.credit(hunter, BOUNTY, null, Math.max(0, returns));
    }

    /** Whether a No Escape hunter has a named foe pinned in the fight: Legends keeps such a leader from slipping away. */
    public static boolean pinned(Entity foe) { return Bounty.pinned(foe); }

    /** Legends' leader fled toward {@code camp}: its hunter's Trail is the first stretch of the way (Bounty Hunting 70). */
    public static void escaped(Entity foe, BlockPos camp) { Bounty.escaped(foe, camp); }
}
