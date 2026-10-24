package cn.cosx.ledgerplan.business.idempotency;

import java.time.Duration;

/**
 * 写接口幂等令牌：前端先申请令牌，提交写请求时带上，Redis 只允许消费一次。
 */
public class IdempotencyToken {

    /**
     * 前端携带令牌的请求头。
     */
    public static final String HEADER = "X-Idempotency-Token";

    public static final Duration TTL = Duration.ofMinutes(10);

    private IdempotencyToken() {
    }
}
