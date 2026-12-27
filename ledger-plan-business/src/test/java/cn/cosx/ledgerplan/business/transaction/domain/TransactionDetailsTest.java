package cn.cosx.ledgerplan.business.transaction.domain;

import cn.cosx.ledgerplan.common.enums.TransactionTypeEnum;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TransactionDetailsTest {
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 1, 10, 0);

    @Test
    void validatesTransferWithoutReadingAccounts() {
        TransactionDetails details = new TransactionDetails(3, null, 1L, 2L,
                new BigDecimal("1.25"), NOW, null, null, null);

        assertEquals(TransactionTypeEnum.TRANSFER, details.validate(NOW, NOW));
    }

    @ParameterizedTest
    @ValueSource(strings = {"0", "-1.25", "1.001", "10000000000000000.00"})
    void rejectsAmountOutsideStorageRange(String amount) {
        TransactionDetails details = new TransactionDetails(2, 3L, 1L, null,
                new BigDecimal(amount), NOW, null, null, null);

        assertThrows(BizException.class, () -> details.validate(NOW, NOW));
    }

    @Test
    void rejectsFutureTransactionOutsideTolerance() {
        TransactionDetails details = new TransactionDetails(1, 3L, null, 1L,
                new BigDecimal("1.25"), null, null, null, null);

        assertEquals(TransactionTypeEnum.INCOME, details.validate(NOW.plusMinutes(5), NOW));
        assertThrows(BizException.class, () -> details.validate(NOW.plusMinutes(5).plusSeconds(1), NOW));
    }
}
