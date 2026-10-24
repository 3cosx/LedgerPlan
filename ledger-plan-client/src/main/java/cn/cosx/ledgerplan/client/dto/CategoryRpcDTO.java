package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.util.List;

@Data
public class CategoryRpcDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long ledgerId;

    private Long parentId;

    private String categoryName;

    private String icon;

    private Integer type;

    private Integer isSystem;

    private Integer sort;

    private List<CategoryRpcDTO> children;
}
