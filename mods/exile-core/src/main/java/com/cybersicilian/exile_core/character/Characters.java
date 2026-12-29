package com.cybersicilian.exile_core.character;

import com.cybersicilian.exile.rules.Background;
import com.cybersicilian.exile.rules.Progress;
import com.cybersicilian.exile.rules.body.Sickness;
import com.cybersicilian.exile.rules.character.Effects;
import com.cybersicilian.exile.rules.character.Flaw;
import com.cybersicilian.exile.rules.character.Roster;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile.rules.character.TraitBalance;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.skills.SkillTable;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.ChatFormatting;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;
import org.jetbrains.annotations.Nullable;

/**
 * Characters (docs/characters.md): an account keeps up to {@link CharacterConfig#slots} sleepers, one awake at a time, each
 * made at creation with a species, a background, boons and flaws. This class holds the character attachment, the
 * levers every character carries ({@link #effects}) and the API other systems use: {@link #id} for anything kept per
 * character, {@link #sicknessScale}, {@link #created}. Waking and making sleepers is {@link Sleepers}; the swap itself
 * is {@link SleeperSwap}.
 */
public final class Characters {
    static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);

    /** Who the body is. Synced to every client that sees the player, for the nameplate. */
    public static final Supplier<AttachmentType<CharacterData>> DATA = ATTACHMENTS.register("character",
            () -> AttachmentType.serializable(CharacterData::new).copyOnDeath().sync(new CharacterData.Sync()).build());

    private static final String MODIFIER_PREFIX = "character/";
    private static volatile HandOverPlace place;
    /** The attribute lever set last put on each player, so a tick only touches modifiers when it changed. */
    private static final Map<UUID, List<Effects.AttributeMod>> APPLIED = new ConcurrentHashMap<>();

    private Characters() {}

    public static void init(IEventBus modBus, ModContainer container) {
        ATTACHMENTS.register(modBus);
        CharacterConfig.register(container);
        CharacterNet.init(modBus);
        IEventBus game = NeoForge.EVENT_BUS;
        game.addListener((AddReloadListenerEvent e) -> e.addListener(CharacterTable.INSTANCE));
        game.addListener(net.neoforged.bus.api.EventPriority.HIGH, (PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) Sleepers.onLogin(p);
        });
        game.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p && !(p instanceof FakePlayer)) Sleepers.onLogout(p);
            APPLIED.remove(e.getEntity().getUUID());
        });
        game.addListener((PlayerEvent.PlayerRespawnEvent e) -> {
            APPLIED.remove(e.getEntity().getUUID());
            if (e.getEntity() instanceof ServerPlayer p) applyLevers(p);
        });
        game.addListener(SleeperSwap::onRespawnPosition);
        OnePattern.init(game);
        game.addListener(Characters::onDamage);
        game.addListener(Characters::onName);
        game.addListener(Characters::onTabName);
        game.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % 20 == 0) {
                applyLevers(p);
                CharacterVerbs.tick(p);
                if (!(p instanceof FakePlayer) && p.tickCount % 1200 == 0) Sleepers.refreshList(p);
            }
        });
        CharacterVerbs.init(modBus);
    }

    // ---- API -------------------------------------------------------------------------------------------------------

    /** The character's id: what to key anything kept per character by. The first character's is the account UUID. */
    public static UUID id(Player p) {
        UUID id = p.getData(DATA).id;
        return id != null ? id : p.getUUID();
    }

    /**
     * The online player whose awake character this is, or null: for anything that stored a character id (an owner,
     * a debtor) and needs the player back. A sleeper is not in the world, so it resolves to null like a logged-out one.
     */
    public static @Nullable ServerPlayer awake(MinecraftServer server, UUID character) {
        if (character == null) return null;
        ServerPlayer direct = server.getPlayerList().getPlayer(character);   // the first character's id is the account's
        if (direct != null && character.equals(id(direct))) return direct;
        for (ServerPlayer p : server.getPlayerList().getPlayers()) if (character.equals(id(p))) return p;
        return null;
    }

    /** An entity's id for anything kept about it: a player's character id, any other entity's own UUID. */
    public static UUID idOf(Entity e) { return e instanceof Player p ? id(p) : e.getUUID(); }

    /**
     * The account a character id belongs to, from the sleepers' register; an id the register doesn't know is taken as
     * an account's own (the first character's id is its account's, and data from before characters is keyed so).
     */
    public static UUID account(MinecraftServer server, UUID character) {
        return SleeperRegister.get(server).accountOf(character);
    }

    /** The player's species, or null for a body not yet made (or a species no longer in the data). */
    public static @Nullable Species species(Player p) { return CharacterTable.species().get(p.getData(DATA).species); }

    /** A character's species, awake or asleep (from the sleepers' register), or null when unknown. */
    public static @Nullable Species species(MinecraftServer server, UUID character) {
        ServerPlayer awake = awake(server, character);
        if (awake != null) return species(awake);
        String id = SleeperRegister.get(server).sleeper(character).map(Roster.Sleeper::species).orElse("");
        return CharacterTable.species().get(id);
    }

    /** The faction whose race the player is (Exile Legends' faction id), or empty. */
    public static String kin(Player p) {
        Species s = species(p);
        return s == null ? "" : s.kin();
    }

    /**
     * A stranger's first impression of a character, before anything has happened between them (docs/characters.md
     * § Prejudice): its species' regard from {@code people}, {@link Species#TOWNSFOLK} or a faction id. 0 when unknown.
     */
    public static int regard(MinecraftServer server, UUID character, String people) {
        Species s = server == null ? null : species(server, character);
        ServerPlayer awake = server == null ? null : awake(server, character);
        int regard = s == null ? 0 : s.regard(people);
        if (people.equals(Species.TOWNSFOLK) && awake != null) {
            regard = TraitBalance.townStanding(regard, has(awake, OddVerbs.SILVER_TONGUE),
                    has(awake, FlawVerbs.NOTORIOUS));
        }
        // a linguist who speaks their tongue well is half forgiven for the rest (docs/languages.md, Fair Speech)
        return regard < 0 && com.cybersicilian.exile_core.tongue.Hearing.speaksFair(awake, people) ? regard / 2 : regard;
    }

    /** Whether the player is, right now, the character with this id. */
    public static boolean is(Player p, UUID character) { return character != null && character.equals(id(p)); }

    /** Whether the character is made; until then the body waits (immune to harm) for the creation screen. */
    public static boolean created(Player p) { return p.getData(DATA).created; }

    /** Whether the character has one pattern only: its first death is final ({@link OnePattern}). */
    public static boolean onePattern(Player p) { return p.getData(DATA).onePattern; }

    /** The character's name: its own, or the account's for a body not yet named. */
    public static String name(Player p) {
        String n = p.getData(DATA).name;
        return n.isEmpty() ? p.getGameProfile().getName() : n;
    }

    /** Ties handing over between sleepers to a place (Exile Frontier: the Wake Hall's pods); call during setup. */
    public static void handOverAt(HandOverPlace where) { place = where; }

    /** Whether a sleeper may hand over wherever it stands (no place registered, or the place isn't built). */
    public static boolean anywhere(MinecraftServer server) { return place == null || !place.active(server); }

    /** Whether the player stands where a sleeper may hand over. */
    static boolean atHandOverPlace(ServerPlayer p) { return anywhere(p.getServer()) || place.at(p); }

    /** Players in a barber's chair: who may edit their look away from the pods, and until which game tick. */
    private static final Map<UUID, Long> RESTYLING = new ConcurrentHashMap<>();

    /**
     * Opens the look editor for the player wherever they stand, and lets them save a look for {@code ticks} (a
     * barber's verb in Exile Commons). False when they have no character yet.
     */
    public static boolean openLook(ServerPlayer p, int ticks) {
        if (!created(p)) return false;
        RESTYLING.put(p.getUUID(), p.serverLevel().getGameTime() + ticks);
        CharacterNet.sendLook(p);
        return true;
    }

    /** Whether the player may save a new look now: at the pods, or in a barber's chair. */
    static boolean mayEditLook(ServerPlayer p) {
        if (atHandOverPlace(p)) return true;
        Long until = RESTYLING.get(p.getUUID());
        if (until == null) return false;
        if (p.serverLevel().getGameTime() <= until) return true;
        RESTYLING.remove(p.getUUID());
        return false;
    }

    /** Opens the sleepers' register for the player (Exile Frontier: from a Wake Hall pod). */
    public static void openRegister(ServerPlayer p) { CharacterNet.sendRegister(p); }

    /** Keeps an attachment with the account rather than the character (settings, tutorial state); call during setup. */
    public static void keepWithAccount(ResourceLocation attachment) { SleeperSwap.ACCOUNT_WIDE.add(attachment); }

    /** Every lever the character carries: its species, its flaws (the background's unless bought off) and its feats. */
    public static Effects effects(Player p) {
        CharacterData d = p.getData(DATA);
        List<Effects> parts = new ArrayList<>();
        Species species = CharacterTable.species().get(d.species);
        if (species != null) parts.add(species.effects());
        Map<String, Flaw> flaws = CharacterTable.flaws();
        for (String f : d.flaws) if (flaws.containsKey(f)) parts.add(flaws.get(f).effects());
        if (p instanceof ServerPlayer sp) {
            Progress progress = ExileXp.of(sp).progress();
            Background bg = progress.background() == null ? null : SkillTable.backgrounds().get(progress.background());
            if (bg != null && !progress.flawBoughtOff()) {
                Flaw price = flaws.get(d.classFlaw(bg));
                if (price != null) parts.add(price.effects());
            }
            for (String feat : progress.feats()) parts.add(CharacterTable.feat(feat));
            for (String feat : progress.boons()) parts.add(CharacterTable.feat(feat));
        }
        return Effects.combine(parts);
    }

    /** Current effective verbs include species and background grants as well as chosen feats. */
    public static Set<String> verbs(Player p) { return java.util.Collections.unmodifiableSet(p.getData(DATA).verbs); }

    /** Whether the character carries a named verb ({@link CharacterVerbs}); read on both sides. */
    public static boolean has(Player p, String verb) { return p.getData(DATA).verbs.contains(verb); }

    /** The scale on exposure to a sickness, for body.ExileBody (0: this character never catches it). */
    public static double sicknessScale(ServerPlayer p, Sickness s) { return effects(p).sicknessScale(s); }

    // ---- levers ----------------------------------------------------------------------------------------------------

    /** Puts the character's attribute modifiers and verbs on the body, replacing any it carried; no-op when unchanged. */
    static void applyLevers(ServerPlayer p) {
        Effects fx = effects(p);
        Set<String> verbs = PeopleVerbs.grown(p, fx.verbs());
        CharacterData d = p.getData(DATA);
        if (d.flaws.contains("achromatopsia")) {
            verbs = new java.util.HashSet<>(verbs);
            verbs.add("achromatopsia");
        }
        if (!verbs.equals(d.verbs)) {
            d.verbs = verbs;
            p.syncData(DATA);
        }
        List<Effects.AttributeMod> mods = fx.attributes();
        if (mods.equals(APPLIED.get(p.getUUID()))) return;
        Modifiers.replace(p, MODIFIER_PREFIX, mods);
        APPLIED.put(p.getUUID(), mods);
    }

    /** Forgets what was applied, so the next tick puts the levers on afresh (after a swap or a new sheet). */
    static void reapply(ServerPlayer p) {
        APPLIED.remove(p.getUUID());
        applyLevers(p);
    }

    private static void onDamage(LivingIncomingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p instanceof FakePlayer) return;
        if (Sleepers.awaitingCreation(p)) {   // waiting in the pod for the creation screen
            e.setCanceled(true);
            return;
        }
        DamageSource src = e.getSource();
        if (src instanceof CharacterVerbs.BloodCost) return;
        double scale = effects(p).damageScale(
                id -> src.is(ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id))),
                tag -> src.is(TagKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(tag))));
        if (scale < 1 && has(p, BoonVerbs.WARD) && StrikeVerbs.magic(src)) {
            scale = TraitBalance.wardScale(scale, has(p, CharacterVerbs.DRINKS_MAGIC));
        }
        if (scale == 1) return;
        if (scale <= 0) e.setCanceled(true);
        else e.setAmount((float) (e.getAmount() * scale));
    }

    /**
     * Names read the attachment without creating it: a name is asked for while a player is being placed, before its
     * connection can take the attachment sync (#1746), and a body without character data has no name of its own.
     */
    private static void onName(PlayerEvent.NameFormat e) {
        e.getEntity().getExistingData(DATA).filter(d -> d.created && !d.name.isEmpty())
                .ifPresent(d -> e.setDisplayname(Component.literal(d.name)));
    }

    /** The tab list names both: the character, and the account in grey. */
    private static void onTabName(PlayerEvent.TabListNameFormat e) {
        CharacterData d = e.getEntity().getExistingData(DATA).orElse(null);
        String account = e.getEntity().getGameProfile().getName();
        if (d == null || !d.created || d.name.isEmpty() || d.name.equals(account)) return;
        e.setDisplayName(Component.literal(d.name).append(Component.literal(" (" + account + ")").withStyle(ChatFormatting.GRAY)));
    }

    /** Whether the account played before characters existed: its first character is then its old self. */
    static boolean veteran(ServerPlayer p) {
        Progress progress = ExileXp.of(p).progress();
        return progress.background() != null || progress.characterLevel() > 1
                || p.getStats().getValue(Stats.CUSTOM.get(Stats.PLAY_TIME)) > 20 * 60;
    }

    /**
     * The roster line for the body as it stands now. Every line refresh comes through here (login, logout, create, wake,
     * arrival), so the register notes the clothes the body wears with it, for the door cards (#1969).
     */
    static Roster.Sleeper summary(ServerPlayer p, long lastAwake) {
        CharacterData d = p.getData(DATA);
        var register = SleeperRegister.get(p.server);
        register.dress(id(p), SleeperClothes.of(p));
        register.gossipProof(id(p), has(p, "gossip_proof"));
        String bg = ExileXp.of(p).progress().background();
        return new Roster.Sleeper(id(p), name(p), d.species, bg == null ? "" : bg, ExileXp.of(p).progress().characterLevel(),
                p.level().dimension().location().toString(), p.getBlockX(), p.getBlockY(), p.getBlockZ(), lastAwake, d.created, d.look);
    }
}
