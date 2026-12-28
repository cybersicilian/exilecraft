package com.cybersicilian.exile_core.mixin.character;

import com.mojang.authlib.yggdrasil.ProfileResult;
import java.util.concurrent.CompletableFuture;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Read Minecraft's existing profile request without waiting on it during a list render. */
@Mixin(Minecraft.class)
public interface MinecraftProfileAccessor {
    @Accessor("profileFuture") CompletableFuture<ProfileResult> exile$profileFuture();
}
