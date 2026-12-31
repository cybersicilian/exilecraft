package com.cybersicilian.exile_core.food.husbandry;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.RoleMaterials;
import com.cybersicilian.exile_core.food.FoodStacks;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class CoatBrushingGameTest {
    private CoatBrushingGameTest() {}

    @GameTest(template = "empty", batch = "husbandry")
    public static void brushingFollowsTheAnimalAndTheDay(GameTestHelper h) {
        var player = MockPlayers.join(h, "coat_comb");
        try {
            check(h, player, "naturalist:capybara", RoleMaterials.CAPYBARA_FUR.get());
            check(h, player, "naturalist:boar", RoleMaterials.BOAR_BRISTLES.get());
            check(h, player, "naturalist:zebra", RoleMaterials.ZEBRA_TAIL_HAIR.get());
            check(h, player, "alexsmobs:gazelle", RoleMaterials.GAZELLE_FUR.get());
            var sheep = net.minecraft.world.entity.EntityType.SHEEP.create(h.getLevel());
            if (sheep == null) throw new AssertionError("Missing sheep");
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BRUSH));
            var normal = new PlayerInteractEvent.EntityInteract(player, InteractionHand.MAIN_HAND, sheep);
            CoatBrushing.onInteract(normal);
            h.assertTrue(!normal.isCanceled(), "Sheep must keep ordinary shearing");
        } finally {
            MockPlayers.leave(player);
        }
        h.succeed();
    }

    private static void check(GameTestHelper h, ServerPlayer player, String id, Item fibre) {
        var key = ResourceLocation.parse(id);
        if (!ModList.get().isLoaded(key.getNamespace())) return;
        var type = BuiltInRegistries.ENTITY_TYPE.getOptional(key).orElseThrow();
        if (!(type.create(h.getLevel()) instanceof Animal animal)) throw new AssertionError(id);
        animal.moveTo(player.getX(), player.getY(), player.getZ());
        var brush = new ItemStack(Items.BRUSH);
        var hand = InteractionHand.MAIN_HAND;
        player.setItemInHand(hand, brush);
        var inventory = player.getInventory();
        int before = inventory.countItem(fibre);
        animal.setBaby(false);
        CoatBrushing.onInteract(new PlayerInteractEvent.EntityInteract(player, hand, animal));
        if (animal instanceof TamableAnimal pet && id.equals("naturalist:capybara")) {
            pet.tame(player);
            var stalk = new ItemStack(Items.SUGAR_CANE);
            player.setItemInHand(hand, stalk);
            animal.mobInteract(player, hand);
            h.assertTrue(stalk.isEmpty(), "A capybara did not eat its cane");
            player.setItemInHand(hand, brush);
            pet.setOwnerUUID(java.util.UUID.randomUUID());
            CoatBrushing.onInteract(new PlayerInteractEvent.EntityInteract(player, hand, animal));
            pet.setOwnerUUID(player.getUUID());
        } else {
            animal.setInLove(null); // The same feeding hook as a trough.
        }
        h.assertTrue(Livestock.fed(animal), "Feeding did not reach " + id);
        animal.setBaby(true);
        CoatBrushing.onInteract(new PlayerInteractEvent.EntityInteract(player, hand, animal));
        animal.setBaby(false);
        var blocked = new PlayerInteractEvent.EntityInteract(player, hand, animal);
        blocked.setCanceled(true);
        CoatBrushing.onInteract(blocked);
        h.assertTrue(inventory.countItem(fibre) == before && brush.getDamageValue() == 0,
                "Unfed, young, owned or protected animal brushed: " + id);

        for (int i = 0; i < 2; i++) NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, hand, animal));
        long today = FoodStacks.today(animal.level());
        var record = animal.getPersistentData();
        h.assertTrue(inventory.countItem(fibre) == before + 2 && brush.getDamageValue() == 1
                && record.contains(CoatBrushing.LAST) && record.getLong(CoatBrushing.LAST) == today,
                "Expected one brushing on " + id);
        record.putLong(CoatBrushing.LAST, today - 1);
        NeoForge.EVENT_BUS.post(new PlayerInteractEvent.EntityInteract(player, hand, animal));
        h.assertTrue(inventory.countItem(fibre) == before + 4 && brush.getDamageValue() == 2,
                "Previous day's brushing blocked " + id);
    }
}
