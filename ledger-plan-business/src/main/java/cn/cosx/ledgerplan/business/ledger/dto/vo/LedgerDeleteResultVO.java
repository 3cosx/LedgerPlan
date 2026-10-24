package cn.cosx.ledgerplan.business.ledger.dto.vo;

import lombok.Data;

/**
 * 账本删除结果：有流水时先归档，归档后才真正逻辑删除。
 */
@Data
public class LedgerDeleteResultVO {

    private Long ledgerId;

    private boolean deleted;

    private boolean archived;
}
