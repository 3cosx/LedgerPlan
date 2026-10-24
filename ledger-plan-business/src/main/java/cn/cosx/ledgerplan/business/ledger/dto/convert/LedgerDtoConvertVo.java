package cn.cosx.ledgerplan.business.ledger.dto.convert;

import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerListDTO;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerListVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import org.mapstruct.Mapper;
import org.mapstruct.MappingConstants;

@Mapper(componentModel = MappingConstants.ComponentModel.SPRING)
public interface LedgerDtoConvertVo {
    LedgerVO toVo(LedgerDTO ledger);

    LedgerVO toVo(Ledger ledger);

    LedgerListVO toVo(LedgerListDTO ledgerList);
}
