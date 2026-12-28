package com.cybersicilian.exile_core.mixin.compat.everycomp;

import com.cybersicilian.exile_core.client.perf.LiteralRules;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

@Pseudo
@Mixin(targets="net.mehvahdjukaar.every_compat.misc.HardcodedBlockType$PendingBlockInfo", remap=false)
abstract class PendingRulesMixin {
    @Redirect(method={"isForSupportedModId","isForWoodTypeNamespace","isForWoodTypeFullId","isForBlockName"},
            at=@At(value="INVOKE",target="Ljava/lang/String;matches(Ljava/lang/String;)Z"),require=0,expect=4)
    private boolean exile$matches(String value, String rule) {
        return LiteralRules.matches(value,rule);
    }
}
