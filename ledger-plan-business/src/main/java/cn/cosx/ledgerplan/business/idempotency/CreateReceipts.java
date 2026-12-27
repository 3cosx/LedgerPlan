package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import com.alibaba.fastjson2.JSON;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.function.LongSupplier;
import java.util.regex.Pattern;

@Service
@RequiredArgsConstructor
public class CreateReceipts {
    public static final String HEADER = "Idempotency-Key";
    private static final Pattern KEY = Pattern.compile("[a-zA-Z0-9_-]{8,64}");
    private final JdbcTemplate jdbc;

    public enum Operation { TRANSACTION, ACCOUNT, TASK }

    /**
     * 插入或锁住同一请求的回执。业务写入和主键回填随调用方一起提交或回滚。
     * 同号并发请求在唯一键上等待，不能通过受影响行数判断首次插入。
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public long execute(Long userId, Operation operation, String key, Object[] fields, LongSupplier create) {
        if (key == null || !KEY.matcher(key).matches()) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "请求号应为 8 至 64 位字母、数字、下划线或短横线");
        }
        byte[] hash = fingerprint(fields);
        jdbc.update("""
                INSERT INTO create_receipt (user_id, operation, request_id, request_hash)
                VALUES (?, ?, ?, ?) ON DUPLICATE KEY UPDATE request_id = request_id
                """, userId, operation.name(), key, hash);
        Long existing = jdbc.queryForObject("""
                SELECT request_hash, result_id FROM create_receipt
                WHERE user_id = ? AND operation = ? AND request_id = ? FOR UPDATE
                """, (row, index) -> {
            if (!Arrays.equals(hash, row.getBytes("request_hash"))) {
                throw new BizException(CommonErrorCode.CONFLICT, "此请求号已用于其他内容，请核对原记录");
            }
            return row.getObject("result_id", Long.class);
        }, userId, operation.name(), key);
        if (existing != null) {
            return existing;
        }
        long id = create.getAsLong();
        int changed = jdbc.update("""
                UPDATE create_receipt SET result_id = ?
                WHERE user_id = ? AND operation = ? AND request_id = ? AND result_id IS NULL
                """, id, userId, operation.name(), key);
        if (changed != 1) {
            throw new IllegalStateException("创建回执写入失败");
        }
        return id;
    }

    private byte[] fingerprint(Object[] fields) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(JSON.toJSONBytes(fields));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }
}
