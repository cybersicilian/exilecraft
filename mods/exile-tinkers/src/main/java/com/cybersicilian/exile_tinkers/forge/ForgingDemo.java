package com.cybersicilian.exile_tinkers.forge;

import com.cybersicilian.exile.rules.HeatLevel;
import com.cybersicilian.exile.rules.forging.DrawGrid;
import com.cybersicilian.exile.rules.knapping.PixelMask;
import com.cybersicilian.exile_tinkers.ExileTinkers;
import com.cybersicilian.exile_tinkers.act0.TinkersParts;
import com.cybersicilian.exile_tinkers.assembly.Plan;
import com.cybersicilian.exile_tinkers.assembly.ToolPlans;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import java.util.List;
import java.util.Optional;
import net.minecraft.commands.Commands;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.protocol.game.ClientboundSetCarriedItemPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/**
 * Dev only (never registered in production): {@code /exile_tinkers forging_demo} sets out what drawing the metal out
 * looks like, for an Exile Lens tour to shoot (#409). Two blocks ahead, an anvil with a hot iron pick head part drawn
 * out (one burr thrown, one pixel thinned); in the hotbar a marked head, a clean one, and pickaxes built from each
 * through the assembly bench's own plans.
 */
public final class ForgingDemo {
    private static final ResourceLocation PICK_HEAD = ExileTinkers.id("parts/pick_head");

    private ForgingDemo() {
    }

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal(ExileTinkers.MODID).then(Commands.literal("forging_demo")
                .requires(s -> s.hasPermission(2))
                .executes(ctx -> run(ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("hold").then(Commands.argument("slot", IntegerArgumentType.integer(0, 8))
                        .executes(ctx -> hold(ctx.getSource().getPlayerOrException(),
                                IntegerArgumentType.getInteger(ctx, "slot")))))));
    }

    private static int run(ServerPlayer player) {
        Optional<ForgeTable.Part> part = ForgeTable.part(PICK_HEAD);
        if (part.isEmpty()) {
            return 0;
        }
        BlockPos at = player.blockPosition().relative(player.getDirection(), 2);
        player.serverLevel().setBlockAndUpdate(at, Blocks.ANVIL.defaultBlockState());
        player.serverLevel().setBlockAndUpdate(at.above(), Forge.WORKPIECE.get().defaultBlockState()
                .setValue(WorkpieceBlock.FACING, player.getDirection().getClockWise()));
        long now = player.serverLevel().getGameTime();
        if (player.serverLevel().getBlockEntity(at.above()) instanceof WorkpieceBlockEntity piece) {
            ItemStack iron = new ItemStack(Items.IRON_INGOT, 2);
            ForgeEvents.heat(iron, HeatLevel.HOT.celsius(), 400, now, 0);
            piece.lay(iron, now);
            piece.cycle(player, now);
            for (int i = 0; i < 5; i++) {
                Work work = piece.piece().get(Forge.WORK.get());
                int[] blow = work == null ? null : DrawGrid.bestBlow(work.draw());
                if (blow != null) {
                    piece.blow(player, blow[0], blow[1], now += WorkpieceBlockEntity.STRIKE_TICKS);
                }
            }
            Work work = piece.piece().get(Forge.WORK.get());
            if (work != null) {
                int[] over = overTheLine(work.draw());
                if (over != null) {
                    piece.blow(player, over[0], over[1], now += WorkpieceBlockEntity.STRIKE_TICKS);
                }
                piece.blow(player, work.draw().rootX(), work.draw().rootY(), now + WorkpieceBlockEntity.STRIKE_TICKS);
            }
        }
        PixelMask head = part.get().pattern();
        Carved marks = new Carved(head, PixelMask.EMPTY.with(14, 11).with(13, 9), PixelMask.EMPTY.with(11, 4)
                .with(12, 4).with(8, 3));
        ItemStack marked = TinkersParts.part(part.get().result(), "tconstruct:iron");
        marked.set(Forge.CARVED.get(), marks);
        ItemStack clean = TinkersParts.part(part.get().result(), "tconstruct:iron");
        player.getInventory().clearContent();
        player.getInventory().setItem(0, marked.copy());
        player.getInventory().setItem(1, clean.copy());
        player.getInventory().setItem(2, pickaxe(player, marked));
        player.getInventory().setItem(3, pickaxe(player, clean));
        return hold(player, 2);
    }

    /** A pixel just over the line, beside the metal: where a careless blow throws a burr. */
    private static int[] overTheLine(DrawGrid.Work w) {
        for (int y = 0; y < PixelMask.SIZE; y++) {
            for (int x = 0; x < PixelMask.SIZE; x++) {
                if (!w.piece().has(x, y) && w.metal().touches(x, y)) {
                    return new int[]{x, y};
                }
            }
        }
        return null;
    }

    /** Puts hotbar slot {@code slot} in the player's hand, on both sides. */
    private static int hold(ServerPlayer player, int slot) {
        player.getInventory().selected = slot;
        player.connection.send(new ClientboundSetCarriedItemPacket(slot));
        return 1;
    }

    private static ItemStack pickaxe(ServerPlayer player, ItemStack head) {
        List<ItemStack> parts = List.of(head.copy(), TinkersParts.part(item("tool_handle"), "tconstruct:wood"),
                TinkersParts.part(item("tool_binding"), "tconstruct:iron"));
        return ToolPlans.plans(player.level(), parts).stream()
                .filter(p -> p.output() == item("pickaxe"))
                .findFirst().map(Plan::build).orElse(ItemStack.EMPTY);
    }

    private static Item item(String path) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.fromNamespaceAndPath("tconstruct", path));
    }
}
