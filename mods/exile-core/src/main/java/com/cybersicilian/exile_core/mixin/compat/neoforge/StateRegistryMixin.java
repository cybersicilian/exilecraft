package com.cybersicilian.exile_core.mixin.compat.neoforge;

import com.cybersicilian.exile_core.client.perf.ClientStateId;
import net.minecraft.core.IdMapper;
import net.neoforged.neoforge.registries.GameData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * NeoForge 21.1.267 appends every possible state in registry order on bake. Keep its exact
 * forward list for packets, iteration and validation, without hashing millions of identities.
 * Only this private singleton can write the hints. Other IdMappers still own their own maps.
 */
@Mixin(targets = "net.neoforged.neoforge.registries.NeoForgeRegistryCallbacks$BlockCallbacks$ClearableObjectIntIdentityMap",
        remap = false)
abstract class StateRegistryMixin<T> extends IdMapper<T> {
    @Unique private boolean exile$useMap;
    @Unique private int exile$distinct;

    @Override public int getId(T state) {
        if (exile$useMap) return super.getId(state);
        if (!(state instanceof ClientStateId indexed)) return -1;
        int id = indexed.exile$stateId();
        // A cleared or reordered registry must never accept a stale ID, even in range.
        return id >= 0 && byId(id) == state ? id : -1;
    }

    @Override public void addMapping(T state, int id) {
        if (!exile$useMap) {
            if (id == idToT.size() && state instanceof ClientStateId indexed
                    && (id != 0 || (Object) this == GameData.getBlockStateIDMap())) {
                if (getId(state) < 0) exile$distinct++;
                idToT.add(state);
                indexed.exile$setStateId(id);
                nextId = id + 1;
                return;
            }
            // Non-append writes can leave an old reverse mapping even after replacing
            // its forward slot. Restore the original map before the first such write.
            for (int i = 0; i < idToT.size(); i++) tToId.put(idToT.get(i), i);
            exile$useMap = true;
        }
        super.addMapping(state, id);
    }

    @Override public int size() {
        return exile$useMap ? super.size() : exile$distinct;
    }

    @Inject(method = "clear", at = @At("RETURN"), require = 1)
    private void exile$reset(CallbackInfo ci) {
        exile$distinct = 0;
        exile$useMap = false;
    }
}
