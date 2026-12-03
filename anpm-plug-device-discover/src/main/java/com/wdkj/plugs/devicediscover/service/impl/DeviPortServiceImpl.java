package com.wdkj.plugs.devicediscover.service.impl;

import com.wdkj.plugs.devicediscover.dao.DevPortDao;
import com.wdkj.plugs.devicediscover.service.IDevPortService;
import com.wdkj.plugs.model.po.device.DevPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import java.util.ArrayList;
import java.util.List;

/**
 * @author penglei
 * @date 2023/03/23
 */
@Service
public class DeviPortServiceImpl implements IDevPortService {
    private static Logger logger = LoggerFactory.getLogger(DeviPortServiceImpl.class);

    @Autowired
    private DevPortDao devPortDao;

    /**
     * 查询设备接口信息列表
     *
     * @return
     */
    @Override
    public List<DevPort> queryList(DevPort devPort) {
        return devPortDao.queryList(devPort);
    }

    /**
     * 新增
     *
     * @param list
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchInsert(List<DevPort> list, Integer devId) {
        if (list != null && list.size() > 0) {
            devPortDao.batchInsert(list, devId);
        }
    }

    /**
     * 删除
     *
     * @param id
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(Integer id, Integer devId) {
        if (id != null || devId != null) {
            devPortDao.delete(id, devId);
        }

    }

    /**
     * 批量删除除了集合中的设备端口数据
     *
     * @param ids
     * @param devId
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDelete(List<Integer> ids, Integer devId) {
        if (devId != null) {

            devPortDao.batchDelete(ids, devId);
            //删除设备端口时关联的流量拥塞告警也删除
            devPortDao.batchDeleteAlarm(ids);
            devPortDao.batchDeleteAlarmDerive(ids);
            devPortDao.batchDeleteAlarmHistory(ids);
            devPortDao.batchDeleteAlarmDeriveHistory(ids);
//            devPortDao.batchDeleteRel(ids);
            // 删除 设备上的接口信息匹配上的 专线流量数据。
            try {
                if (!CollectionUtils.isEmpty(ids)) {
                    devPortDao.batchDeleteSpecialMatchFlowByDevId(ids, devId);
                }
            } catch (Exception e) {
                logger.error("删除设备信息---同步删除 special_match_flow 表数据 error = >", e);
            }
        }

    }

    /**
     * 修改
     *
     * @param devPort
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void update(DevPort devPort) {
        if (devPort != null) {
            devPortDao.update(devPort);
        }

    }


    /**
     * 批量删除设备接口数据
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public void batchDeleteDevPort(String ids) {
        String[] arr = ids.split(",");
        List<Integer> listIds = new ArrayList<>();
        for (String id : arr) {
            Integer idNum = Integer.parseInt(id);
            listIds.add(idNum);
        }
        // 删除设备接口数据
        if (listIds.size() > 0) {
            //批量删除接口数据
            devPortDao.batchDeleteDevPort(listIds);
        }
    }

    @Override
    public Integer queryIsExist(DevPort entity) {
        return devPortDao.queryIsExist(entity);
    }

    @Override
    public List<Integer> queryByNotIds(Integer devId, List<Integer> ids) {
        return devPortDao.queryByNotIds(devId, ids);
    }

    @Override
    public List<DevPort> queryPortList(List<Integer> devIds) {
        return devPortDao.queryPortList(devIds);
    }
}
