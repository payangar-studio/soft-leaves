package com.payangar.softleaves.client.moving;

/** What becomes the mesh of a section, and knows when the work on it started. */
public interface DatedMesh {
    /** In the time of {@link net.minecraft.util.Util#getNanos}. */
    long softleaves$startedAt();
}
