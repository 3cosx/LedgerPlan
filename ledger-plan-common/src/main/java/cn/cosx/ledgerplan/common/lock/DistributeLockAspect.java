package cn.cosx.ledgerplan.common.lock;

import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.aop.support.AopUtils;
import org.springframework.core.DefaultParameterNameDiscoverer;
import org.springframework.core.ParameterNameDiscoverer;
import org.springframework.core.annotation.Order;
import org.springframework.expression.EvaluationContext;
import org.springframework.expression.Expression;
import org.springframework.expression.spel.standard.SpelExpressionParser;
import org.springframework.expression.spel.support.StandardEvaluationContext;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

@Aspect
@Order(Integer.MIN_VALUE + 1)
public class DistributeLockAspect {

    private static final Logger LOG = LoggerFactory.getLogger(DistributeLockAspect.class);

    private static final SpelExpressionParser PARSER = new SpelExpressionParser();

    private static final ParameterNameDiscoverer PARAMETER_NAME_DISCOVERER =
            new DefaultParameterNameDiscoverer();

    private final RedissonClient redissonClient;

    public DistributeLockAspect(RedissonClient redissonClient) {
        this.redissonClient = redissonClient;
    }

    @Around("@annotation(cn.cosx.ledgerplan.common.lock.DistributeLock)")
    public Object lockAndProceed(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = ((MethodSignature) joinPoint.getSignature()).getMethod();
        Method specificMethod = AopUtils.getMostSpecificMethod(method, joinPoint.getTarget().getClass());
        DistributeLock config = specificMethod.getAnnotation(DistributeLock.class);

        String lockKey = config.scene() + "#" + resolveKey(config, method, joinPoint.getArgs());
        RLock lock = redissonClient.getLock(lockKey);
        if (!tryLock(lock, config)) {
            LOG.warn("acquire distribute lock failed, key={}", lockKey);
            throw new BizException(CommonErrorCode.BAD_REQUEST, "操作过于频繁，请稍后重试");
        }
        try {
            return joinPoint.proceed();
        } finally {
            if (lock.isHeldByCurrentThread()) {
                lock.unlock();
            }
        }
    }

    private boolean tryLock(RLock lock, DistributeLock config) {
        int expireTime = config.expireTime();
        int waitTime = config.waitTime();
        boolean noneExpire = expireTime == DistributeLockConstant.DEFAULT_EXPIRE_TIME;
        try {
            if (waitTime == DistributeLockConstant.DEFAULT_WAIT_TIME) {
                if (noneExpire) {
                    lock.lock();
                } else {
                    lock.lock(expireTime, TimeUnit.MILLISECONDS);
                }
                return true;
            }
            if (noneExpire) {
                return lock.tryLock(waitTime, TimeUnit.MILLISECONDS);
            }
            return lock.tryLock(waitTime, expireTime, TimeUnit.MILLISECONDS);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return false;
        }
    }

    private String resolveKey(DistributeLock config, Method method, Object[] args) {
        if (!DistributeLockConstant.NONE_KEY.equals(config.key())) {
            return config.key();
        }
        if (DistributeLockConstant.NONE_KEY.equals(config.keyExpression())) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "分布式锁缺少 key 配置");
        }
        Expression expression = PARSER.parseExpression(config.keyExpression());
        EvaluationContext context = new StandardEvaluationContext();
        String[] parameterNames = PARAMETER_NAME_DISCOVERER.getParameterNames(method);
        if (parameterNames != null) {
            for (int i = 0; i < parameterNames.length && i < args.length; i++) {
                context.setVariable(parameterNames[i], args[i]);
            }
        }
        return String.valueOf(expression.getValue(context));
    }
}
