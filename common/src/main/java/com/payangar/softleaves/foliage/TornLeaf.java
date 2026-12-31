package com.payangar.softleaves.foliage;

import com.mojang.serialization.MapCodec;
import com.payangar.softleaves.CommonEntrypoint;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * The particle of a leaf torn off a block. It carries the block: only the client knows the look and the
 * colour of its leaves. Each loader registers it.
 */
public final class TornLeaf {
    public static final Identifier ID = Identifier.fromNamespaceAndPath(CommonEntrypoint.MOD_ID, "torn_leaf");

    public static final ParticleType<BlockParticleOption> TYPE = new ParticleType<>(false) {
        @Override
        public MapCodec<BlockParticleOption> codec() {
            return BlockParticleOption.codec(this);
        }

        @Override
        public StreamCodec<? super RegistryFriendlyByteBuf, BlockParticleOption> streamCodec() {
            return BlockParticleOption.streamCodec(this);
        }
    };

    private TornLeaf() {}
}
