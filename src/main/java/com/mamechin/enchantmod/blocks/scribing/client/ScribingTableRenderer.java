package com.mamechin.enchantmod.blocks.scribing.client;

import com.mamechin.enchantmod.EnchantMod;
import com.mamechin.enchantmod.balance.ScribingBalance;
import com.mamechin.enchantmod.blocks.scribing.BookScribing;
import com.mamechin.enchantmod.blocks.scribing.ScribingTableBlockEntity;
import com.mamechin.enchantmod.items.books.Books;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import org.joml.Quaternionf;
import org.joml.Vector3f;

import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * Draws the scribing table's inkwell, quill and books; the books use Fable's {@link ScribingBookModel} at 3/4 size, with a cover
 * per book tier (author, 2026-12-08). Waiting books wander
 * closed in the 3 x 3 x 5 space over the table ({@link com.mamechin.enchantmod.blocks.scribing.BookFloat}), each facing the way it
 * drifts. The book being written flies down onto the table, opens on a page lying open toward the viewer, and shines, with small dragon-like light rays, in one rarity colour after another, from
 * common up to its rolled rarity, until the server drops it.
 */
public class ScribingTableRenderer implements BlockEntityRenderer<ScribingTableBlockEntity> {
    /** Shine colours by rarity: common white, uncommon green, rare blue, very rare gold. */
    private static final int[] RARITY_COLORS = {0xFFFFFF, 0x55FF55, 0x55AAFF, 0xFFC830};
    /** Light rays round the shining book, like the ender dragon's death rays but small (author, 2026-12-08). */
    private static final float HALF_SQRT_3 = (float) (Math.sqrt(3.0) / 2.0);
    private static final int RAYS_BASE = 8, RAYS_PER_STEP = 5;  // rays at common, and more for each rarity step reached
    private static final float RAY_MIN = 0.3F, RAY_SPREAD = 0.6F, RAY_PER_STEP = 0.2F; // length in blocks: base, random extra, extra per step
    private static final float RAY_GROW_TICKS = 8.0F, RAY_SPIN = 0.03F;               // ticks for the rays to come out; spin, radians a tick
    /**
     * Halo: the book drawn again, a little larger, in plain additive light of the shine colour. The tint alone multiplies the texture, so
     * white (common) changed nothing and green barely showed on dark leather (author, 2026-12-08: "the books don't change colour").
     */
    private static final float HALO_SCALE = 1.12F, HALO_ALPHA = 0.55F;
    /** Waiting books reading now and then: cycle and reading length, and the open/close time, in ticks. */
    private static final float READ_CYCLE = 300.0F, READ_TICKS = 90.0F, READ_EASE = 15.0F;
    private static final float BOOK_SCALE = 0.75F;
    /** Tilt of the open book on the table, from upright (0) to flat (90): open and slanted a little toward the viewer. */
    private static final float DESK_TILT = 72.0F;
    /** Width the inkwell item is drawn at, in px: it stands on its brass ring, 2.77 px across the flats (author, 2026-12-08: on the rim; ring shrunk to fit). */
    private static final float INKWELL_PX = 2.8F;
    /** Scale of the quill item standing in its cup: about 7.9 px from nib to tip. */
    private static final float QUILL_SCALE = 0.35F;

    /** Book covers by book tier: vanilla book, Bound Book, Grand Tome (Fable's scribing table pack, 2026-12-08). */
    private static final ResourceLocation[] BOOK_TEXTURES = {texture("book"), texture("bound_book"), texture("grand_tome")};

    private final ScribingBookModel book;
    private final ItemRenderer items;

    public ScribingTableRenderer(BlockEntityRendererProvider.Context context) {
        book = new ScribingBookModel(context.bakeLayer(ScribingBookModel.LAYER));
        items = context.getItemRenderer();
    }

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(EnchantMod.MODID, "textures/entity/scribing_book/" + name + ".png");
    }

    /** The cover for a book stack; anything unknown gets the plain book's. */
    private static VertexConsumer cover(MultiBufferSource buffers, ItemStack stack) {
        int tier = Math.max(0, Books.tier(stack));
        return buffers.getBuffer(RenderType.entitySolid(BOOK_TEXTURES[tier]));
    }

    @Override
    public void render(ScribingTableBlockEntity table, float partialTick, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = table.getLevel();
        if (level == null) return;
        float time = level.getGameTime() + partialTick;
        Vec3 top = new Vec3(0.5, ScribingTableBlockEntity.TOP, 0.5);
        drawTools(table, pose, buffers, light, overlay);

        for (int slot = 0; slot < table.books().getSlots(); slot++) {
            ItemStack stack = table.books().getStackInSlot(slot);
            if (stack.isEmpty()) continue;
            Vec3 at = table.floatSpot(slot, time), ahead = table.floatSpot(slot, time + 10);
            float yaw = (float) Math.atan2(ahead.x - at.x, ahead.z - at.z); // face the way it drifts
            book.setTier(Books.tier(stack));
            if (!idleRead(table.getBlockPos().asLong(), slot, time)) book.setupIdle(time, slot * 2.3F);
            draw(pose, cover(buffers, stack), top.add(at), yaw, 80.0F, light, 0xFFFFFFFF);
        }

        ScribingTableBlockEntity.Writing w = table.writing();
        if (w != null) drawWriting(table, w, time, top, pose, buffers, light);
    }

    /**
     * The inkwell and quill in the table's slots, on the fittings of Fable's revision 3 (2026-12-08; px, facing north, turned with
     * the table): the inkwell standing on the brass ring at the back-left (centre x 11, z 13, rim 0.2 px above the top; drawn about 2.8 px
     * wide, author: on the rim), the quill standing upright in the cup at the back-right, its nib on the cup floor (x 5, 0.2 px above the top,
     * z 13), so about 1.8 px of it is hidden. Both sprites face the table's front.
     */
    private void drawTools(ScribingTableBlockEntity table, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        Level level = table.getLevel();
        ItemStack inkwell = table.inventory().getStackInSlot(ScribingTableBlockEntity.INKWELL);
        ItemStack quill = table.inventory().getStackInSlot(ScribingTableBlockEntity.QUILL);
        if (inkwell.isEmpty() && quill.isEmpty()) return;
        pose.pushPose();
        pose.translate(0.5, 0, 0.5); // turn the north-facing layout about the block's middle
        pose.mulPose(Axis.YP.rotationDegrees(-90.0F * table.quarterTurns()));
        pose.translate(-0.5, 0, -0.5);
        if (!inkwell.isEmpty()) {
            pose.pushPose();
            pose.translate(11.0 / 16, (ScribingTableBlockEntity.TOP_PX + 0.2 + INKWELL_PX / 2) / 16, 13.0 / 16);
            float s = INKWELL_PX / 16;
            pose.scale(s, s, s);
            items.renderStatic(inkwell, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0);
            pose.popPose();
        }
        if (!quill.isEmpty()) {
            pose.pushPose();
            // the quill sprite runs corner to corner with the nib at the bottom left; turned 45 degrees it stands upright, nib down
            float half = QUILL_SCALE * Mth.SQRT_OF_TWO / 2; // nib to sprite centre, in blocks
            pose.translate(5.0 / 16, (ScribingTableBlockEntity.TOP_PX + 0.2) / 16 + half, 13.0 / 16);
            pose.mulPose(Axis.ZP.rotationDegrees(45.0F));
            pose.scale(QUILL_SCALE, QUILL_SCALE, QUILL_SCALE);
            items.renderStatic(quill, ItemDisplayContext.FIXED, light, overlay, pose, buffers, level, 0);
            pose.popPose();
        }
        pose.popPose();
    }

    /**
     * Now and then a waiting book opens in the air and flips a few pages at random, then closes again (author, 2026-12-09). Time is cut
     * into cycles of {@link #READ_CYCLE} ticks per book; in about half of them (picked by a hash of table, slot and cycle, so every client
     * agrees and books do not move together) the book reads for {@link #READ_TICKS} ticks, opening and closing over {@link #READ_EASE}.
     * Pages turn as on the enchanting table's book. Returns false, leaving the pose alone, when the book stays shut.
     */
    private boolean idleRead(long table, int slot, float time) {
        float shifted = time + slot * 97.0F;
        long cycle = Mth.floor(shifted / READ_CYCLE);
        long hash = table ^ (cycle * 0x9E3779B97F4A7C15L) ^ (slot * 0xC2B2AE3D27D4EB4FL); // splitmix64 finaliser
        hash = (hash ^ (hash >>> 30)) * 0xBF58476D1CE4E5B9L;
        hash = (hash ^ (hash >>> 27)) * 0x94D049BB133111EBL;
        hash ^= hash >>> 31;
        if ((hash & 1) == 0) return false;
        float start = ((hash >>> 8) & 0xFFFF) / 65536.0F * (READ_CYCLE - READ_TICKS);
        float u = shifted - cycle * READ_CYCLE - start;
        if (u < 0 || u > READ_TICKS) return false;
        float open = Mth.clamp(Math.min(u, READ_TICKS - u) / READ_EASE, 0, 1);
        open = open * open * (3 - 2 * open);
        float speed = 0.02F + ((hash >>> 24) & 0xFF) / 255.0F * 0.04F; // pages a tick: one turn every 1.2 to 2.5 s
        float flip = ((hash >>> 32) & 0xFF) / 255.0F + u * speed;
        float right = Mth.clamp(Mth.frac(flip + 0.25F) * 1.6F - 0.3F, 0, 1), left = Mth.clamp(Mth.frac(flip + 0.75F) * 1.6F - 0.3F, 0, 1);
        book.setupAnim(time, right, left, open * 1.1F);
        return true;
    }

    /** The book on the table: flies down, opens, then steps its shine up from common to its rarity. */
    private void drawWriting(ScribingTableBlockEntity table, ScribingTableBlockEntity.Writing w, float time, Vec3 top, PoseStack pose, MultiBufferSource buffers, int light) {
        ScribingBalance pace = ScribingTableBlockEntity.pace();
        float t = time - w.start();
        float fly = Mth.clamp(t / pace.flyTicks(), 0, 1);
        float ease = fly * fly * (3 - 2 * fly);
        Vec3 at = top.add(w.from().lerp(table.deskOffset(), ease)).add(0, Mth.sin(fly * Mth.PI) * 0.4, 0); // a small arc
        float open = Mth.clamp((t - pace.flyTicks()) / pace.openTicks(), 0, 1);
        // lies open on the table, pages up and leaning a little toward the viewer, like the enchanting table's book but lower
        float tilt = Mth.lerp(open, 80.0F, DESK_TILT);
        Vec3 world = Vec3.atLowerCornerOf(table.getBlockPos()).add(at);
        var viewer = Minecraft.getInstance().player;
        float yaw = viewer == null ? 0 : -(float) Math.atan2(viewer.getZ() - world.z, viewer.getX() - world.x); // vanilla's turn toward the player
        book.setTier(Books.tier(w.result()));
        book.setupAnim(time, 0.6F * open, 0.4F * open, open * 1.2F);

        int color = 0xFFFFFFFF; // the shine colour, for the halo and rays only: the book keeps its own look (author, 2026-12-09)
        float shine = t - pace.flyTicks() - pace.openTicks();
        if (shine >= 0) {
            int step = Math.min(w.rarity(), (int) (shine / pace.stepTicks()));
            float into = Math.min(1, (shine - step * pace.stepTicks()) / 4.0F); // a quick fade into each new colour
            int from = step == 0 ? 0xFFFFFFFF : 0xFF000000 | RARITY_COLORS[step - 1];
            color = FastColor.ARGB32.lerp(into, from, 0xFF000000 | RARITY_COLORS[Mth.clamp(step, BookScribing.COMMON, BookScribing.VERY_RARE)]);
            long seed = table.getBlockPos().asLong() ^ w.start();
            for (RenderType type : new RenderType[] {RenderType.dragonRays(), RenderType.dragonRaysDepth()})
                drawRays(pose, buffers.getBuffer(type), at.add(0, 0.1, 0), seed, shine, step, color);
            Level level = table.getLevel();
            if (level != null && level.random.nextInt(2) == 0) {
                Vec3 p = Vec3.atLowerCornerOf(table.getBlockPos()).add(at);
                level.addParticle(ParticleTypes.ENCHANT, p.x, p.y + 0.6, p.z, (level.random.nextDouble() - 0.5) * 0.8, -0.3, (level.random.nextDouble() - 0.5) * 0.8);
            }
        }
        draw(pose, cover(buffers, w.result()), at, yaw, tilt, light, 0xFFFFFFFF);
        if (shine >= 0) {
            int halo = FastColor.ARGB32.color(Mth.floor(HALO_ALPHA * 255 * Math.min(1, shine / RAY_GROW_TICKS)), color);
            pose.pushPose();
            pose.translate(at.x, at.y, at.z);
            pose.scale(HALO_SCALE, HALO_SCALE, HALO_SCALE);
            pose.translate(-at.x, -at.y, -at.z);
            draw(pose, buffers.getBuffer(RenderType.lightning()), at, yaw, tilt, LightTexture.FULL_BRIGHT, halo);
            pose.popPose();
        }
    }

    /**
     * Rays from the book in its shine colour, fading to nothing at their tips, after vanilla {@code EnderDragonRenderer.renderRays}: each ray
     * is a thin three-sided spike, turned at random from the last one. They come out over {@link #RAY_GROW_TICKS}, grow in number and length
     * with each rarity step, and turn slowly.
     */
    private static void drawRays(PoseStack pose, VertexConsumer out, Vec3 at, long seed, float shine, int step, int color) {
        RandomSource random = RandomSource.create(seed);
        float grow = Math.min(1, shine / RAY_GROW_TICKS);
        int count = Mth.floor(grow * (RAYS_BASE + RAYS_PER_STEP * step));
        int root = FastColor.ARGB32.color(Mth.floor(grow * 200), color), tip = color & 0x00FFFFFF;
        Vector3f centre = new Vector3f(), a = new Vector3f(), b = new Vector3f(), c = new Vector3f();
        Quaternionf turn = new Quaternionf();
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        for (int i = 0; i < count; i++) {
            float tau = Mth.TWO_PI;
            turn.rotationXYZ(random.nextFloat() * tau, random.nextFloat() * tau, random.nextFloat() * tau)
                .rotateXYZ(random.nextFloat() * tau, random.nextFloat() * tau, random.nextFloat() * tau + shine * RAY_SPIN);
            pose.mulPose(turn);
            float length = (random.nextFloat() * RAY_SPREAD + RAY_MIN + step * RAY_PER_STEP) * grow;
            float width = length / 7; // the dragon's rays are about seven times longer than wide
            a.set(-HALF_SQRT_3 * width, length, -0.5F * width);
            b.set(HALF_SQRT_3 * width, length, -0.5F * width);
            c.set(0, length, width);
            PoseStack.Pose last = pose.last();
            out.addVertex(last, centre).setColor(root);
            out.addVertex(last, a).setColor(tip);
            out.addVertex(last, b).setColor(tip);
            out.addVertex(last, centre).setColor(root);
            out.addVertex(last, b).setColor(tip);
            out.addVertex(last, c).setColor(tip);
            out.addVertex(last, centre).setColor(root);
            out.addVertex(last, c).setColor(tip);
            out.addVertex(last, a).setColor(tip);
        }
        pose.popPose();
    }

    /** One book at a spot (in block space), turned about the vertical and tilted from upright (0) toward flat (90; the enchanting table uses 80). */
    private void draw(PoseStack pose, VertexConsumer solid, Vec3 at, float yaw, float tilt, int light, int color) {
        pose.pushPose();
        pose.translate(at.x, at.y, at.z);
        pose.scale(BOOK_SCALE, BOOK_SCALE, BOOK_SCALE);
        pose.mulPose(Axis.YP.rotation(yaw));
        pose.mulPose(Axis.ZP.rotationDegrees(tilt));
        book.renderToBuffer(pose, solid, light, OverlayTexture.NO_OVERLAY, color);
        pose.popPose();
    }

    /** The books wander up to five blocks over the table. */
    @Override
    public AABB getRenderBoundingBox(ScribingTableBlockEntity table) {
        return new AABB(table.getBlockPos()).inflate(2).expandTowards(0, 4, 0);
    }
}
