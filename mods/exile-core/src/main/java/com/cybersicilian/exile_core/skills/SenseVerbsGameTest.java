package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.stamina.Stamina;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.monster.Zombie;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The server-side verbs of Navigation, Self Awareness and Observation (#2120, #2143): Last Reserves, Homeward,
 * Waymark and Tells. The HUD's (Gut Feeling, Pins and Needles, Body Clock, Star Bearing, Back-Bearing) are client
 * drawing, checked by eye.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SenseVerbsGameTest {
    private SenseVerbsGameTest() {}

    private static ServerPlayer trained(GameTestHelper h, String name, BlockPos at, String skill, String... perks) {
        return MockPlayers.trained(MockPlayers.join(h, name), h.absolutePos(at), Skill.byId(skill).orElseThrow(), 99, perks);
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void lastReservesGivesAQuarterBackOnceADay(GameTestHelper h) {
        ServerPlayer plain = trained(h, "reserves_plain", new BlockPos(1, 1, 1), Senses.SELF_AWARENESS);
        ServerPlayer sharp = trained(h, "reserves_sharp", new BlockPos(3, 1, 1), Senses.SELF_AWARENESS, Stamina.LAST_RESERVES);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            Stamina.spend(plain, 10_000F);
            Stamina.spend(sharp, 10_000F);
            if (Stamina.get(plain) != 0F) return "stamina came back without Last Reserves: " + Stamina.get(plain);
            float back = Stamina.get(sharp), quarter = Stamina.max(sharp) * 0.25F;
            if (Math.abs(back - quarter) > 0.01F) return "Last Reserves gave back " + back + ", not a quarter (" + quarter + ")";
            Stamina.spend(sharp, 10_000F);
            if (Stamina.get(sharp) != 0F) return "Last Reserves came back twice in a day";
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void homewardAndWaymarkMarkTheCard(GameTestHelper h) {
        ServerPlayer plain = trained(h, "card_plain", new BlockPos(1, 1, 1), Senses.NAVIGATION);
        ServerPlayer sharp = trained(h, "card_sharp", new BlockPos(3, 1, 1), Senses.NAVIGATION,
                NavigationPerks.HOMEWARD, NavigationPerks.WAYMARK);
        BlockPos bed = h.absolutePos(new BlockPos(2, 1, 3)), pin = h.absolutePos(new BlockPos(2, 0, 2));
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            for (ServerPlayer p : List.of(plain, sharp)) {
                p.setRespawnPosition(p.level().dimension(), bed, 0F, true, false);
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.COMPASS));
                p.setShiftKeyDown(true);
                NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickBlock(p, InteractionHand.MAIN_HAND, pin,
                        new BlockHitResult(pin.getCenter(), Direction.UP, pin, false)));
            }
            NavigationPerks.Marks none = NavigationPerks.marks(plain), marks = NavigationPerks.marks(sharp);
            if (none.bed().isPresent() || none.waymark().isPresent()) return "the card marked a bed or pin without the perks";
            if (!marks.bed().equals(java.util.Optional.of(bed))) return "Homeward did not mark the bed: " + marks.bed();
            if (!marks.waymark().equals(java.util.Optional.of(pin))) return "Waymark did not pin the block: " + marks.waymark();
            return null;
        });
    }

    @GameTest(template = "empty", templateNamespace = "exile_core")
    public static void tellsMarkACreatureAboutToStrike(GameTestHelper h) {
        ServerPlayer plain = trained(h, "tells_plain", new BlockPos(1, 1, 1), "observation");
        ServerPlayer sharp = trained(h, "tells_sharp", new BlockPos(1, 1, 4), "observation", ObservationPerks.TELLS);
        MockPlayers.check(h, List.of(plain, sharp), () -> {
            Zombie atPlain = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 1)), atSharp = h.spawn(EntityType.ZOMBIE, new BlockPos(2, 1, 4));
            atPlain.setTarget(plain);
            if (ObservationPerks.tell(sharp, atSharp)) return "a creature after nobody showed a Tell";
            atSharp.setTarget(sharp);
            if (ObservationPerks.tell(plain, atPlain)) return "a Tell showed without the perk";
            if (!ObservationPerks.tell(sharp, atSharp)) return "a zombie in reach and after the player showed no Tell";
            return null;
        });
    }
}
