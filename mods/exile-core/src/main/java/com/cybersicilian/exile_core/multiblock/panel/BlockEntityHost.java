package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A panel host over one block entity (#2556): a ladder station, a workshop room's hub, or another mod's machine block
 * (IE's kept machines, #2588). The panel's saved state ({@link PanelHost#data()}: settings, record) lives in a block
 * entity attachment, so no block entity needs a field of its own for it and a foreign one can host a panel untouched.
 * The attachment is saved with the block entity, not synced: these hosts draw no plate yet.
 */
public abstract class BlockEntityHost<B extends BlockEntity> implements MachineHost {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    /** The panel's state on a block entity; an empty tag is not saved. */
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("machine_panel",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC, t -> !t.isEmpty()).build());

    protected final B be;

    protected BlockEntityHost(B be) { this.be = be; }

    static void register(IEventBus modBus) { ATTACHMENTS.register(modBus); }

    /** The panel state of any block entity, for counting its output or reading a setting where no host is made. */
    public static PanelHost store(BlockEntity be) {
        return new PanelHost() {
            @Override public Level level() { return be.getLevel(); }

            @Override public BlockPos controllerPos() { return be.getBlockPos(); }

            @Override public CompoundTag data() { return be.getData(DATA); }

            @Override public void changed() { be.setChanged(); }
        };
    }

    @Override
    public Level level() { return be.getLevel(); }

    @Override
    public BlockPos controllerPos() { return be.getBlockPos(); }

    @Override
    public CompoundTag data() { return be.getData(DATA); }

    @Override
    public void changed() { be.setChanged(); }
}
