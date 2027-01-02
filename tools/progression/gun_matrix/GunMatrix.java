package com.cybersicilian.exile_core.skills;
import static com.cybersicilian.exile_core.skills.GunsmithingPerks.*;
import static com.cybersicilian.exile_core.skills.PerkAction.*;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.api.MockPlayers;
import com.cybersicilian.exile_core.compat.guns.*;
import com.cybersicilian.exile_core.data.ExileXp;
import com.nukateam.ntgl.common.util.util.*;
import io.redspace.irons_artifice.item.*;
import io.redspace.irons_artifice.registry.*;
import java.util.*;
import net.minecraft.core.*;
import net.minecraft.core.registries.*;
import net.minecraft.gametest.framework.*;
import net.minecraft.resources.*;
import net.minecraft.server.level.*;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.damagesource.*;
import net.minecraft.world.effect.*;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.projectile.*;
import net.minecraft.world.item.*;
import net.minecraft.world.item.alchemy.*;
import net.minecraft.world.level.block.*;
import net.minecraft.world.phys.*;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.gametest.*;

/**
 * Server integration tests for pinned gun mods. Run through run.py, outside the shipping mod.
 * Each case gets fresh hands, inventory and targets. Tick counters are advanced for long stances.
 * Actual rounds enter the level. Directed hits use controlled locations to avoid random spread.
 */
@GameTestHolder("exile_guntest")
@PrefixGameTestTemplate(false)
public class GunMatrix extends GunFixture {
    @GameTest(template = "empty", timeoutTicks = 1200)
    public static void matrix(GameTestHelper h) {
        new GunMatrix().start(h);
    }
    void start(GameTestHelper h) {
        l = h.getLevel();
        at = h.absolutePos(new BlockPos(1, 3, 1));
        p = MockPlayers.join(h, "GunnerQA");
        MockPlayers.trained(p, at, Skill.GUNNERY, 99, PERKS);
        MockPlayers.trained(p, at, Skill.GUNSMITHING, 99);
        listen();
        h.runAfterDelay(2, () -> {
            for (Item i : BuiltInRegistries.ITEM)
                if (new ItemStack(i).is(com.cybersicilian.exile_core.event.CombatEvents.GUNS)) {
                    if (!Firearms.supported(new ItemStack(i)))
                        throw new IllegalStateException("Not a firearm " + i);
                    item = i;
                    id = BuiltInRegistries.ITEM.getKey(i).toString();
                    iron = i instanceof GunItem;

                    run();
                }
            id = "hand_cannon";
            test("hand_cannon", () -> {
                g = makeHandCannon();
                hold(g);
                p.setDeltaMovement(Vec3.ZERO);
                GunsmithShots.fireCannon(p, g);
                return g.isEmpty() && Math.abs(p.getDeltaMovement().z + .3) < .001;
            });
            // NTGL fires the remaining cylinder on the next server tick. Leave it in hand until then.
            id = "cgs:revolver";
            item = BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
            iron = false;
            p.getInventory().clearContent();
            g = new ItemStack(item);
            hold(g);
            load(3);
            p.setShiftKeyDown(true);
            launch();
            h.runAfterDelay(3, () -> {
                boolean emptied = count() == 0;
                System.out.println("CASE " + id + " fan_the_hammer " + (emptied ? "PASS" : "FAIL"));
                if (emptied)
                    pass++;
                else
                    fail++;
                MockPlayers.leave(p);
                System.out.println("RESULT " + pass + " passed " + fail + " failed");
                if (fail > 0 || pass == 0)
                    h.fail("matrix " + fail);
                else
                    h.succeed();
            });
        });
    }
    void run() {
        test("training", () -> {
            var progress = ExileXp.of(p).progress();
            long xp = progress.xp(Skill.GUNNERY);
            try {
                progress.restoreXp(Skill.GUNNERY, 0);
                var e = launch();
                hold(new ItemStack(Items.BOW));
                var m = mob(6);
                m.setHealth(12);
                hit(m, e, 1);
                return progress.xp(Skill.GUNNERY) > 0;
            } finally {
                progress.restoreXp(Skill.GUNNERY, xp);
            }
        });
        test("sight_the_bore", () -> act("sight_the_bore") && Firearms.loaded(p, g));
        test("tap_and_rack", () -> {
            FieldShots.jam(g);
            return act("tap_and_rack") && !marked(g, "jam") && count() == (id.endsWith("blazegun") ? 200 : 1);
        });
        test("lap_the_bore", () -> {
            build(ForgeQuality.PLAIN);
            g.setDamageValue(8);
            FieldShots.jam(g);
            block(Blocks.SMITHING_TABLE);
            off(new ItemStack(Items.SAND));
            var fat = new ItemStack(Items.BEEF);
            mark(fat, "fat", "1");
            p.addItem(fat);
            return act("lap_the_bore") && g.getDamageValue() == 3 && !marked(g, "jam")
                && p.getOffhandItem().isEmpty();
        });
        test("dry_fire", () -> {
            build(ForgeQuality.ROUGH);
            load(0);
            return act("dry_fire") && GunsmithingPerks.checked(g) && launch() != null
                && !GunsmithingPerks.checked(g);
        });
        test("half_cock", () -> {
            p.fallDistance = 2;
            return act("half_cock") && FieldShots.safety(p, g) && act("half_cock") && !FieldShots.safety(p, g);
        });
        test("clockwork_feed", () -> {
            stack(Items.CLOCK);
            if (tag(g).getInt(WIND) != 3)
                return false;
            p.addItem(new ItemStack(id.endsWith("blazegun") ? Items.COAL : ammo(), 3));
            for (int i = 2; i >= 0; i--) {
                load(1);
                if (iron) {
                    p.getCooldowns().removeCooldown(item);
                    FireDelayState.clear(p);
                    fire();
                } else {
                    load(0);
                    NeoForge.EVENT_BUS.post(
                        new com.nukateam.ntgl.common.event.GunFireEvent.Post(p, g, InteractionHand.MAIN_HAND));
                }
                if (count()
                        != (id.endsWith("blazegun")
                                ? WeaponStateHelper.getCurrentAmmo(data()).getValue(new ItemStack(Items.COAL))
                                : 1)
                    || tag(g).getInt(WIND) != i)
                    return false;
            }
            return true;
        });
        test("loads", () -> {
            double base = launch().getDeltaMovement().length();
            for (double factor : new double[] {.7, 1.3, 1}) {
                stack(Items.GUNPOWDER);
                if (Math.abs(launch().getDeltaMovement().length() - base * factor) > .001)
                    return false;
            }
            return saves(Items.GUNPOWDER, LOAD_KEY);
        });
        test("suppressor", () -> saves(Items.WHITE_WOOL, iron ? "exile_baffle" : null));
        test("field_strip", () -> {
            var s =
                new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("exile_tinkers:silver_round")));
            if (s.isEmpty())
                return false;
            stack(s.getItem());
            return !com.cybersicilian.exile_tinkers.gunsmith.GunPerks.on(g).isEmpty();
        });
        if (!id.endsWith("blazegun"))
            test("pull_the_ball", () -> {
                mark(g, "grains", "1");
                return act("pull_the_ball") && count() == 0 && !marked(g, "grains");
            });
        if (!id.endsWith("blazegun"))
            test("paper_cartridges", () -> {
                load(0);
                p.addItem(new ItemStack(Items.PAPER));
                off(new ItemStack(iron
                        ? IronsArtificeItems.BULLET.get()
                        : BuiltInRegistries.ITEM.get(WeaponStateHelper.getCurrentAmmo(data()).getId())));
                return act("paper_cartridges") && count() == 1;
            });
        test("wadding", () -> {
            off(new ItemStack(Items.WHITE_WOOL));
            p.setXRot(20);
            return act("wadding") && FieldShots.primed(g) && launch().getDeltaMovement().y < -.1
                && !FieldShots.primed(g);
        });
        test("metal_rounds", () -> {
            off(new ItemStack(Items.IRON_INGOT));
            if (!act("metal_rounds"))
                return false;
            var m = mob(6);
            return hit(m, launch(), 1) && slow(m) >= 0;
        });
        test("coated_rounds", () -> {
            off(PotionContents.createItemStack(Items.POTION, Potions.WEAKNESS));
            if (!act("coated_rounds"))
                return false;
            var m = mob(6);
            return hit(m, launch(), 1) && m.hasEffect(MobEffects.WEAKNESS);
        });
        test("resonant_rounds", () -> {
            block(Blocks.AMETHYST_BLOCK);
            off(new ItemStack(Items.AMETHYST_SHARD));
            if (!act("resonant_rounds"))
                return false;
            var e = launch();
            return e.getPersistentData().contains(RESONANT_KEY) && !tag(g).contains(RESONANT_KEY)
                && hit(mob(6), e, 1) && !e.getPersistentData().contains(RESONANT_KEY);
        });
        test("safety_catch", () -> {
            AlongsidePerks.safetyCatch(p, g);
            var w = EntityType.WOLF.create(l);
            w.tame(p);
            var e = launch();
            return GunsmithShots.protectedAlly(p, w, e) && !hit(w, e, 1);
        });
        test("point_blank", () -> {
            var m = mob(1);
            return hit(m, launch(), 1) && CombatBalance.staggered(m);
        });
        test("crippling_shot", () -> {
            var m = mob(6);
            return hit(m, launch(), .1) && slow(m) == 3;
        });
        test("suppress", () -> {
            var m = mob(6);
            for (int i = 0; i < 3; i++)
                if (!hit(m, launch(), 1))
                    return false;
            return slow(m) == 9;
        });
        test("tracers", () -> {
            state(p).putInt("tracer", 0);
            rods = 0;
            for (int i = 1; i <= 5; i++) {
                launch();
                if (state(p).getInt("tracer") != i % 5 || (i == 5) != (rods > 0))
                    return false;
            }
            return true;
        });
        test("rest", () -> {
            rest();
            return launch().getDeltaMovement().normalize().dot(p.getLookAngle()) > .99999;
        });
        if (!Firearms.sidearm(g)) {
            test("sling", () -> {
                hold(ItemStack.EMPTY);
                p.getInventory().setItem(12, g);
                p.setShiftKeyDown(true);
                if (!act("sling") || p.getMainHandItem() != g)
                    return false;
                p.setShiftKeyDown(false);
                FieldShots.tick(p);
                return p.getInventory().getItem(12) == g;
            });
            test("swivel_mount", () -> {
                block(Blocks.COBBLESTONE_WALL);
                return act("swivel_mount") && GunsmithShots.mounted(p);
            });
            test("sight_in", () -> {
                for (int i = 0; i < 3; i++) GunPractice.strike(p, g, launch(), at.south(15));
                return tag(g).getInt("rangeBlocks") == 15;
            });
        } else {
            test("pistol_whip", () -> {
                load(0);
                var m = mob(1);
                return m.hurt(l.damageSources().playerAttack(p), 2) && m.getDeltaMovement().z > .45;
            });
            test("last_round", () -> {
                load(0);
                var m = mob(3);
                m.setHealth(1);
                return hit(m, launch(), 1) && count() == (id.endsWith("blazegun") ? 200 : 1);
            });
        }
        if (Firearms.canTwin(p, g))
            test("twin_barrel", () -> {
                stack(Items.IRON_INGOT);
                if (!tag(g).getBoolean(TWIN_KEY) || !act("twin_barrel") || tag(g).getBoolean(TWIN_KEY)
                    || !act("twin_barrel"))
                    return false;
                load(2);
                if (iron)
                    fire();
                else
                    shoot();
                return count() == 0;
            });
        if (Firearms.multiple(p, g))
            test("many_lock", () -> {
                stack(Items.FLINT_AND_STEEL);
                var old = WeaponStateHelper.getCurrentAmmo(data()).getId();
                for (var a : WeaponModifierHelper.getAmmoItems(data())) {
                    off(new ItemStack(BuiltInRegistries.ITEM.get(a.getId())));
                    if (act("many_lock"))
                        return count() == 1 && !old.equals(WeaponStateHelper.getCurrentAmmo(data()).getId());
                }
                return false;
            });
        combat();
    }
    void combat() {
        test("windage", () -> {
            var foe = mob(7);
            foe.setDeltaMovement(.15, 0, 0);
            p.setShiftKeyDown(true);
            rods = 0;
            GunPractice.sight(p);
            return rods == 1;
        });
        test("one_shot", () -> {
            rest();
            for (int i = 0; i < 21; i++) tick(StillnessPerks.class, "onTick");
            var e = launch();
            var m = mob(8);
            return e.getTags().contains("exile_aimed_shot") && hit(m, e, m.getEyeHeight()) && m.isDeadOrDying();
        });
        boolean launcher =
            id.endsWith(":launcher") || id.endsWith(":launcher_auto") || id.endsWith(":ballistazooka");
        if (!launcher)
            test("through_and_through", () -> {
                var e = launch();
                for (Block b : List.of(Blocks.OAK_PLANKS, Blocks.GLASS, Blocks.OAK_LEAVES, Blocks.STONE)) {
                    block(b);
                    boolean gone = iron
                        ? NeoForge.EVENT_BUS
                              .post(new net.neoforged.neoforge.event.entity.ProjectileImpactEvent(
                                  (Projectile) e, wall()))
                              .isCanceled()
                        : NeoForge.EVENT_BUS
                              .post(new com.nukateam.ntgl.common.event.GunProjectileHitEvent(
                                  wall(), (com.nukateam.ntgl.common.foundation.entity.ProjectileEntity) e))
                              .isCanceled();
                    if (gone == (b == Blocks.STONE))
                        return false;
                }
                return true;
            });
        if (launcher) {
            test("backblast", () -> {
                var m = mob(-3);
                NeoForge.EVENT_BUS.post(
                    new com.nukateam.ntgl.common.event.GunFireEvent.Post(p, g, InteractionHand.MAIN_HAND));
                return p.getDeltaMovement().z < -.8 && slow(m) == 4;
            });
            test("shell_shock", () -> {
                var m = mob(6);
                m.setTarget(p);
                var e = launch();
                return m.hurt(l.damageSources().explosion(e, p), 2) && m.getTarget() == null
                    && m.hasEffect(MobEffects.CONFUSION);
            });
        }
        if (NtglPerks.heavy(g)) {
            test("hip_brace", () -> {
                var a = launch().getDeltaMovement();
                p.setSprinting(true);
                return a.distanceTo(launch().getDeltaMovement()) < .00001;
            });
            test("dig_in", () -> {
                l.setBlockAndUpdate(at.below(), Blocks.DIRT.defaultBlockState());
                l.setBlockAndUpdate(at.south().below(), Blocks.DIRT.defaultBlockState());
                p.addItem(new ItemStack(Items.DIRT));
                state(p).remove("dug");
                tick(Stance.class, "onTick");
                p.setShiftKeyDown(true);
                tick(Stance.class, "onTick");
                var f = Stance.class.getDeclaredField("EDGES");
                f.setAccessible(true);var obj=((Map<?,?>)f.get(null)).get(p.getUUID());
                var time = obj.getClass().getDeclaredField("crouchedAt");
                time.setAccessible(true);
                time.setLong(obj, l.getGameTime() - 40);
                FieldShots.tick(p);
                return l.getBlockState(at.south()).is(Blocks.DIRT_PATH)
                    && !p.getInventory().contains(new ItemStack(Items.DIRT));
            });
        }
        if (id.endsWith(":gatling"))
            test("spin_up", () -> {
                var m = mob(6);
                var a = EntityType.ARROW.create(l);
                a.setOwner(m);
                a.setPos(p.getEyePosition().add(0, 0, 3));
                a.setDeltaMovement(0, 0, -1);
                l.addFreshEntity(a);
                objects.add(a);
                launch();
                launch();
                if (a.getDeltaMovement().z == 0)
                    return false;
                launch();
                return a.getDeltaMovement().y == -.25;
            });
        if (id.endsWith(":blunderbuss") || id.endsWith(":shotgun"))
            test("choke_bore", () -> {
                block(Blocks.SMITHING_TABLE);
                p.setShiftKeyDown(true);
                for (String k : List.of("tight", "wide")) {
                    NeoForge.EVENT_BUS.post(
                        new net.neoforged.neoforge.event.entity.player.PlayerInteractEvent.RightClickBlock(
                            p, InteractionHand.MAIN_HAND, wall().getBlockPos(), wall()));
                    if (!tag(g).getString(CHOKE_KEY).equals(k))
                        return false;
                }
                return true;
            });
        if (id.endsWith(":flintlock"))
            test("percussion_lock", () -> {
                var f = Entity.class.getDeclaredField("wasTouchingWater");
                f.setAccessible(true);
                f.setBoolean(p, true);
                try {
                    return p.isInWaterOrRain() && !Firearms.wetRisk(p, g);
                } finally {
                    f.setBoolean(p, false);
                }
            });
        if (Firearms.sidearm(g))
            test("snap_shot", () -> {
                resetTracker(InteractionHand.MAIN_HAND);
                p.tickCount = 50;
                p.getInventory().selected = 1;
                tick(Firearms.class, "onSwitch");
                p.getInventory().selected = 0;
                p.setSprinting(true);
                p.getCooldowns().removeCooldown(item);
                tick(Firearms.class, "onSwitch");
                if (iron)
                    flush();
                return count() == 0;
            });
        if (iron && (id.endsWith("revolver") || id.endsWith("six_shooter")))
            test("fan_the_hammer", () -> {
                p.getCooldowns().removeCooldown(item);
                load(4);
                p.setShiftKeyDown(true);
                fire();
                return count() == 0;
            });
        test("two_guns", () -> {
            var main =
                new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("irons_artifice:flintlock")));
            hold(main);
            off(g);
            p.getCooldowns().removeCooldown(item);
            float cost = com.cybersicilian.exile_core.stamina.Stamina.get(p);
            resetTracker(InteractionHand.OFF_HAND);
            GunItem.setMagazine(main, new MagazineContents(1));
            GunplayManager.tryFire(p, p.getLookAngle());
            if (count() != 0) {
                System.out.println("PAIR " + id + " " + count() + " " + GunItem.getMagazine(main).count());
                return false;
            }
            return com.cybersicilian.exile_core.stamina.Stamina.get(p) == cost;
        });
    }

    static final String[] PERKS = {"gunnery.pistol_whip", "gunnery.tap_and_rack", "gunnery.snap_shot",
        "gunnery.fan_the_hammer", "gunnery.two_guns", "gunnery.point_blank", "gunnery.last_round",
        "gunnery.sight_in", "gunnery.sling", "gunnery.rest", "gunnery.windage", "gunnery.crippling_shot",
        "gunnery.through_and_through", "gunnery.one_shot", "gunnery.dig_in", "gunnery.tracers",
        "gunnery.hip_brace", "gunnery.spin_up", "gunnery.suppress", "gunnery.shell_shock", "gunnery.backblast",
        "gunsmithing.sight_the_bore", "gunsmithing.lap_the_bore", "gunsmithing.choke_bore",
        "gunsmithing.swivel_mount", "gunsmithing.twin_barrel", "gunsmithing.suppressor",
        "gunsmithing.hand_cannon", "gunsmithing.dry_fire", "gunsmithing.half_cock",
        "gunsmithing.percussion_lock", "gunsmithing.clockwork_feed", "gunsmithing.safety_catch",
        "gunsmithing.field_strip", "gunsmithing.many_lock", "gunsmithing.pull_the_ball", "gunsmithing.wadding",
        "gunsmithing.paper_cartridges", "gunsmithing.metal_rounds", "gunsmithing.loads",
        "gunsmithing.coated_rounds", "gunsmithing.resonant_rounds"};
}
