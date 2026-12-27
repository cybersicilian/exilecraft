package com.cybersicilian.exile_frontier.foundry;

import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.cue.Talk;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileFrontier.MOD_ID)
@PrefixGameTestTemplate(false)
public final class WakeSparesGameTest {
    private WakeSparesGameTest() {}

    private static List<Talk.Option> show(ServerPlayer player, CaretakerEntity keeper) {
        List<Talk.Option> rows = keeper.offers(player, "spares");
        Talk.open(player, keeper, Component.literal("Spares"), rows);
        return rows;
    }

    @GameTest(template = "empty")
    public static void oneRealSpareForTwoSleepers(GameTestHelper h) {
        CaretakerEntity keeper = h.spawnWithNoFreeWill(FrontierRegistries.CARETAKER.get(), new BlockPos(1, 2, 1));
        ServerPlayer a = MockPlayers.join(h, "spare_a");
        ServerPlayer b = MockPlayers.join(h, "spare_b");
        MockPlayers.check(h, List.of(a, b), () -> {
            a.moveTo(keeper.position());
            b.moveTo(keeper.position());
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            if (!show(b, keeper).isEmpty()) return "stock appeared on first wake";
            ItemStack fibre = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_tinkers:plant_fibre")), 7);
            if (fibre.isEmpty()) return "missing fibre";
            a.setItemInHand(InteractionHand.MAIN_HAND, fibre);
            String closed = show(a, keeper).get(0).id();
            Talk.open(a, keeper, Component.literal("Another question"), List.of());
            keeper.choose(a, closed);
            if (fibre.getCount() != 7 || !keeper.answerIcons(a, "spares").isEmpty())
                return "an answer from a superseded page moved an item";
            String leave = show(a, keeper).get(0).id();
            keeper.choose(a, closed); // the delayed click cannot withdraw a fresh offer
            keeper.choose(a, leave);
            keeper.choose(a, leave);
            if (fibre.getCount() != 6 || keeper.answerIcons(b, "spares").size() != 1) return "sixth fibre taken";
            String early = show(b, keeper).get(0).id();
            b.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.STICK));
            keeper.choose(b, early);
            if (!b.getMainHandItem().is(Items.STICK)) return "occupied hand replaced";
            b.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            ItemStack blade = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("tconstruct:small_blade")));
            if (blade.isEmpty()) return "missing blade";
            blade.set(DataComponents.CUSTOM_NAME, Component.literal("Edda"));
            a.setItemInHand(InteractionHand.MAIN_HAND, blade);
            String changed = show(a, keeper).get(0).id();
            blade.set(DataComponents.CUSTOM_NAME, Component.literal("Linn"));
            keeper.choose(a, changed);
            if (blade.isEmpty()) return "a different blade was given";
            ItemStack expected = blade.copy();
            keeper.choose(a, show(a, keeper).get(0).id());
            if (!a.getMainHandItem().isEmpty()) return "deposit did not debit";
            String stale = show(a, keeper).get(0).id();
            CompoundTag saved = new CompoundTag();
            keeper.addAdditionalSaveData(saved);
            keeper.readAdditionalSaveData(saved);
            keeper.choose(a, stale);
            if (!a.getMainHandItem().isEmpty() || keeper.answerIcons(a, "spares").size() != 2)
                return "reload lost stock or accepted an old offer";
            String first = show(a, keeper).get(0).id();
            String second = show(b, keeper).get(0).id();
            keeper.choose(a, first);
            keeper.choose(b, second);
            if (!ItemStack.isSameItemSameComponents(a.getMainHandItem(), expected)
                    || !b.getMainHandItem().isEmpty()) return "two got the same blade or lost its name";
            var left = show(b, keeper);
            if (left.size() != 1) return "wrong stock after competing claims";
            b.setGameMode(GameType.CREATIVE);
            keeper.choose(b, left.get(0).id());
            b.setGameMode(GameType.SURVIVAL);
            if (!b.getMainHandItem().isEmpty()) return "creative withdrew the last fibre";
            keeper.choose(b, show(b, keeper).get(0).id());
            if (b.getMainHandItem().getCount() != 1 || !b.getMainHandItem().is(fibre.getItem())
                    || !keeper.answerIcons(a, "spares").isEmpty()) return "fibre miscounted";
            return null;
        });
    }
}
