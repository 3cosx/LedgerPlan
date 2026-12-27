package cn.cosx.ledgerplan.business.category.domain.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.mapper.CategoryMapper;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * 收支分类服务：分类按账本隔离，支持一级分类和二级分类。
 */
@Service
public class CategoryService extends ServiceImpl<CategoryMapper, Category> {

    public List<Category> listTopLevel(Long ledgerId, Integer type) {
        var query = lambdaQuery().eq(Category::getLedgerId, ledgerId)
                .isNull(Category::getParentId);
        if (type != null) {
            query.eq(Category::getType, type);
        }
        return query.orderByAsc(Category::getSort)
                .orderByAsc(Category::getId)
                .list();
    }

    public List<Category> listChildren(Long ledgerId, Long parentId) {
        return lambdaQuery().eq(Category::getLedgerId, ledgerId)
                .eq(Category::getParentId, parentId)
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId)
                .list();
    }

    public List<Category> listByType(Long ledgerId, Integer type) {
        var query = lambdaQuery().eq(Category::getLedgerId, ledgerId);
        if (type != null) {
            query.eq(Category::getType, type);
        }
        return query.orderByAsc(Category::getParentId)
                .orderByAsc(Category::getSort)
                .orderByAsc(Category::getId)
                .list();
    }

    public Category getRequired(Long ledgerId, Long categoryId) {
        return getRequired(ledgerId, categoryId, false);
    }

    public Category getRequiredForUpdate(Long ledgerId, Long categoryId) {
        return getRequired(ledgerId, categoryId, true);
    }

    private Category getRequired(Long ledgerId, Long categoryId, boolean forUpdate) {
        Category category = lambdaQuery().eq(Category::getId, categoryId)
                .eq(Category::getLedgerId, ledgerId)
                .last(forUpdate, "FOR UPDATE")
                .one();
        if (category == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    public Category getRequired(Long categoryId) {
        Category category = getById(categoryId);
        if (category == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "分类不存在");
        }
        return category;
    }

    public boolean existsByLedger(Long ledgerId) {
        return lambdaQuery().eq(Category::getLedgerId, ledgerId).exists();
    }

    public long countChildren(Long ledgerId, Long parentId) {
        return lambdaQuery().eq(Category::getLedgerId, ledgerId)
                .eq(Category::getParentId, parentId)
                .count();
    }

    public boolean hasActiveTransactions(Long ledgerId, Long categoryId) {
        return baseMapper.hasActiveTransactions(ledgerId, categoryId);
    }

    public boolean existsSiblingName(Long ledgerId, Long parentId, Integer type,
                                     String categoryName, Long excludedId) {
        var query = lambdaQuery().eq(Category::getLedgerId, ledgerId)
                .eq(Category::getType, type)
                .eq(Category::getCategoryName, categoryName);
        if (parentId == null) {
            query.isNull(Category::getParentId);
        } else {
            query.eq(Category::getParentId, parentId);
        }
        if (excludedId != null) {
            query.ne(Category::getId, excludedId);
        }
        return query.exists();
    }
}
