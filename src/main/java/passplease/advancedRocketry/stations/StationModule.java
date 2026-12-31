package passplease.advancedRocketry.stations;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** 新模块记录打包者，扩建模块记录目标地址。新站编号在部署成功后才交给调用方。 */
public final class StationModule {
    private static final String KEY = "advancedrocketry:station_module";

    // Leave room for component metadata within the vanilla 2 MiB network NBT budget.
    private static final int MAX_COMPRESSED = 2 * 1024 * 1024 - 4096;
    private static final long MAX_NBT_HEAP = 64L * 1024 * 1024;

    private StationModule() {}

    public static boolean pack(ItemStack stack, StructureTemplate template) {
        return write(stack, template, new CompoundTag());
    }

    public static boolean pack(ItemStack stack, StructureTemplate template, UUID owner) {
        var data = new CompoundTag();
        data.putUUID("owner", owner);
        return write(stack, template, data);
    }

    public static boolean packExtension(ItemStack stack, StructureTemplate template, SpaceStation station) {
        var data = new CompoundTag();
        data.putString("level", station.getLevelKey().location().toString());
        data.putInt("station", station.getId());
        return write(stack, template, data);
    }

    private static boolean write(ItemStack stack, StructureTemplate template, CompoundTag data) {
        if (stack.isEmpty() || stack.getCount() != 1) throw new IllegalArgumentException("Expected one station module");
        var structure = template.save(new CompoundTag());
        try {
            // RegistryOps can turn integer lists into arrays, including inside block entity NBT.
            var bytes = encode(structure);
            if (bytes.length > MAX_COMPRESSED || !structure.equals(decode(bytes))) return false;
            data.putByteArray("structure", bytes);
        } catch (IOException | RuntimeException invalid) {
            return false;
        }
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, data));
        return true;
    }

    private static byte[] encode(CompoundTag structure) throws IOException {
        var output = new ByteArrayOutputStream();
        NbtIo.writeCompressed(structure, output);
        return output.toByteArray();
    }

    private static CompoundTag decode(byte[] bytes) throws IOException {
        return NbtIo.readCompressed(new ByteArrayInputStream(bytes), NbtAccounter.create(MAX_NBT_HEAP));
    }

    public record Contents(int stationId, CompoundTag structure, UUID owner) {}

    /** Tooltip lookup must not inflate the structure on every frame. */
    public static Optional<Integer> stationId(ItemStack stack, ResourceKey<Level> level) {
        return metadata(stack, level).map(data -> data.getInt("station"));
    }

    private static Optional<CompoundTag> metadata(ItemStack stack, ResourceKey<Level> level) {
        if (stack.isEmpty() || stack.getCount() != 1) return Optional.empty();
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        int length = data.getByteArray("structure").length;
        if (length == 0 || length > MAX_COMPRESSED) return Optional.empty();
        if (data.contains("level") || data.contains("station")) {
            if (!level.location().equals(ResourceLocation.tryParse(data.getString("level")))
                    || !data.contains("station", Tag.TAG_INT) || data.getInt("station") <= 0) return Optional.empty();
        }
        return Optional.of(data);
    }

    public static Optional<Contents> read(ItemStack stack, ResourceKey<Level> level) {
        return metadata(stack, level).flatMap(data -> {
            try {
                var structure = decode(data.getByteArray("structure"));
                return Optional.of(new Contents(data.getInt("station"), structure,
                        data.hasUUID("owner") ? data.getUUID("owner") : null));
            } catch (IOException | RuntimeException invalid) {
                return Optional.empty();
            }
        });
    }
}
