package com.cybersicilian.exile_core.mixin.compat.everycomp;

import com.cybersicilian.exile_core.client.perf.LiteralRules;
import com.llamalad7.mixinextras.sugar.Local;
import java.util.function.Predicate;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/** The type ID and the entry name are the receivers of String::matches in the two registration paths. */
@Pseudo
@Mixin(targets="net.mehvahdjukaar.every_compat.misc.HardcodedBlockType", remap=false)
abstract class RegistrationRulesMixin {
    private static final String EXILE$ANY_MATCH="Ljava/util/stream/Stream;anyMatch(Ljava/util/function/Predicate;)Z";

    @ModifyArg(method={"isWoodBlockAlreadyRegistered","isLeavesBlockAlreadyRegistered"},
            at=@At(value="INVOKE",target=EXILE$ANY_MATCH,ordinal=0),index=0,require=0,expect=2)
    private static Predicate<String> exile$type(Predicate<String> original, @Local(index=5) String fullId) {
        return LiteralRules.forName(fullId,original);
    }

    @ModifyArg(method={"isWoodBlockAlreadyRegistered","isLeavesBlockAlreadyRegistered"},
            at=@At(value="INVOKE",target=EXILE$ANY_MATCH,ordinal=2),index=0,require=0,expect=2)
    private static Predicate<String> exile$entry(Predicate<String> original, @Local(argsOnly=true,index=0) String key) {
        return LiteralRules.forName(key,original);
    }
}
