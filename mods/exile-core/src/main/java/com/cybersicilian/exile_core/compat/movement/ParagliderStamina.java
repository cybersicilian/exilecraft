package com.cybersicilian.exile_core.compat.movement;

import net.minecraft.client.player.LocalPlayer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.api.distmarker.OnlyIn;
import tictim.paraglider.api.plugin.ParagliderPlugin;
import tictim.paraglider.api.stamina.Stamina;
import tictim.paraglider.api.stamina.StaminaFactory;
import tictim.paraglider.api.stamina.StaminaPlugin;

/**
 * Paraglider's stamina is Exile Core's meter ({@link SharedWheel}). Paraglider finds this class by its annotation, so
 * it loads only with Paraglider. Its own wheel is hidden: Exile's bar is the one the player watches. Paraglider still
 * runs its default logic, which takes stamina while gliding or riding an updraft; here that becomes a spend on the
 * server. Exile's meter regenerates on its own, so a give is refused, and Paraglider's sync is never needed.
 * <p>Stamina Vessels from the Goddess Statue grow the bar through {@link ParagliderVessels} (levels raise no stat).
 */
@ParagliderPlugin
public final class ParagliderStamina implements StaminaPlugin {
    public ParagliderStamina() {}

    @Override
    public StaminaFactory getStaminaFactory() {
        return new StaminaFactory() {
            @Override
            public Stamina createServerInstance(ServerPlayer player) { return new Wheel(player); }

            @Override
            public Stamina createRemoteInstance(Player player) { return new Wheel(player); }

            // Paraglider's own declaration is client-only too: unmarked, the server loads LocalPlayer to check this
            // class and Paraglider fails to construct on a dedicated server.
            @Override
            @OnlyIn(Dist.CLIENT)
            public Stamina createLocalClientInstance(LocalPlayer player) { return new Wheel(player); }
        };
    }

    @Override
    public boolean removeStaminaWheel() { return true; }

    /** One player's view of the shared wheel. Remote players (others on this client) read as full. */
    private static final class Wheel implements Stamina {
        private final Player player;
        private final SharedWheel.Latch latch = new SharedWheel.Latch();

        Wheel(Player player) { this.player = player; }

        private boolean mine() {
            return !player.level().isClientSide || player.isLocalPlayer();
        }

        @Override
        public double stamina() { return mine() ? SharedWheel.value(player) : maxStamina(); }

        @Override
        public void setStamina(double stamina, boolean dontMarkDirty) {}

        @Override
        public double maxStamina() { return SharedWheel.max(player); }

        @Override
        public double extraStamina() { return 0.0; }

        @Override
        public void setExtraStamina(double extraStamina, boolean dontMarkDirty) {}

        @Override
        public boolean isDepleted() { return mine() && latch.update(player); }

        @Override
        public void setDepleted(boolean depleted, boolean dontMarkDirty) {}

        @Override
        public boolean isDirty() { return false; }

        @Override
        public void setDirty(boolean dirty) {}

        @Override
        public double giveStamina(double amount, boolean simulate, boolean dontMarkDirty) { return 0.0; }

        @Override
        public double takeStamina(double amount, boolean simulate, boolean ignoreDepletion, boolean takeBase,
                                  boolean takeExtra, boolean dontMarkDirty) {
            if (!(amount > 0.0) || !takeBase || !mine()) return 0.0;
            if (!ignoreDepletion && isDepleted()) return 0.0;
            double taken = Math.min(amount, stamina());
            if (!simulate && player instanceof ServerPlayer sp
                    && !com.cybersicilian.exile_core.skills.GlidePerks.drafting(sp)) SharedWheel.spend(player, amount);
            return taken;
        }

        @Override
        public boolean renderStaminaWheel() { return false; }
    }
}
