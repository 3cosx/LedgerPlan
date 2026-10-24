package cn.cosx.ledgerplan.business.transaction.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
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
        private Long ledgerId;

        /**
         * 1 收入（转入），2 支出。
         */
        @NotNull(message = "交易类型不能为空")
        @Min(value = 1, message = "交易类型只能是 1 或 2")
        @Max(value = 2, message = "交易类型只能是 1 或 2")
        private Integer type;

        @NotNull(message = "分类不能为空")
        private Long categoryId;

        @NotNull(message = "支付渠道不能为空")
        private Integer payChannel;

        @NotNull(message = "金额不能为空")
        @DecimalMin(value = "0.01", message = "金额必须大于 0")
        private BigDecimal amount;

        /**
         * 交易时间；为空时取当前时间。
         */
        private LocalDateTime transactionTime;

        /**
         * 逗号分隔的标签。
         */
        private String tags;

        private String attach_url;

        private String remark;

        private String description;

    }
}
