package cn.cosx.ledgerplan.business.ledger.controller;

import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerListRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerListVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import jakarta.validation.constraints.Positive;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import cn.cosx.ledgerplan.common.tool.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ledger/query")
@RequiredArgsConstructor
@Validated
public class LedgerQueryController {

    private final LedgerAggregateService ledgerAggregateService;


    @PostMapping("/list")
    public Result<LedgerListVO> getLedgerListByUser(@RequestBody(required = false) LedgerListRequest request) {
        boolean includeArchived = request != null && Boolean.TRUE.equals(request.getIncludeArchived());
        return Result.ok(ledgerAggregateService.getLedgerList(includeArchived));
    }

    @PostMapping("/detail/{ledgerId}")
    public Result<LedgerVO> getLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.getLedger(ledgerId));
    }

    @PostMapping("/statistics/{ledgerId}")
    public Result<LedgerStatisticsVO> getLedgerStatistics(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.getLedgerStatistics(ledgerId));
    }


}
