package cn.cosx.ledgerplan.business.transaction.dto.vo;

import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import lombok.Data;

import java.util.List;

/**
 * 单个账本的一页流水。
 */
@Data
public class TransactionLedgerPageVO {

    private Long ledgerId;

    private List<TransactionDTO> items;

    private boolean hasMore;

    public static TransactionLedgerPageVO of(Long ledgerId, List<TransactionDTO> items, boolean hasMore) {
        TransactionLedgerPageVO page = new TransactionLedgerPageVO();
        page.setLedgerId(ledgerId);
        page.setItems(items);
        page.setHasMore(hasMore);
        return page;
    }
}
