package com.cybersicilian.exile_core.ledger;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.gametest.Arena;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biomes;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * The Ledger's climate readout (#807, the bee meter folded in) reads where you stand: in an iced glass room in the
 * desert it reads the room, indoors and colder, and on the open sand beside it the desert, outdoors. Through the page
 * packet both ways, as the Home spread gets it.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class LedgerHereGameTest {
    private static final GameProfile READER =
            new GameProfile(UUID.fromString("4a7e0000-0000-4000-8000-000000000807"), "ledger_here_test");
    private static final BlockPos INSIDE = new BlockPos(0, 2, 0), OUTSIDE = new BlockPos(6, 2, 0);

    private LedgerHereGameTest() {}

    @GameTest(template = "empty", timeoutTicks = 100)
    public static void theReadoutReadsTheRoomWhereYouStand(GameTestHelper h) {
        Arena.icedGlassRoom(h);
        Arena.inBiome(h, Biomes.DESERT, 12, () -> {
            LedgerView.Here in = at(h, INSIDE), out = at(h, OUTSIDE);
            if (!in.read() || !out.read()) h.fail("The readout read nothing");
            else if (!in.indoors() || out.indoors()) h.fail("Indoors should be the room only: in " + in + ", out " + out);
            else if (in.tempC() >= out.tempC()) h.fail("The iced room (" + in.tempC() + " °C) should read colder than the desert (" + out.tempC() + " °C)");
            else if (!out.cropBands().contains("desert")) h.fail("Desert climate should fit the desert crop band, got " + out.cropBands());
            else h.succeed();
        });
    }

    private static LedgerView.Here at(GameTestHelper h, BlockPos rel) {
        ServerPlayer player = FakePlayerFactory.get(h.getLevel(), READER);
        BlockPos at = h.absolutePos(rel);
        player.moveTo(at.getX() + 0.5, at.getY(), at.getZ() + 0.5);
        return LedgerView.readHere(LedgerView.writeHere(player));
    }
}
