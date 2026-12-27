package cn.cosx.ledgerplan.business.ledger.domain.service;

import cn.cosx.ledgerplan.business.ledger.domain.convert.LedgerEntityConvertDto;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.spy;

class LedgerServiceTest {
    @Test
    void newLedgerUsesOwnerAndInitializesAmounts() {
        LedgerService service = spy(new LedgerService(Mappers.getMapper(LedgerEntityConvertDto.class)));
        Ledger ledger = new Ledger();
        ledger.setLedgerName("我的账本");
        doReturn(true).when(service).save(ledger);

        var result = service.createLedger(7L, ledger);

        assertEquals(7L, ledger.getUserId());
        assertEquals("CNY", result.getCurrency());
        assertEquals(BigDecimal.ZERO, result.getTotalInAmount());
        assertEquals(BigDecimal.ZERO, result.getTotalOutAmount());
    }
}
