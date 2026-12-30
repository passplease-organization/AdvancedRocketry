package passplease.advancedRocketry.api.atmosphere;

import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Objects;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;

/**
 * Behave like a static tool class
 * */
public interface IAtmosphere {
    /**
     * Get long data from all settings
     * */
    long getAtmosphere(IAtmosphereHolder holder);

    /**
     * Get settings from long data
     * */
    IAtmosphereHolder fromLong(long data);

    void rememberID(byte id);

    IAtmosphereHolder getDefaultHolder();

    /**
     * 全部允许出现该大气的服务器 Level，约束局部扩散和全局默认环境。
     * 由大气实现声明，与是否已经创建覆盖范围无关；空列表表示不支持任何 Level。
     * */
    List<Level> getLevels();

    /** 支持范围查询；覆盖时必须与 getLevels() 的成员关系保持一致。 */
    default boolean supportsLevel(Level level) {
        return getLevels().contains(level);
    }

    /** 每次实体 tick 只调用一次。实现自行决定频率、防护、耗氧和其他效果；无伤害返回空列表。 */
    List<EntityDamage> affectEntity(LivingEntity entity, IAtmosphereHolder holder);

    record EntityDamage(float amount, ResourceKey<DamageType> type) {
        public EntityDamage {
            Objects.requireNonNull(type, "damage type");
            if (!Float.isFinite(amount) || amount <= 0)
                throw new IllegalArgumentException("Damage must be finite and positive");
        }
    }

    abstract class IAtmosphereHolder{
        public final IAtmosphere atmosphere;

        public IAtmosphereHolder(IAtmosphere atmosphere){
            this.atmosphere = atmosphere;
        }

        public long toLong(){
            return atmosphere.getAtmosphere(this);
        }
    }
}
