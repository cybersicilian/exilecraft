package com.cybersicilian.exile_commons.client;

import com.cybersicilian.exile_commons.look.Looks;
import com.cybersicilian.exile_commons.look.Wearer;
import com.cybersicilian.exile_commons.world.Risen;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.client.model.AnimationUtils;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelLayers;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.layers.HumanoidArmorLayer;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.monster.ZombieVillager;
import net.minecraft.world.entity.npc.VillagerData;

/**
 * Zombie villagers are zombie townsfolk: drawn as the townsperson they were, in their trade's clothes and their
 * village's accent, with the skin and the reach of the dead. The entity stays {@code minecraft:zombie_villager}, so
 * every spawn, tag, loot table and mod that names it still means it; cured, it is a villager for a tick and
 * {@code VillagerConversion} makes it a townsperson. One a zombie killed ({@link Risen}) is drawn as themselves.
 */
public final class ZombieFolkRenderer extends FolkRenderer<ZombieVillager> {
    /** The dead's skin and eyes, from the look kit. */
    private static final String TONE = "moss", EYES = "amber";
    /** Trades whose villager goes by another name; the rest share theirs. Workplaces' lists are the server's alone. */
    private static final Map<String, String> TRADES = Map.of("fisherman", "fisher", "leatherworker", "tailor",
            "librarian", "scribe", "aquarist", "fisher", "chef", "cook", "beekeeper", "gardener", "winemaker", "brewer");

    /**
     * The townsperson a zombie was. Asked several times a frame for each zombie, so it is worked out once a tick and
     * kept per zombie (weak keys: an unloaded zombie is dropped; render thread only).
     */
    private record Was(UUID lookSeed, String outfit, String village, String species, int tick) implements Wearer {
        private static final Map<ZombieVillager, Was> SEEN = new WeakHashMap<>();

        static Was of(ZombieVillager z) {
            Was last = SEEN.get(z);
            if (last != null && last.tick == z.tickCount) return last;
            Was now = new Was(z.getUUID(), Risen.trade(z.getUUID()).orElseGet(() -> trade(z.getVillagerData())),
                    ZombieFolkRenderer.village(z.getVillagerData()),
                    Risen.species(z.getUUID()).orElse(Looks.HUMAN), z.tickCount);
            SEEN.put(z, now);
            return now;
        }
    }

    /** The trade a villager's profession is drawn as: its townsperson's name for it. */
    static String trade(VillagerData d) {
        String trade = BuiltInRegistries.VILLAGER_PROFESSION.getKey(d.getProfession()).getPath();
        return TRADES.getOrDefault(trade, trade);
    }

    /** The village type whose accent a villager wears. */
    static String village(VillagerData d) { return BuiltInRegistries.VILLAGER_TYPE.getKey(d.getType()).getPath(); }

    public ZombieFolkRenderer(EntityRendererProvider.Context context) {
        super(context, Was::of, Reaching::new);
        addLayer(new HumanoidArmorLayer<>(this, new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_INNER_ARMOR)),
                new HumanoidModel<>(context.bakeLayer(ModelLayers.PLAYER_OUTER_ARMOR)), context.getModelManager()));
    }

    @Override
    protected Looks.Look look(Looks.Look cast) {
        return new Looks.Look(cast.body().withTone(TONE).withEyes(EYES), cast.wears());
    }

    /** Vanilla's shiver while a cure takes. */
    @Override
    protected boolean isShaking(ZombieVillager entity) {
        return super.isShaking(entity) || entity.isConverting();
    }

    /** A person's body with a zombie's outstretched arms. */
    private static final class Reaching extends PlayerModel<ZombieVillager> {
        Reaching(ModelPart root, boolean slim) {
            super(root, slim);
        }

        @Override
        public void setupAnim(ZombieVillager e, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch) {
            super.setupAnim(e, limbSwing, limbSwingAmount, age, headYaw, headPitch);
            AnimationUtils.animateZombieArms(leftArm, rightArm, e.isAggressive(), attackTime, age);
            leftSleeve.copyFrom(leftArm);
            rightSleeve.copyFrom(rightArm);
        }
    }
}
