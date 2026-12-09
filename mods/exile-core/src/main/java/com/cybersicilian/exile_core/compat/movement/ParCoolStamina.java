package com.cybersicilian.exile_core.compat.movement;

import com.alrex.parcool.api.action.StaminaConsumption;
import com.alrex.parcool.api.stamina.AbstractLocalStamina;
import com.alrex.parcool.api.stamina.RegisterParCoolStaminaTypeEvent;
import com.alrex.parcool.api.stamina.StaminaTypeEntry;
import com.alrex.parcool.common.Parkourability;
import com.alrex.parcool.common.action.ParCoolActions;
import com.alrex.parcool.common.action.impl.HangOn;
import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.skills.ExileSkills;
import com.cybersicilian.exile_core.skills.FightSync;
import com.cybersicilian.exile_core.stamina.Stamina;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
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
        if (amount > 0.0 && Double.isFinite(amount) && !freeHang(amount)) owed += amount;
    }

    /**
     * Agility's Ledge Hang: each tick held on a ledge (ParCool's hang_on) costs nothing. Only hang_on's own per-tick
     * cost is waived; a climb or jump started from the hang still pays.
     */
    private boolean freeHang(double amount) {
        Parkourability parkour = Parkourability.get(owner);
        if (parkour == null) return false;
        HangOn hang = parkour.get(ParCoolActions.HANG_ON);
        if (hang == null || !hang.isDoing()
                || amount != parkour.getCost(ParCoolActions.HANG_ON, StaminaConsumption.Type.WORKING)) return false;
        return owner instanceof ServerPlayer sp ? ExileSkills.has(sp, Stamina.LEDGE_HANG) : FightSync.clientHas(Stamina.LEDGE_HANG);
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
