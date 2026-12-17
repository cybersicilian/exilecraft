package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile_commons.town.Relationship;
import com.cybersicilian.exile_commons.town.Settlement;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.CrimeActs;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile.rules.crime.BountyRules;
import com.cybersicilian.exile_core.skills.NavigationPerks;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Memory;
import com.cybersicilian.exile_legends.folk.Towns;
import com.cybersicilian.exile_legends.raids.RaidData;
import com.cybersicilian.exile_legends.raids.RaidLeader;
import com.cybersicilian.exile_legends.raids.RaidManager;
import com.cybersicilian.exile_legends.raids.RaidsInit;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

/**
 * Clear-the-lair asks on the reeve's board (#2939, from #176): while a raid leader who escaped its town sits at its
 * lair ({@code raids/RaidLairs}), the town's board names the camp and where it lies. The ask is read from the raid
 * save, not kept apart, so it stands exactly as long as the leader is at large; only who took it on is the board's
 * ({@link ReeveData#lairTakers}). It is met when the leader dies (wherever it falls, while escaped), and then pays as a
 * delivery ask does: the town warms to whoever ended it (and their party near, a CLEAR ask being a party's), and
 * every townsperson remembers it. The card is also the town's wanted poster on the leader: it names a bounty, paid
 * from the treasury when the ask is met ({@link Posters}, #1501).
 */
public final class LairAsks {
    /** Lair ask ids start so ("lair:" and the leader's id), apart from the reeve's asks and bounties on the same board. */
    static final String PREFIX = "lair:";
    /** How long a taken lair's place stays on the compass bar: twenty minutes. */
    static final long LEAD_TICKS = 20L * 60 * 20;

    private LairAsks() {}

    static String id(RaidLeader l) {
        return PREFIX + l.id;
    }

    /** Whether a lair ask stands for {@code l}: it got away and keeps a lair. */
    public static boolean stands(RaidLeader l) {
        return l.status == RaidLeader.Status.ESCAPED && l.hasLair;
    }

    /** The leaders a lair ask stands for in town {@code s}, while it has a reeve to post them. */
    static List<RaidLeader> open(MinecraftServer server, Settlement s) {
        if (!ReeveRules.hasReeve(s)) return List.of();
        return RaidData.get(server).leaders.values().stream().filter(l -> l.town.equals(s.id) && stands(l)).toList();
    }

    /**
     * Most Wanted (Bounty Hunting 99): the realm's most dangerous leader at large, the one that has got away oftenest
     * ({@link BountyRules#mostWanted}); empty while none has got away often enough.
     */
    static Optional<RaidLeader> mostWanted(MinecraftServer server) {
        List<RaidLeader> atLarge = RaidData.get(server).leaders.values().stream().filter(LairAsks::stands).toList();
        int most = atLarge.stream().mapToInt(l -> l.raidsLed).max().orElse(0);
        return atLarge.stream().filter(l -> BountyRules.mostWanted(l.raidsLed, most)).findFirst();
    }

    /** Whether {@code player} may take {@code l}'s poster from the board of {@code s}: its own town's, or any board for the most wanted. */
    static boolean posted(MinecraftServer server, Settlement s, ServerPlayer player, RaidLeader l) {
        if (!ReeveRules.hasReeve(s) || !stands(l)) return false;
        return l.town.equals(s.id) || BountyRules.takesMostWanted(CrimeActs.level(player, Posters.SKILL))
                && mostWanted(server).filter(m -> m == l).isPresent();
    }

    @Nullable
    static RaidLeader leader(MinecraftServer server, String id) {
        if (!id.startsWith(PREFIX)) return null;
        try {
            return RaidData.get(server).leaders.get(UUID.fromString(id.substring(PREFIX.length())));
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The board's posters on leaders at large: "Clear Grask's camp, 420 blocks northwest of Hollowmere". */
    static List<Poster> posters(ServerLevel level, SettlementData.Town town, ServerPlayer player) {
        MinecraftServer server = level.getServer();
        List<Poster> out = new ArrayList<>();
        for (RaidLeader l : open(server, town.settlement)) out.add(poster(player, l, line(town, l)));
        // Most Wanted: a master hunter finds the realm's most wanted on every reeve's board, not only its own town's.
        mostWanted(server).filter(l -> !l.town.equals(town.settlement.id) && posted(server, town.settlement, player, l)).ifPresent(l -> {
            BlockPos c = town.center;
            int far = (int) Math.round(Math.sqrt((double) (l.lairX - c.getX()) * (l.lairX - c.getX())
                    + (double) (l.lairZ - c.getZ()) * (l.lairZ - c.getZ())));
            out.add(poster(player, l, Component.translatable("exile_legends.lair.most_wanted", l.name, far,
                    RaidManager.compass(c.getX(), c.getZ(), l.lairX, l.lairZ), l.townName)));
        });
        return out;
    }

    /** One leader's poster: a portrait of its force's leader as this hunter would meet it, and the bounty (#1501). */
    private static Poster poster(ServerPlayer player, RaidLeader l, Component line) {
        boolean taken = ReeveData.get(player.server).lairTakers.getOrDefault(id(l), Set.of()).contains(Characters.id(player));
        String creature = RaidsInit.Forces.INSTANCE.get(l.force).flatMap(f -> f.leader(Acts.of(player))).orElse("minecraft:vindicator");
        return new Poster(id(l), Poster.Kind.WANTED, Component.literal(l.name), line, Component.empty(),
                NoticeBoard.hint(taken, false), icon(), ItemStack.EMPTY, creature, 0, Posters.offered(l), asAsk(l, null).stars(),
                taken, false);
    }

    private static MutableComponent line(SettlementData.Town town, RaidLeader l) {
        BlockPos c = town.center;
        int far = (int) Math.round(Math.sqrt((double) (l.lairX - c.getX()) * (l.lairX - c.getX())
                + (double) (l.lairZ - c.getZ()) * (l.lairZ - c.getZ())));
        return Component.translatable("exile_legends.lair.ask", l.name, far,
                RaidManager.compass(c.getX(), c.getZ(), l.lairX, l.lairZ), town.settlement.name);
    }

    /** A lair card picked: taken on, and the camp's place put on the compass bar. Sneak-pick has nothing to hand in. */
    static void pick(ServerLevel level, BlockPos pos, ServerPlayer player, SettlementData.Town town, String id, boolean deliver) {
        RaidLeader l = leader(level.getServer(), id);
        if (l == null || !posted(level.getServer(), town.settlement, player, l)) return;
        if (deliver) {
            Cue.no(player, pos, Why.MISSING);   // the leader's death is the proof; nothing is brought to the board
            return;
        }
        ReeveData data = ReeveData.get(level.getServer());
        if (data.lairTakers.computeIfAbsent(id, k -> new java.util.LinkedHashSet<>()).add(Characters.id(player))) {
            data.setDirty();
            Cue.took(level, pos);
        }
        Posters.hand(player, l);   // Wanted Poster: the sheet itself, for a hunter with the perk (#1501)
        NavigationPerks.lead(player, new BlockPos(l.lairX, level.getSeaLevel(), l.lairZ), LEAD_TICKS);
    }

    /** The lair asks {@code player} took on and that still stand, for the quest tracker. */
    static List<Asks.Held> held(ServerPlayer player) {
        MinecraftServer server = player.server;
        UUID me = Characters.id(player);
        ReeveData data = ReeveData.get(server);
        List<Asks.Held> out = new ArrayList<>();
        for (RaidLeader l : RaidData.get(server).leaders.values()) {
            if (!stands(l) || !data.lairTakers.getOrDefault(id(l), Set.of()).contains(me)) continue;
            Optional<SettlementData.Town> town = SettlementData.get(server).town(l.town);
            if (town.isEmpty()) continue;
            UUID reeve = data.reeve(l.town);
            Component giver = reeve == null ? Component.translatable("block.exile_legends.notice_board")
                    : Component.literal(FolkData.get(server).name(reeve));
            out.add(new Asks.Held(asAsk(l, reeve), giver, line(town.get(), l), icon(), false));
        }
        return out;
    }

    /** The lair ask as the pack's one ask record: a place to clear, for one head. */
    static com.cybersicilian.exile.rules.ask.Ask asAsk(RaidLeader l, @Nullable UUID reeve) {
        var kind = com.cybersicilian.exile.rules.ask.Ask.Kind.CLEAR;
        int stars = com.cybersicilian.exile.rules.ask.Stars.rate(new com.cybersicilian.exile.rules.ask.Stars.Effort(kind, 0, 0,
                Integer.MAX_VALUE), com.cybersicilian.exile.rules.ask.Stars.Scale.DEFAULT);
        return new com.cybersicilian.exile.rules.ask.Ask(kind, PREFIX + l.id, reeve, l.town, l.name, 1, 0, Long.MAX_VALUE, stars);
    }

    private static ItemStack icon() {
        return new ItemStack(RaidsInit.RAIDER_TROPHY.get());
    }

    /**
     * Raid leader {@code l} died. When a lair ask stood for it ({@code stood}, read before it died) in a town with a
     * reeve, the ask is met: {@code by} (the killer and their party near; empty when no player ended it) are thanked as
     * for a delivery ask, and the town remembers it. The takers' record goes either way.
     */
    public static void ended(MinecraftServer server, RaidLeader l, boolean stood, List<ServerPlayer> by) {
        ended(server, l, stood, by, false);
    }

    /** As {@link #ended(MinecraftServer, RaidLeader, boolean, List)}; {@code alive}, it was handed to the watch ({@link BringIn}) and pays double. */
    static void ended(MinecraftServer server, RaidLeader l, boolean stood, List<ServerPlayer> by, boolean alive) {
        ReeveData data = ReeveData.get(server);
        String id = PREFIX + l.id;
        if (data.lairTakers.remove(id) != null) data.setDirty();
        if (!stood) return;
        Optional<SettlementData.Town> town = SettlementData.get(server).town(l.town);
        if (town.isEmpty() || !ReeveRules.hasReeve(town.get().settlement)) return;
        Settlement s = town.get().settlement;
        data.met.add(Ask.objective(id));
        data.setDirty();
        long day = Towns.day(server);
        FolkData folk = FolkData.get(server);
        UUID first = by.isEmpty() ? null : Characters.id(by.get(0));
        for (Folk f : folk.ofTown(s.id)) f.remember(new Memory("lair_cleared", 4, day, 6, first, l.name), day);
        folk.setDirty();
        java.util.Map<UUID, Long> paid = Posters.pay(server, town.get(), l, by, alive);   // the poster's bounty, from the treasury (#1501)
        for (ServerPlayer p : by) {
            for (Townsperson t : s.people) t.feel(Characters.id(p), Relationship.Event.WORK_ORDER_DONE);
            List<Component> note = new ArrayList<>(List.of(Component.translatable("exile_legends.lair.met", l.name, s.name)));
            long coin = paid.getOrDefault(p.getUUID(), 0L);
            if (coin > 0) note.add(Posters.paid(coin, l, s));
            Cue.read(p, note);
        }
        SettlementData.get(server).setDirty();
    }
}
