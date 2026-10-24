package cn.cosx.ledgerplan.business.transaction.controller;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyToken;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.business.transaction.service.TransactionAggregateService;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequestMapping("/transaction")
@RestController
@RequiredArgsConstructor
@Validated
public class TransactionController {

    private final TransactionAggregateService transactionAggregateService;

    @PostMapping("/listTransactionByLeger")
    public Result<List<TransactionLedgerPageVO>> listTransactionByLeger(
            @Valid @RequestBody TransactionQueryRequest request) {
        return Result.ok(transactionAggregateService.listTransactionByLeger(request));
    }

    @PostMapping("/detail/{transactionId}")
    public Result<TransactionDTO> getTransaction(@PathVariable @Positive Long transactionId) {
        return Result.ok(transactionAggregateService.getTransaction(currentUserId(), transactionId));
    }

    @PostMapping("/createTransaction")
    public Result<TransactionResponse> createTransaction(
            @RequestHeader(value = IdempotencyToken.HEADER, required = false) String idempotencyToken,
            @Valid @RequestBody TransactionCreateRequest request) {
        return Result.ok(transactionAggregateService.createTransaction(request, idempotencyToken));
    }

    @PostMapping("/updateTransaction")
    public Result<TransactionResponse> updateTransaction(@Valid @RequestBody TransactionUpdateRequest request) {
        return Result.ok(transactionAggregateService.updateTransaction(request));
    }

    @PostMapping("/deleteTransaction/{transactionId}")
    public Result<Void> deleteTransaction(@PathVariable @Positive Long transactionId) {
        transactionAggregateService.deleteTransaction(currentUserId(), transactionId);
        return Result.ok();
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
