package com.cybersicilian.exile_core.hunt;

import com.mojang.math.Transformation;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.TickTask;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Display.ItemDisplay;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.WallBannerBlock;
import net.minecraft.world.level.block.entity.BannerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.level.BlockEvent;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/** Keep Banner Flags' gestures and animations. Never pick up a loose item to make a flag. */
final class FlyingBanners {
    private static final TagKey<Block> BANNERS = tag("wall_banners");
    private static final TagKey<Block> POLES = tag("blocks");

    private static TagKey<Block> tag(String name) {
        return TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath("bannerflags", name));
    }

    static void placed(BlockEvent.EntityPlaceEvent event) {
        if (event.isCanceled() || !(event.getLevel() instanceof ServerLevel level)
                || !(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer
                || !player.isShiftKeyDown() || !event.getPlacedBlock().is(BANNERS)
                || !(level.getBlockEntity(event.getPos()) instanceof BannerBlockEntity banner)) return;
        // The placement can still be rolled back. Recheck the very same banner after the event finishes.
        var server = level.getServer();
        server.tell(new TickTask(server.getTickCount(), () -> fly(level, banner)));
    }

    static boolean fly(ServerLevel level, BannerBlockEntity banner) {
        BlockPos at = banner.getBlockPos();
        if (banner.isRemoved() || !level.isLoaded(at) || level.getBlockEntity(at) != banner) return false;
        var state = level.getBlockState(at);
        if (!state.is(BANNERS) || !state.hasProperty(WallBannerBlock.FACING)) return false;
        Direction outward = state.getValue(WallBannerBlock.FACING);
        BlockPos pole = at.relative(outward.getOpposite());
        if (!level.isLoaded(pole) || !level.getBlockState(pole).is(POLES)) return false;
        if (!level.getEntitiesOfClass(ItemDisplay.class, new AABB(pole),
                d -> d.blockPosition().equals(pole) && d.getTags().contains("BF_Flag")).isEmpty()) return false;

        ItemStack item = banner.getItem();
        if (item.isEmpty()) return false;
        var front = face(level, pole, outward, item, false);
        var back = face(level, pole, outward, item, true);
        if (front == null || back == null || !level.addFreshEntity(front)) return false;
        if (!level.addFreshEntity(back)) {
            front.discard();
            return false;
        }
        if (level.getBlockEntity(at) != banner || !level.removeBlock(at, false)) {
            front.discard();
            back.discard();
            return false;
        }
        return true;
    }

    /** Banner Flags reads the front face for the single item returned when its support breaks. */
    private static ItemDisplay face(ServerLevel level, BlockPos pole, Direction outward, ItemStack item, boolean back) {
        var display = EntityType.ITEM_DISPLAY.create(level);
        if (display == null) return null;
        Vec3 center = Vec3.atCenterOf(pole);
        display.moveTo(center.x, center.y, center.z, outward.toYRot() - 90F, 0);
        CompoundTag data = display.saveWithoutId(new CompoundTag());
        data.putString("item_display", "head");
        var shift = new Vector3f(0.225F, 0, back ? -0.05F : 0.05F);
        var size = new Vector3f(0.7F, back ? -0.7F : 0.7F, 0.1F);
        var pose = new Transformation(shift, new Quaternionf().rotationZ(back ? (float) Math.PI : 0),
                size, new Quaternionf().rotationZ((float) Math.PI / 2));
        data.put("transformation", Transformation.EXTENDED_CODEC.encodeStart(NbtOps.INSTANCE, pose).getOrThrow());
        display.load(data);
        if (!display.getSlot(0).set(item.copyWithCount(1))) return null;
        display.addTag("BF_Flag");
        display.addTag(back ? "BF_Flag2" : "BF_Flag1");
        return display;
    }
}
