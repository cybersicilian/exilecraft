package io.github.stainlessstasis.satiscraftory.menu.miner;

import io.github.stainlessstasis.manifold.util.Scheduler;
import io.github.stainlessstasis.manifold.factory.FactoryNetwork;
import io.github.stainlessstasis.manifold.factory_component.producer.Producer;
import io.github.stainlessstasis.manifold.menu.ProgressBar;
import io.github.stainlessstasis.manifold.menu.SingleSlotMenu;
import io.github.stainlessstasis.satiscraftory.factory_component.miner.MinerBlockEntity;
import io.github.stainlessstasis.satiscraftory.registry.SCMenus;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.SimpleContainerData;
import org.jetbrains.annotations.NotNull;

import java.util.List;
import java.util.function.Predicate;

public class MinerMenu extends SingleSlotMenu implements ProgressBar {
    public static final int DATA_PROGRESS = 0;
    public static final int DATA_DURATION = 1;
    public static final int DATA_FLAGS    = 2;
    public static final int DATA_CHOSEN   = 3;
    public static final int DATA_SIZE     = 4;
    public static final int FLAG_ACTIVE   = 1;
    public static final int FLAG_POWERED  = 2;

    private final Producer producer;
    private final double powerDemandW;
    /** The panel's sample windows, in order (#1271); a button id is an index into these. */
    private final List<OreSample> samples;
    /** Server side: picks a kind on the miner, true when the ground offers it. The client's does nothing. */
    private final Predicate<String> chooser;

    /**
     * Clientside dummy constructor
     */
    public MinerMenu(
            int containerId, Inventory playerInventory, Producer dummyProducer, double powerDemandW,
            int slotX, int slotY, int playerInvX, int playerInvY, List<OreSample> samples
    ) {
        this(
                containerId, playerInventory, dummyProducer, powerDemandW,
                slotX, slotY, playerInvX, playerInvY,
                ContainerLevelAccess.NULL, dataNoneChosen(), samples, kind -> false
        );
    }

    private static SimpleContainerData dataNoneChosen() {
        SimpleContainerData data = new SimpleContainerData(DATA_SIZE);
        data.set(DATA_CHOSEN, -1);
        return data;
    }

    public static MinerMenu fromNetwork(int containerId, Inventory playerInventory, RegistryFriendlyByteBuf buf) {
        ResourceLocation itemId = buf.readResourceLocation();
        long intervalTicks = buf.readVarLong();
        double powerDemandW = buf.readDouble();

        int slotX = buf.readVarInt();
        int slotY = buf.readVarInt();
        int playerInvX = buf.readVarInt();
        int playerInvY = buf.readVarInt();
        List<OreSample> samples = OreSample.LIST_CODEC.decode(buf);

        Producer dummyProducer = Producer.restore(
                itemId, intervalTicks, FactoryNetwork.NO_OP_PORT,
                new Scheduler(), false, 0, 0, false, -1
        );

        return new MinerMenu(containerId, playerInventory, dummyProducer, powerDemandW,
                slotX, slotY, playerInvX, playerInvY, samples);
    }

    public MinerMenu(
            int containerId, Inventory playerInventory, Producer producer, double powerDemandW,
            int slotX, int slotY, int playerInvX, int playerInvY,
            ContainerLevelAccess access, ContainerData serverData,
            List<OreSample> samples, Predicate<String> chooser
    ) {
        super(
                SCMenus.MINER.get(), containerId, playerInventory,
                new MinerOutputSlot(producer, slotX, slotY),
                playerInvX, playerInvY, access, serverData, DATA_SIZE
        );
        this.producer = producer;
        this.powerDemandW = powerDemandW;
        this.samples = List.copyOf(samples);
        this.chooser = chooser;
    }

    /** A click on a sample window or the selector knob: button {@code id} picks sample {@code id}'s kind. */
    @Override
    public boolean clickMenuButton(@NotNull Player player, int id) {
        if (id < 0 || id >= samples.size() || !samples.get(id).minable()) return false;
        return chooser.test(samples.get(id).kind());
    }

    public List<OreSample> getSamples() {
        return samples;
    }

    /** The sample window of the kind being mined, -1 for none. */
    public int getChosenIndex() {
        return data.get(DATA_CHOSEN);
    }

    @Override
    public boolean stillValid(@NotNull Player player) {
        return super.stillValid(player) && access.evaluate(
                (level, pos) -> level.getBlockEntity(pos) instanceof MinerBlockEntity,
                true
        );
    }

    public int getProductionProgressTicks() {
        return data.get(DATA_PROGRESS);
    }
    public int getIntervalTicks() {
        return data.get(DATA_DURATION);
    }
    public boolean isActive() {
        return (data.get(DATA_FLAGS) & FLAG_ACTIVE) != 0;
    }
    public boolean isPowered() {
        return (data.get(DATA_FLAGS) & FLAG_POWERED) != 0;
    }

    @Override
    public float getProgressFraction() {
        int duration = getIntervalTicks();
        if (!isActive() || duration <= 0) return 0f;
        return (float) getProductionProgressTicks() / duration;
    }

    public double getCurrentPowerConsumptionW() {
        return isPowered() ? powerDemandW : 0d;
    }
    public double getRatedPowerConsumptionW() {
        return powerDemandW;
    }

    public Producer getProducer() {
        return producer;
    }
}