package com.cybersicilian.exile_core.artefact;

import com.cybersicilian.exile.rules.artifact.ArtefactState;
import com.cybersicilian.exile_core.ExileCore;
import com.mojang.authlib.GameProfile;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Artefacts (#2485): one claim per server; a lost one returns after seven days; the sweep claims a pending stack and
 * removes a copy. Each test uses its own ad-hoc id, so the tests never share a ledger entry.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ArtefactGameTest {
    private ArtefactGameTest() {}

    private static ResourceLocation fresh(String name) {
        return ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "test/" + name + "_" + UUID.randomUUID());
    }

    private static ServerPlayer player(GameTestHelper h, String name) {
        return FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "artefact_" + name));
    }

    @GameTest(template = "empty", batch = "artefact")
    public static void anArtefactIsClaimedOnce(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ResourceLocation id = fresh("once");
        ItemStack first = new ItemStack(Items.IRON_SWORD), second = new ItemStack(Items.IRON_SWORD);
        h.assertTrue(Artefacts.claim(server, id, first, null), "an unmade Artefact can be made");
        h.assertTrue(Artefacts.genuine(server, first), "the made stack is the genuine one");
        h.assertFalse(Artefacts.claim(server, id, second, null), "a made Artefact can't be made again");
        h.assertTrue(Artefacts.mark(second).isEmpty(), "the refused stack stays unmarked");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "artefact")
    public static void aLostArtefactReturnsAfterSevenDays(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ResourceLocation id = fresh("lost");
        Artefacts.claim(server, id, new ItemStack(Items.IRON_SWORD), null);
        Artefacts.lose(server, id);
        long lostAt = Artefacts.state(server, id).lostAt();
        h.assertTrue(Artefacts.state(server, id).phase() == ArtefactState.Phase.LOST, "it is lost");
        Artefacts.settle(server, lostAt + ArtefactState.RETURN_TICKS - 1);
        h.assertFalse(Artefacts.available(server, id), "it is still lost a tick before the seven days are up");
        Artefacts.settle(server, lostAt + ArtefactState.RETURN_TICKS);
        h.assertTrue(Artefacts.available(server, id), "after seven days its source may make it again");
        h.succeed();
    }

    @GameTest(template = "empty", batch = "artefact")
    public static void theSweepClaimsPendingAndRemovesCopies(GameTestHelper h) {
        MinecraftServer server = h.getLevel().getServer();
        ServerPlayer p = player(h, "sweep");
        ResourceLocation id = fresh("sweep");

        ItemStack bought = new ItemStack(Items.IRON_SWORD);
        Artefacts.write(bought, new Artefacts.Mark(id, Optional.empty()));
        p.getInventory().setItem(0, bought);
        Artefacts.sweep(p);
        h.assertTrue(Artefacts.genuine(server, p.getInventory().getItem(0)), "a pending stack picked up is claimed");
        h.assertTrue(Artefacts.state(server, id).holders().contains(p.getUUID()), "the holder is recorded");

        p.getInventory().setItem(1, p.getInventory().getItem(0).copy());
        ItemStack stale = new ItemStack(Items.IRON_SWORD);
        Artefacts.write(stale, new Artefacts.Mark(id, Optional.empty()));
        p.getInventory().setItem(2, stale);
        ItemStack forged = new ItemStack(Items.IRON_SWORD);
        Artefacts.write(forged, new Artefacts.Mark(id, Optional.of(UUID.randomUUID())));
        p.getInventory().setItem(3, forged);
        Artefacts.sweep(p);
        h.assertFalse(p.getInventory().getItem(0).isEmpty(), "the genuine one stays");
        h.assertTrue(p.getInventory().getItem(1).isEmpty(), "a copy with the same token is removed");
        h.assertTrue(p.getInventory().getItem(2).isEmpty(), "a pending one of a made Artefact is removed");
        h.assertTrue(p.getInventory().getItem(3).isEmpty(), "a stack with a wrong token is removed");
        h.assertTrue(Artefacts.refuses(server, stale), "a shop refuses a listing whose Artefact was made since");
        h.succeed();
    }
}
