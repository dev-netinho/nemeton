package dev.nemeton.domain;

import java.util.List;

public final class CinematicPath {
    public static final int TOTAL_TICKS = 300;
    public static final int ACT_TICKS = 75;
    public static final int GLIDE_START_OFFSET = 2;
    public static final int SEGMENT_TICKS = 35;
    public static final int MAX_TITLE_LENGTH = 16;
    public static final int MAX_SUBTITLE_LENGTH = 34;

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

    public record Keyframe(Vec3 eye, Vec3 look) { }

    public record Act(
            int index,
            int startTick,
            int endTick,
            String title,
            String subtitle,
            List<Keyframe> keyframes,
            Keyframe bedrockShot
    ) {
        public boolean contains(int tick) {
            return tick >= startTick && tick < endTick;
        }

        public CameraPose keyframePose(int keyframeIndex) {
            int idx = Math.max(0, Math.min(keyframes.size() - 1, keyframeIndex));
            Keyframe kf = keyframes.get(idx);
            float[] angles = lookAngles(kf.eye(), kf.look());
            return new CameraPose(kf.eye().x(), kf.eye().y(), kf.eye().z(), angles[0], angles[1], index);
        }
    }

    private static final List<Act> ACTS = List.of(
            new Act(
                    0, 0, ACT_TICKS,
                    "NEMETON",
                    "A Clareira · Zona Segura",
                    List.of(
                            new Keyframe(new Vec3(0.4, 3.3, 27.5), new Vec3(0.0, 5.4, 0.0)),
                            new Keyframe(new Vec3(0.7, 3.8, 17.5), new Vec3(0.0, 5.2, 0.0)),
                            new Keyframe(new Vec3(4.8, 5.8, 12.8), new Vec3(0.0, 5.0, 0.0))
                    ),
                    new Keyframe(new Vec3(0.6, 4.2, 18.0), new Vec3(0.0, 5.2, 0.0))
            ),
            new Act(
                    1, ACT_TICKS, ACT_TICKS * 2,
                    "BASES & MERCADO",
                    "Santuário 100% · Esmeraldas",
                    List.of(
                            new Keyframe(new Vec3(2.8, 7.6, 25.0), new Vec3(16.0, 3.6, 21.0)),
                            new Keyframe(new Vec3(6.2, 7.8, 18.5), new Vec3(19.0, 3.6, 15.5)),
                            new Keyframe(new Vec3(8.5, 7.8, 12.5), new Vec3(22.0, 3.6, 10.0))
                    ),
                    new Keyframe(new Vec3(5.8, 7.6, 19.5), new Vec3(18.5, 3.6, 16.5))
            ),
            new Act(
                    2, ACT_TICKS * 2, ACT_TICKS * 3,
                    "CLÃS & BOSSES",
                    "Cerco 24/7 · Nemeton+ · Relíquias",
                    List.of(
                            new Keyframe(new Vec3(23.5, 8.8, -4.5), new Vec3(18.0, 4.0, -16.5)),
                            new Keyframe(new Vec3(15.0, 9.4, -9.5), new Vec3(10.5, 4.6, -22.5)),
                            new Keyframe(new Vec3(6.5, 9.8, -17.0), new Vec3(0.0, 5.8, -34.0))
                    ),
                    new Keyframe(new Vec3(15.5, 9.2, -9.0), new Vec3(11.0, 4.6, -22.0))
            ),
            new Act(
                    3, ACT_TICKS * 3, TOTAL_TICKS,
                    "SUA JORNADA",
                    "Coroa · Apoiador · /tutorial",
                    List.of(
                            new Keyframe(new Vec3(1.0, 16.2, 31.0), new Vec3(0.0, 5.2, 8.0)),
                            new Keyframe(new Vec3(0.6, 8.6, 22.8), new Vec3(0.0, 4.8, 3.0)),
                            new Keyframe(new Vec3(0.1, 2.62, 16.0), new Vec3(0.0, 3.2, 0.0))
                    ),
                    new Keyframe(new Vec3(0.8, 9.5, 24.5), new Vec3(0.0, 4.8, 4.0))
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
        int local = clamped - act.startTick();
        CameraPose p0 = act.keyframePose(0);
        CameraPose p1 = act.keyframePose(1);
        CameraPose p2 = act.keyframePose(2);

        if (local <= GLIDE_START_OFFSET) {
            return p0;
        }
        int seg1End = GLIDE_START_OFFSET + SEGMENT_TICKS;
        if (local <= seg1End) {
            double u = (local - GLIDE_START_OFFSET) / (double) SEGMENT_TICKS;
            return lerpPose(p0, p1, u);
        }
        int seg2End = seg1End + SEGMENT_TICKS;
        if (local <= seg2End) {
            double u = (local - seg1End) / (double) SEGMENT_TICKS;
            return lerpPose(p1, p2, u);
        }
        return p2;
    }

    public static CameraPose sampleBedrockAct(int actIndex) {
        int idx = Math.max(0, Math.min(ACTS.size() - 1, actIndex));
        Act act = ACTS.get(idx);
        Keyframe shot = act.bedrockShot();
        float[] angles = lookAngles(shot.eye(), shot.look());
        return new CameraPose(shot.eye().x(), shot.eye().y(), shot.eye().z(),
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

    private static CameraPose lerpPose(CameraPose a, CameraPose b, double t) {
        double u = Math.max(0.0, Math.min(1.0, t));
        return new CameraPose(
                a.dx() + (b.dx() - a.dx()) * u,
                a.dy() + (b.dy() - a.dy()) * u,
                a.dz() + (b.dz() - a.dz()) * u,
                (float) (a.yaw() + (b.yaw() - a.yaw()) * u),
                (float) (a.pitch() + (b.pitch() - a.pitch()) * u),
                a.actIndex()
        );
    }
}
