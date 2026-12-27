package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.account.domain.entity.Account;
import cn.cosx.ledgerplan.business.account.service.AccountService;
import cn.cosx.ledgerplan.client.dto.AccountRpcDTO;
import cn.cosx.ledgerplan.client.service.AccountRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.validation.annotation.Validated;

import java.util.List;

@DubboService(retries = 0)
@Validated
@RequiredArgsConstructor
public class AccountRpcServiceImpl implements AccountRpcService {
    private final AccountService accountService;

    @Override
    public List<AccountRpcDTO> list(Long userId, Long ledgerId) {
        return accountService.list(userId, ledgerId).stream().map(this::toRpc).toList();
    }

    @Override
    public AccountRpcDTO create(Long userId, Long ledgerId, String accountName, Integer type,
                                String requestId) {
        return toRpc(accountService.create(userId, ledgerId, accountName, type, requestId));
    }

    @Override
    public void update(Long userId, Long ledgerId, Long accountId, String accountName, boolean archived) {
        accountService.update(userId, ledgerId, accountId, accountName, archived);
    }

    private AccountRpcDTO toRpc(Account account) {
        return new AccountRpcDTO(account.getId(), account.getLedgerId(), account.getAccountName(),
                account.getType(), account.isArchived(), account.getBalance());
    }
}
