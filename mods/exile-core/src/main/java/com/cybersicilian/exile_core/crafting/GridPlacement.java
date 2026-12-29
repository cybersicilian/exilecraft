package com.cybersicilian.exile_core.crafting;

import com.cybersicilian.exile.rules.StackSpread;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.lockpick.Locks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** One sweep on a general crafting grid. Slot numbers index the station's items, not its six-wide ownership bits. */
public record GridPlacement(BlockPos pos, int slot, ResourceLocation item, long cells, int each)
        implements CustomPacketPayload {
    public static final Type<GridPlacement> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "grid_place"));
    public static final StreamCodec<RegistryFriendlyByteBuf, GridPlacement> CODEC = StreamCodec.of(
            (buf, m) -> {
                buf.writeBlockPos(m.pos);
                buf.writeByte(m.slot);
                buf.writeResourceLocation(m.item);
                buf.writeLong(m.cells);
                buf.writeVarInt(m.each);
            },
            buf -> new GridPlacement(buf.readBlockPos(), buf.readByte(), buf.readResourceLocation(), buf.readLong(), buf.readVarInt()));

    @Override public Type<GridPlacement> type() { return TYPE; }

    public static int room(CraftingStumpBlockEntity grid, ItemStack held, int i) {
        int r = i / grid.size(), c = i % grid.size();
        if (!grid.kind().general() || held.isEmpty() || held.is(Items.BEACON) || !grid.owns(r, c)) return 0;
        ItemStack here = grid.item(r, c);
        if (here.isEmpty()) return held.getMaxStackSize();
        if (!ItemStack.isSameItemSameComponents(here, held)) return 0;
        return Math.max(0, here.getMaxStackSize() - here.getCount());
    }

    public static StackSpread plan(CraftingStumpBlockEntity grid, ItemStack held, long cells, int limit) {
        return StackSpread.plan(grid.size() * grid.size(), cells, held.getCount(), limit, i -> room(grid, held, i));
    }

    void apply(ServerPlayer player) {
        var level = player.serverLevel();
        ItemStack held = player.getMainHandItem();
        if (cells == 0 || each <= 0 || each > held.getCount() || slot != player.getInventory().selected
                || !item.equals(BuiltInRegistries.ITEM.getKey(held.getItem())) || !held.isItemEnabled(level.enabledFeatures())
                || !player.isAlive() || player.isSpectator() || !player.canInteractWithBlock(pos, 0)
                || !level.isLoaded(pos) || !level.getWorldBorder().isWithinBounds(pos) || !level.mayInteract(player, pos)
                || !player.mayUseItemAt(pos, Direction.UP, held) || Locks.keepsOut(level, pos, player)
                || !(level.getBlockEntity(pos) instanceof CraftingStumpBlockEntity grid)
                || !grid.kind().general() || grid.justCut()) return;

        Vec3 top = Vec3.atBottomCenterOf(pos).add(0, grid.kind().top() - 0.001, 0);
        var hit = level.clip(new ClipContext(player.getEyePosition(), top, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK || !hit.getBlockPos().equals(pos) || hit.getDirection() != Direction.UP) return;

        grid.refreshTier();
        StackSpread spread = plan(grid, held, cells, each);
        if (spread.each() != each) return; // the hand, tier or one of the selected slots changed
        for (long bits = cells; bits != 0; bits &= bits - 1) {
            int i = Long.numberOfTrailingZeros(bits);
            int n = spread.amount(i, room(grid, held, i));
            ItemStack here = grid.items().get(i);
            if (here.isEmpty()) grid.setItem(i / grid.size(), i % grid.size(), held.copyWithCount(n));
            else here.grow(n);
        }
        if (!player.getAbilities().instabuild) held.shrink(spread.used());
        grid.sound(SoundEvents.WOOD_HIT, 0.6f, 1.4f);
        grid.changed();
    }
}
