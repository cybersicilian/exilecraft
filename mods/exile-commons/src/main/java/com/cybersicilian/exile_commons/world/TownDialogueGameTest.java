package com.cybersicilian.exile_commons.world;

import com.cybersicilian.exile_commons.ExileCommons;
import com.cybersicilian.exile_commons.registry.CommonsRegistries;
import com.cybersicilian.exile_commons.room.RoomType;
import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.town.Transport;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Verifies the scripted town crier milestones and contextual greetings wired for #3320
 * ({@link TownCrier}, {@link TownChatter#scriptGreeting}).
 */
@GameTestHolder(ExileCommons.MOD_ID)
@PrefixGameTestTemplate(false)
public final class TownDialogueGameTest {
    private static final GameProfile LISTENER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000000332"), "dialogue_test");

    private TownDialogueGameTest() {}

    @GameTest(template = "empty")
    public static void townCrierMilestonesFireOncePerTown(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos hall = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = data.found(level, hall, "Oakhaven test");
        TownspersonEntity crier = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (crier == null) {
            helper.fail("TOWNSPERSON entity creation failed");
            return;
        }
        try {
            crier.setPos(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5);
            level.addFreshEntity(crier);

            helper.assertTrue(TownCrier.specialist(level, town, Component.literal("Mender")),
                    "first specialist cry should fire");
            helper.assertFalse(TownCrier.specialist(level, town, Component.literal("Mender")),
                    "specialist cry must fire only once per town");

            helper.assertTrue(TownCrier.firstRoom(level, town, RoomType.SMITHY),
                    "first judged room cry should fire");
            helper.assertFalse(TownCrier.firstRoom(level, town, RoomType.KITCHEN),
                    "first room cry must fire only once per town");

            helper.assertTrue(TownCrier.linkBuilt(level, town, "Riverbend", Transport.Kind.ROAD),
                    "road link built cry should fire");
            helper.assertFalse(TownCrier.linkBuilt(level, town, "Riverbend", Transport.Kind.ROAD),
                    "link built cry must not repeat for same partner and kind");

            helper.assertTrue(TownCrier.station(level, town), "first train station cry should fire");
            helper.assertFalse(TownCrier.station(level, town), "station cry must fire only once");

            data.setFlag("starfall/second");
            DailyTick.runDay(level.getServer(), data, data.lastDay() + 1);
            helper.assertTrue(town.lastDay.containsKey("cried:second_starfall"),
                    "DailyTick after Second Starfall must announce once in town");
            helper.assertFalse(TownCrier.secondStarfall(level, town),
                    "Second Starfall cry must not repeat");
            helper.succeed();
        } finally {
            crier.discard();
            data.clearFlag("starfall/second");
            data.forget(town.settlement.id);
        }
    }

    @GameTest(template = "empty")
    public static void scriptGreetingsMatchSpeakerAndContext(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        SettlementData data = SettlementData.get(level.getServer());
        BlockPos hall = helper.absolutePos(new BlockPos(2, 2, 2));
        SettlementData.Town town = data.found(level, hall, "Bellford test");
        ServerPlayer player = FakePlayerFactory.get(level, LISTENER);
        TownspersonEntity speaker = CommonsRegistries.TOWNSPERSON.get().create(level);
        if (speaker == null) {
            helper.fail("TOWNSPERSON entity creation failed");
            return;
        }
        try {
            Townsperson smith = new Townsperson(speaker.getUUID(), null);
            smith.profession = "smith";
            town.settlement.people.add(smith);
            speaker.setPos(hall.getX() + 0.5, hall.getY(), hall.getZ() + 0.5);
            level.addFreshEntity(speaker);

            // Blood Moon witness fires once when flag is set, then drops back cleanly
            // getCompound hands back a loose, empty tag when the player has none yet: put it back, or the flag is lost.
            net.minecraft.nbt.CompoundTag niche = player.getPersistentData().getCompound("exile_niche");
            niche.putBoolean("blood_moon_survived", true);
            player.getPersistentData().put("exile_niche", niche);
            Optional<Component> bloodMoon = TownChatter.scriptGreeting(level, speaker, player);
            helper.assertTrue(bloodMoon.isPresent()
                            && bloodMoon.get().getString().contains("sour nights"),   // the Sour Moon's wording (#1172)
                    "Blood Moon greeting should trigger once after surviving");
            helper.assertFalse(TownChatter.scriptGreeting(level, speaker, player).isPresent(),
                    "Blood Moon greeting must not repeat after being heard");

            // Smith holding bellbronze
            Item bellbronze = BuiltInRegistries.ITEM.getOptional(
                    ResourceLocation.fromNamespaceAndPath("exile_frontier", "bellbronze_ingot")).orElse(null);
            if (bellbronze != null) {
                player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(bellbronze));
                Optional<Component> bronzeLine = TownChatter.scriptGreeting(level, speaker, player);
                helper.assertTrue(bronzeLine.isPresent()
                                && bronzeLine.get().getString().contains("bell metal"),
                        "smith must remark on held bellbronze");
                player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }

            // Beekeeper beside a town apiary
            Townsperson keeper = new Townsperson(speaker.getUUID(), "exile_frontier:herbalist");
            town.settlement.people.clear();
            town.settlement.people.add(keeper);
            town.settlement.rooms.put(RoomType.APIARY, 1);
            Optional<Component> hiveLine = TownChatter.scriptGreeting(level, speaker, player);
            helper.assertTrue(hiveLine.isPresent()
                            && hiveLine.get().getString().contains("hums wrong"),
                    "beekeeper must warn of the Thrummother once when town has an apiary");
            helper.assertFalse(TownChatter.scriptGreeting(level, speaker, player).isPresent(),
                    "beekeeper warning must not repeat once heard");
            helper.succeed();
        } finally {
            speaker.discard();
            player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            data.forget(town.settlement.id);
        }
    }
}
