package cn.cosx.ledgerplan.business.transaction.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 更新一笔交易的入参。
 *
 * <p>流水所属账本不可变更，ledgerId 只用于校验这笔流水确实在该账本下。</p>
 */
@Data
public class TransactionUpdateRequest {

    @Valid
    @NotNull(message = "交易信息不能为空")
    private TransactionUpdate transaction;

    @Data
    public static class TransactionUpdate {


        @NotNull
        @Positive
        private Long ledgerId;

        @NotNull(message = "交易主键不能为空")
        private Long transactionId;

        @NotNull(message = "交易类型不能为空")
        @Min(1)
        @Max(3)
        private Integer type;

        @Positive
        private Long categoryId;

        @Positive
        private Long sourceAccountId;

        @Positive
        private Long destinationAccountId;

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        @Digits(integer = 16, fraction = 2)
        private BigDecimal amount;

        /**
         * 交易时间；为空时保持原值。
         */
        private LocalDateTime transactionTime;

        /**
         * 逗号分隔的标签；为空时保持原值。
         */
        private String tags;

        private String attachUrl;

        private String remark;


    }
}
