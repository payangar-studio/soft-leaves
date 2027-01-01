package com.payangar.softleaves.mixin.client;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.VertexFormat;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** Where the vertices are, to complete what Iris writes in them. */
@Mixin(BufferBuilder.class)
public interface BufferBuilderAccessor {
    /** The address of the last one: the others are right before it. */
    @Accessor("vertexPointer")
    long softleaves$getVertexPointer();

    @Accessor("vertices")
    int softleaves$getVertices();

    @Accessor("format")
    VertexFormat softleaves$getFormat();
}
