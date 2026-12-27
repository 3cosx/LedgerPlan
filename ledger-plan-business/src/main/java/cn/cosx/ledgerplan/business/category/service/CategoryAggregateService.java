package cn.cosx.ledgerplan.business.category.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.business.category.dto.convert.CategoryConvertor;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryCreateRequest;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryUpdateRequest;
import cn.cosx.ledgerplan.business.category.dto.vo.CategoryVO;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Isolation;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * 分类的读写用例：树形查询先取一级分类，再并行补齐每个一级分类的子分类。
 */
@Service
public class CategoryAggregateService {

    private static final long QUERY_TIMEOUT_SECONDS = 3;
    private static final int SYSTEM_CATEGORY = 1;

    private final CategoryService categoryService;

    private final CategoryConvertor categoryConvertor;

    private final LedgerAdapter ledgerAdapter;

    private final Executor ledgerPlanTaskExecutor;

    public CategoryAggregateService(CategoryService categoryService,
                                    CategoryConvertor categoryConvertor,
                                    LedgerAdapter ledgerAdapter,
                                    @Qualifier("ledgerPlanTaskExecutor") Executor ledgerPlanTaskExecutor) {
        this.categoryService = categoryService;
        this.categoryConvertor = categoryConvertor;
        this.ledgerAdapter = ledgerAdapter;
        this.ledgerPlanTaskExecutor = ledgerPlanTaskExecutor;
    }

    public List<CategoryVO> listTree(Long userId, Long ledgerId, Integer type) {
        requireLedgerId(ledgerId);
        ledgerAdapter.verifyOwner(userId, ledgerId);
        List<Category> parents = categoryService.listTopLevel(ledgerId, type);
        if (parents.isEmpty()) {
            return List.of();
        }
        List<CompletableFuture<List<Category>>> futures;
        try {
            futures = parents.stream()
                    .map(parent -> CompletableFuture.supplyAsync(
                            () -> categoryService.listChildren(ledgerId, parent.getId()), ledgerPlanTaskExecutor))
                    .toList();
        } catch (RejectedExecutionException ex) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "系统繁忙，请稍后重试");
        }

        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .orTimeout(QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .join();
        } catch (CompletionException ex) {
            futures.forEach(future -> future.cancel(true));
            throw unwrapFailure(ex);
        }

        List<CategoryVO> tree = new ArrayList<>(parents.size());
        for (int i = 0; i < parents.size(); i++) {
            CategoryVO parent = categoryConvertor.toVo(parents.get(i));
            parent.setChildren(futures.get(i).join().stream().map(categoryConvertor::toVo).toList());
            tree.add(parent);
        }
        return tree;
    }

    public List<CategoryVO> list(Long userId, Long ledgerId, Integer type) {
        requireLedgerId(ledgerId);
        ledgerAdapter.verifyOwner(userId, ledgerId);
        return categoryService.listByType(ledgerId, type).stream()
                .map(categoryConvertor::toVo)
                .toList();
    }

    public CategoryVO getCategory(Long userId, Long categoryId) {
        Category category = categoryService.getRequired(categoryId);
        ledgerAdapter.verifyOwner(userId, category.getLedgerId());
        return categoryConvertor.toVo(category);
    }

    @Transactional
    public CategoryVO createCategory(Long userId, CategoryCreateRequest request) {
        requireLedgerId(request.getLedgerId());
        validateType(request.getType());
        ledgerAdapter.lockShared(userId, request.getLedgerId());
        Category parent = null;
        if (request.getParentId() != null) {
            parent = categoryService.getRequired(request.getLedgerId(), request.getParentId());
            if (parent.getParentId() != null) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "分类最多支持两级");
            }
            if (!Objects.equals(parent.getType(), request.getType())) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "子分类类型必须与父分类一致");
            }
        }
        String categoryName = normalizeName(request.getCategoryName());
        Category category = new Category();
        category.setLedgerId(request.getLedgerId());
        category.setParentId(parent == null ? null : parent.getId());
        category.setCategoryName(categoryName);
        category.setIcon(request.getIcon());
        category.setType(request.getType());
        category.setIsSystem(0);
        category.setSort(request.getSort() == null ? 0 : request.getSort());
        category.setCreateBy(userId);
        category.setUpdateBy(userId);
        category.setVersion(0);
        category.setIsDeleted(0);
        try {
            if (!categoryService.save(category)) {
                throw new BizException(CommonErrorCode.INTERNAL_ERROR, "分类创建失败");
            }
        } catch (DuplicateKeyException ex) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "同层级已存在同名分类");
        }
        return categoryConvertor.toVo(category);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public CategoryVO updateCategory(Long userId, Long categoryId, CategoryUpdateRequest request) {
        Long ledgerId = categoryService.getRequired(categoryId).getLedgerId();
        ledgerAdapter.lockWritable(userId, ledgerId);
        Category category = categoryService.getRequired(ledgerId, categoryId);
        ensureEditable(category);
        if (request.getCategoryName() != null) {
            String categoryName = normalizeName(request.getCategoryName());
            if (categoryService.existsSiblingName(category.getLedgerId(), category.getParentId(),
                    category.getType(), categoryName, categoryId)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "同层级已存在同名分类");
            }
            category.setCategoryName(categoryName);
        }
        if (request.getIcon() != null) {
            category.setIcon(request.getIcon());
        }
        if (request.getSort() != null) {
            category.setSort(request.getSort());
        }
        category.setUpdateBy(userId);
        category.setUpdatedAt(null);
        if (!categoryService.updateById(category)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类已变更，请刷新后重试");
        }
        return categoryConvertor.toVo(category);
    }

    @Transactional(isolation = Isolation.READ_COMMITTED)
    public void deleteCategory(Long userId, Long categoryId) {
        Long ledgerId = categoryService.getRequired(categoryId).getLedgerId();
        ledgerAdapter.lockWritable(userId, ledgerId);
        Category category = categoryService.getRequired(ledgerId, categoryId);
        ensureEditable(category);
        if (categoryService.countChildren(category.getLedgerId(), categoryId) > 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "请先删除子分类");
        }
        if (categoryService.hasActiveTransactions(ledgerId, categoryId)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类下已有流水，无法删除");
        }
        if (!categoryService.removeById(categoryId)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类已变更，请刷新后重试");
        }
    }

    private void ensureEditable(Category category) {
        if (Objects.equals(category.getIsSystem(), SYSTEM_CATEGORY)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "系统分类不支持修改或删除");
        }
    }

    private String normalizeName(String categoryName) {
        if (categoryName == null || categoryName.isBlank()) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类名称不能为空");
        }
        return categoryName.trim();
    }

    private void requireLedgerId(Long ledgerId) {
        if (ledgerId == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本不能为空");
        }
    }

    private void validateType(Integer type) {
        if (type == null || (type != 1 && type != 2)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "分类类型只能是 1（收入）或 2（支出）");
        }
    }

    private BizException unwrapFailure(Throwable throwable) {
        Throwable cause = throwable;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof BizException bizException) {
            return bizException;
        }
        return new BizException(CommonErrorCode.INTERNAL_ERROR, "查询失败，请稍后重试");
    }
}
