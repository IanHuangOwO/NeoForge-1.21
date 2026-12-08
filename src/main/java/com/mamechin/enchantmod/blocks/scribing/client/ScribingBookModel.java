package com.mamechin.enchantmod.blocks.scribing.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.model.Model;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;

/** Scribing Table book: drop-in for vanilla BookModel with clasp, spine bands and a bookmark ribbon. Generated: edit the generator, not this file. Units: model px (1/16 block). */
public class ScribingBookModel extends Model {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(ResourceLocation.fromNamespaceAndPath("enchantmod", "scribing_book"), "main");

    private final ModelPart root;
    private final ModelPart leftCover;
    private final ModelPart rightCover;
    private final ModelPart spine;
    private final ModelPart leftPages;
    private final ModelPart rightPages;
    private final ModelPart flipPageLeft;
    private final ModelPart flipPageRight;
    private final ModelPart spineBands;
    private final ModelPart clasp;
    private final ModelPart ribbon;

    public ScribingBookModel(ModelPart root) {
        super(RenderType::entitySolid);
        this.root = root;
        this.leftCover = root.getChild("left_cover");
        this.rightCover = root.getChild("right_cover");
        this.spine = root.getChild("spine");
        this.leftPages = root.getChild("left_pages");
        this.rightPages = root.getChild("right_pages");
        this.flipPageLeft = root.getChild("flip_page_left");
        this.flipPageRight = root.getChild("flip_page_right");
        this.spineBands = this.spine.getChild("spine_bands");
        this.clasp = this.rightCover.getChild("clasp");
        this.ribbon = root.getChild("ribbon");
    }

    public static LayerDefinition createLayer() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition leftCoverDef = root.addOrReplaceChild("left_cover", CubeListBuilder.create().texOffs(0, 0).addBox(-6F, -5F, -0.005F, 6F, 10F, 0.005F), PartPose.offset(0F, 0F, -1F));
        PartDefinition rightCoverDef = root.addOrReplaceChild("right_cover", CubeListBuilder.create().texOffs(16, 0).addBox(0F, -5F, -0.005F, 6F, 10F, 0.005F), PartPose.offset(0F, 0F, 1F));
        PartDefinition spineDef = root.addOrReplaceChild("spine", CubeListBuilder.create().texOffs(12, 0).addBox(-1F, -5F, -0.01F, 2F, 10F, 0.005F), PartPose.rotation(0F, 1.5708F, 0F));
        PartDefinition leftPagesDef = root.addOrReplaceChild("left_pages", CubeListBuilder.create().texOffs(0, 10).addBox(0F, -4F, -0.99F, 5F, 8F, 1F), PartPose.ZERO);
        PartDefinition rightPagesDef = root.addOrReplaceChild("right_pages", CubeListBuilder.create().texOffs(12, 10).addBox(0F, -4F, -0.01F, 5F, 8F, 1F), PartPose.ZERO);
        PartDefinition flipPageLeftDef = root.addOrReplaceChild("flip_page_left", CubeListBuilder.create().texOffs(24, 10).addBox(0F, -4F, 0F, 5F, 8F, 0.005F), PartPose.ZERO);
        PartDefinition flipPageRightDef = root.addOrReplaceChild("flip_page_right", CubeListBuilder.create().texOffs(24, 10).addBox(0F, -4F, 0F, 5F, 8F, 0.005F), PartPose.ZERO);
        PartDefinition spineBandsDef = spineDef.addOrReplaceChild("spine_bands", CubeListBuilder.create().texOffs(34, 0).addBox(-1.1F, -3.5F, -0.38F, 2.2F, 1F, 0.35F).texOffs(34, 0).addBox(-1.1F, -0.5F, -0.38F, 2.2F, 1F, 0.35F).texOffs(34, 0).addBox(-1.1F, 2.5F, -0.38F, 2.2F, 1F, 0.35F), PartPose.ZERO);
        PartDefinition claspDef = rightCoverDef.addOrReplaceChild("clasp", CubeListBuilder.create().texOffs(34, 4).addBox(5.7F, -1F, -2.05F, 0.5F, 2F, 2.1F).texOffs(34, 4).addBox(4.2F, -1F, 0.02F, 1.8F, 2F, 0.3F), PartPose.ZERO);
        PartDefinition ribbonDef = root.addOrReplaceChild("ribbon", CubeListBuilder.create().texOffs(40, 10).addBox(-0.5F, 0F, 0F, 1F, 3F, 0.005F), PartPose.offset(1.5F, 4F, 0F));
        return LayerDefinition.create(mesh, 64, 32);
    }

    /** Same as vanilla BookModel.setupAnim: open 0 = closed, about 1.1 = fully open; flips 0..1. */
    public void setupAnim(float time, float rightPageFlip, float leftPageFlip, float open) {
        float f = (Mth.sin(time * 0.02F) * 0.1F + 1.25F) * open;
        this.leftCover.yRot = (float) Math.PI + f;
        this.rightCover.yRot = -f;
        this.leftPages.yRot = f;
        this.rightPages.yRot = -f;
        this.flipPageLeft.yRot = f - f * 2.0F * rightPageFlip;
        this.flipPageRight.yRot = f - f * 2.0F * leftPageFlip;
        this.leftPages.x = Mth.sin(f);
        this.rightPages.x = Mth.sin(f);
        this.flipPageLeft.x = Mth.sin(f);
        this.flipPageRight.x = Mth.sin(f);
        this.ribbon.zRot = Mth.sin(time * 0.05F) * 0.08F;
    }

    /** Floating closed book: covers breathe by up to 1.7 degrees, the ribbon sways. seed = any per-book number. */
    public void setupIdle(float time, float seed) {
        this.setupAnim(time, 0.0F, 0.0F, 0.0F);
        float b = (Mth.sin(time * 0.05F + seed) * 0.5F + 0.5F) * 0.03F;
        this.leftCover.yRot = (float) Math.PI + b;
        this.rightCover.yRot = -b;
        this.ribbon.zRot = Mth.sin(time * 0.1F + seed * 1.7F) * 0.15F;
    }

    /** tier 0 = book, 1 = bound book (spine bands), 2 = grand tome (spine bands and clasp). */
    public void setTier(int tier) {
        this.spineBands.visible = tier >= 1;
        this.clasp.visible = tier >= 2;
    }

    @Override
    public void renderToBuffer(PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color) {
        this.root.render(poseStack, buffer, packedLight, packedOverlay, color);
    }
}
