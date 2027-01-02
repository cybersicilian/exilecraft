package com.cybersicilian.exile_core.power.beam.optics;

import com.cybersicilian.exile_core.power.thaumic.LensSpell;
import com.cybersicilian.exile_core.crafting.CraftingStumpBlock;
import com.cybersicilian.exile_core.crafting.StationKind;
import java.util.List;
import net.minecraft.core.Direction;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

final class LensBench {
    private LensBench() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(EventPriority.HIGH, LensBench::engrave);
    }

    private static CompoundTag data(ItemStack lens) {
        return lens.getOrDefault(DataComponents.BLOCK_ENTITY_DATA, CustomData.EMPTY).copyTag();
    }

    static Component label(CompoundTag faces, Direction face) {
        var page = faces.getCompound(face.getName());
        return Component.translatable("exile_core.optics.face", face.getName(), page.isEmpty()
                ? Component.translatable("exile_core.optics.blank") : Component.literal(page.getString("Title")));
    }

    static void describe(ItemStack lens, List<Component> lines) {
        CompoundTag data = data(lens);
        Direction selected = Direction.from3DDataValue(data.getInt("Face"));
        for (Direction face : Direction.values()) {
            var label = label(data.getCompound("Faces"), face);
            lines.add(face == selected ? Component.literal("▶ ").append(label) : label);
        }
    }

    private static void engrave(PlayerInteractEvent.RightClickBlock e) {
        ItemStack lens = e.getItemStack();
        if (e.getHand() != InteractionHand.MAIN_HAND || !lens.is(Optics.DEVICES.get(Optics.Kind.LENS).get().asItem())
                || CraftingStumpBlock.kind(e.getLevel().getBlockState(e.getPos())) != StationKind.ARCANA_BENCH) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer player) || !player.canInteractWithBlock(e.getPos(), 0)
                || lens.getCount() != 1) return;
        if (!OpticBlock.allowed(player) || !player.isCreative() && com.cybersicilian.exile_core.skills.ExileSkills.level(player, com.cybersicilian.exile.rules.Skill.ARCANA) < 46) {
            player.displayClientMessage(Component.translatable("exile_core.optics.engraving_locked"), true);
            return;
        }
        CompoundTag data = data(lens);
        CompoundTag faces = data.getCompound("Faces");
        Direction face = Direction.from3DDataValue(data.getInt("Face"));
        if (player.isShiftKeyDown()) {
            face = Direction.from3DDataValue(face.get3DDataValue() + 1);
        } else {
            CompoundTag page = LensSpell.copy(player, player.getOffhandItem());
            if (page == null) {
                player.displayClientMessage(Component.translatable("exile_core.optics.invalid"), true);
                return;
            }
            faces.put(face.getName(), page);
        }
        data.putInt("Face", face.get3DDataValue());
        data.put("Faces", faces);
        BlockItem.setBlockEntityData(lens, Optics.TYPE.get(), data);
        player.getInventory().setChanged();
        player.inventoryMenu.broadcastChanges();
        player.displayClientMessage(label(faces, face), true);
    }
}
