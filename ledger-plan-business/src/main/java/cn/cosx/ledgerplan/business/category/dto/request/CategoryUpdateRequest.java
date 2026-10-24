package cn.cosx.ledgerplan.business.category.dto.request;

import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CategoryUpdateRequest {

    @Size(max = 64, message = "分类名称不能超过 64 个字符")
    private String categoryName;

    @Size(max = 64, message = "图标不能超过 64 个字符")
    private String icon;

    private Integer sort;
}
