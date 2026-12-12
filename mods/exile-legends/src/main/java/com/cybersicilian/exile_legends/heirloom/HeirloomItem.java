package com.cybersicilian.exile_legends.heirloom;

import com.cybersicilian.exile_legends.delve.DelveGoods;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;

/**
 * A found realm heirloom ({@code exile_legends:heirloom}, #3286, #3287, part of #1425): one item for the regalia and
 * accessory forms (crown, ring, chalice/relic, banner, amulet, idol, book, horn). {@link DelveGoods} stamps its title,
 * trait, history lore, realm artifact id, regalia verb, and {@value DelveGoods#ART} parts library recipe; on the
 * client, {@code HeirloomRenderer} composes its 16x16 sprite with {@code ArtSprite} and draws it extruded like a
 * vanilla item; on right-click, regalia forms perform their active verb ({@link RegaliaVerbs}).
 */
public final class HeirloomItem extends Item {
    public HeirloomItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (RegaliaVerbs.verbOf(stack).isEmpty()) {
            return InteractionResultHolder.pass(stack);
        }
        if (level instanceof ServerLevel sl && player instanceof ServerPlayer sp) {
            if (RegaliaVerbs.activate(sl, sp, stack)) {
                return InteractionResultHolder.sidedSuccess(stack, false);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    /** The parts library ids carried on {@code stack} under {@code custom_data.exile_artifact_art}, bottom layer first. */
    public static List<String> artParts(ItemStack stack) {
        CompoundTag tag = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!tag.contains(DelveGoods.ART, Tag.TAG_LIST)) return List.of();
        ListTag list = tag.getList(DelveGoods.ART, Tag.TAG_STRING);
        if (list.isEmpty()) return List.of();
        List<String> out = new ArrayList<>(list.size());
        for (int i = 0; i < list.size(); i++) {
            String id = list.getString(i);
            if (!id.isBlank()) out.add(id);
        }
        return List.copyOf(out);
    }
}
