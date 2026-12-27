package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.IdempotencyTokenRpcDTO;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

public interface IdempotencyRpcService {
    IdempotencyTokenRpcDTO generate(@NotNull @Positive Long userId);
}
