package com.cybersicilian.exile_core.mixin;

import com.cybersicilian.exile_core.character.SleeperArrival;
import java.util.Optional;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.PlayerList;
import net.minecraft.world.level.storage.PlayerDataStorage;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** The character chosen at the door is the body read for an arriving player (docs/characters.md § The door). */
@Mixin(PlayerList.class)
public abstract class PlayerListArrivalMixin {
    @Shadow @Final private MinecraftServer server;
    @Shadow @Final private PlayerDataStorage playerIo;

    @Inject(method = "load", at = @At("HEAD"), cancellable = true)
    private void exile$arrive(ServerPlayer player, CallbackInfoReturnable<Optional<CompoundTag>> cir) {
        Optional<CompoundTag> body = SleeperArrival.load(server, playerIo, player);
        if (body != null) cir.setReturnValue(body);
    }
}
