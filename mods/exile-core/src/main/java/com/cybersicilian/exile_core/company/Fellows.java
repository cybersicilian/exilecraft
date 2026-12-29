package com.cybersicilian.exile_core.company;

import com.cybersicilian.exile.rules.company.Companies;
import com.cybersicilian.exile.rules.company.Companies.Outcome;
import com.cybersicilian.exile.rules.company.Company;
import com.cybersicilian.exile.rules.company.Company.Banner;
import com.cybersicilian.exile.rules.company.Company.Kind;
import com.cybersicilian.exile.rules.company.Company.Member;
import com.cybersicilian.exile.rules.company.Company.Rank;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.net.ToClient;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.BannerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BannerPatternLayers;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

/**
 * Parties and houses in the world (docs/companies.md): who travels with whom, the gesture that brings people together,
 * and what members do from the Ledger's Company page. Members are characters ({@link Characters#id}): the register
 * keeps them while they sleep or are away, and another character of the same account is someone else.
 */
public final class Fellows {
    /** How near another player must stand to reach out to them. */
    private static final double REACH = 6;

    private Fellows() {}

    public static void init(IEventBus modBus, ModContainer container) {
        CompanyConfig.register(container);
        CompanyNet.init(modBus);
        PartyTradeNet.init(modBus);
        PartyTrade.init();
        if (net.neoforged.fml.loading.FMLEnvironment.dist == net.neoforged.api.distmarker.Dist.CLIENT) {
            com.cybersicilian.exile_core.company.client.CompanyClient.init(modBus);
            com.cybersicilian.exile_core.company.client.PartyTradeScreen.initClient();
        }
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedInEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) saw(p);
        });
        NeoForge.EVENT_BUS.addListener((PlayerEvent.PlayerLoggedOutEvent e) -> {
            if (e.getEntity() instanceof ServerPlayer p) later(p.server, companions(p));
        });
        NeoForge.EVENT_BUS.addListener((com.cybersicilian.exile_core.character.SleeperWokeEvent e) -> saw(e.player()));
        NeoForge.EVENT_BUS.addListener(EventPriority.LOW, Fellows::onTabName);
        FellowEvents.init();
    }

    // ---- Who is with whom ------------------------------------------------------------------------------------------

    static Companies all(MinecraftServer server) { return CompanyRegister.get(server).all(); }

    public static Optional<Company> party(ServerPlayer p) { return all(p.server).partyOf(Characters.id(p)); }

    public static Optional<Company> house(ServerPlayer p) { return all(p.server).houseOf(Characters.id(p)); }

    public static boolean sameParty(ServerPlayer a, ServerPlayer b) {
        return all(a.server).sameParty(Characters.id(a), Characters.id(b));
    }

    /** Whether {@code character} is in {@code p}'s house: its locks open to {@code p}, its homes take {@code p} in. */
    public static boolean housemate(ServerPlayer p, UUID character) {
        return all(p.server).sameHouse(Characters.id(p), character);
    }

    /**
     * The house purse's account at a town's ledger (docs/companies.md § The house): sneaking, a member pays into its
     * house's account, and an officer or the leader draws from it ({@code draw}). Empty when {@code p} doesn't sneak,
     * has no house, or, drawing, holds no office in it.
     */
    public static Optional<UUID> purse(ServerPlayer p, boolean draw) {
        if (!p.isShiftKeyDown()) return Optional.empty();
        UUID me = Characters.id(p);
        return house(p).filter(h -> !draw || h.member(me).map(m -> m.rank() != Rank.MEMBER).orElse(false)).map(Company::id);
    }

    /** {@code p} and its party members awake in its level within {@code range} of {@code at}; {@code p} first. */
    public static List<ServerPlayer> partyNear(ServerPlayer p, Vec3 at, double range) {
        List<ServerPlayer> out = new ArrayList<>(List.of(p));
        party(p).ifPresent(c -> {
            for (ServerPlayer o : awake(p.server, c)) {
                if (o != p && o.level() == p.level() && !o.isSpectator() && o.position().distanceToSqr(at) <= range * range) out.add(o);
            }
        });
        return out;
    }

    /** {@code p}'s party members awake now, anywhere, {@code p} left out. */
    public static List<ServerPlayer> partyAwake(ServerPlayer p) {
        List<ServerPlayer> out = new ArrayList<>();
        party(p).ifPresent(c -> {
            for (ServerPlayer o : awake(p.server, c)) if (o != p) out.add(o);
        });
        return out;
    }

    /** The company's members who are awake now. */
    static List<ServerPlayer> awake(MinecraftServer server, Company c) {
        List<ServerPlayer> out = new ArrayList<>();
        for (Member m : c.members()) {
            ServerPlayer o = Characters.awake(server, m.character());
            if (o != null) out.add(o);
        }
        return out;
    }

    static int level(ServerPlayer p) { return ExileXp.of(p).progress().characterLevel(); }

    private static Member member(ServerPlayer p) {
        return new Member(Characters.id(p), p.getUUID(), Characters.name(p), level(p), Rank.MEMBER, System.currentTimeMillis());
    }

    /** Every character in a company with {@code p}'s, {@code p}'s own included. */
    private static Set<UUID> companions(ServerPlayer p) {
        Set<UUID> out = new LinkedHashSet<>(List.of(Characters.id(p)));
        for (Kind k : Kind.values()) all(p.server).of(k, Characters.id(p)).ifPresent(c -> c.members().forEach(m -> out.add(m.character())));
        return out;
    }

    // ---- The gesture -----------------------------------------------------------------------------------------------

    /**
     * {@code from} reaches out to {@code to} (the Ledger key, sneaking, at them): takes up any offer {@code to} made
     * them, else offers a place, in its house when it holds up a banner, else in its party.
     */
    static void reach(ServerPlayer from, ServerPlayer to) {
        if (from == to || to.isSpectator() || from.distanceTo(to) > REACH || !Characters.created(from) || !Characters.created(to)) return;
        Companies all = all(from.server);
        long now = System.currentTimeMillis();
        UUID me = Characters.id(from), them = Characters.id(to);
        boolean took = false;
        for (Kind kind : Kind.values()) {
            if (!all.offered(them, me, kind, now)) continue;
            Set<UUID> before = companions(from);
            Outcome o = all.reach(member(from), member(to), kind, now, CompanyConfig.partySize(), UUID::randomUUID);
            if (o == Outcome.JOINED) {
                took = true;
                joined(from, all.of(kind, me).orElseThrow(), before);
            } else {
                told(from, to, kind, o);
            }
        }
        if (took) return;
        Kind kind = banner(from).isPresent() && all.houseOf(me).isPresent() ? Kind.HOUSE : Kind.PARTY;
        told(from, to, kind, all.reach(member(from), member(to), kind, now, CompanyConfig.partySize(), UUID::randomUUID));
    }

    /** The Ledger's explicit party action: the same proximity and membership rules as the gesture. */
    static void reachParty(ServerPlayer from, ServerPlayer to) {
        if (from == to || from.isSpectator() || to.isSpectator() || from.level() != to.level()
                || from.distanceTo(to) > REACH || !Characters.created(from) || !Characters.created(to)) return;
        Companies companies = all(from.server);
        Set<UUID> before = companions(from);
        Outcome outcome = companies.reach(member(from), member(to), Kind.PARTY, System.currentTimeMillis(),
                CompanyConfig.partySize(), UUID::randomUUID);
        if (outcome == Outcome.JOINED) joined(from, companies.partyOf(Characters.id(from)).orElseThrow(), before);
        else told(from, to, Kind.PARTY, outcome);
    }

    private static void told(ServerPlayer from, ServerPlayer to, Kind kind, Outcome o) {
        String them = Characters.name(to);
        switch (o) {
            case OFFERED -> {
                if (kind == Kind.HOUSE) CompanyNet.note(to, "offer_house", Characters.name(from), house(from).map(Company::name).orElse(""));
                else CompanyNet.note(to, "offer_party", Characters.name(from));
                CompanyNet.note(from, "asked", them);
            }
            case ALREADY -> CompanyNet.note(from, "already", them);
            case FULL -> CompanyNet.note(from, "full");
            case NOT_YOURS -> CompanyNet.note(from, "not_yours");
            default -> Cue.no(from, to, Why.TURNED);
        }
    }

    /** {@code who} came into {@code c}: everyone in it hears, shares progress, and sees the new roll. */
    private static void joined(ServerPlayer who, Company c, Set<UUID> before) {
        CompanyRegister.get(who.server).setDirty();
        String key = c.kind() == Kind.HOUSE ? "joined_house" : "joined_party";
        for (ServerPlayer o : awake(who.server, c)) CompanyNet.note(o, key, Characters.name(who), c.name());
        FellowEvents.merge(who.server, c);
        if (c.kind() == Kind.PARTY) com.cybersicilian.exile_core.skills.SocialUnlocks.welcome(who, awake(who.server, c));   // Warm Welcome
        before.addAll(c.members().stream().map(Member::character).toList());
        refresh(who.server, before);
    }

    // ---- The Ledger's verbs ----------------------------------------------------------------------------------------

    static void act(ServerPlayer p, CompanyNet.Act a) {
        Companies all = all(p.server);
        UUID me = Characters.id(p);
        Optional<Company> c = all.of(a.kind(), me);
        Set<UUID> touched = companions(p);
        if (a.target() != null) touched.add(a.target());
        List<UUID> members = c.map(x -> x.members().stream().map(Member::character).toList()).orElse(List.of());
        boolean ok = switch (a.verb()) {
            case LEAVE -> all.leave(me, a.kind()).isPresent();
            case EXPEL -> a.target() != null && all.expel(me, a.target(), a.kind());
            case PROMOTE -> c.isPresent() && a.target() != null && c.get().promote(me, a.target());
            case DEMOTE -> c.isPresent() && a.target() != null && c.get().demote(me, a.target());
            case DISBAND -> a.kind() == Kind.HOUSE && all.disband(me);
            case FOUND -> found(p, all, a.text());
            case RESTYLE -> c.isPresent() && restyle(p, all, c.get(), a.text());
            case LAW -> c.isPresent() && c.get().setSuccession(me, law(a.text()));
            case HEIR -> c.isPresent() && a.target() != null && c.get().nameHeir(me, a.target());
        };
        if (!ok) {
            Cue.no(p, Why.CHOOSE);
            return;
        }
        String name = c.map(Company::name).orElse("");
        switch (a.verb()) {
            case LEAVE -> c.ifPresent(x -> awake(p.server, x).forEach(o -> CompanyNet.note(o, "left", Characters.name(p))));
            case EXPEL -> {
                ServerPlayer out = Characters.awake(p.server, a.target());
                if (out != null) CompanyNet.note(out, a.kind() == Kind.HOUSE ? "expelled_house" : "expelled_party", name);
            }
            case DISBAND -> members.forEach(id -> {
                ServerPlayer o = Characters.awake(p.server, id);
                if (o != null && o != p) CompanyNet.note(o, "disbanded", name);
            });
            case FOUND -> CompanyNet.note(p, "founded", house(p).map(Company::name).orElse(""));
            default -> {}
        }
        CompanyRegister.get(p.server).setDirty();
        refresh(p.server, touched);
    }

    /** A succession law by name, or null for none (#3110). */
    private static Company.Succession law(String text) {
        for (Company.Succession s : Company.Succession.values()) if (s.name().equals(text)) return s;
        return null;
    }

    /** Founds a house named {@code text} under the banner the founder holds up. */
    private static boolean found(ServerPlayer p, Companies all, String text) {
        String name = clean(text);
        Optional<Banner> banner = banner(p);
        if (name.isEmpty() || banner.isEmpty()) return false;
        Outcome o = all.found(UUID.randomUUID(), name, banner.get(), member(p));
        if (o == Outcome.NAME_TAKEN) CompanyNet.note(p, "name_taken", name);
        if (o == Outcome.IN_A_HOUSE) CompanyNet.note(p, "in_a_house");
        return o == Outcome.JOINED;
    }

    /** The leader renames the house (a blank name keeps it) and raises the banner held, if any. */
    private static boolean restyle(ServerPlayer p, Companies all, Company c, String text) {
        String name = clean(text);
        if (!name.isEmpty() && all.named(name).filter(h -> !h.id().equals(c.id())).isPresent()) {
            CompanyNet.note(p, "name_taken", name);
            return false;
        }
        return c.restyle(Characters.id(p), name, banner(p).orElse(null));
    }

    /** A name as a house may bear it: printable, single-spaced, at most {@link Company#MAX_NAME} long. */
    static String clean(String text) {
        String s = text == null ? "" : text.replace('§', ' ').replaceAll("\\p{Cntrl}", "").strip().replaceAll("\\s+", " ");
        return s.length() > Company.MAX_NAME ? s.substring(0, Company.MAX_NAME).strip() : s;
    }

    /** The banner {@code p} holds up, in either hand, as a house's banner. */
    static Optional<Banner> banner(ServerPlayer p) {
        for (InteractionHand hand : InteractionHand.values()) {
            ItemStack s = p.getItemInHand(hand);
            if (!(s.getItem() instanceof BannerItem item)) continue;
            List<Banner.Layer> layers = new ArrayList<>();
            for (BannerPatternLayers.Layer l : s.getOrDefault(DataComponents.BANNER_PATTERNS, BannerPatternLayers.EMPTY).layers()) {
                l.pattern().unwrapKey().ifPresent(k -> layers.add(new Banner.Layer(k.location().toString(), l.color().getSerializedName())));
            }
            return Optional.of(new Banner(item.getColor().getSerializedName(), layers));
        }
        return Optional.empty();
    }

    // ---- Keeping everyone current ----------------------------------------------------------------------------------

    /**
     * Notes {@code p}'s character as it stands now (name, level) in its companies, gives it the progress they share,
     * and sends it its view. Called at login and when a sleeper wakes in the body.
     */
    public static void saw(ServerPlayer p) {
        refreshMember(p, true);
    }

    /** Level changes move ceilings but do not bring an absent character back online. */
    public static void levelChanged(ServerPlayer p) {
        refreshMember(p, false);
    }

    private static void refreshMember(ServerPlayer p, boolean waking) {
        Companies all = all(p.server);
        UUID me = Characters.id(p);
        String name = Characters.name(p);
        int level = level(p);
        Set<UUID> others = new LinkedHashSet<>();
        for (Kind k : Kind.values()) {
            all.of(k, me).ifPresent(c -> {
                Member was = c.member(me).orElseThrow();
                if (was.level() == level && was.name().equals(name)) return;
                c.saw(me, name, level);
                c.members().forEach(m -> others.add(m.character()));
            });
        }
        if (!others.isEmpty()) CompanyRegister.get(p.server).setDirty();
        if (waking) FellowEvents.catchUp(p);
        others.add(me);
        refresh(p.server, others);
    }

    /** Sends each awake character among {@code characters} its view, puts it on its party's team, and renames it in the tab list. */
    static void refresh(MinecraftServer server, Set<UUID> characters) {
        for (UUID id : characters) {
            ServerPlayer o = Characters.awake(server, id);
            if (o == null) continue;
            sendView(o);
            PartyTeams.sync(o);
            o.refreshTabListName();
        }
        sendHouses(server);
    }

    /** Tells every client each online player's house (#1848): its banner on a plain cloak, its name on the nameplate. */
    private static void sendHouses(MinecraftServer server) {
        ListTag list = new ListTag();
        for (ServerPlayer o : server.getPlayerList().getPlayers()) {
            house(o).ifPresent(h -> {
                CompoundTag t = new CompoundTag();
                t.putUUID("id", o.getUUID());
                t.putString("name", h.name());
                h.banner().ifPresent(b -> t.put("banner", CompanyRegister.banner(b)));
                list.add(t);
            });
        }
        CompoundTag data = new CompoundTag();
        data.put("houses", list);
        CompanyNet.Houses msg = new CompanyNet.Houses(data);
        for (ServerPlayer o : server.getPlayerList().getPlayers()) ToClient.send(o, msg);
    }

    /** {@link #refresh} on the next tick: after a player has left the list. */
    private static void later(MinecraftServer server, Set<UUID> characters) {
        server.tell(new TickTask(server.getTickCount() + 1, () -> refresh(server, characters)));
    }

    static void sendView(ServerPlayer p) { ToClient.send(p, new CompanyNet.View(view(p).write())); }

    static CompanyView view(ServerPlayer p) {
        Companies all = all(p.server);
        UUID me = Characters.id(p);
        return new CompanyView(me, all.partyOf(me).map(c -> roll(p.server, c, me)).orElse(null),
                all.houseOf(me).map(c -> roll(p.server, c, me)).orElse(null), Band.ceiling(p), Band.cached(p));
    }

    private static CompanyView.Roll roll(MinecraftServer server, Company c, UUID me) {
        List<CompanyView.Row> rows = c.roll().stream()
                .map(m -> new CompanyView.Row(m.character(), m.name(), m.level(), m.rank(), Characters.awake(server, m.character()) != null))
                .toList();
        return new CompanyView.Roll(c.id(), c.kind(), c.name(), c.banner(), rows, c.member(me).map(Member::rank).orElse(Rank.MEMBER),
                c.succession(), c.heir().orElse(null));
    }

    /** A member's house name after theirs in the tab list. */
    private static void onTabName(PlayerEvent.TabListNameFormat e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        house(p).ifPresent(h -> {
            Component was = e.getDisplayName() != null ? e.getDisplayName() : Component.literal(Characters.name(p));
            e.setDisplayName(was.copy().append(Component.literal(" «" + h.name() + "»").withStyle(ChatFormatting.GOLD)));
        });
    }
}
