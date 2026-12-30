package passplease.advancedRocketry.gametest;

import com.google.common.hash.Hashing;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.concurrent.CompletableFuture;
import net.minecraft.data.CachedOutput;
import net.minecraft.data.DataProvider;
import net.minecraft.data.PackOutput;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.resources.ResourceLocation;

/** Empty test volumes. The tests themselves place the blocks and entities. */
public record GameTestTemplateProvider(PackOutput output) implements DataProvider {
    @Override public String getName() { return "Advanced Rocketry GameTest structures"; }

    @Override public CompletableFuture<?> run(CachedOutput cache) {
        try {
            template(cache, "empty", 1, 1, 1);
            template(cache, "lab", 16, 10, 16);
            template(cache, "large", 64, 16, 64);
            template(cache, "long", 40, 8, 8);
            return CompletableFuture.completedFuture(null);
        } catch (IOException e) {
            return CompletableFuture.failedFuture(e);
        }
    }

    private void template(CachedOutput cache, String name, int x, int y, int z) throws IOException {
        var id = ResourceLocation.fromNamespaceAndPath(GameTestSupport.TEST_NAMESPACE, name);
        var path = output.createPathProvider(PackOutput.Target.DATA_PACK, "structure").file(id, "nbt");
        var root = new CompoundTag();
        NbtUtils.addCurrentDataVersion(root);
        var size = new ListTag();
        size.add(IntTag.valueOf(x));
        size.add(IntTag.valueOf(y));
        size.add(IntTag.valueOf(z));
        root.put("size", size);
        var air = new CompoundTag();
        air.putString("Name", "minecraft:air");
        var palette = new ListTag();
        palette.add(air);
        root.put("palette", palette);
        root.put("blocks", new ListTag());
        root.put("entities", new ListTag());
        var buffer = new ByteArrayOutputStream();
        NbtIo.writeCompressed(root, buffer);
        byte[] bytes = buffer.toByteArray();
        cache.writeIfNeeded(path, bytes, Hashing.sha1().hashBytes(bytes));
    }
}
