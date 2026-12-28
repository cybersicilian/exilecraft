import com.cybersicilian.exile_core.client.optional.CompactAnimationKeys;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import software.bernie.geckolib.animation.Animation;
import software.bernie.geckolib.animation.EasingType;
import software.bernie.geckolib.animation.keyframe.BoneAnimation;
import software.bernie.geckolib.animation.keyframe.Keyframe;
import software.bernie.geckolib.animation.keyframe.KeyframeStack;
import software.bernie.geckolib.animation.keyframe.event.data.CustomInstructionKeyframeData;
import software.bernie.geckolib.animation.keyframe.event.data.ParticleKeyframeData;
import software.bernie.geckolib.animation.keyframe.event.data.SoundKeyframeData;
import software.bernie.geckolib.loading.math.MathValue;
import software.bernie.geckolib.loading.math.value.Constant;
import software.bernie.geckolib.loading.object.BakedAnimations;

/** Offline regression check for GeckoLib 4.9.5. See docs/memory-budget.md for the classpath. */
public final class CheckCompactAnimationKeys {
    private static final Constant START = new Constant(1);
    private static final Constant END = new Constant(2);

    private static Keyframe<MathValue> key(double duration) {
        return new Keyframe<>(duration, START, END);
    }

    private static Keyframe<MathValue> bake() {
        // Flipping the same bit in the upper and lower halves leaves Double.hashCode unchanged.
        double similar = Double.longBitsToDouble(Double.doubleToRawLongBits(1d) ^ 0x0000_0001_0000_0001L);
        var a = key(1);
        var b = key(similar);
        assert a != b && similar != 1d && a.hashCode() == b.hashCode() && a.equals(b);
        var reads = new AtomicInteger();
        MathValue expression = () -> reads.incrementAndGet();
        var scripted = new Keyframe<MathValue>(1, expression, END);
        var stepped = new Keyframe<MathValue>(1, START, END, EasingType.STEP);
        var args = new ObjectArrayList<MathValue>(List.of(new Constant(3), new Constant(4)));
        var curved = new Keyframe<MathValue>(1, START, END, EasingType.CATMULLROM, args);
        var withArgs = new Keyframe<MathValue>(1, START, END, EasingType.LINEAR, args);
        var x = new ObjectArrayList<>(List.of(a, b, key(1), key(+0d), key(-0d), scripted, stepped, curved, withArgs));
        var y = List.of(a, b, key(1));
        var z = new ObjectArrayList<>(List.of(key(1)));
        var other = new Keyframe<MathValue>(1, START, END, EasingType.CATMULLROM, args.reversed());
        var dynamic = new Keyframe<MathValue>(1, START, END, EasingType.CATMULLROM, List.of(START, expression));
        EasingType custom = unused -> value -> value;
        var extension = new Keyframe<MathValue>(1, START, END, custom);
        var sine = new Keyframe<MathValue>(1, START, END, EasingType.EASE_IN_SINE);
        z.addAll(List.of(curved, other, dynamic, extension, sine, sine));
        var stack = new KeyframeStack<>(x, y, z);
        var bone = new BoneAnimation("test", stack, new KeyframeStack<>(), new KeyframeStack<>());
        var events = new Animation.Keyframes(new SoundKeyframeData[0], new ParticleKeyframeData[0],
                new CustomInstructionKeyframeData[0]);
        var animation = new Animation("motion", 20, Animation.LoopType.HOLD_ON_LAST_FRAME, new BoneAnimation[]{bone}, events);
        CompactAnimationKeys.compact(new BakedAnimations(Map.of("test", animation)));

        assert x.size() == 9 && x.getFirst() == x.get(2) && x.getFirst() == z.getFirst();
        assert x.get(0) != x.get(1) && x.get(0).length() == 1 && x.get(1).length() == similar;
        assert x.get(3) != x.get(4);
        assert Double.doubleToRawLongBits(x.get(4).length()) == Double.doubleToRawLongBits(-0d);
        assert x.get(5) == scripted && reads.get() == 0;
        assert x.get(6) == stepped && x.get(7) != curved && x.get(7) == z.get(1) && x.get(8) == withArgs;
        assert z.get(2) != z.get(1) && z.get(2).easingArgs().getFirst() == args.getLast();
        assert z.get(3) == dynamic && z.get(4) == extension && reads.get() == 0;
        assert z.get(5) == z.get(6) && z.get(5) != sine && z.get(5) != z.getFirst();
        var first = args.getFirst();
        args.set(0, START);
        assert z.get(1).easingArgs().getFirst() == first;
        assert curved.easingArgs() == args && withArgs.easingArgs() == args;
        assert y.get(0) == a && y.get(1) == b;
        assert animation.keyFrames() == events && animation.loopType() == Animation.LoopType.HOLD_ON_LAST_FRAME;
        assert x.getFirst().easingArgs().isEmpty();
        try {
            x.getFirst().easingArgs().add(START);
            throw new AssertionError("A shared key has mutable arguments");
        } catch (UnsupportedOperationException expected) {
            return x.getFirst();
        }
    }

    public static void main(String[] args) {
        if (!CheckCompactAnimationKeys.class.desiredAssertionStatus()) throw new IllegalArgumentException("Use -ea");
        assert bake() != bake();
        try (var executor = Executors.newFixedThreadPool(2)) {
            for (int i = 0; i < 100; i++) {
                var a = CompletableFuture.supplyAsync(CheckCompactAnimationKeys::bake, executor);
                var b = CompletableFuture.supplyAsync(CheckCompactAnimationKeys::bake, executor);
                assert a.join() != b.join();
            }
        }
        System.out.println("PASS 202 animation bakes including collisions, easing and concurrent reloads");
    }
}
