package com.mamechin.enchantmod.multiblock.sphere.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.client.GlowFade;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Quaternionf;

/**
 * The tier 2 sphere's own art (Fable's altar2 pack, 2026-12-06, numbers from its README): nine nested cages about the core, each turning
 * on its own axis with gears riding on it that spin on their own axles; a great toothed ring at the core's height turning about the
 * vertical; and four clockwork pylons on the stand's corners, each with fifteen gears (one pinion meshing with the ring, a turntable under
 * the crystal) and a crystal floating over its top, turning with the turntable and bobbing. Every model is written in core block
 * coordinates (origin the core block's minimum corner), so nothing is scaled. Tables: {@code assets/enchantmod/sphere/tier2/layers.json}
 * and {@code pylon.json}. Three angles drive it (fix pack, 2026-12-06): the pylon clockwork runs slow, the ring slower, the sphere gears
 * fast; each turns steadily at the table's speed on the core's clock, which runs faster while enchanting. Faces per frame: about 13,100,
 * and 2,800 glow faces while enchanting.
 */
final class Tier2Art {
    private static final String[] CAGES = Stream.iterate(1, i -> i + 1).limit(9).map(i -> "altar2_layer_0" + i).toArray(String[]::new);
    private static final String[] PARTS = {"altar2_gear_tiny", "altar2_gear_small_b", "altar2_gear_small_c", "altar2_gear_medium_b", "altar2_gear_medium_z",
            "altar2_gear_large", "altar2_gear_xl",
            "altar2_pgear_small", "altar2_pgear_medium", "altar2_pgear_large", "altar2_pinion", "altar2_pylon", "altar2_crystal", "altar2_ring"};

    /** Every model of the tier 2 art with its glow, for registering as additional models. */
    static final List<ModelResourceLocation> MODELS = Stream.concat(Stream.of(CAGES), Stream.of(PARTS)).flatMap(n -> Stream.of(model(n), model(n + "_glow"))).toList();

    /** Which shared angle turns a gear: the pylon clockwork's, the great ring's, or the sphere gears'. */
    private enum Drive { PYLON, RING, SPHERE }

    private record Gear(ModelResourceLocation model, ModelResourceLocation glow, float x, float y, float z, Quaternionf rotation, float phase, float ratio, Drive drive) {}

    private record Cage(ModelResourceLocation model, ModelResourceLocation glow, float ax, float ay, float az, float degreesPerSecond, List<Gear> gears) {}

    private final List<Cage> cages = new ArrayList<>();
    private final List<Gear> pylonGears = new ArrayList<>();
    private float pylonX = -5, pylonZ = -5, ringDegreesPerSecond = 1.5F, pylonDegreesPerSecond = 10, sphereDegreesPerSecond = 120;
    private float crystalRatio = -1, crystalBob = 1.5F / 16, crystalBobPeriod = 5;
    private float treeScale = 0.5F;
    private boolean loaded;

    Tier2Art() {
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file("layers.json"))) {
            JsonObject root = JsonParser.parseReader(reader).getAsJsonObject();
            if (root.has("tree_scale")) treeScale = root.get("tree_scale").getAsFloat();
            if (root.has("sphere_gear_speed_deg_per_s")) sphereDegreesPerSecond = root.get("sphere_gear_speed_deg_per_s").getAsFloat();
            for (JsonElement e : root.getAsJsonArray("layers")) {
                JsonObject l = e.getAsJsonObject();
                JsonArray axis = l.getAsJsonArray("axis");
                String name = l.get("model").getAsString();
                List<Gear> gears = new ArrayList<>();
                for (JsonElement g : l.getAsJsonArray("gears")) gears.add(gear(g.getAsJsonObject()));
                cages.add(new Cage(model(name), model(name + "_glow"), axis.get(0).getAsFloat(), axis.get(1).getAsFloat(), axis.get(2).getAsFloat(),
                        l.get("speed_deg_per_s").getAsFloat(), List.copyOf(gears)));
            }
            try (Reader pylon = Minecraft.getInstance().getResourceManager().openAsReader(file("pylon.json"))) {
                JsonObject p = JsonParser.parseReader(pylon).getAsJsonObject();
                JsonArray axis = p.getAsJsonArray("pylon_axis");
                pylonX = axis.get(0).getAsFloat();
                pylonZ = axis.get(1).getAsFloat();
                ringDegreesPerSecond = p.getAsJsonObject("ring").get("suggested_speed_deg_per_s").getAsFloat();
                if (p.has("pylon_gear_speed_deg_per_s")) pylonDegreesPerSecond = p.get("pylon_gear_speed_deg_per_s").getAsFloat();
                JsonObject crystal = p.getAsJsonObject("crystal");
                crystalRatio = crystal.get("ratio").getAsFloat();
                crystalBob = crystal.get("bob_px").getAsFloat() / 16;
                crystalBobPeriod = crystal.get("bob_period_s").getAsFloat();
                for (JsonElement g : p.getAsJsonArray("gears")) pylonGears.add(gear(g.getAsJsonObject()));
            }
            loaded = true;
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Tier 2 sphere art not loaded: {}", ex.toString());
        }
    }

    boolean loaded() {
        return loaded;
    }

    float treeScale() {
        return treeScale;
    }

    private static ResourceLocation file(String name) {
        return ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "sphere/tier2/" + name);
    }

    private static ModelResourceLocation model(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "block/sphere/tier2/" + name));
    }

    private static Gear gear(JsonObject g) {
        JsonArray pos = g.getAsJsonArray("pos"), q = g.getAsJsonArray("quat");
        String name = g.get("model").getAsString();
        return new Gear(model(name), model(name + "_glow"), pos.get(0).getAsFloat(), pos.get(1).getAsFloat(), pos.get(2).getAsFloat(),
                new Quaternionf(q.get(0).getAsFloat(), q.get(1).getAsFloat(), q.get(2).getAsFloat(), q.get(3).getAsFloat()),
                g.get("phase").getAsFloat(), g.get("ratio").getAsFloat(), switch (g.has("angle") ? g.get("angle").getAsString() : "") {
                    case "ringAngle" -> Drive.RING;
                    case "pylonAngle" -> Drive.PYLON;
                    default -> Drive.SPHERE;
                });
    }

    /** Draws everything but the tree at {@code t} seconds on the core's clock. */
    void render(PoseStack pose, VertexConsumer consumer, float t, int light, GlowFade glow) {
        float ringAngle = t * ringDegreesPerSecond * Mth.DEG_TO_RAD, pylonAngle = t * pylonDegreesPerSecond * Mth.DEG_TO_RAD,
                sphereAngle = t * sphereDegreesPerSecond * Mth.DEG_TO_RAD;
        // the cages turn about the core centre on their own axes; their gears ride with them and spin on their own axles
        for (Cage c : cages) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(new Quaternionf().rotateAxis(c.degreesPerSecond() * t * Mth.DEG_TO_RAD, c.ax(), c.ay(), c.az()));
            pose.translate(-0.5, -0.5, -0.5);
            SphereRenderer.draw(pose, consumer, c.model(), light, c.glow(), glow);
            for (Gear g : c.gears()) gear(pose, consumer, g, pylonAngle, ringAngle, sphereAngle, light, glow);
            pose.popPose();
        }

        // the great ring turns about the vertical through the core centre
        pose.pushPose();
        pose.translate(0.5, 0, 0.5);
        pose.mulPose(Axis.YP.rotation(ringAngle));
        pose.translate(-0.5, 0, -0.5);
        SphereRenderer.draw(pose, consumer, model("altar2_ring"), light, model("altar2_ring_glow"), glow);
        pose.popPose();

        // pylon 0 is written at the low x, low z corner; the other three are it turned by 90, 180 and 270 degrees about the core
        float bob = crystalBob * Mth.sin(t * Mth.TWO_PI / crystalBobPeriod);
        for (int i = 0; i < 4; i++) {
            pose.pushPose();
            pose.translate(0.5, 0, 0.5);
            pose.mulPose(Axis.YP.rotationDegrees(i * 90));
            pose.translate(-0.5, 0, -0.5);
            SphereRenderer.draw(pose, consumer, model("altar2_pylon"), light, model("altar2_pylon_glow"), glow);
            for (Gear g : pylonGears) gear(pose, consumer, g, pylonAngle, ringAngle, sphereAngle, light, glow);
            pose.pushPose(); // the crystal floats over the pylon's turntable gear and turns with it about the pylon's axis
            pose.translate(pylonX, bob, pylonZ);
            pose.mulPose(Axis.YP.rotation(crystalRatio * pylonAngle));
            pose.translate(-pylonX, 0, -pylonZ);
            SphereRenderer.draw(pose, consumer, model("altar2_crystal"), light, model("altar2_crystal_glow"), glow);
            pose.popPose();
            pose.popPose();
        }
    }

    private static void gear(PoseStack pose, VertexConsumer consumer, Gear g, float pylonAngle, float ringAngle, float sphereAngle, int light, GlowFade glow) {
        float angle = switch (g.drive()) {
            case PYLON -> pylonAngle;
            case RING -> ringAngle;
            case SPHERE -> sphereAngle;
        };
        pose.pushPose();
        pose.translate(g.x(), g.y(), g.z());
        pose.mulPose(g.rotation());
        pose.mulPose(Axis.YP.rotation(g.phase() + g.ratio() * angle));
        SphereRenderer.draw(pose, consumer, g.model(), light, g.glow(), glow);
        pose.popPose();
    }
}
