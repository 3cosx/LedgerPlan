package cn.cosx.ledgerplan.business.category.dto.vo;

import lombok.Data;

import java.util.List;

@Data
public class CategoryVO {

    private Long id;

    private Long ledgerId;

    private Long parentId;

    private String categoryName;

    private String icon;

    /**
     * 1 收入，2 支出。
     */
    private Integer type;

    /**
     * 0 用户自定义，1 系统默认。
     */
    private Integer isSystem;

    private Integer sort;

    /**
     * 子分类；平铺查询时为 null。
     */
    private List<CategoryVO> children;
}
