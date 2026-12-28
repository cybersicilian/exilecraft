import com.cybersicilian.exile_core.multiblock.form.StrokeTrack;
import java.util.Arrays;

/** Standalone sampler. Arguments are the comma-separated key sequences from check_fittings.py. */
public final class StrokeTrackCheck {
    public static void main(String[] args) {
        if (args.length == 0) throw new AssertionError("No tracks");
        for (String row : args) {
            int[] keys = Arrays.stream(row.split(",")).mapToInt(Integer::parseInt).toArray();
            var track = StrokeTrack.of(keys);
            if (!StrokeTrack.of(track.keys()).equals(track)) throw new AssertionError("Round trip " + row);
            for (int i = 1; i < keys.length; i++) {
                float a = keys[i - 1], b = keys[i];
                for (int j = 0; j <= 100; j++) {
                    float t = (i - 1 + j / 100f) / (keys.length - 1);
                    float x = 100 * track.sample(t);
                    if (!Float.isFinite(x) || x < Math.min(a, b) - .001 || x > Math.max(a, b) + .001
                            || j == 0 && Math.abs(x - a) > .001 || j == 100 && Math.abs(x - b) > .001)
                        throw new AssertionError(row + " at " + t + " gave " + x);
                }
            }
        }
        for (int[] bad : new int[][]{{0}, {0, 20}, {-1, 100}, {0, 801, 0}, new int[33]}) {
            try { StrokeTrack.of(bad); throw new AssertionError("Accepted " + Arrays.toString(bad)); }
            catch (IllegalArgumentException expected) { }
        }
        System.out.println(args.length + " tracks checked at 101 points per segment and 5 invalid tracks rejected");
    }
}
