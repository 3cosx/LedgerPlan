package cn.cosx.ledgerplan.business.ledger.dto.request;

import lombok.Data;

@Data
public class LedgerListRequest {

    /**
     * 是否包含已归档账本，默认 false。
     */
    private Boolean includeArchived;
}
