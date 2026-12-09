package com.cybersicilian.exile.compat.mixin.names;

import com.cybersicilian.exile_core.character.Characters;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Where a mod writes a player's name for people to read (a book's or letter's author, whose codex, whose safe, whose
 * parcel), it is the character's (docs/characters.md § Wherever you are shown). Only display uses are listed: a mod
 * that compares, logs or looks a player up by name keeps the account's.
 */
@Pseudo
@Mixin(targets = {
        "io.github.mortuusars.scholar.network.packet.serverbound.LecternEditBookC2SP",
        "net.mehvahdjukaar.amendments.common.network.ServerBoundSyncLecternBookMessage",
        "net.mehvahdjukaar.supplementaries.common.block.tiles.SafeBlockTile",
        "com.hollingsworth.arsnouveau.common.items.AnnotatedCodex",
        "alabaster.crabbersdelight.common.item.MessageBottleItem",
        "net.satisfy.candlelight.client.gui.handler.LetterGuiHandler",
        "net.satisfy.candlelight.core.block.TypewriterBlock",
        "de.theidler.create_mobile_packages.entities.robo_entity.RoboEntity",
        "com.breakinblocks.neovitae.common.item.TeleposerFocusItem",
        "com.breakinblocks.neovitae.common.item.ItemArcaneScribeTool",
        "com.breakinblocks.neovitae.common.block.DemonLanternBlock",
        "vazkii.botania.common.item.relic.RelicImpl"
}, remap = false)
public abstract class ChosenNameMixin {
    @Redirect(method = "*", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/world/entity/player/Player;getName()Lnet/minecraft/network/chat/Component;"))
    private static Component exile_compat$chosenName(Player player) { return Component.literal(Characters.name(player)); }

    @Redirect(method = "*", require = 0, expect = 0, at = @At(value = "INVOKE", remap = false,
            target = "Lnet/minecraft/server/level/ServerPlayer;getName()Lnet/minecraft/network/chat/Component;"))
    private static Component exile_compat$chosenServerName(ServerPlayer player) { return Component.literal(Characters.name(player)); }
}
