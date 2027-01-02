package com.payangar.softleaves.client.moving;

/** A mod that draws the terrain with its own shaders, for its shadows or its wind, when the player has one. */
@FunctionalInterface
public interface TerrainEffects {
    /**
     * Makes the mod draw the foliage out of the mesh with its effects too, whenever the terrain has them.
     * Called before each frame, as a resource reload builds the shaders again.
     */
    void giveTo(FoliagePipeline foliage);
}
