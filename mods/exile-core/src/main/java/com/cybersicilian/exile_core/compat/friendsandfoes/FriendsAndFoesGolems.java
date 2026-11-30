package com.cybersicilian.exile_core.compat.friendsandfoes;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.automata.AutomataWork;
import com.cybersicilian.exile_core.automata.GolemBody;
import com.faboslav.friendsandfoes.common.entity.CopperGolemEntity;
import com.faboslav.friendsandfoes.common.entity.TuffGolemEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.block.WeatheringCopper.WeatherState;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;

/**
 * Friends&amp;Foes' two golems as automata (Ian, 2026-11-29). The tuff golem is the stone carrier: its post becomes its
 * home (where it goes back to sleep), and what it carries shows in its hands. The copper golem is the presser: while
 * its cell has charge it doesn't weather (a scraped golem stays bright; a statue stays a statue until lightning). Their
 * duties come from the entity tags {@code #exile_core:automata/carry} and {@code /press}; this class only supplies the
 * bodies. Loaded only with Friends&amp;Foes (compileOnly; ExileCompat checks the mod is there).
 */
public final class FriendsAndFoesGolems {
    public static final String MODID = "friendsandfoes";
    /** Persistent data: the weathering stage a powered copper golem is held at, and when it was last held. */
    static final String HOLD = "exile_core:copper_hold", HOLD_AT = "exile_core:copper_hold_at";

    private FriendsAndFoesGolems() {}

    public static void init(IEventBus modBus) {
        modBus.addListener((FMLCommonSetupEvent e) -> e.enqueueWork(() -> {
            register("tuff_golem", TUFF);
            register("copper_golem", COPPER);
        }));
    }

    private static void register(String path, GolemBody body) {
        BuiltInRegistries.ENTITY_TYPE.getOptional(ResourceLocation.fromNamespaceAndPath(MODID, path))
                .ifPresentOrElse(t -> GolemBody.register(t, body),
                        () -> ExileCore.LOGGER.warn("Friends&Foes has no {}; it won't work as an automaton", path));
    }

    static final GolemBody TUFF = new GolemBody() {
        @Override
        public boolean awake(Mob golem) {
            return golem instanceof TuffGolemEntity t && !t.isGlued() && !t.isInSleepingPose() && !t.isInPoseTransition();
        }

        @Override
        public void slotted(Mob golem, BlockPos post) {
            if (golem instanceof TuffGolemEntity t) t.setHome(t.getNewHome());
        }

        @Override
        public void carrying(Mob golem, boolean now) {
            if (!(golem instanceof TuffGolemEntity t)) return;
            if (now) t.startStandingWithItem();
            else t.startStanding();
        }
    };

    static final GolemBody COPPER = new GolemBody() {
        @Override
        public boolean awake(Mob golem) {
            return golem instanceof CopperGolemEntity c && !c.isOxidized();
        }

        @Override
        public void slotted(Mob golem, BlockPos post) {
            if (golem instanceof CopperGolemEntity c) hold(c.getPersistentData(), c.getOxidationLevel().ordinal(), c.level().getGameTime());
        }

        /** Holds the weathering stage: anything gained since the last step is undone; scraping lowers the hold. */
        @Override
        public void powered(Mob golem) {
            if (!(golem instanceof CopperGolemEntity c)) return;
            CompoundTag d = c.getPersistentData();
            long now = c.level().getGameTime();
            int cur = c.getOxidationLevel().ordinal();
            boolean fresh = d.contains(HOLD) && now - d.getLong(HOLD_AT) <= 2L * AutomataWork.STEP;
            int held = fresh ? d.getInt(HOLD) : cur; // a gap means it ran flat: hold where it stands now
            if (cur > held) c.setOxidationLevel(WeatherState.values()[held]);
            hold(d, Math.min(cur, held), now);
        }

        private static void hold(CompoundTag d, int stage, long now) {
            d.putInt(HOLD, stage);
            d.putLong(HOLD_AT, now);
        }
    };
}
