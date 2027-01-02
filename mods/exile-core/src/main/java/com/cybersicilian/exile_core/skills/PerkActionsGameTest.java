package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.api.MockPlayers;
import java.util.List;
import com.cybersicilian.exile_core.pickpocket.LiftedMark;
import com.cybersicilian.exile_core.shop.Haggling;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** Exercise the same menu and server-side revalidation used by Alt + Use. */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class PerkActionsGameTest {
    private PerkActionsGameTest() {}

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void railsAndRumours(GameTestHelper h) {
        checkRoutes();
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void combatThresholds(GameTestHelper h) {
        checkGuard();
        checkTrade();
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void forestry(GameTestHelper h) {
        checkForestry();
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void training(GameTestHelper h) {
        checkTraining();
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void secondGlance(GameTestHelper h) {
        checkGlance();
        h.succeed();
    }

    static void checkGlance() {
        for (int gap=-1;gap<=601;gap++) {
            if (SecondGlance.repeat(gap,true) != (gap>=0 && gap<=600)) throw new AssertionError(gap);
            if (SecondGlance.repeat(gap,false) != (gap>=20 && gap<=600)) throw new AssertionError(gap);
        }
    }

    static void checkTraining() {
        for (int age = -2; age <= 20; age++) {
            if (MountCare.secondTap(100,100-age) != (age >= 1 && age <= 7)) throw new AssertionError(age);
            int expected = age < 3 ? 0 : age < 6 ? 1 : age < 9 ? 2 : 3;
            if (PetLessons.learned(age) != expected) throw new AssertionError(age);
        }
        if (MountCare.secondTap(0,-1)) throw new AssertionError("First press");
    }

    static void checkForestry() {
        for (int mask = 0; mask < 512; mask++) {
            int n = 0, low = 5, high = -5;
            for (int j = -4; j <= 4; j++) if ((mask & (1 << (j+4))) != 0) {
                n++;
                low = Math.min(low,j);
                high = Math.max(high,j);
            }
            if (GroveCare.line(mask) != (n >= 3 && low < 0 && high > 0)) throw new AssertionError(mask);
        }
        for (var d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            for (String shape : List.of("beam", "bridge", "wall")) {
                var points = new java.util.HashSet<BlockPos>();
                int n = shape.equals("beam") ? 4 : 12;
                for (int i=0; i<n; i++) points.add(GroveCare.segment(BlockPos.ZERO,d,shape,i));
                if (points.size() != n || !points.contains(BlockPos.ZERO)) throw new AssertionError(shape);
                var end = switch (shape) {
                    case "bridge" -> BlockPos.ZERO.relative(d,5).relative(d.getClockWise());
                    case "wall" -> BlockPos.ZERO.relative(d,3).above(2);
                    default -> BlockPos.ZERO.relative(d,3);
                };
                if (!points.contains(end)) throw new AssertionError(end);
            }
        }
    }

    static void checkTrade() {
        for (int percent = 1; percent <= 100; percent++) {
            for (boolean second : new boolean[]{false, true}) {
                int term = Haggling.settled(percent, second);
                if (Haggling.negotiable(term) != second || Haggling.discount(term) != percent)
                    throw new AssertionError("Negotiation state " + term);
            }
        }
        if (!Haggling.negotiable(Haggling.OPEN) || Haggling.negotiable(Haggling.SHUT))
            throw new AssertionError("Initial terms");
        for (int price = 1; price <= 130; price++) {
            long subsidy = TradePerks.cover(price, 100, TradePerks.inKind(100));
            if (subsidy != (price > 100 && price <= 115 ? price - 100 : 0))
                throw new AssertionError("Barter " + price);
        }
    }

    static void checkGuard() {
        int pulses = 0;
        for (int remaining = 80; remaining >= -1; remaining--) {
            if (WarriorPerks.bleedPulse(remaining)) pulses++;
        }
        if (pulses != 4) throw new AssertionError("Bleed needs four pulses, including the final second");
        for (int x = -8; x <= 8; x++) for (int z = -8; z <= 8; z++) {
            var velocity = new net.minecraft.world.phys.Vec3(x, 0, z);
            var actual = SentinelPerks.ricochet(velocity, new net.minecraft.world.phys.Vec3(0, 0, 1));
            if (x * x > 3 * z * z) {
                if (Math.abs(actual.x - .8 * x) > 1e-6 || Math.abs(actual.z + .8 * z) > 1e-6)
                    throw new AssertionError("Glancing angle " + velocity);
            } else if (actual != velocity) throw new AssertionError("Square hit " + velocity);
        }
        if (!WarriorMoves.drop(3, null, 40) || WarriorMoves.drop(2.99f, null, 40)
                || WarriorMoves.drop(1, 40d, 40) || !WarriorMoves.drop(1, 40.5, 40))
            throw new AssertionError("Drop Strike needs a ledge, wall or full fall");
        if (BruntPerks.crossed(6, 5, 5) || !BruntPerks.crossed(5, 4, 5)
                || BruntPerks.crossed(3, 2, 5) || BruntPerks.crossed(6, 0, 5))
            throw new AssertionError("Still Standing needs a living downward crossing");
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void nightTenBoonReplacements(GameTestHelper h) {
        var p = com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest.player(
                h, "carver", new BlockPos(3, 1, 1), "marked_coin", "coin_flip", "pocket_sense");
        MockPlayers.check(h, List.of(p), () -> {
            var tool = new ItemStack(Items.IRON_PICKAXE);
            tool.setDamageValue(80);
            p.setItemInHand(InteractionHand.MAIN_HAND, tool);
            var patch = PerkAction.actions.get("feat.marked_coin");
            var c = new PerkAction(p);
            if (!patch.matches().test(c) || patch.run().test(c) || tool.getDamageValue() != 80)
                return "A failed repair spent durability or the cooldown";
            com.cybersicilian.exile_core.purse.Purse.add(p, 2);
            if (!patch.matches().test(c) || !patch.run().test(c) || tool.getDamageValue() != 80 - tool.getMaxDamage() / 8
                    || com.cybersicilian.exile_core.purse.Purse.balance(p) != 1 || patch.matches().test(c))
                return "Repair amount, one-bead payment or cooldown";
            var escape = PerkAction.actions.get("feat.coin_flip");
            p.setHealth(p.getMaxHealth());
            if (escape.matches().test(c)) return "Breakaway offered at full health";
            p.setHealth(p.getMaxHealth() / 2);
            if (!escape.matches().test(c) || !escape.run().test(c) || escape.matches().test(c)
                    || !p.hasEffect(net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED)) return "Breakaway threshold";
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.DIRT, 62));
            p.getInventory().setItem(9, new ItemStack(Items.STONE, 5));
            p.getInventory().setItem(10, new ItemStack(Items.DIRT, 6));
            var top = PerkAction.actions.get("feat.pocket_sense");
            var stack = new PerkAction(p);
            if (!top.matches().test(stack) || !top.run().test(stack) || stack.h.getCount() != 64
                    || p.getInventory().getItem(9).getCount() != 5 || p.getInventory().getItem(10).getCount() != 4
                    || top.matches().test(stack)) return "Top-up changed the wrong stack or lost items";
            return null;
        });
    }

    static void checkRoutes() {
        int load = 0;
        for (int tick = 0; tick < 199; tick++) {
            if (FeatAnimals.nextHoofLoad(load, false) != load) throw new AssertionError("Standing mount");
            load = FeatAnimals.nextHoofLoad(load, true);
        }
        if (load != 199 || FeatAnimals.nextHoofLoad(load, true) != 200) throw new AssertionError("Hoof warning");
        for (int sign : new int[]{1, -1}) {
            var trail = new com.cybersicilian.exile.rules.ClosedTrail(16, .4, .9, 2.5, 3);
            for (int[] point : new int[][]{{0,0},{2,0},{4,0},{4,2},{2,2},{0,2}})
                if (trail.visit(sign * point[0], point[1]) != null) throw new AssertionError("Open trail");
            var loop = trail.visit(.1, .1);
            if (loop == null || !loop.contains(sign * 2, 1) || loop.contains(sign * 5, 1)
                    || loop.contains(sign * 2, 3) || trail.visit(.1,.1) != null)
                throw new AssertionError("Skating perimeter");
            trail.visit(2, 0);
            trail.visit(2, 2);
            trail.visit(7, 2);
            if (trail.visit(0, 0) != null) throw new AssertionError("Teleport");
        }
        for (var shape : net.minecraft.world.level.block.state.properties.RailShape.values()) {
            int ends = 0, raised = 0;
            for (var side : net.minecraft.core.Direction.values()) {
                int height = RailEar.height(shape, side);
                if (height >= 0) ends++;
                if (height == 1) raised++;
            }
            if (ends != 2 || raised != (shape.isAscending() ? 1 : 0))
                throw new AssertionError("Broken rail shape " + shape);
        }
        if (!FeatTown.mentions("Did you see Mae's new horse?", "MAE")
                || !FeatTown.mentions("A.B. called again", "A.B.")
                || FeatTown.mentions("Maerie rode home", "Mae")
                || FeatTown.mentions("AxBy called again", "A.B.")
                || FeatTown.mentions("Mae_3", "Mae")) throw new AssertionError("Wrong subject");
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void growingCrystalStats(GameTestHelper h) {
        checkGrowth();
        h.succeed();
    }

    static void checkGrowth() {
        var core = new net.minecraft.nbt.CompoundTag();
        core.putString("school", "ice");
        var first = CrystalGrowth.stats(core);
        if (first.capacity() != 1 || first.draw() != 1 || first.schools().size() != 1) throw new AssertionError();
        core.putBoolean(ArcanaCraftPerks.FUSION_2_KEY, true);
        core.putString(ArcanaCraftPerks.BICHROME_KEY, "fire");
        var twin = CrystalGrowth.stats(core.copy());
        if (twin.capacity() != 2 || twin.draw() != 2 || twin.schools().size() != 2) throw new AssertionError();
        core.putBoolean("fracture", true);
        var cracked = CrystalGrowth.stats(core);
        if (cracked.capacity() != 2 || cracked.draw() != 1 || !twin.schools().equals(cracked.schools()))
            throw new AssertionError();
    }

    private static ServerPlayer player(GameTestHelper h,String name,int x,String... perks) {
        ServerPlayer p=MockPlayers.trained(MockPlayers.join(h,name),h.absolutePos(new BlockPos(x,1,1)),
                Skill.byId("agility").orElseThrow(),99,perks);
        p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.WHITE_DYE,2));
        return p;
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void dreamHistorySurvivesNegativeRegionBoundaries(GameTestHelper h) {
        checkHistory();
        h.succeed();
    }

    static void checkHistory() {
        var face = TableCover.cover(BlockPos.ZERO, true);
        if (face.clip(new net.minecraft.world.phys.Vec3(.5, 1.5, -1), new net.minecraft.world.phys.Vec3(.5, 1.5, 2)).isEmpty()
                || face.clip(new net.minecraft.world.phys.Vec3(-1, 1.5, .8), new net.minecraft.world.phys.Vec3(2, 1.5, .8)).isPresent())
            throw new AssertionError("Only arrows crossing the raised table should stop");
        var map = new net.minecraft.nbt.CompoundTag();
        int[] edges = {-65, -64, -33, -32, -31, -2, -1, 0, 1, 2, 31, 32, 33, 63, 64};
        for (int x : edges) for (int z : edges)
            if (FeatRest.visited(map, x, z, false) || FeatRest.visited(map, x, z, true))
                throw new AssertionError("Overlapping points at " + x + ", " + z);
        var saved = map.copy();
        for (int x : edges) for (int z : edges)
            if (!FeatRest.visited(saved, x, z, false)) throw new AssertionError("Lost visit");
        if (FeatRest.visited(saved, -66, -65, false) || !saved.equals(map))
            throw new AssertionError("Probing a dream changed the atlas");
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void aRecipeRequiresTheActualHands(GameTestHelper h) {
        String sift = "digging.sift";
        var plain = MockPlayers.join(h, "sift_new");
        var changed = MockPlayers.join(h, "sift_swap");
        var marked = MockPlayers.join(h, "sift_mark");
        var workers = List.of(plain, changed, marked);
        MockPlayers.check(h, workers, () -> {
            int x = 1;
            for (var p : workers) {
                p.getInventory().clearContent();
                p.moveTo(h.absolutePos(new BlockPos(x, 1, 1)).getCenter());
                x += 2;
                p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.GRAVEL, 2));
                p.setItemInHand(InteractionHand.OFF_HAND, new ItemStack(Items.IRON_BARS));
                if (p == marked) p.getMainHandItem().set(LiftedMark.TYPE.get(), new LiftedMark(plain.getUUID(), "Owner"));
                PerkAction.use(p, "");
                var offer = PerkAction.offers.get(p);
                if ((offer != null && offer.ids().contains(sift)) != (p != marked)) return "Wrong gravel offer";
            }
            changed.setItemInHand(InteractionHand.OFF_HAND, ItemStack.EMPTY);
            for (var p : workers) {
                PerkAction.use(p, sift);
                PerkAction.state(p).remove("action");
                PerkAction.use(p, sift);
                int made = p == plain ? 1 : 0;
                if (p.getInventory().countItem(Items.FLINT) != made || p.getMainHandItem().getCount() != 2 - made)
                    return "A changed, marked or replayed order spent an ingredient or made flint";
            }
            return null;
        });
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void chalkIsSpentOnce(GameTestHelper h) {
        String chalk="agility.chalk_up";
        var plain=player(h,"no_chalk",1);
        var trained=player(h,"has_chalk",3,chalk);
        var changed=player(h,"swap_chalk",5,chalk);
        MockPlayers.check(h,List.of(plain,trained,changed),()->{
            for(var p:List.of(plain,trained,changed)) PerkAction.use(p,"");
            if(PerkAction.offers.containsKey(plain) && PerkAction.offers.get(plain).ids().contains(chalk))
                return "Untrained player offered the action";
            changed.getMainHandItem().shrink(1);
            for(var p:List.of(plain,trained,changed)) PerkAction.use(p,chalk);
            if(PerkAction.active(plain,"grip") || plain.getMainHandItem().getCount()!=2) return "Unauthorised use";
            if(PerkAction.active(changed,"grip") || changed.getMainHandItem().getCount()!=1) return "Stale hand accepted";
            if(!PerkAction.active(trained,"grip") || trained.getMainHandItem().getCount()!=1) return "Chalk cost or effect";
            PerkAction.state(trained).remove("action");
            PerkAction.use(trained,chalk);
            return trained.getMainHandItem().getCount()!=1?"Replayed selection":null;
        });
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void featsUseCharacterOwnershipAndSpendOnce(GameTestHelper h) {
        var plain=player(h,"plain_puppet",1);
        var trained=com.cybersicilian.exile_core.character.CreatureFeatVerbsGameTest.player(
                h,"carver",new BlockPos(3,1,1),"lantern_jaw","lucky_penny","third_time_lucky");
        MockPlayers.check(h,List.of(plain,trained),()->{
            String id="feat.lantern_jaw";
            for(var p:List.of(plain,trained)) {
                p.setItemInHand(InteractionHand.MAIN_HAND,new ItemStack(Items.LANTERN,2));
                PerkAction.use(p,"");
                var offer=PerkAction.offers.get(p);
                if((offer!=null&&offer.ids().contains(id))!=(p==trained))return "Wrong owner offered a feat";
                PerkAction.use(p,id);
                if(p.getMainHandItem().getCount()!=(p==plain?2:1))return "Lantern cost";
                if(FeatLuck.penny(p)!=(p==plain?0:1)||FeatLuck.penny(p)!=0)return "One bonus garnet bead per day";
                FeatLuck.tried(p,"pick",false);
                FeatLuck.tried(p,"pick",false);
                if(FeatLuck.third(p,"pick")!=(p==trained)||FeatLuck.third(p,"dice"))return "Wrong streak";
                FeatLuck.tried(p,"pick",true);
                if(FeatLuck.third(p,"pick"))return "Streak did not reset";
                FeatLuck.tried(p,"dice",false);
                FeatLuck.tried(p,"dice",false);
                if(p==trained && FeatLuck.roll(p,"dice",6)!=6)return "Third roll was not a win";
                if(FeatLuck.third(p,"dice")!=(p==trained))return "Rolling settled an unpaid wager";
                FeatLuck.tried(p,"dice",true);
                if(FeatLuck.third(p,"dice"))return "Win did not settle dice streak";
            }
            PerkAction.state(trained).remove("action");
            PerkAction.use(trained,id);
            if(!PerkAction.state(trained).contains("jaw"))return "Replayed selection";
            PerkAction.state(trained).remove("picker");
            PerkAction.state(trained).remove("action");
            PerkAction.use(trained,"");
            PerkAction.use(trained,id);
            return trained.getInventory().countItem(Items.LANTERN)==2&&!PerkAction.state(trained).contains("jaw")?null:"Lost or duplicated lantern";
        });
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void sentryAndRangingControls(GameTestHelper h) {
        h.assertTrue(Ensemble.onBeat(10) && Ensemble.onBeat(22) && !Ensemble.onBeat(15),"Wrong beat window");
        h.assertTrue(Ensemble.drain(6,true)==4 && Ensemble.drain(6,false)==5 && Ensemble.drain(1,true)==0,"Wrong Inspiration cost");
        for(boolean held:new boolean[]{true,false})for(boolean wired:new boolean[]{true,false}){
            h.assertTrue(SentryOrders.accepts(held,wired,true)==(wired && !held),"Wrong tripwire gate");
            h.assertTrue(SentryOrders.accepts(held,wired,false)==(!wired && !held),"Wrong redstone gate");
        }
        h.assertTrue(Artillery.rangeLift(40,40)==0 && Artillery.rangeLift(40,20)>0
                && Artillery.rangeLift(40,60)<0,"Wrong elevation correction");
        h.succeed();
    }

    @GameTest(template="empty",templateNamespace="exile_core",batch="perk_verbs")
    public static void everyActionHasAGuide(GameTestHelper h) {
        if (!PerkAction.displayName("feat.coin_flip").equals("Breakaway")
                || !PerkAction.displayName("feat.marked_coin").equals("Garnet Patch")
                || !PerkAction.displayName("feat.wet_blanket").equals("Fire Blanket")) {
            h.fail("The action picker exposed a legacy grant name");
            return;
        }
        if(PerkAction.actions.isEmpty()) { h.fail("Empty action registry"); return; }
        for(var entry:PerkAction.actions.entrySet()) {
            if(entry.getKey().startsWith("feat.")) {
                String id=entry.getKey().substring(5);
                if(!SkillTable.feats().containsKey(id) || !SkillTable.feats().get(id).text().contains(entry.getValue().how())) {
                    h.fail("Missing feat control for "+id);
                    return;
                }
                continue;
            }
            var guide=PerkGuide.of(entry.getKey());
            if(!guide.live() || !guide.how().equals("Alt + Use · "+entry.getValue().how())
                    || !guide.needs().equals(entry.getValue().needs())) {
                h.fail("Guide differs from offered action for "+entry.getKey());
                return;
            }
        }
        h.succeed();
    }
}
