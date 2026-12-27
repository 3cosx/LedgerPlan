package cn.cosx.ledgerplan.business.bookkeeping.controller;

import cn.cosx.ledgerplan.business.bookkeeping.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerCreateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerUpdateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ledger")
@RequiredArgsConstructor
@Validated
public class LedgerCommandController {
    private final LedgerAggregateService ledgerAggregateService;

    @PutMapping
    public Result<LedgerVO> updateMyLedger(@Valid @RequestBody LedgerUpdateRequest request) {
        Long userId = currentUserId();
        Long ledgerId = ledgerAggregateService.getOrCreateLedger(userId).getId();
        return Result.ok(ledgerAggregateService.updateLedger(userId, ledgerId, request));
    }

    @PostMapping("/command/create")
    public Result<LedgerVO> createLedger(@Valid @RequestBody LedgerCreateRequest request) {
        return Result.ok(ledgerAggregateService.createLedger(currentUserId(), request));
    }

    @PostMapping("/command/update/{ledgerId}")
    public Result<LedgerVO> updateLedger(@PathVariable @Positive Long ledgerId,
                                         @Valid @RequestBody LedgerUpdateRequest request) {
        return Result.ok(ledgerAggregateService.updateLedger(currentUserId(), ledgerId, request));
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
