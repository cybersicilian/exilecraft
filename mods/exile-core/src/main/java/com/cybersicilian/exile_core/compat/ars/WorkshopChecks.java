package com.cybersicilian.exile_core.compat.ars;

import static com.cybersicilian.exile_core.spellcraft.SpellcraftTestKit.*;

import com.cybersicilian.exile_core.alchemy.AlchemistCauldronBlockEntity;
import com.hollingsworth.arsnouveau.common.block.tile.ArcanePedestalTile;
import com.hollingsworth.arsnouveau.common.block.tile.SourceJarTile;
import com.hollingsworth.arsnouveau.common.block.tile.WixieCauldronTile;
import com.hollingsworth.arsnouveau.common.entity.Starbuncle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

/** A real Wixie, courier and two pack chests. Only the order and the withdrawal come from the test. */
public final class WorkshopChecks {
    private WorkshopChecks() {}

    private static void place(GameTestHelper h, BlockPos pos, String id) {
        h.setBlock(pos, BuiltInRegistries.BLOCK.get(ResourceLocation.parse(id)));
    }

    private static void charm(ServerPlayer p, BlockPos pos, String id, int left) {
        var item = new ItemStack(BuiltInRegistries.ITEM.get(ResourceLocation.parse("ars_nouveau:" + id + "_charm")));
        p.setItemInHand(InteractionHand.MAIN_HAND, item);
        var hit = new BlockHitResult(Vec3.atCenterOf(pos).add(0, 0.5, 0), Direction.UP, pos, false);
        item.useOn(new UseOnContext(p, InteractionHand.MAIN_HAND, hit));
        expect(left, item.getCount(), "remaining " + id + " charms");
    }

    public static void order(GameTestHelper h) {
        var player = caster(h, "torch-workshop");
        var pot = new BlockPos(1, 2, 2);
        var stock = pot.west();
        var store = pot.east(2);
        var source = pot.east().south();
        for (var floor : BlockPos.betweenClosed(0, 1, 0, 4, 1, 4)) h.setBlock(floor, Blocks.STONE);
        place(h, pot.east(), "exile_core:cauldron");
        var full = (AlchemistCauldronBlockEntity) h.getBlockEntity(pot.east());
        expectTrue(full.fillLava(), "fill the test pot");
        charm(player, h.absolutePos(pot.east()), "wixie", 1);
        expectTrue(full == h.getBlockEntity(pot.east()) && full.hasLava(), "full pot preserved");
        h.setBlock(pot.east(), Blocks.AIR);
        place(h, pot, "exile_core:cauldron");
        charm(player, h.absolutePos(pot), "wixie", 0);
        var tile = (WixieCauldronTile) h.getBlockEntity(pot);
        expectTrue(tile.hasData(com.cybersicilian.exile_core.compat.CompatAttachments.MACHINE_OWNER), "summoner owns the workshop");
        place(h, store, "exile_core:oak_chest");
        place(h, stock, "exile_core:oak_chest");
        place(h, source, "ars_nouveau:source_jar");
        var jar = (SourceJarTile) h.getBlockEntity(source);
        jar.setSource(500);
        var in = (Container) h.getBlockEntity(store);
        var out = (Container) h.getBlockEntity(stock);
        in.setItem(0, new ItemStack(Items.COAL, 6));
        in.setItem(1, new ItemStack(Items.STICK, 6));
        tile.onFinishedConnectionLast(h.absolutePos(store), null, player);
        charm(player, h.absolutePos(pot.east().north().below()), "starbuncle", 0);
        var courier = h.getLevel().getEntitiesOfClass(Starbuncle.class, new AABB(h.absolutePos(pot)).inflate(3)).getFirst();
        courier.onFinishedConnectionFirst(h.absolutePos(stock), Direction.NORTH, null, player);
        place(h, stock.above(), "ars_nouveau:arcane_pedestal");
        var pedestal = (ArcanePedestalTile) h.getBlockEntity(stock.above());
        h.runAfterDelay(140, () -> pedestal.setStack(new ItemStack(Items.TORCH)));
        h.runAfterDelay(560, () -> {
            batch(in, out, 5);
            expect(4, out.removeItem(0, 64).getCount(), "collect first batch");
        });
        h.runAfterDelay(980, () -> {
            batch(in, out, 4);
            expectTrue(jar.getSource() < 500 && jar.getSource() > 0, "paid from the jar");
            expectTrue(pedestal.getStack().is(Items.TORCH), "sample remains");
            h.succeed();
        });
    }

    private static void batch(Container in, Container out, int left) {
        expect(4, out.countItem(Items.TORCH), "one delivered batch");
        expect(left, in.countItem(Items.COAL), "coal while paused");
        expect(left, in.countItem(Items.STICK), "sticks while paused");
    }
}
