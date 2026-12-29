package dev.nemeton.domain;

import java.util.List;

public final class CinematicPath {
    public static final int TOTAL_TICKS = 300;

    public record Vec3(double x, double y, double z) {
        public Vec3 lerp(Vec3 other, double t) {
            return new Vec3(
                    x + (other.x - x) * t,
                    y + (other.y - y) * t,
                    z + (other.z - z) * t
            );
        }
    }

    public record CameraPose(double dx, double dy, double dz, float yaw, float pitch, int actIndex) { }

    public record Act(
            int index,
            int startTick,
            int endTick,
            String title,
            String subtitle,
            List<Vec3> eyePoints,
            Vec3 lookStart,
            Vec3 lookEnd,
            Vec3 bedrockEye,
            Vec3 bedrockLook
    ) {
        public boolean contains(int tick) {
            return tick >= startTick && tick < endTick;
        }
    }

    public static final int MAX_TITLE_LENGTH = 14;
    public static final int MAX_SUBTITLE_LENGTH = 34;

    private static final List<Act> ACTS = List.of(
            new Act(
                    0, 0, 80,
                    "NEMETON",
                    "Um mapa · Dois contratos",
                    List.of(
                            new Vec3(0.8, 5.4, 13.8),
                            new Vec3(3.2, 6.2, 12.6),
                            new Vec3(9.2, 11.4, 16.0),
                            new Vec3(16.0, 17.2, 22.5)
                    ),
                    new Vec3(0.0, 5.0, 0.0),
                    new Vec3(0.0, 9.0, 0.0),
                    new Vec3(0.8, 5.6, 12.8),
                    new Vec3(0.0, 5.2, 0.0)
            ),
            new Act(
                    1, 80, 170,
                    "SANTUÁRIO",
                    "Base pessoal 100% protegida",
                    List.of(
                            new Vec3(24.0, 26.0, 34.0),
                            new Vec3(40.5, 38.0, 15.0),
                            new Vec3(39.0, 48.0, -16.0),
                            new Vec3(20.0, 36.0, -37.0)
                    ),
                    new Vec3(0.0, 18.0, 0.0),
                    new Vec3(0.0, 12.0, -4.0),
                    new Vec3(39.5, 41.0, 14.0),
                    new Vec3(0.0, 15.0, 0.0)
            ),
            new Act(
                    2, 170, 255,
                    "CLÃS & BOSSES",
                    "Cerco 24/7 · Relíquias · Mercado",
                    List.of(
                            new Vec3(9.0, 24.5, -33.0),
                            new Vec3(2.4, 18.0, -29.0),
                            new Vec3(0.8, 15.0, -36.5),
                            new Vec3(0.4, 14.0, -44.0)
                    ),
                    new Vec3(0.0, 9.5, -85.0),
                    new Vec3(0.0, 8.5, -120.0),
                    new Vec3(0.6, 15.5, -35.0),
                    new Vec3(0.0, 9.0, -110.0)
            ),
            new Act(
                    3, 255, TOTAL_TICKS,
                    "SUA JORNADA",
                    "Explore ou abra /tutorial",
                    List.of(
                            new Vec3(0.4, 7.6, 24.5),
                            new Vec3(0.3, 4.2, 20.5),
                            new Vec3(0.2, 2.0, 17.6),
                            new Vec3(0.1, 1.0, 16.0)
                    ),
                    new Vec3(0.0, 6.2, 0.0),
                    new Vec3(0.0, 4.8, 0.0),
                    new Vec3(0.4, 3.2, 19.5),
                    new Vec3(0.0, 5.2, 0.0)
            )
    );

    private CinematicPath() { }

    public static List<Act> acts() {
        return ACTS;
    }

    public static Act actAt(int tick) {
        int clamped = Math.max(0, Math.min(TOTAL_TICKS - 1, tick));
        for (Act act : ACTS) {
            if (act.contains(clamped)) return act;
        }
        return ACTS.getLast();
    }

    public static CameraPose sampleJava(int tick) {
        int clamped = Math.max(0, Math.min(TOTAL_TICKS - 1, tick));
        Act act = actAt(clamped);
        double span = Math.max(1.0, (act.endTick() - act.startTick()) - 1.0);
        double linearT = (clamped - act.startTick()) / span;
        double smoothT = smoothstep(linearT);

        Vec3 eye = sampleCatmullRom(act.eyePoints(), smoothT);
        Vec3 look = act.lookStart().lerp(act.lookEnd(), smoothT);
        float[] angles = lookAngles(eye, look);
        return new CameraPose(eye.x(), eye.y(), eye.z(), angles[0], angles[1], act.index());
    }

    public static CameraPose sampleBedrockAct(int actIndex) {
        int idx = Math.max(0, Math.min(ACTS.size() - 1, actIndex));
        Act act = ACTS.get(idx);
        float[] angles = lookAngles(act.bedrockEye(), act.bedrockLook());
        return new CameraPose(act.bedrockEye().x(), act.bedrockEye().y(), act.bedrockEye().z(),
                angles[0], angles[1], act.index());
    }

    public static float[] lookAngles(Vec3 eye, Vec3 target) {
        double dx = target.x() - eye.x();
        double dy = target.y() - eye.y();
        double dz = target.z() - eye.z();
        double horiz = Math.hypot(dx, dz);
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(1e-6, horiz)));
        return new float[]{yaw, Math.max(-85f, Math.min(85f, pitch))};
    }

    private static double smoothstep(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    private static Vec3 sampleCatmullRom(List<Vec3> pts, double t) {
        int n = pts.size();
        if (n == 1) return pts.getFirst();
        if (n == 2) return pts.get(0).lerp(pts.get(1), t);

        double scaled = Math.max(0.0, Math.min(1.0, t)) * (n - 1);
        int seg = Math.min(n - 2, (int) Math.floor(scaled));
        double localT = scaled - seg;

        Vec3 p0 = pts.get(Math.max(0, seg - 1));
        Vec3 p1 = pts.get(seg);
        Vec3 p2 = pts.get(seg + 1);
        Vec3 p3 = pts.get(Math.min(n - 1, seg + 2));

        double t2 = localT * localT;
        double t3 = t2 * localT;

        double x = 0.5 * ((2.0 * p1.x())
                + (-p0.x() + p2.x()) * localT
                + (2.0 * p0.x() - 5.0 * p1.x() + 4.0 * p2.x() - p3.x()) * t2
                + (-p0.x() + 3.0 * p1.x() - 3.0 * p2.x() + p3.x()) * t3);
        double y = 0.5 * ((2.0 * p1.y())
                + (-p0.y() + p2.y()) * localT
                + (2.0 * p0.y() - 5.0 * p1.y() + 4.0 * p2.y() - p3.y()) * t2
                + (-p0.y() + 3.0 * p1.y() - 3.0 * p2.y() + p3.y()) * t3);
        double z = 0.5 * ((2.0 * p1.z())
                + (-p0.z() + p2.z()) * localT
                + (2.0 * p0.z() - 5.0 * p1.z() + 4.0 * p2.z() - p3.z()) * t2
                + (-p0.z() + 3.0 * p1.z() - 3.0 * p2.z() + p3.z()) * t3);

        return new Vec3(x, y, z);
    }
}
