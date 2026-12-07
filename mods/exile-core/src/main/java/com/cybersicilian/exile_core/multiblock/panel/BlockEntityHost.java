package com.cybersicilian.exile_core.multiblock.panel;

import com.cybersicilian.exile_core.ExileCore;
import java.util.List;
import java.util.Optional;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.attachment.AttachmentSyncHandler;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.attachment.IAttachmentHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * A panel host over one block entity (#2556): a ladder station, a workshop room's hub, or another mod's machine block
 * (IE's kept machines, #2588). The panel's saved state ({@link PanelHost#data()}: settings, record) lives in a block
 * entity attachment, so no block entity needs a field of its own for it and a foreign one can host a panel untouched.
 * The attachment is saved with the block entity, not synced. A host that names a plate ({@link #plateAt}, IE's kept
 * furnaces, #2588) keeps it in a second attachment, {@link #PLATE}, synced to clients near it and never saved: it is
 * read again as the host loads and ticks ({@link BlockPlates}).
 */
public abstract class BlockEntityHost<B extends BlockEntity> implements MachineHost {
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.ATTACHMENT_TYPES, ExileCore.MODID);
    /** The panel's state on a block entity; an empty tag is not saved. */
    public static final Supplier<AttachmentType<CompoundTag>> DATA = ATTACHMENTS.register("machine_panel",
            () -> AttachmentType.builder(() -> new CompoundTag()).serialize(CompoundTag.CODEC, t -> !t.isEmpty()).build());
    /**
     * The plate a host shows in the world (#2588): {@link MachinePlates.Plate} as a tag, synced to every client that has
     * the block entity, so the plate is drawn with no packet of its own; not saved. A client that reads one notes the
     * block entity for the plate renderer ({@link BlockPlates#seen}).
     */
    public static final Supplier<AttachmentType<CompoundTag>> PLATE = ATTACHMENTS.register("machine_plate",
            () -> AttachmentType.builder(() -> new CompoundTag()).sync(new AttachmentSyncHandler<CompoundTag>() {
                @Override
                public void write(RegistryFriendlyByteBuf buf, CompoundTag plate, boolean initialSync) {
                    ByteBufCodecs.COMPOUND_TAG.encode(buf, plate);
                }

                @Override
                public CompoundTag read(IAttachmentHolder holder, RegistryFriendlyByteBuf buf, CompoundTag previous) {
                    CompoundTag plate = ByteBufCodecs.COMPOUND_TAG.decode(buf);
                    if (holder instanceof BlockEntity be) BlockPlates.seen(be);
                    return plate;
                }
            }).build());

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

    /**
     * Where this host's plate stands (#2588): its cell as an offset from the block entity and the face it shows on.
     * None by default (a station's slate and the kitchen's plate are drawn by their blocks).
     */
    protected Optional<BlockPlates.Placing> plateAt() { return Optional.empty(); }

    /** Reads the plate again into {@link #PLATE}, syncing it when it changed; a host with no plate is left as it is. */
    @Override
    public void refreshPlate() {
        Optional<BlockPlates.Placing> at = plateAt();
        if (at.isEmpty() && !be.hasData(PLATE)) return;
        List<MachinePanel.Gauge> gauges = at.isPresent() ? gauges() : List.of();
        BlockPlates.refresh(be, at.map(p -> p.plate(era(), gauges)));
    }
}
