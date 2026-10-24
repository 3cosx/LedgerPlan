package cn.cosx.ledgerplan.business.category.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryCreateRequest {

    @NotNull(message = "账本不能为空")
    private Long ledgerId;

    /**
     * 父分类；一级分类为空。
     */
    private Long parentId;

    @NotBlank(message = "分类名称不能为空")
    @Size(max = 64, message = "分类名称不能超过 64 个字符")
    private String categoryName;

    @Size(max = 64, message = "图标不能超过 64 个字符")
    private String icon;

    /**
     * 1 收入，2 支出。
     */
    @NotNull(message = "分类类型不能为空")
    @Min(value = 1, message = "分类类型只能是 1 或 2")
    @Max(value = 2, message = "分类类型只能是 1 或 2")
    private Integer type;

    private Integer sort;
}
