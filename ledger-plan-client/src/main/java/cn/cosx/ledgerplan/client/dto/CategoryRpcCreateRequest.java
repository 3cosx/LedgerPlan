package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class CategoryRpcCreateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long ledgerId;

    private Long parentId;

    private String categoryName;

    private String icon;

    private Integer type;

    private Integer sort;
}
