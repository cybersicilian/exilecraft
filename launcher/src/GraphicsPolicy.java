package exile;

import static exile.Optimization.*;

/** A remembered renderer class, never a promise of a particular amount of free VRAM. */
final class GraphicsPolicy {
    private GraphicsPolicy() {}

    static boolean cap(Optimization option, MemoryMode profile, Machine machine) {
        if (profile.resolve(machine.ramMiB())!=MemoryMode.COMPACT)
            return profile==MemoryMode.AUTO && machine.gpu()==Gpu.LOW;
        // Additional mip levels are cheap at fixed atlas size. Keep RAM-heavy base textures,
        // chunk requests, lighting index and shader packs on their own, conservative switches.
        return switch (option) {
            case MIPS -> !machine.dedicated() || switch (machine.gpu()) {
                case UNKNOWN, LOW -> true;
                default -> false;
            };
            case DISTANCE, VORTEX, SHADERS -> true;
            default -> throw new IllegalArgumentException(option.key);
        };
    }
}
