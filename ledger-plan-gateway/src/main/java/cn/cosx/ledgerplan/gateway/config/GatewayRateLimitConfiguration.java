package cn.cosx.ledgerplan.gateway.config;

import cn.cosx.ledgerplan.gateway.filter.UserContextHeaderFilter;
import org.springframework.cloud.gateway.filter.ratelimit.KeyResolver;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.util.StringUtils;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.net.InetSocketAddress;

/**
 * 限流维度：业务接口按登录用户限流。
 *
 * <p>未登录访问业务接口时，Sa-Token 会先返回 401，由前端跳转登录页，不会进入限流器；
 * 因此 IP 维度只用于 /auth/login、/auth/send-code 等白名单接口的防刷。</p>
 */
@Configuration
public class GatewayRateLimitConfiguration {

    private static final String UNKNOWN_IP = "unknown";

    @Bean
    public KeyResolver userKeyResolver() {
        return exchange -> {
            String userId = exchange.getRequest().getHeaders()
                    .getFirst(UserContextHeaderFilter.USER_ID_HEADER);
            if (StringUtils.hasText(userId)) {
                return Mono.just("user:" + userId);
            }
            return Mono.just("ip:" + resolveClientIp(exchange));
        };
    }

    /**
     * 优先取代理写入的 X-Forwarded-For，其次 X-Real-IP，最后回退到连接地址。
     * 网关部署在可信代理之后时才能信任这两个头。
     */
    private String resolveClientIp(ServerWebExchange exchange) {
        String forwardedFor = exchange.getRequest().getHeaders().getFirst("X-Forwarded-For");
        if (StringUtils.hasText(forwardedFor)) {
            String first = forwardedFor.split(",")[0].trim();
            if (StringUtils.hasText(first)) {
                return first;
            }
        }
        String realIp = exchange.getRequest().getHeaders().getFirst("X-Real-IP");
        if (StringUtils.hasText(realIp)) {
            return realIp.trim();
        }
        InetSocketAddress remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress == null || remoteAddress.getAddress() == null) {
            return UNKNOWN_IP;
        }
        return remoteAddress.getAddress().getHostAddress();
    }
}
