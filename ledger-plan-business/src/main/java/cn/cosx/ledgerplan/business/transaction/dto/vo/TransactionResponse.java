package cn.cosx.ledgerplan.business.transaction.dto.vo;

import cn.cosx.ledgerplan.common.tool.BaseResponse;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class TransactionResponse extends BaseResponse {
    private String transactionId;

    public static class TransactionResponseBuilder {
        private String transactionId;

        public TransactionResponseBuilder orderId(String orderId) {
            this.transactionId = orderId;
            return this;
        }


        public TransactionResponse buildSuccess() {
            TransactionResponse transactionResponse = new TransactionResponse();
            transactionResponse.setTransactionId(transactionId);
            transactionResponse.setSuccess(true);
            return transactionResponse;
        }


        public TransactionResponse buildFail(String code, String msg) {
            TransactionResponse transactionResponse = new TransactionResponse();
            transactionResponse.setTransactionId(transactionId);
            transactionResponse.setSuccess(false);
            return transactionResponse;
        }
    }
}
