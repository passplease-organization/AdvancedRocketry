package passplease.advancedRocketry.multiblock;

import java.util.Locale;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import passplease.advancedRocketry.api.Constants;

/** A tier describes a member after the structure has accepted its block. */
public enum PartTier implements net.minecraft.util.StringRepresentable {
    BASIC, ADVANCED, ENHANCED, ELITE;

    public static final com.mojang.serialization.Codec<PartTier> CODEC =
            net.minecraft.util.StringRepresentable.fromEnum(PartTier::values);

    @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }

    public boolean satisfies(PartTier minimum) { return compareTo(minimum) >= 0; }

    public final TagKey<Block> tag = TagKey.create(Registries.BLOCK, ResourceLocation.fromNamespaceAndPath(
            Constants.MODID, "tier/" + name().toLowerCase(Locale.ROOT)));

    public static PartTier of(BlockState state) {
        if (state.is(ELITE.tag)) return ELITE;
        if (state.is(ENHANCED.tag)) return ENHANCED;
        if (state.is(ADVANCED.tag)) return ADVANCED;
        return BASIC;
    }
}
