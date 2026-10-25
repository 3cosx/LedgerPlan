package cn.cosx.ledgerplan.common.lock;

import cn.cosx.ledgerplan.common.exception.BizException;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;

import java.lang.reflect.Method;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DistributeLockAspectTest {

    @Mock
    private RedissonClient redissonClient;
    @Mock
    private RLock lock;
    @Mock
    private ProceedingJoinPoint joinPoint;
    @Mock
    private MethodSignature signature;

    private DistributeLockAspect aspect;
    private SampleService target;

    @BeforeEach
    void setUp() {
        aspect = new DistributeLockAspect(redissonClient);
        target = new SampleService();
    }

    @Test
    void locksBySpelUserIdThenUnlocks() throws Throwable {
        Method method = SampleService.class.getMethod("writeByUser", Long.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{7L});
        when(redissonClient.getLock("ledger:write#7")).thenReturn(lock);
        when(lock.tryLock(0, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(joinPoint.proceed()).thenReturn("ok");
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        Object result = aspect.lockAndProceed(joinPoint);

        assertEquals("ok", result);
        verify(lock).unlock();
    }

    @Test
    void failsFastWhenLockIsHeld() throws Throwable {
        Method method = SampleService.class.getMethod("writeByUser", Long.class);
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[]{7L});
        when(redissonClient.getLock("ledger:write#7")).thenReturn(lock);
        when(lock.tryLock(0, TimeUnit.MILLISECONDS)).thenReturn(false);

        assertThrows(BizException.class, () -> aspect.lockAndProceed(joinPoint));

        verify(joinPoint, never()).proceed();
        verify(lock, never()).unlock();
    }

    @Test
    void fixedKeyTakesPrecedenceOverExpression() throws Throwable {
        Method method = SampleService.class.getMethod("writeFixed");
        when(joinPoint.getSignature()).thenReturn(signature);
        when(signature.getMethod()).thenReturn(method);
        when(joinPoint.getTarget()).thenReturn(target);
        when(joinPoint.getArgs()).thenReturn(new Object[0]);
        when(redissonClient.getLock("ledger:write#fixed")).thenReturn(lock);
        when(lock.tryLock(50, TimeUnit.MILLISECONDS)).thenReturn(true);
        when(joinPoint.proceed()).thenReturn("ok");
        when(lock.isHeldByCurrentThread()).thenReturn(true);

        aspect.lockAndProceed(joinPoint);

        verify(redissonClient).getLock("ledger:write#fixed");
        verify(lock).unlock();
    }

    static class SampleService {

        @DistributeLock(scene = "ledger:write", keyExpression = "#userId", waitTime = 0)
        public String writeByUser(Long userId) {
            return "ok";
        }

        @DistributeLock(scene = "ledger:write", key = "fixed", keyExpression = "#userId", waitTime = 50)
        public String writeFixed() {
            return "ok";
        }
    }
}
