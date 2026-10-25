package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * 基于 Redis 的写接口幂等控制。
 *
 * <p>令牌状态只有 PENDING -> USED 单向流转，消费动作通过 Lua 原子完成，
 * 多实例部署下也不会出现并发重复消费。</p>
 */
@Service
@Slf4j
@RequiredArgsConstructor
public class IdempotencyService {

    public static final String HEADER = "X-Idempotency-Token";
    public static final Duration TTL = Duration.ofMinutes(10);

    private static final String KEY_PREFIX = "idempotency:";
    private static final String PENDING = "PENDING";
    private static final String USED = "USED";
    private static final int MAX_TOKEN_LENGTH = 64;

    /**
     * 返回 -1 表示令牌不存在或已过期，0 表示已被消费，1 表示本次消费成功。
     * 低版本 Redis（< 6.0）不支持 KEEPTTL，这里用 EX 显式续期。
     */
    private static final DefaultRedisScript<Long> CONSUME_SCRIPT = new DefaultRedisScript<>("""
            local value = redis.call('GET', KEYS[1])
            if not value then
                return -1
            end
            if value ~= 'PENDING' then
                return 0
            end
            redis.call('SET', KEYS[1], 'USED', 'EX', ARGV[1])
            return 1
            """, Long.class);

    private final StringRedisTemplate redisTemplate;

    public IdempotencyTokenVO generate(Long userId) {
        String token = UUID.randomUUID().toString().replace("-", "");
        redisTemplate.opsForValue().set(key(userId, token), PENDING, TTL);
        return new IdempotencyTokenVO(token, TTL.toSeconds());
    }

    /**
     * 保存前调用；每个令牌只能成功消费一次。
     */
    public void consume(Long userId, String token) {
        if (!StringUtils.hasText(token)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "缺少幂等令牌，请先获取");
        }
        if (token.length() > MAX_TOKEN_LENGTH) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "幂等令牌格式错误");
        }
        Long result;
        try {
            result = redisTemplate.execute(CONSUME_SCRIPT, List.of(key(userId, token)),
                    String.valueOf(TTL.toSeconds()));
        } catch (RuntimeException ex) {
            log.error("Idempotency check failed, userId={}", userId, ex);
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "幂等校验失败，请稍后重试");
        }
        if (result == null || result == -1L) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "幂等令牌无效或已过期");
        }
        if (result == 0L) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "请求重复提交，请刷新后重试");
        }
    }

    private String key(Long userId, String token) {
        return KEY_PREFIX + userId + ":" + token;
    }
}
