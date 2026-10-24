package cn.cosx.ledgerplan.business.category.adapter;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Objects;

/**
 * 分类对交易侧的适配：记账前校验分类归属与收支类型。
 */
@Component
@RequiredArgsConstructor
public class CategoryAdapter {

    private final CategoryService categoryService;

    public void verifyForTransaction(Long ledgerId, Long categoryId, Integer type) {
        if (categoryId == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类不能为空");
        }
        Category category = categoryService.getRequired(ledgerId, categoryId);
        if (!Objects.equals(category.getType(), type)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类类型与交易类型不一致");
        }
    }
}
