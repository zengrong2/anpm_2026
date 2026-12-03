package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.SysDialConfigDestIpNamePo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.probetask.dao.SysDialConfigDestIpNameDao;
import com.wdkj.plugs.probetask.service.ISysDialConfigDestIpNameServer;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/12
 * 描述：
 */
@Service
public class SysDialConfigDestIpNameServerImpl implements ISysDialConfigDestIpNameServer {

    private static Logger log = LoggerFactory.getLogger(SysDialConfigDestIpNameServerImpl.class);

    @Resource
    private SysDialConfigDestIpNameDao sysDialConfigDestIpNameDao;

    @Resource
    private TrendRestTemplateTaskApi trendRestTemplateTaskApi;

    @Resource
    private ISysDialConfigDestIpNameServer sysDialConfigDestIpNameServer;

    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;

    @Autowired
    private RedisUtil redisUtil;

//    @Resource
//    private JdbcTemplate jdbcTemplate;

//    private final String insertSql = "INSERT INTO sys_dial_config_destipname (task_id,org_id,ip,dest_ip_name)VALUES(?,?,?,?)";
//    private final String deleteSql = "delete from sys_dial_config_destipname";

    @Override
    public void updateTaskDestIpName() {
        try {
            Integer count = sysDialConfigDestIpNameDao.countTaskTotal();
            if (count <= 0) {
                sysDialConfigDestIpNameServer.batchAddCache(Collections.EMPTY_LIST);
//                sysDialConfigDestIpNameDao.deleteAll();
                return;
            }
            DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
            List<NodeIpDeviceName> taskDestIpNamePoList = trendRestTemplateTaskApi.queryTaskDestIpName(query);
            if (CollectionUtils.isEmpty(taskDestIpNamePoList)) {
                sysDialConfigDestIpNameServer.batchAddCache(Collections.EMPTY_LIST);
                return;
            }
            List<SysDialConfigDestIpNamePo> dataList = taskDestIpNamePoList.stream().map(destIpNamePo -> {
                SysDialConfigDestIpNamePo namePo = new SysDialConfigDestIpNamePo();
                namePo.setTaskId(destIpNamePo.getTaskId());
                namePo.setDestIpName(destIpNamePo.getDeviceName());
                namePo.setIp(destIpNamePo.getIp());
                namePo.setOrgId(destIpNamePo.getOrgId());
                return namePo;
            }).collect(Collectors.toList());


            if (CollectionUtils.isEmpty(dataList)) {
                sysDialConfigDestIpNameServer.batchAddCache(Collections.EMPTY_LIST);
                return;
            }
            sysDialConfigDestIpNameServer.batchAddCache(dataList);
//            jdbcTemplate.execute(deleteSql);
//            // 先删除在全部添加
//            jdbcTemplate.batchUpdate(insertSql, new BatchPreparedStatementSetter() {
//                @Override
//                public void setValues(PreparedStatement preparedStatement, int i) throws SQLException {
//                    SysDialConfigDestIpNamePo namePo = dataList.get(i);
//                    preparedStatement.setInt(1, namePo.getTaskId());
//                    preparedStatement.setInt(2, namePo.getOrgId());
//                    preparedStatement.setString(3, namePo.getIp());
//                    preparedStatement.setString(4, namePo.getDestIpName());
//                }
//
//                @Override
//                public int getBatchSize() {
//                    return dataList.size();
//                }
//            });
        } catch (Exception e) {
            log.error("执行报错 , error=>", e);
        }
    }

    @Override
    public void batchAddCache(List<SysDialConfigDestIpNamePo> dataList) {
        if(CollectionUtils.isEmpty(dataList)){
            dataList = Lists.newArrayList();
        }
        /*Object o = CacheUtil.get(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME);*/
        String cacheKey = CacheKeyGenerator.generateFaultListKey(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME, null, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if (Objects.isNull(redisData)) {
            redisUtil.saveRedisData(cacheKey, dataList,dataCacheRefreshExpirationTime);
            return;
        }
        // 存在的数据  333
        List<SysDialConfigDestIpNamePo> existsConfigDestIpNameList = ObjectConvertToVarietyUtil.toList(redisData,SysDialConfigDestIpNamePo.class);
        if(CollectionUtils.isEmpty(existsConfigDestIpNameList)){
            existsConfigDestIpNameList = Lists.newLinkedList();
        }
        for (SysDialConfigDestIpNamePo namePo : dataList) {
            // 存在的数据
            SysDialConfigDestIpNamePo ipNamePo = existsConfigDestIpNameList.stream().filter(sysDialConfigDestIpNamePo -> {
                return Objects.equals(namePo.getTaskId(), sysDialConfigDestIpNamePo.getTaskId());
            }).findFirst().orElse(null);
            if (ipNamePo == null) {
                // 新增的值
                existsConfigDestIpNameList.add(namePo);
            } else {
                // 替换值
                ipNamePo.setDestIpName(namePo.getDestIpName());
                ipNamePo.setIp(namePo.getIp());
            }
        }
        redisUtil.saveRedisData(cacheKey, existsConfigDestIpNameList,dataCacheRefreshExpirationTime);
    }

    @Override
    public void addCache(SysDialConfigDestIpNamePo data) {
        if (Objects.isNull(data)) {
            return;
        }
        sysDialConfigDestIpNameServer.batchAddCache(Lists.newArrayList(data));
    }
}
