package com.cybersicilian.exile_legends.reeve;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.folk.Word;
import com.cybersicilian.exile_commons.economy.Tier;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Duties;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.DailyTick;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.folk.Folk;
import com.cybersicilian.exile_legends.folk.FolkData;
import com.cybersicilian.exile_legends.folk.Gossip;
import com.cybersicilian.exile_legends.folk.Towns;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownReportsGameTest {
    private TownReportsGameTest() {}

    @GameTest(templateNamespace = "exile_core", template = "room7", batch = "town_reports")
    public static void aFourthRequestUsesRealShortagesAndRumoursSpareWitnesses(GameTestHelper h) {
        var p = MockPlayers.join(h,"town_report");
        var day = Towns.day(p.server);
        var towns = SettlementData.get(p.server);
        var at = h.absolutePos(new BlockPos(3,1,3));
        var town = towns.found(h.getLevel(),at,"Moorfield").settlement;
        var board = ReeveData.get(p.server);
        var folk = FolkData.get(p.server);
        var speaker = CommonsRegistries.TOWNSPERSON.get().spawn(h.getLevel(),at.east(),MobSpawnType.COMMAND);
        try {
            town.tier = Tier.VILLAGE;
            var witness = new Townsperson(speaker.getUUID(),null);
            var listener = new Townsperson(UUID.randomUUID(),null);
            town.people.add(witness);
            town.people.add(listener);
            while (town.people.size() < 8) town.people.add(new Townsperson(UUID.randomUUID(),null));
            p.moveTo(at.getCenter());
            var service = new TownReports();
            h.assertTrue(!service.request(p,speaker),"a neighbour cannot issue the reeve's request");
            board.reeves.put(town.id,witness.id);
            for (var c : DailyTick.goods.all()) town.market.setStock(c.id(),town.target(c) * 2);
            for (String item : List.of("stone","timber","wool"))
                board.asks.add(new Ask(board.newId(),town.id,item,4,day,day + ReeveRules.ASK_DAYS));
            h.assertTrue(!service.request(p,speaker),"no shortage");
            town.market.setStock("grain",0);
            h.assertTrue(service.request(p,speaker),"the reeve can now request grain");
            var posts = board.ordinary(town.id);
            h.assertTrue(posts.size() == 4 && posts.getLast().commodity.equals("grain")
                    && posts.getLast().amount > 0 && !service.request(p,speaker),"one genuine additional request");

            var who = Characters.id(p);
            var word = Word.firstHand(who,"refused",-20,witness.id,"Marion",town.name,day);
            var first = new Folk(witness.id,town.id,"Marion");
            var second = new Folk(listener.id,town.id,"Eric");
            folk.folk.put(first.id,first);
            folk.folk.put(second.id,second);
            first.words = List.of(word);
            second.words = List.of(word.passedOn(first.id));
            witness.relationships.put(who,-20);
            listener.relationships.put(who,-5);
            Gossip.spin(p.server,p,town);
            h.assertTrue(!second.words.isEmpty(),"a forged dialogue choice cannot spend Spin Doctor");
            MockPlayers.trained(p,at,Skill.named("gossip"),99,Gossip.SPIN_DOCTOR);
            second.words = List.of();
            Gossip.spin(p.server,p,town);
            h.assertTrue(!first.words.isEmpty(),"a witness alone neither spends the week nor forgets");
            second.words = List.of(word.passedOn(first.id));
            Gossip.spin(p.server,p,town);
            h.assertTrue(second.words.isEmpty() && listener.relationship(who) > -5 && witness.relationship(who) == -20,
                    "restore the hearer, not the witness");
            second.words = List.of(word.passedOn(first.id));
            Gossip.spin(p.server,p,town);
            h.assertTrue(!second.words.isEmpty(),"do not spend a second time this week");
        } finally {
            if (speaker != null) speaker.discard();
            board.asks.removeIf(a -> a.town.equals(town.id));
            board.reeves.remove(town.id);
            folk.folk.values().removeIf(f -> town.id.equals(f.town));
            towns.forget(town.id);
            MockPlayers.leave(p);
        }
        h.succeed();
    }

    @GameTest(templateNamespace = "exile_core", template = "room7", batch = "town_reports")
    public static void aTipRalliesOnlyIdleLocalGuardsAgainstVisibleRaiders(GameTestHelper h) {
        for (int x=0;x<=6;x++) for (int z=0;z<=6;z++) h.setBlock(new BlockPos(x,0,z),Blocks.STONE);
        var p = MockPlayers.join(h,"tip_watch");
        var at = h.absolutePos(new BlockPos(2,1,2));
        var towns = SettlementData.get(p.server);
        var town = towns.found(h.getLevel(),at,"Eastfield").settlement;
        var guards = new java.util.ArrayList<TownspersonEntity>();
        try {
            p.moveTo(at.getCenter());
            for (int i = 0; i < 3; i++) {
                var post = h.absolutePos(new BlockPos(1+i,1,3));
                var guard = CommonsRegistries.TOWNSPERSON.get().spawn(h.getLevel(),post,MobSpawnType.COMMAND);
                guards.add(guard);
                guard.setHome(post);
                guard.setOutfit(Duties.GUARD);
                guard.setOnGround(true);
                town.people.add(new Townsperson(guard.getUUID(),Duties.GUARD));
            }
            var service = new TownReports();
            var busy = guards.getLast();
            var zombie = h.spawn(EntityType.ZOMBIE,new BlockPos(4,1,4));
            busy.setTarget(zombie);
            h.assertTrue(!service.alert(p,guards.getFirst()),"unrelated hostiles do not count");
            MockPlayers.trained(p,at,com.cybersicilian.exile.rules.Skill.named("gossip"),90,"gossip.snitch");
            var raids = com.cybersicilian.exile_legends.raids.RaidData.get(p.server);
            var band = new com.cybersicilian.exile_legends.raids.RaidLeader(UUID.randomUUID(),"Scout",town.id,town.name);
            band.status = com.cybersicilian.exile_legends.raids.RaidLeader.Status.ESCAPED;
            band.hasLair = band.lairBuilt = true;
            band.lairX = at.getX()+320;
            band.lairZ = at.getZ();
            raids.leaders.put(band.id,band);
            try {
                com.cybersicilian.exile_core.skills.TownGossip.scout(p,band.id);
                band.deserted = true;
                h.assertFalse(service.alert(p,guards.getFirst()),"A deserted camp is no threat");
                band.deserted = false;
                h.assertTrue(service.alert(p,guards.getFirst()),"The guard takes the report");
                for (var guard : guards) {
                    var state = new net.minecraft.nbt.CompoundTag();
                    guard.addAdditionalSaveData(state);
                    h.assertTrue(state.contains("CampReport")== (guard!=busy),"Only idle guards march");
                    if (guard!=busy) h.assertTrue(BlockPos.of(state.getLong("CampReport")).getX()==band.lairX,"Destination is the camp");
                    state.remove("CampReport");
                    guard.readAdditionalSaveData(state);
                }
                h.assertTrue(com.cybersicilian.exile_core.skills.TownGossip.camp(p)==null,"Cannot send a second patrol");
            } finally {
                raids.leaders.remove(band.id);
            }
            var raider = h.spawn(EntityType.PILLAGER,new BlockPos(5,1,2));
            raider.setInvisible(true);
            h.assertTrue(!service.alert(p,guards.getFirst()),"no invisible targets");
            raider.setInvisible(false);
            h.assertTrue(service.alert(p,guards.getFirst()),"the idle guard responds");
            h.assertTrue(guards.getFirst().getTarget() == raider && guards.get(1).getTarget() == raider
                    && busy.getTarget() == zombie,"rally the watch without taking guards off a fight");
        } finally {
            guards.forEach(TownspersonEntity::discard);
            towns.forget(town.id);
            MockPlayers.leave(p);
        }
        h.succeed();
    }
}
