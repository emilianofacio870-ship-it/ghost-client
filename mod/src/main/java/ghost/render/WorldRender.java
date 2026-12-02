package ghost.render;

import ghost.core.ModuleManager;
import ghost.cosmetics.CosmeticsRenderer;
import ghost.cosmetics.Equipment;
import ghost.cosmetics.CosmeticsSync;
import ghost.cosmetics.LocalCosmetics;
import ghost.modules.BlockOverlay;
import ghost.modules.Cosmetics;
import ghost.modules.Hitboxes;
import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderEvents;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LivingEntity;
import net.minecraft.entity.mob.Monster;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.joml.Matrix4f;

public class WorldRender {
    public static void init() {
        WorldRenderEvents.AFTER_ENTITIES.register(ctx -> {
            MinecraftClient mc = MinecraftClient.getInstance();
            if (mc.world == null || mc.player == null) return;
            MatrixStack ms = ctx.matrixStack();
            VertexConsumerProvider vcp = ctx.consumers();
            if (ms == null || vcp == null) return;
            Vec3d cam = ctx.camera().getPos();
            float td = mc.getRenderTickCounter().getTickDelta(true);
            try { cosmetics(mc, ms, vcp, ctx.camera(), td); } catch (Exception ignored) {}
            try { hitboxes(mc, ms, vcp, cam, td); } catch (Exception ignored) {}
            try { blockOverlay(mc, ms, vcp, cam); } catch (Exception ignored) {}
        });
    }

    // ------------------------------------------------------------------ COSMÉTICOS
    private static void cosmetics(MinecraftClient mc, MatrixStack ms, VertexConsumerProvider vcp, net.minecraft.client.render.Camera camera, float td) {
        Cosmetics m = Cosmetics.INSTANCE;
        if (m == null || !m.enabled) return;
        LocalCosmetics.tick();
        double max2 = m.maxDist.num * m.maxDist.num;
        for (AbstractClientPlayerEntity p : mc.world.getPlayers()) {
            boolean self = p == mc.player;
            Equipment eq = self ? (m.showMine.on ? LocalCosmetics.mine : null) : (m.showOthers.on ? CosmeticsSync.others.get(p.getUuid()) : null);
            if (eq == null || eq.isEmpty() || p.isInvisible() || p.isSpectator()) continue;
            if (!self && p.squaredDistanceTo(mc.player) > max2) continue;
            CosmeticsRenderer.renderPlayer(mc, p, eq, self, ms, vcp, camera, td);
        }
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

    // ------------------------------------------------------------------ utilidades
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
