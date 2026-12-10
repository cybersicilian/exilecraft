package com.cybersicilian.exile_core.mixin.character;

import java.util.function.Supplier;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.client.resources.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The account's own skin, behind {@link PlayerInfoSkinMixin}. */
@Mixin(PlayerInfo.class)
public interface PlayerInfoAccessor {
    @Accessor("skinLookup") Supplier<PlayerSkin> exile$ownSkin();
}
