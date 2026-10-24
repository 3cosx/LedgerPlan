package cn.cosx.ledgerplan.business.category.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * 新建账本时写入一套系统分类，保证记账前不用先手工建分类。
 *
 * <p>只覆盖常用的一级/二级分类，用户可在此基础上继续添加自定义分类。</p>
 */
@Component
@RequiredArgsConstructor
public class DefaultCategoryInitializer {

    private static final int SYSTEM_CATEGORY = 1;

    private static final List<CategoryTemplate> TEMPLATES = List.of(
            new CategoryTemplate("工资", "wallet", 1, 10, List.of("基本工资", "奖金")),
            new CategoryTemplate("兼职", "briefcase", 1, 20, List.of("外快")),
            new CategoryTemplate("理财", "trend", 1, 30, List.of("利息", "分红")),
            new CategoryTemplate("其他收入", "more", 1, 40, List.of()),
            new CategoryTemplate("餐饮", "food", 2, 10, List.of("早餐", "午餐", "晚餐", "零食")),
            new CategoryTemplate("交通", "car", 2, 20, List.of("公交地铁", "打车", "加油")),
            new CategoryTemplate("购物", "cart", 2, 30, List.of("日用品", "服饰")),
            new CategoryTemplate("居住", "home", 2, 40, List.of("房租", "水电燃气")),
            new CategoryTemplate("娱乐", "game", 2, 50, List.of("电影", "游戏")),
            new CategoryTemplate("医疗", "medical", 2, 60, List.of()),
            new CategoryTemplate("其他支出", "more", 2, 70, List.of())
    );

    private final CategoryService categoryService;

    public void initialize(Long userId, Long ledgerId) {
        if (categoryService.existsByLedger(ledgerId)) {
            return;
        }

        List<Category> parents = new ArrayList<>(TEMPLATES.size());
        for (CategoryTemplate template : TEMPLATES) {
            Category parent = buildCategory(userId, ledgerId, null, template.name(), template.icon(),
                    template.type(), template.sort());
            parents.add(parent);
        }
        if (!categoryService.saveBatch(parents)) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "默认分类初始化失败");
        }

        List<Category> children = new ArrayList<>();
        for (int i = 0; i < TEMPLATES.size(); i++) {
            CategoryTemplate template = TEMPLATES.get(i);
            Category parent = parents.get(i);
            int sort = 10;
            for (String childName : template.children()) {
                children.add(buildCategory(userId, ledgerId, parent.getId(), childName, null,
                        template.type(), sort));
                sort += 10;
            }
        }
        if (!children.isEmpty() && !categoryService.saveBatch(children)) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "默认分类初始化失败");
        }
    }

    private Category buildCategory(Long userId, Long ledgerId, Long parentId, String name, String icon,
                                   Integer type, Integer sort) {
        Category category = new Category();
        category.setLedgerId(ledgerId);
        category.setParentId(parentId);
        category.setCategoryName(name);
        category.setIcon(icon);
        category.setType(type);
        category.setIsSystem(SYSTEM_CATEGORY);
        category.setSort(sort);
        category.setCreateBy(userId);
        category.setUpdateBy(userId);
        category.setVersion(0);
        category.setIsDeleted(0);
        return category;
    }

    private record CategoryTemplate(String name, String icon, int type, int sort, List<String> children) {
    }
}
