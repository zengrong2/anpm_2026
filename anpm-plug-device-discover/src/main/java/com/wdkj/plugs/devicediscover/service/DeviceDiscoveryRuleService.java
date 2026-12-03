package com.wdkj.plugs.devicediscover.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.DeviceDiscoveryRule;
import com.wdkj.plugs.model.to.DeviceDiscoveryRuleResult;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleQuery;
import com.wdkj.plugs.model.vo.DeviceDiscoveryRuleVO;

import java.util.List;

/**
 * @description:  设备发现规则接口类
 * @author: guoyang
 * @date: 2023/3/7
 **/
public interface DeviceDiscoveryRuleService {
    PageList<DeviceDiscoveryRuleResult> getPageList(DeviceDiscoveryRuleQuery deviceDiscoveryRuleQuery);

    Result<?> add(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO) throws ServiceException;

    Result<?> update(DeviceDiscoveryRuleVO deviceDiscoveryRuleVO) throws ServiceException;

    DeviceDiscoveryRuleVO getById(Integer id);

    Result<?> updateStatus(List<Integer> ids, Integer status) throws ServiceException;

    Result<?> delete(List<Integer> ids) throws ServiceException;

    Result<?> getDict(String type);
}
