package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.context.UserContextHolder;
import lombok.RequiredArgsConstructor;
import org.aspectj.lang.ProceedingJoinPoint;
import org.aspectj.lang.annotation.Around;
import org.aspectj.lang.annotation.Aspect;
import org.aspectj.lang.reflect.MethodSignature;
import org.springframework.aop.support.AopUtils;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.lang.reflect.Method;
import java.lang.reflect.Parameter;

/**
 * 在写入口统一消费幂等令牌：HTTP 取请求头与登录上下文，RPC 取参数注解。
 *
 * <p>业务用例只负责业务语义，不再直接依赖 Redis 或幂等服务。</p>
 */
@Aspect
@Component
@RequiredArgsConstructor
public class IdempotencyAspect {

    private final IdempotencyService idempotencyService;

    @Around("@annotation(cn.cosx.ledgerplan.business.idempotency.Idempotent)")
    public Object consumeToken(ProceedingJoinPoint joinPoint) throws Throwable {
        Method method = AopUtils.getMostSpecificMethod(
                ((MethodSignature) joinPoint.getSignature()).getMethod(),
                joinPoint.getTarget().getClass());
        Object[] args = joinPoint.getArgs();
        Parameter[] parameters = method.getParameters();

        Long userId = null;
        String token = null;
        for (int i = 0; i < parameters.length && i < args.length; i++) {
            if (parameters[i].isAnnotationPresent(IdempotencyUser.class)) {
                userId = (Long) args[i];
            } else if (parameters[i].isAnnotationPresent(IdempotencyToken.class)) {
                token = (String) args[i];
            }
        }

        idempotencyService.consume(
                userId != null ? userId : UserContextHolder.getRequired().userId(),
                token != null ? token : currentToken());
        return joinPoint.proceed();
    }

    private String currentToken() {
        RequestAttributes attributes = RequestContextHolder.getRequestAttributes();
        return attributes instanceof ServletRequestAttributes servletAttributes
                ? servletAttributes.getRequest().getHeader(IdempotencyService.HEADER)
                : null;
    }
}
