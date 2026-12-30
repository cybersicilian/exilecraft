package com.cybersicilian.exile_legends.talk;

import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_core.purse.Purse;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.FolkData;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class FavourGameTest {
    private FavourGameTest() {}

    private static boolean key(Component line, String id) {
        return line.getContents() instanceof TranslatableContents tr && tr.getKey().equals("exile_legends.favours." + id);
    }

    private record Page(ServerPlayer player, TownspersonEntity npc, Component line, List<Talk.Option> buttons) {
        String button(String key) {
            return buttons.stream().filter(o -> key(o.label(), key)).findFirst().orElseThrow().id();
        }

        Page press(String key) { return select(button(key)); }

        Page select(String id) {
            var provider = FavourTalk.PROVIDER;
            Component said = provider.answer(player, npc, id).orElseThrow();
            var options = provider.follow(player, npc, id).orElse(List.of());
            Talk.open(player, npc, said, options);
            return new Page(player, npc, said, options);
        }
    }

    private static Page open(ServerPlayer player, TownspersonEntity npc) {
        player.moveTo(npc.position());
        var options = FavourTalk.PROVIDER.options(player, npc);
        Talk.open(player, npc, Component.empty(), options);
        return new Page(player, npc, Component.empty(), options).select(options.getFirst().id());
    }

    private static TownspersonEntity resident(GameTestHelper h, SettlementData.Town town, Townsperson person) {
        var level = h.getLevel();
        var body = Objects.requireNonNull(CommonsRegistries.TOWNSPERSON.get().create(level));
        town.settlement.people.add(person);
        person.profession = "farmer";
        person.commonFluency = 1;
        body.setUUID(person.id);
        body.setHome(town.center);
        body.moveTo(town.center.getCenter());
        if (!level.addFreshEntity(body)) throw new IllegalStateException("Could not place resident");
        return body;
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void onlyTheEldestGivesTheFoundersName(GameTestHelper h) {
        var p = MockPlayers.join(h,"historian");
        MockPlayers.check(h,List.of(p),() -> {
            var towns = SettlementData.get(p.server);
            var town = towns.found(h.getLevel(),h.absolutePos(new BlockPos(2,2,2)),"Alder Ford");
            var early = new Townsperson(UUID.randomUUID(),null);
            var elder = new Townsperson(UUID.randomUUID(),null);
            early.founder = true;
            var a = resident(h,town,early);
            var b = resident(h,town,elder);
            var folk = FolkData.get(p.server).folk;
            try {
                var young = com.cybersicilian.exile_legends.folk.FolkHooks.ensure(p.server,town.settlement,early);
                var old = com.cybersicilian.exile_legends.folk.FolkHooks.ensure(p.server,town.settlement,elder);
                young.name = "Tern";
                young.age = 34;
                old.name = "Larch";
                old.age = 69;
                p.moveTo(b.position().add(1,0,0));
                if (!Founders.ask(p,a).startsWith("Ask Larch")) return "first resident was mistaken for the eldest";
                if (!Founders.ask(p,b).contains("Tern helped found " + town.settlement.name)) return "elder did not name the founder";
                town.charteredBy = Characters.id(p);
                if (!Founders.ask(p,b).contains(Characters.name(p)+" chartered")) return "charter holder lost";
                young.age = old.age;
                if (!Founders.ask(p,a).contains(" chartered ")) return "eldest age tie refused";
                return null;
            } finally {
                a.discard();
                b.discard();
                folk.remove(early.id);
                folk.remove(elder.id);
                towns.forget(town.settlement.id);
            }
        });
    }

    @GameTest(template = "empty", batch = "legends_neighbours")
    public static void chalkAndCopper(GameTestHelper h) {
        ServerPlayer first = MockPlayers.join(h, "chalk_first");
        ServerPlayer second = MockPlayers.join(h, "chalk_second");
        MockPlayers.check(h, List.of(first, second), () -> {
            var towns = SettlementData.get(first.server);
            var town = towns.found(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)), "Bell Hill");
            var giver = new Townsperson(UUID.randomUUID(), null);
            var witness = new Townsperson(UUID.randomUUID(), null);
            witness.species = "smallfolk";
            giver.purse = 20;
            var a = resident(h, town, giver);
            var b = resident(h, town, witness);
            try {
                UUID me = Characters.id(first), other = Characters.id(second), id = town.settlement.id;
                var data = FavourData.get(first.server);
                var trail = new FavourTrail();
                giver.relationships.put(me, 0);
                long before = Purse.balance(first);
                var chat = open(first, a).press("chat.ask").press("chat.supper");
                if (!key(chat.line(), "chat.settler.supper.line")) return "wrong supper";
                var answer = chat.press("chat.settler.supper.ask_a");
                if (!key(answer.line(), "chat.settler.supper.a")
                        || !key(answer.press("chat.visit").line(), "chat.settler.visit.line")
                        || data.book(me).active() != null || Purse.balance(first) != before) return "lost thread";
                open(first, a).press("jobs").press("chalk.title").press("accept");
                if (trail.held(first).size() != 1 || !trail.held(second).isEmpty()) return "wrong tracker";
                var lookup = h.getLevel().registryAccess();
                var snapshot = FavourData.read(data.save(new CompoundTag(), lookup), lookup);
                if (!data.book(me).active().equals(snapshot.book(me).active())) return "lost promise";
                if (!key(open(first, b).press("chalk.ask.neighbour").line(), "kin.smallfolk.story"))
                    return "wrong witness";
                if (!trail.held(first).getFirst().ready()) return "not ready";
                var quote = open(first, a);
                giver.purse = 3;
                if (!key(quote.press("pay").line(), "changed") || Purse.balance(first) != before) return "stale payment";
                var fresh = open(first, a);
                String pay = fresh.button("pay");
                Component receipt = fresh.select(pay).line();
                if (!(receipt.getContents() instanceof TranslatableContents paid) || !key(receipt, "thanks")
                        || paid.getArgs().length != 6 || !Purse.format(3).equals(paid.getArgs()[0])
                        || !(paid.getArgs()[5] instanceof Component)) return "missing bead payment or town credit";
                fresh.select(pay);
                if (giver.purse != 0 || Purse.balance(first) != before + 3 || giver.relationship(me) < 8
                        || data.book(me).renown(id) != 1 || !trail.held(first).isEmpty()) return "bad receipt";
                open(second, a).press("jobs").press("chalk.title").press("accept");
                open(second, b).press("chalk.ask.neighbour");
                open(second, a).press("donate");
                var after = FavourData.read(data.save(new CompoundTag(), lookup), lookup);
                if (after.book(me).renown(id) != 1 || after.book(other).renown(id) != 2) return "shared receipts";
                if (!key(open(second, a).press("place.remember").press("memory.ask").line(), "chalk.memory"))
                    return "lost memory";
                return null;
            } finally {
                a.discard();
                b.discard();
                var folk = FolkData.get(first.server).folk;
                folk.remove(giver.id);
                folk.remove(witness.id);
                towns.forget(town.settlement.id);
            }
        });
    }
}
