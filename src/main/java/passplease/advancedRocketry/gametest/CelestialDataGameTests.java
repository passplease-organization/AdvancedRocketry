package passplease.advancedRocketry.gametest;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.storage.LevelResource;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;
import passplease.advancedRocketry.dimension.DimensionManager;

/** Server-side tests for the celestial data pack and normal shutdown section. */
@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class CelestialDataGameTests {
    private record Outcome(int result, boolean failed, List<Component> messages, String failure) {}
    private record FileState(boolean exists, String content) {}

    private static final class Feedback implements CommandSource {
        final List<Component> messages = new ArrayList<>();
        @Override public void sendSystemMessage(Component component) { messages.add(component); }
        @Override public boolean acceptsSuccess() { return true; }
        @Override public boolean acceptsFailure() { return true; }
        @Override public boolean shouldInformAdmins() { return false; }
    }

    private static Outcome run(MinecraftServer server, String command) {
        Feedback feedback = new Feedback();
        CommandSourceStack source = server.createCommandSourceStack().withPermission(4).withSource(feedback);
        var dispatcher = server.getCommands().getDispatcher();
        try {
            var parsed = dispatcher.parse(command, source);
            if (parsed.getReader().canRead()) {
                return new Outcome(0, true, feedback.messages, parsed.getReader().getRemaining());
            }
            int result = dispatcher.execute(parsed);
            return new Outcome(result, false, feedback.messages, null);
        } catch (CommandSyntaxException e) {
            return new Outcome(0, true, feedback.messages, e.getMessage());
        }
    }

    private static List<TranslatableContents> translations(List<Component> messages) {
        List<TranslatableContents> result = new ArrayList<>();
        for (Component message : messages) collectTranslations(message, result);
        return result;
    }

    private static void collectTranslations(Component component, List<TranslatableContents> out) {
        if (component.getContents() instanceof TranslatableContents contents) out.add(contents);
        for (Component sibling : component.getSiblings()) collectTranslations(sibling, out);
    }

    private static FileState snapshot(Path path) throws IOException {
        if (!Files.isRegularFile(path)) return new FileState(false, "");
        return new FileState(true, Base64.getEncoder().encodeToString(Files.readAllBytes(path)));
    }

    /**
     * Built-in Sol is not a managed body. A forced purge deletion must be rejected before any
     * plan or pack move, leaving the world's deletion state and Sol's pack locations untouched.
     */
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void builtinSunDeleteIsRejectedWithoutPlanOrFileChange(GameTestHelper helper) throws IOException {
        MinecraftServer server = helper.getLevel().getServer();
        DimensionManager manager = DimensionManager.get(server);
        ResourceLocation sol = DimensionManager.SOL;
        helper.assertTrue(manager.getStar(sol).isPresent(), "builtin Sol should be loaded");
        helper.assertFalse(manager.pending(sol), "builtin Sol must not already have a deletion plan");

        Path root = server.getWorldPath(LevelResource.ROOT);
        Path stateFile = root.resolve("data/advancedrocketry_deletions.dat");
        Path transaction = root.resolve("advancedrocketry/transaction.dat");
        String packName = "ar_" + UUID.nameUUIDFromBytes(sol.toString().getBytes(StandardCharsets.UTF_8));
        Path pack = root.resolve("datapacks").resolve(packName);
        Path archive = root.resolve("advancedrocketry/archive").resolve(packName);
        FileState stateBefore = snapshot(stateFile);
        boolean transactionBefore = Files.exists(transaction);
        helper.assertFalse(transactionBefore, "precondition: unfinished celestial transaction must not exist");
        boolean packBefore = Files.exists(pack);
        boolean archiveBefore = Files.exists(archive);

        Outcome out = run(server, "ar star delete advancedrocketry:sol force force purge");
        helper.assertFalse(out.failed(), "delete command should not throw: " + out.failure());
        helper.assertTrue(out.result() == 0, "forced purge of builtin Sol should fail, got " + out.result());
        helper.assertTrue(out.messages().size() == 1,
                "rejected deletion should send one failure message, got " + out.messages());
        List<TranslatableContents> found = translations(out.messages());
        helper.assertTrue(found.size() == 1, "expected one failure translation, got " + found);
        TranslatableContents failure = found.get(0);
        helper.assertTrue("commands.advancedrocketry.body.error".equals(failure.getKey()),
                "unexpected failure key " + failure.getKey());
        helper.assertTrue(failure.getArgs().length >= 2 && sol.toString().equals(String.valueOf(failure.getArgs()[0])),
                "failure message should name " + sol + ", args=" + java.util.Arrays.toString(failure.getArgs()));

        helper.assertFalse(manager.pending(sol), "rejected builtin deletion must not schedule a plan");
        helper.assertTrue(manager.getStar(sol).isPresent(), "builtin Sol must remain loaded");
        helper.assertTrue(snapshot(stateFile).equals(stateBefore),
                "deletion state file changed after rejected builtin deletion");
        helper.assertTrue(Files.exists(transaction) == transactionBefore,
                "transaction file changed after rejected builtin deletion");
        helper.assertTrue(Files.exists(pack) == packBefore,
                "managed pack path changed after rejected builtin deletion");
        helper.assertTrue(Files.exists(archive) == archiveBefore,
                "archive path changed after rejected builtin deletion");
        helper.succeed();
    }
}
