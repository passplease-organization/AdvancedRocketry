package passplease.advancedRocketry.gametest;

import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(GameTestSupport.TEST_NAMESPACE)
@PrefixGameTestTemplate(false)
public class GameTest {

    /** GameTest 启动冒烟：使用本模组空 NBT 模板放置并断言一个石头方块。 */
    @net.minecraft.gametest.framework.GameTest(template = "empty")
    public static void smoke(GameTestHelper helper) {
        helper.setBlock(0, 1, 0, Blocks.STONE);
        helper.assertBlockPresent(Blocks.STONE, 0, 1, 0);
        helper.succeed();
    }
}
