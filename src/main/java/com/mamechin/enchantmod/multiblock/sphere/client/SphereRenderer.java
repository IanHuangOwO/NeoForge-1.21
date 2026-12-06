package com.mamechin.enchantmod.multiblock.sphere.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.client.GlowFade;
import com.mamechin.enchantmod.blocks.altar.AltarBlockEntity;
import com.mamechin.enchantmod.multiblock.sphere.SphereCoreBlock;
import com.mamechin.enchantmod.multiblock.client.GhostBlocks;
import com.mamechin.enchantmod.multiblock.sphere.SphereCoreBlockEntity;
import com.mamechin.enchantmod.multiblock.sphere.SphereTiers;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.logging.LogUtils;
import com.mojang.math.Axis;

import java.io.Reader;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderStateShard;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import com.mamechin.enchantmod.items.yggdrasil.YggdrasilItem;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Quaternionf;

/**
 * Draws a formed sphere from its core (Fable's open-cage pack, 2026-12-05, numbers from its README; tier 2 has its own art since
 * 2026-12-06, {@link Tier2Art}), or the build guide of an unformed one.
 * Always moving, on the core's animation clock (faster while the linked altar spins): the cage turns about the vertical once a
 * minute, the 32 gears on it ({@code assets/enchantmod/sphere/gears.json}) tick one tooth a second like clockwork, and the seven outer
 * layers ({@code assets/enchantmod/sphere/layers.json}, Fable's pack of 2026-12-05 that replaced the three rings) each turn about their own axis. The glow layers are drawn at full brightness while the altar enchants. Drawn with the block
 * cutout shader and no back-face culling ({@link #CUTOUT_NO_CULL}) so the far ribs and gears show through the open cage.
 */
public class SphereRenderer implements BlockEntityRenderer<SphereCoreBlockEntity> {
    public static final ModelResourceLocation SHELL = part("sphere_shell"), SHELL_GLOW = part("sphere_shell_glow");
    /** The outer cage layers, inside to outside; their axes and speeds come from {@code sphere/layers.json}. */
    private static final String[] LAYERS = Stream.iterate(1, i -> i + 1).limit(7).map(i -> "sphere_layer_0" + i).toArray(String[]::new);
    private static final String[] GEARS = {"sphere_gear_xl", "sphere_gear_large", "sphere_gear_medium", "sphere_gear_small"};
    private static final float SHELL_DEGREES_PER_SECOND = 6, GEAR_TOOTH = 0.5236F; // radians per tooth of the large gear
    /** The Yggdrasil's models by stage index (Fable's pack, 2026-12-05), drawn in the centre while one is in the sphere. */
    private static final String[] TREE_STAGES = {"seed", "sprout", "sapling", "young_tree", "elder_tree", "yggdrasil"};
    /** The tree turns against the shell (Fable suggests 6 degrees a second; the shell turns the other way at the same rate). */
    private static final float TREE_DEGREES_PER_SECOND = -6, TREE_BOB = 0.05F, TREE_BOB_PERIOD = 6, TREE_SWAY_X = 1.5F, TREE_SWAY_X_PERIOD = 7,
            TREE_SWAY_Z = 1, TREE_SWAY_Z_PERIOD = 9;
    /** The cage is empty to 2.27 blocks from the centre and the world tree reaches 2.79 with its bob, so it is drawn smaller (Fable's README). */
    private static final float TREE_SCALE = 0.8F;
    /** How far Fable's sphere art reaches from the core centre, in blocks: it is drawn for an 11 x 11 x 11 sphere. */
    private static final float ART_RADIUS = 5.5F;

    /** Every model this renderer draws, for registering as additional models. */
    public static final List<ModelResourceLocation> MODELS = Stream.concat(
            Stream.of(Stream.of("sphere_shell"), Stream.of(LAYERS), Stream.of(GEARS)).flatMap(s -> s).flatMap(name -> Stream.of(part(name), part(name + "_glow"))),
            Stream.concat(Stream.of(TREE_STAGES).flatMap(name -> Stream.of(tree(name), tree(name + "_glow"))), Tier2Art.MODELS.stream())).toList();

    /**
     * Block cutout like the wheel's (lit by the light level only), but without back-face culling so the far ribs show through the
     * cage. The entity no-cull type shaded each face by its normal, and Fable's OBJs have none, so much of the sphere came out dark.
     */
    private static final RenderType CUTOUT_NO_CULL = RenderType.create(EnchantMod.MODID + ":sphere_cutout_no_cull", DefaultVertexFormat.BLOCK,
            VertexFormat.Mode.QUADS, RenderType.SMALL_BUFFER_SIZE, true, false, RenderType.CompositeState.builder()
                    .setLightmapState(RenderStateShard.LIGHTMAP).setShaderState(RenderStateShard.RENDERTYPE_CUTOUT_SHADER)
                    .setTextureState(RenderStateShard.BLOCK_SHEET_MIPPED).setCullState(RenderStateShard.NO_CULL).createCompositeState(true));

    private record Gear(ModelResourceLocation model, ModelResourceLocation glow, float x, float y, float z, Quaternionf rotation, float phase, float ratio) {}

    private record Layer(ModelResourceLocation model, ModelResourceLocation glow, float ax, float ay, float az, float degreesPerSecond) {}

    private final List<Gear> gears = loadGears();
    private final List<Layer> layers = loadLayers();
    /** Tier 2's own art (author, 2026-12-06); tiers 0 and 1 draw the earlier sphere art scaled. */
    private final Tier2Art tier2 = new Tier2Art();
    private final GlowFade fade = new GlowFade();

    public SphereRenderer(BlockEntityRendererProvider.Context context) {}

    private static ModelResourceLocation tree(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "item/yggdrasil/" + name));
    }

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "block/sphere/" + name));
    }

    /** Reads the gear placements; renderers are rebuilt on a resource reload, so this follows resource packs. */
    private static List<Gear> loadGears() {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "sphere/gears.json");
        List<Gear> list = new ArrayList<>();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            for (JsonElement e : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("gears")) {
                JsonObject g = e.getAsJsonObject();
                JsonArray pos = g.getAsJsonArray("pos"), q = g.getAsJsonArray("quat");
                String model = g.get("model").getAsString();
                list.add(new Gear(part(model), part(model + "_glow"), pos.get(0).getAsFloat(), pos.get(1).getAsFloat(), pos.get(2).getAsFloat(),
                        new Quaternionf(q.get(0).getAsFloat(), q.get(1).getAsFloat(), q.get(2).getAsFloat(), q.get(3).getAsFloat()),
                        g.get("phase").getAsFloat(), g.get("ratio").getAsFloat()));
            }
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Sphere gears not loaded from {}: {}", file, ex.toString());
        }
        return List.copyOf(list);
    }

    /** Reads the outer layers' axes and speeds; a layer missing from the file stays still. */
    private static List<Layer> loadLayers() {
        ResourceLocation file = ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "sphere/layers.json");
        List<Layer> list = new ArrayList<>();
        try (Reader reader = Minecraft.getInstance().getResourceManager().openAsReader(file)) {
            for (JsonElement e : JsonParser.parseReader(reader).getAsJsonObject().getAsJsonArray("layers")) {
                JsonObject l = e.getAsJsonObject();
                JsonArray axis = l.getAsJsonArray("axis");
                String model = l.get("model").getAsString();
                list.add(new Layer(part(model), part(model + "_glow"), axis.get(0).getAsFloat(), axis.get(1).getAsFloat(), axis.get(2).getAsFloat(),
                        l.get("speed_deg_per_s").getAsFloat()));
            }
        } catch (Exception ex) {
            LogUtils.getLogger().warn("Sphere layers not loaded from {}: {}", file, ex.toString());
            for (String model : LAYERS) list.add(new Layer(part(model), part(model + "_glow"), 0, 1, 0, 0));
        }
        return List.copyOf(list);
    }

    @Override
    public void render(SphereCoreBlockEntity core, float partialTick, PoseStack pose, MultiBufferSource buffer, int ignoredLight, int overlay) {
        var level = core.getLevel();
        if (level == null) return;
        if (!core.getBlockState().getValue(SphereCoreBlock.FORMED)) {
            if (core.guide()) {
                List<GhostBlocks.Cell> cells = new ArrayList<>();
                for (var kind : SphereTiers.PART_KINDS) {
                    SphereTiers.parts(core.getBlockPos(), core.tier(), kind).forEach((pos, block) -> cells.add(new GhostBlocks.Cell(pos, block)));
                }
                SphereTiers.stand(core.getBlockPos(), core.tier()).forEach((pos, block) -> cells.add(new GhostBlocks.Cell(pos, block)));
                GhostBlocks.draw(level, core.getBlockPos(), cells, pose, buffer);
            }
            return;
        }
        AltarBlockEntity altar = core.linkedAltar();
        float strength = core.glow(partialTick); // the glow fades in and out with the spin (author, 2026-12-06)
        GlowFade glow = strength > 0.01F ? fade : null;
        float t = core.seconds(partialTick);
        int reach = SphereTiers.reach(core.tier());
        // the core sits inside the ball, so take the brighter of its cell and the cell just above the top ring
        int inside = LevelRenderer.getLightColor(level, core.getBlockPos()), above = LevelRenderer.getLightColor(level, core.getBlockPos().above(reach + 1));
        int light = LightTexture.pack(Math.max(LightTexture.block(inside), LightTexture.block(above)), Math.max(LightTexture.sky(inside), LightTexture.sky(above)));
        VertexConsumer consumer = buffer.getBuffer(CUTOUT_NO_CULL);
        float snap = Math.min(1, (t - Mth.floor(t)) * 4);
        float gearAngle = (Mth.floor(t) + snap * snap * (3 - 2 * snap)) * GEAR_TOOTH; // one tooth a second, eased

        if (core.tier() == 2 && tier2.loaded()) {
            tier2.render(pose, consumer, t, light, glow);
            drawTree(core, pose, consumer, t, light, glow, tier2.treeScale());
            fade.flush(buffer, strength);
            return;
        }

        // Fable's art fills an 11-block sphere (5.5 from the centre); each tier draws it scaled to its rings (author, 2026-12-06: scaled
        // for now, own art per tier later), and everything below, the tree too, is inside this scale
        float scale = (reach + 0.5F) / ART_RADIUS;
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.scale(scale, scale, scale);
        pose.translate(-0.5, -0.5, -0.5);

        // the shell turns, and the gears ride on it
        pose.pushPose();
        pose.translate(0.5, 0.5, 0.5);
        pose.mulPose(Axis.YP.rotationDegrees(t * SHELL_DEGREES_PER_SECOND));
        pose.translate(-0.5, -0.5, -0.5);
        draw(pose, consumer, SHELL, light, SHELL_GLOW, glow);
        for (Gear g : gears) {
            pose.pushPose();
            pose.translate(g.x(), g.y(), g.z());
            pose.mulPose(g.rotation());
            pose.mulPose(Axis.YP.rotation(g.phase() + g.ratio() * gearAngle));
            draw(pose, consumer, g.model(), light, g.glow(), glow);
            pose.popPose();
        }
        pose.popPose();

        // each outer layer turns about its own axis; they keep to separate radii, so they never touch
        for (Layer l : layers) {
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.mulPose(new Quaternionf().rotateAxis(l.degreesPerSecond() * t * Mth.DEG_TO_RAD, l.ax(), l.ay(), l.az()));
            pose.translate(-0.5, -0.5, -0.5);
            draw(pose, consumer, l.model(), light, l.glow(), glow);
            pose.popPose();
        }

        drawTree(core, pose, consumer, t, light, glow, TREE_SCALE);
        pose.popPose(); // the tier's scale
        fade.flush(buffer, strength);
    }

    /** The Yggdrasil floats in the centre: it turns, bobs and sways about the core's centre (Fable's README numbers), drawn at {@code scale}. */
    private static void drawTree(SphereCoreBlockEntity core, PoseStack pose, VertexConsumer consumer, float t, int light, GlowFade glow, float scale) {
        ItemStack tree = core.tree().getStackInSlot(0);
        if (!tree.isEmpty()) {
            String stage = TREE_STAGES[Mth.clamp(YggdrasilItem.stageIndex(tree), 0, TREE_STAGES.length - 1)];
            pose.pushPose();
            pose.translate(0.5, 0.5, 0.5);
            pose.scale(scale, scale, scale);
            pose.translate(0, TREE_BOB * Mth.sin(t * Mth.TWO_PI / TREE_BOB_PERIOD), 0);
            pose.mulPose(Axis.YP.rotationDegrees(t * TREE_DEGREES_PER_SECOND));
            pose.mulPose(Axis.XP.rotationDegrees(TREE_SWAY_X * Mth.sin(t * Mth.TWO_PI / TREE_SWAY_X_PERIOD)));
            pose.mulPose(Axis.ZP.rotationDegrees(TREE_SWAY_Z * Mth.sin(t * Mth.TWO_PI / TREE_SWAY_Z_PERIOD)));
            pose.translate(-0.5, -0.5, -0.5);
            draw(pose, consumer, tree(stage), light, tree(stage + "_glow"), glow);
            pose.popPose();
        }
    }

    /** Draws a model, and hands its glow layer to {@code glow} (drawn fading at the end) when there is one. */
    static void draw(PoseStack pose, VertexConsumer consumer, ModelResourceLocation location, int light, ModelResourceLocation glowModel, GlowFade glow) {
        Minecraft.getInstance().getBlockRenderer().getModelRenderer().renderModel(pose.last(), consumer, null, Minecraft.getInstance().getModelManager().getModel(location),
                1, 1, 1, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, RenderType.cutout());
        if (glow != null && glowModel != null) glow.add(pose, glowModel);
    }

    /** The whole structure, the guide included; one block more, since tier 2's sphere and crystals reach a little past its cells. */
    @Override
    public AABB getRenderBoundingBox(SphereCoreBlockEntity core) {
        return SphereTiers.bounds(core.getBlockPos(), core.tier()).inflate(1);
    }
}
