package cn.cosx.ledgerplan.business.category.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CategoryQueryRequest {

    @NotNull(message = "账本不能为空")
    private Long ledgerId;

    /**
     * 1 收入，2 支出；为空时返回全部。
     */
    @Min(value = 1, message = "分类类型只能是 1 或 2")
    @Max(value = 2, message = "分类类型只能是 1 或 2")
    private Integer type;
}
