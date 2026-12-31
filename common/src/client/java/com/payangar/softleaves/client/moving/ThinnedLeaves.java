package com.payangar.softleaves.client.moving;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.serialization.MapCodec;
import com.payangar.softleaves.CommonEntrypoint;
import java.io.IOException;
import java.io.InputStream;
import java.io.Reader;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.renderer.texture.atlas.SpriteSource;
import net.minecraft.client.resources.metadata.animation.AnimationMetadataSection;
import net.minecraft.client.resources.metadata.animation.FrameSize;
import net.minecraft.client.resources.metadata.texture.TextureMetadataSection;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.AtlasIds;
import net.minecraft.resources.Identifier;
import net.minecraft.server.packs.resources.Resource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.GsonHelper;
import net.minecraft.util.Mth;
import net.minecraft.util.PngInfo;
import net.minecraft.world.level.block.LeavesBlock;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Copies of the textures of the leaves with fewer and fewer pixels, in the atlas of the blocks. The shaders
 * of a pack replace those of the mod, which drop the pixels one by one: the copies stand for it.
 */
public final class ThinnedLeaves implements SpriteSource {
    public static final Identifier ID = id("thinned_leaves");

    /** From nothing left of the leaves to all of them: the first and the last take no copy. */
    static final int STEPS = 16;

    /** Beyond so many pixels across, 15 copies would take more room than the atlas has. */
    private static final int WIDEST = 128;

    private static final Logger LOGGER = LoggerFactory.getLogger(CommonEntrypoint.MOD_ID);

    /** The textures of the leaves, as found by the last load of the resources. */
    private static volatile Set<Identifier> textures = Set.of();

    private final boolean needed;

    /** @param needed whether the player has a mod for shader packs: there are no copies otherwise */
    public ThinnedLeaves(boolean needed) {
        this.needed = needed;
    }

    @Override
    public MapCodec<ThinnedLeaves> codec() {
        return MapCodec.unit(() -> this);
    }

    @Override
    public void run(ResourceManager resources, Output output) {
        if (!needed) {
            return;
        }
        Set<Identifier> found = new HashSet<>();
        Set<Identifier> models = new HashSet<>();
        BuiltInRegistries.BLOCK.entrySet().forEach(block -> {
            if (block.getValue() instanceof LeavesBlock) {
                readBlock(resources, block.getKey().identifier(), models, found);
            }
        });
        for (Identifier texture : found) {
            resources
                    .getResource(TEXTURE_ID_CONVERTER.idToFile(texture))
                    .filter(ThinnedLeaves::hasRoomForCopies)
                    .ifPresent(resource -> addCopies(texture, resource, output));
        }
        textures = Set.copyOf(found);
    }

    private static void readBlock(
            ResourceManager resources, Identifier block, Set<Identifier> models, Set<Identifier> into) {
        JsonObject states = readJson(resources, block.withPath(path -> "blockstates/" + path + ".json"));
        if (states != null) {
            readModels(resources, states, models, into);
        }
    }

    /** Follows each {@code model} of a file of block states, wherever it is. */
    private static void readModels(
            ResourceManager resources, JsonElement element, Set<Identifier> models, Set<Identifier> into) {
        if (element.isJsonArray()) {
            element.getAsJsonArray().forEach(child -> readModels(resources, child, models, into));
        } else if (element.isJsonObject()) {
            element.getAsJsonObject().entrySet().forEach(entry -> {
                if (entry.getKey().equals("model") && GsonHelper.isStringValue(entry.getValue())) {
                    readModel(resources, entry.getValue().getAsString(), models, into);
                } else {
                    readModels(resources, entry.getValue(), models, into);
                }
            });
        }
    }

    private static void readModel(
            ResourceManager resources, String name, Set<Identifier> models, Set<Identifier> into) {
        Identifier model = Identifier.tryParse(name);
        if (model == null || !models.add(model)) {
            return;
        }
        JsonObject json = readJson(resources, model.withPath(path -> "models/" + path + ".json"));
        if (json == null) {
            return;
        }
        if (GsonHelper.isObjectNode(json, "textures")) {
            for (JsonElement texture : json.getAsJsonObject("textures").asMap().values()) {
                // A texture is a name, or an object that holds one; "#" refers to another of the model.
                JsonElement sprite = texture.isJsonObject() ? texture.getAsJsonObject().get("sprite") : texture;
                Identifier id = sprite != null && GsonHelper.isStringValue(sprite)
                        ? Identifier.tryParse(sprite.getAsString())
                        : null;
                if (id != null) {
                    into.add(id);
                }
            }
        }
        if (GsonHelper.isStringValue(json, "parent")) {
            readModel(resources, json.get("parent").getAsString(), models, into);
        }
    }

    private static @Nullable JsonObject readJson(ResourceManager resources, Identifier file) {
        Optional<Resource> resource = resources.getResource(file);
        if (resource.isEmpty()) {
            return null;
        }
        try (Reader reader = resource.get().openAsReader()) {
            return GsonHelper.parse(reader);
        } catch (IOException | JsonParseException e) {
            LOGGER.warn("Cannot read {}: its leaves will not thin out with a shader pack", file, e);
            return null;
        }
    }

    static boolean hasRoomForCopies(Resource texture) {
        try (InputStream file = texture.open()) {
            return PngInfo.fromStream(file).width() <= WIDEST;
        } catch (IOException e) {
            // The game tells about it when it loads the texture itself.
            return false;
        }
    }

    private static void addCopies(Identifier texture, Resource resource, Output output) {
        for (int step = 1; step < STEPS; step++) {
            int left = step;
            Identifier name = copyOf(texture, step);
            output.add(name, loader -> thin(name, resource, left));
        }
    }

    private static Identifier copyOf(Identifier texture, int step) {
        return id("thinned/" + step + "/" + texture.getNamespace() + "/" + texture.getPath());
    }

    /** Null for a texture that the game refuses too: an exception would fail the whole load. */
    static @Nullable SpriteContents thin(Identifier name, Resource resource, int step) {
        try (InputStream file = resource.open()) {
            Optional<AnimationMetadataSection> animation = resource.metadata().getSection(AnimationMetadataSection.TYPE);
            Optional<TextureMetadataSection> texture = resource.metadata().getSection(TextureMetadataSection.TYPE);
            NativeImage image = NativeImage.read(file);
            FrameSize frame = animation
                    .map(frames -> frames.calculateFrameSize(image.getWidth(), image.getHeight()))
                    .orElseGet(() -> new FrameSize(image.getWidth(), image.getHeight()));
            if (!Mth.isMultipleOf(image.getWidth(), frame.width())
                    || !Mth.isMultipleOf(image.getHeight(), frame.height())) {
                image.close();
                return null;
            }
            for (int y = 0; y < image.getHeight(); y++) {
                for (int x = 0; x < image.getWidth(); x++) {
                    if (!isLeft(x % frame.width(), y % frame.height(), step)) {
                        image.setPixel(x, y, 0);
                    }
                }
            }
            return new SpriteContents(name, frame, image, animation, List.of(), texture);
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Cannot thin {} out", name, e);
            return null;
        }
    }

    /** Whether a pixel of a texture is there with so many steps left: each has its place in an order that looks random. */
    static boolean isLeft(int x, int y, int step) {
        double order = Math.sin(x * 12.9898 + y * 78.233) * 43758.5453;
        return order - Math.floor(order) < (double) step / STEPS;
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, path);
    }

    /** A texture of leaves in the atlas, and its copies. */
    static final class Copies {
        private final TextureAtlasSprite whole;
        private final TextureAtlasSprite[] thinned = new TextureAtlasSprite[STEPS];

        private Copies(TextureAtlas atlas, TextureAtlasSprite whole, Identifier texture) {
            this.whole = whole;
            for (int step = 1; step < STEPS; step++) {
                thinned[step] = atlas.getSprite(copyOf(texture, step));
            }
        }

        float u(float u, int step) {
            if (step == STEPS) {
                return u;
            }
            float across = (u - whole.getU0()) / (whole.getU1() - whole.getU0());
            return thinned[step].getU0() + across * (thinned[step].getU1() - thinned[step].getU0());
        }

        float v(float v, int step) {
            if (step == STEPS) {
                return v;
            }
            float along = (v - whole.getV0()) / (whole.getV1() - whole.getV0());
            return thinned[step].getV0() + along * (thinned[step].getV1() - thinned[step].getV0());
        }
    }

    /** The copies of the texture there is at a point of the atlas, null when it has none. */
    static @Nullable Copies copiesAt(float u, float v) {
        if (textures.isEmpty()) {
            return null;
        }
        TextureAtlas atlas = Minecraft.getInstance().getAtlasManager().getAtlasOrThrow(AtlasIds.BLOCKS);
        for (Identifier texture : textures) {
            TextureAtlasSprite sprite = atlas.getSprite(texture);
            if (u >= sprite.getU0() && u <= sprite.getU1() && v >= sprite.getV0() && v <= sprite.getV1()
                    && atlas.getSprite(copyOf(texture, 1)) != atlas.missingSprite()) {
                return new Copies(atlas, sprite, texture);
            }
        }
        return null;
    }
}
