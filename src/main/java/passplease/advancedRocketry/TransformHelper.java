package passplease.advancedRocketry;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 尚未完成迁移的方法及其前置依赖，仅用于源码提示。 */
@Retention(RetentionPolicy.SOURCE)
@Target(ElementType.METHOD)
public @interface TransformHelper {
    /**
     * 这个方法是干什么的，为什么服务
     * */
    String purpose();

    /**
     * 这个方法还依赖什么，需要做了什么之后才能迁移
     * */
    String needs();
}
