package cn.cosx.ledgerplan.common.lock;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 分布式锁：锁键为 {@code scene#key}，key 优先取 key()，其次按 keyExpression() 解析 SpEL。
 */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
@Documented
public @interface DistributeLock {

    String scene();

    String key() default DistributeLockConstant.NONE_KEY;

    /**
     * SpEL 表达式，例如 {@code #userId}、{@code #request.ledgerId}。
     */
    String keyExpression() default DistributeLockConstant.NONE_KEY;

    /**
     * 锁租期，毫秒。默认 -1 表示不固定租期，由 Redisson 看门狗自动续期。
     */
    int expireTime() default DistributeLockConstant.DEFAULT_EXPIRE_TIME;

    /**
     * 等待锁的时长，毫秒。默认一直等待，0 表示拿不到锁立即失败。
     */
    int waitTime() default DistributeLockConstant.DEFAULT_WAIT_TIME;
}
