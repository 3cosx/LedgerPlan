package cn.cosx.ledgerplan.business.transaction.dto.vo;

import cn.cosx.ledgerplan.common.tool.BaseResponse;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TransactionResponse extends BaseResponse {

    private Long transactionId;
}
