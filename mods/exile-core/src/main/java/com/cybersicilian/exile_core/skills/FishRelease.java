package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FishingRules;
import com.cybersicilian.exile.rules.Skill;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.data.ExileXp;
import com.mojang.serialization.Codec;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.registries.datamaps.DataMapType;
import net.neoforged.neoforge.registries.datamaps.RegisterDataMapTypesEvent;

/**
 * Size on the line and catch-and-release (Fishing 45, #817). Tide gives each caught fish a length (its
 * {@code tide:fish_length} component, read by id so Core needs no Tide class); each species' legal length is the data
 * map {@code exile_core:legal_length} (centimetres, Tide's typical low length, from
 * {@code tools/fishing/gen_fishing_data.py}). An undersized fish says so on its tooltip; at Fishing 45 an angler who
 * crouches and uses it toward water lets it go (a splash, and a little Fishing XP). A legal fish is always kept.
 */
public final class FishRelease {
    public static final DataMapType<Item, Double> LEGAL_LENGTH = DataMapType.builder(
                    ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "legal_length"), Registries.ITEM, Codec.DOUBLE)
            .synced(Codec.DOUBLE, false).build();
    private static final ResourceLocation FISH_LENGTH = ResourceLocation.fromNamespaceAndPath(Fishing.TIDE, "fish_length");
    /** How far ahead a released fish may land, in blocks. */
    private static final double THROW_REACH = 5;

    private FishRelease() {}

    /** Called once from {@link Fishing#init}. */
    static void init(IEventBus modBus) {
        modBus.addListener(RegisterDataMapTypesEvent.class, e -> e.register(LEGAL_LENGTH));
        NeoForge.EVENT_BUS.addListener(FishRelease::onUse);
    }

    /** Called from Exile Core's client setup: the undersized mark on a fish's tooltip. */
    public static void initClient() {
        NeoForge.EVENT_BUS.addListener(FishRelease::tooltip);
    }

    /** The fish's length in centimetres as Tide measured it, or 0. */
    public static double length(ItemStack stack) {
        var type = BuiltInRegistries.DATA_COMPONENT_TYPE.get(FISH_LENGTH);
        return type != null && stack.get(type) instanceof Double d ? d : 0;
    }

    /** The species' legal length in centimetres, or 0 when it has none. */
    public static double legal(ItemStack stack) {
        Double legal = stack.getItemHolder().getData(LEGAL_LENGTH);
        return legal == null ? 0 : legal;
    }

    public static boolean undersized(ItemStack stack) {
        return FishingRules.undersized(length(stack), legal(stack));
    }

    /** Whether {@code player} is facing water within reach: the first non-air step along the look is water. */
    static boolean facingWater(Player player) {
        Level level = player.level();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getLookAngle();
        for (double d = 0.25; d <= THROW_REACH; d += 0.25) {
            BlockPos at = BlockPos.containing(eye.add(look.scale(d)));
            if (level.getFluidState(at).is(FluidTags.WATER)) return true;
            if (!level.getBlockState(at).getCollisionShape(level, at).isEmpty()) return false;
        }
        return false;
    }

    /**
     * Lets one undersized fish go, if this angler may: true when it went. The use is claimed on both sides whenever the
     * gesture fits (crouching, an undersized fish, facing water), so the fish is never eaten instead.
     */
    public static boolean release(ServerPlayer player, ItemStack stack) {
        if (!FishingRules.mayRelease(ExileSkills.level(player, Skill.FISHING), length(stack), legal(stack))) return false;
        stack.shrink(1);
        ServerLevel level = player.serverLevel();
        Vec3 at = player.getEyePosition().add(player.getLookAngle().scale(2));
        level.sendParticles(ParticleTypes.SPLASH, at.x, at.y, at.z, 12, 0.3, 0.1, 0.3, 0.1);
        level.playSound(null, player.blockPosition(), SoundEvents.BUCKET_EMPTY_FISH, SoundSource.PLAYERS, 1.0F, 1.0F);
        ExileXp.award(player, Skill.FISHING, FishingRules.RELEASE_XP);
        return true;
    }

    private static void onUse(PlayerInteractEvent.RightClickItem e) {
        Player player = e.getEntity();
        ItemStack stack = e.getItemStack();
        if (!player.isShiftKeyDown() || !undersized(stack) || !facingWater(player)) return;
        if (player instanceof ServerPlayer sp) release(sp, stack);
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    private static void tooltip(ItemTooltipEvent e) {
        ItemStack stack = e.getItemStack();
        if (!undersized(stack)) return;
        e.getToolTip().add(Component.translatable("tooltip.exile_core.fish_undersized", Math.round(legal(stack)))
                .withStyle(ChatFormatting.GRAY));
    }
}
