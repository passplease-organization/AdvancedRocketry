package passplease.advancedRocketry.stations;

import java.util.Optional;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

/** 模块只携带原版模板和可选的扩建地址。新站编号在部署成功后才交给调用方。 */
public final class StationModule {
    private static final String KEY = "advancedrocketry:station_module";

    private StationModule() {}

    public static void pack(ItemStack stack, StructureTemplate template) {
        write(stack, template, new CompoundTag());
    }

    public static void packExtension(ItemStack stack, StructureTemplate template, SpaceStation station) {
        var data = new CompoundTag();
        data.putString("level", station.getLevelKey().location().toString());
        data.putInt("station", station.getId());
        write(stack, template, data);
    }

    private static void write(ItemStack stack, StructureTemplate template, CompoundTag data) {
        if (stack.isEmpty() || stack.getCount() != 1) throw new IllegalArgumentException("Expected one station module");
        data.put("structure", template.save(new CompoundTag()));
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.put(KEY, data));
    }

    public record Contents(int stationId, CompoundTag structure) {}

    /** 缺失或损坏的扩建地址不能被误当作新站。返回副本，放置不改写物品。 */
    public static Optional<Contents> read(ItemStack stack, ResourceKey<Level> level) {
        if (stack.isEmpty() || stack.getCount() != 1) return Optional.empty();
        var data = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag().getCompound(KEY);
        if (!data.contains("structure", Tag.TAG_COMPOUND)) return Optional.empty();
        if (data.contains("level") || data.contains("station")) {
            if (!level.location().equals(ResourceLocation.tryParse(data.getString("level")))
                    || !data.contains("station", Tag.TAG_INT) || data.getInt("station") <= 0) return Optional.empty();
        }
        return Optional.of(new Contents(data.getInt("station"), data.getCompound("structure")));
    }
}
