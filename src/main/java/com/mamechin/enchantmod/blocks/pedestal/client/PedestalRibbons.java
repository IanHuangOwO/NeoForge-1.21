package com.mamechin.enchantmod.blocks.pedestal.client;

import java.util.List;
import java.util.function.Function;

import com.mamechin.enchantmod.blocks.pedestal.PedestalBlockEntity;
import com.mamechin.enchantmod.blocks.pedestal.PedestalSpin;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;

import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

/**
 * The enchanting's glyph light (author, 2026-11-23; white with a gold shade; reworked 2026-12-06). While each enchant charges, a ribbon
 * of enchanting-table glyphs flows from every book feeding it, in a wild arc, twisting and swaying, into the centre of the linked
 * altar (author, 2026-12-06; it went to the spinning wheel before). Each enchant: the ribbon flies out of the shelf, its head
 * reaching the altar in {@link #RIBBON_OUT} ticks, and stays joined to the shelf until the enchant's power is in; then its tail leaves
 * the shelf and is pulled into the altar while the next ribbon already flies out. In the finale ({@link PedestalSpin#FINALE}) the last
 * tail is pulled in, then the cube shatters into {@link #SHARDS} small threads that burst out, orbit the item faster and faster while the
 * vortex (author, 2026-11-24, from a reference picture) forms round it, and merge into the item. Glyphs are vanilla's {@code sga_*}
 * particle sprites drawn camera-facing; the sheen, the threads and the vortex are camera-facing strips in vanilla's additive lightning
 * render type.
 */
public final class PedestalRibbons {
    private static final float[] GLYPH = {1.0F, 1.0F, 0.97F}, SHEEN = {1.0F, 0.98F, 0.93F}, GOLD = {1.0F, 0.88F, 0.6F}, CORE = {1.0F, 0.99F, 0.96F};
    private static final float RIBBON_WIDTH = 0.24F, GLYPH_SIZE = 0.085F, FLOW = 0.09F; // blocks per tick along a ribbon
    private static final int LANES = 3;
    /** The cube in the flyer's socket (PedestalRenderer, y 12 to 20 px) and the floating item, relative to the pedestal's corner. */
    private static final Vec3 CUBE = new Vec3(0.5, 1.0, 0.5), ITEM = new Vec3(0.5, 1.625, 0.5);
    /** Ticks for a ribbon's head to reach the altar, and for a charged enchant's tail to be pulled in (the pedestal's, it times the finale). */
    private static final float RIBBON_OUT = 40, RIBBON_IN = PedestalBlockEntity.TRAIL_TICKS;
    /** How many threads the cube shatters into, and the parts of the finale after the pull: burst out, orbit, merge (fractions). */
    private static final int SHARDS = 24, SHARD_TAIL = 10;
    private static final float BURST = 0.15F, MERGE = 0.7F;

    private PedestalRibbons() {}

    /** Draws the ribbons while charging and the shatter, vortex and merge in the finale; {@code pose} is at the pedestal block's corner. */
    public static void draw(PedestalBlockEntity pedestal, float partialTick, PoseStack pose, MultiBufferSource buffer) {
        int phase = pedestal.phase();
        if ((phase != PedestalSpin.CHARGE && phase != PedestalSpin.FINALE) || pedestal.getLevel() == null) return;
        boolean charging = phase == PedestalSpin.CHARGE;
        float t = pedestal.getLevel().getGameTime() + partialTick;
        float into = pedestal.phaseTime(partialTick);
        BlockPos origin = pedestal.getBlockPos();
        Camera camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 cam = camera.getPosition().subtract(Vec3.atLowerCornerOf(origin));
        Vector3f left = camera.getLeftVector(), up = camera.getUpVector();
        Vec3 target = altarCentre(pedestal);

        // particle atlas is owned by ParticleEngine, not ModelManager, so getTextureAtlas() throws for it
        Function<ResourceLocation, TextureAtlasSprite> atlas = ((TextureAtlas) Minecraft.getInstance().getTextureManager().getTexture(TextureAtlas.LOCATION_PARTICLES))::getSprite;
        VertexConsumer glyphs = buffer.getBuffer(RenderType.entityTranslucentEmissive(TextureAtlas.LOCATION_PARTICLES));
        PoseStack.Pose last = pose.last();

        List<Vec3[]> ribbons = new java.util.ArrayList<>();
        // each enchant's ribbons take their own shape, so one book feeding two enchants in a row does not look like one unbroken ribbon
        int seed = pedestal.enchantIndex() * 5;
        if (charging) {
            float head = 1 - sq(1 - ramp(into, 0, RIBBON_OUT)); // the head flies out of the shelf
            List<Vec3> sources = pedestal.visuals().feedSources();
            for (int r = 0; r < sources.size(); r++) ribbon(pedestal, sources.get(r), target, t, r + seed, 0, head, ribbons, glyphs, last, atlas, left, up);
        }
        List<Vec3> trailSources = pedestal.visuals().trailSources();
        if (!trailSources.isEmpty() && into < RIBBON_IN) {
            float tail = sq(ramp(into, 0, RIBBON_IN)); // the last enchant's tail, pulled into the altar
            for (int r = 0; r < trailSources.size(); r++) ribbon(pedestal, trailSources.get(r), target, t, r + seed - 5, tail, 1, ribbons, glyphs, last, atlas, left, up);
        }
        Finale finale = !charging && into >= RIBBON_IN
                ? finale(Mth.clamp((into - RIBBON_IN) / Math.max(1, pedestal.phaseLength() - RIBBON_IN), 0, 1), pedestal.visuals().angle(partialTick) * Mth.DEG_TO_RAD) : null;
        if (finale != null) finaleGlyphs(finale, t, glyphs, last, atlas, left, up);

        // every glyph is written before this: getting another buffer from the source ends the glyphs' buffer (crashed, 2026-12-06)
        VertexConsumer glow = buffer.getBuffer(RenderType.lightning());
        for (Vec3[] ribbon : ribbons) strip(glow, last, ribbon, cam, RIBBON_WIDTH * 1.3F, SHEEN, 0.16F);
        if (finale != null) finaleStrips(finale, glow, last, cam);
    }

    /** The linked altar's centre relative to the pedestal's corner; above the item when no altar is linked. */
    private static Vec3 altarCentre(PedestalBlockEntity pedestal) {
        BlockPos altar = pedestal.altar();
        return altar == null ? ITEM.add(0, 0.7, 0) : Vec3.atCenterOf(altar.subtract(pedestal.getBlockPos()));
    }

    /** One ribbon from the book at {@code source} (world position) into {@code target}; its glyphs now, its sheen into {@code out}. */
    private static void ribbon(PedestalBlockEntity pedestal, Vec3 source, Vec3 target, float t, int index, float tail, float head, List<Vec3[]> out,
            VertexConsumer glyphs, PoseStack.Pose pose, Function<ResourceLocation, TextureAtlasSprite> atlas, Vector3f left, Vector3f up) {
        Vec3 from = source.subtract(Vec3.atLowerCornerOf(pedestal.getBlockPos()));
        out.add(slice(ribbonCentre(from, target, t, index), tail, head));
        ribbonGlyphs(glyphs, pose, atlas, from, target, t, index, tail, head, left, up);
    }

    /** The finale's shapes this frame: each thread's polyline (oldest point first), the vortex strands, and how visible each is. */
    private record Finale(Vec3[][] shards, float fade, Vec3[][] coil, float shown) {}

    /**
     * The finale at {@code u} (0 to 1 from the cube's shatter to the merge): the threads burst out of the cube, orbit the item faster and
     * faster and draw in, then merge into it; the vortex rises while they orbit and fades as they merge.
     */
    private static Finale finale(float u, float spin) {
        Vec3[][] shards = new Vec3[SHARDS][SHARD_TAIL];
        for (int k = 0; k < SHARDS; k++) {
            for (int j = 0; j < SHARD_TAIL; j++) shards[k][j] = shard(k, Math.max(0, u - (SHARD_TAIL - 1 - j) * 0.012F), spin); // head last
        }
        float shown = ramp(u, BURST, 0.2F) * (1 - ramp(u, MERGE + 0.05F, 0.2F));
        return new Finale(shards, 1 - ramp(u, 0.92F, 0.08F), shown > 0 ? coil(ITEM, spin * Mth.RAD_TO_DEG) : new Vec3[0][], shown);
    }

    /** A glyph at each thread's head and glyphs flowing along the vortex. */
    private static void finaleGlyphs(Finale f, float t, VertexConsumer glyphs, PoseStack.Pose pose, Function<ResourceLocation, TextureAtlasSprite> atlas,
            Vector3f left, Vector3f up) {
        for (int k = 0; k < f.shards().length; k++) glyph(glyphs, pose, atlas, f.shards()[k][SHARD_TAIL - 1], GLYPH_SIZE * 0.55F, f.fade(), left, up, k * 7 + 3);
        for (int k = 0; k < f.coil().length; k += 2) flowGlyphs(glyphs, pose, atlas, f.coil()[k], t, f.shown() * 0.7F, 0, 1, GLYPH_SIZE * 0.5F, left, up, 23 + k);
    }

    /** The threads and the vortex as glowing strips. */
    private static void finaleStrips(Finale f, VertexConsumer glow, PoseStack.Pose pose, Vec3 cam) {
        for (Vec3[] line : f.shards()) {
            strip(glow, pose, line, cam, 0.06F, GOLD, 0.35F * f.fade());
            strip(glow, pose, line, cam, 0.02F, CORE, 0.9F * f.fade());
        }
        for (int k = 0; k < f.coil().length; k++) {
            boolean core = k >= VORTEX_STRANDS;
            strip(glow, pose, f.coil()[k], cam, core ? 0.07F : 0.05F, GOLD, (core ? 0.25F : 0.15F) * f.shown());
            strip(glow, pose, f.coil()[k], cam, core ? 0.025F : 0.018F, CORE, (core ? 0.8F : 0.55F) * f.shown());
        }
    }

    /** Where thread {@code k} of the shattered cube is at {@code u}: out from the cube, round the item, into the item. */
    private static Vec3 shard(int k, float u, float spin) {
        float reach = 0.7F + 0.4F * frac(k * 0.618F), height = 0.7F * (frac(k * 0.382F) - 0.5F);
        float r;
        if (u < BURST) r = reach * 1.15F * (1 - cube(1 - u / BURST)); // bursts out, past its orbit
        else if (u < MERGE) r = reach * (1.15F - 0.45F * (u - BURST) / (MERGE - BURST)); // orbits, drawing in
        else r = reach * 0.7F * (1 - smooth((u - MERGE) / (1 - MERGE))); // merges into the item
        float a = spin + k * Mth.TWO_PI / SHARDS + frac(k * 0.271F) + Mth.TWO_PI * (u + 4 * u * u); // faster and faster
        float rise = smooth(Math.min(1, u / BURST)); // from the cube up to the item's height
        double y = Mth.lerp(rise, CUBE.y, ITEM.y + height * r / reach);
        return new Vec3(ITEM.x + Mth.cos(a) * r, y, ITEM.z + Mth.sin(a) * r);
    }

    private static float cube(float x) {
        return x * x * x;
    }

    private static float smooth(float x) {
        x = Mth.clamp(x, 0, 1);
        return x * x * (3 - 2 * x);
    }

    /** 0 before {@code start}, rising to 1 over {@code span} ticks. */
    private static float ramp(float into, float start, float span) {
        return Mth.clamp((into - start) / span, 0, 1);
    }

    private static float sq(float x) {
        return x * x;
    }

    /** The part of a polyline between {@code from} and {@code to} (0 to 1 along its points), resampled to as many points. */
    private static Vec3[] slice(Vec3[] line, float from, float to) {
        if (to <= from) return new Vec3[0];
        Vec3[] out = new Vec3[line.length];
        for (int i = 0; i < out.length; i++) out[i] = at(line, Mth.lerp(i / (float) (out.length - 1), from, to));
        return out;
    }

    private static Vec3 at(Vec3[] line, float s) {
        float f = s * (line.length - 1);
        int k = Math.min(line.length - 2, (int) f);
        return line[k].lerp(line[k + 1], f - k);
    }

    /** Fades a glyph at {@code s} near the ends of the visible part [{@code tail}, {@code head}] and of the whole line. */
    private static float window(float s, float tail, float head) {
        return Mth.clamp(Math.min(s - tail, head - s) / 0.05F, 0, 1) * endFade(s);
    }

    /** A point on the ribbon's arc at {@code s} (0 at the book, 1 at the target), swaying slowly. */
    private static Vec3 arc(Vec3 from, Vec3 to, float s, float t, int index) {
        Vec3 d = to.subtract(from);
        double len = d.length();
        Vec3 side = new Vec3(-d.z, 0, d.x);
        side = side.lengthSqr() < 1e-6 ? new Vec3(1, 0, 0) : side.normalize();
        float sway = 0.8F * Mth.sin(t * 0.07F + index * 1.7F), sway2 = 0.7F * Mth.sin(t * 0.05F + index * 2.3F + 1);
        float lift = 0.3F * Mth.sin(t * 0.06F + index * 0.9F), lift2 = 0.3F * Mth.sin(t * 0.045F + index * 1.4F + 2);
        Vec3 p1 = from.add(d.scale(0.3)).add(0, 0.15 * len + 0.5 + lift, 0).add(side.scale(sway));
        Vec3 p2 = from.add(d.scale(0.7)).add(0, 0.12 * len + 0.4 + lift2, 0).add(side.scale(-sway2));
        float u = 1 - s;
        Vec3 curve = from.scale(u * u * u).add(p1.scale(3 * u * u * s)).add(p2.scale(3 * u * s * s)).add(to.scale(s * s * s));
        // a wild, snaking wiggle on top of the arc, zero at both ends so the ribbon still leaves the book and meets the target
        float envelope = Mth.sin(s * Mth.PI) * (float) Math.min(1, len / 4);
        float wiggle = 0.45F * Mth.sin(s * Mth.TWO_PI * 1.7F + t * 0.11F + index * 1.3F) + 0.2F * Mth.sin(s * Mth.TWO_PI * 3.1F - t * 0.17F + index);
        float bob = 0.35F * Mth.sin(s * Mth.TWO_PI * 1.2F - t * 0.08F + index * 2.1F);
        return curve.add(side.scale(wiggle * envelope)).add(0, bob * envelope, 0);
    }

    private static Vec3[] ribbonCentre(Vec3 from, Vec3 to, float t, int index) {
        Vec3[] points = new Vec3[25];
        for (int i = 0; i < points.length; i++) points[i] = arc(from, to, i / (float) (points.length - 1), t, index);
        return points;
    }

    /** Glyphs in {@link #LANES} lanes across a band that twists along the arc, flowing from the book to the target. */
    private static void ribbonGlyphs(VertexConsumer consumer, PoseStack.Pose pose, Function<ResourceLocation, TextureAtlasSprite> atlas, Vec3 from, Vec3 to,
            float t, int index, float tail, float head, Vector3f left, Vector3f up) {
        if (head <= tail) return;
        double len = Math.max(1, to.subtract(from).length() * 1.2);
        int count = (int) Math.ceil(len * 5);
        for (int lane = 0; lane < LANES; lane++) {
            float offset = (lane - (LANES - 1) / 2F) * RIBBON_WIDTH / (LANES - 1);
            for (int i = 0; i < count; i++) {
                float s = frac(i / (float) count + t * FLOW / (float) len + lane * 0.37F / count);
                if (s < tail || s > head) continue;
                Vec3 p = arc(from, to, s, t, index), ahead = arc(from, to, Math.min(1, s + 0.01F), t, index);
                Vec3 tangent = ahead.subtract(p);
                if (tangent.lengthSqr() < 1e-9) tangent = to.subtract(from);
                Vec3 n = tangent.cross(new Vec3(0, 1, 0));
                n = n.lengthSqr() < 1e-9 ? new Vec3(1, 0, 0) : n.normalize();
                Vec3 b = n.cross(tangent.normalize());
                float twist = s * Mth.TWO_PI * 1.5F + t * 0.12F + index;
                Vec3 at = p.add(n.scale(Mth.cos(twist) * offset)).add(b.scale(Mth.sin(twist) * offset));
                float width = Mth.sqrt(Mth.sin(s * Mth.PI)); // the band narrows to a point at both ends
                glyph(consumer, pose, atlas, at, GLYPH_SIZE * (0.6F + 0.4F * width), window(s, tail, head), left, up, i * 7 + lane * 3 + index * 5);
            }
        }
    }

    /** Glyphs flowing along a polyline from its first point to its last, only between {@code tail} and {@code head}. */
    private static void flowGlyphs(VertexConsumer consumer, PoseStack.Pose pose, Function<ResourceLocation, TextureAtlasSprite> atlas, Vec3[] line, float t,
            float shown, float tail, float head, float size, Vector3f left, Vector3f up, int salt) {
        int count = line.length / 2;
        for (int i = 0; i < count; i++) {
            float s = frac(i / (float) count + t * 0.03F);
            if (s < tail || s > head) continue;
            glyph(consumer, pose, atlas, at(line, s), size, window(s, tail, head) * shown, left, up, i * 5 + salt);
        }
    }

    private static final int VORTEX_STRANDS = 10, CORE_STRANDS = 3;

    /**
     * The vortex round the item: {@link #VORTEX_STRANDS} strands start wide at about the item's height and spiral in, half rising and
     * half sinking, stretching faster along the axis as they tighten; {@link #CORE_STRANDS} tight helices run up the axis. All turn with
     * the pedestal's flyer; the core turns faster.
     */
    private static Vec3[][] coil(Vec3 item, float angleDegrees) {
        float base = angleDegrees * Mth.DEG_TO_RAD;
        Vec3[][] strands = new Vec3[VORTEX_STRANDS + CORE_STRANDS][];
        for (int k = 0; k < VORTEX_STRANDS; k++) {
            float r0 = 0.75F + 0.35F * frac(k * 0.618F), y0 = 0.15F * (frac(k * 0.382F) - 0.5F), dir = k % 2 == 0 ? 1 : -1;
            float phase = k * Mth.TWO_PI / VORTEX_STRANDS, turns = 2.2F + frac(k * 0.73F);
            Vec3[] line = new Vec3[48];
            for (int i = 0; i < line.length; i++) {
                float s = i / (float) (line.length - 1), r = 0.07F + (r0 - 0.07F) * (1 - s) * (1 - s);
                float a = base + phase + s * Mth.TWO_PI * turns;
                line[i] = item.add(Mth.cos(a) * r, y0 + dir * s * s * (dir > 0 ? 1.0F : 0.75F), Mth.sin(a) * r);
            }
            strands[k] = line;
        }
        for (int k = 0; k < CORE_STRANDS; k++) {
            Vec3[] line = new Vec3[40];
            for (int i = 0; i < line.length; i++) {
                float s = i / (float) (line.length - 1), a = base * 2 + s * Mth.TWO_PI * 5 + k * Mth.TWO_PI / CORE_STRANDS;
                line[i] = item.add(Mth.cos(a) * 0.09F, -0.75F + 1.75F * s, Mth.sin(a) * 0.09F);
            }
            strands[VORTEX_STRANDS + k] = line;
        }
        return strands;
    }

    private static void glyph(VertexConsumer consumer, PoseStack.Pose pose, Function<ResourceLocation, TextureAtlasSprite> atlas, Vec3 at, float size,
            float alpha, Vector3f left, Vector3f up, int pick) {
        if (alpha <= 0.02F) return;
        TextureAtlasSprite sprite = atlas.apply(ResourceLocation.withDefaultNamespace("sga_" + (char) ('a' + Math.floorMod(pick, 26))));
        float lx = left.x() * size, ly = left.y() * size, lz = left.z() * size, ux = up.x() * size, uy = up.y() * size, uz = up.z() * size;
        float x = (float) at.x, y = (float) at.y, z = (float) at.z;
        vertex(consumer, pose, x + lx - ux, y + ly - uy, z + lz - uz, sprite.getU0(), sprite.getV1(), alpha);
        vertex(consumer, pose, x - lx - ux, y - ly - uy, z - lz - uz, sprite.getU1(), sprite.getV1(), alpha);
        vertex(consumer, pose, x - lx + ux, y - ly + uy, z - lz + uz, sprite.getU1(), sprite.getV0(), alpha);
        vertex(consumer, pose, x + lx + ux, y + ly + uy, z + lz + uz, sprite.getU0(), sprite.getV0(), alpha);
    }

    private static void vertex(VertexConsumer consumer, PoseStack.Pose pose, float x, float y, float z, float u, float v, float alpha) {
        consumer.addVertex(pose, x, y, z).setColor(GLYPH[0], GLYPH[1], GLYPH[2], alpha).setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY)
                .setLight(LightTexture.FULL_BRIGHT).setNormal(pose, 0, 1, 0);
    }

    /** A polyline as camera-facing quads {@code width} wide, both windings (the lightning type culls back faces). */
    private static void strip(VertexConsumer consumer, PoseStack.Pose pose, Vec3[] points, Vec3 cam, float width, float[] rgb, float alpha) {
        if (alpha <= 0.01F || points.length < 2) return;
        for (int i = 0; i + 1 < points.length; i++) {
            Vec3 p = points[i], q = points[i + 1];
            Vec3 side = q.subtract(p).cross(cam.subtract(p.add(q).scale(0.5)));
            if (side.lengthSqr() < 1e-10) continue;
            side = side.normalize().scale(width / 2);
            float a = alpha * endFade(i / (float) (points.length - 1));
            Vec3[] quad = {p.add(side), p.subtract(side), q.subtract(side), q.add(side)};
            for (int v = 0; v < 4; v++) consumer.addVertex(pose, (float) quad[v].x, (float) quad[v].y, (float) quad[v].z).setColor(rgb[0], rgb[1], rgb[2], a);
            for (int v = 3; v >= 0; v--) consumer.addVertex(pose, (float) quad[v].x, (float) quad[v].y, (float) quad[v].z).setColor(rgb[0], rgb[1], rgb[2], a);
        }
    }

    private static float endFade(float s) {
        return Mth.clamp(Math.min(s, 1 - s) / 0.08F, 0, 1);
    }

    private static float frac(float x) {
        return x - Mth.floor(x);
    }
}
