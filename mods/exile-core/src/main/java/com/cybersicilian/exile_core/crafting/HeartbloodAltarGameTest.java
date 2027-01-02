package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile_core.multiblock.form.MachineActivity;
import com.cybersicilian.exile.rules.spellcraft.School;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.multiblock.form.FormGameTest;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.progress.Acts;
import com.cybersicilian.exile_core.progress.ProgressTabs;
import com.cybersicilian.exile_core.spellcraft.Spellcraft;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.block.Blocks;
import com.cybersicilian.exile_core.gametest.Arena;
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
            h.assertTrue(HeartbloodCircle.casting(master,h.getLevel().getGameTime()).sign==RiteMotion.FEATHERFALL,
                    "ordinary channels show their own sign without a star");
            var channel = MachineActivity.state(master.data());
            h.assertTrue(channel.getBoolean("channeling") && channel.getInt("selected") == 8
                    && channel.getInt("spent_cups") == 0 && !TableWork.live(channel).isEmpty(),
                    "a visible focus and a selected cup do not imply a debit");
            h.assertFalse(player.hasEffect(MobEffects.SLOW_FALLING),"never instant");
            circle.use(master,"chalice",player,hand,player.getMainHandItem(),hit);
            h.assertTrue(player.getMainHandItem().is(Items.GLASS_BOTTLE) && HeartbloodCircle.cups(master)==8,
                    "a channel locks withdrawals");
            h.runAfterDelay(rules.rites().get(1).spell(1).ticks()+3,()->{
                try {
                    h.assertTrue(player.hasEffect(MobEffects.SLOW_FALLING) && HeartbloodCircle.cups(master)==0,
                            "release spends the full cup");
                    var paid = MachineActivity.state(master.data());
                    h.assertTrue(!paid.getBoolean("channeling") && paid.getInt("spent_cups") == 8
                            && paid.getInt("mask") == 0 && "done".equals(paid.getString("status"))
                            && TableWork.live(paid).equals(TableWork.live(channel)), "the altar keeps its focus");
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

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "heartblood_star", timeoutTicks = 250)
    public static void channelAStarRite(GameTestHelper h) {
        var f = FormGameTest.build(h,HeartbloodCircle.ID,FormGameTest.hammer());
        h.assertTrue(FormGameTest.strike(h,f)==FormService.Outcome.FORMED,"form the circle");
        BlockPos pos = h.absolutePos(f.controller().above());
        var altar = (CraftingStumpBlockEntity) h.getLevel().getBlockEntity(pos);
        var m = HeartbloodCircle.master(h.getLevel(),pos);
        var rules = HeartbloodLayout.rules();
        var haste = HeartbloodMessages.Action.STAR_HASTE;
        var focus = rules.rites().stream().filter(r -> r.action()==haste).findFirst().orElseThrow();
        var cast = new HeartbloodMessages.Cast(pos,haste);
        lay(altar,focus);
        HeartbloodCircle.fill(m,0,true);
        var player = MockPlayers.join(h,"star_keeper");
        try {
            player.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
            player.setPos(pos.getX()+1.5,pos.getY()+.1,pos.getZ()+.5);
            HeartbloodCircle.cast(player,cast);
            h.assertFalse(HeartbloodCircle.channeling(player),"the focus alone cannot power a star rite");
            StarAura.install(player,m,new ItemStack(Items.NETHER_STAR));
            HeartbloodCircle.cast(player,cast);
            h.assertTrue(HeartbloodCircle.channeling(player) && !StarAura.bound(m,haste),"no instant aura");
            h.assertTrue(StarAura.display(h.getLevel(),pos).main()==StarMotion.HASTE,"show the channel before release");
            HeartbloodCircle.cast(player,new HeartbloodMessages.Cast(pos,HeartbloodMessages.Action.CANCEL));
            h.assertTrue(StarAura.display(h.getLevel(),pos).main()==StarMotion.GOLD,"cancel restores the previous light");
            h.assertTrue(!HeartbloodCircle.channeling(player) && !StarAura.bound(m,haste)
                    && HeartbloodCircle.cups(m)==1 && !m.data().contains("cairn_duration"),"cancel preserves the cup");
            var stopped = MachineActivity.state(m.data());
            h.assertTrue("interrupted".equals(stopped.getString("status")) && stopped.getBoolean("free")
                    && stopped.getInt("spent_cups") == 0 && stopped.getFloat("refund") == 0,
                    "no invented refund or cup transfer for a free cancellation");
            HeartbloodCircle.cast(player,cast);
            h.runAfterDelay(focus.spell(1).ticks()+3,()->{
                try {
                    h.assertTrue(StarAura.bound(m,haste) && player.hasEffect(MobEffects.DIG_SPEED)
                            && HeartbloodCircle.cups(m)==0 && rules.identify(altar)==haste,
                            "release sustains Haste, spends the cup and keeps all six foci");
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

    @GameTest(template = "empty", templateNamespace = ExileCore.MODID, batch = "cairn_watch", timeoutTicks = 400)
    public static void fiveCoursesAndFittings(GameTestHelper h) {
        BlockPos at=new BlockPos(6,7,6);
        Arena.whenLoaded(h,at.offset(-6,-5,-6),at.offset(6,3,6),()->{
            Arena.clear(h,at,20);
            Arena.open(h,at.offset(-5,-5,-5),at.offset(5,2,5));
            var rules=HeartbloodLayout.rules();
            h.assertTrue(rules!=null && rules.rites().size()==33,"five course pages and six star rites");
            for(int r=2;r<=5;r++) {
                var layer=rules.layers().get(r-2);
                for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++)
                    h.setBlock(at.offset(x,-r,z),RitualRules.corner(x,z,r) ? layer.corners() : layer.field());
            }
            for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) {
                boolean corner=RitualRules.corner(x,z,1);
                h.setBlock(at.offset(x,-1,z),corner ? Blocks.COPPER_GRATE :
                        x==0 && z==0 ? Blocks.CHISELED_STONE_BRICKS : Blocks.STONE_BRICKS);
                if(corner) h.setBlock(at.offset(x,0,z),Blocks.FLOWER_POT);
            }
            h.setBlock(at,CraftingRegistry.STATIONS.get(StationKind.HEARTBLOOD_ALTAR).get());
            h.assertTrue(FormGameTest.strikeAt(h,at.below(),FormGameTest.hammer())!=FormService.Outcome.FORMED,
                    "masonry must not conduct the ritual in place of copper channels");
            for (var side : net.minecraft.core.Direction.Plane.HORIZONTAL)
                h.setBlock(at.below().relative(side),Blocks.CUT_COPPER);
            h.assertTrue(FormGameTest.strikeAt(h,at.below(),FormGameTest.hammer())==FormService.Outcome.FORMED,"form on the courses");
            var level=h.getLevel();
            var pos=h.absolutePos(at);
            var m=HeartbloodCircle.master(level,pos);
            h.assertTrue(m!=null && rules.tier(level,pos)==5,"complete cairn");
            checkInlet(h,m);
            var battle=rules.rites().stream().filter(f -> f.action()==HeartbloodMessages.Action.BATTLE).findFirst().orElseThrow().spell(5);
            var peace=rules.rites().stream().filter(f -> f.action()==HeartbloodMessages.Action.PEACE).findFirst().orElseThrow().spell(5);
            for (int i=0;i<4;i++) CairnSpawns.cast(m,battle);
            h.assertTrue(CairnSpawns.pressure(level,pos.east(48))==3 && CairnSpawns.pressure(level,pos.east(49))==0
                    && CairnSpawns.attempts(level,new net.minecraft.world.level.ChunkPos(pos))==12,"stack and radius");
            CairnSpawns.remove(m);
            h.assertTrue(CairnSpawns.pressure(level,pos)==0,"unformed field");
            CairnSpawns.refresh(m);
            CairnSpawns.cast(m,peace);
            h.assertTrue(CairnSpawns.pressure(level,pos)==2 && !CairnSpawns.bonus(level,pos,8),"opposed stack");
            var cart=h.spawn(EntityType.MINECART,at.east(5));
            var prisoner=h.spawn(EntityType.ZOMBIE,at.east(5));
            var attacker=h.spawn(EntityType.ZOMBIE,at.north(5));
            try {
                prisoner.setNoAi(true);
                attacker.setNoAi(true);
                h.assertTrue(prisoner.startRiding(cart,true) && CairnWatch.captive(prisoner)
                        && !CairnWatch.threat(prisoner) && !CairnWatch.captive(attacker),"captives and attackers are disjoint");
                float before=prisoner.getHealth(), hp=attacker.getHealth();
                var bars=at.below().east(3);
                h.setBlock(bars,Blocks.IRON_BARS);
                CairnWatch.pulse(m,rules);
                h.assertTrue(prisoner.getHealth()==before,"iron alone cannot draw");
                h.assertTrue(m.data().getBoolean("course_5"),"all course marks lit");
                h.setBlock(bars.below(),Blocks.BONE_BLOCK);
                for(int i=0;i<4;i++) HeartbloodCircle.fill(m,i,true);
                CairnWatch.pulse(m,rules);
                h.assertTrue(prisoner.getHealth()==before,"full cups cannot draw");
                for(int i=0;i<4;i++) HeartbloodCircle.fill(m,i,false);
                CairnWatch.pulse(m,rules);
                h.assertTrue(prisoner.getHealth()==before-2 && HeartbloodCircle.cups(m)==1,"one heart buys one cup");
                h.setBlock(at.below().west(2),Blocks.LIGHTNING_ROD);
                h.setBlock(at.below(2),Blocks.AIR);
                CairnWatch.pulse(m,rules);
                h.assertTrue(rules.tier(level,pos)==1 && attacker.getHealth()==hp && !m.data().getBoolean("course_5"),
                        "a gap suspends all higher layers and their marks");
                h.setBlock(at.below(2),rules.layers().getFirst().field());
                h.setBlock(at.north(3).above(),Blocks.STONE);
                h.setBlock(at.north(3),Blocks.STONE);
                CairnWatch.pulse(m,rules);
                h.assertTrue(attacker.getHealth()==hp && HeartbloodCircle.cups(m)==1,"no firing through walls");
                h.setBlock(at.north(3).above(),Blocks.AIR);
                h.setBlock(at.north(3),Blocks.AIR);
                CairnWatch.pulse(m,rules);
                h.assertTrue(attacker.getHealth()<hp && HeartbloodCircle.cups(m)==0 && CairnWatch.shots(m)==3,
                        "a clear hit opens one cup and banks three strikes");
                h.assertTrue(prisoner.getHealth()==before-2,"the donor rests and the rod spares it");
                var frost=rules.rites().stream().filter(r -> r.action()==HeartbloodMessages.Action.FROST_THORN)
                        .findFirst().orElseThrow().spell(5);
                CairnWatch.prime(m,frost);
                attacker.invulnerableTime=0;
                CairnWatch.pulse(m,rules);
                h.assertTrue(CairnWatch.shots(m)==15 && attacker.hasEffect(MobEffects.MOVEMENT_SLOWDOWN),
                        "one enchanted hit from prepaid charges");
                h.setBlock(at.below().west(2),Blocks.AIR);
                CairnWatch.pulse(m,rules);
                h.assertTrue(CairnWatch.shots(m)==15,"lifting the rod pauses the volley");
                var keeper=MockPlayers.join(h,"star_keeper");
                try {
                    keeper.setPos(pos.getX()+1.5,pos.getY()+.1,pos.getZ()+.5);
                    var stars=new ItemStack(Items.NETHER_STAR,2);
                    HeartbloodCircle.basin(keeper,pos,stars);
                    HeartbloodCircle.basin(keeper,pos,stars);
                    h.assertTrue(stars.getCount()==1 && StarAura.active(level,pos),"one paid star per formed base");
                    h.assertTrue(CairnSpawns.pressure(level,pos)==2 && StarAura.display(level,pos).main()==StarMotion.BATTLE
                            && !m.data().contains("cairn_spawn_battle") && !m.data().contains("cairn_spawn_peace"),
                            "fitting a star captures the live balance without timers");
                    CairnSpawns.cast(m,battle);
                    h.assertTrue(CairnSpawns.full(m,battle.action()) && CairnSpawns.pressure(level,pos)==3,"bound cap");
                    for (int i=0;i<3;i++) CairnSpawns.cast(m,peace);
                    h.assertTrue(CairnSpawns.pressure(level,pos)==0 && StarAura.display(level,pos).main()==StarMotion.GOLD,
                            "opposing rites remove the field without removing the star");
                    CairnSpawns.cast(m,peace);
                    CairnSpawns.remove(m);
                    CairnSpawns.refresh(m);
                    h.assertTrue(CairnSpawns.pressure(level,pos)==-1 && StarAura.display(level,pos).main()==StarMotion.PEACE,
                            "the sustained peace beam survives reindexing");
                    h.assertTrue(StarAura.display(m,battle.action()).main()==StarMotion.BATTLE
                            && StarAura.display(level,pos).main()==StarMotion.PEACE,"preview never changes a binding");
                    checkConfluence(h,at,m,rules);
                    var might=HeartbloodMessages.Action.STAR_MIGHT;
                    var renewal=HeartbloodMessages.Action.STAR_RENEWAL;
                    var focus=new ItemStack(Items.BLAZE_POWDER);
                    HeartbloodCircle.basin(keeper,pos,focus);
                    StarAura.pulse(level,m,5);
                    h.assertTrue(focus.getCount()==1 && StarAura.primary(m)==HeartbloodMessages.Action.NONE
                            && !keeper.hasEffect(MobEffects.DIG_SPEED) && !keeper.hasEffect(MobEffects.REGENERATION),
                            "a star or a single focus cannot grant an aura");
                    h.assertTrue(StarAura.bind(m,might) && !StarAura.bind(m,might),"reject duplicate binding");
                    StarAura.pulse(level,m,5);
                    h.assertTrue(keeper.hasEffect(MobEffects.DAMAGE_BOOST)
                            && keeper.getEffect(MobEffects.DAMAGE_BOOST).getAmplifier()==1
                            && !keeper.hasEffect(MobEffects.REGENERATION),"primary alone at full power");
                    h.assertTrue(StarAura.bind(m,renewal),"renewal binds independently");
                    StarAura.pulse(level,m,5);
                    h.assertTrue(new StarAura.Display(StarMotion.MIGHT,true,StarMotion.PEACE).equals(StarAura.display(level,pos)),
                            "both companion beams keep the primary visible");
                    h.assertTrue(keeper.hasEffect(MobEffects.REGENERATION) && CairnWatch.shots(m)==15,"independent rites");
                    var ally=h.spawn(EntityType.WOLF,at.south(3));
                    try {
                        ally.tame(keeper);
                        StarAura.pulse(level,m,5);
                        h.assertTrue(ally.hasEffect(MobEffects.DAMAGE_BOOST) && ally.hasEffect(MobEffects.REGENERATION)
                                && !attacker.hasEffect(MobEffects.DAMAGE_BOOST),"both auras reach allies only");
                        ally.removeEffect(MobEffects.DAMAGE_BOOST);
                        ally.setPos(pos.getX()+61,pos.getY(),pos.getZ());
                        StarAura.pulse(level,m,5);
                        h.assertTrue(!ally.hasEffect(MobEffects.DAMAGE_BOOST),"ally outside the radius");
                    } finally { ally.discard(); }
                    keeper.removeEffect(MobEffects.DAMAGE_BOOST);
                    keeper.removeEffect(MobEffects.REGENERATION);
                    h.setBlock(at.below(2),Blocks.AIR);
                    CairnWatch.pulse(m,rules,false);
                    CairnSpawns.refresh(m);
                    StarAura.pulse(level,m,rules.tier(level,pos));
                    h.assertTrue(new StarAura.Display(StarMotion.GOLD,false).equals(StarAura.display(level,pos)),
                            "a broken foundation pauses every light");
                    h.assertTrue(CairnSpawns.bound(m)==-1 && CairnSpawns.pressure(level,pos)==0,"pause without loss");
                    h.assertTrue(!keeper.hasEffect(MobEffects.DIG_SPEED) && !keeper.hasEffect(MobEffects.DAMAGE_BOOST)
                            && !keeper.hasEffect(MobEffects.REGENERATION),"a gap pauses the bound rites");
                    h.setBlock(at.below(2),rules.layers().getFirst().field());
                    CairnWatch.pulse(m,rules,false);
                    CairnSpawns.refresh(m);
                    StarAura.pulse(level,m,rules.tier(level,pos));
                    h.assertTrue(keeper.hasEffect(MobEffects.DAMAGE_BOOST) && keeper.hasEffect(MobEffects.REGENERATION),
                            "repair restores both rites");
                    h.assertTrue(CairnSpawns.pressure(level,pos)==-1,"repair restores the spawn field");
                    h.setBlock(at.below(),Blocks.AIR);
                    StarAura.release(m);
                    var dropped=level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity.class,
                            new net.minecraft.world.phys.AABB(pos).inflate(3), e->e.getItem().is(Items.NETHER_STAR));
                    h.assertTrue(!StarAura.active(level,pos) && dropped.size()==1 && dropped.getFirst().getItem().getCount()==1,
                            "unforming releases the star once");
                    h.assertTrue(CairnSpawns.pressure(level,pos)==0,"no lingering field after teardown");
                    dropped.getFirst().discard();
                } finally {
                    MockPlayers.leave(keeper);
                }
            } finally {
                prisoner.discard();
                cart.discard();
                attacker.discard();
                h.setBlock(at.below(),Blocks.AIR);
                for(int r=1;r<=5;r++) for(int x=-r;x<=r;x++) for(int z=-r;z<=r;z++)
                    h.setBlock(at.offset(x,-r,z),Blocks.AIR);
                for(int x=-1;x<=1;x++) for(int z=-1;z<=1;z++) h.setBlock(at.offset(x,0,z),Blocks.AIR);
                h.setBlock(at.below().west(2),Blocks.AIR);
                h.setBlock(at.below().east(3),Blocks.AIR);
                h.setBlock(at.below(2).east(3),Blocks.AIR);
                h.setBlock(at.north(3).above(),Blocks.AIR);
                h.setBlock(at.north(3),Blocks.AIR);
            }
            h.succeed();
        });
    }

    private static void checkInlet(GameTestHelper h, com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity m) {
        var level=h.getLevel();
        var fluid=net.neoforged.neoforge.capabilities.Capabilities.FluidHandler.BLOCK;
        var simulate=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.SIMULATE;
        var execute=net.neoforged.neoforge.fluids.capability.IFluidHandler.FluidAction.EXECUTE;
        h.assertTrue(level.getCapability(fluid,m.controllerPos(),null)==null,"no pipe on the controller");
        var water=new net.neoforged.neoforge.fluids.FluidStack(net.minecraft.world.level.material.Fluids.WATER,500);
        for (int i=0;i<4;i++) {
            var face=level.getCapability(fluid,HeartbloodCircle.cupPos(m,i),net.minecraft.core.Direction.UP);
            h.assertTrue(face!=null && face.fill(water,execute)==0 && face.drain(500,execute).isEmpty(),"blood inlet only");
        }
        var blood=com.cybersicilian.exile_core.compat.resonance.LiquidResonance.stack(1000);
        if (blood.isEmpty()) return;
        var a=level.getCapability(fluid,HeartbloodCircle.cupPos(m,0),net.minecraft.core.Direction.NORTH);
        var b=level.getCapability(fluid,HeartbloodCircle.cupPos(m,3),net.minecraft.core.Direction.SOUTH);
        MachineSettings.set(m, MachineSettings.TRANSFER, MachineSettings.powered(m) ? 2 : 1);
        h.assertTrue(a.fill(blood,simulate)==0 && b.fill(blood,execute)==0 && ChaliceInlet.amount(m)==0,
                "a stopped inlet refuses simulated and committed transfers at both faces");
        MachineSettings.set(m, MachineSettings.TRANSFER, 0);
        var prior = MachineActivity.state(m.data()).copy();
        h.assertTrue(a.fill(blood,simulate)==1000 && ChaliceInlet.amount(m)==0,"simulation is inert");
        h.assertTrue(prior.equals(MachineActivity.state(m.data())), "simulation has no visible arrival");
        h.assertTrue(a.fill(blood.copyWithAmount(249),execute)==249 && HeartbloodCircle.cups(m)==0,"keep partial blood");
        var partial = MachineActivity.state(m.data());
        h.assertTrue(partial.getInt("partial") == 249 && partial.getInt("partial_slot") == 0,
                "partial stock uses the actual first empty corner");
        h.assertTrue(b.fill(blood.copyWithAmount(1),execute)==1 && HeartbloodCircle.cups(m)==1,"both faces feed the same cups");
        h.assertTrue(MachineActivity.state(m.data()).getInt("partial_slot") == -1
                && MachineActivity.state(m.data()).getInt("mask") == 1, "the last mB closes just one cup");
        h.assertTrue(a.fill(blood,execute)==750 && b.fill(blood,execute)==0 && HeartbloodCircle.cups(m)==15,"no overflow");
        for (int i=0;i<4;i++) HeartbloodCircle.fill(m,i,false);
    }

    private static void checkConfluence(GameTestHelper h, BlockPos at,
            com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity m, HeartbloodLayout rules) {
        var level=h.getLevel();
        var target=net.minecraft.core.registries.BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse("neovitae:ara_vitae"));
        if (target.isEmpty()) return;
        var basin=h.absolutePos(at);
        h.setBlock(at.south(6),target.get());
        for(int i=2;i<=5;i++) h.setBlock(at.south(i),Blocks.RED_STAINED_GLASS);
        h.assertTrue(CairnConfluence.scan(level,basin,false)==1,"intact altar arm");
        h.setBlock(at.south(3),Blocks.AIR);
        h.assertTrue(CairnConfluence.scan(level,basin,false)==0,"a gap disconnects the arm");
        h.setBlock(at.south(3),Blocks.RED_STAINED_GLASS);
        if (!com.cybersicilian.exile_core.compat.resonance.LiquidResonance.stack(250).isEmpty()) {
            var socket=at.south(5).below(3);
            h.setBlock(socket.below(),Blocks.PURPUR_PILLAR);
            h.setBlock(socket,com.cybersicilian.exile_core.power.ResonanceCoil.BLOCK.get());
            var coil=(com.cybersicilian.exile_core.power.ResonanceCoilBlockEntity)h.getBlockEntity(socket);
            for(int i=0;i<4;i++) HeartbloodCircle.fill(m,i,true);
            CairnConfluence.tick(m,rules,true);
            h.assertTrue(coil.resonance()==0,"unkeyed coil cannot take blood");
            h.setBlock(socket.above(),Blocks.END_ROD);
            CairnConfluence.tick(m,rules,false);
            h.assertTrue(coil.resonance()==0,"channels reserve all four cups");
            MachineSettings.set(m, MachineSettings.TRANSFER, MachineSettings.powered(m) ? 2 : 1);
            CairnConfluence.tick(m,rules,true);
            h.assertTrue(coil.resonance()==0 && HeartbloodCircle.cups(m)==15,
                    "a stopped automatic transfer keeps the spare cup and leaves the coil empty");
            MachineSettings.set(m, MachineSettings.TRANSFER, 0);
            CairnConfluence.tick(m,rules,true);
            h.assertTrue(coil.resonance()==250 && HeartbloodCircle.cups(m)==7,"one spare cup fuels the coil");
            coil.tick(level,h.absolutePos(socket));
            h.assertTrue(coil.energy()>0 && coil.resonance()<250,"real coil generates FE");
            for(int i=-1;i<=1;i++) h.setBlock(socket.above(i),Blocks.AIR);
        }
        for(int i=2;i<=6;i++) h.setBlock(at.south(i),Blocks.AIR);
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
