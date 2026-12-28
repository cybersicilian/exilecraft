package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.crafting.tier.StationTiers;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class HeartbloodAltarGameTest {
    private HeartbloodAltarGameTest() {}

    @GameTest(template = "stockpile_ground")
    public static void bindTheFirstCall(GameTestHelper h) {
        BlockPos pos = new BlockPos(3, 1, 3);
        h.setBlock(pos, CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get());
        if (!(h.getBlockEntity(pos) instanceof CraftingStumpBlockEntity altar))
            throw new GameTestAssertException("missing altar");
        StationTiers.forget(h.getLevel(), altar.getBlockPos());
        altar.refreshTier();
        h.assertTrue(altar.places() == 6 && !altar.owns(2, 0), "the basin stays clear of the six wells");
        var recipes = h.getLevel().getRecipeManager();
        var registries = h.getLevel().registryAccess();
        var stations = StationAssignments.INSTANCE;
        var build = recipes.byKey(ResourceLocation.parse("exile_core:station/heartblood_altar")).orElseThrow();
        h.assertTrue(stations.allows(StationAssignments.STUMP, build, registries)
                && !stations.allows(altar.station(), build, registries), "build the altar before using it");
        if (!ModList.get().isLoaded("exile_frontier")) {
            h.succeed();
            return;
        }

        String suffix = ModList.get().isLoaded("create") ? "" : "_without_create";
        var fork = ResourceLocation.parse("exile_frontier:cracked_tuning_fork" + suffix);
        var recipe = recipes.getAllRecipesFor(RecipeType.CRAFTING).stream()
                .filter(r -> r.id().equals(fork)).findFirst().orElseThrow();
        for (var r : recipes.getAllRecipesFor(RecipeType.CRAFTING)) {
            if (!stations.owns(altar.station(), r, registries)) continue;
            h.assertTrue(stations.allows(altar.station(), r, registries)
                    && RecipeRack.layout(r.value(), altar) != null, "unworkable offering " + r.id());
            for (var other : List.of(StationAssignments.HAND, StationAssignments.STUMP, StationKind.WORKBENCH.id(),
                    StationKind.ENGINEERING_BENCH.id(), StationKind.GRAND_ASSEMBLY_TABLE.id(), StationKind.ARCANA_BENCH.id()))
                h.assertTrue(!stations.allows(other, r, registries), r.id() + " leaked to " + other);
        }

        var inputs = RecipeRack.ingredients(recipe.value());
        var layout = RecipeRack.layout(recipe.value(), altar);
        h.assertTrue(layout != null && inputs.size() == 6, "the first call should take six units");
        for (int i = 0; i < inputs.size(); i++) {
            int[] cell = layout.get(i);
            ItemStack here = altar.at(cell[0], cell[1]);
            ItemStack unit = inputs.get(i).getItems()[0];
            altar.setAt(cell[0], cell[1], unit.copyWithCount(here.getCount() + 1));
        }
        var fit = TrayWork.match(altar);
        h.assertTrue(fit != null && fit.holder().id().equals(fork) && TrayWork.strokesFor(altar, fit) == 2,
                "a bare altar binds the fork in two beats");
        ServerPlayer player = MockPlayers.join(h, "bell_caller");
        try {
            var output = recipe.value().getResultItem(registries).getItem();
            altar.craft(player, false);
            h.assertTrue(altar.items().stream().mapToInt(ItemStack::getCount).sum() == 6
                    && player.getInventory().countItem(output) == 0, "the first beat keeps all offerings");
            altar.craft(player, false);
            h.assertTrue(altar.gridEmpty() && player.getInventory().countItem(output) == 1,
                    "the second beat spends one set and gives one fork");
            h.succeed();
        } finally {
            MockPlayers.leave(player);
        }
    }

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "heartblood_circle", timeoutTicks = 250)
    public static void channelOnTheKeptTray(GameTestHelper h) {
        var f = FormGameTest.build(h, HeartbloodCircle.ID, FormGameTest.hammer());
        BlockPos pos = h.absolutePos(f.controller().above());
        var altar = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(pos);
        altar.setAt(0, 0, new ItemStack(Items.COPPER_INGOT, 4));
        h.assertTrue(HeartbloodCircle.master(h.getLevel(),pos) == null, "loose blocks cannot cast");
        h.assertTrue(FormGameTest.strike(h,f) == FormService.Outcome.FORMED, "hammer should close the circle");
        var master = HeartbloodCircle.master(h.getLevel(),pos);
        h.assertTrue(master != null && h.getLevel().getBlockEntity(pos) == altar
                && altar.item(0,0).getCount()==4, "the real shared tray survives forming");
        var rules = HeartbloodLayout.rules();
        h.assertTrue(rules.identify(altar)==HeartbloodMessages.Action.NONE, "protect boss stacks");
        if (!ModList.get().isLoaded("exile_frontier") || Spellcraft.body()==com.cybersicilian.exile_core.spellcraft.SpellBody.NONE) {
            h.succeed(); // Only the combined pack has both the Act 1 root and a caster bar.
            return;
        }
        ServerPlayer player = MockPlayers.join(h, "circle_keeper");
        try {
            player.setPos(pos.getX()+1.5,pos.getY()+.1,pos.getZ()+.5);
            player.getInventory().clearContent();
            checkBinding(h,master,player);
            player.getInventory().clearContent();
            var tab=ProgressTabs.INSTANCE.tabs().stream().filter(t->t.act()==1).findFirst().orElseThrow();
            var root=h.getLevel().getServer().getAdvancements().get(tab.root());
            root.value().criteria().keySet().forEach(k->player.getAdvancements().award(root,k));
            h.assertTrue(Acts.of(player)>=1,"the first school opens");
            var body=Spellcraft.body();
            body.addMana(player,body.maxMana(player)-body.mana(player));
            var request=new HeartbloodMessages.Cast(pos,HeartbloodMessages.Action.FEATHERFALL);
            var offer=new ItemStack(Items.ROTTEN_FLESH,2);
            BlockPos cup=pos.offset(1,0,1);
            var hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(cup),
                    net.minecraft.core.Direction.UP,cup,false);
            var circle=new HeartbloodCircle();
            var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
            circle.use(master,"chalice",player,hand,offer,hit);
            h.assertTrue(offer.getCount()==2 && HeartbloodCircle.cups(master)==0,"chalices never take sacrifices");
            HeartbloodCircle.basin(player,pos,offer);
            h.assertTrue(offer.getCount()==1 && HeartbloodCircle.cups(master)==1,"the basin feeds storage");
            HeartbloodCircle.fill(master,0,false);
            HeartbloodCircle.fill(master,3,true);
            BlockPos stored=HeartbloodCircle.cupPos(master,3);
            hit=new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(stored),
                    net.minecraft.core.Direction.UP,stored,false);
            for(int slot=0;slot<36;slot++) player.getInventory().setItem(slot,new ItemStack(Items.STONE,64));
            player.setItemInHand(hand,new ItemStack(Items.GLASS_BOTTLE,2));
            circle.use(master,"chalice",player,hand,player.getMainHandItem(),hit);
            h.assertTrue(player.getMainHandItem().getCount()==2 && HeartbloodCircle.cups(master)==8,
                    "no space for the vessel preserves the bottle and blood");
            player.getInventory().clearContent();
            player.setItemInHand(hand,new ItemStack(Items.GLASS_BOTTLE));
            circle.use(master,"chalice",player,hand,player.getMainHandItem(),hit);
            h.assertTrue(player.getMainHandItem().is(CraftingRegistry.BLOOD_VESSEL.get()) &&
                    HeartbloodCircle.cups(master)==0,"one vessel per stored unit");
            circle.use(master,"chalice",player,hand,player.getMainHandItem(),hit);
            h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) &&
                    HeartbloodCircle.cups(master)==8,"decant returns the bottle");
            for (var focus : rules.rites()) {
                lay(altar,focus);
                h.assertTrue(rules.identify(altar)==focus.action(),"each arrangement has one meaning");
                if (focus.minimum()>1) {
                    HeartbloodCircle.cast(player,new HeartbloodMessages.Cast(pos,focus.action()));
                    h.assertTrue(!HeartbloodCircle.channeling(player),"higher rites need deeper layers");
                }
            }
            lay(altar,rules.rites().get(0));
            h.assertTrue(rules.identify(altar)==HeartbloodMessages.Action.STORM_SIGHT,"metal far");
            lay(altar,rules.rites().get(1));
            h.assertTrue(rules.identify(altar)==HeartbloodMessages.Action.FEATHERFALL,"feathers far");
            HeartbloodCircle.cast(player,request);
            h.assertFalse(player.hasEffect(MobEffects.SLOW_FALLING),"never instant");
            circle.use(master,"chalice",player,hand,player.getMainHandItem(),hit);
            h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && HeartbloodCircle.cups(master)==8,
                    "a channel locks withdrawals");
            h.runAfterDelay(rules.rites().get(1).spell(1).ticks()+3,()->{
                try {
                    h.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING) && HeartbloodCircle.cups(master)==0,
                            "release spends the full cup");
                    h.assertTrue(player.getData(Spellcraft.MASTERY).marks(School.EVOCATION)==1,
                            "one mark per spell");
                    h.getLevel().destroyBlock(h.absolutePos(f.struck()),false);
                    h.assertTrue(HeartbloodCircle.master(h.getLevel(),pos)==null
                            && rules.identify(altar)==HeartbloodMessages.Action.FEATHERFALL,"teardown keeps all six foci");
                } finally {
                    HeartbloodCircle.interrupt(player);
                    MockPlayers.leave(player);
                }
                h.succeed();
            });
        } catch (RuntimeException | Error failure) {
            HeartbloodCircle.interrupt(player);
            MockPlayers.leave(player);
            throw failure;
        }
    }

    private static void checkBinding(GameTestHelper h, com.cybersicilian.exile_core.multiblock.form.FormedMachine master,
                                     ServerPlayer player) {
        var slain=net.minecraft.world.entity.EntityType.ZOMBIE.create(h.getLevel());
        var other=net.minecraft.world.entity.EntityType.SKELETON.create(h.getLevel());
        var hand=net.minecraft.world.InteractionHand.MAIN_HAND;
        var gear=new ItemStack(Items.SHEARS);
        gear.setDamageValue(30);
        player.setItemInHand(hand,gear);
        var action=HeartbloodMessages.Action.SOUL_STITCH;
        h.assertTrue(PlinthRites.ready(player,master,action)==HeartbloodMessages.State.SOUL,"blood alone holds no soul");
        PlinthRites.remember(master,player,slain);
        var binding=PlinthRites.Binding.start(master,player);
        player.setItemInHand(hand,gear.copy());
        h.assertTrue(binding.apply(master,player)==HeartbloodMessages.State.BROKEN,"identical substitute cannot bind");
        player.setItemInHand(hand,gear);
        h.assertTrue(binding.apply(master,player)==HeartbloodMessages.State.DONE,"bind the original stack");
        h.assertTrue(PlinthRites.soul(master,player).isEmpty(),"no second use of a captured soul");
        player.setItemInHand(hand,gear.copy());
        PlinthRites.mend(player,other);
        h.assertTrue(player.getMainHandItem().getDamageValue()==30,"wrong species does not mend");
        PlinthRites.mend(player,slain);
        h.assertTrue(player.getMainHandItem().getDamageValue()==18,"component travels with the item");
    }

    private static void lay(CraftingStumpBlockEntity altar, HeartbloodLayout.Focus focus) {
        for (int n=0;n<6;n++) altar.setAt(n/3,n%3,new ItemStack(focus.pattern().wells().get(n)));
    }
}
