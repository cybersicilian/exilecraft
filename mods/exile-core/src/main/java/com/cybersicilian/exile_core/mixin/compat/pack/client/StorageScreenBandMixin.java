package com.cybersicilian.exile_core.mixin.compat.pack.client;

import com.cybersicilian.exile_core.compat.pack.client.PackInventoryScreen;
import net.p3pp3rf1y.sophisticatedcore.client.gui.StorageScreenBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Sophisticated counts the storage rows that fit from the window's height less its own 114 pixels; the inventory's
 * band of body slots ({@link PackInventoryScreen#BAND}) comes off that height first, so the screen still fits, and the
 * rows of yours that closed up ({@link PackInventoryScreen#cut}) go to storage.
 */
@Mixin(value = StorageScreenBase.class, remap = false)
abstract class StorageScreenBandMixin {
    @ModifyVariable(method = "updateDimensionsAndSlotPositions(I)V", at = @At("HEAD"), argsOnly = true)
    private int exile$leaveRoomForBand(int height) {
        return (Object) this instanceof PackInventoryScreen pack ? height - PackInventoryScreen.BAND + pack.cut() : height;
    }
}
