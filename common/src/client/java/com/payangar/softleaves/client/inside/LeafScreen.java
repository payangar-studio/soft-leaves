package com.payangar.softleaves.client.inside;

import com.payangar.softleaves.CommonEntrypoint;
import com.payangar.softleaves.client.ClientEntrypoint;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.color.block.BlockTintSource;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.ARGB;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * What is over the view with the head in foliage: it darkens with depth, leaves hold to its edges, and
 * others brush past.
 */
public final class LeafScreen {
    public static final LeafScreen INSTANCE = new LeafScreen();

    /** The name of its layer, under vanilla's own overlays. */
    public static final Identifier ID =
            Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, "leaves_on_screen");

    private static final Identifier SHADOW = Identifier.withDefaultNamespace("textures/misc/vignette.png");

    /** The images of the vignette, shown one after the other. */
    private static final int IMAGES = 8;

    /** Images per second, still, and how many more with speed. */
    private static final float BREATH = 0.8F;

    private static final float RUSTLE = 20.0F;

    /** The vignette is this many pixels wide: the leaves keep pixels of about its size. */
    private static final float VIGNETTE_WIDTH = 160.0F;

    private static final int LEAF = 16;
    private static final int COLUMNS = 2;

    /** The longest frame the leaves are simulated over, in seconds. */
    private static final float MAX_FRAME = 0.1F;

    private final LeafTextures textures = new LeafTextures();
    private final BrushingLeaves brushing = new BrushingLeaves(RandomSource.create());
    private float image;
    private long lastFrame;

    /** The last leaves the eyes were in: the ones on the screen stay theirs. */
    private Identifier leaves;

    private int tint;

    private LeafScreen() {}

    /** Draws the layer, each frame. */
    public void draw(GuiGraphicsExtractor graphics) {
        Minecraft minecraft = Minecraft.getInstance();
        long now = System.nanoTime();
        float seconds = minecraft.isPaused() ? 0.0F : Math.min((now - lastFrame) / 1.0E9F, MAX_FRAME);
        lastFrame = now;
        EyesInFoliage eyes = EyesInFoliage.INSTANCE;
        boolean shown = ClientEntrypoint.SETTINGS.values().get(CommonEntrypoint.LEAVES_ON_SCREEN);
        // NeoForge draws its layers with the interface hidden too.
        if (minecraft.level == null || !EyesInFoliage.isFirstPerson() || minecraft.gui.hud.isHidden()) {
            brushing.clear();
            return;
        }
        Camera camera = minecraft.gameRenderer.mainCamera();
        float aspect = (float) graphics.guiWidth() / graphics.guiHeight();
        float amount = eyes.entered() > 0.5F ? Math.min(1.0F, 2.0F * eyes.parting()) : 0.0F;
        // Out of foliage as well: it follows the eyes from one frame to the next.
        brushing.advance(camera.position(), camera.rotation(), aspect, amount, seconds);
        if (!shown) {
            brushing.clear();
        }
        if (eyes.framed() == 0.0F && brushing.isEmpty()) {
            return;
        }
        darken(graphics, eyes.entered() * eyes.deep());
        BlockPos pos = BlockPos.containing(camera.position());
        findLeaves(minecraft, pos);
        if (!shown || leaves == null) {
            return;
        }
        float light = 0.35F + 0.65F * minecraft.level.getMaxLocalRawBrightness(pos) / 15.0F;
        int color = ARGB.scaleRGB(tint, light * Mth.lerp(Math.min(1.0F, 2.0F * eyes.deep()), 0.9F, 0.3F));
        image = (image + seconds * (BREATH + RUSTLE * eyes.parting())) % IMAGES;
        drawVignette(graphics, ARGB.color(Math.round(255.0F * eyes.framed()), color));
        drawBrushing(graphics, camera, color);
    }

    private static void darken(GuiGraphicsExtractor graphics, float dark) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.fill(0, 0, width, height, ARGB.color(Math.round(255.0F * 0.25F * dark), 0));
        // As vanilla's: the brighter the colour, the darker the edges.
        int edges = ARGB.colorFromFloat(1.0F, 0.8F * dark, 0.8F * dark, 0.8F * dark);
        graphics.blit(RenderPipelines.VIGNETTE, SHADOW, 0, 0, 0.0F, 0.0F, width, height, width, height, edges);
    }

    private void findLeaves(Minecraft minecraft, BlockPos pos) {
        BlockState state = minecraft.level.getBlockState(pos);
        if (state.getBlock() instanceof LeavesBlock) {
            BlockTintSource source = minecraft.getBlockColors().getTintSource(state, 0);
            tint = source == null ? -1 : ARGB.opaque(source.colorInWorld(state, minecraft.level, pos));
            leaves = minecraft
                    .getModelManager()
                    .getBlockStateModelSet()
                    .getParticleMaterial(state)
                    .sprite()
                    .contents()
                    .name();
        }
    }

    private void drawVignette(GuiGraphicsExtractor graphics, int color) {
        int width = graphics.guiWidth();
        int height = graphics.guiHeight();
        graphics.blit(
                RenderPipelines.GUI_TEXTURED,
                textures.vignette(leaves),
                0,
                0,
                0.0F,
                (float) height * (int) image,
                width,
                height,
                width,
                height * IMAGES,
                color);
    }

    private void drawBrushing(GuiGraphicsExtractor graphics, Camera camera, int color) {
        float width = graphics.guiWidth();
        float height = graphics.guiHeight();
        Identifier texture = textures.leaves(leaves);
        brushing.show(camera.position(), camera.rotation(), width / height, leaf -> {
            float scale = leaf.scale() * width / VIGNETTE_WIDTH;
            graphics.pose().pushMatrix();
            graphics.pose().translate((width + leaf.x() * height) / 2.0F, (height + leaf.y() * height) / 2.0F);
            graphics.pose().rotate(leaf.angle());
            graphics.pose().scale(scale, scale);
            graphics.blit(
                    RenderPipelines.GUI_TEXTURED,
                    texture,
                    -LEAF / 2,
                    -LEAF / 2,
                    (float) (leaf.look() % COLUMNS * LEAF),
                    (float) (leaf.look() / COLUMNS * LEAF),
                    LEAF,
                    LEAF,
                    LEAF * COLUMNS,
                    LEAF * BrushingLeaves.LOOKS / COLUMNS,
                    ARGB.scaleRGB(color, leaf.shade()));
            graphics.pose().popMatrix();
        });
    }
}
