import com.cybersicilian.exile.rules.TrainingPace;
import com.cybersicilian.exile.rules.company.RubberBand;
import static com.cybersicilian.exile.rules.XpCurve.*;

public class PaceCheck {
    static void require(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] ids) {
        require(TrainingPace.factor("mining", 1) == 1);
        require(TrainingPace.factor("warrior", 1) * 80 == 30);
        require(TrainingPace.factor("fishing", 1) * 4 == 20);
        TrainingPace stone = new TrainingPace();
        require(stone.earn("mining", 1, 0, 0.5) + stone.earn("mining", 1, 0, 0.5) >= 1 - 1e-9);
        for (String id : ids) {
            for (int l = 1; l < MAX_LEVEL; l++) {
                TrainingPace p = new TrainingPace();
                double factor = TrainingPace.factor(id, l);
                require(Double.isFinite(factor) && factor > 0);
                long width = xpForLevel(l + 1) - xpForLevel(l);
                long start = xpForLevel(l + 1) - 1;
                checkChain(id, start, l);
                TrainingPace party = new TrainingPace();
                long base = (long) party.award(id, l, start, "overachiever", 1, 0, 6 * 64 * 20);
                long offered = RubberBand.split(base, 1000000, false, RubberBand.Settings.DEFAULTS).paidBack();
                long paidBack = party.payback(id, l, start + base, "overachiever", 1, 0, offered);
                require(paidBack >= 0 && paidBack <= offered);
                require(levelForXp(start + base + paidBack) <= l + 1);
                if (l == MAX_LEVEL - 1) {
                    double more = party.award(id, MAX_LEVEL, xpForLevel(MAX_LEVEL), "overachiever", 1, 0, 500);
                    require(base + paidBack - 1 + more < xpForLevel(2));
                }
                double last = 0;
                for (double size : new double[]{0.01, 0.5, 1, 10, 100, 10000, 1e9}) {
                    double paid = new TrainingPace().earn(id, l, 0, width * size);
                    require(paid > last && paid <= width * size * 1.000001);
                    last = paid;
                }
                double sum = 0;
                for (int i = 0; i < 64; i++) {
                    double gain = p.earn(id, l, 100, 6 * factor * 20);
                    require(gain > 0);
                    sum += gain;
                }
                double batch = new TrainingPace().earn(id, l, 100, 64 * 6 * factor * 20);
                require(Math.abs(batch - sum) < 1e-8 * width);
                require(sum < width);
                double next = p.earn(id, l, 101, width);
                double later = p.earn(id, l, 201, width);
                require(next > 0 && later > next);
            }
        }
        System.out.println(ids.length + " rates checked at each level");
        simulate("mining", 1, 15);
        simulate("warrior", 80, 400);
        simulate("fishing", 4, 300);
        simulate("sprinting", 3, 180);
        simulate("napping", 10, 24000);
        simulate("hugging", 6, 72000);
        simulate("standing_still", 2, 600);
    }
    // A boosted batch that crosses a boundary on its first payout. Recalculate the
    // skill and overflow levels after each callback, with fractional carry and payback.
    static void checkChain(String id, long start, int initial) {
        TrainingPace pace = new TrainingPace();
        long xp = start;
        double carry = 0;
        for (int i = 0; i < 64; i++) {
            int level = levelForXp(xp);
            int overflow = levelForXp(xp - xpForLevel(MAX_LEVEL));
            carry += pace.award(id, level, xp, "overachiever", overflow, 0, 6 * 20);
            long paid = (long) carry;
            carry -= paid;
            if (paid == 0) continue;
            long offer = RubberBand.split(paid, 1000000, false, RubberBand.Settings.DEFAULTS).paidBack();
            xp += paid + pace.payback(id, level, xp + paid, "overachiever", overflow, 0, offer);
        }
        require(levelForXp(xp) == initial + 1);
        require(xp - xpForLevel(MAX_LEVEL) < xpForLevel(2));
    }

    static void simulate(String id, double base, int ticks) {
        TrainingPace p = new TrainingPace();
        double carry = 0;
        long xp = 0;
        System.out.print(id);
        for (long n = 1; xp < xpForLevel(MAX_LEVEL); n++) {
            int level = levelForXp(xp);
            carry += p.award(id, level, xp, "overachiever", 1, n * ticks, base);
            long paid = (long) carry;
            carry -= paid;
            xp += paid;
            int now = levelForXp(xp);
            require(now <= level + 1 && n < 200000);
            if (now == 15 && level == 14 && (id.equals("mining") || id.equals("warrior") || id.equals("fishing")))
                require(n * ticks >= 20 * 1200 && n * ticks <= 45 * 1200);
            if (now != level && (now == 2 || now == 15 || now == 50 || now == 99))
                System.out.printf(" L%d %d acts (%.1f min)", now, n, n * ticks / 1200.);
        }
        System.out.println();
    }
}
