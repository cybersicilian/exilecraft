package com.cybersicilian.exile_legends.folk;

import com.cybersicilian.exile_commons.town.Townsperson;
import com.cybersicilian.exile_commons.world.SettlementData;
import com.cybersicilian.exile_legends.ExileLegends;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Standing with a town at a wedding or a funeral (#1902): each who saw the character remembers it ({@code attended})
 * and warms to them; those who didn't see them don't. The leash to the square and the grave is Commons'
 * {@code GatheringsGameTest}; who weds and who mourns is {@code FamilyRulesTest}.
 */
@GameTestHolder(ExileLegends.MOD_ID)
@PrefixGameTestTemplate(false)
public final class OccasionsGameTest {
    private OccasionsGameTest() {}

    @GameTest(template = "empty")
    public static void attendingIsRememberedByThoseWhoSawIt(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        MinecraftServer server = level.getServer();
        SettlementData.Town town = SettlementData.get(server).found(level, helper.absolutePos(new BlockPos(1, 2, 1)), "Attended Test");
        Townsperson saw = new Townsperson(UUID.randomUUID(), null), away = new Townsperson(UUID.randomUUID(), null);
        town.settlement.people.add(saw);
        town.settlement.people.add(away);
        FolkData data = FolkData.get(server);
        Folk sawFolk = new Folk(saw.id, town.settlement.id, "Mara Reed"), awayFolk = new Folk(away.id, town.settlement.id, "Tobin Reed");
        data.folk.put(saw.id, sawFolk);
        data.folk.put(away.id, awayFolk);
        UUID character = UUID.randomUUID();
        int before = saw.relationship(character);
        int seen = Occasions.attend(server, town.settlement, character, "Ian", List.of(saw.id));
        helper.assertTrue(seen == 1, "one saw them, not " + seen);
        helper.assertTrue(sawFolk.memories().stream().anyMatch(m -> m.kind().equals("attended") && character.equals(m.about())
                && m.weight() == Occasions.ATTENDED_WEIGHT), "the one who saw them should remember it");
        helper.assertTrue(saw.relationship(character) > before, "and warm to them");
        helper.assertTrue(awayFolk.memories().stream().noneMatch(m -> m.kind().equals("attended")),
                "someone who wasn't there remembers nothing");
        data.folk.remove(saw.id);
        data.folk.remove(away.id);
        helper.succeed();
    }
}
