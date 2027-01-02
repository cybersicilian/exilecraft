package com.cybersicilian.exile_tinkers.assembly;

import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile.rules.forging.ForgeQuality;
import com.cybersicilian.exile_core.compat.guns.Firearms;
import com.cybersicilian.exile_core.crafting.RecipeSkills;
import com.cybersicilian.exile_core.data.ExileXp;
import com.cybersicilian.exile_core.event.CombatEvents;
import com.cybersicilian.exile_tinkers.gunsmith.GunPlans;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.gunsmith.GunBuild;
import com.cybersicilian.exile_tinkers.gunsmith.Gunsmith;
import com.cybersicilian.exile_tinkers.gunsmith.ShotMemory;
import com.cybersicilian.exile.rules.gunsmithing.GunForm;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.neoforged.fml.ModList;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Create: Gunsmithing's guns on the bench, headless, with Create, CGS and NTGL on the runtime
 * ({@code ORG_GRADLE_PROJECT_withGuns=true}; skipped without them, #490): a barrel, lock, stock, precision mechanism
 * and empty air tank make a nailgun; and the barrel's metal scales the damage NTGL reads from the stack's override
 * ({@code compat/ntgl/NtglGuns}). Names only our classes and vanilla's, so it loads in runs without CGS.
 */
@GameTestHolder(ExileTinkers.MODID)
@PrefixGameTestTemplate(false)
public final class CgsGunGameTest {
    private CgsGunGameTest() {
    }

    @GameTest(template = "empty")
    public static void nailgunPlanBuilds(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        ServerLevel level = helper.getLevel();
        // a logged-in player, not a FakePlayer, so the build pays Gunsmithing XP (#548)
        ServerPlayer smith = com.cybersicilian.exile_core.api.MockPlayers.join(helper, "cgs_smith");
        try {
            nailgun(helper, level, smith);
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(smith);
        }
    }

    private static void nailgun(GameTestHelper helper, ServerLevel level, ServerPlayer smith) {
        BlockPos top = new BlockPos(1, 2, 1);
        helper.setBlock(top.below(), BuiltInRegistries.BLOCK.get(ResourceLocation.parse("tconstruct:tinker_station")));
        helper.setBlock(top, Assembly.ASSEMBLY.get().defaultBlockState().setValue(AssemblyBlock.FACING, Direction.EAST));
        AssemblyBlockEntity bench = (AssemblyBlockEntity) helper.getBlockEntity(top);
        for (ItemStack laid : List.of(GunAssemblyGameTest.part(Gunsmith.BARREL.get(), "tconstruct:steel"),
                GunAssemblyGameTest.part(Gunsmith.LOCK.get(), "tconstruct:iron"),
                GunAssemblyGameTest.part(Gunsmith.STOCK.get(), "tconstruct:wood"),
                new ItemStack(item("create:precision_mechanism")), new ItemStack(item("cgs:tank_empty")))) {
            if (!bench.add(smith, laid)) {
                helper.fail("the bench refused " + laid);
                return;
            }
        }
        if (!bench.preview().is(item("cgs:nailgun"))) {
            helper.fail("expected the nailgun's ghost, got " + bench.preview());
            return;
        }
        long t = level.getGameTime() + 1;
        for (int i = 0; i <= bench.joint().drives() && helper.getBlockEntity(top) instanceof AssemblyBlockEntity; i++) {
            t = GunAssemblyGameTest.straight(t + 1, bench.phase());
            bench.strike(smith, 0.0, t);
        }
        ItemStack nailgun = GunAssemblyGameTest.popped(helper, top, item("cgs:nailgun"));
        GunBuild build = nailgun.isEmpty() ? null : nailgun.get(Gunsmith.GUN_BUILD.get());
        if (build == null || !build.barrel().material().equals("tconstruct:steel") || damage(nailgun) <= 0) {
            helper.fail("expected a nailgun with a steel barrel and NTGL damage, got " + nailgun + " " + build);
            return;
        }
        if (com.cybersicilian.exile_core.data.ExileXp.of(smith).xp(com.cybersicilian.exile.rules.Skill.GUNSMITHING) <= 0) {
            helper.fail("building a gun paid no Gunsmithing XP");
            return;
        }
        helper.succeed();
    }

    @GameTest(template = "empty")
    public static void gunTradeAndChambers(GameTestHelper helper) {
        for (String recipe : List.of("cgs:sequenced_assembly/round_gatling", "irons_artifice:bullet_from_lead",
                "irons_artifice:bayonet_attachment_modifier", "exile_tinkers:gun_perk/silver_round")) {
            var rule = RecipeSkills.INSTANCE.rule(ResourceLocation.parse(recipe));
            helper.assertTrue(rule!=null && rule.skill()==Skill.GUNSMITHING, "Wrong trade for "+recipe);
        }
        helper.assertTrue(!Firearms.supported(new ItemStack(Items.BOW)), "Bow treated as a firearm");
        if (!ModList.get().isLoaded("irons_artifice") && !ModList.get().isLoaded("cgs")) {
            helper.succeed();
            return;
        }
        var smith = com.cybersicilian.exile_core.api.MockPlayers.join(helper,"gun_trade");
        try {
            var plans = GunPlans.INSTANCE.specs();
            helper.assertTrue(!plans.isEmpty(), "No gun plans loaded");
            for (var plan : plans) {
                var gun = new ItemStack(plan.output());
                var id = BuiltInRegistries.ITEM.getKey(plan.output());
                helper.assertTrue(Firearms.supported(gun), "No firearm adapter for "+id);
                helper.assertTrue(!Firearms.contents(smith,gun).isEmpty(), "Inspection missing for "+id);
                helper.assertFalse(Firearms.canWrap(smith,gun,new ItemStack(Items.DIRT)), "Invalid ammo for "+id);
                if (!id.getNamespace().equals("irons_artifice")) continue;
                boolean revolver = List.of("six_shooter","blackpowder_revolver").contains(id.getPath());
                helper.assertTrue(Firearms.sidearm(gun)==(revolver || id.getPath().equals("flintlock")), "Sidearm: "+id);
                var round = new ItemStack(item("irons_artifice:bullet"),2);
                net.minecraft.world.item.component.CustomData.update(net.minecraft.core.component.DataComponents.CUSTOM_DATA,
                        round,t -> t.putBoolean(com.cybersicilian.exile_core.skills.GunsmithingPerks.PAPER_KEY,true));
                helper.assertTrue(Firearms.wrap(smith,gun,round) && Firearms.loaded(smith,gun), "Chamber: "+id);
                if (revolver) {
                    helper.assertTrue(Firearms.wrap(smith,gun,round) && Firearms.canFan(smith,gun), "Fan: "+id);
                    helper.assertTrue(Firearms.unload(smith,gun), "Second round: "+id);
                }
                helper.assertTrue(Firearms.unload(smith,gun) && !Firearms.loaded(smith,gun), "Unload: "+id);
                helper.assertFalse(Firearms.unload(smith,gun), "Empty chamber returned ammunition: "+id);
            }
            helper.succeed();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(smith);
        }
    }

    /** Cover every loaded plan and the shooter-only source used by NTGL after a slot change. */
    @GameTest(template = "empty")
    public static void gunDamageAfterSwappingToBow(GameTestHelper helper) {
        boolean irons = ModList.get().isLoaded("irons_artifice");
        boolean cgs = ModList.get().isLoaded("cgs");
        if (!irons && !cgs) {
            helper.succeed();
            return;
        }
        var plans = GunPlans.INSTANCE.specs();
        helper.assertTrue(!plans.isEmpty(), "No gun plans loaded");
        for (var plan : plans) {
            helper.assertTrue(CombatEvents.isGun(new ItemStack(plan.output())), "Missing gun tag for " + plan.id());
        }
        ServerPlayer shooter = com.cybersicilian.exile_core.api.MockPlayers.join(helper, "gun_swap");
        try {
            shooter.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.BOW));
            if (irons) checkGunDamage(helper, shooter, "irons_artifice:bullet");
            if (cgs) {
                for (String id : List.of("ntgl:bullet", "ntgl:fire", "ntgl:explosive")) {
                    checkGunDamage(helper, shooter, id);
                }
            }
            var arrow = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), shooter,
                    new ItemStack(Items.ARROW), shooter.getMainHandItem());
            helper.assertTrue(CombatEvents.skillFor(shooter.damageSources().arrow(arrow, shooter), shooter)
                    == Skill.ARCHERY, "Bow shot lost Archery");
            helper.succeed();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(shooter);
        }
    }

    private static void checkGunDamage(GameTestHelper helper, ServerPlayer shooter, String id) {
        var types = helper.getLevel().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE);
        var key = ResourceKey.create(Registries.DAMAGE_TYPE, ResourceLocation.parse(id));
        var source = new DamageSource(types.getHolderOrThrow(key), shooter);
        var target = helper.spawn(EntityType.ZOMBIE, new BlockPos(1, 2, 1));
        target.setNoAi(true);
        var xp = ExileXp.of(shooter);
        var before = xp.xp(Skill.GUNNERY);
        var archery = xp.xp(Skill.ARCHERY);
        target.hurt(source, 4);
        target.discard();
        helper.assertTrue(ExileXp.of(shooter).xp(Skill.GUNNERY) > before, id + " paid no Gunnery XP");
        helper.assertTrue(ExileXp.of(shooter).xp(Skill.ARCHERY) == archery, id + " paid Archery XP");
    }

    /** A shot landed with a gun in hand trains Gunnery, not Archery (#548). */
    @GameTest(template = "empty")
    public static void gunShotsTrainGunnery(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        ServerPlayer shooter = com.cybersicilian.exile_core.api.MockPlayers.join(helper, "cgs_shooter");
        try {
            var target = helper.spawn(net.minecraft.world.entity.EntityType.ZOMBIE, new BlockPos(1, 2, 1));
            target.setNoAi(true);
            shooter.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(item("cgs:nailgun")));
            var round = new net.minecraft.world.entity.projectile.Arrow(helper.getLevel(), shooter,
                    new ItemStack(net.minecraft.world.item.Items.ARROW), null);
            target.hurt(shooter.damageSources().arrow(round, shooter), 4);
            var xp = com.cybersicilian.exile_core.data.ExileXp.of(shooter);
            if (xp.xp(com.cybersicilian.exile.rules.Skill.GUNNERY) <= 0) helper.fail("a gun's shot paid no Gunnery XP");
            else if (xp.xp(com.cybersicilian.exile.rules.Skill.ARCHERY) > 0) helper.fail("a gun's shot trained Archery");
            else helper.succeed();
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(shooter);
        }
    }

    @GameTest(template = "empty")
    public static void barrelMetalSetsNailgunDamage(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        double copper = damage(built(helper, "tconstruct:copper"));
        double iron = damage(built(helper, "tconstruct:iron"));
        double steel = damage(built(helper, "tconstruct:steel"));
        if (!(copper > 0 && copper < iron && iron < steel)) {
            helper.fail("nailgun damage by barrel: copper " + copper + ", iron " + iron + ", steel " + steel);
            return;
        }
        helper.succeed();
    }

    /**
     * A Kickwell-lock nailgun hits harder in the air (#727): its airborne x1.6 is not baked into the NTGL override,
     * and is what each round gets as it spawns (NtglGuns.perShot reads ShotMemory.beyondBuild).
     */
    @GameTest(template = "empty")
    public static void kickwellNailgunHitsHarderInTheAir(GameTestHelper helper) {
        if (skipped(helper)) {
            return;
        }
        ItemStack plain = built(helper, "tconstruct:iron");
        ItemStack gun = new ItemStack(item("cgs:nailgun"));
        GunBuild.Piece iron = new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN);
        Gunsmith.rebuild(gun, new GunBuild(iron, new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN,
                java.util.Optional.of(ResourceLocation.fromNamespaceAndPath(ExileTinkers.MODID, "lock/kickwell"))),
                new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN), ForgeQuality.PLAIN, ForgeQuality.PLAIN),
                helper.getLevel().registryAccess());
        ServerPlayer shooter = com.cybersicilian.exile_core.api.MockPlayers.join(helper, "cgs_kickwell");
        try {
            shooter.setOnGround(true);
            var grounded = ShotMemory.beyondBuild(shooter, gun, 9);
            shooter.setOnGround(false);
            var air = ShotMemory.beyondBuild(shooter, gun, 9).get(GunForm.Stat.DAMAGE);
            if (Math.abs(damage(gun) - damage(plain)) > 1e-4) {
                helper.fail("the airborne bonus leaked into the built damage: " + damage(gun) + " vs " + damage(plain));
            } else if (!grounded.isEmpty() || air == null || Math.abs(air.multiply() - 1.6) > 1e-9) {
                helper.fail("Kickwell per shot: grounded " + grounded + ", airborne " + air);
            } else {
                helper.succeed();
            }
        } finally {
            com.cybersicilian.exile_core.api.MockPlayers.leave(shooter);
        }
    }

    static boolean skipped(GameTestHelper helper) {
        if (!ModList.get().isLoaded("cgs") || !ModList.get().isLoaded("ntgl")) {
            ExileTinkers.LOGGER.info("CGS GameTest skipped: Create: Gunsmithing not on the runtime (ORG_GRADLE_PROJECT_withGuns=true)");
            helper.succeed();
            return true;
        }
        return false;
    }

    private static ItemStack built(GameTestHelper helper, String barrel) {
        ItemStack gun = new ItemStack(item("cgs:nailgun"));
        GunBuild.Piece plain = new GunBuild.Piece("tconstruct:iron", ForgeQuality.PLAIN);
        Gunsmith.rebuild(gun, new GunBuild(new GunBuild.Piece(barrel, ForgeQuality.PLAIN), plain,
                new GunBuild.Piece("tconstruct:wood", ForgeQuality.PLAIN), ForgeQuality.PLAIN, ForgeQuality.PLAIN),
                helper.getLevel().registryAccess());
        return gun;
    }

    /** The first ammo's projectile damage in the stack's NTGL override; 0 when it has none. */
    @SuppressWarnings("unchecked")
    static double damage(ItemStack gun) {
        DataComponentType<?> type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(
                ResourceLocation.parse("ntgl:weapon_component"));
        Object value = type == null ? null : gun.get((DataComponentType<Object>) type);
        if (!(value instanceof CompoundTag weapon)) {
            return 0;
        }
        CompoundTag ammo = weapon.getCompound("Gun").getCompound("AmmoData");
        return ammo.getAllKeys().stream().sorted().findFirst()
                .map(k -> (double) ammo.getCompound(k).getCompound("projectile").getFloat("Damage")).orElse(0.0);
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }
}
