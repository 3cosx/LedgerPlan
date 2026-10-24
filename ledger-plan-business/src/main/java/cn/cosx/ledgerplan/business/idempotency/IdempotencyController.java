package cn.cosx.ledgerplan.business.idempotency;

import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 写接口提交前先申请一次性令牌，避免重复提交产生重复流水。
 */
@RestController
@RequestMapping("/idempotency")
@RequiredArgsConstructor
public class IdempotencyController {

    private final IdempotencyService idempotencyService;

    @PostMapping("/token")
    public Result<IdempotencyTokenVO> createToken() {
        Long userId = UserContextHolder.getRequired().userId();
        return Result.ok(idempotencyService.generate(userId));
    }
}
