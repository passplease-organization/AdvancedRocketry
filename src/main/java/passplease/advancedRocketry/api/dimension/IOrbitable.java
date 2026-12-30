package passplease.advancedRocketry.api.dimension;

import javax.annotation.Nullable;
import passplease.advancedRocketry.dimension.body.StellarBody;

/** 空间站可以直接环绕的天体。跃迁使用主恒星为原点的极坐标。 */
public interface IOrbitable extends ICelestialBody {
    /** 伴星和其行星归属主恒星。未绑定恒星的行星返回 null。 */
    @Nullable StellarBody getSystemStar();
    int getSolarOrbitalDistance();
    double getSolarTheta();

    /** 空间站所在轨道的真空日照倍率，距离为站点到被环绕天体的轨道距离。 */
    double getOrbitalInsolation(float distance);
}
