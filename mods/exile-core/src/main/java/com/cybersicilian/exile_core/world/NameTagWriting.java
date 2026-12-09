package com.cybersicilian.exile_core.world;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.entity.SignBlockEntity;
import net.minecraft.world.level.block.entity.SignText;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/**
 * Writing a name tag without an anvil (#2481; the vanilla anvils are retired, #2410): write the name on a sign, then
 * sneak-use a name tag on it, and the tag takes the side you face, its lines joined by spaces (50 characters at most, the anvil's limit). One tag from a stack is
 * named; the sign keeps its writing. A blank side names nothing, and an already named tag is renamed.
 */
public final class NameTagWriting {
    /** The anvil's own limit on a name. */
    static final int MAX = 50;

    private NameTagWriting() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(NameTagWriting::onUse);
    }

    private static void onUse(PlayerInteractEvent.RightClickBlock e) {
        ItemStack held = e.getItemStack();
        if (!held.is(Items.NAME_TAG) || !e.getEntity().isShiftKeyDown()
                || !(e.getLevel().getBlockEntity(e.getPos()) instanceof SignBlockEntity sign)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        String name = written(sign.getText(sign.isFacingFrontText(p)), p.isTextFilteringEnabled());
        if (name.isEmpty()) return;
        ItemStack tag = held.getCount() == 1 ? held : held.split(1);
        tag.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        if (tag != held && !p.getInventory().add(tag)) p.drop(tag, false);
        p.level().playSound(null, e.getPos(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 0.8F, 1.2F);
    }

    /** A sign side's non-blank lines, trimmed and joined by spaces; empty when it says nothing. */
    static String written(SignText text, boolean filtered) {
        List<String> lines = new ArrayList<>();
        for (Component line : text.getMessages(filtered)) {
            String s = line.getString().trim();
            if (!s.isEmpty()) lines.add(s);
        }
        String name = String.join(" ", lines);
        return name.length() > MAX ? name.substring(0, MAX).trim() : name;
    }
}
