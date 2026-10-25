package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.context.UserContext;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.reflect.MethodSignature;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class IdempotencyAspectTest {

    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private ProceedingJoinPoint joinPoint;
    @Mock
    private MethodSignature methodSignature;

    private IdempotencyAspect aspect;

    @BeforeEach
    void setUp() {
        aspect = new IdempotencyAspect(idempotencyService);
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
        RequestContextHolder.resetRequestAttributes();
    }

    @Test
    void consumesTokenFromAnnotatedRpcParameters() throws Throwable {
        Method method = RpcEntry.class.getDeclaredMethod("create", Long.class, String.class);
        when(methodSignature.getMethod()).thenReturn(method);
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(joinPoint.getTarget()).thenReturn(new RpcEntry());
        when(joinPoint.getArgs()).thenReturn(new Object[]{7L, "token-1"});
        when(joinPoint.proceed()).thenReturn("created");

        Object result = aspect.consumeToken(joinPoint);

        assertEquals("created", result);
        verify(idempotencyService).consume(7L, "token-1");
    }

    @Test
    void consumesTokenFromHeaderAndLoginContextForHttp() throws Throwable {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.addHeader(IdempotencyService.HEADER, "token-2");
        RequestContextHolder.setRequestAttributes(new ServletRequestAttributes(request));
        UserContextHolder.set(new UserContext(9L, "test@example.com", Set.of(), Set.of()));

        Method method = HttpEntry.class.getDeclaredMethod("create", String.class);
        when(methodSignature.getMethod()).thenReturn(method);
        when(joinPoint.getSignature()).thenReturn(methodSignature);
        when(joinPoint.getTarget()).thenReturn(new HttpEntry());
        when(joinPoint.getArgs()).thenReturn(new Object[]{"body"});
        when(joinPoint.proceed()).thenReturn("ok");

        aspect.consumeToken(joinPoint);

        verify(idempotencyService).consume(9L, "token-2");
    }

    private static class RpcEntry {

        public String create(@IdempotencyUser Long userId, @IdempotencyToken String token) {
            return "created";
        }
    }

    private static class HttpEntry {

        public String create(String body) {
            return "ok";
        }
    }
}
