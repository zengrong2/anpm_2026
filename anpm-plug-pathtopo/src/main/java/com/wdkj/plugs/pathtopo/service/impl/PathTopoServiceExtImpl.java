package com.wdkj.plugs.pathtopo.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.enu.CompressionTypeEnum;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.device.BatchNodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.SpecialDataNameQuery;
import com.wdkj.plugs.model.bo.device.VirtualHostNodeQuery;
import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.VFaultIpVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.pathtopo.dao.mysql.IPathTopoDao;
import com.wdkj.plugs.pathtopo.dao.mysql.PathTopoAlarmMapper;
import com.wdkj.plugs.pathtopo.handle.PathTopoServiceHandle;
import com.wdkj.plugs.pathtopo.service.IPathTopoServiceExt;
import com.wdkj.plugs.pathtopo.web.PathTopoController;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @ClassName PathTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
public class PathTopoServiceExtImpl implements IPathTopoServiceExt {

    private static Logger log = LoggerFactory.getLogger(PathTopoController.class);

    @Autowired
    private PathTopoRestTemplateAware pathTopoRestTemplateAware;

    @Autowired
    private PathTopoAlarmMapper pathTopoAlarmMapper;

    @Resource
    private PathTopoServiceHandle pathTopoServiceHandle;

    @Autowired
    private PathTopoSpecialDataRestTemplateAware pathTopoSpecialDataRestTemplateAware;
    @Autowired
    private RedisUtil redisUtil;
    @Autowired
    private IPathTopoDao pathTopoDao;

    @Override
    public List<TopoNameIp> getDeviceName(String getherCode, List<String> ipAll, List<Integer> orgIds) {
        // 查询设备名称
        BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
        deviceNameQuery.setGentherCode(getherCode);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIpAll(ipAll);
        List<NodeIpDeviceName> nodeIpDeviceNames = pathTopoRestTemplateAware.postBatch(deviceNameQuery);
        if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
            return nodeIpDeviceNames.stream().map(nodeIpDeviceName -> {
                TopoNameIp topoNameIp = new TopoNameIp();
                topoNameIp.setIp(nodeIpDeviceName.getIp());
                topoNameIp.setName(nodeIpDeviceName.getDeviceName());
                return topoNameIp;
            }).collect(Collectors.toList());
        }
        return Collections.EMPTY_LIST;
    }

    @Override
    public List<VFaultIpVo> queryAlarmList(List<Integer> orgIds, List<Integer> linkIds, PathTopoServiceExtImpl.AlarmDescObject alarmDescObject) {
        // 2023-05-08 08:52:00发生中断，疑似故障链路（119.164.208.86-221.214.114.248,1），故障历时：1小时20分11秒
        // 未恢复的告警，不查询 历史表
        List<VFaultIpVo> resFaultAlarmList = pathTopoAlarmMapper.queryAlarmDeriveList(orgIds, linkIds, null);
        if (CollectionUtils.isEmpty(resFaultAlarmList)) {
            return Collections.EMPTY_LIST;
        }
        List<VFaultIpVo> vFaultIpVos = new LinkedList<>();
        Map<Integer, VFaultIpVo> allFaultAlarmMap = new HashMap<>(resFaultAlarmList.size());
        resFaultAlarmList.forEach(vFaultIpVo -> {
            allFaultAlarmMap.put(vFaultIpVo.getId(), vFaultIpVo);
        });

        String interruptStr = alarmDescObject.getInterruptStr();
        String delayDegradationStr = alarmDescObject.getDelayDegradationStr();
        String packetInterruptStr = alarmDescObject.getPacketInterruptStr();
        String deterioration = alarmDescObject.getDeterioration();
        String message = alarmDescObject.getMessage();
        String dayStr = alarmDescObject.getDayStr();
        String hourStr = alarmDescObject.getHourStr();
        String minuteStr = alarmDescObject.getMinuteStr();
        String secondStr = alarmDescObject.getSecondStr();

        List<Integer> alarmIdAll = Lists.newArrayList(allFaultAlarmMap.keySet());
        // 未恢复的告警，不查询 历史表
        List<VFaultIpVo> vos = null;
        if (alarmIdAll.size() <= BaseConstant.FIGURE_1000) {
            vos = pathTopoAlarmMapper.queryAlarmList(orgIds, alarmIdAll);
        } else {
            vos = pathTopoAlarmMapper.queryAlarmList(orgIds, Collections.EMPTY_LIST);
        }
        if (!CollectionUtils.isEmpty(vos)) {
            String startTime = "", alarmTypeStr = "", dealDuration = "";
            for (VFaultIpVo vFaultIpVo : vos) {
                if (Objects.nonNull(vFaultIpVo.getAlarmStartTime())) {
                    startTime = DateUtil.secondToDate(vFaultIpVo.getAlarmStartTime());
                }
                // 链路数
                vFaultIpVo.setFaultLink(vFaultIpVo.getLinkCount());

                if (Objects.nonNull(vFaultIpVo.getState())) {
                    // 1：中断 2：劣化 3：丢包劣化 ，4 时延丢包劣化
                    if (vFaultIpVo.getState() == 1) {
                        alarmTypeStr = interruptStr;
                    } else if (vFaultIpVo.getState() == 2) {
                        alarmTypeStr = delayDegradationStr;
                    } else if (vFaultIpVo.getState() == 3) {
                        alarmTypeStr = packetInterruptStr;
                    } else if (vFaultIpVo.getState() == 4) {
                        alarmTypeStr = deterioration;
                    }
                }
                VFaultIpVo vFault = allFaultAlarmMap.get(vFaultIpVo.getId());
                if (Objects.nonNull(vFault)) {
                    vFaultIpVo.setLinkIds(vFault.getLinkIds());
                    vFaultIpVo.setErrorIp(vFault.getErrorIp());
                    vFaultIpVo.setAlarmDeriveIds(vFault.getAlarmDeriveIds());
                }
                if (Objects.nonNull(vFaultIpVo.getFaultTime())) {
                    dealDuration = DateUtil.secondToTime(vFaultIpVo.getFaultTime(), dayStr, hourStr, minuteStr, secondStr);
                }
                vFaultIpVo.setFaultDesc(String.format(message, startTime, alarmTypeStr, vFaultIpVo.getErrorIp(), dealDuration));
            }

            vFaultIpVos.addAll(vos);
        }
        return vFaultIpVos;
    }

    @Override
    public NodeIpDeviceName queryVirtualHostNode(Integer linkId, String ip, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery hostNodeQuery = new VirtualHostNodeQuery();
        hostNodeQuery.setLinkId(linkId);
        hostNodeQuery.setOrgIds(orgIds);
        hostNodeQuery.setIps(Lists.newArrayList(ip));
        return pathTopoRestTemplateAware.queryVirtualHostNode(hostNodeQuery);
    }

    @Override
    public Map<String, NodeIpDeviceName> queryVirtualHostNodes(List<Integer> linkIds, List<String> ips, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery hostNodeQuery = new VirtualHostNodeQuery();
        hostNodeQuery.setLinkIds(linkIds);
        hostNodeQuery.setOrgIds(orgIds);
        hostNodeQuery.setIps(ips);
        return pathTopoRestTemplateAware.batchQueryVirtualHostNode(hostNodeQuery);
    }

    @Override
    public List<Integer> queryAlarmRouteList(List<Integer> orgIds) {
        List<Integer> resFaultAlarmLinkIdList = pathTopoAlarmMapper.queryFilterAlarmDeriveList(orgIds);
        return resFaultAlarmLinkIdList;
    }

    @Override
    public String queryAlarmList(List<Integer> taskIds) {
        return pathTopoServiceHandle.queryAlarmIdByStr(taskIds);
    }

    @Override
    public String queryAlarmListByGroupIds(List<Integer> groupIds) {
        return pathTopoServiceHandle.queryAlarmIdByStrGroupIds(groupIds);
    }

    @Override
    public List<Integer> queryTaskIdByGroupIds(String groupIds) {
        return pathTopoAlarmMapper.queryTaskIdByGroupIds(groupIds);
    }

    @Override
    public List<Integer> queryTaskIdByTaskIds(String filterTaskId) {
        return pathTopoAlarmMapper.queryTaskIdByTaskIds(filterTaskId);
    }

    @Override
    public List<Integer> queryDedicatedLine(List<Integer> orgIds) {
        return pathTopoAlarmMapper.queryDedicatedLine(orgIds);
    }

    @Override
    public Integer queryDedicatedLineCount(List<Integer> orgIds) {
        return pathTopoAlarmMapper.queryDedicatedLineCount(orgIds);
    }

    @Override
    public List<Integer> queryTaskIdByPeerToPeerIds(String filterTaskId) {
        return pathTopoAlarmMapper.queryTaskIdByPeerToPeerIds(filterTaskId);
    }

    @Override
    public List<SpecialDataOperatorCache> querySpecialDataOperators(List<Integer> orgIds) {
        SpecialDataNameQuery specialDataNameQuery = new SpecialDataNameQuery();
        specialDataNameQuery.setOrgIds(orgIds);
        List<SpecialDataOperatorCache> specialDataList = pathTopoSpecialDataRestTemplateAware.findSpecialDataOperator(specialDataNameQuery);
        return specialDataList;
    }

    @Override
    public Map<String, Integer> queryDeviceTypeMap(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        long startA = System.currentTimeMillis();
        if(!CollectionUtils.isEmpty(orgIds)){
            for (Integer orgId:orgIds) {
                String cacheKey = CacheKeyGenerator.generateFaultListKey("deviceTypeMapQuery", orgId, null);//缓存key值
                Object redisData = redisUtil.getCompressed(cacheKey);
                Map<String, Integer> dataMapReal =  ObjectConvertToVarietyUtil.toStringIntegerMap(redisData);//映射缓存数据
                if(!CollectionUtils.isEmpty(dataMapReal)){
                    deviceTypeMap.putAll(dataMapReal);
                }
            }
        }else{
            List<Integer> dbOrgIds = pathTopoDao.findAllOrgIds();
            if(!CollectionUtils.isEmpty(dbOrgIds)){
                for (Integer orgId:dbOrgIds) {
                    String cacheKey = CacheKeyGenerator.generateFaultListKey("deviceTypeMapQuery", orgId, null);//缓存key值
                    Object redisData = redisUtil.getCompressed(cacheKey);
                    Map<String, Integer> dataMapReal =  ObjectConvertToVarietyUtil.toStringIntegerMap(redisData);//映射缓存数据
                    if(!CollectionUtils.isEmpty(dataMapReal)){
                        deviceTypeMap.putAll(dataMapReal);
                    }
                }
            }
        }
        log.info("查询设备类型A数据耗时=" + (System.currentTimeMillis() - startA));
        if(CollectionUtils.isEmpty(deviceTypeMap)){
            List<Device> allDevice = pathTopoDao.finAllDeviceByOrgIds(orgIds);
            if (!CollectionUtils.isEmpty(allDevice)) {
                for (Device device : allDevice) {
                    deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                }
                List<Device> snmpDevPortVos = pathTopoDao.finAllDeviceByDevIds(orgIds);
                if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                    for (Device device : snmpDevPortVos) {
                        if (null == deviceTypeMap.get(device.getDeviceIp())) {
                            deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                        }
                    }
                }
            }
        }
        return deviceTypeMap;
    }

    @Override
    public Map<Integer, List<RouteParaQuery>> queryRouteParaLatestDelayLose() {
        String cacheKey = CacheKeyGenerator.generateFaultListKey("routeParaLatestDelayLose", null, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        Map<Integer,List<RouteParaQuery>> dataMapReal =  ObjectConvertToVarietyUtil.convertToMapValList(redisData,RouteParaQuery.class); // 30分钟
        if(!CollectionUtils.isEmpty(dataMapReal)){
            return dataMapReal;
        }
        return Collections.EMPTY_MAP;
    }

    @Override
    public List<RouteFlowPara> getSnmpFlowsByTables(List<Integer> orgIds) {
        List<RouteFlowPara> pathTopoFlows = new ArrayList<>();
        String cacheKey = CacheKeyGenerator.generateFaultListKey("routeLatestSnmpFlowSpeed", null, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        Map<Integer,List<RouteFlowPara>> linkDataAllMap =  ObjectConvertToVarietyUtil.convertToMapValList(redisData,RouteFlowPara.class); // 30分钟
        if(!CollectionUtils.isEmpty(linkDataAllMap)){
            if(!CollectionUtils.isEmpty(orgIds)){
                for (Integer orgId:orgIds) {
                    List<RouteFlowPara> routeFlowParaData = linkDataAllMap.get(orgId);
                    if(!CollectionUtils.isEmpty(routeFlowParaData)){
                        pathTopoFlows.addAll(routeFlowParaData);
                    }
                }
            }
            return pathTopoFlows;
        }
        return Collections.EMPTY_LIST;
    }

    public static class AlarmDescObject {
        private String interruptStr;
        private String delayDegradationStr;
        private String packetInterruptStr;
        private String deterioration;
        private String message;

        private String dayStr;
        private String hourStr;
        private String minuteStr;
        private String secondStr;

        public String getDayStr() {
            return dayStr;
        }

        public void setDayStr(String dayStr) {
            this.dayStr = dayStr;
        }

        public String getHourStr() {
            return hourStr;
        }

        public void setHourStr(String hourStr) {
            this.hourStr = hourStr;
        }

        public String getMinuteStr() {
            return minuteStr;
        }

        public void setMinuteStr(String minuteStr) {
            this.minuteStr = minuteStr;
        }

        public String getSecondStr() {
            return secondStr;
        }

        public void setSecondStr(String secondStr) {
            this.secondStr = secondStr;
        }

        public String getInterruptStr() {
            return interruptStr;
        }

        public void setInterruptStr(String interruptStr) {
            this.interruptStr = interruptStr;
        }

        public String getDelayDegradationStr() {
            return delayDegradationStr;
        }

        public void setDelayDegradationStr(String delayDegradationStr) {
            this.delayDegradationStr = delayDegradationStr;
        }

        public String getPacketInterruptStr() {
            return packetInterruptStr;
        }

        public void setPacketInterruptStr(String packetInterruptStr) {
            this.packetInterruptStr = packetInterruptStr;
        }

        public String getDeterioration() {
            return deterioration;
        }

        public void setDeterioration(String deterioration) {
            this.deterioration = deterioration;
        }

        public String getMessage() {
            return message;
        }

        public void setMessage(String message) {
            this.message = message;
        }
    }
}
