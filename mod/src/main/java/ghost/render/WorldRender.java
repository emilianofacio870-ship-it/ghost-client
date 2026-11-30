package ghost.render;

import ghost.core.ModuleManager;
import ghost.modules.BlockOverlay;
import ghost.modules.GhostCape;
import ghost.modules.Hitboxes;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayerEntity;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.Identifier;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class WorldRender {
    private static final Identifier CAPE_TEX = Identifier.of("ghostclient", "textures/cape/ghost.png");
    private static long lastNs = System.nanoTime();
    private static float back, side, lift;

    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null) return;
            MatrixStack ms = ctx.matrixStack();
            VertexConsumerProvider vcp = ctx.consumers();
            if (ms == null || vcp == null) return;
            Vec3d cam = ctx.camera().getPos();
            float td = mc.getRenderTickCounter().getTickDelta(true);
            try { cape(mc, ms, vcp, cam, td); } catch (Exception ignored) {}
            try { hitboxes(mc, ms, vcp, cam, td); } catch (Exception ignored) {}
            try { blockOverlay(mc, ms, vcp, cam); } catch (Exception ignored) {}
        });
    }

    // ------------------------------------------------------------------ CAPA
    private static void cape(MinecraftClient mc, MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, float td) {
        GhostCape g = GhostCape.INSTANCE;
        if (g == null || !g.enabled) return;
        if (mc.options.getPerspective().isFirstPerson() && !g.firstPerson.on) return;
        ClientPlayerEntity pl = mc.player;
        long now = System.nanoTime();
        float dt = Math.min(0.1f, (now - lastNs) / 1e9f);
        lastNs = now;
        double time = now / 1e9 * g.animSpeed.num;
        float phys = g.physics.f();

        Vec3d pos = pl.getLerpedPos(td);
        double yr = Math.toRadians(MathHelper.lerpAngleDegrees(td, pl.prevBodyYaw, pl.bodyYaw));
        double fx = -Math.sin(yr), fz = Math.cos(yr);   // hacia adelante
        double rx = -Math.cos(yr), rz = -Math.sin(yr);  // a la derecha del jugador
        double vx = pl.getX() - pl.prevX, vz = pl.getZ() - pl.prevZ, vy = pl.getY() - pl.prevY;
        double vf = (vx * fx + vz * fz) * 20, vr = (vx * rx + vz * rz) * 20;

        // Objetivos de la física: avanzar levanta la capa hacia atrás, caer la hace aletear, planear la tensa
        float tBack = (float) (Math.max(0, vf) * 0.09 + Math.abs(vr) * 0.03);
        float tSide = (float) (-vr * 0.045);
        float tLift = 0f;
        if (pl.isGliding()) { tBack = 1.0f; tLift = 0.3f; }
        else if (vy < -0.1) { tBack += 0.25f; tLift = (float) Math.min(0.4, -vy * 0.8); }
        else if (vy > 0.1) { tBack -= 0.1f; }
        float k = 1f - (float) Math.exp(-dt * 6f);
        back += (MathHelper.clamp(tBack * phys, -0.2f, 1.2f) - back) * k;
        side += (MathHelper.clamp(tSide * phys, -0.6f, 0.6f) - side) * k;
        lift += (tLift * phys - lift) * k;

        float sz = g.size.f();
        double len = 1.0 * sz, wid = 0.66 * sz;
        double ay = 1.38 - (pl.isSneaking() ? 0.25 : 0.0);
        double bx = pos.x - fx * (pl.isSneaking() ? 0.28 : 0.17), by = pos.y + ay, bz = pos.z - fz * (pl.isSneaking() ? 0.28 : 0.17);

        int N = 12;
        double[][] L = new double[N + 1][3], R = new double[N + 1][3];
        for (int i = 0; i <= N; i++) {
            double t = i / (double) N;
            double down = len * t * (1.0 - 0.35 * back * t - 0.2 * lift * t);
            double sway = Math.sin(time * 1.6 + t * 2.0) * 0.025 * t;
            double wave = Math.sin(time * 3.4 - t * 4.6) * 0.04 * t * (0.35 + back * 1.8) * phys;
            double bk = 0.05 * t + back * len * 0.85 * t * t + wave + sway * phys;
            double sd = side * len * t * t + Math.sin(time * 2.1 + t * 2.4) * 0.02 * t * phys;
            double cx = bx - fx * bk + rx * sd - cam.x, cy = by - down + lift * len * 0.25 * t * t - cam.y, cz = bz - fz * bk + rz * sd - cam.z;
            L[i][0] = cx - rx * wid / 2; L[i][1] = cy; L[i][2] = cz - rz * wid / 2;
            R[i][0] = cx + rx * wid / 2; R[i][1] = cy; R[i][2] = cz + rz * wid / 2;
        }

        int frame = g.animated.on ? (int) (time * 8) % 8 : 0;
        float u0 = (frame % 4) * 0.25f + 0.002f, u1 = (frame % 4) * 0.25f + 0.248f;
        float v0 = (frame / 4) * 0.5f + 0.002f, v1 = (frame / 4) * 0.5f + 0.498f;
        int c = MathHelper.clamp(Math.round(255 * g.brightness.f()), 0, 255), a = Math.round(255 * g.opacity.f());
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer vc = vcp.getBuffer(RenderLayer.getEntityTranslucent(CAPE_TEX));
        for (int i = 0; i < N; i++) {
            float va = v0 + (v1 - v0) * (i / (float) N), vb = v0 + (v1 - v0) * ((i + 1) / (float) N);
            vert(vc, m, L[i], u0, va, c, a); vert(vc, m, R[i], u1, va, c, a);
            vert(vc, m, R[i + 1], u1, vb, c, a); vert(vc, m, L[i + 1], u0, vb, c, a);
        }
    }

    private static void vert(VertexConsumer vc, Matrix4f m, double[] p, float u, float v, int c, int a) {
        vc.vertex(m, (float) p[0], (float) p[1], (float) p[2]).color(c, c, c, a).texture(u, v)
            .overlay(OverlayTexture.DEFAULT_UV).light(LightmapTextureManager.MAX_LIGHT_COORDINATE).normal(0f, 1f, 0f);
    }

    // ------------------------------------------------------------------ HITBOXES
    private static void hitboxes(MinecraftClient mc, MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam, float td) {
        Hitboxes h = (Hitboxes) ModuleManager.find("Hitboxes");
        if (h == null || !h.enabled) return;
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer lines = vcp.getBuffer(RenderLayer.getLines());
        VertexConsumer fills = h.fill.on ? vcp.getBuffer(RenderLayer.getDebugFilledBox()) : null;
        for (Entity e : mc.world.getEntities()) {
            if (e == mc.player || e.distanceTo(mc.player) > h.range.num) continue;
            boolean ok = e instanceof PlayerEntity ? h.players.on
                : e instanceof Monster ? h.hostile.on
                : e instanceof LivingEntity ? h.passive.on
                : e instanceof ItemEntity ? h.items.on
                : e instanceof ProjectileEntity && h.projectiles.on;
            if (!ok) continue;
            Vec3d p = e.getLerpedPos(td);
            var b = e.getDimensions(e.getPose()).getBoxAt(p.x, p.y, p.z).expand(h.expand.num);
            box(m, lines, fills, b.minX - cam.x, b.minY - cam.y, b.minZ - cam.z, b.maxX - cam.x, b.maxY - cam.y, b.maxZ - cam.z,
                h.lineColor.color, h.lineAlpha.f(), h.passes.i(), h.fill.on, h.fillColor.color, h.fillAlpha.f());
            if (h.eyeLine.on && e instanceof LivingEntity le) {
                Vec3d eye = le.getLerpedPos(td).add(0, le.getStandingEyeHeight(), 0).subtract(cam), look = le.getRotationVec(td).multiply(2.0);
                int col = h.lineColor.color; float r = ((col >> 16) & 255) / 255f, gg = ((col >> 8) & 255) / 255f, bb = (col & 255) / 255f;
                lines.vertex(m, (float) eye.x, (float) eye.y, (float) eye.z).color(r, gg, bb, h.lineAlpha.f()).normal((float) look.x, (float) look.y, (float) look.z);
                lines.vertex(m, (float) (eye.x + look.x), (float) (eye.y + look.y), (float) (eye.z + look.z)).color(r, gg, bb, h.lineAlpha.f()).normal((float) look.x, (float) look.y, (float) look.z);
            }
        }
    }

    // ------------------------------------------------------------------ BLOCK OVERLAY
    private static void blockOverlay(MinecraftClient mc, MatrixStack ms, VertexConsumerProvider vcp, Vec3d cam) {
        BlockOverlay o = (BlockOverlay) ModuleManager.find("Block Overlay");
        if (o == null || !o.enabled || mc.crosshairTarget == null || mc.crosshairTarget.getType() != HitResult.Type.BLOCK) return;
        BlockPos pos = ((BlockHitResult) mc.crosshairTarget).getBlockPos();
        var shape = mc.world.getBlockState(pos).getOutlineShape(mc.world, pos);
        if (shape.isEmpty()) return;
        Matrix4f m = ms.peek().getPositionMatrix();
        VertexConsumer lines = vcp.getBuffer(RenderLayer.getLines());
        VertexConsumer fills = o.fill.on ? vcp.getBuffer(RenderLayer.getDebugFilledBox()) : null;
        float pulse = o.pulse.on ? 0.65f + 0.35f * (float) Math.sin(System.nanoTime() / 3e8) : 1f;
        double ox = pos.getX() - cam.x, oy = pos.getY() - cam.y, oz = pos.getZ() - cam.z;
        shape.forEachBox((x1, y1, z1, x2, y2, z2) ->
            box(m, lines, fills, ox + x1 - 0.002, oy + y1 - 0.002, oz + z1 - 0.002, ox + x2 + 0.002, oy + y2 + 0.002, oz + z2 + 0.002,
                o.lineColor.color, o.lineAlpha.f() * pulse, o.passes.i(), o.fill.on, o.fillColor.color, o.fillAlpha.f() * pulse));
    }

    // ------------------------------------------------------------------ utilidades de dibujo
    private static void box(Matrix4f m, VertexConsumer lines, VertexConsumer fills, double x1, double y1, double z1, double x2, double y2, double z2,
                            int lc, float la, int passes, boolean fill, int fc, float fa) {
        float r = ((lc >> 16) & 255) / 255f, g = ((lc >> 8) & 255) / 255f, b = (lc & 255) / 255f;
        for (int p = 0; p < passes; p++) {
            double d = p * 0.004;
            double a1 = x1 - d, b1 = y1 - d, c1 = z1 - d, a2 = x2 + d, b2 = y2 + d, c2 = z2 + d;
            edge(m, lines, a1, b1, c1, a2, b1, c1, r, g, b, la); edge(m, lines, a1, b2, c1, a2, b2, c1, r, g, b, la);
            edge(m, lines, a1, b1, c2, a2, b1, c2, r, g, b, la); edge(m, lines, a1, b2, c2, a2, b2, c2, r, g, b, la);
            edge(m, lines, a1, b1, c1, a1, b2, c1, r, g, b, la); edge(m, lines, a2, b1, c1, a2, b2, c1, r, g, b, la);
            edge(m, lines, a1, b1, c2, a1, b2, c2, r, g, b, la); edge(m, lines, a2, b1, c2, a2, b2, c2, r, g, b, la);
            edge(m, lines, a1, b1, c1, a1, b1, c2, r, g, b, la); edge(m, lines, a2, b1, c1, a2, b1, c2, r, g, b, la);
            edge(m, lines, a1, b2, c1, a1, b2, c2, r, g, b, la); edge(m, lines, a2, b2, c1, a2, b2, c2, r, g, b, la);
        }
        if (fill && fills != null) {
            int R = (fc >> 16) & 255, G = (fc >> 8) & 255, B = fc & 255, A = Math.round(255 * fa);
            quad(m, fills, x1, y1, z1, x2, y1, z1, x2, y1, z2, x1, y1, z2, R, G, B, A);
            quad(m, fills, x1, y2, z1, x1, y2, z2, x2, y2, z2, x2, y2, z1, R, G, B, A);
            quad(m, fills, x1, y1, z1, x1, y2, z1, x2, y2, z1, x2, y1, z1, R, G, B, A);
            quad(m, fills, x1, y1, z2, x2, y1, z2, x2, y2, z2, x1, y2, z2, R, G, B, A);
            quad(m, fills, x1, y1, z1, x1, y1, z2, x1, y2, z2, x1, y2, z1, R, G, B, A);
            quad(m, fills, x2, y1, z1, x2, y2, z1, x2, y2, z2, x2, y1, z2, R, G, B, A);
        }
    }

    private static void edge(Matrix4f m, VertexConsumer vc, double x1, double y1, double z1, double x2, double y2, double z2, float r, float g, float b, float a) {
        float nx = (float) (x2 - x1), ny = (float) (y2 - y1), nz = (float) (z2 - z1);
        float len = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (len > 0) { nx /= len; ny /= len; nz /= len; }
        vc.vertex(m, (float) x1, (float) y1, (float) z1).color(r, g, b, a).normal(nx, ny, nz);
        vc.vertex(m, (float) x2, (float) y2, (float) z2).color(r, g, b, a).normal(nx, ny, nz);
    }

    private static void quad(Matrix4f m, VertexConsumer vc, double ax, double ay, double az, double bx, double by, double bz,
                             double cx, double cy, double cz, double dx, double dy, double dz, int r, int g, int b, int a) {
        vc.vertex(m, (float) ax, (float) ay, (float) az).color(r, g, b, a);
        vc.vertex(m, (float) bx, (float) by, (float) bz).color(r, g, b, a);
        vc.vertex(m, (float) cx, (float) cy, (float) cz).color(r, g, b, a);
        vc.vertex(m, (float) dx, (float) dy, (float) dz).color(r, g, b, a);
    }
}
