package passplease.advancedRocketry.block;

import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;

import java.util.Locale;

@Deprecated
/**
 * 可由数据包定义的水晶颜色，不依赖客户端染色接口。
 * JSON 格式：{"color":"#B23FFF"}；RGB 不包含透明度。
 * 客户端染色应读取此定义；方块、物品保存及注册表接线另行迁移。
 */
public record CrystalColorizer(int rgb) {
    /** 字符串与 24 位 RGB 的双向编解码，支持大小写十六进制，输出统一大写。 */
    public static final Codec<Integer> RGB_CODEC = Codec.STRING.flatXmap(
            CrystalColorizer::decodeRgb,
            CrystalColorizer::encodeRgb
    );

    /** 数据包条目和注册表网络同步可共用此 Codec。 */
    public static final Codec<CrystalColorizer> CODEC = RGB_CODEC.fieldOf("color")
            .xmap(CrystalColorizer::new, CrystalColorizer::rgb).codec();

    public CrystalColorizer {
        if (rgb < 0 || rgb > 0xFFFFFF) {
            throw new IllegalArgumentException("RGB must be between 0x000000 and 0xFFFFFF");
        }
    }

    private static DataResult<Integer> decodeRgb(String value) {
        if (!value.matches("#[0-9a-fA-F]{6}")) {
            return DataResult.error(() -> "Expected RGB color in #RRGGBB format, got: " + value);
        }
        return DataResult.success(Integer.parseInt(value.substring(1), 16));
    }

    private static DataResult<String> encodeRgb(int rgb) {
        if (rgb < 0 || rgb > 0xFFFFFF) {
            return DataResult.error(() -> "RGB must be between 0x000000 and 0xFFFFFF");
        }
        return DataResult.success(String.format(Locale.ROOT, "#%06X", rgb));
    }
}
