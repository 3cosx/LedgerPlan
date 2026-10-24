package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.CategoryRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.CategoryRpcDTO;
import cn.cosx.ledgerplan.client.dto.CategoryRpcUpdateRequest;

import java.util.List;

/**
 * 分类 RPC 接口：所有方法都显式传入 userId，服务端不依赖 HTTP 上下文。
 */
public interface CategoryRpcService {

    /**
     * 树形查询：一级分类 + 其子分类。
     */
    List<CategoryRpcDTO> tree(Long userId, Long ledgerId, Integer type);

    List<CategoryRpcDTO> list(Long userId, Long ledgerId, Integer type);

    CategoryRpcDTO detail(Long userId, Long categoryId);

    CategoryRpcDTO create(Long userId, CategoryRpcCreateRequest request);

    CategoryRpcDTO update(Long userId, Long categoryId, CategoryRpcUpdateRequest request);

    void delete(Long userId, Long categoryId);
}
