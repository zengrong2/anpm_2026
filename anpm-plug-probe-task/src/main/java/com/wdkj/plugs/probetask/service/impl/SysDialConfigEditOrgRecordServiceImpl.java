package com.wdkj.plugs.probetask.service.impl;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.SysDialConfigEditOrgRecordPO;
import com.wdkj.plugs.model.to.SysDialConfigOrgResult;
import com.wdkj.plugs.probetask.dao.SysDialConfigEditOrgRecordMapper;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.service.ISysDialConfigEditOrgRecordService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;


/**
 * 拨测任务修改机构记录表 服务实现类
 *
 * @author zhengxingquan
 * @since 2025-05-21
 */
@Service
public class SysDialConfigEditOrgRecordServiceImpl implements ISysDialConfigEditOrgRecordService {


    private static Logger log = LoggerFactory.getLogger(SysDialConfigEditOrgRecordServiceImpl.class);

    @Resource
    private SysDialConfigEditOrgRecordMapper sysDialConfigEditOrgRecordMapper;
    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;


    @Override
    public void add(SysDialConfigEditOrgRecordPO po) {
        try {
            sysDialConfigEditOrgRecordMapper.insert(po);
        }catch (Exception e){
            log.warn("保存机构编辑记录报错了 ，error=> " , e);
        }
    }

    @Override
    public void batchSave(List<SysDialConfigEditOrgRecordPO> data) {
        try {
            sysDialConfigEditOrgRecordMapper.batchInsert(data);
        }catch (Exception e){
            log.warn("保存机构编辑记录报错了 ，error=> " , e);
        }
    }

    @Override
    public void batchSave(List<SysDialConfig> updateList, User user) {
        try {
            List<SysDialConfigOrgResult> configOrgResults = sysDialConfigExtendMapper.queryAllDialConfigOrg();
            if (CollectionUtils.isEmpty(configOrgResults)) {
                return;
            }
            List<SysDialConfigEditOrgRecordPO> update = new ArrayList<>(255);
            Map<Integer, Integer> dataMap = configOrgResults.stream().collect(Collectors.toMap(SysDialConfigOrgResult::getId, SysDialConfigOrgResult::getOrgId));
            for (SysDialConfig config : updateList) {
                Integer oldOrgId = dataMap.getOrDefault(config.getId(), 0);
                if (!Objects.equals(config.getOrgId(), oldOrgId)) {
                    update.add(SysDialConfigEditOrgRecordPO.create(oldOrgId, config.getOrgId(), config.getId(), user.getId()));
                }
            }
            if (!CollectionUtils.isEmpty(update)) {
                sysDialConfigEditOrgRecordMapper.batchInsert(update);
            }
        }catch (Exception e){
            log.warn("保存机构编辑记录报错了 ，error=> " , e);
        }
    }

    @Override
    public void delete(List<Integer> ids) {
        if (CollectionUtils.isEmpty(ids)) {
            log.info("SysDialConfigEditOrgRecordServiceImpl -> delete 数据的id为空");
            return;
        }
        try {
            sysDialConfigEditOrgRecordMapper.deleteByPrimaryKey(ids);
        }catch (Exception e){
            log.warn("删除机构编辑记录报错了 ，error=> " , e);
        }
    }

    @Override
    public void deleteByTaskIds(List<Integer> taskIds) {
        if (CollectionUtils.isEmpty(taskIds)) {
            log.info("SysDialConfigEditOrgRecordServiceImpl -> delete 数据的id为空");
            return;
        }
        try {
            sysDialConfigEditOrgRecordMapper.deleteByPrimaryKey(taskIds);
        }catch (Exception e){
            log.warn("删除机构编辑记录报错了 ，error=> " , e);
        }
    }
}
