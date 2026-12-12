package ghost.cosmetics;

import ghost.core.Compat;
import ghost.modules.Cosmetics;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.Camera;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.util.Identifier;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/** Dibuja en 3D los cosméticos de un jugador (capa con física, máscara, corona, alas, mochila, auras, partículas, mascota). */
public class CosmeticsRenderer {
    private static final double TAU = Math.PI * 2;
    private static final Map<UUID, State> STATES = new HashMap<>();
    private static final Random RND = new Random();

    private static class Particle { double x, y, z, vx, vy, vz, life, max, size; }

    private static class State {
        float back, side, lift, wing = 1f;
        Vec3d pet;
        boolean wasGround = true, air;
        double speed, walkTimer;
        long lastNs;
        final List<Particle> ps = new ArrayList<>();
    }

    private static class Ctx {
        Matrix4f m; Vec3d cam; VertexConsumerProvider vcp; double time; float dt, td;
        Vec3d pos, f, r, up = new Vec3d(0, 1, 0), head, fh, rh, uh, camR, camU;
        boolean sneak; AbstractClientPlayerEntity pl; State st; int quality;
    }

    public static void renderPlayer(MinecraftClient mc, AbstractClientPlayerEntity pl, Equipment eq, boolean self, MatrixStack ms,
                                    VertexConsumerProvider vcp, Camera camera, float td) {
        Cosmetics opt = Cosmetics.INSTANCE;
        State st = STATES.computeIfAbsent(pl.getUuid(), k -> new State());
        long now = System.nanoTime();
        Ctx c = new Ctx();
        c.dt = st.lastNs == 0 ? 0.016f : Math.min(0.1f, (now - st.lastNs) / 1e9f);
        st.lastNs = now;
        c.m = ms.peek().getPositionMatrix(); c.cam = camera.getPos(); c.vcp = vcp; c.time = now / 1e9; c.pl = pl; c.td = td; c.st = st;
        c.quality = opt.quality.idx;
        c.pos = pl.getLerpedPos(td); c.sneak = pl.isSneaking();
        boolean first = self && mc.options.getPerspective().isFirstPerson();

        double yr = Math.toRadians(MathHelper.lerpAngleDegrees(td, pl.prevBodyYaw, pl.bodyYaw));
        c.f = new Vec3d(-Math.sin(yr), 0, Math.cos(yr));
        c.r = new Vec3d(-Math.cos(yr), 0, -Math.sin(yr));
        double hy = Math.toRadians(MathHelper.lerpAngleDegrees(td, pl.prevHeadYaw, pl.headYaw)), hp = Math.toRadians(MathHelper.lerp(td, pl.prevPitch, pl.getPitch()));
        c.fh = new Vec3d(-Math.sin(hy) * Math.cos(hp), -Math.sin(hp), Math.cos(hy) * Math.cos(hp));
        c.rh = new Vec3d(-Math.cos(hy), 0, -Math.sin(hy));
        c.uh = c.rh.crossProduct(c.fh);
        c.head = c.pos.add(0, c.sneak ? 1.43 : 1.55, 0);
        double cy = Math.toRadians(camera.getYaw()), cp = Math.toRadians(camera.getPitch());
        Vec3d cf = new Vec3d(-Math.sin(cy) * Math.cos(cp), -Math.sin(cp), Math.cos(cy) * Math.cos(cp));
        c.camR = new Vec3d(-Math.cos(cy), 0, -Math.sin(cy));
        c.camU = c.camR.crossProduct(cf);

        physics(c, st, pl);

        for (String cat : Equipment.CATS) {
            Equipment.Slot s = eq.slots.get(cat);
            if (s == null || !opt.allows(cat)) continue;
            if (first && !(cat.equals("cape") && opt.firstPerson.on)) continue;
            Catalog.Item it = Catalog.get(cat, s.id);
            if (it == null) continue;
            GcmModel gm = (it.model == null || !opt.models.on) ? null : GcmModel.get(it.model);
            if (gm != null && !cat.equals("cape") && !cat.equals("aura") && !cat.equals("particles")) { model(c, gm, it, s, cat); continue; }   // modelo 3D; si no hay, sigue el dibujo clásico
            Identifier tex = Catalog.texture(it);
            if (tex == null) continue;
            VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(tex));
            switch (cat) {
                case "cape" -> cape(c, vc, it, s);
                case "mask" -> mask(c, vc, it, s);
                case "head" -> headItem(c, vc, it, s);
                case "wings" -> wings(c, vc, it, s);
                case "back" -> back(c, vc, it, s);
                case "aura" -> aura(c, vc, it, s);
                case "particles" -> particles(c, vc, it, s);
                case "pet" -> pet(c, vc, it, s);
                default -> {}
            }
        }
        st.wasGround = !st.air;
    }

    // ------------------------------------------------------------------ modelos 3D (.gcm.json)
    private static final float[] FACE_SHADE = {0.92f, 0.82f, 0.78f, 0.78f, 1.0f, 0.62f};

    private static void acc(Map<String, double[]> m, String k, double[] v) {
        double[] a = m.computeIfAbsent(k, x -> new double[3]);
        a[0] += v[0]; a[1] += v[1]; a[2] += v[2];
    }

    /** Dibuja un cosmético de cubos. Alas: se pliegan al agacharse y aletean en el aire. Mascota: flota a tu lado. */
    private static void model(Ctx c, GcmModel m, Catalog.Item it, Equipment.Slot s, String cat) {
        Identifier tex = Identifier.of("ghostclient", "textures/cosmetics/" + m.textureFile + ".png");
        VertexConsumer vc = c.vcp.getBuffer(RenderLayer.getEntityTranslucent(tex));
        State st = c.st;
        boolean flying = st.air || Compat.gliding(c.pl);
        if (cat.equals("wings")) st.wing += ((c.sneak ? 0f : 1f) - st.wing) * (1f - (float) Math.exp(-c.dt * 5f));
        Map<String, double[]> rotAdd = new HashMap<>(), posAdd = new HashMap<>();
        double[] tmp = new double[3];
        double time = c.time * s.speed;
        for (GcmModel.Anim a : m.anims) {
            double t;
            if (a.driver.equals("open")) { if (!cat.equals("wings")) continue; t = st.wing * a.len; }
            else if (cat.equals("wings") && !flying) t = 0;
            else t = a.loop ? time % a.len : Math.min(time, a.len);
            for (Map.Entry<String, double[][]> e : a.rot.entrySet()) { GcmModel.sample(e.getValue(), t, tmp); acc(rotAdd, e.getKey(), tmp); }
            for (Map.Entry<String, double[][]> e : a.pos.entrySet()) { GcmModel.sample(e.getValue(), t, tmp); acc(posAdd, e.getKey(), tmp); }
        }
        Vec3d o, x, y = c.up, z = c.f.multiply(-1);
        double yOff = 0;
        switch (m.attach) {
            case "head" -> { o = c.head; x = c.rh; y = c.uh; z = c.fh.multiply(-1); yOff = 24; }
            case "pet" -> { o = c.pos.add(c.r.multiply(0.85)).add(0, 1.15 + 0.06 * Math.sin(c.time * 2.2 * s.speed), 0).add(c.f.multiply(0.15)); x = c.r; }
            default -> { o = c.sneak ? c.pos.add(0, -0.1, 0).subtract(c.f.multiply(0.1)) : c.pos; x = c.r; }
        }
        int fr = (s.anim && m.frames > 1) ? (int) Math.floor(c.time * m.fps * s.speed) % m.frames : 0;
        if (fr < 0) fr += m.frames;
        double vOff = fr * (double) m.texH, sheetH = (double) m.texH * m.frames;
        model(c, vc, m.groups, new ArrayList<>(), rotAdd, posAdd, o, x, y, z, yOff, s.size, m.texW, sheetH, vOff, rgba(it, s));
    }

    private static void model(Ctx c, VertexConsumer vc, List<GcmModel.Group> gs, List<double[][]> chain, Map<String, double[]> rotAdd, Map<String, double[]> posAdd,
                              Vec3d o, Vec3d x, Vec3d y, Vec3d z, double yOff, double size, double tw, double th, double vOff, int[] col) {
        for (GcmModel.Group g : gs) {
            double[] ra = rotAdd.get(g.name), pa = posAdd.get(g.name);
            double[] rot = {g.rot[0] + (ra == null ? 0 : ra[0]), g.rot[1] + (ra == null ? 0 : ra[1]), g.rot[2] + (ra == null ? 0 : ra[2])};
            double[] pos = pa == null ? new double[3] : pa;
            List<double[][]> ch = new ArrayList<>(); ch.add(new double[][]{g.pivot, rot, pos}); ch.addAll(chain);   // de dentro hacia fuera
            for (GcmModel.Cube cu : g.cubes) {
                for (int f = 0; f < 6; f++) {
                    double[][] q = GcmModel.corners(cu.from, cu.to, f);
                    for (double[] p : q) {
                        GcmModel.rotate(p, cu.o, cu.r);
                        for (double[][] e : ch) { GcmModel.rotate(p, e[0], e[1]); p[0] += e[2][0]; p[1] += e[2][1]; p[2] += e[2][2]; }
                    }
                    double[] uv = cu.uv[f];
                    float u1 = (float) ((uv[0] + 0.05) / tw), v1 = (float) ((uv[1] + vOff + 0.05) / th), u2 = (float) ((uv[2] - 0.05) / tw), v2 = (float) ((uv[3] + vOff - 0.05) / th);
                    float sh = FACE_SHADE[f]; int r = Math.round(col[0] * sh), gg = Math.round(col[1] * sh), b = Math.round(col[2] * sh);
                    float[][] t = {{u1, v1}, {u2, v1}, {u2, v2}, {u1, v2}};
                    for (int i = 0; i < 4; i++) {
                        double lx = q[i][0] / 16.0 * size, ly = (q[i][1] - yOff) / 16.0 * size, lz = q[i][2] / 16.0 * size;
                        double wx = o.x + x.x * lx + y.x * ly + z.x * lz, wy = o.y + x.y * lx + y.y * ly + z.y * lz, wz = o.z + x.z * lx + y.z * ly + z.z * lz;
                        vc.vertex(c.m, (float) (wx - c.cam.x), (float) (wy - c.cam.y), (float) (wz - c.cam.z)).color(r, gg, b, col[3]).texture(t[i][0], t[i][1])
                            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0f, 1f, 0f);
                    }
                }
            }
            model(c, vc, g.kids, ch, rotAdd, posAdd, o, x, y, z, yOff, size, tw, th, vOff, col);
        }
    }

    // ------------------------------------------------------------------ física compartida
    private static void physics(Ctx c, State st, AbstractClientPlayerEntity pl) {
        double vx = pl.getX() - pl.prevX, vz = pl.getZ() - pl.prevZ, vy = pl.getY() - pl.prevY;
        double vf = (vx * c.f.x + vz * c.f.z) * 20, vr = (vx * c.r.x + vz * c.r.z) * 20;
        st.speed = Math.hypot(vx, vz) * 20; st.air = !pl.isOnGround();
        float tBack = (float) (Math.max(0, vf) * 0.09 + Math.abs(vr) * 0.03), tSide = (float) (-vr * 0.045), tLift = 0f;
        if (Compat.gliding(pl)) { tBack = 1.0f; tLift = 0.3f; }
        else if (vy < -0.1) { tBack += 0.25f; tLift = (float) Math.min(0.4, -vy * 0.8); }
        else if (vy > 0.1) tBack -= 0.1f;
        float k = 1f - (float) Math.exp(-c.dt * 6f);
        st.back += (MathHelper.clamp(tBack, -0.2f, 1.2f) - st.back) * k;
        st.side += (MathHelper.clamp(tSide, -0.6f, 0.6f) - st.side) * k;
        st.lift += (tLift - st.lift) * k;
    }

    // ------------------------------------------------------------------ utilidades de dibujo
    private static float[] uv(Catalog.Item it, Equipment.Slot s, double time) {
        int n = it.cols * it.rows;
        int f = (s.anim && n > 1) ? (int) Math.floor(time * it.fps * s.speed) % n : 0;
        if (f < 0) f += n;
        float cw = 1f / it.cols, ch = 1f / it.rows, u0 = (f % it.cols) * cw + 0.002f, v0 = (f / it.cols) * ch + 0.002f;
        return new float[]{u0, v0, u0 + cw - 0.004f, v0 + ch - 0.004f};
    }
    private static int[] rgba(Catalog.Item it, Equipment.Slot s) { return rgba(it.tint ? s.c1 : 0xFFFFFF, s, 1f); }
    private static int[] rgba(int col, Equipment.Slot s, float alphaMul) {
        float g = s.glow;
        return new int[]{Math.min(255, Math.round(((col >> 16) & 255) * g)), Math.min(255, Math.round(((col >> 8) & 255) * g)),
            Math.min(255, Math.round((col & 255) * g)), Math.max(0, Math.min(255, Math.round(255 * s.opacity * alphaMul)))};
    }
    private static void vert(Ctx c, VertexConsumer vc, Vec3d p, float u, float v, int[] col) {
        vc.vertex(c.m, (float) (p.x - c.cam.x), (float) (p.y - c.cam.y), (float) (p.z - c.cam.z)).color(col[0], col[1], col[2], col[3]).texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0f, 1f, 0f);
    }
    /** a = arriba-izquierda, b = arriba-derecha, cc = abajo-derecha, d = abajo-izquierda. */
    private static void quad(Ctx c, VertexConsumer vc, Vec3d a, Vec3d b, Vec3d cc, Vec3d d, float u0, float v0, float u1, float v1, int[] col) {
        vert(c, vc, a, u0, v0, col); vert(c, vc, b, u1, v0, col); vert(c, vc, cc, u1, v1, col); vert(c, vc, d, u0, v1, col);
    }
    private static void bill(Ctx c, VertexConsumer vc, Vec3d ctr, double size, float[] uv, int[] col, double rot) {
        Vec3d r = c.camR.multiply(Math.cos(rot) * size).add(c.camU.multiply(Math.sin(rot) * size));
        Vec3d u = c.camU.multiply(Math.cos(rot) * size).subtract(c.camR.multiply(Math.sin(rot) * size));
        quad(c, vc, ctr.subtract(r).add(u), ctr.add(r).add(u), ctr.add(r).subtract(u), ctr.subtract(r).subtract(u), uv[0], uv[1], uv[2], uv[3], col);
    }

    // ------------------------------------------------------------------ capa
    private static void cape(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        State st = c.st;
        double time = c.time * s.speed, len = 1.04 * s.size, wid = 0.70 * s.size;   // un poco más grande que la capa oficial para cubrirla
        Vec3d base = c.pos.add(0, 1.38 - (c.sneak ? 0.25 : 0.0), 0).subtract(c.f.multiply(c.sneak ? 0.31 : 0.20));
        int N = 12;
        Vec3d[] L = new Vec3d[N + 1], R = new Vec3d[N + 1];
        for (int i = 0; i <= N; i++) {
            double t = i / (double) N;
            double down = len * t * (1.0 - 0.35 * st.back * t - 0.2 * st.lift * t);
            double sway = Math.sin(time * 1.6 + t * 2.0) * 0.025 * t;
            double wave = Math.sin(time * 3.4 - t * 4.6) * 0.04 * t * (0.35 + st.back * 1.8);
            double bk = 0.05 * t + st.back * len * 0.85 * t * t + wave + sway;
            double sd = st.side * len * t * t + Math.sin(time * 2.1 + t * 2.4) * 0.02 * t;
            Vec3d ctr = base.add(0, -down + st.lift * len * 0.25 * t * t, 0).subtract(c.f.multiply(bk)).add(c.r.multiply(sd));
            L[i] = ctr.subtract(c.r.multiply(wid / 2)); R[i] = ctr.add(c.r.multiply(wid / 2));
        }
        float[] uv = uv(it, s, c.time); int[] col = rgba(it, s);
        for (int i = 0; i < N; i++) {
            float va = uv[1] + (uv[3] - uv[1]) * (i / (float) N), vb = uv[1] + (uv[3] - uv[1]) * ((i + 1) / (float) N);
            quad(c, vc, L[i], R[i], R[i + 1], L[i + 1], uv[0], va, uv[2], vb, col);
        }
    }

    // ------------------------------------------------------------------ máscara (cara)
    private static void mask(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        double h = 0.27 * s.size;
        Vec3d ctr = c.head.add(c.fh.multiply(0.27));
        float[] uv = uv(it, s, c.time);
        quad(c, vc, ctr.subtract(c.rh.multiply(h)).add(c.uh.multiply(h)), ctr.add(c.rh.multiply(h)).add(c.uh.multiply(h)),
            ctr.add(c.rh.multiply(h)).subtract(c.uh.multiply(h)), ctr.subtract(c.rh.multiply(h)).subtract(c.uh.multiply(h)), uv[0], uv[1], uv[2], uv[3], rgba(it, s));
    }

    // ------------------------------------------------------------------ cabeza: coronas, halo, aros, cuernos, orejas, antena, sombrero
    private static void headItem(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        float[] uv = uv(it, s, c.time); int[] col = rgba(it, s);
        double time = c.time * s.speed, sz = s.size;
        String shape = it.shape == null ? "spikes" : it.shape, fx = it.fx == null ? "" : it.fx;
        switch (shape) {
            case "spikes" -> {
                int n = 8; double R = 0.28 * sz, h = 0.28 * sz, w = 0.17 * sz;
                double lift = fx.equals("float") ? 0.18 + 0.05 * Math.sin(time * 2.2) : 0, spin = (fx.equals("float") || fx.equals("spin")) ? time * 0.9 : 0;
                for (int i = 0; i < n; i++) {
                    double a = spin + i * TAU / n;
                    Vec3d rad = c.rh.multiply(Math.cos(a)).add(c.fh.multiply(Math.sin(a))), tan = c.rh.multiply(-Math.sin(a)).add(c.fh.multiply(Math.cos(a)));
                    Vec3d b0 = c.head.add(c.uh.multiply(0.22 + lift)).add(rad.multiply(R));
                    int[] cc = fx.equals("spark") ? rgba(it.tint ? s.c1 : 0xFFFFFF, s, (float) (0.65 + 0.35 * Math.sin(time * 22 + i * 3.1))) : col;
                    Vec3d tip = rad.multiply(0.04).add(c.uh.multiply(h));
                    quad(c, vc, b0.subtract(tan.multiply(w / 2)).add(tip), b0.add(tan.multiply(w / 2)).add(tip), b0.add(tan.multiply(w / 2)), b0.subtract(tan.multiply(w / 2)), uv[0], uv[1], uv[2], uv[3], cc);
                }
            }
            case "halo" -> {
                double hf = 0.36 * sz; Vec3d ctr = c.head.add(0, 0.42 + 0.03 * Math.sin(time * 2.0), 0);
                quad(c, vc, ctr.subtract(c.r.multiply(hf)).add(c.f.multiply(hf)), ctr.add(c.r.multiply(hf)).add(c.f.multiply(hf)), ctr.add(c.r.multiply(hf)).subtract(c.f.multiply(hf)), ctr.subtract(c.r.multiply(hf)).subtract(c.f.multiply(hf)), uv[0], uv[1], uv[2], uv[3], col);
            }
            case "ring" -> {
                double th = time * 1.2, hf = 0.46 * sz;
                Vec3d u1 = c.r.multiply(Math.cos(th)).add(c.f.multiply(Math.sin(th))), v1 = c.r.multiply(-Math.sin(th)).add(c.f.multiply(Math.cos(th)));
                Vec3d ctr = c.head.add(0, 0.12, 0);
                quad(c, vc, ctr.subtract(u1.multiply(hf)).add(v1.multiply(hf)), ctr.add(u1.multiply(hf)).add(v1.multiply(hf)), ctr.add(u1.multiply(hf)).subtract(v1.multiply(hf)), ctr.subtract(u1.multiply(hf)).subtract(v1.multiply(hf)), uv[0], uv[1], uv[2], uv[3], col);
                Vec3d u2 = c.r.multiply(Math.cos(-th * 0.7)).add(c.f.multiply(Math.sin(-th * 0.7)));
                double h2 = 0.42 * sz;
                quad(c, vc, ctr.subtract(u2.multiply(h2)).add(c.up.multiply(h2)), ctr.add(u2.multiply(h2)).add(c.up.multiply(h2)), ctr.add(u2.multiply(h2)).subtract(c.up.multiply(h2)), ctr.subtract(u2.multiply(h2)).subtract(c.up.multiply(h2)), uv[0], uv[1], uv[2], uv[3], col);
            }
            case "horns", "ears" -> {
                boolean horn = shape.equals("horns");
                for (int side = -1; side <= 1; side += 2) {
                    Vec3d b0 = c.head.add(c.rh.multiply((horn ? 0.17 : 0.14) * side)).add(c.uh.multiply(horn ? 0.2 : 0.22)).add(c.fh.multiply(horn ? 0 : 0.04));
                    double h = (horn ? 0.4 : 0.26) * sz, w = (horn ? 0.14 : 0.24) * sz;
                    Vec3d wd = horn ? c.fh.multiply(w / 2) : c.rh.multiply(w / 2);
                    Vec3d top = c.uh.multiply(h).add(c.rh.multiply(side * (horn ? 0.12 : 0.05) * sz));
                    float ua = side > 0 ? uv[0] : uv[2], ub = side > 0 ? uv[2] : uv[0];
                    quad(c, vc, b0.subtract(wd.multiply(0.5)).add(top), b0.add(wd.multiply(0.5)).add(top), b0.add(wd), b0.subtract(wd), ua, uv[1], ub, uv[3], col);
                }
            }
            case "antenna" -> {
                Vec3d b0 = c.head.add(c.rh.multiply(0.1)).add(c.uh.multiply(0.24));
                double h = 0.5 * sz, w = 0.07, sw = Math.sin(time * 2.0) * 0.03;
                Vec3d top = c.uh.multiply(h).add(c.rh.multiply(sw));
                int[] pc = rgba(it.tint ? s.c1 : 0xFFFFFF, s, (float) (0.75 + 0.25 * Math.sin(time * 4)));
                for (Vec3d axis : new Vec3d[]{c.rh, c.fh}) {
                    Vec3d wd = axis.multiply(w);
                    quad(c, vc, b0.subtract(wd).add(top), b0.add(wd).add(top), b0.add(wd), b0.subtract(wd), uv[0], uv[1], uv[2], uv[3], pc);
                }
            }
            case "cone" -> {
                double R = 0.34 * sz, h = 0.65 * sz;
                Vec3d b0 = c.head.add(c.uh.multiply(0.2)), apex = b0.add(c.uh.multiply(h)).add(c.rh.multiply(Math.sin(time) * 0.03));
                for (int i = 0; i < 8; i++) {
                    double a0 = i * TAU / 8, a1 = (i + 1) * TAU / 8;
                    Vec3d p0 = b0.add(c.rh.multiply(Math.cos(a0) * R)).add(c.fh.multiply(Math.sin(a0) * R)), p1 = b0.add(c.rh.multiply(Math.cos(a1) * R)).add(c.fh.multiply(Math.sin(a1) * R));
                    float ua = uv[0] + (uv[2] - uv[0]) * i / 8f, ub = uv[0] + (uv[2] - uv[0]) * (i + 1) / 8f;
                    quad(c, vc, apex, apex, p1, p0, ua, uv[1], ub, uv[3], col);
                }
            }
            default -> {}
        }
    }

    // ------------------------------------------------------------------ alas
    private static void wings(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        State st = c.st;
        double time = c.time * s.speed, flap = 0.5 + 0.5 * Math.sin(time * 2.6);
        double moving = Math.min(1.0, st.speed * 0.25);
        double open = Compat.gliding(c.pl) ? 1.0 : Math.min(1.0, 0.22 + 0.3 * flap * (0.35 + moving) + (st.air ? 0.3 : 0.0));
        double fold = 1.0 - open;
        Vec3d anchor = c.pos.add(0, c.sneak ? 1.15 : 1.38, 0).subtract(c.f.multiply(0.17));
        double L = 0.95 * s.size, Hh = 0.9 * s.size;
        int M = 6;
        float[] uv = uv(it, s, c.time); int[] col = rgba(it, s);
        for (int side = -1; side <= 1; side += 2) {
            Vec3d p = anchor;
            Vec3d[] top = new Vec3d[M + 1], bot = new Vec3d[M + 1];
            for (int k = 0; k <= M; k++) {
                double t = k / (double) M;
                top[k] = p.add(0, Hh * 0.5 * (1 - 0.45 * t) + flap * 0.28 * t, 0);
                bot[k] = p.add(0, -Hh * 0.5 * (1 - 0.1 * t) + flap * 0.28 * t, 0);
                double ang = 0.15 + fold * 1.2 + k * 0.1 * (0.5 + flap);
                Vec3d dir = c.r.multiply(side * Math.cos(ang)).subtract(c.f.multiply(Math.sin(ang)));
                p = p.add(dir.multiply(L / M));
            }
            for (int k = 0; k < M; k++) {
                float ua = uv[0] + (uv[2] - uv[0]) * k / (float) M, ub = uv[0] + (uv[2] - uv[0]) * (k + 1) / (float) M;
                quad(c, vc, top[k], top[k + 1], bot[k + 1], bot[k], ua, uv[1], ub, uv[3], col);
            }
        }
    }

    // ------------------------------------------------------------------ mochilas y reactor
    private static void back(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        float[] uv = uv(it, s, c.time); int[] col = rgba(it, s);
        Vec3d ctr = c.pos.add(0, c.sneak ? 1.0 : 1.18, 0).subtract(c.f.multiply(0.27));
        if ("core".equals(it.shape)) {
            double pulse = 0.9 + 0.1 * Math.sin(c.time * 3 * s.speed);
            bill(c, vc, ctr.add(0, 0.08, 0), 0.2 * s.size * pulse, uv, col, c.time * s.speed);
            return;
        }
        double hw = 0.17 * s.size, hh = 0.26 * s.size, hd = 0.09 * s.size;
        int[][] F = {{-1, 1, -1, 1, 1, -1, 1, -1, -1, -1, -1, -1}, {-1, 1, 1, 1, 1, 1, 1, -1, 1, -1, -1, 1}, {-1, 1, -1, -1, 1, 1, -1, -1, 1, -1, -1, -1},
            {1, 1, 1, 1, 1, -1, 1, -1, -1, 1, -1, 1}, {-1, 1, -1, 1, 1, -1, 1, 1, 1, -1, 1, 1}, {-1, -1, 1, 1, -1, 1, 1, -1, -1, -1, -1, -1}};
        for (int[] f : F) {
            Vec3d[] v = new Vec3d[4];
            for (int i = 0; i < 4; i++) v[i] = ctr.add(c.r.multiply(hw * f[i * 3])).add(c.up.multiply(hh * f[i * 3 + 1])).add(c.f.multiply(hd * f[i * 3 + 2]));
            quad(c, vc, v[0], v[1], v[2], v[3], uv[0], uv[1], uv[2], uv[3], col);
        }
    }

    // ------------------------------------------------------------------ aura
    private static void aura(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        int n = 6 + c.quality * 4;
        double time = c.time * s.speed;
        for (int i = 0; i < n; i++) {
            double a = time * 1.4 + i * TAU / n, rad = 0.55 * s.size, y = ((i * 0.19 + time * 0.3) % 1.0) * 1.9;
            Vec3d p = c.pos.add(c.r.multiply(Math.cos(a) * rad)).add(c.f.multiply(Math.sin(a) * rad)).add(0, y, 0);
            int[] col = rgba(it.tint ? (i % 2 == 0 ? s.c1 : s.c2) : 0xFFFFFF, s, (float) Math.sin(Math.min(1.0, y / 1.9) * Math.PI));
            bill(c, vc, p, 0.16 * s.size * (0.65 + 0.35 * Math.sin(time * 3 + i)), uv(it, s, c.time + i * 0.13), col, time + i);
        }
    }

    // ------------------------------------------------------------------ partículas decorativas
    private static void spawn(State st, double x, double y, double z, double vx, double vy, double vz, double life, double size) {
        if (st.ps.size() > 150) return;
        Particle p = new Particle();
        p.x = x; p.y = y; p.z = z; p.vx = vx; p.vy = vy; p.vz = vz; p.max = life; p.size = size;
        st.ps.add(p);
    }

    private static void particles(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        State st = c.st;
        String fx = it.fx == null ? "ambient" : it.fx;
        float[] uv = uv(it, s, c.time);
        double time = c.time * s.speed;
        if (fx.equals("ambient")) {
            int n = 8 + c.quality * 6;
            for (int i = 0; i < n; i++) {
                double ph = (time * 0.25 + i * 0.137) % 1.0, a = i * 2.399 + time * 0.2, rad = 0.35 + 0.55 * ((i * 0.61) % 1.0);
                Vec3d p = c.pos.add(Math.cos(a) * rad, ph * 2.0, Math.sin(a) * rad);
                bill(c, vc, p, 0.09 * s.size * (0.6 + 0.4 * Math.sin(time * 4 + i)), uv, rgba(it.tint ? (i % 3 == 0 ? s.c2 : s.c1) : 0xFFFFFF, s, (float) Math.sin(ph * Math.PI)), time + i);
            }
            return;
        }
        if (fx.equals("walk")) {
            st.walkTimer += c.dt;
            if (!st.air && st.speed > 1.2 && st.walkTimer > 0.07) {
                st.walkTimer = 0;
                spawn(st, c.pos.x + (RND.nextDouble() - .5) * .25, c.pos.y + 0.05, c.pos.z + (RND.nextDouble() - .5) * .25, (RND.nextDouble() - .5) * .3, .25 + RND.nextDouble() * .2, (RND.nextDouble() - .5) * .3, .5 + RND.nextDouble() * .4, .14 * s.size);
            }
        } else if (fx.equals("jump") && (st.wasGround == st.air)) {
            int n = 8 + c.quality * 6;
            for (int i = 0; i < n; i++) {
                double a = RND.nextDouble() * TAU, sp = .8 + RND.nextDouble() * .8;
                spawn(st, c.pos.x, c.pos.y + 0.1, c.pos.z, Math.cos(a) * sp, .5 + RND.nextDouble() * .8, Math.sin(a) * sp, .5 + RND.nextDouble() * .4, .1 * s.size);
            }
        }
        for (Iterator<Particle> iter = st.ps.iterator(); iter.hasNext(); ) {
            Particle p = iter.next();
            p.life += c.dt;
            if (p.life >= p.max) { iter.remove(); continue; }
            p.x += p.vx * c.dt; p.y += p.vy * c.dt; p.z += p.vz * c.dt; p.vy -= 0.8 * c.dt; p.vx *= 0.97; p.vz *= 0.97;
            double k = 1 - p.life / p.max;
            bill(c, vc, new Vec3d(p.x, p.y, p.z), p.size * (0.5 + 0.5 * k), uv, rgba(it.tint ? s.c1 : 0xFFFFFF, s, (float) k), p.life * 3);
        }
    }

    // ------------------------------------------------------------------ mascota
    private static void pet(Ctx c, VertexConsumer vc, Catalog.Item it, Equipment.Slot s) {
        State st = c.st;
        double time = c.time * s.speed;
        Vec3d target = c.pos.add(c.r.multiply(0.75)).subtract(c.f.multiply(0.1)).add(0, 1.55 + 0.1 * Math.sin(time * 2.0), 0);
        if (st.pet == null || st.pet.squaredDistanceTo(target) > 36) st.pet = target;
        st.pet = st.pet.add(target.subtract(st.pet).multiply(1 - Math.exp(-c.dt * 4.0)));
        bill(c, vc, st.pet, 0.22 * s.size, uv(it, s, c.time), rgba(it, s), 0);
    }
}
