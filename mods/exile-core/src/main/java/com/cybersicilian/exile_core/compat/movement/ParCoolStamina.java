package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.stamina.AbstractLocalStamina;
import com.alrex.parcool.api.stamina.RegisterParCoolStaminaTypeEvent;
import com.alrex.parcool.api.stamina.StaminaTypeEntry;
import com.cybersicilian.exile_core.ExileCore;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.ModList;

/**
 * ParCool's stamina type {@code exile_core:stamina}: ParCool's moves spend from Exile Core's meter
 * ({@link SharedWheel}), so the Agility discount and the Ledger's STAMINA picks reach parkour too. The pack selects it
 * in parcool-server.toml. ParCool's stamina lives on the client, so costs are summed each tick and sent to the server,
 * as ParCool's own Epic Fight bridge does. ParCool's HUD and exhaustion slowness are off: Exile's bar and its
 * run-dry rule already do that job.
 */
public final class ParCoolStamina extends AbstractLocalStamina {
    public static final ResourceLocation ID = ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "stamina");

    private final SharedWheel.Latch latch = new SharedWheel.Latch();
    private double owed;
    private double lastValue = -1.0;
    private boolean lastDepleted;

    public ParCoolStamina(Player owner) { super(owner); }

    /**
     * ParCool posts its stamina-type event on its own mod bus from its constructor, then freezes the registry, so Exile
     * Core must be constructed first (ordering BEFORE parcool in neoforge.mods.toml) and listen on ParCool's bus.
     */
    public static void init(IEventBus exileBus) {
        SharedWheel.registerPayload(exileBus);
        ModList.get().getModContainerById("parcool").map(ModContainer::getEventBus).ifPresent(bus ->
                bus.addListener((RegisterParCoolStaminaTypeEvent e) -> e.register(
                        new StaminaTypeEntry<>(ID, "Exile Core", (player, previous) -> new ParCoolStamina(player)))));
    }

    @Override
    public void setValue(double value) {}

    @Override
    public void consume(double amount) {
        if (amount > 0.0 && Double.isFinite(amount)) owed += amount;
    }

    @Override
    public void recover(double amount) {}

    @Override
    public double max() { return SharedWheel.max(owner); }

    @Override
    public double value() { return SharedWheel.value(owner); }

    @Override
    public boolean isExhausted() { return latch.depleted(); }

    @Override
    public boolean imposePenalty() { return false; }

    @Override
    public boolean showHud() { return false; }

    @Override
    public void tick() {
        if (owed > 0.0) {
            SharedWheel.spend(owner, owed);
            owed = 0.0;
        }
        double value = value();
        boolean depleted = latch.update(owner);
        if (Math.abs(value - lastValue) >= 1.0 / SharedWheel.SCALE || depleted != lastDepleted) {
            lastValue = value;
            lastDepleted = depleted;
            setDirty();
        }
    }
}
