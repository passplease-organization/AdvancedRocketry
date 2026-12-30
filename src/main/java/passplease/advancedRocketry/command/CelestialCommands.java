package passplease.advancedRocketry.command;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import passplease.advancedRocketry.dimension.CelestialLifecycle;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import net.minecraft.resources.ResourceLocation;
import com.mojang.brigadier.context.CommandContext;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.commands.arguments.ResourceLocationArgument;
import net.minecraft.network.chat.Component;
import passplease.advancedRocketry.dimension.DimensionManager;
import passplease.advancedRocketry.dimension.body.Planet;

final class CelestialCommands {
    // 只列出经核对的只读查询，不随 Planet 新增字段自动扩展。
    private enum Property {
        NAME, GRAVITY, GRAVITATIONALMULTIPLIER, ATMOSPHEREDENSITY, ORBITALDIST, STAR, DIMENSION,
        PARENT, ISMOON, ISGASGIANT, HASRINGS, HASOXYGEN, HASATMOSPHERE, AVERAGETEMPERATURE,
        ROTATIONALPERIOD, ORBITTHETA, ISRETROGRADE, ISTERRAFORMED, ISKNOWN;

        String literal() { return name().toLowerCase(java.util.Locale.ROOT); }
    }

    static String propertyNames() {
        return java.util.Arrays.stream(Property.values()).map(Property::literal).collect(Collectors.joining(", "));
    }

    static void attach(LiteralArgumentBuilder<CommandSourceStack> root) {
        var get = Commands.literal("get");
        var id = Commands.argument("planet", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(
                        manager(c).getPlanets().stream().map(Planet::getId), b));
        for (var property : Property.values()) {
            String name = property.literal();
            get.then(Commands.literal(name).executes(c -> readPlanet(c, property, false)));
            id.then(Commands.literal(name).executes(c -> readPlanet(c, property, true)));
        }
        var createPlanet = Commands.literal("generate").requires(s -> s.hasPermission(4));
        var planetId = Commands.argument("id", ResourceLocationArgument.id());
        for (String type : List.of("planet", "moon", "gas")) {
            planetId.then(Commands.literal(type)
                    .then(Commands.argument("parent", ResourceLocationArgument.id())
                            .suggests((c,b) -> SharedSuggestionProvider.suggestResource(type.equals("moon")
                                    ? manager(c).getPlanets().stream().map(Planet::getId)
                                    : manager(c).getStars().stream().map(star -> star.getId()), b))
                            .then(Commands.argument("name", StringArgumentType.string())
                                    .executes(c -> run(c, (service, target) -> {
                                        service.planet(target, StringArgumentType.getString(c, "name"), type,
                                                ResourceLocationArgument.getId(c, "parent"));
                                        return "generated";
                                    })))));
        }
        root.then(ARCommand.branch(root.getLiteral(), "planet").then(createPlanet.then(planetId))
                .then(delete(false)).then(restore(false))
                .then(Commands.literal("list").executes(c -> show(c.getSource(), planets(manager(c), manager(c).getPlanets()))))
                .then(get.then(id)));

        var starGet = Commands.literal("get");
        for (String field : List.of("temp", "pos", "planets")) {
            starGet.then(Commands.literal(field).then(starId()
                    .executes(c -> {
                        var star = manager(c).getStar(ResourceLocationArgument.getId(c, "star")).orElse(null);
                        if (star == null) return ARCommand.fail(c.getSource(), "star.missing");
                        return show(c.getSource(), switch (field) {
                            case "temp" -> Integer.toString(star.getTemperature());
                            case "pos" -> star.getPosX() + ", " + star.getPosZ();
                            default -> planets(manager(c), star.getPlanets());
                        });
                    })));
        }
        var coords = Commands.argument("x", IntegerArgumentType.integer())
                .then(Commands.argument("z", IntegerArgumentType.integer()).executes(c -> run(c, (service, target) -> {
                    service.star(target, StringArgumentType.getString(c, "name"),
                            IntegerArgumentType.getInteger(c, "temperature"), IntegerArgumentType.getInteger(c, "x"),
                            IntegerArgumentType.getInteger(c, "z"));
                    return "generated";
                })));
        var generate = Commands.literal("generate").requires(s -> s.hasPermission(4))
                .then(Commands.argument("id", ResourceLocationArgument.id())
                        .then(Commands.argument("name", StringArgumentType.string())
                                .then(Commands.argument("temperature", IntegerArgumentType.integer(0)).then(coords))));
        root.then(ARCommand.branch(root.getLiteral(), "star").then(starGet).then(generate)
                .then(delete(true)).then(restore(true))
                .then(Commands.literal("list").executes(CelestialCommands::listStars)));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> restore(boolean star) {
        return Commands.literal("restore").requires(s -> s.hasPermission(4))
                .then(Commands.argument("id", ResourceLocationArgument.id()).executes(c -> run(c, (service,id) -> {
                    service.restore(id, star);
                    return "restored";
                })));
    }

    private static LiteralArgumentBuilder<CommandSourceStack> delete(boolean star) {
        var id = Commands.argument("id", ResourceLocationArgument.id())
                .then(Commands.literal("undo").executes(c -> run(c, (service, target) -> {
                    service.undo(target, star);
                    return "undone";
                })));
        return Commands.literal("delete").requires(s -> s.hasPermission(4)).then(options(id, star, 0, false));
    }

    private static <T extends com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack,T>>
    T options(T node, boolean star, int force, boolean purge) {
        node.executes(c -> run(c, (service, id) -> {
            String affected = service.schedule(id, star, force, purge);
            c.getSource().sendSuccess(() -> Component.literal(affected), false);
            return purge ? "purging" : "scheduled";
        }));
        if (force < 2) node.then(options(Commands.literal("force"), star, force + 1, purge));
        if (!purge) node.then(options(Commands.literal("purge"), star, force, true));
        return node;
    }

    @FunctionalInterface
    private interface Operation {
        String execute(CelestialLifecycle lifecycle, ResourceLocation id) throws java.io.IOException;
    }

    private static int run(CommandContext<CommandSourceStack> c, Operation op) {
        var source = c.getSource();
        var id = ResourceLocationArgument.getId(c, "id");
        try {
            var lifecycle = DimensionManager.lifecycle(source.getServer());
            if (lifecycle == null) return ARCommand.fail(source, "body.unavailable");
            String result = op.execute(lifecycle, id);
            source.sendSuccess(() -> Component.translatable("commands.advancedrocketry.body." + result, id.toString()), true);
            return 1;
        } catch (java.io.IOException | RuntimeException e) {
            com.mojang.logging.LogUtils.getLogger().warn("Celestial operation failed for {}", id, e);
            source.sendFailure(Component.translatable("commands.advancedrocketry.body.error", id.toString(),
                    String.valueOf(e.getMessage())));
            return 0;
        }
    }

    private static RequiredArgumentBuilder<CommandSourceStack, ResourceLocation> starId() {
        return Commands.argument("star", ResourceLocationArgument.id())
                .suggests((c, b) -> SharedSuggestionProvider.suggestResource(
                        manager(c).getStars().stream().map(s -> s.getId()), b));
    }

    private static int listStars(CommandContext<CommandSourceStack> c) {
        var stars = manager(c).getStars();
        if (stars.isEmpty()) return show(c.getSource(), "—");
        var result = Component.empty();
        for (var star : stars) {
            if (!result.getSiblings().isEmpty()) result.append("\n");
            result.append(Component.translatable("commands.advancedrocketry.star.entry",
                    star.getId().toString(), star.getName(), star.getNumPlanets()));
        }
        c.getSource().sendSuccess(() -> result, false);
        return 1;
    }

    private static DimensionManager manager(CommandContext<CommandSourceStack> c) {
        return DimensionManager.get(c.getSource().getServer());
    }

    private static String dimension(DimensionManager manager, Planet planet) {
        return manager.getDimension(planet).map(d -> d.levelKey().location().toString()).orElse("—");
    }

    private static String planets(DimensionManager manager, List<Planet> planets) {
        return planets.stream().map(p -> p.getId() + "  " + p.getName() + "  →  " + dimension(manager, p))
                .collect(Collectors.joining("\n"));
    }

    private static int readPlanet(CommandContext<CommandSourceStack> c, Property property, boolean explicit) {
        var source = c.getSource();
        var manager = manager(c);
        var planet = (explicit ? manager.getPlanet(ResourceLocationArgument.getId(c, "planet"))
                : manager.getPlanet(source.getLevel().dimension())).orElse(null);
        if (planet == null) return ARCommand.fail(source, "planet.missing");
        return show(source, switch (property) {
            case NAME -> planet.getName();
            case PARENT -> java.util.Objects.toString(planet.getParentPlanet(), "—");
            case ISMOON -> Boolean.toString(planet.isMoon());
            case ISGASGIANT -> Boolean.toString(planet.isGasGiant());
            case HASRINGS -> Boolean.toString(planet.hasRings());
            case HASOXYGEN -> Boolean.toString(planet.hasOxygen);
            case HASATMOSPHERE -> Boolean.toString(planet.hasAtmosphere());
            case AVERAGETEMPERATURE -> Integer.toString(planet.getAverageTemp());
            case ROTATIONALPERIOD -> Integer.toString(planet.rotationalPeriod);
            case ORBITTHETA -> Double.toString(planet.getOrbitTheta());
            case ISRETROGRADE -> Boolean.toString(planet.isRetrograde);
            case ISTERRAFORMED -> Boolean.toString(planet.isTerraformed());
            case ISKNOWN -> Boolean.toString(planet.isKnown());
            case GRAVITY, GRAVITATIONALMULTIPLIER -> Float.toString(planet.getGravitationalMultiplier());
            case ATMOSPHEREDENSITY -> Integer.toString(planet.getAtmosphereDensity());
            case ORBITALDIST -> Integer.toString(planet.getOrbitalDist());
            case STAR -> java.util.Objects.toString(planet.getStarId(), "—");
            case DIMENSION -> dimension(manager, planet);
        });
    }

    private static int show(CommandSourceStack source, String text) {
        source.sendSuccess(() -> Component.literal(text.isEmpty() ? "—" : text), false);
        return 1;
    }
}
