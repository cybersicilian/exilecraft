import com.cybersicilian.exile.rules.*;
import static com.cybersicilian.exile.rules.XpCurve.*;

public class PaceCheck {
    static void require(boolean ok) { if (!ok) throw new AssertionError(); }
    public static void main(String[] ids) {
        require(TrainingPace.factor("mining", 1) == 1);
        require(TrainingPace.factor("warrior", 1) * 80 == 30);
        require(TrainingPace.factor("fishing", 1) * 4 == 20);
        for (String id : ids) {
            for (int l = 1; l < MAX_LEVEL; l++) {
                TrainingPace p = new TrainingPace();
                double factor = TrainingPace.factor(id, l);
                require(Double.isFinite(factor) && factor > 0);
                long start = xpForLevel(l + 1) - 1, xp = start;
                for (int i = 0; i < 20; i++) {
                    long room = p.room(id, levelForXp(xp), i);
                    long base = Math.min(room, (long) ((i == 0 ? 1 : 1000000) * factor * 6));
                    var split = com.cybersicilian.exile.rules.company.RubberBand.split(base,
                            Math.min(1000000, room - base), false,
                            com.cybersicilian.exile.rules.company.RubberBand.Settings.DEFAULTS);
                    p.spend(id, levelForXp(xp), split.toSkill());
                    xp += split.toSkill();
                }
                require(levelForXp(xp) == l + 1);
                require(p.room(id, l, 200) == (long) ((xpForLevel(l + 1) - xpForLevel(l)) * TrainingPace.capacity(id)));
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
    static void simulate(String id, double base, int ticks) {
        TrainingPace p = new TrainingPace();
        double carry = 0;
        long xp = 0;
        System.out.print(id);
        for (long n = 1; xp < xpForLevel(MAX_LEVEL); n++) {
            int level = levelForXp(xp);
            carry += Math.min(p.room(id, level, n * ticks), TrainingPace.factor(id, level) * base);
            long paid = (long) carry;
            carry -= paid;
            p.spend(id, level, paid);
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
