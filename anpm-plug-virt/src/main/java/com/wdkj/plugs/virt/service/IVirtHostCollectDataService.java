package com.wdkj.plugs.virt.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.VirtHostCollectDataQuery;
import com.wdkj.plugs.model.po.VirtHostCollectDataPO;
import com.wdkj.plugs.model.vo.virt.VirtHostCollectDataVo;

import java.util.Map;

/**
 * 虚拟机配置 服务类
 *
 * @author wl
 * @since 2023-12-01
 */
public interface IVirtHostCollectDataService {

    /**
     * 查询虚拟机配置列表
     *
     * @param user  当前登录用户
     * @param query 虚拟机采集数据请求对象
     * @return 虚拟机采集数据视图对象集合
     */
    PageList<VirtHostCollectDataPO> list(User user, VirtHostCollectDataQuery query);

}
