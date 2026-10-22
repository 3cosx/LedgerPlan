package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

/**
 * 交易写入类操作的公共入参：目前只有所属账本。
 */
@Data
public class TransactionBaserUpdate {

    private Long ledgerId;

}
