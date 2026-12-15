package com.cybersicilian.terramity.entity.sniffer;

import com.cybersicilian.terramity.Terramity;
import com.cybersicilian.terramity.entity.boss.PortBoss;
import com.cybersicilian.terramity.registry.PortSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityStruckByLightningEvent;

/**
 * Calling the Super Sniffer (specs/sniffers.md §1): real lightning (a storm, or a Channeling trident in one) striking
 * a vanilla sniffer unchains it. The sniffer is gone, the Super Sniffer stands in its place, and everyone within 32
 * blocks sees its title. The sniffer itself comes from the pack's own sources (archaeology's eggs): upstream's sniffer
 * egg recipe used cut gems and is not ported.
 */
@EventBusSubscriber(modid = Terramity.MOD_ID)
public final class SnifferSummon {
    private SnifferSummon() {}

    @SubscribeEvent
    static void struck(EntityStruckByLightningEvent event) {
        // Visual-only bolts (the bosses' own storms) never raise this event.
        if (!(event.getEntity() instanceof Sniffer sniffer) || !(sniffer.level() instanceof ServerLevel level)
                || sniffer.isRemoved()) return;
        event.setCanceled(true);
        sniffer.discard();
        SuperSnifferEntity.unchain(level, sniffer.blockPosition());
        PortBoss.announce(level, sniffer.position(), 32,
                Component.literal("Super Sniffer").withStyle(ChatFormatting.DARK_GREEN, ChatFormatting.BOLD, ChatFormatting.ITALIC),
                Component.literal("A monster unchained...").withStyle(ChatFormatting.GRAY, ChatFormatting.BOLD));
        level.playSound(null, sniffer.getX(), sniffer.getY(), sniffer.getZ(), PortSounds.get("super_sniffer_extreme_sniff"),
                SoundSource.NEUTRAL, 3F, 1F);
    }
}
