package cn.cosx.ledgerplan.business.account.service;

import cn.cosx.ledgerplan.business.account.domain.entity.Account;
import cn.cosx.ledgerplan.business.account.domain.mapper.AccountMapper;
import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.common.enums.PayChannelEnum;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class AccountService {
    private final LedgerAdapter ledgerAdapter;
    private final AccountMapper accountMapper;
    private final CreateReceipts receipts;

    @Transactional(readOnly = true)
    public List<Account> list(Long userId, Long ledgerId) {
        ledgerAdapter.verifyOwner(userId, ledgerId);
        return accountMapper.listWithBalances(ledgerId);
    }

    @Transactional
    public Account create(Long userId, Long ledgerId, String name, Integer type, String requestId) {
        ledgerAdapter.lockWritable(userId, ledgerId);
        if (PayChannelEnum.getByCode(type) == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账户类型不合法");
        }
        Account account = new Account();
        account.setLedgerId(ledgerId);
        account.setAccountName(name.trim());
        account.setType(type);
        if (requestId == null) {
            insert(account);
        } else {
            var fields = new Object[]{ledgerId, account.getAccountName(), type};
            account.setId(receipts.execute(userId, CreateReceipts.Operation.ACCOUNT, requestId, fields,
                    () -> insert(account)));
        }
        account.setBalance(BigDecimal.ZERO);
        return account;
    }

    private long insert(Account account) {
        try {
            accountMapper.insert(account);
            return account.getId();
        } catch (DuplicateKeyException ex) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本内已存在同名账户");
        }
    }

    @Transactional
    public void update(Long userId, Long ledgerId, Long accountId, String name, boolean archived) {
        ledgerAdapter.lockWritable(userId, ledgerId);
        Account account = requiredAccount(ledgerId, accountId);
        account.setAccountName(name.trim());
        account.setArchived(archived);
        try {
            accountMapper.updateById(account);
        } catch (DuplicateKeyException ex) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本内已存在同名账户");
        }
    }

    public void requireActive(Long ledgerId, Long accountId) {
        if (requiredAccount(ledgerId, accountId).isArchived()) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账户已归档");
        }
    }

    private Account requiredAccount(Long ledgerId, Long accountId) {
        Account account = accountMapper.selectById(accountId);
        if (account == null || !Objects.equals(ledgerId, account.getLedgerId())) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "账户不存在");
        }
        return account;
    }
}
