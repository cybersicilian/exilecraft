package com.cybersicilian.exile_core.mixin.compat.perception.client;

import com.cybersicilian.exile_core.character.Characters;
import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Filter the local shake lookup only. The sound packet and the shared options remain intact. */
@Mixin(targets = "it.hurts.octostudios.perception.common.modules.shake.config.ShakeConfig", remap = false)
abstract class CalmSoundMixin {
    @Unique private static final Pattern exile$war = Pattern.compile(
            "(?:^|[:._/])(?:(?:goat|war|raid)?horns?|(?:war)?drums?|war[_.]?cr(?:y|ies)|roar)(?:$|[._/])");
    @Unique private Map<String, ?> exile$original;
    @Unique private Map<String, ?> exile$quiet;

    @ModifyReturnValue(method = "getSoundShakes", at = @At("RETURN"), require = 0)
    private Map<String, ?> exile$calm(Map<String, ?> sounds) {
        var p = Minecraft.getInstance().player;
        if (sounds == null || p == null || !Characters.has(p, "veteran_s_calm")) return sounds;
        if (exile$original != sounds) {
            var quiet = new HashMap<>(sounds);
            quiet.keySet().removeIf(id -> exile$war.matcher(id).find());
            exile$quiet = quiet;
            exile$original = sounds;
        }
        return exile$quiet;
    }
}
