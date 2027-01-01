package com.payangar.softleaves.mixin.client;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Gives shader packs the middle of a block as the numbers they read. The game binds bytes as integers, which
 * a pack would read as zeros or as no number at all. Sodium binds its terrain itself, and Iris corrects the
 * rest only from 26.2 on.
 */
@Mixin(
        targets = {
            "com.mojang.blaze3d.opengl.VertexArrayCache$Emulated",
            "com.mojang.blaze3d.opengl.VertexArrayCache$Separate"
        })
abstract class VertexArrayCacheMixin {
    /** The name Iris gives to it, for the packs. */
    @Unique
    private static final String SOFTLEAVES$MIDDLE = "at_midBlock";

    /** The first look at the type chooses between integers and numbers, the next one reads the bytes. */
    @ModifyExpressionValue(
            method = {"setupCombinedAttributes", "bindVertexArray"},
            at =
                    @At(
                            value = "INVOKE",
                            target =
                                    "Lcom/mojang/blaze3d/vertex/VertexFormatElement;type()Lcom/mojang/blaze3d/vertex/VertexFormatElement$Type;",
                            ordinal = 0))
    private static VertexFormatElement.Type softleaves$bindAsNumbers(
            VertexFormatElement.Type type,
            @Local(argsOnly = true) VertexFormat format,
            @Local VertexFormatElement element) {
        return SOFTLEAVES$MIDDLE.equals(format.getElementName(element))
                ? VertexFormatElement.Type.FLOAT
                : type;
    }
}
