package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.LongSupplier;

import static cn.cosx.ledgerplan.business.idempotency.CreateReceipts.Operation.ACCOUNT;
import static cn.cosx.ledgerplan.business.idempotency.CreateReceipts.Operation.TRANSACTION;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "LEDGERPLAN_TEST_DB_URL",
        matches = "jdbc:mysql://(127\\.0\\.0\\.1|localhost)(:\\d+)?/[a-zA-Z0-9_]+_test(\\?.*)?")
class CreateReceiptsTest {
    private final String key = UUID.randomUUID().toString();
    private final Object[] fields = {1L, null, "午餐", 1200};
    private TransactionTemplate tx;
    private CreateReceipts receipts;

    @BeforeEach
    void connectToTestDatabase() {
        var source = new DriverManagerDataSource(System.getenv("LEDGERPLAN_TEST_DB_URL"),
                System.getenv("LEDGERPLAN_TEST_DB_USER"), System.getenv("LEDGERPLAN_TEST_DB_PASSWORD"));
        var jdbc = new JdbcTemplate(source);
        assertTrue(jdbc.queryForObject("SELECT DATABASE()", String.class).endsWith("_test"));
        tx = new TransactionTemplate(new DataSourceTransactionManager(source));
        receipts = new CreateReceipts(jdbc);
    }

    @Test
    void concurrentSubmissionsOnlyCreateOnce() throws Exception {
        var calls = new AtomicInteger();
        var start = new CountDownLatch(1);
        try (var pool = Executors.newVirtualThreadPerTaskExecutor()) {
            var results = new ArrayList<Future<Long>>();
            for (int i = 0; i < 20; i++) {
                results.add(pool.submit(() -> {
                    start.await();
                    return submit(key, fields, calls::incrementAndGet);
                }));
            }
            start.countDown();
            for (var result : results) {
                assertEquals(1L, result.get(20, TimeUnit.SECONDS));
            }
        }
        assertEquals(1, calls.get());
    }

    @Test
    void conflictDoesNotReplaceTheInitialReceiptOrBlockAnotherIntent() {
        assertEquals(101L, submit(key, fields, () -> 101L));
        var changed = new Object[]{1L, null, "午餐", 1250};
        var ex = assertThrows(BizException.class, () -> submit(key, changed, () -> fail("不应再次写入")));
        assertEquals(409, ex.getHttpStatus());
        assertEquals(101L, submit(key, fields, () -> fail("应重放第一次的结果")));
        assertEquals(102L, submit(key + "_2", fields, () -> 102L));
        assertEquals(103L, tx.<Long>execute(status -> receipts.execute(2L, TRANSACTION, key, fields, () -> 103L)));
        assertEquals(104L, tx.<Long>execute(status -> receipts.execute(1L, ACCOUNT, key, fields, () -> 104L)));
    }

    @Test
    void rollbackAlsoRollsBackTheReceipt() {
        assertThrows(IllegalStateException.class, () -> tx.executeWithoutResult(status -> {
            receipts.execute(1L, TRANSACTION, key, fields, () -> 105L);
            throw new IllegalStateException("模拟业务事务回滚");
        }));
        assertEquals(106L, submit(key, fields, () -> 106L));
    }

    private long submit(String requestId, Object[] parts, LongSupplier create) {
        return tx.execute(status -> receipts.execute(1L, TRANSACTION, requestId, parts, create));
    }
}
