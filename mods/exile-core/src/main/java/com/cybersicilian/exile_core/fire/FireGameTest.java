package com.cybersicilian.exile_core.fire;

import com.cybersicilian.exile.rules.FireRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.food.campfire.CampfireFuel;
import com.cybersicilian.exile_core.food.campfire.CampfireStage;
import com.cybersicilian.exile_core.pottery.PitKilnBlock;
import com.cybersicilian.exile_core.pottery.PitKilnBlockEntity;
import com.cybersicilian.exile_core.pottery.PotteryRegistry;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestAssertException;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.CampfireBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.common.util.FakePlayerFactory;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/**
 * Fuel as energy and the campfire's burn stages (#221, #229) as game tests ({@code ./gradlew
 * :exile-core:runGameTestServer}): a lit campfire takes its lighting store, burns it down and goes out; a log fed to
 * it through the real use path adds its energy; the store survives a save and load; the stage follows the fuel while
 * lit and turns out, or doused in water, when it is put out; the pit kiln fills through its stages, will not be ready
 * without kindling, lights, and an old ten-slot kiln converts on load. The particles, models and light levels need a
 * client (#272-style look check on the issues).
 *
 * <p>Uses the empty 7x4x6 {@code stockpile_ground} template.
 */
@GameTestHolder(ExileCore.MODID)
@PrefixGameTestTemplate(false)
public final class FireGameTest {
    private static final BlockPos FIRE = new BlockPos(3, 1, 3);

    private FireGameTest() {}

    @GameTest(template = "stockpile_ground", timeoutTicks = 200)
    public static void campfireTakesItsLightBurnsDownAndGoesOut(GameTestHelper h) {
        h.setBlock(FIRE.below(), Blocks.STONE);
        h.setBlock(FIRE, Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, true));
        h.runAfterDelay(3, () -> {
            CampfireFuel f = fuel(h, FIRE);
            int light = FuelTable.campfireLightEnergy();
            if (!f.exile$burning() || f.exile$fuel() < light - 2 || f.exile$fuel() > light) {
                throw new GameTestAssertException("lighting should give about " + light + ", got " + f.exile$fuel());
            }
            int stage = CampfireStage.of(h.getBlockState(FIRE));
            if (stage != FireRules.litStage(f.exile$fuel())) throw new GameTestAssertException("lit stage " + stage + " for fuel " + f.exile$fuel());
            // A log through the real use path adds its burn energy.
            FakePlayer p = player(h);
            p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.OAK_LOG));
            int before = f.exile$fuel();
            use(h, p, FIRE);
            int gained = f.exile$fuel() - before;
            if (gained != FuelTable.energy(new ItemStack(Items.OAK_LOG))) throw new GameTestAssertException("a log added " + gained);
            if (!p.getMainHandItem().isEmpty()) throw new GameTestAssertException("feeding should use the log");
            // The store survives a save and load.
            CampfireBlockEntity be = campfire(h, FIRE);
            HolderLookup.Provider reg = h.getLevel().registryAccess();
            CampfireBlockEntity copy = new CampfireBlockEntity(be.getBlockPos(), be.getBlockState());
            copy.loadWithComponents(be.saveWithoutMetadata(reg), reg);
            if (CampfireFuel.of(copy).exile$fuel() != f.exile$fuel()) throw new GameTestAssertException("fuel did not survive a save and load");
            // Nearly spent: it goes out, a cold campfire showing burnt-out logs.
            f.exile$setFuel(2);
            h.succeedWhen(() -> {
                BlockState s = h.getBlockState(FIRE);
                if (s.getValue(CampfireBlock.LIT)) throw new GameTestAssertException("still lit with fuel " + f.exile$fuel());
                if (CampfireStage.of(s) != FireRules.STAGE_OUT) throw new GameTestAssertException("burnt down to stage " + CampfireStage.of(s));
            });
        });
    }

    @GameTest(template = "stockpile_ground")
    public static void putOutFireShowsOutOrDoused(GameTestHelper h) {
        BlockPos dry = FIRE, wet = FIRE.east(2);
        for (BlockPos at : new BlockPos[] {dry, wet}) {
            h.setBlock(at.below(), Blocks.STONE);
            // Put out by something else (a shovel, poured water) while it still shows a lit stage.
            h.setBlock(at, CampfireStage.with(Blocks.CAMPFIRE.defaultBlockState().setValue(CampfireBlock.LIT, false)
                    .setValue(CampfireBlock.WATERLOGGED, at.equals(wet)), FireRules.STAGE_STEADY));
        }
        h.succeedWhen(() -> {
            int d = CampfireStage.of(h.getBlockState(dry)), w = CampfireStage.of(h.getBlockState(wet));
            if (d != FireRules.STAGE_OUT) throw new GameTestAssertException("dry fire put out shows stage " + d);
            if (w != FireRules.STAGE_DOUSED) throw new GameTestAssertException("fire in water shows stage " + w);
        });
    }

    @GameTest(template = "stockpile_ground")
    public static void kilnFillsNeedsKindlingAndLights(GameTestHelper h) {
        for (int x = 2; x <= 4; x++) for (int z = 2; z <= 4; z++) for (int y = 0; y <= 1; y++) h.setBlock(new BlockPos(x, y, z), Blocks.STONE);
        h.setBlock(FIRE, PotteryRegistry.PIT_KILN.get());
        FakePlayer p = player(h);
        hold(p, item("exile_core:unfired_crock"), 1);
        use(h, p, FIRE);
        PitKilnBlockEntity kiln = kiln(h);
        if (kiln.pieces().stream().allMatch(ItemStack::isEmpty)) throw new GameTestAssertException("the crock was not set in");
        int need = kiln.need(), log = FuelTable.energy(new ItemStack(Items.OAK_LOG));
        int last = stage(h);
        hold(p, Items.OAK_LOG, (need + log - 1) / log);
        while (!p.getMainHandItem().isEmpty()) {
            use(h, p, FIRE);
            int s = stage(h);
            if (s < last) throw new GameTestAssertException("fill stage went back from " + last + " to " + s);
            last = s;
        }
        if (kiln.energy() < need) throw new GameTestAssertException("logs gave " + kiln.energy() + " of " + need);
        if (stage(h) == PitKilnBlock.FUELLED) throw new GameTestAssertException("ready without kindling");
        hold(p, Items.SHORT_GRASS, 1);
        use(h, p, FIRE);
        if (stage(h) != PitKilnBlock.FUELLED) throw new GameTestAssertException("kindling should make it ready, stage " + stage(h));
        hold(p, Items.FLINT_AND_STEEL, 1);
        use(h, p, FIRE);
        BlockState s = h.getBlockState(FIRE);
        if (s.getValue(PitKilnBlock.STAGE) != PitKilnBlock.BURNING || !s.getValue(PitKilnBlock.LIT)) {
            throw new GameTestAssertException("flint and steel should light a ready kiln, stage " + s.getValue(PitKilnBlock.STAGE));
        }
        h.succeed();
    }

    @GameTest(template = "stockpile_ground")
    public static void oldTenSlotKilnConvertsOnLoad(GameTestHelper h) {
        HolderLookup.Provider reg = h.getLevel().registryAccess();
        NonNullList<ItemStack> fill = NonNullList.withSize(10, ItemStack.EMPTY);
        fill.set(0, new ItemStack(Items.SHORT_GRASS, 2));
        fill.set(2, new ItemStack(Items.OAK_LOG, 4));
        CompoundTag tag = new CompoundTag();
        tag.put("fill", ContainerHelper.saveAllItems(new CompoundTag(), fill, reg));
        h.setBlock(FIRE, PotteryRegistry.PIT_KILN.get());
        PitKilnBlockEntity kiln = kiln(h);
        kiln.loadWithComponents(tag, reg);
        int want = 2 * FuelTable.energy(new ItemStack(Items.SHORT_GRASS)) + 4 * FuelTable.energy(new ItemStack(Items.OAK_LOG));
        if (kiln.energy() != want || kiln.kindling() != 2) {
            throw new GameTestAssertException("old kiln loaded as energy " + kiln.energy() + " (want " + want + "), kindling " + kiln.kindling());
        }
        h.succeed();
    }

    // --- helpers ----------------------------------------------------------------------------------------------

    private static FakePlayer player(GameTestHelper h) {
        UUID id = UUID.randomUUID();
        FakePlayer p = FakePlayerFactory.get(h.getLevel(), new GameProfile(id, "fire_" + id.toString().substring(0, 8)));
        Vec3 at = Vec3.atCenterOf(h.absolutePos(FIRE.north(2)));
        p.moveTo(at.x, at.y, at.z);
        return p;
    }

    private static void hold(FakePlayer p, Item item, int n) { p.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(item, n)); }

    private static void use(GameTestHelper h, FakePlayer p, BlockPos rel) {
        BlockPos abs = h.absolutePos(rel);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(abs).add(0, 0.5, 0), Direction.UP, abs, false);
        p.gameMode.useItemOn(p, h.getLevel(), p.getMainHandItem(), InteractionHand.MAIN_HAND, hit);
    }

    private static CampfireBlockEntity campfire(GameTestHelper h, BlockPos rel) {
        if (h.getBlockEntity(rel) instanceof CampfireBlockEntity be) return be;
        throw new GameTestAssertException("no campfire at " + rel);
    }

    private static CampfireFuel fuel(GameTestHelper h, BlockPos rel) { return CampfireFuel.of(campfire(h, rel)); }

    private static PitKilnBlockEntity kiln(GameTestHelper h) {
        if (h.getBlockEntity(FIRE) instanceof PitKilnBlockEntity be) return be;
        throw new GameTestAssertException("no pit kiln");
    }

    private static int stage(GameTestHelper h) { return h.getBlockState(FIRE).getValue(PitKilnBlock.STAGE); }

    private static Item item(String id) { return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)); }
}
