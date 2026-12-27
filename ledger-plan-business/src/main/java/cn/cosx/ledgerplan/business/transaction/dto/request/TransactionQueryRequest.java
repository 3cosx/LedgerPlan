package cn.cosx.ledgerplan.business.transaction.dto.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TransactionQueryRequest {

    @Valid
    @Size(max = 1, message = "每次只查询当前账本")
    private List<@NotNull TransactionQuery> transactions;

    @Data
    public static class TransactionQuery {
        @Positive
        private Long ledgerId;

        @Positive
        private Long planTaskId;

        private Integer type;

        private Long categoryId;

        private Long accountId;

        /**
         * 关键字，匹配备注或标签。
         */
        @Size(max = 50, message = "关键字不能超过 50 个字符")
        private String keyword;

        @DecimalMin(value = "0.00", message = "最小金额不能为负数")
        private BigDecimal minAmount;

        @DecimalMin(value = "0.00", message = "最大金额不能为负数")
        private BigDecimal maxAmount;

        /**
         * 标签筛选，多个标签之间为 AND 关系。
         */
        @Size(max = 10, message = "一次最多筛选 10 个标签")
        private List<@Size(max = 32, message = "单个标签不能超过 32 个字符") String> tags;

        private LocalDateTime startTime;

        private LocalDateTime endTime;

        /**
         * 复合游标：上一页最后一条流水的交易时间。
         * 与 lastTransactionId 必须同时传或同时不传。
         */
        private LocalDateTime lastTransactionTime;

        /**
         * 复合游标：上一页最后一条流水的主键。
         */
        private Long lastTransactionId;

        /**
         * 每页条数，服务端限制在 1~100，默认 20。
         */
        private Integer size;

    }
}
