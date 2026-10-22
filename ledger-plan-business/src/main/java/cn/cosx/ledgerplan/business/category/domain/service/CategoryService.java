package cn.cosx.ledgerplan.business.category.domain.service;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.mapper.CategoryMapper;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

/**
 * 收支分类服务，仅提供 MyBatis-Plus 通用 CRUD。
 */
@Service
public class CategoryService extends ServiceImpl<CategoryMapper, Category> {
}
