package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile.rules.FurnitureSpec;
import com.cybersicilian.exile.rules.HomeScore;
import com.cybersicilian.exile.rules.Pos;
import com.cybersicilian.exile_core.house.ChunkStamps;
import com.cybersicilian.exile_core.house.RoomUses;
import com.cybersicilian.exile.rules.RoomScan;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.event.level.BlockDropsEvent;

/** A stone belongs to its support, in this dimension, until the support breaks. */
public final class GemAdornments {
    static final String SITE = "mounted_gem";
    static final String DISPLAY = "exile_show_stone";
    private GemAdornments() {}

    static boolean place(ServerPlayer player, BlockPos pos, ItemStack gem, boolean display) {
        ServerLevel level = player.serverLevel();
        if (!(GemcuttingPerks.cut(gem) || !display && StreamStones.pebble(gem))) return false;
        if (!FieldSites.mark(player, pos, SITE)) return false;
        var site = FieldMarks.get(level).sites.get(pos.asLong());
        ItemStack stone = gem.copyWithCount(1);
        site.putBoolean("case", display);
        site.put("stone", stone.save(level.registryAccess()));
        var model = EntityType.ITEM_DISPLAY.create(level);
        if (model != null) {
            model.getSlot(0).set(stone.copy());
            model.getPersistentData().putLong(DISPLAY, pos.asLong());
            model.setPos(pos.getCenter().add(0, display ? 0.15 : 0.62, 0));
            if (!display) model.setXRot(90);
            if (level.addFreshEntity(model)) site.putUUID("entity", model.getUUID());
        }
        FieldMarks.get(level).adornments.put(pos.asLong(), placed(pos, display));
        gem.consume(1, player);
        ChunkStamps.mark(level,pos);
        return true;
    }

    static void drop(ServerLevel level, BlockDropsEvent event) {
        var marks = FieldMarks.get(level);
        var pos = event.getPos();
        var site = marks.sites.remove(pos.asLong());
        if (site == null) return;
        marks.adornments.remove(pos.asLong());
        marks.setDirty();
        var stone = ItemStack.parseOptional(level.registryAccess(), site.getCompound("stone"));
        var at = pos.getCenter();
        if (!stone.isEmpty()) event.getDrops().add(new ItemEntity(level, at.x, at.y, at.z, stone));
        ChunkStamps.mark(level, pos);
    }

    static RoomScan.Placed placed(BlockPos pos, boolean display) {
        var spec = display ? new FurnitureSpec("exile_core:gem_case", "trophy", 2, "museum", 1)
                : new FurnitureSpec("exile_core:inlay", HomeScore.DECORATION, 1, "", 1);
        return new RoomScan.Placed(new Pos(pos.getX(),pos.getY(),pos.getZ()), spec);
    }

    public static Iterable<RoomScan.Placed> in(Level world) {
        if (!(world instanceof ServerLevel level) || !level.getServer().isSameThread()) return List.of();
        return FieldMarks.get(level).adornments.values();
    }

    static boolean tick(ServerLevel level, BlockPos pos, CompoundTag site) {
        if (PerkAction.name(level.getBlockState(pos)).equals(site.getString("block"))) return true;
        FieldMarks.get(level).adornments.remove(pos.asLong());
        ChunkStamps.mark(level,pos);
        return false;
    }

    /** One enclosure test for the occupant, independent of the number of pieces. */
    static void aura(ServerPlayer p) {
        var level = p.serverLevel();
        var marks = FieldMarks.get(level);
        if (marks.adornments.isEmpty() || p.isSpectator() || !p.isAlive()) return;
        if (marks.adornments.values().stream().noneMatch(piece -> {
            Pos at = piece.pos();
            return piece.spec().id().equals("exile_core:inlay")
                    && p.distanceToSqr(at.x()+0.5, at.y()+0.5, at.z()+0.5) <= 32*32;
        })) return;
        var room = RoomUses.roomAt(level, p.blockPosition());
        if (room == null) return;
        for (var piece : room.furniture()) {
            if (!piece.spec().id().equals("exile_core:inlay")) continue;
            Pos pos = piece.pos();
            var site = marks.sites.get(BlockPos.asLong(pos.x(), pos.y(), pos.z()));
            if (site == null) continue;
            var gem = ItemStack.parseOptional(level.registryAccess(),site.getCompound("stone"));
            if (gem.isEmpty() || StreamStones.pebble(gem)) continue;
            var effect = switch (GemFacets.index(gem)) {
                case 0 -> net.minecraft.world.effect.MobEffects.REGENERATION;
                case 1 -> net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED;
                case 2 -> net.minecraft.world.effect.MobEffects.DIG_SPEED;
                default -> net.minecraft.world.effect.MobEffects.LUCK;
            };
            PerkAction.fx(p, effect, 60);
        }
    }
}
