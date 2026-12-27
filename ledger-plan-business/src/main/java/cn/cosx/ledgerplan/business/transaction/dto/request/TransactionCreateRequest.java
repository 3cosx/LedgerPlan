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
 * 记一笔交易的入参。
 */
@Data
public class TransactionCreateRequest {

    @Valid
    @NotNull(message = "交易信息不能为空")
    private TransactionCreate transaction;

    @Data
    public static class TransactionCreate {

        @NotNull(message = "账本不能为空")
        @Positive
        private Long ledgerId;

        @Positive
        private Long planTaskId;

        /**
         * 1 收入，2 支出，3 转账。
         */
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
         * 交易时间；为空时取当前时间。
         */
        private LocalDateTime transactionTime;

        /**
         * 逗号分隔的标签。
         */
        private String tags;

        private String attachUrl;

        private String remark;


    }
}
