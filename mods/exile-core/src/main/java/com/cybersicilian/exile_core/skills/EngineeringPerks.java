package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.ExileCore;
import com.cybersicilian.exile_core.event.NicheActs;
import com.cybersicilian.exile_core.multiblock.form.FormService;
import com.cybersicilian.exile_core.wiring.BreakerBlock;
import com.cybersicilian.exile_core.wiring.TestLamp;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.level.BlockEvent;

/**
 * Engineering's perks on one event each (#2421).
 * <ul>
 *   <li><b>Insulation</b>: a shock from a live line (the damage types in {@code exile_core:live_lines}: bare wires,
 *       electric fences) never lands on its holder.</li>
 *   <li><b>Test Lamp</b>: a light bulb touched to a power wire reads the line ({@link TestLamp}).</li>
 *   <li><b>Plumb Line</b>: setting down a block of a formable machine's frame shows ghosts of what the frame still
 *       lacks ({@link FormService#show}), at most once a second.</li>
 *   <li><b>Lightning Tamer</b>: a bolt on a lightning rod near a holder charges what is wired to the rod
 *       ({@link LightningTamer}).</li>
 *   <li><b>Fuse Box</b>: a breaker its holder set down throws itself back once the fault behind it has cleared
 *       ({@code wiring/BreakerBlockEntity} asks {@link #fuseBox}); the breaker remembers who set it down
 *       ({@link #LAYER}), and their answer is kept for while they are away ({@link PlacerPerk}).</li>
 * </ul>
 */
public final class EngineeringPerks {
    public static final String INSULATION = "engineering.insulation",
            TEST_LAMP = "engineering.test_lamp",
            PLUMB_LINE = "engineering.plumb_line",
            LIGHTNING_TAMER = "engineering.lightning_tamer",
            FUSE_BOX = "engineering.fuse_box";
    /** The persistent-data key under which a breaker remembers who set it down. */
    static final String LAYER = "exile_breaker_layer";
    /** Shocks from live lines and fences, which Insulation stops. */
    public static final TagKey<DamageType> LIVE_LINES = TagKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(ExileCore.MODID, "live_lines"));
    /** Ticks between Plumb Line's showings, so laying a frame quickly doesn't search every placement. */
    static final long PLUMB_EVERY = 20;

    private EngineeringPerks() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(EngineeringPerks::onHurt);
        NeoForge.EVENT_BUS.addListener(TestLamp::onUse);
        NeoForge.EVENT_BUS.addListener(EngineeringPerks::onPlace);
        NeoForge.EVENT_BUS.addListener(EngineeringPerks::onLay);
        LightningTamer.init();
    }

    private static void onHurt(LivingIncomingDamageEvent e) {
        if (e.getEntity() instanceof ServerPlayer p && e.getSource().is(LIVE_LINES) && ExileSkills.has(p, INSULATION)) {
            e.setCanceled(true);
        }
    }

    private static void onPlace(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getLevel() instanceof ServerLevel level)) return;
        if (!ExileSkills.has(p, PLUMB_LINE) || !NicheActs.rationed(p, "plumb_line", PLUMB_EVERY)) return;
        FormService.show(level, e.getPos(), p);
    }

    /** A breaker set down by a player remembers them (Fuse Box). */
    private static void onLay(BlockEvent.EntityPlaceEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !NicheActs.real(p) || !(e.getPlacedBlock().getBlock() instanceof BreakerBlock)) return;
        BlockEntity be = e.getLevel().getBlockEntity(e.getPos());
        if (be != null) PlacerPerk.remember(be, p, LAYER);
    }

    /** Fuse Box: whether whoever set this breaker down holds the perk (remembered while they are away). */
    public static boolean fuseBox(ServerLevel level, BlockEntity breaker) {
        return PlacerPerk.has(level, breaker, LAYER, FUSE_BOX);
    }
}
