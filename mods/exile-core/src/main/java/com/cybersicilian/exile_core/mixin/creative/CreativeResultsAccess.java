package com.cybersicilian.exile_core.mixin.creative;

import java.util.List;
import net.minecraft.core.NonNullList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(NonNullList.class)
public interface CreativeResultsAccess {
    @Accessor("list")
    List<?> exile$backingList();

    @Accessor("defaultValue")
    Object exile$defaultValue();
}
