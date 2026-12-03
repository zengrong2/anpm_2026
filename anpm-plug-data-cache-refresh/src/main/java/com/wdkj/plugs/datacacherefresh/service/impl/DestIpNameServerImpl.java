package com.wdkj.plugs.datacacherefresh.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.datacacherefresh.dao.mysql.IDestIpNameDao;
import com.wdkj.plugs.datacacherefresh.service.IDestIpNameServer;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.SysDialConfigDestIpNamePo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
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
public class DestIpNameServerImpl implements IDestIpNameServer {

    private static Logger log = LoggerFactory.getLogger(DestIpNameServerImpl.class);

    @Autowired
    private IDestIpNameDao destIpNameDao;

    @Autowired
    private TrendRestTemplateTaskTempApi trendRestTemplateTaskApi;

    //数据缓存过期时间过期时间 半个小时=30 * 60
    @Value("${dataCacheRefreshExpirationTime: 1800}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;

    @Override
    public void updateTaskDestIpName() {
        try {
            Integer count = destIpNameDao.countTaskTotal();
            if (count <= 0) {
                this.batchAddCache(Collections.EMPTY_LIST);
                return;
            }
            DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
            List<NodeIpDeviceName> taskDestIpNamePoList = trendRestTemplateTaskApi.queryTaskDestIpName(query);
            if (CollectionUtils.isEmpty(taskDestIpNamePoList)) {
                this.batchAddCache(Collections.EMPTY_LIST);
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
                this.batchAddCache(Collections.EMPTY_LIST);
                return;
            }
            this.batchAddCache(dataList);
        } catch (org.springframework.data.redis.RedisConnectionFailureException ex) {
            log.error("无法连接 Redis，抛出以便 AsyncUncaughtExceptionHandler 处理", ex);
            throw new RuntimeException(ex);
        } catch (Exception e) {
            log.error("执行报错 , error=>", e);
        }
    }

    public void batchAddCache(List<SysDialConfigDestIpNamePo> dataList) {
        if(CollectionUtils.isEmpty(dataList)){
            dataList = Lists.newArrayList();
        }
        /*Object o = CacheUtil.get(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME);*/
        String cacheKey = CacheKeyGenerator.generateFaultListKey(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME, null, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if (Objects.isNull(redisData)) {
            /*CacheUtil.put(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME, dataList);*/
            redisUtil.saveRedisData(cacheKey, dataList, dataCacheRefreshExpirationTime); // 30分钟
            return;
        }
        // 存在的数据  333
        /*List<SysDialConfigDestIpNamePo> existsConfigDestIpNameList = (List<SysDialConfigDestIpNamePo>) o;*/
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
        /*CacheUtil.put(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME, existsConfigDestIpNameList);*/
        redisUtil.saveRedisData(cacheKey, existsConfigDestIpNameList, dataCacheRefreshExpirationTime); // 30分钟
    }
}
