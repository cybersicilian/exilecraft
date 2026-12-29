package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_core.cue.Cue;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import com.cybersicilian.exile.rules.ask.Ask;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.ask.Asks;
import com.cybersicilian.exile_core.ledger.Diary;
import com.cybersicilian.exile_core.ledger.LedgerNotes;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.talk.FavourBook.Promise;
import com.cybersicilian.exile_legends.talk.FavourBook.Step;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.CropBlock;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.BabyEntitySpawnEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** The tracker and the observations made away from the speaker. No scans of chunks or nearby entities. */
final class FavourTrail implements Asks.Source {
    static void init() {
        Asks.register(new FavourTrail());
        Diary.source(FavourTrail::diary);
        Diary.source(com.cybersicilian.exile_legends.story.DiaryQuests::collect);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FavourTrail::killed);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, FavourTrail::fished);
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BlockEvent.BreakEvent event) -> {
            if (!event.isCanceled() && event.getPlayer() instanceof ServerPlayer p && !p.isCreative()
                    && event.getState().getBlock() instanceof CropBlock crop && crop.isMaxAge(event.getState()))
                advance(p, Step.HARVEST);
        });
        NeoForge.EVENT_BUS.addListener(EventPriority.LOWEST, (BabyEntitySpawnEvent event) -> {
            if (!event.isCanceled() && event.getChild() != null && event.getCausedByPlayer() instanceof ServerPlayer p
                    && !p.isCreative()) advance(p, Step.BREED);
        });
        NeoForge.EVENT_BUS.addListener((PlayerTickEvent.Post event) -> {
            if (event.getEntity() instanceof ServerPlayer p && (p.tickCount + p.getId()) % 20 == 0) observe(p);
        });
    }

    private static void diary(ServerPlayer p, java.util.Map<Ask, Diary.Line> tasks, List<Diary.Line> done) {
        var book = FavourData.get(p.server).book(Characters.id(p));
        Promise a = book.active();
        if (a != null) {
            var current = tasks.get(ask(a));
            if (current != null) tasks.put(ask(a), new Diary.Line(current.kind(), a.giver(), current.day(),
                    FavourTalk.text(a.job().key() + ".title"), objective(p, a), current.by(), Component.empty()));
        }
        var towns = SettlementData.get(p.server);
        var people = com.cybersicilian.exile_legends.folk.FolkData.get(p.server);
        long day = com.cybersicilian.exile_legends.folk.Towns.day(p.server);
        var who = Characters.id(p);
        for (var id : Diary.people(p)) {
            var folk = people.folk.get(id);
            if (folk == null || folk.town == null || folk.refuses(who, day)) continue;
            var person = towns.town(folk.town).flatMap(t -> t.settlement.person(id));
            if (person.isEmpty()) continue;
            String trade = person.get().profession;
            if (folk.stories.hasNews(who, trade == null ? "local" : trade, day))
                done.add(new Diary.Line(Diary.Kind.FOLLOW_UP, id, LedgerNotes.UNDATED, FavourTalk.text("follow"),
                        FavourTalk.text("follow.where"), Component.literal(folk.name), Component.empty()));
        }
        book.history().forEach((key, receipt) -> {
            Component town = towns.town(key.town()).map(FavourTalk::name).orElseGet(() -> FavourTalk.text("missing"));
            done.add(new Diary.Line(Diary.Kind.DONE, receipt.giver(), LedgerNotes.UNDATED,
                    FavourTalk.text(key.job().key() + ".title"),
                    FavourTalk.text(receipt.donated() ? "receipt.gift" : "receipt.wage", town),
                    Component.literal(people.name(receipt.giver())), Component.empty()));
        });
    }

    private static Promise active(ServerPlayer player) {
        return FavourData.get(player.server).book(Characters.id(player)).active();
    }

    private static void killed(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getSource().getEntity() instanceof ServerPlayer p) || !(event.getEntity() instanceof Enemy)) return;
        var victim = event.getEntity();
        for (var member : Asks.credited(p, Ask.Kind.HUNT, victim.position())) {
            Promise a = active(member);
            if (a == null || a.next() != Step.WATCH || member.level() != victim.level()) continue;
            SettlementData.get(member.server).town(a.town())
                    .filter(t -> t.contains(member.serverLevel(), victim.blockPosition()))
                    .ifPresent(t -> advance(member, Step.WATCH));
        }
    }

    private static void fished(ItemFishedEvent event) {
        if (!event.isCanceled() && event.getEntity() instanceof ServerPlayer p && event.getDrops().stream().anyMatch(s -> s.is(ItemTags.FISHES)))
            advance(p, Step.CATCH);
    }

    private static void observe(ServerPlayer p) {
        Promise a = active(p);
        if (a == null || !p.isAlive() || p.isSpectator()) return;
        if (a.next() == Step.DIVE) {
            if (p.isUnderWater() && p.level().getBlockState(p.blockPosition().above(3)).getFluidState()
                    .is(net.minecraft.tags.FluidTags.WATER)) advance(p, Step.DIVE);
            return;
        }
        if (a.next() != Step.HEIGHT && a.next() != Step.DEPTH && a.next() != Step.NIGHT) return;
        var home = SettlementData.get(p.server).town(a.town()).orElse(null);
        if (home == null || !home.contains(p.serverLevel(), p.blockPosition())) return;
        int dy = p.getBlockY() - home.center.getY();
        boolean seen = switch (a.next()) {
            case HEIGHT -> dy >= 12 && p.onGround() && p.level().canSeeSky(p.blockPosition());
            case DEPTH -> dy <= -12 && p.onGround() && !p.level().canSeeSky(p.blockPosition());
            case NIGHT -> p.level().isNight() && p.level().canSeeSky(p.blockPosition())
                    && p.position().subtract(home.center.getCenter()).horizontalDistanceSqr() >= 32 * 32;
            default -> false;
        };
        if (seen) advance(p, a.next());
    }

    static boolean advance(ServerPlayer player, Step step) {
        FavourData data = FavourData.get(player.server);
        FavourBook book = data.book(Characters.id(player));
        if (!player.isAlive() || player.isSpectator() || !book.advance(step)) return false;
        data.setDirty();
        // The new objective is already tracked in the Ledger.
        player.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
        return true;
    }

    static String step(Promise a) { return a.next().name().toLowerCase(Locale.ROOT); }

    static Component destination(ServerPlayer p, Promise a) {
        return SettlementData.get(p.server).town(a.next() == Step.SEAT ? a.seat() : a.town())
                .<Component>map(t -> FavourTalk.text("place", FavourTalk.name(t), t.center.getX(), t.center.getY(), t.center.getZ()))
                .orElseGet(() -> FavourTalk.text("missing"));
    }

    static Component objective(ServerPlayer p, Promise a) {
        return FavourTalk.text("goal." + step(a), destination(p, a), a.name(), a.remaining());
    }

    private static Ask ask(Promise a) {
        return new Ask(Ask.Kind.ERRAND, "favour:" + a.job().key() + ":" + a.town(), a.giver(), a.town(),
                step(a), Math.max(1, a.remaining()), 0, Long.MAX_VALUE);
    }

    @Override
    public List<Ask> of(ServerPlayer player, Entity giver) {
        if (!(giver instanceof TownspersonEntity)) return List.of();
        Promise a = active(player);
        return a != null && a.giver().equals(giver.getUUID()) ? List.of(ask(a)) : List.of();
    }

    @Override
    public boolean canHandIn(ServerPlayer player, Ask ask) {
        Promise a = active(player);
        return a != null && a.next() == Step.RETURN && ask.equals(ask(a));
    }

    @Override
    public List<Asks.Held> held(ServerPlayer player) {
        Promise a = active(player);
        if (a == null) return List.of();
        var icon = switch (a.next()) {
            case CATCH -> Items.COD;
            case HARVEST -> Items.WHEAT;
            case BREED -> Items.HAY_BLOCK;
            case WATCH -> Items.ROTTEN_FLESH;
            case NIGHT -> Items.LANTERN;
            case DIVE -> Items.KELP;
            case HEIGHT -> Items.FEATHER;
            case DEPTH -> Items.STONE;
            case SEAT -> Items.MAP;
            case NEIGHBOUR, RETURN -> Items.PAPER;
        };
        Component where = FavourTalk.text("track." + step(a), destination(player, a), a.remaining());
        return List.of(new Asks.Held(ask(a), Component.literal(a.name()), where, new ItemStack(icon), a.next() == Step.RETURN));
    }
}
