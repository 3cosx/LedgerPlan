package cn.cosx.ledgerplan.business.account.controller;

import cn.cosx.ledgerplan.business.account.domain.entity.Account;
import cn.cosx.ledgerplan.business.account.service.AccountService;
import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/account/{ledgerId}")
@RequiredArgsConstructor
@Validated
public class AccountController {
    private final AccountService accountService;

    @GetMapping
    public Result<List<Account>> list(@PathVariable @Positive Long ledgerId) {
        return Result.ok(accountService.list(currentUserId(), ledgerId));
    }

    @PostMapping
    public Result<Account> create(@PathVariable @Positive Long ledgerId, @Valid @RequestBody CreateRequest request,
                                  @RequestHeader(value = CreateReceipts.HEADER, required = false) String requestId) {
        return Result.ok(accountService.create(currentUserId(), ledgerId, request.accountName(), request.type(), requestId));
    }

    @PutMapping("/{accountId}")
    public Result<Void> update(@PathVariable @Positive Long ledgerId, @PathVariable @Positive Long accountId,
                               @Valid @RequestBody UpdateRequest request) {
        accountService.update(currentUserId(), ledgerId, accountId, request.accountName(), request.archived());
        return Result.ok();
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }

    public record CreateRequest(@NotBlank @Size(max = 64) String accountName, @NotNull Integer type) {
    }

    public record UpdateRequest(@NotBlank @Size(max = 64) String accountName, @NotNull Boolean archived) {
    }
}
