package io.github.stainlessstasis.satiscraftory.building.demolition;

import com.mojang.authlib.GameProfile;
import io.github.stainlessstasis.manifold.factory_component.PortItemHandlers;
import io.github.stainlessstasis.manifold.menu.generator.GeneratorMenu;
import io.github.stainlessstasis.satiscraftory.Satiscraftory;
import io.github.stainlessstasis.satiscraftory.registry.SCGeneratorTypes;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import io.github.stainlessstasis.manifold.factory_component.generator.Generator;
import io.github.stainlessstasis.manifold.menu.generator.GeneratorFuelSlot;
import io.github.stainlessstasis.manifold.util.ItemUtils;
import io.github.stainlessstasis.manifold.util.Scheduler;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(Satiscraftory.MODID)
@PrefixGameTestTemplate(false)
public final class FuelRecoveryGameTests {
    private FuelRecoveryGameTests() {}

    @GameTest(templateNamespace = "manifold", template = "empty_5x3x5", timeoutTicks = 40)
    public static void customFuelStaysWithItsOwner(GameTestHelper h) {
        var user = FakePlayerFactory.get(h.getLevel(), new GameProfile(UUID.randomUUID(), "fuel_owner"));
        var burner = new Generator(SCGeneratorTypes.BIOMASS, 50, new Scheduler());
        var menu = new GeneratorMenu(1, user.getInventory(), burner, 50, 0, 0, 8, 84);
        var slot = menu.getSlot(0);
        var port = PortItemHandlers.generator(() -> burner);
        var plain = new ItemStack(Items.STICK, 3);
        h.assertTrue(slot.mayPlace(plain) && slot.safeInsert(plain, 3).isEmpty(), "plain manual fuel refused");
        h.assertTrue(burner.isBurning() && burner.getHeldCount() == 2, "first fuel debit");
        var marked = new ItemStack(Items.STICK, 4);
        marked.set(DataComponents.CUSTOM_NAME, Component.literal("Survey Marker"));
        var original = marked.copy();
        h.assertTrue(!slot.mayPlace(marked) && ItemStack.matches(original, slot.safeInsert(marked, 2)),
                "modified manual fuel admitted");
        h.assertTrue(!port.isItemValid(0, marked) && ItemStack.matches(original, port.insertItem(0, marked, true))
                && ItemStack.matches(original, port.insertItem(0, marked, false)), "modified automatic fuel admitted");
        user.getInventory().setItem(9, marked);
        menu.quickMoveStack(user, 1);
        h.assertTrue(user.getInventory().items.stream().filter(i -> ItemStack.matches(i, original)).count() == 1
                && user.getInventory().countItem(Items.STICK) == 4 && burner.getHeldCount() == 2,
                "shift-click lost, converted or duplicated stock");
        h.assertTrue(port.insertItem(0, new ItemStack(Items.STICK), false).isEmpty()
                && burner.getHeldCount() == 3, "plain automated fuel refused");
        h.succeed();
    }

    @GameTest(templateNamespace = "manifold", template = "empty_5x3x5", timeoutTicks = 40)
    public static void missingFuelRecipePreservesUnspentStock(GameTestHelper h) {
        var type = ResourceLocation.fromNamespaceAndPath(Satiscraftory.MODID, "test_withdrawn_fuel");
        var id = ItemUtils.idOf(Items.STICK);
        for (boolean lit : new boolean[]{false, true}) {
            var clock = new Scheduler();
            var burner = Generator.restore(type, 50, clock, id, 3, lit, 10, lit ? id : null, lit ? 10 : -1);
            clock.tick(9);
            h.assertTrue(burner.isBurning() == lit, "saved burn changed prematurely");
            clock.tick(10);
            h.assertTrue(!burner.isBurning() && burner.getSupplyRate() == 0 && clock.isEmpty(), "invalid fuel burned");
            h.assertTrue(burner.tryExtractHeld(-1) == 0 && burner.getHeldCount() == 3, "invalid withdrawal changed stock");
            var slot = new GeneratorFuelSlot(burner, 0, 0);
            var original = slot.remove(8);
            h.assertTrue(original.is(Items.STICK) && original.getCount() == 3, "lost or relabelled fuel");
            h.assertTrue(slot.remove(1).isEmpty() && burner.getHeldItemId() == null, "duplicate recovery");
        }
        h.succeed();
    }
}
