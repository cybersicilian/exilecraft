package com.cybersicilian.exile_legends.realm;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile.rules.artifact.ArtifactCard;
import com.cybersicilian.exile.rules.realm.calc.Index;
import com.cybersicilian.exile.rules.realm.calc.SiteNames;
import com.cybersicilian.exile.rules.realm.model.Artifact;
import com.cybersicilian.exile.rules.realm.model.Holding;
import com.cybersicilian.exile.rules.realm.model.House;
import com.cybersicilian.exile.rules.realm.model.Ids.HoldingId;
import com.cybersicilian.exile.rules.realm.model.Ids.HouseId;
import com.cybersicilian.exile.rules.realm.model.Ids.LandId;
import com.cybersicilian.exile.rules.realm.model.Ids.PersonId;
import com.cybersicilian.exile.rules.realm.model.Person;
import com.cybersicilian.exile.rules.realm.model.Site;
import com.cybersicilian.exile.rules.realm.model.War;
import com.cybersicilian.exile.rules.realm.world.Land;
import com.cybersicilian.exile.rules.realm.world.LandSurvey;
import com.cybersicilian.exile.rules.story.facts.SiteAccount;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.room.RoomsAt;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.history.History;
import com.cybersicilian.exile_core.ledger.LedgerPlaces;
import com.cybersicilian.exile_core.naming.PeopleNames;
import com.cybersicilian.exile_legends.chronicle.Chronicle;
import com.cybersicilian.exile_legends.world.ChronicleData;
import com.cybersicilian.exile_legends.world.ChronicleTemplates;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.LongArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LecternBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.RegisterCommandsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/**
 * The Archive (docs/realms.md R6, #1428): in a town's Archive room (a lectern among six shelves, Commons'
 * {@link RoomType#ARCHIVE}), the bare lectern opens the Chronicle as bound volumes: the houses and their figures, the
 * sites, the realms, the heirlooms and the wars. A name written in a volume is a cross-reference: touching it closes the
 * book and opens the volume it names, so a house leads to its heirlooms and its wars, and those to the places they
 * lie, which a reader marks on the atlas.
 *
 * <p>The volumes are read off the realm records ({@link RealmTrade#index}), the history's sites ({@link RealmData})
 * and the story facts the world was fleshed out with ({@link LoreData}; their Chronicle lines carry the subject as
 * {@code about}). A world without a history has only the Chronicle's own lines to show.
 */
public final class Archive {
    /** How far from the lectern a reader may turn to another volume. */
    private static final double REACH = 8;
    /** The most rows a volume's contents list, and the most lines of the Chronicle a page carries. */
    private static final int ROWS = 160, LINES = 6, WAR_LINES = 40;
    private static final Set<String> WAR_KINDS = Set.of("realm.war_declared", "realm.siege_settled", "realm.peace_made",
            "realm.revolted", "realm.usurped");
    private static final String PIN_KIND = "rumour";

    /** The lectern each reader stands at. */
    private static final Map<UUID, GlobalPos> READING = new HashMap<>();

    private Archive() {}

    static void init(IEventBus modBus) {
        modBus.addListener((RegisterPayloadHandlersEvent e) -> e.registrar("1").playToClient(ArchivePages.TYPE,
                ArchivePages.CODEC, (msg, ctx) -> ctx.enqueueWork(() ->
                        com.cybersicilian.exile_legends.realm.client.ArchiveClient.open(msg))));
        NeoForge.EVENT_BUS.addListener(Archive::onLectern);
        NeoForge.EVENT_BUS.addListener((RegisterCommandsEvent e) -> register(e.getDispatcher()));
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> READING.remove(e.getEntity().getUUID()));
    }

    /** True where a lectern is an Archive's: in an Archive room of a settlement of tier town or higher. */
    static boolean stands(ServerLevel level, BlockPos lectern) {
        if (RoomsAt.typeNear(level, lectern).filter(r -> r.is(RoomType.ARCHIVE)).isEmpty()) return false;
        return SettlementData.get(level.getServer()).townAt(level, lectern)
                .filter(t -> t.settlement.tier.ordinal() >= Tier.TOWN.ordinal()).isPresent();
    }

    private static void onLectern(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != InteractionHand.MAIN_HAND || p.isShiftKeyDown()) return;
        if (!(e.getLevel() instanceof ServerLevel level)) return;
        BlockState state = level.getBlockState(e.getPos());
        if (!state.is(Blocks.LECTERN) || state.getValue(LecternBlock.HAS_BOOK)) return;
        if (p.getMainHandItem().is(ItemTags.LECTERN_BOOKS)) return;
        if (RoomsAt.typeNear(level, e.getPos()).filter(r -> r.is(RoomType.ARCHIVE)).isEmpty()) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!stands(level, e.getPos())) {
            Cue.want(p, e.getPos(), Items.BOOKSHELF);
            return;
        }
        READING.put(p.getUUID(), GlobalPos.of(level.dimension(), e.getPos().immutable()));
        History.study(p);
        send(p, "shelf", 0);
    }

    private static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("archive")
                .then(Commands.argument("volume", StringArgumentType.word())
                        .executes(c -> turn(c.getSource().getPlayerOrException(), StringArgumentType.getString(c, "volume"), 0))
                        .then(Commands.argument("entry", LongArgumentType.longArg(0))
                                .executes(c -> turn(c.getSource().getPlayerOrException(),
                                        StringArgumentType.getString(c, "volume"), LongArgumentType.getLong(c, "entry"))))));
    }

    /** A reader's touch on a cross-reference: only at the lectern they opened. */
    private static int turn(ServerPlayer p, String volume, long entry) {
        GlobalPos at = READING.get(p.getUUID());
        if (at == null || at.dimension() != p.level().dimension()
                || at.pos().distSqr(p.blockPosition()) > REACH * REACH || !stands(p.serverLevel(), at.pos())) {
            READING.remove(p.getUUID());
            Cue.no(p, Why.PLACE);
            return 0;
        }
        return send(p, volume, entry) ? 1 : 0;
    }

    /** Sends one volume, or marks a place; false when the Archive has no such volume. */
    static boolean send(ServerPlayer p, String volume, long entry) {
        Optional<List<Component>> blocks = volume(p, volume, entry);
        blocks.filter(b -> !b.isEmpty()).ifPresent(b -> PacketDistributor.sendToPlayer(p, new ArchivePages(b)));
        return blocks.isPresent();
    }

    /** The volume's paragraphs; an empty list when the request was a mark on the atlas, which opens nothing. */
    static Optional<List<Component>> volume(ServerPlayer p, String volume, long entry) {
        MinecraftServer server = p.server;
        Optional<Index> ix = RealmTrade.index(server);
        if (volume.equals("mark_entry")) return mark(p, server, entry);
        if (ix.isEmpty()) return Optional.of(bare(server));
        Shelf s = new Shelf(server, ix.get());
        int id = (int) Math.min(Integer.MAX_VALUE, entry);
        return switch (volume) {
            case "shelf" -> Optional.of(s.shelf());
            case "houses" -> Optional.of(s.houses());
            case "sites" -> Optional.of(s.sites());
            case "realms" -> Optional.of(s.realms());
            case "artifacts" -> Optional.of(s.artifacts());
            case "wars" -> Optional.of(s.wars());
            case "house" -> s.house(new HouseId(id));
            case "figure" -> s.figure(new PersonId(id));
            case "site" -> s.site(id);
            case "realm" -> s.realm(new HoldingId(id));
            case "artifact" -> s.artifact(id);
            case "war" -> s.war(id);
            case "mark_site" -> s.markSite(p, id);
            case "mark_land" -> s.markLand(p, new LandId(id));
            default -> Optional.empty();
        };
    }

    /** A world without a history: the Chronicle's newest lines, bound as one volume. */
    private static List<Component> bare(MinecraftServer server) {
        List<Component> out = new ArrayList<>();
        out.add(head("The Chronicle"));
        for (Chronicle.Entry e : ChronicleData.get(server).chronicle.page(x -> true, 0, WAR_LINES)) {
            out.add(Component.literal(ChronicleTemplates.INSTANCE.render(e)));
        }
        if (out.size() == 1) out.add(Component.translatable("exile_legends.archive.bare"));
        return out;
    }

    private static Optional<List<Component>> mark(ServerPlayer p, MinecraftServer server, long entry) {
        Optional<Chronicle.Entry> e = ChronicleData.get(server).chronicle.byId(entry);
        if (e.isEmpty()) return Optional.empty();
        String place = e.get().args().getOrDefault("place", "");
        pin(p, "archive:entry:" + entry, place.isEmpty() ? "A place of the Chronicle" : place, e.get().x(), e.get().z());
        return Optional.of(List.of());
    }

    private static void pin(ServerPlayer p, String key, String name, int x, int z) {
        CompoundTag places = p.getPersistentData().getCompound(LedgerPlaces.KEY);
        CompoundTag pin = new CompoundTag();
        pin.putString("name", name);
        pin.putString("kind", PIN_KIND);
        pin.putInt("x", x);
        pin.putInt("y", p.server.overworld().getSeaLevel());
        pin.putInt("z", z);
        pin.putLong("day", p.level().getDayTime() / 24_000L);
        places.put(key, pin);
        p.getPersistentData().put(LedgerPlaces.KEY, places);
        Cue.show(p, Cue.hands(p), new net.minecraft.world.item.ItemStack(Items.FILLED_MAP));
    }

    private static Component head(String text) {
        return Component.literal(text).withStyle(ChatFormatting.BOLD);
    }

    private static Component turnPage() {
        return Component.literal(ArchivePages.BREAK);
    }

    /** A cross-reference: the words, underlined, and the volume they open. */
    private static MutableComponent ref(String words, String volume, long entry, String hover) {
        return Component.literal(words).withStyle(s -> s.withColor(ChatFormatting.DARK_BLUE).withUnderlined(true)
                .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/archive " + volume + " " + entry))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.literal(hover))));
    }

    private static Component row(String label, MutableComponent ref) {
        return Component.literal(label).append(ref);
    }

    /** The volumes, read off one snapshot of the records. */
    private static final class Shelf {
        private final MinecraftServer server;
        private final Index ix;
        private final RealmPages.Names n;
        private final LoreData lore;
        private final long seed;
        private final Map<LandId, String> lands = new HashMap<>();
        private final Chronicle chronicle;

        Shelf(MinecraftServer server, Index ix) {
            this.server = server;
            this.ix = ix;
            this.n = new RealmPages.Names(ix, server);
            this.lore = LoreData.get(server);
            this.seed = server.overworld().getSeed();
            this.chronicle = ChronicleData.get(server).chronicle;
            for (Land l : ix.w.lands()) lands.put(l.id(), l.name());
        }

        List<Component> shelf() {
            List<Component> out = new ArrayList<>();
            out.add(head("The Archive"));
            out.add(Component.literal("Five volumes stand on the shelf. Touch a spine to take it down."));
            out.add(row("I. ", ref("The Houses and their Figures", "houses", 0, "Open the volume")));
            out.add(row("II. ", ref("The Sites", "sites", 0, "Open the volume")));
            out.add(row("III. ", ref("The Realms", "realms", 0, "Open the volume")));
            out.add(row("IV. ", ref("The Heirlooms", "artifacts", 0, "Open the volume")));
            out.add(row("V. ", ref("The Wars", "wars", 0, "Open the volume")));
            return out;
        }

        private Component back() {
            return ref("Back to the shelf", "shelf", 0, "Put the volume back");
        }

        List<Component> houses() {
            List<Component> out = new ArrayList<>();
            out.add(head("I. The Houses and their Figures"));
            out.add(back());
            List<House> all = new ArrayList<>(ix.s.houses());
            all.sort(Comparator.comparing((House h) -> !h.living()).thenComparingInt(House::foundedTurn));
            for (House h : all.subList(0, Math.min(ROWS, all.size()))) {
                out.add(row(h.living() ? "" : "† ", houseRef(h.id())));
            }
            return out;
        }

        List<Component> sites() {
            List<Component> out = new ArrayList<>();
            out.add(head("II. The Sites"));
            out.add(back());
            List<Site> all = RealmData.sites(server);
            for (Site s : all.subList(0, Math.min(ROWS, all.size()))) {
                out.add(row(s.standing() ? "" : "† ", siteRef(s)));
            }
            return out;
        }

        List<Component> realms() {
            List<Component> out = new ArrayList<>();
            out.add(head("III. The Realms"));
            out.add(back());
            for (Holding h : ix.tops()) {
                if (out.size() > ROWS) break;
                out.add(realmRef(h));
            }
            return out;
        }

        List<Component> artifacts() {
            List<Component> out = new ArrayList<>();
            out.add(head("IV. The Heirlooms"));
            out.add(back());
            for (Artifact a : ix.s.artifacts()) {
                if (out.size() > ROWS) break;
                out.add(row(a.holder().isPresent() ? "" : "† ", artifactRef(a)));
            }
            return out;
        }

        List<Component> wars() {
            List<Component> out = new ArrayList<>();
            out.add(head("V. The Wars"));
            out.add(back());
            if (!ix.s.wars().isEmpty()) out.add(Component.literal("Fought now:"));
            for (War w : ix.s.wars()) out.add(warRef(w));
            List<Chronicle.Entry> told = chronicle.page(e -> WAR_KINDS.contains(e.kind()), 0, WAR_LINES);
            if (!told.isEmpty()) {
                out.add(turnPage());
                out.add(head("As the Chronicle tells them"));
            }
            for (Chronicle.Entry e : told) out.add(told(e));
            return out;
        }

        Optional<List<Component>> house(HouseId id) {
            House h = ix.house(id);
            if (h == null) return Optional.empty();
            List<Component> out = new ArrayList<>();
            String name = n.house(id);
            out.add(head(name));
            out.add(Component.literal("Founded in " + n.year(h.foundedTurn())
                    + (h.living() ? "." : ", ended in " + n.year(h.endedTurn()) + ".")));
            ix.ruler(id).ifPresent(r -> out.add(row("Its head: ", figureRef(r))));
            for (Holding t : ix.realms(id)) out.add(row("Holds ", realmRef(t)));
            List<Person> kin = new ArrayList<>(ix.members(id));
            kin.sort(Comparator.comparing((Person p) -> !p.alive()).thenComparingInt(Person::bornTurn));
            if (!kin.isEmpty()) out.add(head("Its people"));
            for (Person p : kin.subList(0, Math.min(14, kin.size()))) out.add(row(p.alive() ? "" : "† ", figureRef(p)));
            List<Component> looms = new ArrayList<>();
            for (Artifact a : ix.s.artifacts()) {
                Person maker = ix.person(a.maker());
                boolean held = a.holder().filter(id::equals).isPresent();
                if (held || (maker != null && maker.house().equals(id))) {
                    looms.add(row(held ? "Keeps " : "Made ", artifactRef(a)));
                }
            }
            if (!looms.isEmpty()) out.add(head("Its heirlooms"));
            out.addAll(looms);
            List<Component> fought = new ArrayList<>();
            for (War w : ix.s.wars()) if (w.involves(id)) fought.add(warRef(w));
            String bare = name.replaceFirst("^House ", "");
            for (Chronicle.Entry e : chronicle.page(x -> WAR_KINDS.contains(x.kind())
                    && ChronicleTemplates.INSTANCE.render(x).contains(bare), 0, LINES)) {
                fought.add(told(e));
            }
            if (!fought.isEmpty()) out.add(head("Its wars"));
            out.addAll(fought);
            List<Component> places = new ArrayList<>();
            for (Site s : RealmData.sites(server)) {
                if (s.house().filter(id::equals).isPresent() && places.size() < 12) places.add(siteRef(s));
            }
            if (!places.isEmpty()) out.add(head("Its places"));
            out.addAll(places);
            out.add(ref("The houses", "houses", 0, "Back to the volume"));
            return Optional.of(out);
        }

        Optional<List<Component>> figure(PersonId id) {
            Person p = ix.person(id);
            if (p == null) return Optional.empty();
            List<Component> out = new ArrayList<>();
            out.add(head(n.person(id)));
            out.add(row("Of ", houseRef(p.house())));
            out.add(Component.literal("Born in " + n.year(p.bornTurn())
                    + (p.alive() ? "; living." : ", died in " + n.year(p.diedTurn()) + ".")));
            p.spouse().map(ix::person).ifPresent(s -> out.add(row("Wed to ", figureRef(s))));
            p.mother().map(ix::person).ifPresent(m -> out.add(row("Mother: ", figureRef(m))));
            p.father().map(ix::person).ifPresent(f -> out.add(row("Father: ", figureRef(f))));
            for (Holding t : ix.heldBy(id)) out.add(row("Holds ", realmRef(t)));
            List<Person> children = ix.children(id);
            for (Person c : children.subList(0, Math.min(8, children.size()))) out.add(row("Child: ", figureRef(c)));
            for (Artifact a : ix.s.artifacts()) if (a.maker().equals(id)) out.add(row("Made ", artifactRef(a)));
            lore.talk(id.v()).ifPresent(said -> {
                out.add(head("What is said"));
                out.add(Component.literal(said));
            });
            about(out, "person:" + id.v());
            return Optional.of(out);
        }

        Optional<List<Component>> site(int id) {
            Optional<Site> found = RealmData.sites(server).stream().filter(s -> s.id().v() == id).findFirst();
            if (found.isEmpty()) return Optional.empty();
            Site s = found.get();
            Optional<SiteAccount> told = RealmData.siteAccount(server, id);
            List<Component> out = new ArrayList<>();
            out.add(head(siteName(s)));
            out.add(Component.literal(words(s.kind().name()) + " in " + lands.getOrDefault(s.land(), "the wilds")
                    + (s.standing() ? "." : ", fallen.")));
            s.house().ifPresent(h -> out.add(row("Of ", houseRef(h))));
            told.flatMap(SiteAccount::built).ifPresent(b -> out.add(Component.literal("Built in " + b + ".")));
            told.flatMap(SiteAccount::fell).ifPresent(f -> out.add(Component.literal(
                    "Fell in " + f.when() + ": " + words(f.how().name()).toLowerCase(Locale.ROOT) + ".")));
            told.flatMap(SiteAccount::elder).ifPresent(e -> out.add(Component.literal("Its elder: " + e + ".")));
            told.ifPresent(a -> {
                if (!a.dead().isEmpty()) out.add(Component.literal("Died here: " + String.join(", ", a.dead()) + "."));
            });
            for (Artifact a : ix.s.artifacts()) {
                if (a.lostIn().filter(x -> x.v() == id).isPresent()) out.add(row("Lost here: ", artifactRef(a)));
            }
            out.add(ref("Mark it on the atlas", "mark_site", id, "Pin this place among your places"));
            told.ifPresent(a -> {
                if (!a.lines().isEmpty()) out.add(head("The Chronicle"));
                a.lines().stream().limit(LINES).forEach(l -> out.add(Component.literal(l)));
            });
            about(out, "site:" + id);
            out.add(ref("The sites", "sites", 0, "Back to the volume"));
            return Optional.of(out);
        }

        Optional<List<Component>> realm(HoldingId id) {
            Holding h = ix.holding(id);
            if (h == null) return Optional.empty();
            List<Component> out = new ArrayList<>();
            out.add(head(n.holding(h)));
            out.add(Component.literal(Math.max(1, ix.lands(h).size()) + " lands; its seat stands in "
                    + lands.getOrDefault(ix.seat(h), "the wilds") + "."));
            h.holder().map(ix::person).ifPresent(p -> {
                out.add(row("Held by ", figureRef(p)));
                out.add(row("Of ", houseRef(p.house())));
            });
            h.liege().map(ix::holding).ifPresent(l -> out.add(row("Sworn to ", realmRef(l))));
            List<Holding> under = ix.vassals(h);
            if (!under.isEmpty()) out.add(head("Sworn to it"));
            for (Holding v : under.subList(0, Math.min(24, under.size()))) out.add(realmRef(v));
            for (War w : ix.s.wars()) if (w.goal().equals(id)) out.add(row("Fought over: ", warRef(w)));
            out.add(ref("Mark its seat on the atlas", "mark_land", ix.seat(h).v(), "Pin this place among your places"));
            out.add(ref("The realms", "realms", 0, "Back to the volume"));
            return Optional.of(out);
        }

        Optional<List<Component>> artifact(int id) {
            Optional<Artifact> found = ix.s.artifacts().stream().filter(a -> a.id().v() == id).findFirst();
            if (found.isEmpty()) return Optional.empty();
            Artifact a = found.get();
            List<Component> out = new ArrayList<>();
            out.add(head(artifactName(a)));
            out.add(Component.literal("A " + a.form().name().toLowerCase(Locale.ROOT) + "."));
            Person maker = ix.person(a.maker());
            if (maker != null) out.add(row("Made by ", figureRef(maker)));
            a.holder().ifPresent(h -> out.add(row("Kept by ", houseRef(h))));
            if (a.holder().isEmpty()) {
                Optional<Site> in = a.lostIn().flatMap(sid -> RealmData.sites(server).stream()
                        .filter(s -> s.id().equals(sid)).findFirst());
                if (in.isPresent()) {
                    out.add(row("Lost in ", siteRef(in.get())));
                } else if (a.lostAt().isPresent()) {
                    out.add(row("Lost in ", ref(lands.getOrDefault(a.lostAt().get(), "the wilds"), "mark_land",
                            a.lostAt().get().v(), "Mark the land on the atlas")));
                } else {
                    out.add(Component.literal("No house keeps it."));
                }
            }
            Optional<ArtifactCard> card = RealmData.heirloomCard(server, id);
            card.ifPresent(c -> {
                if (!c.trait().isBlank()) out.add(Component.literal(c.trait()));
                if (!c.history().isEmpty()) out.add(head("Its life"));
                c.history().stream().limit(LINES * 2).forEach(l -> out.add(Component.literal(l)));
            });
            about(out, "artifact:" + id);
            out.add(ref("The heirlooms", "artifacts", 0, "Back to the volume"));
            return Optional.of(out);
        }

        Optional<List<Component>> war(int id) {
            Optional<War> found = ix.s.wars().stream().filter(w -> w.id().v() == id).findFirst();
            if (found.isEmpty()) return Optional.empty();
            War w = found.get();
            List<Component> out = new ArrayList<>();
            out.add(head(warName(w)));
            out.add(Component.literal("Begun in " + n.year(w.startTurn()) + ", " + switch (w.casus()) {
                case CLAIM -> "over a claim";
                case CONTEST -> "over a contested succession";
                case REVOLT -> "a revolt";
                case CONQUEST -> "for conquest";
                case HOSTILITY -> "out of old hatred";
            } + "."));
            out.add(row("Attacker: ", houseRef(w.attacker())));
            for (HouseId h : w.alliesA()) out.add(row("  with ", houseRef(h)));
            out.add(row("Defender: ", houseRef(w.defender())));
            for (HouseId h : w.alliesD()) out.add(row("  with ", houseRef(h)));
            Holding goal = ix.holding(w.goal());
            if (goal != null) out.add(row("Fought over ", realmRef(goal)));
            out.add(Component.literal(w.score() > 10 ? "The attacker has the better of it."
                    : w.score() < -10 ? "The defender has the better of it." : "Neither side has the better of it."));
            out.add(ref("The wars", "wars", 0, "Back to the volume"));
            return Optional.of(out);
        }

        Optional<List<Component>> markSite(ServerPlayer p, int id) {
            Optional<Site> s = RealmData.sites(server).stream().filter(x -> x.id().v() == id).findFirst();
            Optional<LandSurvey.Spot> at = s.flatMap(x -> RealmData.spot(server, x));
            if (at.isEmpty()) return Optional.empty();
            pin(p, "archive:site:" + id, siteName(s.get()), at.get().x(), at.get().z());
            return Optional.of(List.of());
        }

        Optional<List<Component>> markLand(ServerPlayer p, LandId land) {
            Optional<RealmData.Made> made = RealmData.get(server).made();
            if (made.isEmpty() || land.v() < 0 || land.v() >= made.get().survey().lands().size()) return Optional.empty();
            LandSurvey.Spot at = made.get().survey().middle(land);
            pin(p, "archive:land:" + land.v(), lands.getOrDefault(land, "A land of the Chronicle"), at.x(), at.z());
            return Optional.of(List.of());
        }

        /** The story facts' Chronicle lines about one subject (RealmLore writes {@code about}). */
        private void about(List<Component> out, String subject) {
            List<Chronicle.Entry> told = chronicle.page(e -> e.kind().startsWith("story.")
                    && subject.equals(e.args().get("about")) && !e.args().getOrDefault("line", "").isEmpty(), 0, LINES);
            if (told.isEmpty()) return;
            out.add(head("The Archive's account"));
            for (Chronicle.Entry e : told) out.add(Component.literal(e.args().get("line")));
        }

        /** A line of the Chronicle with its place to mark. */
        private Component told(Chronicle.Entry e) {
            return Component.literal(ChronicleTemplates.INSTANCE.render(e) + " ")
                    .append(ref("[mark]", "mark_entry", e.id(), "Mark where it happened on the atlas"));
        }

        private MutableComponent houseRef(HouseId id) {
            return ref(n.house(id), "house", id.v(), "Turn to the house");
        }

        private MutableComponent figureRef(Person p) {
            return ref(n.person(p.id()), "figure", p.id().v(), "Turn to the figure");
        }

        private MutableComponent siteRef(Site s) {
            return ref(siteName(s), "site", s.id().v(), "Turn to the site");
        }

        private MutableComponent realmRef(Holding h) {
            return ref(n.holding(h), "realm", h.id().v(), "Turn to the realm");
        }

        private MutableComponent artifactRef(Artifact a) {
            return ref(artifactName(a), "artifact", a.id().v(), "Turn to the heirloom");
        }

        private MutableComponent warRef(War w) {
            return ref(warName(w), "war", w.id().v(), "Turn to the war");
        }

        private String siteName(Site s) {
            return RealmData.siteAccount(server, s.id().v()).map(SiteAccount::name).filter(x -> !x.isBlank())
                    .orElseGet(() -> SiteNames.current(PeopleNames.peoples(), seed, s));
        }

        private String artifactName(Artifact a) {
            return RealmData.heirloomTitle(server, a.id().v())
                    .orElseGet(() -> "A " + a.form().name().toLowerCase(Locale.ROOT) + " of " + n.person(a.maker()));
        }

        private String warName(War w) {
            return "The war of " + n.house(w.attacker()) + " on " + n.house(w.defender());
        }

        private static String words(String constant) {
            String s = constant.toLowerCase(Locale.ROOT).replace('_', ' ');
            return Character.toUpperCase(s.charAt(0)) + s.substring(1);
        }
    }
}
