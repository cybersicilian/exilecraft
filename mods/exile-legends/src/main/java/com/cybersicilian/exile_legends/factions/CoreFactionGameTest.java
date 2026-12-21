package com.cybersicilian.exile_legends.factions;

import com.cybersicilian.exile.rules.order.CoreFaction;
import com.cybersicilian.exile.rules.story.Reward;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_commons.world.TownShop;
import com.cybersicilian.exile_commons.world.TownspersonEntity;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_legends.ExileLegends;
import com.cybersicilian.exile_legends.realm.RealmRumours;
import com.cybersicilian.exile_legends.world.ChronicleData;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * #2112's done-when: the four core factions load; a character swears to the Hollowed by a bargain (an evoker takes a
 * totem of undying) and a Hollowed band then leaves them be until struck; the standing and rank show in the Ledger;
 * an order line's title gives a rank and the standing to hold it. Vanilla mobs only, so it runs in Legends' dev run.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class CoreFactionGameTest {
    private CoreFactionGameTest() {}

    @GameTest(template = "empty")
    public static void aSwornCharacterIsLeftBeByTheBands(GameTestHelper h) {
        for (String id : new String[] {"crown", "starwatch", "hollowed", "vigil", "adherents"}) {
            if (CoreFactions.INSTANCE.get(id).isEmpty()) { h.fail("core faction " + id + " should load"); return; }
        }
        Optional<Faction> people = Factions.INSTANCE.get("exile_legends:hollowed");
        CoreFaction hollowed = CoreFactions.INSTANCE.get("hollowed").orElseThrow();
        if (people.isEmpty()) { h.fail("the Hollowed people should load"); return; }
        if (CoreFactions.INSTANCE.ofPeople(people.get().id()).filter(hollowed::equals).isEmpty()) {
            h.fail("the Hollowed core faction should front its people"); return;
        }
        ServerPlayer player = MockPlayers.join(h, "hollowed_sworn");
        player.moveTo(h.absolutePos(new BlockPos(1, 2, 4)).getCenter());
        Mob band = h.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        band.setTarget(player);
        if (band.getTarget() != player) { h.fail("an unsworn stranger is fair game"); return; }
        band.setTarget(null);

        Mob evoker = h.spawn(EntityType.EVOKER, new BlockPos(3, 2, 1));
        player.setShiftKeyDown(true);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.TOTEM_OF_UNDYING));
        player.interactOn(evoker, InteractionHand.MAIN_HAND);
        player.setShiftKeyDown(false);
        if (!player.getMainHandItem().isEmpty()) { h.fail("the evoker should take the bargain"); return; }
        if (!CoreFactionHooks.sworn(player, people.get())) { h.fail("the bargain should swear the character"); return; }
        if (CoreStandingData.get(h.getLevel().getServer()).rules().rank(Characters.id(player), hollowed) != 1) {
            h.fail("the sworn hold the first rank"); return;
        }

        band.setTarget(player);
        if (band.getTarget() != null) { h.fail("a band should leave the sworn be"); return; }
        band.setLastHurtByMob(player);
        band.setTarget(player);
        if (band.getTarget() != player) { h.fail("a struck band member should fight back"); return; }

        if (!CoreFactionHooks.title(player, "crown", Reward.Title.Rank.WARDEN)) { h.fail("a Crown title should rank"); return; }
        CoreFaction crown = CoreFactions.INSTANCE.get("crown").orElseThrow();
        if (CoreStandingData.get(h.getLevel().getServer()).rules().rank(Characters.id(player), crown) != 2) {
            h.fail("a Warden's title gives rank 2 and the standing to hold it"); return;
        }
        if (CoreFactionHooks.notes(player).size() != 2) { h.fail("the Ledger should show the Crown and the Hollowed"); return; }
        MockPlayers.leave(player);
        h.succeed();
    }

    /** #3306: rank powers read through CoreFactionHooks.has, lapse when standing falls, send letters and enlist bands. */
    @GameTest(template = "empty")
    public static void rankPowersActAcrossSystems(GameTestHelper h) {
        ServerPlayer player = MockPlayers.join(h, "core_powers");
        BlockPos at = h.absolutePos(new BlockPos(2, 2, 2));
        player.moveTo(at.getCenter());

        if (CoreFactionHooks.has(player, CoreFactionHooks.TOLLS_WAIVED)) {
            h.fail("unranked player should not hold tolls_waived"); return;
        }
        CoreFactionHooks.title(player, "crown", Reward.Title.Rank.WARDEN);
        if (!CoreFactionHooks.has(player, CoreFactionHooks.TOLLS_WAIVED)
                || !CoreFactionHooks.has(player, CoreFactionHooks.ROAD_WARDEN)) {
            h.fail("Crown rank 2 should hold both tolls_waived and road_warden"); return;
        }
        CoreFaction crown = CoreFactions.INSTANCE.get("crown").orElseThrow();
        CoreStandingData.get(h.getLevel().getServer()).move(Characters.id(player), crown, -5);
        if (CoreFactionHooks.has(player, CoreFactionHooks.ROAD_WARDEN)
                || !CoreFactionHooks.has(player, CoreFactionHooks.TOLLS_WAIVED)) {
            h.fail("dropping below rank 2 standing should lapse road_warden while keeping tolls_waived"); return;
        }

        // Starwatch Keeper of the Charts: rumours arrive by sealed letter.
        CoreFactionHooks.title(player, "starwatch", Reward.Title.Rank.CHAMPION);
        if (!CoreFactionHooks.has(player, CoreFactionHooks.RUMOUR_LETTERS)
                || !CoreFactionHooks.has(player, CoreFactionHooks.ENVOY)) {
            h.fail("Starwatch rank 3 should hold envoy and rumour_letters"); return;
        }
        ChronicleData.record(h.getLevel(), "realm.treaty", at.offset(16, 0, 16),
                Map.of("line", "Ashford signed a pact with Brackholm.", "place", "Ashford"), List.of(), true);
        if (!RealmRumours.mail(player) || player.getInventory().countItem(Items.WRITTEN_BOOK) < 1) {
            h.fail("rumour_letters should deliver a sealed written book into the player's pack"); return;
        }

        // Vigil Kneeler sees hidden marks.
        if (CoreFactionHooks.seesMark(player, "vigil", false)) {
            h.fail("outsider should not see the Vigil's hidden mark"); return;
        }
        CoreFactionHooks.title(player, "vigil", Reward.Title.Rank.FRIEND);
        if (!CoreFactionHooks.seesMark(player, "vigil", false)) {
            h.fail("a Kneeler (cells_open) should see the Vigil's hidden mark"); return;
        }

        // Hollowed Captain enlists Hollowed fighters for Command squads when Exile Command is loaded.
        CoreFaction hollowed = CoreFactions.INSTANCE.get("hollowed").orElseThrow();
        Faction people = Factions.INSTANCE.get(hollowed.people()).orElseThrow();
        CoreFactionHooks.swear(player, hollowed, CoreFaction.Oath.BARGAIN);
        CoreFactionHooks.title(player, "hollowed", Reward.Title.Rank.CHAMPION);
        if (!CoreFactionHooks.has(player, CoreFactionHooks.COMMAND_SQUADS)) {
            h.fail("Hollowed rank 3 should hold command_squads"); return;
        }
        if (CommandUnits.loaded()) {
            PathfinderMob pillager = h.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
            if (!CoreFactionHooks.enlistBand(h.getLevel(), player, pillager, people)) {
                h.fail("Hollowed Captain should enlist a Pillager into Command squads"); return;
            }
        }

        MockPlayers.leave(player);
        h.succeed();
    }

    /** #3307: a Friend of the Crown sees rank-1 quartermaster goods and not rank-2 ones; Warden opens rank-2 goods. */
    @GameTest(template = "empty")
    public static void aFriendOfTheCrownSeesRankOneQuartermasterGoodsOnly(GameTestHelper h) {
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer())
                .found(h.getLevel(), h.absolutePos(new BlockPos(2, 2, 2)), "AshfordKeep");
        Townsperson qm = new Townsperson(UUID.randomUUID(), "exile_legends:crown_quartermaster");
        town.settlement.people.add(qm);

        ServerPlayer buyer = MockPlayers.join(h, "crown_buyer");
        if (!TownShop.open(h.getLevel(), qm.id, buyer).offers().isEmpty()) {
            h.fail("an unranked visitor should see no rank-gated Crown quartermaster wares"); return;
        }
        CoreFactionHooks.title(buyer, "crown", Reward.Title.Rank.FRIEND);
        var rank1 = TownShop.open(h.getLevel(), qm.id, buyer).offers();
        boolean hasBanner = rank1.stream().anyMatch(o -> o.getResult().is(Items.WHITE_BANNER));
        boolean hasLantern = rank1.stream().anyMatch(o -> o.getResult().is(Items.LANTERN));
        if (!hasBanner || hasLantern) {
            h.fail("Friend of the Crown should see rank-1 wares (white_banner) and not rank-2 (lantern)"); return;
        }
        CoreFactionHooks.title(buyer, "crown", Reward.Title.Rank.WARDEN);
        var rank2 = TownShop.open(h.getLevel(), qm.id, buyer).offers();
        if (rank2.stream().noneMatch(o -> o.getResult().is(Items.LANTERN))) {
            h.fail("Warden of a Road should unlock rank-2 wares (lantern)"); return;
        }
        MockPlayers.leave(buyer);
        h.succeed();
    }

    /** #3308: all three Hollowed oath ways swear, Hollow Spire gates bargains, and completed order beats raise rank. */
    @GameTest(template = "empty")
    public static void allThreeHollowedOathsAndOrderLineTitleRaiseRank(GameTestHelper h) {
        CoreFaction hollowed = CoreFactions.INSTANCE.get("hollowed").orElseThrow();
        Faction people = Factions.INSTANCE.get(hollowed.people()).orElseThrow();
        CoreStandingData standing = CoreStandingData.get(h.getLevel().getServer());

        // 1. Kinship: empty-hand sneak-use on a Pillager as an Illager-kin character.
        ServerPlayer kin = MockPlayers.join(h, "hollowed_kin");
        CompoundTag kinTag = kin.getData(Characters.DATA).serializeNBT(kin.registryAccess());
        kinTag.putString("species", "illager");
        kin.getData(Characters.DATA).deserializeNBT(kin.registryAccess(), kinTag);
        kin.moveTo(h.absolutePos(new BlockPos(1, 2, 2)).getCenter());
        Mob pillager = h.spawn(EntityType.PILLAGER, new BlockPos(1, 2, 1));
        kin.setShiftKeyDown(true);
        kin.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        kin.interactOn(pillager, InteractionHand.MAIN_HAND);
        kin.setShiftKeyDown(false);
        if (!Optional.of(CoreFaction.Oath.KINSHIP).equals(standing.rules().entry(Characters.id(kin), hollowed).oath())) {
            h.fail("Illager kinship should swear KINSHIP oath"); return;
        }
        MockPlayers.leave(kin);

        // 2. Defector: empty-hand sneak-use on a Pillager beside a Hollowed Defector townsperson.
        ServerPlayer escorted = MockPlayers.join(h, "hollowed_defector_oath");
        escorted.moveTo(h.absolutePos(new BlockPos(3, 2, 2)).getCenter());
        SettlementData.Town town = SettlementData.get(h.getLevel().getServer())
                .found(h.getLevel(), h.absolutePos(new BlockPos(3, 2, 3)), "DefectorPost");
        Townsperson defectorRecord = new Townsperson(UUID.randomUUID(), CoreFactionHooks.DEFECTOR_SPECIALIST);
        town.settlement.people.add(defectorRecord);
        TownspersonEntity defector = CommonsRegistries.TOWNSPERSON.get().create(h.getLevel());
        if (defector == null) { h.fail("could not spawn TownspersonEntity"); return; }
        defector.setUUID(defectorRecord.id);
        defector.moveTo(h.absolutePos(new BlockPos(3, 2, 3)).getCenter());
        h.getLevel().addFreshEntity(defector);
        escorted.moveTo(defector.getX() + 20, defector.getY(), defector.getZ());
        if (CoreFactionHooks.defectorNear(h.getLevel(), escorted, pillager)) {
            h.fail("a defector beside the member but far from the player should not escort them"); return;
        }
        escorted.moveTo(h.absolutePos(new BlockPos(3, 2, 2)).getCenter());
        escorted.setShiftKeyDown(true);
        escorted.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        escorted.interactOn(pillager, InteractionHand.MAIN_HAND);
        escorted.setShiftKeyDown(false);
        if (!Optional.of(CoreFaction.Oath.DEFECTOR).equals(standing.rules().entry(Characters.id(escorted), hollowed).oath())) {
            h.fail("walking in beside the Hollowed Defector should swear DEFECTOR oath"); return;
        }
        MockPlayers.leave(escorted);

        // 3. Bargain at the Hollow Spire sigil hall: refused without the sigil hall, accepted with it.
        ServerPlayer bargainer = MockPlayers.join(h, "hollowed_bargain_spire");
        bargainer.moveTo(h.absolutePos(new BlockPos(5, 2, 2)).getCenter());
        Mob evoker = h.spawn(EntityType.EVOKER, new BlockPos(5, 2, 1));
        ItemStack totem = new ItemStack(Items.TOTEM_OF_UNDYING);
        if (CoreFactionHooks.way(h.getLevel(), bargainer, people, hollowed, evoker, totem, true).isPresent()) {
            h.fail("bargain should be refused when spire check is active outside the sigil hall"); return;
        }
        h.setBlock(new BlockPos(5, 1, 1), Blocks.POLISHED_BLACKSTONE_BRICKS);
        h.setBlock(new BlockPos(5, 2, 0), Blocks.CHISELED_POLISHED_BLACKSTONE);
        // The hall built here stands for the Spire's; with Exile Wilderness in the game only the real citadel will do.
        boolean citadel = h.getLevel().registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.STRUCTURE)
                .containsKey(CoreFactionHooks.HOLLOW_SPIRE);
        if (!CoreFactionHooks.besideSigil(h.getLevel(), evoker.blockPosition())) {
            h.fail("a chiseled blackstone sigil framed in polished blackstone bricks should read as the sigil hall's"); return;
        }
        if (citadel && CoreFactionHooks.way(h.getLevel(), bargainer, people, hollowed, evoker, totem, true).isPresent()) {
            h.fail("a copy of the sigil hall outside the Hollow Spire should not take the bargain"); return;
        }
        Optional<CoreFaction.Oath> bargainWay = CoreFactionHooks.way(
                h.getLevel(), bargainer, people, hollowed, evoker, totem, !citadel);
        if (!Optional.of(CoreFaction.Oath.BARGAIN).equals(bargainWay)
                || !CoreFactionHooks.swear(bargainer, hollowed, bargainWay.get())) {
            h.fail("bargain with the place check disabled should swear BARGAIN oath"); return;
        }

        // 4. Order-line adapter: completing a titled beat raises core rank via CoreFactionHooks.title.
        if (OrderLineAdapter.INSTANCE.get("crown").isEmpty()) {
            h.fail("legends/orders/crown.json should load"); return;
        }
        if (!OrderLineAdapter.completeBeat(bargainer, "crown", "count", "swear")
                || CoreFactionHooks.rank(bargainer, "crown") != 1) {
            h.fail("completing Crown's 'count' beat should raise Crown rank to 1 (Friend of the Crown)"); return;
        }
        if (!OrderLineAdapter.completeBeat(bargainer, "crown", "seal", null)
                || CoreFactionHooks.rank(bargainer, "crown") != 2) {
            h.fail("completing Crown's 'seal' beat should raise Crown rank to 2 (Warden of a road)"); return;
        }
        MockPlayers.leave(bargainer);
        h.succeed();
    }
}
