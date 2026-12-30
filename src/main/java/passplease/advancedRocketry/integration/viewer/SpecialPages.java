package passplease.advancedRocketry.integration.viewer;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;
import net.neoforged.neoforge.fluids.FluidStack;
import passplease.advancedRocketry.item.BaseDataItem.Research;
import passplease.advancedRocketry.item.ItemData;
import passplease.advancedRocketry.material.Materials;
import passplease.advancedRocketry.rocket.RocketPayload;
import passplease.advancedRocketry.tile.satellite.TileSatelliteBuilder;
import passplease.advancedRocketry.util.AsteroidDefinition;
import static passplease.advancedRocketry.item.ItemRegister.*;
import static passplease.advancedRocketry.integration.viewer.Page.text;

final class SpecialPages {
    private static Page page(Process process, String key) {
        return new Page(process, process.id.withPath("/guide/" + process.id.getPath() + "/" + key.replace(':', '/')), null, false);
    }

    static List<Page> all() {
        var pages = new ArrayList<Page>();
        var level = Minecraft.getInstance().level;
        if (level == null) return pages;
        var info = GuideSync.current;
        var fuels = info.getCompound("fuels");
        for (String key : sorted(fuels)) {
            int slash = key.indexOf('/');
            var kind = key.substring(0, slash).toLowerCase(Locale.ROOT);
            var fluid = BuiltInRegistries.FLUID.get(ResourceLocation.parse(key.substring(slash + 1)));
            var p = page(Process.FUEL, kind + key.substring(slash));
            p.fluid(new FluidStack(fluid, 1000), false);
            p.note(text(kind)).note(text("multiplier", fuels.getDouble(key))).append(pages);
        }
        surfaces(pages, info.getCompound("ores"), false);
        surfaces(pages, info.getCompound("gases"), true);
        level.registryAccess().registryOrThrow(AsteroidDefinition.KEY).entrySet().forEach(entry -> {
            var id = entry.getKey().location();
            var body = entry.getValue().resolve(id);
            var chip = new ItemStack(ASTEROID_CHIP.get());
            ASTEROID_CHIP.get().setType(chip, id.toString());
            var p = page(Process.ASTEROID, id.toString());
            p.inputs.add(Page.Part.of(List.of(chip), true, text("survey")));
            p.output(body.baseStack, null);
            for (var stack : body.itemStacks) p.output(stack, text("possible"));
            p.note(Component.literal(id.toString())).note(text("survey")).append(pages);
        });
        satellites(pages);
        for (var type : Research.values()) {
            var key = type.getId().getPath();
            var result = new ItemStack(DATA_UNIT.get());
            DATA_UNIT.get().addData(result, ItemData.CAPACITY, type);
            page(Process.DATA, key).input(DATA_UNIT.get()).output(result, null)
                    .note(Component.translatable("facility.ar.research." + key)).note(text("data", ItemData.CAPACITY)).append(pages);
        }
        page(Process.MICROWAVE, "solar").tool(SATELLITE_CHIP.get()).tool(MICROWAVE_TRANSMITTER.get())
                .note(text("solar")).note(text("solar_power")).append(pages);
        if (info.contains("warp")) {
            page(Process.WARP, "fuel").input(Materials.replacement(DILITHIUM_GEM.get()))
                    .note(text("warp", info.getInt("warp"))).note(text("travel")).append(pages);
            var burn = info.getCompound("burn");
            for (var id : sorted(burn)) {
                page(Process.BLACK_HOLE, id).input(BuiltInRegistries.ITEM.get(ResourceLocation.parse(id)))
                        .note(text("burn", burn.getInt(id), info.getInt("power"))).note(text("black_hole")).append(pages);
            }
            page(Process.BLACK_HOLE, "default").note(text("other"))
                    .note(text("burn", info.getInt("default"), info.getInt("power"))).note(text("black_hole")).append(pages);
        }
        return pages;
    }

    private static TreeSet<String> sorted(CompoundTag tag) { return new TreeSet<>(tag.getAllKeys()); }

    private static void surfaces(List<Page> pages, CompoundTag planets, boolean gas) {
        for (var id : sorted(planets)) {
            var planet = planets.getCompound(id);
            var outputs = planet.getCompound("outputs");
            var p = page(gas ? Process.GAS : Process.LASER, id);
            p.note(Component.literal(planet.getString("name") + "  (" + id + ")"));
            if (gas) {
                if (outputs.isEmpty()) continue;
                for (String key : sorted(outputs))
                    p.fluid(new FluidStack(BuiltInRegistries.FLUID.get(ResourceLocation.parse(key)), 1000), true);
                p.note(text("gas"));
            } else {
                p.tool(LENS.get()).output(new ItemStack(Items.COBBLESTONE, 5), text("default_loot"));
                for (String key : sorted(outputs))
                    p.output(new ItemStack(BuiltInRegistries.BLOCK.get(ResourceLocation.parse(key))),
                            text("ore", Page.percent(outputs.getDouble(key))));
                p.note(text(outputs.isEmpty() ? "empty" : "laser")).note(text("loot"));
            }
            p.append(pages);
        }
    }

    private static void satellites(List<Page> pages) {
        for (ItemLike core : List.<ItemLike>of(OPTICAL_SENSOR.get(), COMPOSITION_SENSOR.get(), MASS_DETECTOR.get(),
                ORE_MAPPER.get(), MICROWAVE_TRANSMITTER.get(), BIOME_CHANGER_SATELLITE.get())) {
            var type = TileSatelliteBuilder.function(new ItemStack(core));
            var p = page(Process.SATELLITE, type.toString()).input(core);
            p.inputs.add(Page.Part.of(List.of(new ItemStack(BASIC_SOLAR_PANEL.get()), new ItemStack(LARGE_SOLAR_PANEL.get())),
                    false, text("panel")));
            var optional = new ArrayList<>(List.of(new ItemStack(BASIC_BATTERY.get()), new ItemStack(ADVANCED_BATTERY.get())));
            if (core != MICROWAVE_TRANSMITTER.get() && core != BIOME_CHANGER_SATELLITE.get()) optional.add(new ItemStack(DATA_UNIT.get()));
            p.inputs.add(Page.Part.of(optional, false, text("optional")));
            p.ticks = TileSatelliteBuilder.DURATION;
            p.power = 10;
            p.output(RocketPayload.assemble(type, 4, 0, 0), text("example")).note(text("modules")).note(text("optional")).append(pages);
        }
        for (ItemLike tool : List.<ItemLike>of(SATELLITE_CHIP.get(), ORE_SCANNER_TOOL.get(), BIOME_CHANGER_REMOTE.get())) {
            var key = tool == SATELLITE_CHIP.get() ? "chip" : tool == ORE_SCANNER_TOOL.get() ? "scanner" : "biome";
            var p = page(Process.BIND, key).input(tool).output(new ItemStack(tool), text("bound"));
            p.ticks = TileSatelliteBuilder.DURATION;
            p.power = 10;
            p.note(text("binding")).note(text(key)).append(pages);
        }
    }
}
