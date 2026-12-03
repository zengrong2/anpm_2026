package com.wdkj.plugs.virt.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.bo.VirtHostCollectDataQuery;
import com.wdkj.plugs.model.po.VirtHostCollectDataPO;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.virt.dao.mysql.VirtHostCollectDataMapper;
import com.wdkj.plugs.virt.dao.mysql.VirtHostConfigMapper;
import com.wdkj.plugs.virt.service.IVirtHostCollectDataService;
import com.wdkj.plugs.virt.service.IVirtHostConfigService;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;


/**
 * 虚拟机采集数据 服务实现类
 *
 * @author wl
 * @since 2023-12-01
 */
@Service
public class VirtHostCollectDataServiceImpl implements IVirtHostCollectDataService {

    @Resource
    private VirtHostCollectDataMapper virtHostCollectDataMapper;

    @Resource
    private VirtHostConfigMapper virtHostConfigMapper;

    @Resource
    private IVirtHostConfigService virtHostConfigService;

    @Resource
    private IOrgQueryService orgQueryService;

    @Override
    public PageList<VirtHostCollectDataPO> list(User user, VirtHostCollectDataQuery query) {

        // 查询出符合条件的配置信息，根据配置信息查询对应的采集数据
        List<VirtHostConfigPO> list = virtHostConfigMapper.selectHostConfigs(query);
        if (CollectionUtils.isEmpty(list)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        List<Integer> ids = new ArrayList<>(list.size());
        for (VirtHostConfigPO virtHostConfigPo : list) {
            ids.add(virtHostConfigPo.getId());
        }
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<VirtHostCollectDataPO> page = virtHostCollectDataMapper.list(query, ids, pageBounds);
        if (CollectionUtils.isEmpty(page)) {
            return new PageList(Collections.EMPTY_LIST, new Paginator(query.getPageNo(), query.getPageSize(), 0));
        }
        page.forEach(virtHostCollectDataPo -> {
            Integer orgId = virtHostCollectDataPo.getOrgId();
            Integer taskId = virtHostCollectDataPo.getTaskId();
            Org org = orgQueryService.findOrgById(orgId);
            VirtHostConfigVo virtHostConfigVo = virtHostConfigService.getInfoById(taskId);
            Integer getherId = virtHostConfigVo.getGetherId();
            VSysGetherVo getherVo = virtHostCollectDataMapper.getGetherById(getherId);
            virtHostCollectDataPo.setHostName(virtHostConfigVo.getName()); // 宿主机名称
            virtHostCollectDataPo.setHostIp(virtHostConfigVo.getIp()); // 宿主机Ip
            virtHostCollectDataPo.setOrgName(org.getOrgName()); // 机构
            virtHostCollectDataPo.setGetherName(getherVo.getName()); // 采集器
            /* 处理采集到的网卡信息，
            网卡信息字段保存了三个值用逗号隔开，
            分别是网卡名称、网卡mac、网卡ip。
            且采集数据可能不完整，需判断
            */
            String physicNetworks = virtHostCollectDataPo.getPhysicNetworks();
            String[] physicNetworkParts = physicNetworks.split(",");
            int length = physicNetworkParts.length;

            if (length >= 1) {
                virtHostCollectDataPo.setPhysicNetworkName(physicNetworkParts[0]);
            }
            if (length >= 2) {
                virtHostCollectDataPo.setPhysicNetworkMac(physicNetworkParts[1]);
            }
            if (length >= 3) {
                virtHostCollectDataPo.setPhysicNetworkIp(physicNetworkParts[2]);
            }
        });

        return page;
    }
}
