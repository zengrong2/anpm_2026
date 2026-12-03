package com.wdkj.plugs.rpmanger.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowQuery;
import com.wdkj.plugs.model.vo.snmp.SnmpRepeatMatchFlowVo;
import com.wdkj.plugs.rpmanger.dao.mysql.SnmpRepeatMatchFlowMapper;
import com.wdkj.plugs.rpmanger.service.ISnmpRepeatMatchFlowService;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import javax.annotation.Resource;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;


/**
 * 中继任务手动配置关联流量表 服务实现类
 *
 * @author zhengxingquan
 * @since 2025-09-16
 */
@Service
public class SnmpRepeatMatchFlowServiceImpl implements ISnmpRepeatMatchFlowService {


    private static Logger log = LoggerFactory.getLogger(SnmpRepeatMatchFlowServiceImpl.class);

    @Resource
    private SnmpRepeatMatchFlowMapper snmpRepeatMatchFlowMapper;

    @Override
    public PageList<SnmpRepeatMatchFlowVo> list(SnmpRepeatMatchFlowQuery query) {
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<SnmpRepeatMatchFlowPO> page = snmpRepeatMatchFlowMapper.selectBySelective(query, pageBounds);
        List<SnmpRepeatMatchFlowVo> collect = Collections.EMPTY_LIST;
        if (!CollectionUtils.isEmpty(page)) {
            collect = page.stream().map(data -> SnmpRepeatMatchFlowVo.to(data)).collect(Collectors.toList());
        }
        return new PageList(collect, page.getPaginator());
    }

    @Override
    public SnmpRepeatMatchFlowVo getInfoById(Integer id) {
        SnmpRepeatMatchFlowPO po = snmpRepeatMatchFlowMapper.selectByPrimaryKey(id);
        if (Objects.isNull(po)) {
            log.info("SnmpRepeatMatchFlowServiceImpl -> getInfoById 数据不存在");
            throw new RuntimeException(MessageEnum.IS_NOT_EXIST.lable());
        }
        SnmpRepeatMatchFlowVo vo = new SnmpRepeatMatchFlowVo();
        BeanUtils.copyProperties(po, vo);
        return vo;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void add(SnmpRepeatMatchFlowPO flowPO) {
        flowPO.setCreateTime(LocalDateTime.now());
        snmpRepeatMatchFlowMapper.insert(flowPO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(SnmpRepeatMatchFlowPO flowPO) {
        snmpRepeatMatchFlowMapper.updateByPrimaryKeyBySelective(flowPO);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            log.info("SnmpRepeatMatchFlowServiceImpl -> delete 数据的id为空");
            return;
        }
        snmpRepeatMatchFlowMapper.deleteByPrimaryKey(ids);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteMatchFlow(List<Integer> snmpRepeatIds) {
        if (CollectionUtils.isEmpty(snmpRepeatIds)) {
            return;
        }
        snmpRepeatMatchFlowMapper.deleteMatchFlow(snmpRepeatIds);
    }

    @Override
    public Device queryDeviceInfo(Integer flowDevId) {
        return snmpRepeatMatchFlowMapper.queryDeviceInfo(flowDevId);
    }

    @Override
    public DevPort queryDevicePorts(Integer flowPortId) {
        return snmpRepeatMatchFlowMapper.queryDevicePorts(flowPortId);
    }

    @Override
    public SnmpRepeatMatchFlowPO queryMatchFlow(Long snmpRepeatId) {
        return snmpRepeatMatchFlowMapper.queryMatchFlow(snmpRepeatId);
    }
}
