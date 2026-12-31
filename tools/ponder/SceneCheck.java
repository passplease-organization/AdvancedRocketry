package passplease.advancedRocketry.ponder.datagen;

import java.lang.reflect.Proxy;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.UnaryOperator;
import net.createmod.ponder.api.scene.PonderStoryBoard;
import net.createmod.ponder.api.scene.SceneBuilder;
import net.createmod.ponder.api.scene.SceneBuildingUtil;
import net.createmod.ponder.foundation.registration.DefaultPonderSceneRegistrationHelper;
import net.createmod.ponder.foundation.registration.DefaultPonderTagRegistrationHelper;
import net.createmod.ponder.foundation.registration.PonderLocalization;
import net.createmod.ponder.foundation.registration.PonderSceneRegistry;
import net.createmod.ponder.foundation.registration.PonderTagRegistry;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import passplease.advancedRocketry.block.BlockRegister;
import passplease.advancedRocketry.item.ItemRegister;
import passplease.advancedRocketry.ponder.AdvancedRocketryPonderPlugin;

/** AI 生成 Ponder 场景的开发检查。执行脚本和方块状态变换，不启动渲染器。 */
final class SceneCheck {
    private static final Map<String, PonderStoryBoard> SCRIPTS = collect();

    // Keep data generation isolated from the global client index.
    private static Map<String, PonderStoryBoard> collect() {
        var merged = new LinkedHashMap<String, PonderStoryBoard>();
        for (boolean create : new boolean[]{false, true}) {
            var plugin = new AdvancedRocketryPonderPlugin(create);
            var lang = new PonderLocalization();
            var tags = new PonderTagRegistry(lang);
            var scenes = new PonderSceneRegistry(lang);
            plugin.registerTags(new DefaultPonderTagRegistrationHelper(plugin.getModId(), tags, lang));
            plugin.registerScenes(new DefaultPonderSceneRegistrationHelper(plugin.getModId(), scenes));

            var listed = new HashSet<ResourceLocation>();
            for (var tag : tags.getListedTags()) {
                if (!listed.add(tag.getId()) || tag.getMainItem().isEmpty() || tags.getItems(tag).size() < 2)
                    throw new IllegalStateException("Invalid Ponder category: " + tag.getId());
            }
            var linkable = rl("linkable");
            var requiresPower = rl("requires_power");
            for (var item : List.of(ItemRegister.LINKER.getId(), BlockRegister.FUELING_STATION.getId(),
                    BlockRegister.MONITORING_STATION.getId(), BlockRegister.ROCKET_LOADER.getId(), BlockRegister.ROCKET_UNLOADER.getId(),
                    BlockRegister.ROCKET_FLUID_LOADER.getId(), BlockRegister.ROCKET_FLUID_UNLOADER.getId(), BlockRegister.GUIDANCE_HATCH.getId(),
                    BlockRegister.ROCKET_BUILDER.getId(), BlockRegister.LANDING_PAD.getId(), BlockRegister.WIRELESS.getId(),
                    BlockRegister.RAILGUN.getId(), BlockRegister.STATION_BUILDER.getId(), BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId()))
                requireMember(tags, linkable, item, true);
            for (var item : List.of(BlockRegister.SOLAR_GENERATOR.getId(), BlockRegister.CO2_SCRUBBER.getId()))
                requireMember(tags, linkable, item, false);
            for (var item : List.of(BlockRegister.FUELING_STATION.getId(), BlockRegister.ROCKET_BUILDER.getId(),
                    BlockRegister.PUMP.getId(), BlockRegister.OXYGEN_VENT.getId(), BlockRegister.SATELLITE_TERMINAL.getId(),
                    BlockRegister.LATHE.getId(), BlockRegister.SPACE_LASER.getId(), BlockRegister.SPACE_ELEVATOR.getId()))
                requireMember(tags, requiresPower, item, true);
            for (var item : List.of(BlockRegister.SOLAR_GENERATOR.getId(), BlockRegister.SOLAR_ARRAY.getId(),
                    BlockRegister.GRAVITY_MACHINE.getId(), BlockRegister.BEACON.getId(), BlockRegister.WARP_CORE.getId(),
                    BlockRegister.BIOME_SCANNER.getId(), BlockRegister.CO2_SCRUBBER.getId(), BlockRegister.STATION_BUILDER.getId(),
                    BlockRegister.DEPLOYABLE_ROCKET_BUILDER.getId()))
                requireMember(tags, requiresPower, item, false);
            var tools = rl("tools");
            for (var item : List.of(ItemRegister.PROJECTOR.getId(), ItemRegister.LINKER.getId(),
                    ItemRegister.SEAL_DETECTOR.getId(), ItemRegister.ATMOSPHERE_ANALYZER.getId(),
                    ItemRegister.JACKHAMMER.getId(), ItemRegister.BASIC_LASER_GUN.getId(),
                    ItemRegister.ORE_SCANNER_TOOL.getId(), ItemRegister.BIOME_CHANGER_REMOTE.getId()))
                requireMember(tags, tools, item, true);
            for (var item : List.of(BlockRegister.FORCE_FIELD_PROJECTOR.getId(), BlockRegister.LATHE.getId(),
                    BlockRegister.OBSERVATORY.getId(), BlockRegister.SATELLITE_TERMINAL.getId()))
                requireMember(tags, tools, item, false);
            var toolTag = tags.getRegisteredTag(tools);
            if (toolTag == null || !toolTag.getMainItem().is(ItemRegister.PROJECTOR.get()))
                throw new IllegalStateException("Tools category must use the handheld projector as its icon");

            var items = new HashSet<ResourceLocation>();
            Map<String, PonderStoryBoard> scripts = new LinkedHashMap<>();
            var byComponent = new LinkedHashMap<ResourceLocation, List<ResourceLocation>>();
            for (var entry : scenes.getRegisteredEntries()) {
                var item = entry.getKey();
                var board = entry.getValue();
                items.add(item);
                if (board.getTags().isEmpty()) throw new IllegalStateException("Untagged scene: " + item);
                for (var id : board.getTags()) {
                    if (!listed.contains(id) || !tags.getItems(id).contains(item))
                        throw new IllegalStateException("Missing Ponder link: " + item + " / " + id);
                }
                scripts.putIfAbsent(board.getSchematicLocation().getPath(), board.getBoard());
                byComponent.computeIfAbsent(item, key -> new ArrayList<>()).add(board.getSchematicLocation());
            }
            var isCreate = create;
            requireLessons(byComponent, ItemRegister.PROJECTOR.getId(), "holoprojector",
                    create ? "holoprojector_create" : "holoprojector_manual",
                    create ? "holoprojector_print" : "holoprojector_repair");
            if (scripts.containsKey(create ? "holoprojector_repair" : "holoprojector_print"))
                throw new IllegalStateException("Wrong projector follow-up for create=" + create);
            if (scripts.containsKey("holoprojector_create") != isCreate
                    || scripts.containsKey("holoprojector_manual") == isCreate || !scripts.containsKey("holoprojector"))
                throw new IllegalStateException("Unexpected projector branch for create=" + isCreate + ": " + scripts.keySet());
            var container = ItemRegister.STATION_MODULE.getId();
            var launch = rl("stationmodule_launch");
            if (java.util.Collections.frequency(byComponent.getOrDefault(container, List.of()), launch) != 1)
                throw new IllegalStateException("Missing or duplicate station launch tutorial for " + container);
            for (var topic : List.of("stations", "payloads", "rockets"))
                requireMember(tags, rl(topic), container, true);
            checkAluminumMainline(byComponent, tags);
            requireLessons(byComponent, ItemRegister.BIOME_CHANGER_REMOTE.getId(), "biomechanger", "biomechanger_apply");
            requireLessons(byComponent, ItemRegister.ORE_SCANNER_TOOL.getId(), "orescanner", "orescanner_scan");
            requireLessons(byComponent, BlockRegister.FUELING_STATION.getId(), "fuelingstation", "fuelingstation_checks");
            requireLessons(byComponent, ItemRegister.LINKER.getId(), "linker", "linker_fixed");
            var flight = rl("first_flight");
            for (var item : List.of(BlockRegister.PLATE_PRESS.getId(), ItemRegister.PROJECTOR.getId(),
                    BlockRegister.SOLAR_GENERATOR.getId(), BlockRegister.ELECTROLYSER.getId(),
                    BlockRegister.CHEMICAL_REACTOR.getId(), BlockRegister.ROCKET_BUILDER.getId(),
                    BlockRegister.ROCKET_MOTOR.getId(), BlockRegister.GUIDANCE_COMPUTER.getId(),
                    ItemRegister.LINKER.getId(), BlockRegister.FUELING_STATION.getId(),
                    BlockRegister.SUIT_WORKSTATION.getId(), BlockRegister.OXYGEN_CHARGER.getId(), BlockRegister.SEAT.getId()))
                requireMember(tags, flight, item, true);
            for (var part : List.of(BlockRegister.LAUNCHPAD.getId(), BlockRegister.STRUCTURE_TOWER.getId())) {
                requireMember(tags, linkable, part, false);
                requireMember(tags, requiresPower, part, false);
                requireLessons(byComponent, part, "rocketbuilder_scan");
            }
            requireLessons(byComponent, ItemRegister.SPACE_CHESTPLATE.getId(), "suitworkstation", "oxygencharger");
            requireLessons(byComponent, ItemRegister.SATELLITE_CHIP.getId(), "satellitebuilder_identity", "satellitecontrolcenter");
            requireLessons(byComponent, ItemRegister.ASTEROID_CHIP.getId(), "observatory_asteroid", "planetanalyser", "drill");
            var queue = new ArrayDeque<ResourceLocation>();
            queue.add(items.iterator().next());
            while (!queue.isEmpty()) {
                var item = queue.remove();
                if (items.remove(item)) for (var tag : tags.getTags(item)) queue.addAll(tags.getItems(tag));
            }
            if (!items.isEmpty()) throw new IllegalStateException("Unreachable Ponder items: " + items);
            com.mojang.logging.LogUtils.getLogger().info("Verified {} linked Ponder categories (Create={})", listed.size(), create);
            merged.putAll(scripts);
        }
        return merged;
    }

    private static ResourceLocation rl(String path) {
        return ResourceLocation.fromNamespaceAndPath("advancedrocketry", path);
    }

    private static void checkAluminumMainline(Map<ResourceLocation, List<ResourceLocation>> byComponent, PonderTagRegistry tags) {
        var industry = rl("industry");
        var rockets = rl("rockets");
        var stations = rl("stations");
        var navigation = rl("navigation");
        var ores = List.of(BlockRegister.MATERIAL_BLOCKS.get("aluminum_ore").getId(),
                BlockRegister.MATERIAL_BLOCKS.get("deepslate_aluminum_ore").getId());
        for (var ore : ores) {
            requireMember(tags, rl("first_flight"), ore, true);
            requireMember(tags, industry, ore, true);
            requireMember(tags, rockets, ore, true);
            requireMember(tags, stations, ore, true);
            requireMember(tags, navigation, ore, true);
            requireMember(tags, rl("tools"), ore, false);
            requireMember(tags, rl("requires_power"), ore, false);
            var paths = byComponent.getOrDefault(ore, List.of()).stream()
                    .map(ResourceLocation::getPath).toList();
            if (!paths.equals(List.of("aluminum_to_the_moon", "station_to_the_stars")))
                throw new IllegalStateException("Unexpected aluminum Ponder scenes for " + ore + ": " + paths);
        }
        for (var entry : byComponent.entrySet()) {
            if (ores.contains(entry.getKey())) continue;
            for (var location : entry.getValue()) {
                if (location.getPath().equals("aluminum_to_the_moon") || location.getPath().equals("station_to_the_stars"))
                    throw new IllegalStateException("Aluminum mainline unexpectedly registered on " + entry.getKey());
            }
        }
    }

    private static void requireLessons(Map<ResourceLocation, List<ResourceLocation>> byComponent,
                                       ResourceLocation item, String... expected) {
        var lessons = byComponent.getOrDefault(item, List.of()).stream().map(ResourceLocation::getPath).toList();
        if (!lessons.containsAll(List.of(expected)) || new HashSet<>(lessons).size() != lessons.size())
            throw new IllegalStateException("Missing or duplicate Ponder lessons for " + item + ": " + lessons);
    }

    private static void requireMember(PonderTagRegistry tags, ResourceLocation tag, ResourceLocation item, boolean expected) {
        if (tags.getItems(tag).contains(item) != expected)
            throw new IllegalStateException("Unexpected Ponder member " + item + " in " + tag);
    }

    static void finish(Set<String> verified) {
        if (!verified.equals(SCRIPTS.keySet())) {
            var missing = new java.util.HashSet<>(SCRIPTS.keySet());
            missing.removeAll(verified);
            throw new IllegalStateException("Missing Ponder scenes: " + missing);
        }
        com.mojang.logging.LogUtils.getLogger().info("Verified {} Ponder scripts against generated structures", verified.size());
    }

    static void verify(String name, Map<BlockPos, BlockState> blocks) {
        try {
            var script = SCRIPTS.get(name);
            if (script == null) throw new IllegalStateException("Unregistered scene");
            var check = new SceneCheck(blocks);
            script.program(check.stub(SceneBuilder.class), check.stub(SceneBuildingUtil.class));
        } catch (RuntimeException e) {
            throw new IllegalStateException("Invalid Ponder script: " + name, e);
        }
    }

    private final Map<BlockPos, BlockState> blocks;

    private SceneCheck(Map<BlockPos, BlockState> blocks) { this.blocks = blocks; }

    // Instructions that only affect the display are ignored. Keep chained builders usable.
    @SuppressWarnings("unchecked")
    private <T> T stub(Class<T> type) {
        return type.cast(Proxy.newProxyInstance(type.getClassLoader(), new Class<?>[]{type}, (proxy, method, args) -> {
            if (args != null) for (var arg : args) {
                if (arg instanceof ItemStack stack && stack.isEmpty()) throw new IllegalArgumentException("Empty item display");
            }
            switch (method.getName()) {
                case "at" -> { return new BlockPos((int) args[0], (int) args[1], (int) args[2]); }
                case "setBlock" -> blocks.put((BlockPos) args[0], (BlockState) args[1]);
                case "destroyBlock" -> {
                    if (blocks.remove(args[0]) == null) throw new IllegalArgumentException("Missing block at " + args[0]);
                }
                case "modifyBlock" -> {
                    var pos = (BlockPos) args[0];
                    var state = blocks.get(pos);
                    if (state == null) throw new IllegalArgumentException("Missing block at " + pos);
                    blocks.put(pos, ((UnaryOperator<BlockState>) args[1]).apply(state));
                }
            }
            var result = method.getReturnType();
            if (result == Vec3.class) return Vec3.ZERO;
            if (result == type) return proxy;
            return result.isInterface() ? stub(result) : null;
        }));
    }
}
