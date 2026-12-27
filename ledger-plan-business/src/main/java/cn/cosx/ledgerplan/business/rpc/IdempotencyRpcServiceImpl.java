package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.client.dto.IdempotencyTokenRpcDTO;
import cn.cosx.ledgerplan.client.service.IdempotencyRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.validation.annotation.Validated;

@DubboService(retries = 0)
@Validated
@RequiredArgsConstructor
public class IdempotencyRpcServiceImpl implements IdempotencyRpcService {
    private final IdempotencyService service;

    @Override
    public IdempotencyTokenRpcDTO generate(Long userId) {
        var issued = service.generate(userId);
        return new IdempotencyTokenRpcDTO(issued.token(), issued.expiresInSeconds());
    }
}
