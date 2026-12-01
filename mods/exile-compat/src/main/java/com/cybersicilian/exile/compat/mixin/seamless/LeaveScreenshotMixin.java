package com.cybersicilian.exile.compat.mixin.seamless;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import java.io.IOException;
import java.nio.file.Path;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Seamless Loading Screen takes a screenshot as a world closes and saves it beside the world's name. When the world was
 * entered without its world list (quick play, as the boot-client tour does), the name has no folder, and
 * {@code Path.of(null)} crashed the client on leaving (#1319). A missing folder now raises the {@link IOException} the
 * mod already catches and logs, so it skips the file and still finishes the leave (restores the window, runs the
 * disconnect).
 */
@Pseudo
@Mixin(targets = "com.minenash.seamless_loading_screen.OnLeaveHelper", remap = false)
public abstract class LeaveScreenshotMixin {
    @WrapOperation(method = "takeScreenShot", remap = false, at = @At(value = "INVOKE",
            target = "Ljava/nio/file/Path;of(Ljava/lang/String;[Ljava/lang/String;)Ljava/nio/file/Path;"))
    private static Path exile_compat$noFolderNoFile(String first, String[] more, Operation<Path> original) {
        if (first == null) throw exile_compat$sneaky(new IOException("no folder for the leave screenshot"));
        return original.call(first, more);
    }

    @SuppressWarnings("unchecked")
    @org.spongepowered.asm.mixin.Unique
    private static <T extends Throwable> RuntimeException exile_compat$sneaky(Throwable t) throws T {
        throw (T) t;
    }
}
