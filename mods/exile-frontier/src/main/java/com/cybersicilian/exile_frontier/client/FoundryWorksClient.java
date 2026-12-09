package com.cybersicilian.exile_frontier.client;

import com.cybersicilian.exile_core.part.client.Moving;
import com.cybersicilian.exile_core.part.client.Moving.Drive;
import com.cybersicilian.exile_core.part.client.Moving.Look;
import com.cybersicilian.exile_core.part.client.Moving.Motion;
import com.cybersicilian.exile_core.part.client.PartRenderer;
import com.cybersicilian.exile_frontier.ExileFrontier;
import com.cybersicilian.exile_frontier.foundry.FoundryWorks;
import com.cybersicilian.exile_frontier.foundry.FoundryWorksEntity;
import com.cybersicilian.exile_frontier.registry.FrontierRegistries;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.world.phys.AABB;

/**
 * The Foundry's automata, drawn (models by tools/textures/works_foundry.py, hinges in texels as each faces north): the
 * casting ladle tips on its bail's pins and pours a stream into the pit below, and the bell jack swings his hammer from
 * the shoulder against a bell that swings from the blow. What drives them is the clock (FoundryWorksEntity).
 */
public final class FoundryWorksClient {
    private static final String NS = ExileFrontier.MOD_ID;

    /** Molten metal lights itself. */
    private static final Look GLOWS = new Look() {
        @Override
        public int tint(float share) {
            return 0xFFFFFF;
        }

        @Override
        public float glow(float share) {
            return 1;
        }
    };

    private static final Drive TIP = (be, p, now) -> ((FoundryWorksEntity) be).tip(now);
    private static final Drive STREAM = (be, p, now) -> ((FoundryWorksEntity) be).stream(now);
    private static final Drive ARM = (be, p, now) -> FoundryWorksEntity.arm(((FoundryWorksEntity) be).dayAt(now));
    private static final Drive BELL = (be, p, now) -> FoundryWorksEntity.bell(((FoundryWorksEntity) be).dayAt(now));

    /** The stream's top at the tipped lip (texels) and how far it falls to the pit's surface. */
    private static final float LIP = 4, FALL = 16 * FoundryWorksEntity.DROP + LIP - 14.2f;

    static final List<Moving> LADLE, COLD_LADLE, JACK;

    static {
        Moving bowl = Moving.of(NS, "casting_ladle", "bowl", FoundryWorksEntity.TIP, TIP,
                Motion.turn(1, 0, 0, 8, 7.5f, 8, 0, -40));
        LADLE = List.of(bowl,
                Moving.of(NS, "casting_ladle", "metal", FoundryWorksEntity.TIP, TIP, Motion.still()).on(bowl).look(GLOWS),
                Moving.of(NS, "casting_ladle", "stream", FoundryWorksEntity.STREAM, STREAM, pour(LIP, FALL)).look(GLOWS));
        // Gone cold (the Keeper fell, #1893): the metal set in the bowl, unlit, and no stream.
        COLD_LADLE = List.of(bowl, Moving.of(NS, "casting_ladle", "metal_cold", FoundryWorksEntity.TIP, TIP, Motion.still()).on(bowl));
        JACK = List.of(
                Moving.of(NS, "bell_jack", "arm", FoundryWorksEntity.ARM, ARM, Motion.turn(0, 0, 1, 7.5f, 10.5f, 12, 0, 70)),
                Moving.of(NS, "bell_jack", "bell", FoundryWorksEntity.BELL, BELL, Motion.turn(0, 0, 1, 12.75f, 11.5f, 12.75f, 0, 12)));
    }

    private FoundryWorksClient() {
    }

    /**
     * A stream drawn as a column 16 texels tall under {@code top}, laid over {@code length} texels from the top down: from
     * 0 to 0.5 its head runs down to the end, from 0.5 to 1 its tail follows it.
     */
    private static Motion pour(float top, float length) {
        return (pose, s) -> {
            float from = s <= 0.5f ? 0 : 2 * s - 1, to = s <= 0.5f ? 2 * s : 1;
            pose.translate(0, (top - length * from) / 16, 0);
            pose.scale(1, Math.max(length * (to - from) / 16, 0.001f), 1);
            pose.translate(0, -top / 16, 0);
        };
    }

    /** The renderer: each automaton's parts, its box reaching down over the ladle's stream. */
    static PartRenderer<FoundryWorksEntity> renderer(BlockEntityRendererProvider.Context context) {
        return new PartRenderer<>(state -> state.is(FrontierRegistries.BELL_JACK.get()) ? JACK
                : state.hasProperty(FoundryWorks.COLD) && state.getValue(FoundryWorks.COLD) ? COLD_LADLE : LADLE) {
            @Override
            public AABB getRenderBoundingBox(FoundryWorksEntity be) {
                return new AABB(be.getBlockPos()).inflate(1).expandTowards(0, -FoundryWorksEntity.DROP, 0);
            }
        };
    }

    /** Every part's model, to load with the rest. */
    static void models(Consumer<ModelResourceLocation> register) {
        for (List<Moving> parts : List.of(LADLE, COLD_LADLE, JACK)) {
            for (Moving m : parts) {
                register.accept(m.model());
            }
        }
    }
}
