package com.wdkj.plugs.netdiscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.NetRuleDiscoverQuery;
import com.wdkj.plugs.model.po.NetRuleDiscover;
import com.wdkj.plugs.model.to.NetRuleDiscoverResult;

/**
 * @author xiewenjie
 * @date 2022/4/25  14:15
 */
public interface INetRuleDiscoverService {
    /**
     * 添加发现规则
     *
     */
    Result<?> add(NetRuleDiscover netRuleDiscover);

    /**
     * 查询发现规则列表
     *
     * @return 操作记录数
     */
    PageList<NetRuleDiscoverResult> getPageList(NetRuleDiscoverQuery discover, Integer pageNo, Integer pageSize,Integer creatorId);
    /**
     * 修改发现规则
     *
     */
    Result<?> update(NetRuleDiscover netRuleDiscover);
    /**
     * 禁用/启用
     *
     */
    Result<?> updateStatus(String ids,Integer status,Integer creatorId);
    /**
     * 根据id查询数据
     *
     */
    NetRuleDiscover queryDataById(Integer id);
    /**
     * 删除数据
     *
     */
    Result<?> delete(String ids,User user);

    Result<?> validationFlag(NetRuleDiscover netRuleDiscover, boolean b, User user);
}
