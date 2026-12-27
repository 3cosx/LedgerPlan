package cn.cosx.ledgerplan.business.account.domain.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class Account {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ledgerId;
    private String accountName;
    private Integer type;
    @TableField("is_archived")
    private boolean archived;
    @TableField(exist = false)
    private BigDecimal balance;
}
