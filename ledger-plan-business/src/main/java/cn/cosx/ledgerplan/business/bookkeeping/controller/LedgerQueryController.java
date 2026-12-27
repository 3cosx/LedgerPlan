package cn.cosx.ledgerplan.business.bookkeeping.controller;

import cn.cosx.ledgerplan.business.bookkeeping.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerListVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ledger")
@RequiredArgsConstructor
@Validated
public class LedgerQueryController {
    private final LedgerAggregateService ledgerAggregateService;

    @GetMapping
    public Result<LedgerVO> getMyLedger() {
        return Result.ok(ledgerAggregateService.getOrCreateLedger(currentUserId()));
    }

    @PostMapping("/query/list")
    public Result<LedgerListVO> getLedgerListByUser() {
        return Result.ok(ledgerAggregateService.getLedgerList(currentUserId()));
    }

    @PostMapping("/query/detail/{ledgerId}")
    public Result<LedgerVO> getLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.getLedger(currentUserId(), ledgerId));
    }

    @PostMapping("/query/statistics/{ledgerId}")
    public Result<LedgerStatisticsVO> getLedgerStatistics(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.getLedgerStatistics(currentUserId(), ledgerId));
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
