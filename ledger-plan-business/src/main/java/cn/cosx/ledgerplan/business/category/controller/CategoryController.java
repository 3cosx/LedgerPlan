package cn.cosx.ledgerplan.business.category.controller;

import cn.cosx.ledgerplan.business.category.dto.request.CategoryCreateRequest;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryQueryRequest;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryUpdateRequest;
import cn.cosx.ledgerplan.business.category.dto.vo.CategoryVO;
import cn.cosx.ledgerplan.business.category.service.CategoryAggregateService;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/category")
@RequiredArgsConstructor
@Validated
public class CategoryController {

    private final CategoryAggregateService categoryAggregateService;

    @PostMapping("/query/tree")
    public Result<List<CategoryVO>> listTree(@Valid @RequestBody CategoryQueryRequest request) {
        return Result.ok(categoryAggregateService.listTree(currentUserId(), request.getLedgerId(), request.getType()));
    }

    @PostMapping("/query/list")
    public Result<List<CategoryVO>> list(@Valid @RequestBody CategoryQueryRequest request) {
        return Result.ok(categoryAggregateService.list(currentUserId(), request.getLedgerId(), request.getType()));
    }

    @PostMapping("/query/detail/{categoryId}")
    public Result<CategoryVO> getCategory(@PathVariable @Positive Long categoryId) {
        return Result.ok(categoryAggregateService.getCategory(currentUserId(), categoryId));
    }

    @PostMapping("/command/create")
    public Result<CategoryVO> createCategory(@Valid @RequestBody CategoryCreateRequest request) {
        return Result.ok(categoryAggregateService.createCategory(currentUserId(), request));
    }

    @PostMapping("/command/update/{categoryId}")
    public Result<CategoryVO> updateCategory(@PathVariable @Positive Long categoryId,
                                             @Valid @RequestBody CategoryUpdateRequest request) {
        return Result.ok(categoryAggregateService.updateCategory(currentUserId(), categoryId, request));
    }

    @PostMapping("/command/delete/{categoryId}")
    public Result<Void> deleteCategory(@PathVariable @Positive Long categoryId) {
        categoryAggregateService.deleteCategory(currentUserId(), categoryId);
        return Result.ok();
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
