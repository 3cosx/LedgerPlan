package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class LedgerRpcUpdateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private String ledgerName;

    private String icon;

    private String description;

    private String currency;
}
