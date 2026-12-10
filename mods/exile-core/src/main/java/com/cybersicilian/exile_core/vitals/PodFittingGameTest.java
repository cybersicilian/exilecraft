package com.cybersicilian.exile_core.vitals;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** #1176: a Heart Container is not eaten from the hand; fitted at a pod it adds one to the pattern. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PodFittingGameTest {
    private PodFittingGameTest() {}

    @GameTest(template = "empty")
    public static void heartsAreFittedAtThePod(GameTestHelper h) {
        if (!ModList.get().isLoaded("paraglider")) {
            h.succeed();   // no vessels without Paraglider
            return;
        }
        ItemStack heart = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("paraglider", "heart_container")), 2);
        h.assertTrue(PodFitting.fits(heart), "a Heart Container is fitted at a pod");
        ServerPlayer p = SpellcraftTestKit.caster(h, "pod-fitting");
        p.setItemInHand(InteractionHand.MAIN_HAND, heart);
        boolean refused = NeoForge.EVENT_BUS.post(new PlayerInteractEvent.RightClickItem(p, InteractionHand.MAIN_HAND)).isCanceled();
        h.assertTrue(refused, "used from the hand, it is refused");
        int before = PodFitting.fitted(p);
        boolean took = PodFitting.fit(p, heart);   // false only at Paraglider's cap
        h.assertTrue(PodFitting.fitted(p) == before + (took ? 1 : 0), "one more fitted when it took");
        h.assertTrue(heart.getCount() == (took ? 1 : 2), "and one taken from the stack when it took");
        h.succeed();
    }
}
