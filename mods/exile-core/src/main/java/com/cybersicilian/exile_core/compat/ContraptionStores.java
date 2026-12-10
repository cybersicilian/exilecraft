package com.cybersicilian.exile_core.compat;

import com.cybersicilian.exile_core.storage.ItemsOnlyHandler;
import com.cybersicilian.exile_core.storage.PackAnimals;
import com.cybersicilian.exile_core.storage.StorageRules;
import com.simibubi.create.content.contraptions.AbstractContraptionEntity;
import com.simibubi.create.content.contraptions.Contraption;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate.StructureBlockInfo;
import net.neoforged.neoforge.items.IItemHandler;
import net.neoforged.neoforge.items.IItemHandlerModifiable;
import net.neoforged.neoforge.items.wrapper.CombinedInvWrapper;

/**
 * A Create contraption's storage is mobile storage (#73, in place of Create Contraption Terminals and the Tom's Simple
 * Storage network it needed). Every chest, barrel and vault mounted on a contraption standing in a box counts there,
 * like a pack animal's packs ({@link PackAnimals}): the nearby panel (take, search, stack to nearby), craft from
 * nearby, porters, towns and anything else on {@code StockpileAccess} reach it, whether the contraption is moving or
 * parked, so riding a train puts its cargo in your nearby sheet with no terminal to place or open.
 *
 * <p>The chest rule rides along: a mounted store whose block is {@code #exile_core:items_only} refuses placeable blocks
 * ({@link ItemsOnlyHandler}). Docked storage reaches AE2 through Create's own portable storage interface and an ME
 * storage bus, so no AE2 code is needed here.
 */
final class ContraptionStores {
    private ContraptionStores() {}

    static void init() {
        PackAnimals.addSource((level, box, out) -> {
            for (AbstractContraptionEntity entity : level.getEntitiesOfClass(AbstractContraptionEntity.class, box, e -> e.isAlive())) {
                IItemHandler handler = handler(entity.getContraption());
                if (handler != null) out.add(new PackAnimals.MobileStorage(entity, handler));
            }
        });
    }

    /** The contraption's mounted item stores as one handler, or null when it carries none (or is still assembling). */
    @Nullable
    static IItemHandler handler(@Nullable Contraption contraption) {
        if (contraption == null) return null;
        List<IItemHandlerModifiable> parts = new ArrayList<>();
        try {
            contraption.getStorage().getAllItemStorages().forEach((pos, store) -> {
                StructureBlockInfo info = contraption.getBlocks().get(pos);
                parts.add(info != null && info.state().is(StorageRules.ITEMS_ONLY) ? new ItemsOnlyHandler(store) : store);
            });
        } catch (IllegalStateException notReady) {   // MountedStorageManager before initialize()
            return null;
        }
        return parts.isEmpty() ? null : new CombinedInvWrapper(parts.toArray(IItemHandlerModifiable[]::new));
    }
}
