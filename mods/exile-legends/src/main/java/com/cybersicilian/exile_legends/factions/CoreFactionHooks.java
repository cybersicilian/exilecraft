package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile.rules.order.CoreStandings;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_commons.resident.ResidentDefinition;
import com.cybersicilian.exile_commons.resident.SpecialistArrivals;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.calendar.WorldCalendar;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.realm.RealmRumours;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/**
 * The core factions in the world (#2112, #3306, #3307, #3308, docs/factions.md § Joining and ranks): loads
 * {@link CoreFactions} and {@link OrderLineAdapter}, swears a character to a faction locked to towns (the Hollowed),
 * lets its bands spare the sworn ({@link #sworn}, read by {@link FactionHooks}'s kin rule), takes standing from a
 * sworn character who kills one of their own, gives an order line's titles their rank and standing ({@link #title}),
 * checks rank powers ({@link #has}), rallies and enlists Hollowed bands for Raider/Captain/Warlord's Hand, delivers
 * Starwatch and Vigil dispatches by letter, gates each faction quartermaster's wares in {@link TownShop} by the
 * buyer's held rank, and writes each standing and rank in the Ledger's Diary.
 *
 * <p>Swearing to the Hollowed (#3308): sneak and use a member with an empty hand while Illager-kin ({@code KINSHIP}),
 * walk in beside the Hollowed Defector ({@code exile_frontier:hollowed_defector}, {@code DEFECTOR}), or hand an evoker
 * a totem of undying ({@code BARGAIN}) in the Hollow Spire's sigil hall ({@code exile_wilderness:capital_hollowed},
 * enforced whenever the citadel structure is registered in a structure-generating world).
 */
public final class CoreFactionHooks {
    /** Standing a sworn character loses for killing one of their own people (struck first or not). */
    public static final int KILLED_KIN = 10;
    /** Specialist id of the Hollowed Defector (#557, #3308). */
    public static final String DEFECTOR_SPECIALIST = "exile_frontier:hollowed_defector";
    /** Hollowed citadel structure holding the Hollow Spire and its sigil hall (docs/capitals.md, #3308). */
    public static final ResourceKey<Structure> HOLLOW_SPIRE = ResourceKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath("exile_wilderness", "capital_hollowed"));
    /** Power ids named in {@code legends/core_factions/*.json} (#3306). */
    public static final String TOLLS_WAIVED = "tolls_waived",
            ROAD_WARDEN = "road_warden",
            CHAMPION = "champion",
            COUNCIL_CHANCELLOR = "council_chancellor",
            GREAT_GLASS = "great_glass",
            ENVOY = "envoy",
            RUMOUR_LETTERS = "rumour_letters",
            PROVOST_VOICE = "provost_voice",
            BANDS_SPARE = "bands_spare",
            RIDE_WITH_BAND = "ride_with_band",
            COMMAND_SQUADS = "command_squads",
            WARLORD_HAND = "warlord_hand",
            CELLS_OPEN = "cells_open",
            CELL_LETTERS = "cell_letters",
            RINGER_BOOKS = "ringer_books",
            RINGER = "ringer";

    private static final String KEY = "exile_legends.core_faction.";
    private static final String QM_PREFIX = "exile_legends:";
    private static final String QM_SUFFIX = "_quartermaster";
    private static final String MAIL_RUMOUR_DAY = "exile_legends.mail_rumour_day";
    private static final String MAIL_CELL_DAY = "exile_legends.mail_cell_day";
    private static final String MAIL_RINGER_DAY = "exile_legends.mail_ringer_day";
    private static final int LETTER_CHECK_TICKS = 200;
    private static final double RALLY_RANGE = 24.0;
    private static final double WARLORD_MUSTER_RANGE = 16.0;
    private static final double DEFECTOR_RANGE = 16.0;
    private static final int SIGIL_REACH = 12;

    private CoreFactionHooks() {
    }

    public static void register(IEventBus game) {
        game.addListener((AddReloadListenerEvent e) -> {
            e.addListener(CoreFactions.INSTANCE);
            e.addListener(OrderLineAdapter.INSTANCE);
        });
        game.addListener(CoreFactionHooks::onInteract);
        game.addListener(CoreFactionHooks::onDeath);
        game.addListener(CoreFactionHooks::onDamage);
        game.addListener(CoreFactionHooks::onTick);
        SpecialistArrivals.registerKind("core_faction", CoreFactionHooks::quartermasterNeed);
        TownShop.hideWareWhen(CoreFactionHooks::hideQuartermasterWare);
        LedgerNotes.source(CoreFactionHooks::notes);
    }

    // --- API ---

    /**
     * Whether {@code player}'s character holds any core faction rank granting {@code power} now (both earned and
     * backed by the standing that rank requires, {@link CoreStandings#rank}).
     */
    public static boolean has(Player player, String power) {
        if (!(player instanceof ServerPlayer sp) || power == null || power.isEmpty()) return false;
        CoreStandings rules = CoreStandingData.get(sp.server).rules();
        UUID id = Characters.id(sp);
        for (CoreFaction f : CoreFactions.INSTANCE.all()) {
            int held = rules.rank(id, f);
            for (int r = 1; r <= held; r++) {
                if (power.equals(f.rank(r).power())) return true;
            }
        }
        return false;
    }

    /** The rank {@code player}'s character holds now with {@code factionId}, or 0 if none. */
    public static int rank(Player player, String factionId) {
        if (!(player instanceof ServerPlayer sp) || factionId == null || factionId.isEmpty()) return 0;
        return CoreFactions.INSTANCE.get(factionId)
                .map(f -> CoreStandingData.get(sp.server).rules().rank(Characters.id(sp), f)).orElse(0);
    }

    /**
     * Whether {@code viewer} sees a member's hidden mark (the Vigil, {@code cells_open}): plain factions always show;
     * hidden factions show to a character holding rank 1+ ({@link #CELLS_OPEN}) or during a law inquiry.
     */
    public static boolean seesMark(Player viewer, String factionId, boolean inquiry) {
        Optional<CoreFaction> f = CoreFactions.INSTANCE.get(factionId);
        if (f.isEmpty()) return false;
        if (!f.get().hidden() || inquiry) return true;
        if (!(viewer instanceof ServerPlayer sp)) return false;
        return CoreStandingData.get(sp.server).rules().seesMark(Characters.id(sp), f.get(), false)
                || ("vigil".equals(factionId) && has(sp, CELLS_OPEN));
    }

    /**
     * Whether the player's character is sworn to the core faction fronting {@code people} and still holds its
     * {@code bands_spare} standing: its bands leave them be.
     */
    public static boolean sworn(Player player, Faction people) {
        if (!(player instanceof ServerPlayer sp)) return false;
        return CoreFactions.INSTANCE.ofPeople(people.id()).map(c -> {
            CoreStandings rules = CoreStandingData.get(sp.server).rules();
            UUID id = Characters.id(sp);
            if (!rules.spared(id, c)) return false;
            return !BANDS_SPARE.equals(c.rank(1).power()) || has(sp, BANDS_SPARE);
        }).orElse(false);
    }

    /**
     * An order line's titled beat done for {@code faction} (a core faction id, its order file's {@code faction}):
     * earns the title's rank and the standing to hold it ({@link CoreStandings#award}). Returns whether the rank rose.
     * The order-line adapter calls this when a beat's {@code title} reward is given.
     */
    public static boolean title(ServerPlayer player, String faction, Reward.Title.Rank rank) {
        Optional<CoreFaction> f = CoreFactions.INSTANCE.get(faction);
        if (f.isEmpty()) return false;
        boolean rose = CoreStandingData.get(player.server).award(Characters.id(player), f.get(), rank);
        if (rose) {
            int held = CoreStandingData.get(player.server).rules().rank(Characters.id(player), f.get());
            if (held > 0) com.cybersicilian.exile_core.cue.Words.letter(player, name(f.get()).getString(), name(f.get()).getString(),
                    Component.translatable(KEY + "ranked", name(f.get()), Component.translatable(f.get().rank(held).title())));
        }
        return rose;
    }

    /** Swears the character to {@code f} by {@code way}; false if already sworn or the faction takes no such oath. */
    public static boolean swear(ServerPlayer player, CoreFaction f, CoreFaction.Oath way) {
        CoreStandingData d = CoreStandingData.get(player.server);
        UUID id = Characters.id(player);
        if (d.rules().spared(id, f) || !d.swear(id, f, way)) return false;
        com.cybersicilian.exile_core.cue.Words.letter(player, name(f).getString(), name(f).getString(), Component.translatable(KEY + "sworn", name(f)));
        return true;
    }

    /**
     * Hollowed Captain ({@link #COMMAND_SQUADS}) / Warlord's Hand ({@link #WARLORD_HAND}): enlists a Hollowed fighter
     * into Exile Command so posts and squads can order it without an allied town. The Warlord's Hand musters every
     * nearby un-enlisted Hollowed fighter within {@link #WARLORD_MUSTER_RANGE} blocks at once.
     */
    public static boolean enlistBand(ServerLevel level, ServerPlayer player, PathfinderMob member, Faction people) {
        if (!CommandUnits.loaded() || !has(player, COMMAND_SQUADS)) return false;
        boolean enlisted = enlistOne(member, people, player);
        if (has(player, WARLORD_HAND)) {
            for (PathfinderMob near : level.getEntitiesOfClass(PathfinderMob.class,
                    member.getBoundingBox().inflate(WARLORD_MUSTER_RANGE),
                    m -> m != member && m.isAlive()
                            && Factions.INSTANCE.ofMember(type(m)).filter(people::equals).isPresent())) {
                if (enlistOne(near, people, player)) enlisted = true;
            }
        }
        if (enlisted) {
            Cue.say(member, Component.translatable(KEY + "band_enlisted"));
            Cue.done(level, member.blockPosition());
        }
        return enlisted;
    }

    private static boolean enlistOne(PathfinderMob mob, Faction people, ServerPlayer captain) {
        CompoundTag d = mob.getPersistentData();
        if (!d.getString(FactionHooks.ROLE).isEmpty()) return false;
        d.putString(FactionHooks.ROLE, "band");
        d.putString(Envoys.FACTION, people.id());
        if (mob.getTarget() == captain) mob.setTarget(null);
        CommandUnits.enlist(mob);
        return true;
    }

    public static Component name(CoreFaction f) {
        return Component.translatable(KEY + f.id());
    }

    // --- events ---

    /**
     * Sneak-use on a member of a sworn faction's people: swears an oath when unsworn, or enlists the fighter into
     * Exile Command squads when already sworn and holding {@link #COMMAND_SQUADS} with an empty hand.
     */
    public static void onInteract(PlayerInteractEvent.EntityInteract event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !player.isShiftKeyDown()
                || event.getHand() != InteractionHand.MAIN_HAND || !(event.getTarget() instanceof LivingEntity member)
                || !(member.level() instanceof ServerLevel level)) return;
        String type = type(member);
        Optional<Faction> people = Factions.INSTANCE.ofMember(type);
        Optional<CoreFaction> core = people.flatMap(p -> CoreFactions.INSTANCE.ofPeople(p.id())).filter(CoreFaction::sworn);
        if (core.isEmpty()) return;
        ItemStack hand = event.getItemStack();
        if (hand.isEmpty() && member instanceof PathfinderMob mob
                && CoreStandingData.get(player.server).rules().spared(Characters.id(player), core.get())
                && has(player, COMMAND_SQUADS) && mob.getPersistentData().getString(FactionHooks.ROLE).isEmpty()) {
            event.setCanceled(true);
            event.setCancellationResult(InteractionResult.SUCCESS);
            if (!enlistBand(level, player, mob, people.get())) Cue.no(player, member, Why.TURNED);
            return;
        }
        Optional<CoreFaction.Oath> way = way(level, player, people.get(), core.get(), member, hand, spireRequired(level));
        if (way.isEmpty()) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
        if (!swear(player, core.get(), way.get())) {
            Cue.no(player, member, Why.TURNED);
            return;
        }
        if (way.get() == CoreFaction.Oath.BARGAIN) hand.consume(1, player);
        if (member instanceof Mob mob && mob.getTarget() == player) mob.setTarget(null);
        Cue.done(level, member.blockPosition());
    }

    /**
     * The way this character can swear here (#3308): kinship with an empty hand, walking in beside the Hollowed
     * Defector ({@link #DEFECTOR_SPECIALIST}) with an empty hand, or the faction's bargain in hand (requiring the
     * Hollow Spire's sigil hall when {@code requireSpire} is true).
     */
    static Optional<CoreFaction.Oath> way(ServerLevel level, Player player, Faction people, CoreFaction core,
                                          LivingEntity member, ItemStack hand, boolean requireSpire) {
        if (hand.isEmpty() && core.oaths().contains(CoreFaction.Oath.KINSHIP) && FactionHooks.kin(player, people)) {
            return Optional.of(CoreFaction.Oath.KINSHIP);
        }
        if (hand.isEmpty() && core.oaths().contains(CoreFaction.Oath.DEFECTOR) && defectorNear(level, player, member)) {
            return Optional.of(CoreFaction.Oath.DEFECTOR);
        }
        if (!hand.isEmpty() && core.oaths().contains(CoreFaction.Oath.BARGAIN)) {
            Optional<CoreFactions.Bargain> b = CoreFactions.INSTANCE.bargain(core);
            String item = BuiltInRegistries.ITEM.getKey(hand.getItem()).toString();
            if (b.isPresent() && b.get().with().contains(type(member)) && b.get().item().equals(item)) {
                if (!requireSpire || atHollowSpire(level, member.blockPosition())) {
                    return Optional.of(CoreFaction.Oath.BARGAIN);
                }
            }
        }
        return Optional.empty();
    }

    /** Whether a Hollowed Defector townsperson ({@link #DEFECTOR_SPECIALIST}) walks in beside the player or member. */
    static boolean defectorNear(ServerLevel level, Player player, LivingEntity member) {
        MinecraftServer server = level.getServer();
        for (TownspersonEntity e : level.getEntitiesOfClass(TownspersonEntity.class,
                member.getBoundingBox().inflate(DEFECTOR_RANGE), LivingEntity::isAlive)) {
            if (e.distanceToSqr(player) > DEFECTOR_RANGE * DEFECTOR_RANGE
                    || e.distanceToSqr(member) > DEFECTOR_RANGE * DEFECTOR_RANGE) continue;
            if (Towns.find(server, e.getUUID())
                    .map(f -> DEFECTOR_SPECIALIST.equals(f.person().specialist)).orElse(false)) {
                return true;
            }
        }
        return false;
    }

    /**
     * Whether a world enforces the Hollow Spire place check for bargains: true whenever the Hollowed citadel
     * structure ({@link #HOLLOW_SPIRE}) is registered and this world generates structures.
     */
    static boolean spireRequired(ServerLevel level) {
        return level.getServer().getWorldData().worldGenOptions().generateStructures()
                && level.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(HOLLOW_SPIRE);
    }

    /**
     * Whether {@code pos} stands in the Hollow Spire's sigil hall: beside its sigil ({@link #besideSigil}), and inside
     * {@link #HOLLOW_SPIRE} where the citadel structure is registered (it is not in a world without Exile Wilderness).
     */
    static boolean atHollowSpire(ServerLevel level, BlockPos pos) {
        boolean hasCapital = level.registryAccess().registryOrThrow(Registries.STRUCTURE).containsKey(HOLLOW_SPIRE);
        if (hasCapital && !level.structureManager().getStructureWithPieceAt(pos, h -> h.is(HOLLOW_SPIRE)).isValid()) {
            return false;
        }
        return besideSigil(level, pos);
    }

    /** Whether a chiseled blackstone sigil framed in polished blackstone bricks is within reach of {@code pos}. */
    static boolean besideSigil(ServerLevel level, BlockPos pos) {
        boolean sigil = false, bricks = false;
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-SIGIL_REACH, -4, -SIGIL_REACH),
                pos.offset(SIGIL_REACH, 8, SIGIL_REACH))) {
            var state = level.getBlockState(p);
            if (state.is(Blocks.CHISELED_POLISHED_BLACKSTONE)) sigil = true;
            else if (state.is(Blocks.POLISHED_BLACKSTONE_BRICKS)) bricks = true;
            if (sigil && bricks) return true;
        }
        return false;
    }

    /** A sworn character who kills one of their own people stands the worse with the faction. */
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity dead = event.getEntity();
        if (!(dead.level() instanceof ServerLevel) || !(event.getSource().getEntity() instanceof ServerPlayer killer)) return;
        Optional<Faction> people = Factions.INSTANCE.ofMember(type(dead));
        Optional<CoreFaction> core = people.flatMap(p -> CoreFactions.INSTANCE.ofPeople(p.id()));
        if (core.isEmpty()) return;
        CoreStandingData d = CoreStandingData.get(killer.server);
        UUID id = Characters.id(killer);
        if (d.rules().spared(id, core.get())) d.move(id, core.get(), -KILLED_KIN);
    }

    /**
     * Hollowed Raider ({@link #RIDE_WITH_BAND}): when a Raider attacks or is struck by a non-Hollowed, non-player mob,
     * nearby Hollowed band members rally to target that foe.
     */
    public static void onDamage(LivingDamageEvent.Post event) {
        LivingEntity victim = event.getEntity();
        Entity attacker = event.getSource().getEntity();
        if (!(victim.level() instanceof ServerLevel level)) return;
        ServerPlayer raider;
        LivingEntity foe;
        if (attacker instanceof ServerPlayer sp && !(victim instanceof Player)) {
            raider = sp;
            foe = victim;
        } else if (victim instanceof ServerPlayer sp && attacker instanceof LivingEntity le && !(le instanceof Player)) {
            raider = sp;
            foe = le;
        } else {
            return;
        }
        if (!has(raider, RIDE_WITH_BAND)) return;
        Optional<Faction> hollowed = CoreFactions.INSTANCE.get("hollowed")
                .flatMap(c -> Factions.INSTANCE.get(c.people()));
        if (hollowed.isEmpty()) return;
        if (Factions.INSTANCE.ofMember(type(foe)).filter(hollowed.get()::equals).isPresent()) return;
        for (Mob m : level.getEntitiesOfClass(Mob.class, raider.getBoundingBox().inflate(RALLY_RANGE),
                m -> m.isAlive() && m != foe && !(m.getTarget() instanceof Player)
                        && Factions.INSTANCE.ofMember(type(m)).filter(hollowed.get()::equals).isPresent())) {
            m.setTarget(foe);
        }
    }

    /** Once an in-game day, delivers sealed dispatches to Starwatch Keepers/Provost and Vigil Keepers/Bells. */
    public static void onTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % LETTER_CHECK_TICKS != 57) return;
        long today = WorldCalendar.today(server);
        for (ServerPlayer sp : server.getPlayerList().getPlayers()) {
            if (sp.isSpectator()) continue;
            CompoundTag data = sp.getPersistentData();
            if (has(sp, RUMOUR_LETTERS) && (!data.contains(MAIL_RUMOUR_DAY) || data.getLong(MAIL_RUMOUR_DAY) < today)
                    && RealmRumours.mail(sp)) {
                data.putLong(MAIL_RUMOUR_DAY, today);
            }
            if (has(sp, CELL_LETTERS) && (!data.contains(MAIL_CELL_DAY) || data.getLong(MAIL_CELL_DAY) < today)
                    && RealmRumours.mailCell(sp)) {
                data.putLong(MAIL_CELL_DAY, today);
            }
            if (has(sp, RINGER_BOOKS) && (!data.contains(MAIL_RINGER_DAY) || data.getLong(MAIL_RINGER_DAY) < today)
                    && RealmRumours.mailRingerBook(sp)) {
                data.putLong(MAIL_RINGER_DAY, today);
            }
        }
    }

    // --- quartermasters (#3307) ---

    /** The core faction whose quartermaster {@code person} is ({@code exile_legends:<id>_quartermaster}), if any. */
    static Optional<CoreFaction> quartermasterOf(Townsperson person) {
        String id = person.specialist;
        if (id == null || !id.startsWith(QM_PREFIX) || !id.endsWith(QM_SUFFIX)) return Optional.empty();
        String coreId = id.substring(QM_PREFIX.length(), id.length() - QM_SUFFIX.length());
        return CoreFactions.INSTANCE.get(coreId);
    }

    /** Arrival kind {@code core_faction}: ready once any character holds rank 1+ with the named core faction. */
    static SpecialistArrivals.Need quartermasterNeed(ServerLevel level, SettlementData.Town town,
                                                     ResidentDefinition.Arrival arrival) {
        Optional<CoreFaction> f = arrival.flag().flatMap(CoreFactions.INSTANCE::get);
        if (f.isEmpty()) {
            return new SpecialistArrivals.Need(Component.translatable("exile_legends.arrival.core_faction_missing",
                    arrival.flag().orElse("?")), false);
        }
        CoreStandings rules = CoreStandingData.get(level.getServer()).rules();
        boolean met = rules.entries().stream()
                .anyMatch(r -> r.faction().equals(f.get().id()) && rules.rank(r.character(), f.get()) >= 1);
        return new SpecialistArrivals.Need(Component.translatable("exile_legends.arrival.core_faction", name(f.get())), met);
    }

    /**
     * Per-buyer gate for {@link TownShop}: hides any core-faction quartermaster ware listed in the faction's
     * {@code stock} unless {@code customer} holds the rank that opens it ({@link CoreStandings#stock}).
     */
    static boolean hideQuartermasterWare(ServerLevel level, SettlementData.Town town, Townsperson person,
                                         @Nullable Player customer, ResidentDefinition.Ware ware) {
        Optional<CoreFaction> core = quartermasterOf(person);
        if (core.isEmpty()) return false;
        String itemId = ware.item().toString();
        boolean rankGated = core.get().stock().stream().anyMatch(s -> s.item().equals(itemId));
        if (!rankGated) return false;
        if (customer == null) return true;
        List<String> open = CoreStandingData.get(level.getServer()).rules().stock(Characters.id(customer), core.get());
        return !open.contains(itemId);
    }

    // --- the Ledger ---

    /** One Diary line per core faction the character has anything with: name, the rank they hold, standing. */
    static List<LedgerNotes.Note> notes(ServerPlayer player) {
        CoreStandings rules = CoreStandingData.get(player.server).rules();
        UUID id = Characters.id(player);
        List<LedgerNotes.Note> out = new ArrayList<>();
        for (CoreFaction f : CoreFactions.INSTANCE.all()) {
            CoreStandings.Entry e = rules.entry(id, f);
            if (e.equals(CoreStandings.Entry.NONE)) continue;
            int held = rules.rank(id, f);
            Component rank = held > 0 ? Component.translatable(f.rank(held).title())
                    : Component.translatable(KEY + "no_rank");
            String key = e.earned() > held ? KEY + "ledger_lapsed" : KEY + "ledger";
            out.add(new LedgerNotes.Note(key, LedgerNotes.UNDATED,
                    List.of(name(f), rank, Component.literal(Integer.toString(e.standing())))));
        }
        return out;
    }

    private static String type(Entity e) {
        return BuiltInRegistries.ENTITY_TYPE.getKey(e.getType()).toString();
    }
}
