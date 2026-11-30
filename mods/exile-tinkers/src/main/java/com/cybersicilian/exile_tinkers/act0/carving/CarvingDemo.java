package com.cybersicilian.exile_tinkers.act0.carving;

import com.cybersicilian.exile.rules.knapping.CarveGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.Act0;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.act0.knapping.KnapTable;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.cybersicilian.exile_tinkers.forge.Carved;
import com.cybersicilian.exile_tinkers.forge.Forge;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.List;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Dev only (never registered in production): {@code /exile_tinkers carving_demo} sets out what carving looks like,
 * for an Exile Lens tour to shoot (#403). Two blocks ahead, a stick part-whittled to a handle; in the hotbar a nicked,
 * splintered handle, a clean one, and pickaxes built from each through the assembly bench's own plans.
 */
public final class CarvingDemo {
    private CarvingDemo() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(ExileTinkers.MODID).then(Commands.literal("carving_demo")
                .requires(s -> s.hasPermission(2))
                .executes(ctx -> run(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("hold").then(Commands.argument("slot", IntegerArgumentType.integer(0, 8))
                        .executes(ctx -> hold(ctx.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(ctx, "slot")))))));
    }

    private static int run(ServerPlayer player) {
        KnapTable.Pattern handle = KnapTable.pattern(ExileTinkers.id("tool_handle"));
        KnapTable.Stone stick = KnapTable.stone(ExileTinkers.id("stones/stick")).orElse(null);
        if (handle == null || stick == null) {
            return 0;
        }
        BlockPos at = player.blockPosition().relative(player.getDirection(), 2);
        player.serverLevel().setBlockAndUpdate(at.below(), Blocks.SMOOTH_STONE.defaultBlockState());
        player.serverLevel().setBlockAndUpdate(at, Act0.CARVING.get().defaultBlockState()
                .setValue(CarvingBlock.FACING, player.getDirection()));
        if (player.serverLevel().getBlockEntity(at) instanceof CarvingBlockEntity carving
                && carving.lay(new ItemStack(Items.STICK), stick)) {
            // half done: the blank's lower half trimmed along the grain, and one cut into the handle
            long t = 0;
            for (int pass = 0; pass < PixelMask.SIZE; pass++) {
                for (int y = 8; y < PixelMask.SIZE; y++) {
                    for (int x = 0; x < PixelMask.SIZE; x++) {
                        CarveGrid.Work w = carving.work();
                        CarveGrid.Grain g = w.grain();
                        boolean waste = w.stock().has(x, y) && !w.piece().has(x, y);
                        if (waste && (!w.stock().has(x - g.dx, y - g.dy) || !w.stock().has(x + g.dx, y + g.dy))) {
                            carving.cut(player, x, y, t += 100);
                        }
                    }
                }
            }
            carving.cut(player, 7, 8, t + 100);
        }
        PixelMask piece = handle.pixels();
        Carved nicked = new Carved(piece, PixelMask.EMPTY.with(10, 2).with(7, 8),
                PixelMask.EMPTY.with(11, 2).with(8, 8).with(9, 3));
        ItemStack marked = TinkersParts.part(handle.result(), "tconstruct:wood");
        marked.set(Forge.CARVED.get(), nicked);
        ItemStack clean = TinkersParts.part(handle.result(), "tconstruct:wood");
        player.getInventory().clearContent();
        player.getInventory().setItem(0, marked.copy());
        player.getInventory().setItem(1, clean.copy());
        player.getInventory().setItem(2, pickaxe(player, marked));
        player.getInventory().setItem(3, pickaxe(player, clean));
        return hold(player, 2);
    }

    /** Puts hotbar slot {@code slot} in the player's hand, on both sides. */
    private static int hold(ServerPlayer player, int slot) {
        player.getInventory().selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
        return 1;
    }

    private static ItemStack pickaxe(ServerPlayer player, ItemStack handle) {
        List<ItemStack> parts = List.of(TinkersParts.part(item("pick_head"), "tconstruct:iron"), handle.copy(),
                TinkersParts.part(item("tool_binding"), "tconstruct:iron"));
        return ToolPlans.plans(player.level(), parts).stream()
                .filter(p -> p.output() == item("pickaxe"))
                .findFirst().map(com.cybersicilian.exile_tinkers.assembly.Plan::build).orElse(ItemStack.EMPTY);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("tconstruct", path));
    }
}
