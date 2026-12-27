package cn.cosx.ledgerplan.business.transaction.dto.convert;

import cn.cosx.ledgerplan.business.transaction.domain.TransactionDetails;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

@Mapper
public interface TransactionConvertor {
    TransactionConvertor INSTANCE = Mappers.getMapper(TransactionConvertor.class);

    @Mapping(target = "userId", ignore = true)
    TransactionSingleLedgerQueryDTO toQuery(TransactionQueryRequest.TransactionQuery query);

    TransactionDetails toDetails(TransactionCreateRequest.TransactionCreate request);

    TransactionDetails toDetails(TransactionUpdateRequest.TransactionUpdate request);
}
