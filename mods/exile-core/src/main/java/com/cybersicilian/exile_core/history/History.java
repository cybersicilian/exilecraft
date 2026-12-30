package com.cybersicilian.exile_core.history;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.annals.Event;
import com.cybersicilian.exile.rules.annals.Recall;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.ExileServices;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.skills.ExileSkills;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * The History skill (docs/history-skill.md): what a character has learned of the world's Chronicle, and how. A place
 * gives up a glimpse of what happened there, or all of it to a good historian; a thing seen, a page of the Chronicle, a
 * memorial or a townsperson's tale tells it whole. The Ledger's History page draws it on a timeline. The Chronicle is
 * {@link ExileServices#chronicle()}: Exile Legends' today, the realms' own history too once it runs in game (#1421).
 */
public final class History {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<Annals>> ANNALS = ATTACHMENTS.register("annals",
            () -> AttachmentType.serializable(Annals::new).copyOnDeath().build());

    public static final ResourceLocation LEARN = act("learn_history"), GLIMPSE = act("glimpse_history"), READ_ACCOUNT = act("read_account");
    public static final String SKILL = "history";
    /** What a major event is worth over a minor one, as the act's level. */
    static final int MAJOR = 4;
    static final int LOOK_EVERY = 40;
    static final double LECTURE_RANGE = 16;

    /** Each player's last chunk looked over, so standing still costs nothing. */
    private record Visit(UUID character, String dimension, long section, int reach) {}
    private static final Map<UUID,Visit> LOOKED = new ConcurrentHashMap<>();

    private History() {}

    private static ResourceLocation act(String name) { return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, name); }

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % LOOK_EVERY == 0 && NicheActs.real(p)) look(p, false);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            LOOKED.remove(e.getEntity().getUUID());
            com.cybersicilian.exile_core.ledger.HistoryPage.forget(e.getEntity().getUUID());
        });
    }

    static int level(ServerPlayer p) { return ExileSkills.level(p, Skill.require(SKILL)); }

    private static List<? extends Event> events(MinecraftServer server) { return ExileServices.chronicle().events(server); }

    /** What the ground around a player tells: checked when they come into a new chunk. Public so GameTests can step it. */
    public static void look(ServerPlayer p, boolean again) {
        int reach = Recall.reach(ExileSkills.bonus(p,"history.reach"),ExileSkills.has(p,"history.ground_sense"));
        String dim = p.level().dimension().location().toString();
        var here = new Visit(Characters.id(p),dim,SectionPos.asLong(p.blockPosition()),reach);
        Visit last = LOOKED.put(p.getUUID(),here);
        if (!again && here.equals(last)) return;
        Annals annals = p.getData(ANNALS);
        for (Event e : List.copyOf(events(p.server))) {
            if (!e.within(dim, p.getX(), p.getZ(), reach) || annals.knows(e.id())) continue;
            if (Recall.onGround(level(p), e.major()) == Recall.State.KNOWN) learn(p, e);
            else if (annals.glimpse(e.id())) NicheActs.credit(p, GLIMPSE, null, 0);
        }
    }

    /** The player learns of an event; false when they knew it. */
    public static boolean learn(ServerPlayer p, Event e) {
        if (!NicheActs.real(p) || !take(p, e)) return false;
        if (ExileSkills.has(p, "history.lecture")) {
            for (ServerPlayer o : p.serverLevel().players()) {
                if (o != p && NicheActs.real(o) && o.distanceToSqr(p) <= LECTURE_RANGE * LECTURE_RANGE) take(o, e);
            }
        }
        return true;
    }

    private static boolean take(ServerPlayer p, Event e) {
        Annals annals = p.getData(ANNALS);
        if (!annals.learn(e.id())) return false;
        if (annals.full()) {
            LongSet ids = new LongOpenHashSet();
            for (Event on : events(p.server)) ids.add(on.id());
            annals.keep(ids);
        }
        NicheActs.credit(p, LEARN, null, e.major() ? MAJOR : 0);
        p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.4f, 1.3f);
        return true;
    }

    /** Something has just gone on record: whoever it concerns, whoever is near, and those word always reaches learn it. */
    public static void happened(MinecraftServer server, Event e) {
        for (ServerPlayer p : server.getPlayerList().getPlayers()) {
            boolean saw = e.within(p.level().dimension().location().toString(), p.getX(), p.getZ(), Recall.WITNESS);
            boolean theirs = e.people().contains(p.getUUID()) || e.people().contains(Characters.id(p));
            if (saw || theirs || e.major() && level(p) >= Recall.WORD_AT) learn(p, e);
        }
    }

    /** A day's reading of the Chronicle: its newest lines not yet known, the major ones first. */
    public static void study(ServerPlayer p) {
        if (!NicheActs.real(p)) return;
        long day = com.cybersicilian.exile_core.calendar.WorldCalendar.today(p.server);
        int left = Recall.linesADay(level(p), ExileSkills.has(p, "history.annalist"));
        Annals annals = p.getData(ANNALS);
        if (annals.studiedOn == day || annals.studiedOn == Long.MIN_VALUE
                && NicheActs.memo(p).getLong("chronicle") == p.level().getDayTime()/24000L + 1) return;
        List<? extends Event> all = List.copyOf(events(p.server));
        for (boolean major : new boolean[] {true, false}) {
            for (int i = all.size() - 1; i >= 0 && left > 0; i--) {
                Event e = all.get(i);
                if (e.major() == major && !annals.knows(e.id()) && learn(p,e)) {
                    annals.studiedOn = day;
                    left--;
                }
            }
        }
    }

    /** One successful telling per listener and day, across all speakers and towns. */
    public static Optional<String> oralHistory(ServerPlayer p, BlockPos at, int radius) {
        if (!ExileSkills.has(p,"history.oral_history")) return Optional.empty();
        var annals = p.getData(ANNALS);
        long day = com.cybersicilian.exile_core.calendar.WorldCalendar.today(p.server);
        if (annals.heardOn == day) return Optional.empty();
        var line = tale(p,at,radius);
        if (line.isPresent()) annals.heardOn = day;
        return line;
    }

    /** A tale someone has to tell of the country round them, that this player didn't know: learned, and written out. */
    public static Optional<String> tale(ServerPlayer p, BlockPos at, int radius) {
        Annals annals = p.getData(ANNALS);
        String dim = p.level().dimension().location().toString();
        Event best = null;
        for (Event e : events(p.server)) {
            if (annals.knows(e.id()) || !e.within(dim, at.getX(), at.getZ(), radius)) continue;
            if (best == null || e.major() && !best.major() || e.major() == best.major()) best = e;   // the newest, a major one first
        }
        if (best == null) return Optional.empty();
        String line = ExileServices.chronicle().line(p.server,best);
        return !line.isBlank() && learn(p,best) ? Optional.of(line) : Optional.empty();
    }

    /** The player reads of one event by its id (a memorial carved with it). */
    public static void read(ServerPlayer p, long id) {
        for (Event e : events(p.server)) {
            if (e.id() == id) {
                learn(p, e);
                return;
            }
        }
    }
}
