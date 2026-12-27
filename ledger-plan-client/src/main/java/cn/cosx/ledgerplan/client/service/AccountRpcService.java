package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.AccountRpcDTO;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

import java.util.List;

public interface AccountRpcService {
    List<AccountRpcDTO> list(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId);

    AccountRpcDTO create(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId,
                         @NotBlank @Size(max = 64) String accountName, @NotNull Integer type, @NotNull String requestId);

    void update(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId, @NotNull @Positive Long accountId,
                @NotBlank @Size(max = 64) String accountName, boolean archived);
}
