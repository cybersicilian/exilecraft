package com.cybersicilian.exile_frontier.reach;

import com.cybersicilian.exile_core.character.Characters;
import com.cybersicilian.exile_core.multiblock.form.FormedMasterBlockEntity;
import com.cybersicilian.exile_core.multiblock.form.FormedParts;
import com.cybersicilian.exile_core.multiblock.form.FormedService;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import com.cybersicilian.exile_core.multiblock.works.WorksIndex;
import com.cybersicilian.exile_core.world.LoadedBlockGrid;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import static com.cybersicilian.exile_frontier.ExileFrontier.MOD_ID;

/** Commissioning extends the paid frame. Its stock, shaft and controls retain their ordinary behaviour. */
enum ReachWorks implements FormedService {
    GROUND("storm_ground", "surge_arrester", "fulgurium", 4, StormBank.CAPACITY),
    MILL("escapement_mill", "governor_axle", "tensium", 4, 256_000),
    TEMPER("starfire_temper", "quench_cam", "pyrrhium", 4, 1_000_000),
    VEIL("prism_veil", "prism_socket", "prismium", 8, 400_000);

    private static final String STATE = "exile_frontier:works";
    final ResourceLocation id;
    final Item module;
    final Item dust;
    final int maxTier;
    final int capacity;

    ReachWorks(String name, String module, String material, int maxTier, int capacity) {
        id = ResourceLocation.parse("exile_core:" + name + "_works");
        this.module = item("exile_core:tuned_" + module);
        this.dust = item("exile_core:" + material + "_dust");
        this.maxTier = maxTier;
        this.capacity = capacity;
    }

    @EventBusSubscriber(modid = MOD_ID, bus = EventBusSubscriber.Bus.MOD)
    public static final class Setup {
        @SubscribeEvent
        public static void setup(FMLCommonSetupEvent event) {
            event.enqueueWork(() -> {
                for (var works : values()) FormedService.register(works.id, works);
            });
        }
    }

    static Item item(String id) {
        return BuiltInRegistries.ITEM.get(ResourceLocation.parse(id));
    }

    boolean matches(FormedMasterBlockEntity master) {
        return id.equals(master.definition());
    }

    static ReachWorks kind(FormedMasterBlockEntity master) {
        return FormedService.of(master).orElse(null) instanceof ReachWorks works ? works : null;
    }

    static CompoundTag state(FormedMasterBlockEntity master) {
        return master.data().getCompound(STATE);
    }

    static GlobalPos at(FormedMasterBlockEntity master) {
        return GlobalPos.of(master.level().dimension(), master.controllerPos());
    }

    static GlobalPos location(CompoundTag tag, String key) {
        return tag.contains(key) ? GlobalPos.CODEC.parse(NbtOps.INSTANCE, tag.get(key)).result().orElse(null) : null;
    }

    static void locate(CompoundTag tag, String key, GlobalPos pos) {
        tag.put(key, GlobalPos.CODEC.encodeStart(NbtOps.INSTANCE, pos).getOrThrow());
    }

    static boolean ready(ServerLevel level, GlobalPos pos) {
        return pos != null && level != null && LoadedBlockGrid.ready(level, pos.pos())
                && level.shouldTickBlocksAt(pos.pos());
    }

    static FormedMasterBlockEntity resolve(MinecraftServer server, CompoundTag link) {
        var pos = location(link, "at");
        if (pos == null || !link.hasUUID("id")) return null;
        var level = server.getLevel(pos.dimension());
        if (!ready(level, pos)) return null;
        var master = FormedParts.loadedMaster(level, pos.pos()).orElse(null);
        if (master == null || !master.controllerPos().equals(pos.pos())) return null;
        var state = state(master);
        return state.hasUUID("id") && state.getUUID("id").equals(link.getUUID("id")) ? master : null;
    }

    static CompoundTag reference(FormedMasterBlockEntity master) {
        var link = new CompoundTag();
        locate(link, "at", at(master));
        link.putUUID("id", state(master).getUUID("id"));
        return link;
    }

    static boolean owned(ServerPlayer player, FormedMasterBlockEntity master) {
        var owner = Characters.id(player);
        var data = state(master);
        return (!data.hasUUID("owner") || data.getUUID("owner").equals(owner))
                && WorksIndex.get(player.server).owner(at(master)).map(owner::equals).orElse(true);
    }

    static boolean active(FormedMasterBlockEntity master) {
        return master != null && state(master).getInt("tier") > 0 && MachineSettings.running(master);
    }

    int tier(FormedMasterBlockEntity master) {
        return Math.clamp(state(master).getInt("tier"), 0, maxTier);
    }

    static void tell(ServerPlayer player, String message) {
        player.displayClientMessage(Component.literal(message), true);
    }

    void install(ServerPlayer player, FormedMasterBlockEntity master) {
        var data = state(master);
        int tier = tier(master);
        if (tier >= maxTier) {
            tell(player, "All modules fitted.");
            return;
        }
        if (this == GROUND && Reach.of(master.level()).orElse(null) != Reach.STRIKEFIELDS
                || this == VEIL && Reach.of(master.level()).orElse(null) != Reach.LONG_NOON) {
            tell(player, this == GROUND ? "Install the bank in the Strikefields." : "Install the optics in the Long Noon.");
            return;
        }
        var stock = player.getOffhandItem();
        if (!stock.is(dust) || stock.getCount() < 8) {
            tell(player, "Hold 8 " + dust.getDescription().getString() + " in your off hand.");
            return;
        }
        if (tier == 0) {
            data.putUUID("id", UUID.randomUUID());
            data.putUUID("owner", Characters.id(player));
            master.data().put(STATE, data);
        }
        player.getMainHandItem().consume(1, player);
        stock.consume(8, player);
        data.putInt("tier", tier + 1);
        if (this == VEIL) FreightRecovery.restore(master);
        master.changed();
        describe(player, master);
    }

    void describe(ServerPlayer player, FormedMasterBlockEntity master) {
        var data = state(master);
        int tier = tier(master);
        if (tier == 0) {
            tell(player, "Fit " + module.getDescription().getString() + " with 8 " + dust.getDescription().getString() + " off hand.");
            return;
        }
        String units = this == MILL ? " RPM-ticks" : " FE";
        String label = switch (this) {
            case GROUND -> "Lines " + data.getList("lines", 10).size() + "/" + tier * 4;
            case MILL -> "Governors " + data.getList("governors", 10).size() + "/" + (tier * 16) + " · " + (data.getBoolean("order") ? "Lens order" : "Grinding");
            case TEMPER -> "Molds " + tier * 64;
            case VEIL -> "Links " + data.getList("routes", 10).size() + "/" + tier + (data.getBoolean("inscribe") ? " · Inscriber on" : "");
        };
        tell(player, label + " · " + data.getInt("fe") + "/" + tier * capacity + units
                + " · " + data.getString("status"));
    }

    static BarrelBlockEntity stock(FormedMasterBlockEntity master) {
        var pos = location(state(master), "stock");
        if (!(master.level() instanceof ServerLevel level) || !ready(level, pos)
                || !pos.dimension().equals(level.dimension()) || !pos.pos().closerThan(master.controllerPos(), 17)) return null;
        return level.getBlockEntity(pos.pos()) instanceof BarrelBlockEntity barrel && !barrel.isRemoved() ? barrel : null;
    }

    static int charge(FormedMasterBlockEntity master, int offered) {
        var works = kind(master);
        if (works == null || !active(master)) return 0;
        var data = state(master);
        int accepted = Math.clamp(offered, 0, Math.max(0, works.capacity * works.tier(master) - data.getInt("fe")));
        if (accepted > 0) {
            data.putInt("fe", data.getInt("fe") + accepted);
            master.setChanged();
        }
        return accepted;
    }

    @Override public boolean wantsRotation(FormedMasterBlockEntity master) {
        return this == MILL && tier(master) > 0 && state(master).getInt("fe") < capacity * tier(master);
    }

    @Override public int wind(FormedMasterBlockEntity master, int rpm) {
        return charge(master, rpm);
    }

    @Override public void tick(FormedMasterBlockEntity master) {
        if (tier(master) == 0 || !(master.level() instanceof ServerLevel level)) return;
        if (level.getGameTime() % (this == GROUND ? 1 : 20) != 0 || !active(master)) return;
        switch (this) {
            case GROUND -> StormLines.distribute(master, level);
            case TEMPER -> ReachBatches.run(master, this, level);
            case MILL -> {
                Governors.pulse(master, level);
                ReachBatches.run(master, this, level);
            }
            case VEIL -> {
                PrismFreight.run(master, level);
                ReachBatches.feedInscriber(master, level);
            }
        }
    }

    @Override public void remove(FormedMasterBlockEntity master) {
        int tier = tier(master);
        if (this == VEIL && tier > 0) PrismFreight.recover(master);
        if (tier > 0) net.minecraft.world.Containers.dropItemStack(master.level(), master.controllerPos().getX(),
                master.controllerPos().getY(), master.controllerPos().getZ(), new ItemStack(module, tier));
    }
}
