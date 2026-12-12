package com.cybersicilian.exile_core.skills;

import com.cybersicilian.exile_core.cue.Cue;
import com.cybersicilian.exile_core.cue.Why;
import com.cybersicilian.exile_core.event.NicheActs;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import org.joml.Vector3f;

/**
 * Mining's survey senses (#2421), shown to the perk's holder alone:
 * <ul>
 *   <li><b>Float</b>: pick up a loose rock ({@code #exile_tinkers:loose_rocks}, a touch breaks it) and the ores under
 *       that chunk of ground stand over it as icons, the commonest first.</li>
 *   <li><b>Cave Sense</b>: every few seconds the hidden caves and air pockets within 16 blocks ping, each from its own
 *       place, and the rock between you and it glints. Hidden means roofed over and out of your line of sight.</li>
 * </ul>
 */
public final class MiningSense {
    public static final String FLOAT = "mining.float", CAVE_SENSE = "mining.cave_sense", GAS_NOSE = "mining.gas_nose";
    static final TagKey<Item> LOOSE_ROCKS = TagKey.create(Registries.ITEM, ResourceLocation.fromNamespaceAndPath("exile_tinkers", "loose_rocks"));
    /** Float: the most ores shown, and the least time between two readings. */
    static final int FLOAT_SHOWN = 8, FLOAT_EVERY = 20;
    /** Cave Sense: reach, the lattice step it samples, the nearest pocket counted, pockets pinged, their spacing, rays cast. */
    static final int REACH = 16, STEP = 3, NEAREST = 3, MOST = 4, APART = 6, RAYS = 48, EVERY = 60, GAS_EVERY = 40;
    private static final DustParticleOptions ECHO = new DustParticleOptions(new Vector3f(0.55F, 0.75F, 0.95F), 1.2F);
    private static final Map<Player, Long> LAST_FLOAT = new WeakHashMap<>();

    private MiningSense() {}

    static void init() {
        NeoForge.EVENT_BUS.addListener(MiningSense::onBreak);
        NeoForge.EVENT_BUS.addListener(MiningSense::onTick);
    }

    /** Float: a loose rock picked up reads the ground it lay on. */
    private static void onBreak(BlockEvent.BreakEvent e) {
        if (!(e.getPlayer() instanceof ServerPlayer p) || !NicheActs.real(p) || !new ItemStack(e.getState().getBlock()).is(LOOSE_ROCKS)
                || !ExileSkills.has(p, FLOAT)) return;
        ServerLevel level = p.serverLevel();
        long now = level.getGameTime();
        Long last = LAST_FLOAT.get(p);
        if (last != null && now - last < FLOAT_EVERY) return;
        LAST_FLOAT.put(p, now);
        List<ItemStack> ores = oresUnder(level, e.getPos());
        if (ores.isEmpty()) Cue.no(p, e.getPos(), Why.EMPTY);
        else Cue.show(p, e.getPos(), ores.toArray(ItemStack[]::new));
    }

    /** The ores in {@code at}'s chunk below it, one icon each, the commonest first. */
    static List<ItemStack> oresUnder(ServerLevel level, BlockPos at) {
        LevelChunk chunk = level.getChunkAt(at);
        LevelChunkSection[] sections = chunk.getSections();
        Map<Block, Integer> counts = new LinkedHashMap<>();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(Tags.Blocks.ORES))) continue;
            int by = SectionPos.sectionToBlockCoord(level.getSectionYFromSectionIndex(i));
            if (by > at.getY()) continue;
            for (int y = 0; y < 16 && by + y <= at.getY(); y++) {
                for (int x = 0; x < 16; x++) {
                    for (int z = 0; z < 16; z++) {
                        BlockState s = section.getBlockState(x, y, z);
                        if (s.is(Tags.Blocks.ORES)) counts.merge(s.getBlock(), 1, Integer::sum);
                    }
                }
            }
        }
        List<ItemStack> out = new ArrayList<>();
        counts.entrySet().stream().sorted(Map.Entry.<Block, Integer>comparingByValue().reversed()).forEach(en -> {
            ItemStack icon = new ItemStack(en.getKey());
            if (!icon.isEmpty() && out.size() < FLOAT_SHOWN) out.add(icon);
        });
        return out;
    }

    private static void onTick(PlayerTickEvent.Post e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || !p.isAlive() || !NicheActs.real(p)) return;
        if (p.tickCount % EVERY == 50 % EVERY && ExileSkills.has(p, CAVE_SENSE)) {
            caveSense(p);
        }
        if (p.tickCount % GAS_EVERY == 15 && ExileSkills.has(p, GAS_NOSE)) {
            gasNose(p);
        }
    }

    /**
     * Gas Nose ({@code mining.gas_nose}, #1818): sniffs DeepMine firedamp and blackdamp pockets in this and adjacent
     * underground sections, warning diegetically with a hiss, warning smoke, and heat gauge before a flame lights it.
     */
    static boolean gasNose(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        if (level.canSeeSky(at)) return false;
        com.cybersicilian.exile_core.mine.GasPockets gas = com.cybersicilian.exile_core.mine.GasPockets.get(level);
        double worst = 0;
        BlockPos source = null;
        for (BlockPos probe : new BlockPos[] {at, at.offset(16, 0, 0), at.offset(-16, 0, 0),
                at.offset(0, 0, 16), at.offset(0, 0, -16)}) {
            com.cybersicilian.exile.rules.world.MineAir.Pocket pocket = gas.at(level, probe);
            double danger = Math.max(pocket.methane(), pocket.blackdamp());
            if (danger > worst) {
                worst = danger;
                source = probe;
            }
        }
        if (worst <= 0.1 || source == null) return false;
        Vec3 dir = Vec3.atCenterOf(source).subtract(p.getEyePosition());
        Vec3 show = dir.lengthSqr() > 1.0 ? p.getEyePosition().add(dir.normalize().scale(2.5)) : p.getEyePosition().add(0, 0.3, 0);
        level.sendParticles(p, net.minecraft.core.particles.ParticleTypes.SNEEZE, true, show.x, show.y, show.z, 5, 0.25, 0.15, 0.25, 0.01);
        p.playNotifySound(SoundEvents.PUFFER_FISH_BLOW_OUT, SoundSource.PLAYERS, 0.5F, 1.5F);
        Cue.glance(p, at, Cue.Gauge.HEAT, Math.min(1.0, worst));
        return true;
    }

    /** Cave Sense: hidden pockets ping from where they lie; the rock face between you and each glints. */
    private static void caveSense(ServerPlayer p) {
        ServerLevel level = p.serverLevel();
        BlockPos at = p.blockPosition();
        List<BlockPos> candidates = new ArrayList<>();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -REACH; dx <= REACH; dx += STEP) {
            for (int dy = -REACH; dy <= REACH; dy += STEP) {
                for (int dz = -REACH; dz <= REACH; dz += STEP) {
                    int d2 = dx * dx + dy * dy + dz * dz;
                    if (d2 < NEAREST * NEAREST || d2 > REACH * REACH) continue;
                    m.set(at.getX() + dx, at.getY() + dy, at.getZ() + dz);
                    if (!level.isLoaded(m) || !level.getBlockState(m).isAir()) continue;
                    if (m.getY() >= level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, m.getX(), m.getZ()) - 1) continue;
                    candidates.add(m.immutable());
                }
            }
        }
        candidates.sort(Comparator.comparingDouble(c -> c.distSqr(at)));
        Vec3 eye = p.getEyePosition();
        List<BlockPos> pinged = new ArrayList<>();
        int rays = 0;
        for (BlockPos c : candidates) {
            if (pinged.size() >= MOST || rays >= RAYS) break;
            if (pinged.stream().anyMatch(h -> h.distSqr(c) < APART * APART)) continue;
            rays++;
            BlockHitResult hit = level.clip(new ClipContext(eye, Vec3.atCenterOf(c), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p));
            if (hit.getType() != HitResult.Type.BLOCK) continue;
            pinged.add(c);
            Vec3 face = hit.getLocation().add(eye.subtract(hit.getLocation()).normalize().scale(0.1));
            level.sendParticles(p, ECHO, true, face.x, face.y, face.z, 4, 0.15, 0.15, 0.15, 0);
        }
        for (int i = 0; i < pinged.size(); i++) {
            BlockPos c = pinged.get(i);
            float pitch = 2.0F - 1.4F * (float) Math.sqrt(c.distSqr(at)) / REACH;
            p.connection.send(new ClientboundSoundPacket(SoundEvents.NOTE_BLOCK_CHIME,
                    SoundSource.PLAYERS, c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5, i == 0 ? 0.7F : 0.4F, pitch, p.getRandom().nextLong()));
        }
    }
}
