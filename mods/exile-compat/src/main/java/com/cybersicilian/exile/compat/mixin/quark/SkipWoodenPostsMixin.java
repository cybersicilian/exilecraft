package com.cybersicilian.exile.compat.mixin.quark;

import com.cybersicilian.exile.compat.quark.SkippedPosts;
import java.lang.reflect.Constructor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SoundType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Quark's wooden posts module registers only the plain and stripped oak posts ({@link SkippedPosts}, #1360). Every
 * Compat's Quark module looks both up as the base of its post entry set at registration and fails to load without
 * them, even with that entry set blacklisted; they stay hidden with the module off.
 */
@Pseudo
@Mixin(targets = "org.violetmoon.quark.content.building.module.WoodenPostsModule", remap = false)
public abstract class SkipWoodenPostsMixin {
    @Inject(method = "register", at = @At("HEAD"), cancellable = true, remap = false)
    private void exile_compat$onlyOakPosts(CallbackInfo ci) throws ReflectiveOperationException {
        Class<?> module = Class.forName("org.violetmoon.zeta.module.ZetaModule");
        Constructor<?> post = Class.forName("org.violetmoon.quark.content.building.block.WoodPostBlock")
                .getConstructor(module, Block.class, String.class, SoundType.class);
        post.newInstance(this, Blocks.OAK_FENCE, "", SoundType.WOOD);
        post.newInstance(this, Blocks.OAK_FENCE, "stripped_", SoundType.WOOD);
        ci.cancel();
    }
}
