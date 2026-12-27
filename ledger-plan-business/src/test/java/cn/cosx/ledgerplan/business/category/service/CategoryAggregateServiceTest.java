package cn.cosx.ledgerplan.business.category.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.business.category.dto.convert.CategoryConvertor;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryCreateRequest;
import cn.cosx.ledgerplan.business.category.dto.vo.CategoryVO;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CategoryAggregateServiceTest {

    @Mock
    private CategoryService categoryService;
    @Mock
    private CategoryConvertor categoryConvertor;
    @Mock
    private LedgerAdapter ledgerAdapter;

    private CategoryAggregateService service;

    @BeforeEach
    void setUp() {
        service = new CategoryAggregateService(categoryService, categoryConvertor, ledgerAdapter, Runnable::run);
    }

    @Test
    void treeLoadsChildrenForEveryTopLevelCategory() {
        Category income = category(1L, null);
        Category expense = category(2L, null);
        Category salary = category(11L, 1L);
        when(categoryService.listTopLevel(10L, null)).thenReturn(List.of(income, expense));
        when(categoryService.listChildren(10L, 1L)).thenReturn(List.of(salary));
        when(categoryService.listChildren(10L, 2L)).thenReturn(List.of());
        when(categoryConvertor.toVo(income)).thenReturn(vo(1L));
        when(categoryConvertor.toVo(expense)).thenReturn(vo(2L));
        when(categoryConvertor.toVo(salary)).thenReturn(vo(11L));

        List<CategoryVO> tree = service.listTree(7L, 10L, null);

        verify(ledgerAdapter).verifyOwner(7L, 10L);
        assertEquals(2, tree.size());
        assertEquals(1, tree.get(0).getChildren().size());
        assertEquals(11L, tree.get(0).getChildren().get(0).getId());
        assertEquals(0, tree.get(1).getChildren().size());
    }

    @Test
    void deleteRejectsCategoryUsedByTransactions() {
        Category category = category(5L, null);
        when(categoryService.getRequired(5L)).thenReturn(category);
        when(categoryService.getRequired(10L, 5L)).thenReturn(category);
        when(categoryService.hasActiveTransactions(10L, 5L)).thenReturn(true);

        assertThrows(BizException.class, () -> service.deleteCategory(7L, 5L));
    }

    @Test
    void createsCategoryWithSharedLedgerLock() {
        CategoryCreateRequest request = createRequest();
        when(categoryService.save(any(Category.class))).thenReturn(true);
        when(categoryConvertor.toVo(any(Category.class))).thenReturn(vo(12L));

        assertEquals(12L, service.createCategory(7L, request).getId());
        verify(ledgerAdapter).lockShared(7L, 10L);
        verify(ledgerAdapter, never()).lockWritable(7L, 10L);
    }

    @Test
    void translatesConflictingSiblingCreatedByAnotherRequest() {
        CategoryCreateRequest request = createRequest();
        when(categoryService.save(any(Category.class)))
                .thenThrow(new DuplicateKeyException("uk_category_active_sibling"));

        BizException error = assertThrows(BizException.class, () -> service.createCategory(7L, request));
        assertEquals("同层级已存在同名分类", error.getMessage());
    }

    private CategoryCreateRequest createRequest() {
        CategoryCreateRequest request = new CategoryCreateRequest();
        request.setLedgerId(10L);
        request.setType(2);
        request.setCategoryName("咖啡");
        return request;
    }

    private Category category(Long id, Long parentId) {
        Category category = new Category();
        category.setId(id);
        category.setLedgerId(10L);
        category.setParentId(parentId);
        category.setType(1);
        category.setIsSystem(0);
        return category;
    }

    private CategoryVO vo(Long id) {
        CategoryVO vo = new CategoryVO();
        vo.setId(id);
        return vo;
    }
}
