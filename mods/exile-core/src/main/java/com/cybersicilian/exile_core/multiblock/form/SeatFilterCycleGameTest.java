package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.panel.FormedHost;
import com.cybersicilian.exile_core.multiblock.panel.QueueView;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class SeatFilterCycleGameTest {
    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void emptyHandBindsSeatedOriginal(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:catalytic_plant"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "plant formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var reg = h.getLevel().registryAccess();
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "SeatFilterTester"));
        actor.getAbilities().mayBuild = true;
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL)), "panel mount");
        var original = new ItemStack(Items.LAPIS_LAZULI);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Seated Original"));
        // The plant rejects FakePlayer seating; seed its saved representation as in ChemcyclesGameTest.
        m.data().put("sample", original.save(reg));
        actor.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        var view = new FormedHost(m).recipe().orders();
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", view.revision()), "empty-hand add");
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().filter().isEmpty(), "add must not invent a filter");
        var line = ((QueuedProcessor) FormBehaviours.of(m.definition()).orElseThrow()).production(m);
        h.assertTrue(line.pass(0, ItemStack.EMPTY, 1, 0, false).status() == QueueView.Status.RECIPE, "unpinned order");
        h.assertTrue(OrderBook.edit(m, actor, "filter:0:0", view.revision()), "cycle to seated sample");
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(ItemStack.isSameItemSameComponents(view.rows().getFirst().filter(), original)
                && actor.getMainHandItem().isEmpty(), "filter must copy identity without taking another item");
        var save = m.saveWithId(reg);
        m.loadWithComponents(save, reg);
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(ItemStack.isSameItemSameComponents(view.rows().getFirst().filter(), original)
                && ItemStack.isSameItemSameComponents(ItemStack.parseOptional(reg, m.data().getCompound("sample")), original),
                "reload must retain filter and original");
        var changed = new ItemStack(Items.LAPIS_LAZULI);
        m.data().put("sample", changed.save(reg));
        h.assertTrue(line.pass(0, view.rows().getFirst().filter(), 1, 0, false).status() == QueueView.Status.RECIPE,
                "changed components must park the order");
        m.data().remove("sample");
        h.assertTrue(line.pass(0, view.rows().getFirst().filter(), 1, 0, false).status() == QueueView.Status.RECIPE,
                "removed sample must park the order");
        m.data().put("sample", original.save(reg));
        h.assertTrue(OrderBook.edit(m, actor, "filter:0:0", view.revision()), "cycle to clear");
        h.assertTrue(new FormedHost(m).recipe().orders().rows().getFirst().filter().isEmpty(), "cycle clears last option");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
