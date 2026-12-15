package com.cybersicilian.exile_command.delve;

import com.cybersicilian.exile_command.ExileCommand;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/**
 * A guide's route slip (#2663, docs/cavern-towns.md § Delve): a slip of paper naming one way down ({@link WaysDown.Way})
 * and where it opens. While it is carried the map marks the spot ({@code RouteSlipLayer}, over Exile Core's map
 * layers); reach it (within {@link #REACH} blocks) and the slip has done its work and fades: it crumbles with a rustle.
 * A paper stack with the way in its custom data, as Core's letters are written books, so it needs no item of its own.
 */
@EventBusSubscriber(modid = ExileCommand.MODID)
public final class RouteSlip {
    /** The custom-data key holding the way. */
    static final String KEY = "exile_command:route";
    /** Blocks from the way at which the slip is used up. */
    static final double REACH = 8;
    /** Ticks between checks of a player's slips. */
    static final int EVERY = 20;

    private RouteSlip() {
    }

    /** A slip for {@code way}: named, with the way and its spot on its lines. */
    public static ItemStack of(WaysDown.Way way) {
        ItemStack slip = new ItemStack(Items.PAPER);
        slip.set(DataComponents.ITEM_NAME, Component.translatable("exile_command.item_name.route_slip"));
        slip.set(DataComponents.LORE, new ItemLore(List.of(way.name(), Component.translatable("exile_command.route_slip.at",
                way.at().getX(), way.at().getY(), way.at().getZ()))));
        CompoundTag t = new CompoundTag();
        t.putString("kind", way.kind());
        t.putString("dim", way.dimension().toString());
        t.putLong("at", way.at().asLong());
        t.putInt("dig", way.dig());
        CompoundTag root = new CompoundTag();
        root.put(KEY, t);
        slip.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
        return slip;
    }

    /** The way a stack is a slip to; empty for anything else. */
    public static Optional<WaysDown.Way> way(ItemStack stack) {
        if (!stack.is(Items.PAPER)) return Optional.empty();
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(KEY)) return Optional.empty();
        CompoundTag t = data.copyTag().getCompound(KEY);
        ResourceLocation dim = ResourceLocation.tryParse(t.getString("dim"));
        if (dim == null) return Optional.empty();
        return Optional.of(new WaysDown.Way(t.getString("kind"), dim, BlockPos.of(t.getLong("at")), t.getInt("dig")));
    }

    /** Whether a player standing at {@code pos} in {@code dimension} has reached the way. */
    static boolean reached(WaysDown.Way way, ResourceLocation dimension, BlockPos pos) {
        return way.dimension().equals(dimension) && way.at().distSqr(pos) <= REACH * REACH;
    }

    @SubscribeEvent
    public static void onPlayerTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.tickCount % EVERY != 0) return;
        fade(p);
    }

    /** Uses up every slip the player carries to a way they now stand at; returns how many faded. */
    static int fade(ServerPlayer p) {
        int faded = 0;
        ResourceLocation dim = p.level().dimension().location();
        var inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            ItemStack stack = inv.getItem(i);
            Optional<WaysDown.Way> way = way(stack);
            if (way.isEmpty() || !reached(way.get(), dim, p.blockPosition())) continue;
            faded += stack.getCount();
            inv.setItem(i, ItemStack.EMPTY);
        }
        if (faded > 0) {
            p.playNotifySound(SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8f, 0.6f);
            p.serverLevel().sendParticles(ParticleTypes.ASH, p.getX(), p.getY() + 1, p.getZ(), 12, 0.3, 0.3, 0.3, 0.01);
        }
        return faded;
    }
}
