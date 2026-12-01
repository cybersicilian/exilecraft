package com.cybersicilian.exile_legends.mixin.compat.alexscaves;

import com.github.alexmodguy.alexscaves.server.block.blockentity.AbyssalAltarBlockEntity;
import java.util.UUID;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** The player who set the offering on an Abyssal Altar: the Deep Ones' barter goal never knows them (#1285). */
@Mixin(value = AbyssalAltarBlockEntity.class, remap = false)
public interface AbyssalAltarAccess {
    @Accessor("placingPlayer")
    UUID exile$placingPlayer();
}
