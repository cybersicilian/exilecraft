package com.cybersicilian.exile_core.smelting;

import com.cybersicilian.exile_core.multiblock.form.ThermalFlow;
import com.cybersicilian.exile.rules.pottery.BlastRules;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.alchemy.AlchemyRegistry;
import com.cybersicilian.exile_core.multiblock.form.FormBehaviours;
import com.cybersicilian.exile_core.multiblock.form.FormedBehaviour;
import com.cybersicilian.exile_core.multiblock.form.FormedGlow;
import com.cybersicilian.exile_core.multiblock.form.FormedMachine;
import com.cybersicilian.exile_core.multiblock.form.KeptUse;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanel;
import com.cybersicilian.exile_core.multiblock.panel.MachinePanelSource;
import com.cybersicilian.exile_core.multiblock.panel.MachineSettings;
import java.util.List;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * The formed bloomery, Exile Core's blast furnace (#2306, docs/multiblocks.md): {@code exile_core:bloomery_<h>} from
 * tools/multiblocks/gen_kiln_bloomery.py. The hearth is kept as the taphole, so it smelts, heats and taps as it always
 * did; the other parts hand their verb to it. The bellows ring (the shaft's lowest walls) takes the bellows; the throat
 * (its top ring) takes the charge, ore or fuel, as if dropped down the shaft. The rest of the shaft is frame, drawn as
 * its own bricks, which glow while it works ({@link FormedGlow}); the charge is drawn sinking down the shaft
 * ({@code smelting/client/BloomeryShaftDressing}). Tested by {@code BloomeryFormGameTest}.
 *
 * <p>Panel (#2582): the bellows ring's front wall is the {@code plate} part. It carries the plate (heat, fuel and
 * charge, {@link BloomeryPanel}) and still takes the bellows. Hold, or the redstone rule, shuts the tuyere: no blast,
 * and chutes and funnels stop. The Record counts the metal the hearth makes.
 */
@EventBusSubscriber(modid = ExileCore.MODID, bus = EventBusSubscriber.Bus.MOD)
public final class BloomeryForm implements FormedBehaviour, MachinePanelSource {
    // The kept handler performs the live recipe check during insertion.
    @Override public boolean acceptsFeed(FormedMachine machine,ItemStack stack) {
        return true;
    }


    public static final String TAPHOLE = "taphole", BELLOWS = "bellows", THROAT = "throat", PLATE = "plate";
    /** Minimum time between ordinary display measurements. The tuyere follows settings each tick. */
    static final int CHECK_TICKS = 4;

    @SubscribeEvent
    public static void setup(FMLCommonSetupEvent e) {
        BloomeryForm behaviour = new BloomeryForm();
        for (int h = BlastRules.MIN_HEIGHT; h <= BlastRules.MAX_HEIGHT; h++) {
            ResourceLocation id = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "bloomery_" + h);
            FormBehaviours.register(id, behaviour);
            FormedGlow.register(id);   // the shaft's bricks glow while the hearth heats
        }
    }

    @Override
    public ItemInteractionResult use(FormedMachine machine, String part, Player player, InteractionHand hand, ItemStack stack,
                                     BlockHitResult hit) {
        boolean bellows = stack.is(AlchemyRegistry.BELLOWS.get());
        boolean passes = switch (part) {
            case BELLOWS, PLATE -> !bellows;
            case THROAT -> bellows || stack.isEmpty();
            default -> true;
        };
        // The hearth itself passes anything that isn't a charge, so you can still build against the shaft.
        return passes ? ItemInteractionResult.PASS_TO_DEFAULT_BLOCK_INTERACTION
                : KeptUse.item(machine, TAPHOLE, player, hand, stack, hit);
    }

    @Override
    public boolean ticks() { return true; }

    @Override
    public void serverTick(FormedMachine machine) {
        if (KeptUse.pos(machine,TAPHOLE).filter(machine.level()::hasChunkAt).isEmpty()) {
            ThermalFlow.missing(machine);
            return;
        }
        var kept = BloomeryPanel.hearth(machine);
        if (kept.isEmpty()) {
            ThermalFlow.missing(machine);
            return;
        }
        var hearth = kept.get();
        boolean toggle = hearth.shut(!MachineSettings.running(machine));
        long tick = machine.level().getGameTime() + machine.controllerPos().asLong();
        if (toggle || Math.floorMod(tick,CHECK_TICKS)==0) sample(machine,hearth);
    }

    private static void sample(FormedMachine m, BlastFurnaceBlockEntity h) {
        int count = h.chargeCount();
        boolean ready = h.height() >= BlastRules.MIN_HEIGHT;
        boolean work = ready && count>0 && !h.shut() && !h.refused() && BlastRules.smelting(h.celsius());
        var q = new CompoundTag();
        q.putString("kind","bloomery");
        q.putBoolean("lit",h.blowingNow());
        q.putBoolean("held",h.shut());
        q.putBoolean("smelting",work);
        q.putInt("height",h.height());
        q.putInt("parallel",BlastRules.parallel(h.height()));
        q.putInt("capacity",h.chargeRoom());
        q.putInt("count",count);
        q.putInt("metal",h.metal().stream().mapToInt(ItemStack::getCount).sum());
        q.putInt("fuel",h.fuel());
        q.putInt("blast",h.blast());
        q.putDouble("celsius",h.celsius());
        q.putInt("period",h.duration());
        q.putInt("work",h.workDone());
        q.putString("status", !ready ? "broken" : h.shut() ? "held" : h.refused() ? "wrong"
                : work ? "smelting" : h.blowingNow() ? "heating" : count==0 ? "empty"
                : h.fuel()<=0 ? "fuel" : "air");
        ThermalFlow.read(m,h,q);
    }

    @Override
    public void unforming(FormedMachine machine) {
        BloomeryPanel.hearth(machine).ifPresent(hearth -> hearth.shut(false));   // unformed, the hearth blows by hand again
    }

    // ---- Panel and plate (#2582; BloomeryPanel) -----------------------------------------------------------------

    @Override
    public List<MachinePanel.Gauge> gauges(FormedMachine machine) { return BloomeryPanel.gauges(machine); }

    @Override
    public MachinePanel.State state(FormedMachine machine) { return BloomeryPanel.state(machine); }

    @Override
    public MachinePanel.Flow flow(FormedMachine machine) { return BloomeryPanel.flow(machine); }

    @Override
    public MachinePanel.Recipe recipe(FormedMachine machine) { return BloomeryPanel.recipe(machine); }

    @Override
    public List<MachineSettings.Def> settings() { return BloomeryPanel.SETTINGS; }

    @Override
    public boolean act(FormedMachine machine, ServerPlayer player, String action, String arg, int value) {
        return BloomeryPanel.act(machine, player, action, arg, value);
    }
}
