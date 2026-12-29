package com.cybersicilian.exile_core.tongue;

import com.cybersicilian.exile.rules.gadget.Trinkets;
import com.cybersicilian.exile_core.trinket.Pieces;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.character.Species;
import com.cybersicilian.exile.rules.names.Fluency;
import com.cybersicilian.exile.rules.names.Tongue;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.character.BoonVerbs;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.character.FlawEvents;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.event.NicheMakes;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.viewer.ViewerTables;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.network.chat.Component;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.AddReloadListenerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Linguistics (docs/languages.md): what a listener makes of a line in another tongue, and what they learn by it. Words
 * asks here for every spoken line ({@link #speech}) and every page ({@link #page}); the answer rides along in the packet
 * and the client writes the line as they hear it. Speakers of a tongue talk among themselves near a player they haven't
 * noticed ({@link #mutter}), which is how a tongue is picked up.
 */
public final class Hearing {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    public static final Supplier<AttachmentType<TongueStudy>> STUDY = ATTACHMENTS.register("tongue_study",
            () -> AttachmentType.serializable(TongueStudy::new).copyOnDeath().build());

    public static final ResourceLocation OVERHEAR = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "overhear"),
            DECIPHER = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "decipher");
    public static final String SKILL = "linguistics";
    /** Ticks between lines of one tongue that teach anything. */
    static final long LESSON_GAP = 400;
    static final int MUTTER_EVERY = 200, MUTTER_ODDS = 3;
    static final double MUTTER_RANGE = 12, INTERPRETER_RANGE = 8, MARGINALIA = 3;

    private Hearing() {}

    public static void init(IEventBus modBus) {
        ATTACHMENTS.register(modBus);
        ViewerTables.share(Tongues.FOLDER, Tongues.INSTANCE::load);
        NeoForge.EVENT_BUS.addListener((AddReloadListenerEvent e) -> {
            e.addListener(Tongues.INSTANCE);
            e.addListener(TongueCultures.INSTANCE);
        });
        TongueBooks.init();
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post e) -> {
            if (e.getEntity() instanceof ServerPlayer p && p.tickCount % MUTTER_EVERY == 0 && NicheActs.real(p)
                    && p.getRandom().nextInt(MUTTER_ODDS) == 0) mutter(p);
        });
    }

    private static int level(ServerPlayer p) { return ExileSkills.level(p, Skill.require(SKILL)); }

    /** Whether a character was born to a tongue, by species or its people's culture. */
    public static boolean born(Player p, Tongue t) {
        Species s = Characters.species(p);
        return s != null && Tongues.born(s.id(), s.culture()).contains(t);
    }

    /** The share of a tongue's words this player knows, by birth, ear and study. */
    public static double known(ServerPlayer p, Tongue t) {
        if (born(p, t)) return 1;
        TongueStudy study = p.getData(STUDY);
        double learned = Fluency.study(study.points(t.id()), study.kin(t), ExileSkills.has(p, "linguistics.cognates"));
        double known = Fluency.known(level(p), ExileSkills.bonus(p, "linguistics.ear"), learned);
        // The coast peoples understand their ancestral deep tongue even before studying Cognates (#3680).
        if (t.id().equals("deepsong") && Tongues.get("tide").filter(coast -> born(p, coast)).isPresent()) {
            known = Math.max(known, 0.5);
        }
        return known;
    }

    /** What they know, what an earring in their ear makes out, or what an interpreter beside them does. */
    public static double withHelp(ServerPlayer p, Tongue t) {
        double best = known(p, t);
        for (var book : p.getHandSlots()) if (t.id().equals(book.getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("exile_phrases"))) best = Math.max(best, .15);
        if (best < 1 && Pieces.wears(p, Trinkets.Verb.LISTEN)) best = Trinkets.listen(best);   // the Listener's Earring
        if (best >= 1) return best;
        for (ServerPlayer o : p.serverLevel().players()) {
            if (o != p && o.distanceToSqr(p) <= INTERPRETER_RANGE * INTERPRETER_RANGE && ExileSkills.has(o, "linguistics.interpreter")) {
                best = Math.max(best, known(o, t));
            }
        }
        return best;
    }

    /** Whether a character speaks a people's tongue well enough to be heard out (the Fair Speech perk). */
    public static boolean speaksFair(ServerPlayer p, String people) {
        return p != null && ExileSkills.has(p, "linguistics.fair_speech")
                && Tongues.ofPeople(people).filter(t -> known(p, t) >= Fluency.FLUENT).isPresent();
    }

    /** How a spoken line reaches this player; hearing it teaches them. */
    public static Heard speech(ServerPlayer p, Entity speaker) {
        Tongue t = Tongues.of(speaker).orElse(null);
        return t == null ? Heard.PLAIN : speech(p, t);
    }

    /** How a page in a tongue reaches this player; the first reading of each teaches them. */
    public static Heard page(ServerPlayer p, String tongue, String what) {
        Tongue t = Tongues.get(tongue).orElse(null);
        if (t == null) return Heard.PLAIN;
        double known = withHelp(p, t);
        if (known(p, t) < 1) {
            var learned = NicheActs.memo(p).getList("deciphered", net.minecraft.nbt.Tag.TAG_STRING);
            if (!learned.contains(net.minecraft.nbt.StringTag.valueOf(what)) && FlawEvents.needsReview(p, what)) {
                // Keep familiar words and interpreters. Only a supported reading consumes the first lesson.
                return new Heard(t.id(), (float) known, 0, false);
            }
            if (NicheMakes.firstTime(p, "deciphered", what)) {
                learn(p, t, Fluency.PAGE * (ExileSkills.has(p, "linguistics.marginalia") ? MARGINALIA : 1), DECIPHER);
            }
        }
        return new Heard(t.id(), (float) Fluency.reading(level(p), known), (float) Fluency.guess(level(p)), false);
    }

    private static void learn(ServerPlayer p, Tongue t, double points, ResourceLocation act) {
        p.getData(STUDY).add(t.id(), points * (1 + ExileSkills.bonus(p, "linguistics.study"))
                * (Characters.has(p, BoonVerbs.POLYGLOT) ? 2 : 1));
        NicheActs.credit(p, act, null, 0);
    }

    /**
     * Someone near who hasn't noticed this player says one of their people's lines. A townsperson or traveller of one
     * of the playable species mutters in the tongue they were born to, among their own: the player hears it as far as
     * they know it, like any speaker of it. Public so GameTests can call it.
     */
    public static boolean mutter(ServerPlayer p) {
        List<Mob> near = p.serverLevel().getEntitiesOfClass(Mob.class, p.getBoundingBox().inflate(MUTTER_RANGE),
                m -> m.isAlive() && m.getTarget() == null && muttered(m).filter(t -> !t.mutters().isEmpty()).isPresent());
        if (near.isEmpty()) return false;
        RandomSource r = p.getRandom();
        Mob who = near.get(r.nextInt(near.size()));
        Tongue t = muttered(who).orElseThrow();
        List<String> lines = t.mutters();
        Component line = Component.translatable(lines.get(r.nextInt(lines.size())));
        if (Tongues.of(who).isPresent()) com.cybersicilian.exile_core.cue.Words.say(who, line);
        else com.cybersicilian.exile_core.cue.Words.overheard(p, who, line, t);   // a townsperson's own tongue
        return true;
    }

    /** The tongue a speaker mutters in: its type's, or the one it was born to. */
    private static java.util.Optional<Tongue> muttered(Entity who) {
        return Tongues.of(who).or(() -> Tongues.birth(who));
    }

    /** How a line in a tongue the speaker was born to (not its type's) reaches this player; hearing it teaches them. */
    public static Heard speech(ServerPlayer p, Tongue t) {
        if (!NicheActs.real(p)) return Heard.PLAIN;
        double own = known(p, t), known = withHelp(p, t);
        if (own < 1 && NicheActs.rationed(p, "tongue:" + t.id(), LESSON_GAP)) learn(p, t, 1, OVERHEAR);
        return new Heard(t.id(), (float) known, (float) Fluency.guess(level(p)), ExileSkills.has(p, "linguistics.good_ear"));
    }
}
