package cn.cosx.ledgerplan.business.ledger.controller;

import cn.cosx.ledgerplan.business.idempotency.Idempotent;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerCreateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerUpdateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerDeleteResultVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.business.ledger.service.LedgerAggregateService;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/ledger/command")
@RequiredArgsConstructor
@Validated
public class LedgerCommandController {

    private final LedgerAggregateService ledgerAggregateService;

    @Idempotent
    @PostMapping("/create")
    public Result<LedgerVO> createLedger(@Valid @RequestBody LedgerCreateRequest request) {
        return Result.ok(ledgerAggregateService.createLedger(currentUserId(), request));
    }

    @PostMapping("/update/{ledgerId}")
    public Result<LedgerVO> updateLedger(@PathVariable @Positive Long ledgerId,
                                         @Valid @RequestBody LedgerUpdateRequest request) {
        return Result.ok(ledgerAggregateService.updateLedger(currentUserId(), ledgerId, request));
    }

    @PostMapping("/delete/{ledgerId}")
    public Result<LedgerDeleteResultVO> deleteLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.deleteLedger(currentUserId(), ledgerId));
    }

    @PostMapping("/archive/{ledgerId}")
    public Result<LedgerVO> archiveLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.archiveLedger(currentUserId(), ledgerId));
    }

    @PostMapping("/unarchive/{ledgerId}")
    public Result<LedgerVO> unarchiveLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.unarchiveLedger(currentUserId(), ledgerId));
    }

    @PostMapping("/default/{ledgerId}")
    public Result<LedgerVO> setDefaultLedger(@PathVariable @Positive Long ledgerId) {
        return Result.ok(ledgerAggregateService.setDefaultLedger(currentUserId(), ledgerId));
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
