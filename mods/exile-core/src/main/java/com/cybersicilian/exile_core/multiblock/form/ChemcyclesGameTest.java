package com.cybersicilian.exile_core.multiblock.form;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.compat.resonance.LiquidResonance;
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
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class ChemcyclesGameTest {
    @GameTest(template = "empty", batch = "exile_machine_frame")
    public static void seatedSampleOrderRetriesFullProduct(GameTestHelper h) {
        var f = FormGameTest.build(h, ResourceLocation.parse("exile_core:catalytic_plant"), FormGameTest.hammer());
        var c = f.controller();
        var frame = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("exile_core:steel_machine_frame")).orElseThrow();
        h.setBlock(c.offset(-1, 0, 1), frame);
        h.assertTrue(FormGameTest.strikeAt(h, c, f.hammer()) == FormService.Outcome.FORMED, "plant formation");
        var m = (FormedMasterBlockEntity) h.getBlockEntity(c);
        var reg = h.getLevel().registryAccess();
        var actor = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "PlantQueueTester"));
        actor.getAbilities().mayBuild = true;
        h.assertTrue(FrameSocket.mount(m, h.absolutePos(c.offset(-1, 0, 1)), Direction.SOUTH,
                FacadeItem.stack(FrameSocket.Role.PANEL, PanelGrade.STEEL)), "panel mount");
        var original = new ItemStack(Items.LAPIS_LAZULI);
        original.set(DataComponents.CUSTOM_NAME, Component.literal("Original Sample"));
        // A real player must seat the sample in normal play. Seed its saved representation here:
        // the queue fixture uses a FakePlayer, which the plant deliberately refuses for seating.
        m.data().put("sample", original.save(reg));
        var line = ((QueuedProcessor) FormBehaviours.of(m.definition()).orElseThrow()).production(m);
        h.assertTrue(line.name(0).equals(original.getHoverName()) && line.inputs().size() == 1
                && ItemStack.isSameItemSameComponents(line.inputs().getFirst(), original), "named plan or original");
        var other = new ItemStack(Items.LAPIS_LAZULI);
        h.assertTrue(line.pass(0, other, 1, 0, false).status() == QueueView.Status.RECIPE,
                "different components must not match the seated original");
        actor.setItemInHand(InteractionHand.MAIN_HAND, original.copy());
        var view = new FormedHost(m).recipe().orders();
        h.assertTrue(OrderBook.edit(m, actor, "add:0:0", view.revision()), "add sample order");
        var stock = FormedStock.read(m.data(), "stock", 4, reg);
        h.assertTrue(stock.load(new ItemStack(Items.COBBLESTONE, 16), 64) == 16, "feed fixture");
        for (int i = 0; i < 4; i++) h.assertTrue(stock.lay(FormGameTest.fullStack(Items.DIRT)) == 0, "full table fixture");
        stock.write(m.data(), "stock", reg);
        m.data().putInt("power", 24000);
        h.assertTrue(FormedFluidFaces.Tank.put(m, "carrier", 16000,
                new FluidStack(LiquidResonance.fluid(), 500)) == 500, "carrier fixture");
        OrderBook.run(m, 1);
        view = new FormedHost(m).recipe().orders();
        stock = FormedStock.read(m.data(), "stock", 4, reg);
        h.assertTrue(view.rows().size() == 1 && view.rows().getFirst().status() == QueueView.Status.FULL
                && stock.count() == 16 && stock.made() == 4 * new ItemStack(Items.DIRT).getMaxStackSize() && m.data().getInt("power") == 24000
                && FormedFluidFaces.Tank.held(m, "carrier").getAmount() == 500
                && !m.data().contains(ProcessWork.JOB), "full output debited resources");
        var saved = m.saveWithId(reg);
        m.loadWithComponents(saved, reg);
        view = new FormedHost(m).recipe().orders();
        h.assertTrue(view.rows().size() == 1 && ItemStack.isSameItemSameComponents(view.rows().getFirst().filter(), original)
                && ItemStack.isSameItemSameComponents(ItemStack.parseOptional(reg, m.data().getCompound("sample")), original),
                "reload lost order or original");
        stock = FormedStock.read(m.data(), "stock", 4, reg);
        stock.lift(0);
        stock.write(m.data(), "stock", reg);
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "stock", 4, reg);
        h.assertTrue(new FormedHost(m).recipe().orders().rows().isEmpty() && stock.count() == 8
                && stock.onTable(new ItemStack(Items.LAPIS_LAZULI)) == 8 && m.data().getInt("power") == 12000
                && FormedFluidFaces.Tank.held(m, "carrier").getAmount() == 250
                && ItemStack.isSameItemSameComponents(ItemStack.parseOptional(reg, m.data().getCompound("sample")), original),
                "retry did not produce exactly one batch while retaining original");
        OrderBook.run(m, 1);
        stock = FormedStock.read(m.data(), "stock", 4, reg);
        h.assertTrue(stock.count() == 8 && stock.onTable(new ItemStack(Items.LAPIS_LAZULI)) == 8
                && m.data().getInt("power") == 12000 && FormedFluidFaces.Tank.held(m, "carrier").getAmount() == 250,
                "completed order produced twice");
        FormGameTest.clear(h, f);
        h.succeed();
    }
}
