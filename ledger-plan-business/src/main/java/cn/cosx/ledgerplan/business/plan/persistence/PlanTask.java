package cn.cosx.ledgerplan.business.plan.persistence;

import com.baomidou.mybatisplus.annotation.FieldStrategy;
import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableField;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
public class PlanTask {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private String title;
    private LocalDate plannedDate;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private LocalTime startTime;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String location;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private BigDecimal estimatedCost;
    @TableField(updateStrategy = FieldStrategy.ALWAYS)
    private String currency;
    private boolean completed;
    @TableLogic
    private Integer isDeleted;
}
