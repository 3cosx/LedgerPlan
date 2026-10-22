package cn.cosx.ledgerplan.business.transaction.controller;

import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import cn.cosx.ledgerplan.business.transaction.service.TransactionAggregateService;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RequestMapping("/transaction")
@RestController
@RequiredArgsConstructor
public class TransactionController {

    private final TransactionAggregateService transactionAggregateService;

    @PostMapping("/listTransactionByLeger")
    public Result<List<List<TransactionDTO>>> listTransactionByLeger(@Valid @RequestBody TransactionQueryRequest request) {
        return Result.ok(transactionAggregateService.listTransactionByLeger(request));
    }

    @PostMapping("/createTransaction")
    public Result<Boolean> createTransaction(@Valid @RequestBody TransactionCreateRequest request) {
        transactionAggregateService.createTransaction(request);
        return Result.ok(Boolean.TRUE);
    }

    @PostMapping("/updateTransaction")
    public Result<Boolean> updateTransaction(@Valid @RequestBody TransactionUpdateRequest request) {
        transactionAggregateService.updateTransaction(request);
        return Result.ok(Boolean.TRUE);
    }


}
