package cn.cosx.ledgerplan.business.category.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class DefaultCategoryInitializerTest {

    @Mock
    private CategoryService categoryService;

    @Test
    @SuppressWarnings("unchecked")
    void writesTwoLevelSystemCategories() {
        when(categoryService.existsByLedger(10L)).thenReturn(false);
        AtomicLong id = new AtomicLong(1);
        when(categoryService.saveBatch(anyList())).thenAnswer(invocation -> {
            List<Category> categories = invocation.getArgument(0);
            categories.forEach(category -> category.setId(id.getAndIncrement()));
            return true;
        });

        new DefaultCategoryInitializer(categoryService).initialize(7L, 10L);

        ArgumentCaptor<List<Category>> captor = ArgumentCaptor.forClass(List.class);
        verify(categoryService, times(2)).saveBatch(captor.capture());
        List<Category> parents = captor.getAllValues().get(0);
        List<Category> children = captor.getAllValues().get(1);

        assertEquals(11, parents.size());
        assertEquals(18, children.size());
        assertTrue(parents.stream().allMatch(category -> category.getParentId() == null
                && category.getIsSystem() == 1 && category.getCreateBy().equals(7L)));
        assertTrue(children.stream().allMatch(category -> category.getParentId() != null
                && category.getIsSystem() == 1 && category.getLedgerId().equals(10L)));
        assertTrue(parents.stream().anyMatch(category -> category.getType() == 1));
        assertTrue(parents.stream().anyMatch(category -> category.getType() == 2));
    }

    @Test
    void skipsLedgerThatAlreadyHasCategories() {
        when(categoryService.existsByLedger(10L)).thenReturn(true);

        new DefaultCategoryInitializer(categoryService).initialize(7L, 10L);

        verify(categoryService, never()).saveBatch(anyList());
    }
}
