package cn.cosx.ledgerplan.business.bookkeeping.controller;

import cn.cosx.ledgerplan.business.bookkeeping.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionConvertor;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.business.transaction.service.TransactionQueryService;
import cn.cosx.ledgerplan.business.transaction.service.TransactionWriteManager;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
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

    private final LedgerAggregateService ledgerAggregateService;
    private final TransactionQueryService transactionQueryService;
    private final TransactionWriteManager transactionWriteManager;
    private final IdempotencyService legacyTokens;

    @PostMapping("/listTransactionByLeger")
    public Result<List<TransactionLedgerPageVO>> listTransactionByLeger(
            @Valid @RequestBody TransactionQueryRequest request) {
        var queries = request.getTransactions();
        var query = queries == null || queries.isEmpty()
                ? new TransactionSingleLedgerQueryDTO()
                : TransactionConvertor.INSTANCE.toQuery(queries.getFirst());
        return Result.ok(List.of(ledgerAggregateService.listTransactions(currentUserId(), query)));
    }

    @PostMapping("/detail/{transactionId}")
    public Result<TransactionDTO> getTransaction(@PathVariable @Positive Long transactionId) {
        return Result.ok(transactionQueryService.getTransaction(currentUserId(), transactionId));
    }

    @PostMapping("/createTransaction")
    public Result<TransactionResponse> createTransaction(
            @Valid @RequestBody TransactionCreateRequest request,
            @RequestHeader(value = CreateReceipts.HEADER, required = false) String requestId,
            @RequestHeader(value = IdempotencyService.HEADER, required = false) String legacyToken) {
        var transaction = request.getTransaction();
        var user = UserContextHolder.getRequired();
        if (transaction.getPlanTaskId() != null && !user.hasPermission("plan:manage")) {
            throw new BizException(CommonErrorCode.FORBIDDEN, "需要日程权限才能关联任务");
        }
        if (requestId == null && legacyToken != null) {
            legacyTokens.consume(user.userId(), legacyToken);
            requestId = legacyToken;
        }
        Long id = transactionWriteManager.create(user.userId(), transaction.getLedgerId(),
                TransactionConvertor.INSTANCE.toDetails(transaction), transaction.getPlanTaskId(), requestId);
        return saved(id);
    }

    @PostMapping("/updateTransaction")
    public Result<TransactionResponse> updateTransaction(@Valid @RequestBody TransactionUpdateRequest request) {
        var transaction = request.getTransaction();
        Long id = transactionWriteManager.update(currentUserId(), transaction.getLedgerId(), transaction.getTransactionId(),
                TransactionConvertor.INSTANCE.toDetails(transaction));
        return saved(id);
    }

    @PostMapping("/deleteTransaction/{transactionId}")
    public Result<Void> deleteTransaction(@PathVariable @Positive Long transactionId) {
        transactionWriteManager.delete(currentUserId(), transactionId);
        return Result.ok();
    }

    private Result<TransactionResponse> saved(Long id) {
        TransactionResponse response = new TransactionResponse();
        response.setTransactionId(id);
        response.setSuccess(true);
        return Result.ok(response);
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
