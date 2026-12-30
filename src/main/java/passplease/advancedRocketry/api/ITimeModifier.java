package passplease.advancedRocketry.api;


/** 多方块组件提供的加工时间倍率；1 表示不改变加工时间，速度为其倒数。 */
public interface ITimeModifier {
    float getTimeMult();
}
