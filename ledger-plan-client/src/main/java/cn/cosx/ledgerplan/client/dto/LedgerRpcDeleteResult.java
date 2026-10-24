package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;

@Data
public class LedgerRpcDeleteResult implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long ledgerId;

    private boolean deleted;

    private boolean archived;
}
