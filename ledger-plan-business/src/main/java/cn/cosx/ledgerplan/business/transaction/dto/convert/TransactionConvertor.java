package cn.cosx.ledgerplan.business.transaction.dto.convert;

import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionCreateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionUpdateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.factory.Mappers;

/**
 * Transaction 查询对象转换
 */
@Mapper
public interface TransactionConvertor {

    TransactionConvertor INSTANCE = Mappers.getMapper(TransactionConvertor.class);

    TransactionSingleLedgerQueryDTO request2Dto(TransactionQueryRequest request);

    TransactionSingleLedgerQueryDTO transactionQuery2Dto(TransactionQueryRequest.TransactionQuery transactionQuery);

    @Mapping(target = "ledgerId", source = "transaction.ledgerId")
    @Mapping(target = "type", source = "transaction.type")
    @Mapping(target = "categoryId", source = "transaction.categoryId")
    @Mapping(target = "payChannel", source = "transaction.payChannel")
    @Mapping(target = "amount", source = "transaction.amount")
    @Mapping(target = "transactionTime", source = "transaction.transactionTime")
    @Mapping(target = "tags", source = "transaction.tags")
    @Mapping(target = "attach_url", source = "transaction.attach_url")
    @Mapping(target = "remark", source = "transaction.remark")
    @Mapping(target = "description", source = "transaction.description")
    TransactionCreateDTO transactionCreate2Dto(TransactionCreateRequest request);

    @Mapping(target = "attachUrl", source = "attach_url")
    Transaction transactionCreate2Entity(TransactionCreateDTO dto);

    @Mapping(target = "transactionId", source = "transaction.transactionId")
    @Mapping(target = "ledgerId", source = "transaction.ledgerId")
    @Mapping(target = "type", source = "transaction.type")
    @Mapping(target = "categoryId", source = "transaction.categoryId")
    @Mapping(target = "payChannel", source = "transaction.payChannel")
    @Mapping(target = "amount", source = "transaction.amount")
    @Mapping(target = "transactionTime", source = "transaction.transactionTime")
    @Mapping(target = "tags", source = "transaction.tags")
    @Mapping(target = "attach_url", source = "transaction.attach_url")
    @Mapping(target = "remark", source = "transaction.remark")
    @Mapping(target = "description", source = "transaction.description")
    TransactionUpdateDTO transactionUpdate2Dto(TransactionUpdateRequest request);

}
