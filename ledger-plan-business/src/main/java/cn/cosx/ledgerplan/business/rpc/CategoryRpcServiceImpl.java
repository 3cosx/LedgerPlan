package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.category.service.CategoryAggregateService;
import cn.cosx.ledgerplan.business.rpc.convert.RpcConvertor;
import cn.cosx.ledgerplan.client.dto.CategoryRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.CategoryRpcDTO;
import cn.cosx.ledgerplan.client.dto.CategoryRpcUpdateRequest;
import cn.cosx.ledgerplan.client.service.CategoryRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

@DubboService
@RequiredArgsConstructor
public class CategoryRpcServiceImpl implements CategoryRpcService {

    private final CategoryAggregateService categoryAggregateService;

    private final RpcConvertor rpcConvertor;

    @Override
    public List<CategoryRpcDTO> tree(Long userId, Long ledgerId, Integer type) {
        return categoryAggregateService.listTree(userId, ledgerId, type).stream()
                .map(rpcConvertor::toRpc)
                .toList();
    }

    @Override
    public List<CategoryRpcDTO> list(Long userId, Long ledgerId, Integer type) {
        return categoryAggregateService.list(userId, ledgerId, type).stream()
                .map(rpcConvertor::toRpc)
                .toList();
    }

    @Override
    public CategoryRpcDTO detail(Long userId, Long categoryId) {
        return rpcConvertor.toRpc(categoryAggregateService.getCategory(userId, categoryId));
    }

    @Override
    public CategoryRpcDTO create(Long userId, CategoryRpcCreateRequest request) {
        return rpcConvertor.toRpc(categoryAggregateService.createCategory(userId, rpcConvertor.toRequest(request)));
    }

    @Override
    public CategoryRpcDTO update(Long userId, Long categoryId, CategoryRpcUpdateRequest request) {
        return rpcConvertor.toRpc(categoryAggregateService.updateCategory(userId, categoryId,
                rpcConvertor.toRequest(request)));
    }

    @Override
    public void delete(Long userId, Long categoryId) {
        categoryAggregateService.deleteCategory(userId, categoryId);
    }
}
