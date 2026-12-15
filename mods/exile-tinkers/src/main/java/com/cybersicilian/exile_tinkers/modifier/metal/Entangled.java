package com.cybersicilian.exile_tinkers.modifier.metal;

import java.util.Collection;
import java.util.Iterator;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.BlockDropsEvent;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.ItemHandlerHelper;

/**
 * Prometheum's trait, Entangled (Act 9, #3511): prometheum is the pack's non-locality metal (material-roles.md, C7:
 * spatial IO, wireless, the portal frame), and a prometheum tool is in two places. Sneak and use it on a container to
 * link the two; from then on what the tool mines, and what drops from what it kills, arrives in that container, from
 * any distance and any dimension, while the container's chunk is loaded. What does not fit, and everything when the
 * container is gone or asleep, drops where the work was done. Linking another container moves the link.
 *
 * <p>Not Tinkers' Magnetic (pulls nearby drops to the wielder) or Displace (moves the wielder): nothing else sends a
 * thing somewhere the wielder is not. The modifier is data with no modules
 * ({@code tinkering/modifiers/entangled.json}); the link is kept on the tool in its custom data.
 */
public final class Entangled {
    private static final String LINK = "exile_tinkers:entangled";
    private static final String DIMENSION = "dimension";
    private static final String POS = "pos";

    private Entangled() {
    }

    public static void register() {
        NeoForge.EVENT_BUS.addListener(Entangled::onUse);
        NeoForge.EVENT_BUS.addListener(Entangled::onBlockDrops);
        NeoForge.EVENT_BUS.addListener(Entangled::onMobDrops);
    }

    /** Links {@code tool} to the container at {@code pos} in {@code level}. */
    static void link(ItemStack tool, Level level, BlockPos pos) {
        CompoundTag link = new CompoundTag();
        link.putString(DIMENSION, level.dimension().location().toString());
        link.putLong(POS, pos.asLong());
        CustomData.update(DataComponents.CUSTOM_DATA, tool, tag -> tag.put(LINK, link));
    }

    /** The container {@code tool} is linked to, when it is there and awake; else null. */
    @Nullable
    static IItemHandler linked(ItemStack tool, MinecraftServer server) {
        CustomData data = tool.get(DataComponents.CUSTOM_DATA);
        if (data == null || !data.contains(LINK)) return null;
        CompoundTag link = data.copyTag().getCompound(LINK);
        ResourceLocation dimension = ResourceLocation.tryParse(link.getString(DIMENSION));
        if (dimension == null) return null;
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, dimension));
        BlockPos pos = BlockPos.of(link.getLong(POS));
        if (level == null || !level.isLoaded(pos)) return null;
        return level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null);
    }

    static void onUse(PlayerInteractEvent.RightClickBlock event) {
        if (event.getHand() != InteractionHand.MAIN_HAND || !(event.getEntity() instanceof ServerPlayer player)
                || player instanceof FakePlayer || !player.isSecondaryUseActive()
                || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        ItemStack tool = event.getItemStack();
        BlockPos pos = event.getPos();
        if (!MetalTraits.on(tool, MetalTraits.ENTANGLED)
                || level.getCapability(Capabilities.ItemHandler.BLOCK, pos, null) == null) {
            return;
        }
        link(tool, level, pos);
        level.playSound(null, pos, SoundEvents.RESPAWN_ANCHOR_SET_SPAWN, SoundSource.PLAYERS, 0.8F, 1.4F);
        level.sendParticles(ParticleTypes.REVERSE_PORTAL, pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5,
                24, 0.3, 0.3, 0.3, 0.02);
        player.swing(InteractionHand.MAIN_HAND, true);
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.SUCCESS);
    }

    static void onBlockDrops(BlockDropsEvent event) {
        if (!(event.getBreaker() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !MetalTraits.on(event.getTool(), MetalTraits.ENTANGLED)) {
            return;
        }
        send(event.getDrops(), linked(event.getTool(), player.server));
    }

    static void onMobDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || event.getSource().getDirectEntity() != player) {
            return;
        }
        ItemStack tool = player.getMainHandItem();
        if (MetalTraits.on(tool, MetalTraits.ENTANGLED)) send(event.getDrops(), linked(tool, player.server));
    }

    /** Moves what fits of {@code drops} into {@code into}; the rest stay drops. Returns how many stacks went whole. */
    static int send(Collection<ItemEntity> drops, @Nullable IItemHandler into) {
        if (into == null) return 0;
        int sent = 0;
        for (Iterator<ItemEntity> it = drops.iterator(); it.hasNext(); ) {
            ItemEntity drop = it.next();
            ItemStack rest = ItemHandlerHelper.insertItemStacked(into, drop.getItem().copy(), false);
            if (rest.isEmpty()) {
                it.remove();
                sent++;
            } else {
                drop.setItem(rest);
            }
        }
        return sent;
    }
}
