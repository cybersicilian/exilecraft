package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.event.NicheActs;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.entity.item.ItemTossEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * A stone dropped from the hand (Q), followed until it lands (#2421). Two perks listen for it:
 * <ul>
 *   <li>Mining's Pebble Drop: dropped while looking down a shaft, the thrower hears it clatter (or splash) from where it
 *   lies, so the wait, the faintness and the pitch tell the depth.</li>
 *   <li>Sneaking's Distraction: where it lands it clacks for everyone, and every mob near that is after nobody turns to
 *   look and steps toward the sound.</li>
 * </ul>
 * A stone is anything in {@code #exile_core:pebbles}: rubble, stone and Act 0's loose rocks. Only stones a perk asked
 * for are followed, and only while they fall, so the cost between drops is one empty-map check a tick.
 */
public final class ThrownStones {
    public static final String PEBBLE_DROP = "mining.pebble_drop", DISTRACTION = "sneaking.distraction";
    static final TagKey<Item> PEBBLES = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_core", "pebbles"));
    /** A stone is listened for at most this long (a 10 s fall is far past any shaft). */
    static final int LISTEN = 200;
    /** Pebble Drop: the least drop worth hearing, and how steeply the thrower must look down. */
    static final int MIN_DROP = 4;
    static final float LOOK_DOWN = 45F;
    /** Distraction: how far the clack carries to mobs, and how far toward it they step. */
    static final double HEARD_FROM = 12, STEP_TOWARD = 4;

    private static final Map<ItemEntity, Stone> FALLING = new WeakHashMap<>();

    /** A stone in the air: who let it go, when, from what height, and which perks wait for it. */
    private record Stone(ServerPlayer thrower, long thrown, double fromY, boolean sounding, boolean distracting) {}

    private ThrownStones() {}

    public static void init() {
        NeoForge.EVENT_BUS.addListener(ThrownStones::onToss);
        NeoForge.EVENT_BUS.addListener(ThrownStones::onLevelTick);
    }

    private static void onToss(ItemTossEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !e.getEntity().getItem().is(PEBBLES)) return;
        ItemEntity stone = e.getEntity();
        boolean sounding = p.getXRot() >= LOOK_DOWN && overShaft(p.serverLevel(), stone) && ExileSkills.has(p, PEBBLE_DROP);
        boolean distracting = ExileSkills.has(p, DISTRACTION);
        if (sounding || distracting) FALLING.put(stone, new Stone(p, p.serverLevel().getGameTime(), stone.getY(), sounding, distracting));
    }

    /** Open air for at least {@link #MIN_DROP} blocks under the stone. */
    private static boolean overShaft(ServerLevel level, ItemEntity stone) {
        BlockPos below = BlockPos.containing(stone.position());
        for (int d = 0; d < MIN_DROP; d++, below = below.below()) {
            if (!level.getBlockState(below).getCollisionShape(level, below).isEmpty()) return false;
        }
        return true;
    }

    /** Hears each followed stone land; a stone picked up, burnt or gone quiet too long is forgotten. */
    private static void onLevelTick(LevelTickEvent.Post e) {
        if (FALLING.isEmpty() || !(e.getLevel() instanceof ServerLevel level)) return;
        long now = level.getGameTime();
        var it = FALLING.entrySet().iterator();
        while (it.hasNext()) {
            var entry = it.next();
            ItemEntity stone = entry.getKey();
            Stone s = entry.getValue();
            if (stone.level() != level) continue;
            if (stone.isRemoved() || s.thrower().isRemoved() || now - s.thrown() > LISTEN) { it.remove(); continue; }
            boolean wet = stone.isInWater() || stone.isInLava();
            if (!stone.onGround() && !wet) continue;
            it.remove();
            SoundEvent sound = stone.isInLava() ? SoundEvents.LAVA_EXTINGUISH : wet ? SoundEvents.GENERIC_SPLASH : SoundEvents.STONE_FALL;
            if (s.sounding()) clatter(level, s, stone, sound);
            if (s.distracting()) distract(level, s, stone, sound);
        }
    }

    /**
     * Pebble Drop: heard by the thrower alone, from where the stone lies. Volume over 1 only widens the range, so it
     * carries up the shaft; the pitch falls with depth (2.0 at 4 blocks, 0.5 at 64 and below).
     */
    private static void clatter(ServerLevel level, Stone s, ItemEntity stone, SoundEvent sound) {
        double depth = s.fromY() - stone.getY();
        if (depth < MIN_DROP) return;
        com.cybersicilian.exile_core.cue.Cue.show(s.thrower(), s.thrower().blockPosition(),
                stone.getItem(), (int) Math.round(depth));
        float pitch = (float) Math.max(0.5, 2.0 - 1.5 * (depth - MIN_DROP) / 60.0);
        float volume = (float) Math.max(1.0, depth / 12.0);
        s.thrower().connection.send(new ClientboundSoundPacket(BuiltInRegistries.SOUND_EVENT.wrapAsHolder(sound), SoundSource.PLAYERS,
                stone.getX(), stone.getY(), stone.getZ(), volume, pitch, level.getRandom().nextLong()));
    }

    /** Distraction: a clack anyone near hears, and every idle mob in earshot turns and steps toward it. */
    private static void distract(ServerLevel level, Stone s, ItemEntity stone, SoundEvent sound) {
        Vec3 at = stone.position();
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.NEUTRAL, 1.0F, 1.1F);
        for (Mob mob : level.getEntitiesOfClass(Mob.class, new AABB(BlockPos.containing(at)).inflate(HEARD_FROM),
                m -> m.isAlive() && m.getTarget() == null && !m.isNoAi())) {
            mob.getLookControl().setLookAt(at.x, at.y, at.z);
            Vec3 toward = mob.position().add(at.subtract(mob.position()).normalize().scale(
                    Math.min(STEP_TOWARD, mob.position().distanceTo(at))));
            mob.getNavigation().moveTo(toward.x, toward.y, toward.z, 1.0);
        }
    }
}
