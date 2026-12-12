package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_commons.law.Courts;
import com.cybersicilian.exile_commons.law.Law;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #3335's done-when, one test per power: an Almoner is in sanctuary in a chapel and not in a plain room; a Confessor's
 * tithe at a cleric pardons another wanted character standing by; a Keeper of the Lens's pardon reaches every town under
 * the same court, and Grand Aester is sanctuary to them. Titles come from the Adherents' order-line ranks
 * (FRIEND 1, WARDEN 2, CHAMPION 3, LEAD 4).
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class AdherentPowersGameTest {
    private static final String ADHERENTS = "adherents";
    private static final BlockPos AT = new BlockPos(1, 2, 1);
    private static final int HEAT = 400;

    private AdherentPowersGameTest() {}

    private static TownspersonEntity cleric(GameTestHelper h, SettlementData.Town town, BlockPos at) {
        ServerLevel level = h.getLevel();
        Townsperson person = new Townsperson(UUID.randomUUID(), null);
        person.profession = AdherentConfession.CLERIC;
        town.settlement.people.add(person);
        TownspersonEntity e = CommonsRegistries.TOWNSPERSON.get().create(level);
        e.setUUID(person.id);
        e.setOutfit(AdherentConfession.CLERIC);
        e.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5, 0F, 0F);
        e.setHome(at);
        level.addFreshEntity(e);
        return e;
    }

    private static boolean wanted(ServerLevel level, SettlementData.Town town, ServerPlayer p) {
        return !Law.standing(level, town.settlement.id, Characters.id(p)).clean();
    }

    @GameTest(template = "empty")
    public static void anAlmonerIsInSanctuaryInAChapel(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Sanctuary Test");
        cleric(h, town, h.absolutePos(AT));
        ServerPlayer p = MockPlayers.join(h, "adherent_almoner");
        h.assertFalse(AdherentPowers.shelter(level, p, town, Optional.of(RoomType.CHAPEL), false),
                "no sanctuary without the power");
        CoreFactionHooks.title(p, ADHERENTS, Reward.Title.Rank.WARDEN);
        h.assertTrue(CoreFactionHooks.has(p, AdherentPowers.SANCTUARY), "an Almoner holds sanctuary");
        h.assertTrue(AdherentPowers.shelter(level, p, town, Optional.of(RoomType.CHAPEL), false), "a chapel shelters");
        h.assertTrue(AdherentPowers.shelter(level, p, town, Optional.of(RoomType.PRAYER_HALL), false), "a prayer hall too");
        h.assertFalse(AdherentPowers.shelter(level, p, town, Optional.of(RoomType.KITCHEN), false), "a kitchen does not");
        h.assertFalse(AdherentPowers.shelter(level, p, town, Optional.empty(), true), "Grand Aester is the Lens's alone");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aConfessorAbsolvesAnotherAtACleric(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData.Town town = SettlementData.get(level.getServer()).found(level, h.absolutePos(AT), "Absolve Test");
        TownspersonEntity priest = cleric(h, town, h.absolutePos(AT));
        ServerPlayer confessor = MockPlayers.join(h, "adherent_confessor");
        ServerPlayer sinner = MockPlayers.join(h, "adherent_sinner");
        confessor.moveTo(h.absolutePos(AT.east(1)).getCenter());
        sinner.moveTo(h.absolutePos(AT.east(2)).getCenter());
        Law.addHeat(level, town.settlement.id, Characters.id(sinner), HEAT, Optional.empty());
        h.assertTrue(wanted(level, town, sinner), "the sinner is wanted");
        confessor.setShiftKeyDown(true);
        confessor.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        confessor.interactOn(priest, InteractionHand.MAIN_HAND);
        h.assertTrue(wanted(level, town, sinner), "one without the Confessor's rank can't absolve another");
        CoreFactionHooks.title(confessor, ADHERENTS, Reward.Title.Rank.CHAMPION);
        confessor.interactOn(priest, InteractionHand.MAIN_HAND);
        confessor.setShiftKeyDown(false);
        h.assertFalse(wanted(level, town, sinner), "the Confessor's tithe pardons the sinner");
        h.assertTrue(confessor.getMainHandItem().isEmpty(), "the tithe is paid");
        h.succeed();
    }

    @GameTest(template = "empty")
    public static void aKeeperOfTheLensPardonsTheRealm(GameTestHelper h) {
        ServerLevel level = h.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        SettlementData.Town here = data.found(level, h.absolutePos(AT), "Lens Test Here");
        SettlementData.Town there = data.found(level, h.absolutePos(AT).east(400), "Lens Test There");
        cleric(h, here, h.absolutePos(AT));
        cleric(h, there, h.absolutePos(AT).east(400));
        Courts.Court court = new Courts.Court(UUID.randomUUID(), Component.literal("Lens Test Court"), 1, Optional.empty());
        Courts.Provider was = Courts.installed();
        Courts.install(new Courts.Provider() {
            @Override public List<Courts.Court> over(ServerLevel l, UUID town) {
                return town.equals(here.settlement.id) || town.equals(there.settlement.id) ? List.of(court) : was.over(l, town);
            }
            @Override public List<Courts.Court> at(ServerLevel l, BlockPos pos) { return was.at(l, pos); }
        });
        try {
            ServerPlayer keeper = MockPlayers.join(h, "adherent_keeper");
            ServerPlayer sinner = MockPlayers.join(h, "adherent_far_sinner");
            UUID them = Characters.id(sinner);
            Law.addHeat(level, here.settlement.id, them, HEAT, Optional.empty());
            Law.addHeat(level, there.settlement.id, them, HEAT, Optional.empty());
            CoreFactionHooks.title(keeper, ADHERENTS, Reward.Title.Rank.CHAMPION);
            h.assertTrue(AdherentPowers.reach(level, here.settlement.id, them, keeper) == 0, "a Confessor's pardon stays home");
            CoreFactionHooks.title(keeper, ADHERENTS, Reward.Title.Rank.LEAD);
            h.assertTrue(CoreFactionHooks.has(keeper, AdherentPowers.LENS_KEEPER), "the Lens is held");
            Law.clear(level, here.settlement.id, them, com.cybersicilian.exile.rules.crime.LawEnds.Clearance.PARDONED);
            h.assertTrue(AdherentPowers.reach(level, here.settlement.id, them, keeper) == 1, "the pardon reaches the realm");
            h.assertFalse(wanted(level, there, sinner), "wanted nowhere under the court");
            h.assertTrue(AdherentPowers.shelter(level, keeper, here, Optional.empty(), true), "Grand Aester shelters the Lens");
        } finally {
            Courts.install(was);
        }
        h.succeed();
    }
}
