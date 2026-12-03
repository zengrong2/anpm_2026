package com.wdkj.plugs.trend.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.model.bo.VirtHostInfoQuery;
import com.wdkj.plugs.model.bo.device.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.trend.dao.mysql.TrendApiMapper;
import com.wdkj.plugs.trend.dao.mysql.VirtHostInfoApiMapper;
import com.wdkj.plugs.trend.service.TrendServiceApi;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/11
 * 描述：
 */
@Service
public class TrendServiceApiImpl implements TrendServiceApi {

    private static Logger log = LoggerFactory.getLogger(TrendServiceApiImpl.class);

    @Resource
    private TrendApiMapper trendApiMapper;

    @Resource
    private VirtHostInfoApiMapper virtHostInfoApiMapper;

    @Resource
    private TrendServiceApi trendServiceApi;

    @Autowired
    private RedisUtil redisUtil;

    /***
     * 查询名称数据。
     * `设备管理的设备名称（注意映射探针，设备IP匹配）
     * 1使用节点ip匹配任务的目标ip
     * 2使用节点ip匹配关联显示的接口ip  如果匹配到了即可得到设备ip和设备名称
     * 3先使用节点ip匹配设备管理里面的接口管理的
     * 4使用节点ip匹配设备管理的设备ip
     */
    @Override
    public NodeIpDeviceName getDeviceName(NodeIpDeviceNameQuery query) {
        NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
        nodeIpDeviceName.setIp(query.getIp());
        String gentherCode = query.getGentherCode();
        Integer gentherId = query.getGentherId();
        if (StringUtils.isBlank(gentherCode)) {
            Integer linkId = query.getLinkId();
            if (Objects.isNull(query.getLinkId())) {
                return nodeIpDeviceName;
            }
            SysGether gether = trendApiMapper.queryGetherByRouteId(linkId, query.getOrgIds());
            if (Objects.nonNull(gether)) {
                gentherCode = gether.getCode();
                gentherId = gether.getId();
            }

        } else {
            if (Objects.isNull(gentherId)) {
                SysGether gether = trendApiMapper.queryGetherByNo(gentherCode);
                if (Objects.nonNull(gether)) {
                    gentherId = gether.getId();
                }
            }
        }
        if (null == gentherId) {
            return nodeIpDeviceName;
        }

//        //关联显示的设备名称
//        nodeIpDeviceName = getRelDevName(query, gentherCode);
//        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
//            return nodeIpDeviceName;
//        }
//        //任务目标名称
//        nodeIpDeviceName = getTargetDeviceName(query, gentherCode);
//        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
//            return nodeIpDeviceName;
//        }
//        //设备管理的设备名称
//        nodeIpDeviceName = getDevName(query, gentherId);
//        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
//            return nodeIpDeviceName;
//        }
        NodeIpDeviceNameQuery deviceNameQuery = new NodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(query.getLinkId());
        deviceNameQuery.setOrgIds(query.getOrgIds());
        deviceNameQuery.setGentherCode(gentherCode);
        deviceNameQuery.setGentherId(gentherId);
        // 异步执行
        //查询接口设备ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> interfaceManagerNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbInterfaceManagerNodeIpDeviceNames = trendApiMapper.queryInterfaceManagerByGentherCode(deviceNameQuery.getOrgIds(), deviceNameQuery.getGentherCode());
            if(!CollectionUtils.isEmpty(dbInterfaceManagerNodeIpDeviceNames)){
                interfaceManagerNodeIpDeviceNames.addAll(dbInterfaceManagerNodeIpDeviceNames);
                return interfaceManagerNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return interfaceManagerNodeIpDeviceNames;
        });

        //查询拨测任务目标ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> dialTaskNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> dialTaskNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDialTaskNodeIpDeviceNames = trendApiMapper.queryDialTaskDestNameByGentherCodeAndLinkId(deviceNameQuery.getLinkId(),deviceNameQuery.getOrgIds(), deviceNameQuery.getGentherCode());
            if(!CollectionUtils.isEmpty(dbDialTaskNodeIpDeviceNames)){
                dialTaskNodeIpDeviceNames.addAll(dbDialTaskNodeIpDeviceNames);
                return dialTaskNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return dialTaskNodeIpDeviceNames;
        });

        //查询设备端口ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> devicePortNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> devicePortNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDevicePortNodeIpDeviceNames = trendApiMapper.queryDevicePortByGentherId(String.valueOf(deviceNameQuery.getGentherId()));
            if(!CollectionUtils.isEmpty(dbDevicePortNodeIpDeviceNames)){
                devicePortNodeIpDeviceNames.addAll(dbDevicePortNodeIpDeviceNames);
                return devicePortNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return devicePortNodeIpDeviceNames;
        });

        //查询设备ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> deviceNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> deviceNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDeviceNodeIpDeviceNames = trendApiMapper.queryDeviceByGentherId(deviceNameQuery.getOrgIds(), String.valueOf(deviceNameQuery.getGentherId()));
            if(!CollectionUtils.isEmpty(dbDeviceNodeIpDeviceNames)){
                deviceNodeIpDeviceNames.addAll(dbDeviceNodeIpDeviceNames);
                return deviceNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return deviceNodeIpDeviceNames;
        });
        // 等待查询完成
        CompletableFuture.allOf(interfaceManagerNodeIpDeviceNamesFuture,dialTaskNodeIpDeviceNamesFuture,devicePortNodeIpDeviceNamesFuture,deviceNodeIpDeviceNamesFuture).join();
        List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames;
        List<NodeIpDeviceName> dialTaskNodeIpDeviceNames;
        List<NodeIpDeviceName> devicePortNodeIpDeviceNames;
        List<NodeIpDeviceName> deviceNodeIpDeviceNames;
        try {
            interfaceManagerNodeIpDeviceNames = interfaceManagerNodeIpDeviceNamesFuture.get();
            dialTaskNodeIpDeviceNames = dialTaskNodeIpDeviceNamesFuture.get();
            devicePortNodeIpDeviceNames = devicePortNodeIpDeviceNamesFuture.get();
            deviceNodeIpDeviceNames = deviceNodeIpDeviceNamesFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            log.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        deviceNameQuery.setIp(query.getIp());
        nodeIpDeviceName = getDeviceNameTemp(deviceNameQuery,interfaceManagerNodeIpDeviceNames,dialTaskNodeIpDeviceNames,devicePortNodeIpDeviceNames,deviceNodeIpDeviceNames);
        return nodeIpDeviceName;
    }


    @Override
    public NodeIpDeviceName getDeviceNameTemp(NodeIpDeviceNameQuery query,List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames,
        List<NodeIpDeviceName> dialTaskNodeIpDeviceNames,List<NodeIpDeviceName> devicePortNodeIpDeviceNames,List<NodeIpDeviceName> deviceNodeIpDeviceNames) {
        NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
        nodeIpDeviceName.setIp(query.getIp());
        String gentherCode = query.getGentherCode();
        Integer gentherId = query.getGentherId();
        if (null == gentherId) {
            return nodeIpDeviceName;
        }

        //关联显示的设备名称
        nodeIpDeviceName = getRelDevNameTemp(query, gentherCode,interfaceManagerNodeIpDeviceNames);
        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
            return nodeIpDeviceName;
        }
        //任务目标名称
        nodeIpDeviceName = getTargetDeviceNameTemp(query, gentherCode,dialTaskNodeIpDeviceNames);
        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
            return nodeIpDeviceName;
        }
        //设备管理的设备名称
        nodeIpDeviceName = getDevNameTemp(query, gentherId,devicePortNodeIpDeviceNames,deviceNodeIpDeviceNames);
        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
            return nodeIpDeviceName;
        }
        return nodeIpDeviceName;
    }

    /***
     * 查询名称数据。
     * `设备管理的设备名称（注意映射探针，设备IP匹配）
     * 1使用节点ip匹配任务的目标ip
     * 2使用节点ip匹配关联显示的接口ip  如果匹配到了即可得到设备ip和设备名称
     * 3先使用节点ip匹配设备管理里面的接口管理的
     * 4使用节点ip匹配设备管理的设备ip
     */
    @Override
    public Map<String, NodeIpDeviceName> findDestIpDeviceName(DestIpDeviceNameQuery query) {
        if (CollectionUtils.isEmpty(query.getTaskIds())) {
            return Collections.EMPTY_MAP;
        }
        List<TaskSysGatherInfo> taskSysGatherInfos = trendApiMapper.findTaskSysGatherInfoByTaskIds(query.getTaskIds());
        if (CollectionUtils.isEmpty(taskSysGatherInfos)) {
            return Collections.EMPTY_MAP;
        }

        if (!CollectionUtils.isEmpty(query.getIps())) {
            List<String> newIds = query.getIps().stream().map(ip -> IpVerify.getShortIPv6(ip)).collect(Collectors.toList());
            query.setIps(newIds);
        }
        query.setGentherIds(taskSysGatherInfos.stream().filter(task -> null != task.getGetherId()).map(task -> task.getGetherId()).distinct().collect(Collectors.toList()));
        query.setGentherCodes(taskSysGatherInfos.stream().filter(task -> StringUtils.isNotBlank(task.getGetherCode())).map(task -> task.getGetherCode()).distinct().collect(Collectors.toList()));
        Map<String, NodeIpDeviceName> destIpDeviceNameMap = new HashMap<>();
        //关联显示的设备名称
        List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames = findRelDevName(query);
        if (!CollectionUtils.isEmpty(interfaceManagerNodeIpDeviceNames)) {
            for (NodeIpDeviceName nodeIpDeviceName : interfaceManagerNodeIpDeviceNames) {
                if (null == destIpDeviceNameMap.get(nodeIpDeviceName.getIp())) {
                    destIpDeviceNameMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                }
            }
        }
        //任务目标名称
        List<NodeIpDeviceName> destIpDeviceNames = findTargetDeviceName(query);
        if (!CollectionUtils.isEmpty(destIpDeviceNames)) {
            for (NodeIpDeviceName nodeIpDeviceName : destIpDeviceNames) {
                if (null == destIpDeviceNameMap.get(nodeIpDeviceName.getIp())) {
                    destIpDeviceNameMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                }
            }
        }
        //设备管理的设备名称
        destIpDeviceNameMap = findDevName(query, destIpDeviceNameMap);
        if (!CollectionUtils.isEmpty(destIpDeviceNameMap)) {
            return destIpDeviceNameMap;
        }
        return null;
    }

    /***
     * 定时任务调用逻辑
     * 查询名称数据。
     * `设备管理的设备名称（注意映射探针，设备IP匹配）
     * 1使用节点ip匹配任务的目标ip
     * 2使用节点ip匹配关联显示的接口ip  如果匹配到了即可得到设备ip和设备名称
     * 3先使用节点ip匹配设备管理里面的接口管理的
     * 4使用节点ip匹配设备管理的设备ip
     */
    @Override
    public List<NodeIpDeviceName> findTaskDestIp() {
        List<Integer> taskIds = Lists.newArrayList();
        List<TaskSysGatherInfo> taskSysGatherInfos = trendApiMapper.findTaskSysGatherInfoByTaskIds(taskIds);
        if (CollectionUtils.isEmpty(taskSysGatherInfos)) {
            return Collections.EMPTY_LIST;
        }
        List<TaskDestIpNamePo> destIpNamePos = new ArrayList<>(taskSysGatherInfos.size());
        // 查询关联关系和拨测任务表的目标名称
        List<TaskDestIpNamePo> ipNamePoList = trendApiMapper.queryInterfaceManagerAndTaskDestIpName();
        Map<Integer, Boolean> existsTaskIdDataMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(ipNamePoList)) {
            ipNamePoList.forEach(taskDestIpNamePo -> {
                if (!existsTaskIdDataMap.containsKey(taskDestIpNamePo.getId())) {
                    destIpNamePos.add(taskDestIpNamePo);
                    existsTaskIdDataMap.putIfAbsent(taskDestIpNamePo.getId(), Boolean.TRUE);
                }
            });
        }
        // 查询设备名称
        List<TaskDestIpNamePo> postIpNamePoList = trendApiMapper.queryDeviceNameAndPost();
        if (!CollectionUtils.isEmpty(postIpNamePoList)) {
            postIpNamePoList.forEach(taskDestIpNamePo -> {
                if (!existsTaskIdDataMap.containsKey(taskDestIpNamePo.getId())) {
                    destIpNamePos.add(taskDestIpNamePo);
                    existsTaskIdDataMap.putIfAbsent(taskDestIpNamePo.getId(), Boolean.TRUE);
                }
            });
        }
        // 查询采集上来的名称
        List<TaskDestIpNamePo> devBaseInfoSysNameIpNamePoList = trendApiMapper.querySnmpDevBaseInfoSysName();
        if (!CollectionUtils.isEmpty(devBaseInfoSysNameIpNamePoList)) {
            devBaseInfoSysNameIpNamePoList.forEach(taskDestIpNamePo -> {
                if (!existsTaskIdDataMap.containsKey(taskDestIpNamePo.getId())) {
                    destIpNamePos.add(taskDestIpNamePo);
                    existsTaskIdDataMap.putIfAbsent(taskDestIpNamePo.getId(), Boolean.TRUE);
                }
            });
        }

        if (CollectionUtils.isEmpty(destIpNamePos)) {
            return Collections.EMPTY_LIST;
        }
        // 组装数据
        return destIpNamePos.stream().map(taskDestIpNamePo -> {
            NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
            nodeIpDeviceName.setTaskId(taskDestIpNamePo.getId());
            nodeIpDeviceName.setIp(taskDestIpNamePo.getDestIp());
            nodeIpDeviceName.setDeviceName(taskDestIpNamePo.getShowDestName());
            nodeIpDeviceName.setOrgId(taskDestIpNamePo.getOrgId());
            return nodeIpDeviceName;
        }).collect(Collectors.toList());
    }


    private NodeIpDeviceName getTargetDeviceName(NodeIpDeviceNameQuery query, String gentherCode) {
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryDialTaskDestName(deviceNameQuery, gentherCode);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 转换成用户输入的值
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }
        return null;
    }

    private NodeIpDeviceName getTargetDeviceNameTemp(NodeIpDeviceNameQuery query, String gentherCode,List<NodeIpDeviceName> dialTaskNodeIpDeviceNames) {
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        if(!CollectionUtils.isEmpty(dialTaskNodeIpDeviceNames)){
            for (NodeIpDeviceName nodeIpDeviceName : dialTaskNodeIpDeviceNames) {
                if(nodeIpDeviceName.getIp().equals(deviceNameQuery.getIp())){
                    // 转换成用户输入的值
                    nodeIpDeviceName.copyAttribute();
                    return nodeIpDeviceName;
                }
            }
        }
        /*NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryDialTaskDestName(deviceNameQuery, gentherCode);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 转换成用户输入的值
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }*/
        return null;
    }

    private List<NodeIpDeviceName> findTargetDeviceName(DestIpDeviceNameQuery query) {
        if (CollectionUtils.isEmpty(query.getIps())) {
            return Collections.EMPTY_LIST;
        }
        // 重新赋值使用简写来查询数据
        DestIpDeviceNameQuery deviceNameQuery = copyDestIpDeviceNameQuery(query);
        List<NodeIpDeviceName> nodeIpDeviceNames = trendApiMapper.batchQueryDialTaskDestName(deviceNameQuery);
        return nodeIpDeviceNames;
    }

    private NodeIpDeviceName getRelDevName(NodeIpDeviceNameQuery query, String gentherCode) {
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryInterfaceManager(deviceNameQuery, gentherCode);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 返回前端用于显示的接口IP
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }
        return null;
    }

    private NodeIpDeviceName getRelDevNameTemp(NodeIpDeviceNameQuery query, String gentherCode,List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames) {
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        if(!CollectionUtils.isEmpty(interfaceManagerNodeIpDeviceNames)){
            for (NodeIpDeviceName nodeIpDeviceName : interfaceManagerNodeIpDeviceNames) {
                if(nodeIpDeviceName.getIp().equals(deviceNameQuery.getIp())){
                    // 返回前端用于显示的接口IP
                    nodeIpDeviceName.copyAttribute();
                    return nodeIpDeviceName;
                }
            }
        }
        /*NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryInterfaceManager(deviceNameQuery, gentherCode);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 返回前端用于显示的接口IP
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }*/
        return null;
    }

    private List<NodeIpDeviceName> findRelDevName(DestIpDeviceNameQuery query) {
        // 重新赋值使用简写来查询数据
        DestIpDeviceNameQuery deviceNameQuery = copyDestIpDeviceNameQuery(query);
        return trendApiMapper.batchQueryInterfaceManager(deviceNameQuery);
    }

    private NodeIpDeviceName getDevName(NodeIpDeviceNameQuery query, Integer gentherId) {
        String gentherIdStr = "";
        if (null != gentherId) {
            gentherIdStr = String.valueOf(gentherId);
        }
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryDevicePort(deviceNameQuery, gentherIdStr);
        if (Objects.nonNull(nodeIpDeviceName)) {
            nodeIpDeviceName.setIp(query.getIp());
            return nodeIpDeviceName;
        }
        nodeIpDeviceName = trendApiMapper.queryDevice(deviceNameQuery, gentherIdStr);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 转换成用户输入的值
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }
        return null;
    }

    private NodeIpDeviceName getDevNameTemp(NodeIpDeviceNameQuery query, Integer gentherId,List<NodeIpDeviceName> devicePortNodeIpDeviceNames,List<NodeIpDeviceName> deviceNodeIpDeviceNames) {
        /*String gentherIdStr = "";
        if (null != gentherId) {
            gentherIdStr = String.valueOf(gentherId);
        }*/
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = copyNodeIpDeviceNameQuery(query);
        if(!CollectionUtils.isEmpty(devicePortNodeIpDeviceNames)){
            for (NodeIpDeviceName nodeIpDeviceName : devicePortNodeIpDeviceNames) {
                if(StringUtils.isNotBlank(nodeIpDeviceName.getShowIp())){
                    List<String> showIps = Arrays.asList(nodeIpDeviceName.getShowIp().split(BaseConstant.SEMICOLON));
                    if(showIps.contains(deviceNameQuery.getIp())){
                        nodeIpDeviceName.setIp(query.getIp());
                        return nodeIpDeviceName;
                    }

                }
            }
        }
        if(!CollectionUtils.isEmpty(deviceNodeIpDeviceNames)){
            for (NodeIpDeviceName nodeIpDeviceName : deviceNodeIpDeviceNames) {
                if(nodeIpDeviceName.getIp().equals(deviceNameQuery.getIp())){
                    // 转换成用户输入的值
                    nodeIpDeviceName.copyAttribute();
                    return nodeIpDeviceName;
                }
            }
        }

        /*NodeIpDeviceName nodeIpDeviceName = trendApiMapper.queryDevicePort(deviceNameQuery, gentherIdStr);
        if (Objects.nonNull(nodeIpDeviceName)) {
            nodeIpDeviceName.setIp(query.getIp());
            return nodeIpDeviceName;
        }
        nodeIpDeviceName = trendApiMapper.queryDevice(deviceNameQuery, gentherIdStr);
        if (Objects.nonNull(nodeIpDeviceName)) {
            // 转换成用户输入的值
            nodeIpDeviceName.copyAttribute();
            return nodeIpDeviceName;
        }*/
        return null;
    }

    private Map<String, NodeIpDeviceName> findDevName(DestIpDeviceNameQuery query, Map<String, NodeIpDeviceName> destIpDeviceNameMap) {
        // 重新赋值使用简写来查询数据
        DestIpDeviceNameQuery deviceNameQuery = copyDestIpDeviceNameQuery(query);
        List<NodeIpDeviceName> portNodeIpDeviceNames = trendApiMapper.batchQueryDevicePort(deviceNameQuery);
        if (!CollectionUtils.isEmpty(portNodeIpDeviceNames)) {
            for (NodeIpDeviceName nodeIpDeviceName : portNodeIpDeviceNames) {
                nodeIpDeviceName.copyAttribute();
                if (null == destIpDeviceNameMap.get(nodeIpDeviceName.getIp())) {
                    destIpDeviceNameMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                }
            }
        }
        List<NodeIpDeviceName> deviceNodeIpDeviceNames = trendApiMapper.batchQueryDevice(deviceNameQuery);
        if (!CollectionUtils.isEmpty(deviceNodeIpDeviceNames)) {
            for (NodeIpDeviceName nodeIpDeviceName : deviceNodeIpDeviceNames) {
                nodeIpDeviceName.copyAttribute();
                if (null == destIpDeviceNameMap.get(nodeIpDeviceName.getIp())) {
                    destIpDeviceNameMap.put(nodeIpDeviceName.getIp(), nodeIpDeviceName);
                }
            }
        }
        return destIpDeviceNameMap;
    }

    private NodeIpDeviceNameQuery copyNodeIpDeviceNameQuery(NodeIpDeviceNameQuery query) {
        // 重新赋值使用简写来查询数据
        NodeIpDeviceNameQuery deviceNameQuery = new NodeIpDeviceNameQuery();
        BeanUtils.copyProperties(query, deviceNameQuery);
        deviceNameQuery.setIp(IpVerify.getShortIPv6(deviceNameQuery.getIp()));

        return deviceNameQuery;
    }

    private DestIpDeviceNameQuery copyDestIpDeviceNameQuery(DestIpDeviceNameQuery query) {
        // 重新赋值使用简写来查询数据
        DestIpDeviceNameQuery deviceNameQuery = new DestIpDeviceNameQuery();
        BeanUtils.copyProperties(query, deviceNameQuery);
        List<String> ips = query.getIps();
        if (!CollectionUtils.isEmpty(ips)) {
            List<String> newIps = ips.stream().map(ip -> IpVerify.getShortIPv6(ip)).collect(Collectors.toList());
            deviceNameQuery.setIps(newIps);
        }
        return deviceNameQuery;
    }

    @Override
    public void saveOrUpdateInterface(NodeIpDeviceNameQuery query, InterfaceManager interfaceManager) {
        // 获取linkId
        String gentherCode = query.getGentherCode();
        Integer gentherId = null;
        if (StringUtils.isBlank(gentherCode)) {
            Integer linkId = query.getLinkId();
            if (Objects.isNull(query.getLinkId())) {
                return;
            }
            SysGether gether = trendApiMapper.queryGetherByRouteId(linkId, query.getOrgIds());
            if (Objects.nonNull(gether)) {
                gentherCode = gether.getCode();
                gentherId = gether.getId();
            }

        } else {
            SysGether gether = trendApiMapper.queryGetherByNo(gentherCode);
            if (Objects.nonNull(gether)) {
                gentherId = gether.getId();
            }
        }
        if (null == gentherId) {
            log.error("编辑节点名称采集器节点为空：{}", gentherId);
            return;
        }

        //关联显示的设备名称
        interfaceManager.setInterfaceIp(IpVerify.getShortIPv6(query.getIp()));
        interfaceManager.setShowInterfaceIp(query.getIp());
        interfaceManager.setDeviceName(query.getName());
        interfaceManager.setProbeId(gentherCode);
        interfaceManager.setDeleteFlag(0);
        interfaceManager.setStatus("1");


        // 加上机构的验证逻辑
        NodeIpDeviceNameQuery nameQueryTemp = new NodeIpDeviceNameQuery();
        nameQueryTemp.setOrgIds(Lists.newArrayList(interfaceManager.getOrgId()));
        NodeIpDeviceName nodeIpDeviceName = getRelDevName(nameQueryTemp, gentherCode);
        if (!ObjectUtils.isEmpty(nodeIpDeviceName)) {
            trendApiMapper.updateInterfaceManager(interfaceManager);
        } else {
            trendApiMapper.saveInterfaceManager(interfaceManager);
        }
    }

    @Override
    public void saveOrUpdateGetherName(NodeIpDeviceNameQuery query) {
        // 获取linkId
        String gentherCode = query.getGentherCode();
        Integer gentherId = query.getGentherId();
        Integer linkId = query.getLinkId();
        if (Objects.isNull(gentherId) && Objects.isNull(linkId) && StringUtils.isBlank(gentherCode)) {
            log.error("编辑采集器节点名称失败，参数：gentherCode、gentherId、linkId 不能都为空");
            return;
        }

        if (StringUtils.isBlank(gentherCode) && Objects.isNull(gentherId)) {
            if (Objects.isNull(query.getLinkId())) {
                log.error("编辑采集器节点名称失败，参数：gentherCode、gentherId、linkId 不能都为空");
                return;
            }
            SysGether gether = trendApiMapper.queryGetherByRouteId(linkId, query.getOrgIds());
            if (Objects.nonNull(gether)) {
                gentherId = gether.getId();
            }
        } else {
            // 给一个无效的值
            if (StringUtils.isNotBlank(gentherCode) && Objects.isNull(gentherId)) {
                SysGether gether = trendApiMapper.queryGetherByNo(gentherCode);
                if (Objects.nonNull(gether)) {
                    gentherId = gether.getId();
                }
            }
        }
        if (null == gentherId) {
            log.error("编辑采集器名称采集器ID不能为空：{}", gentherId);
            return;
        }

        SysGether editGether = new SysGether();
        editGether.setId(gentherId);
        editGether.setName(query.getName());
        trendApiMapper.updateSysGetherName(editGether);
    }

    @Override
    public List<NodeIpDeviceName> batchQueryNodeIpByDeviceName(BatchNodeIpDeviceNameQuery query) {

        List<String> ipAll = query.getIpAll();
        if (CollectionUtils.isEmpty(ipAll)) {
            return Collections.EMPTY_LIST;
        }
        // 提前查询出来，防止后面大查询操作
        String gentherCode = query.getGentherCode();
        Integer gentherId = null;
        if (StringUtils.isBlank(gentherCode)) {
            Integer linkId = query.getLinkId();
            if (Objects.isNull(query.getLinkId())) {
                return Collections.EMPTY_LIST;
            }
            SysGether gether = trendApiMapper.queryGetherByRouteId(linkId, query.getOrgIds());
            if (Objects.nonNull(gether)) {
                gentherCode = gether.getCode();
                gentherId = gether.getId();
            }
        } else {
            SysGether gether = trendApiMapper.queryGetherByNo(gentherCode);
            if (Objects.nonNull(gether)) {
                gentherId = gether.getId();
            }
        }

        NodeIpDeviceNameQuery deviceNameQuery = new NodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(query.getLinkId());
        deviceNameQuery.setOrgIds(query.getOrgIds());
        deviceNameQuery.setGentherCode(gentherCode);
        deviceNameQuery.setGentherId(gentherId);

        List<NodeIpDeviceName> nodeIpDeviceNames = new ArrayList<>(ipAll.size());

        for (String ip : ipAll) {
            deviceNameQuery.setIp(ip);
            NodeIpDeviceName nodeIpDeviceName = getDeviceName(deviceNameQuery);
            if (Objects.nonNull(nodeIpDeviceName)) {
                nodeIpDeviceNames.add(nodeIpDeviceName);
            }
        }
        return nodeIpDeviceNames;
    }

    @Override
    public List<NodeIpDeviceName> batchQueryNodeIpByDeviceNameTemp(BatchNodeIpDeviceNameQuery query) {
        long startA = System.currentTimeMillis();
        List<String> ipAll = query.getIpAll();
        if (CollectionUtils.isEmpty(ipAll)) {
            return Collections.EMPTY_LIST;
        }
        // 提前查询出来，防止后面大查询操作
        String gentherCode = query.getGentherCode();
        Integer gentherId = null;
        if (StringUtils.isBlank(gentherCode)) {
            Integer linkId = query.getLinkId();
            if (Objects.isNull(query.getLinkId())) {
                return Collections.EMPTY_LIST;
            }
            SysGether gether = trendApiMapper.queryGetherByRouteId(linkId, query.getOrgIds());
            if (Objects.nonNull(gether)) {
                gentherCode = gether.getCode();
                gentherId = gether.getId();
            }
        } else {
            SysGether gether = trendApiMapper.queryGetherByNo(gentherCode);
            if (Objects.nonNull(gether)) {
                gentherId = gether.getId();
            }
        }
        List<NodeIpDeviceName> nodeIpDeviceNames = new ArrayList<>(ipAll.size());
        if (null == gentherId) {
            return nodeIpDeviceNames;
        }
        NodeIpDeviceNameQuery deviceNameQuery = new NodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(query.getLinkId());
        deviceNameQuery.setOrgIds(query.getOrgIds());
        deviceNameQuery.setGentherCode(gentherCode);
        deviceNameQuery.setGentherId(gentherId);

        // 异步执行
        //查询接口设备ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> interfaceManagerNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbInterfaceManagerNodeIpDeviceNames = trendApiMapper.queryInterfaceManagerByGentherCode(deviceNameQuery.getOrgIds(), deviceNameQuery.getGentherCode());
            if(!CollectionUtils.isEmpty(dbInterfaceManagerNodeIpDeviceNames)){
                interfaceManagerNodeIpDeviceNames.addAll(dbInterfaceManagerNodeIpDeviceNames);
                return interfaceManagerNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return interfaceManagerNodeIpDeviceNames;
        });

        //查询拨测任务目标ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> dialTaskNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> dialTaskNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDialTaskNodeIpDeviceNames = trendApiMapper.queryDialTaskDestNameByGentherCodeAndLinkId(deviceNameQuery.getLinkId(),deviceNameQuery.getOrgIds(), deviceNameQuery.getGentherCode());
            if(!CollectionUtils.isEmpty(dbDialTaskNodeIpDeviceNames)){
                dialTaskNodeIpDeviceNames.addAll(dbDialTaskNodeIpDeviceNames);
                return dialTaskNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return dialTaskNodeIpDeviceNames;
        });

        //查询设备端口ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> devicePortNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> devicePortNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDevicePortNodeIpDeviceNames = trendApiMapper.queryDevicePortByGentherId(String.valueOf(deviceNameQuery.getGentherId()));
            if(!CollectionUtils.isEmpty(dbDevicePortNodeIpDeviceNames)){
                devicePortNodeIpDeviceNames.addAll(dbDevicePortNodeIpDeviceNames);
                return devicePortNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return devicePortNodeIpDeviceNames;
        });

        //查询设备ip名称耗时
        CompletableFuture<List<NodeIpDeviceName>> deviceNodeIpDeviceNamesFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<NodeIpDeviceName> deviceNodeIpDeviceNames = new ArrayList<>();
            List<NodeIpDeviceName> dbDeviceNodeIpDeviceNames = trendApiMapper.queryDeviceByGentherId(deviceNameQuery.getOrgIds(), String.valueOf(deviceNameQuery.getGentherId()));
            if(!CollectionUtils.isEmpty(dbDeviceNodeIpDeviceNames)){
                deviceNodeIpDeviceNames.addAll(dbDeviceNodeIpDeviceNames);
                return deviceNodeIpDeviceNames;
            }
            log.info("查询接口设备ip名称耗时=" + (System.currentTimeMillis() - start));
            return deviceNodeIpDeviceNames;
        });
        // 等待查询完成
        CompletableFuture.allOf(interfaceManagerNodeIpDeviceNamesFuture,dialTaskNodeIpDeviceNamesFuture,devicePortNodeIpDeviceNamesFuture,deviceNodeIpDeviceNamesFuture).join();
        List<NodeIpDeviceName> interfaceManagerNodeIpDeviceNames;
        List<NodeIpDeviceName> dialTaskNodeIpDeviceNames;
        List<NodeIpDeviceName> devicePortNodeIpDeviceNames;
        List<NodeIpDeviceName> deviceNodeIpDeviceNames;
        try {
            interfaceManagerNodeIpDeviceNames = interfaceManagerNodeIpDeviceNamesFuture.get();
            dialTaskNodeIpDeviceNames = dialTaskNodeIpDeviceNamesFuture.get();
            devicePortNodeIpDeviceNames = devicePortNodeIpDeviceNamesFuture.get();
            deviceNodeIpDeviceNames = deviceNodeIpDeviceNamesFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            log.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

        for (String ip : ipAll) {
            deviceNameQuery.setIp(ip);
            NodeIpDeviceName nodeIpDeviceName = getDeviceNameTemp(deviceNameQuery,interfaceManagerNodeIpDeviceNames,dialTaskNodeIpDeviceNames,devicePortNodeIpDeviceNames,deviceNodeIpDeviceNames);
            if (Objects.nonNull(nodeIpDeviceName)) {
                nodeIpDeviceNames.add(nodeIpDeviceName);
            }
        }
        log.info("查询IP数据耗时=" + (System.currentTimeMillis() - startA));
        return nodeIpDeviceNames;
    }

    @Override
    public List<NodeIpDeviceName> queryVirtualHostNode(VirtualHostNodeQuery query) {
        VirtHostInfoQuery infoQuery = new VirtHostInfoQuery();
        String gentherCode = null;
        if (StringUtils.isNotBlank(query.getGentherCode())) {
            gentherCode = query.getGentherCode();
        } else {
            if (Objects.nonNull(query.getLinkId())) {
                SysGether gether = trendApiMapper.queryGetherByRouteId(query.getLinkId(), query.getOrgIds());
                if (Objects.nonNull(gether)) {
                    gentherCode = gether.getCode();
                }
            }
        }
        if (StringUtils.isBlank(gentherCode)) {
            return Collections.EMPTY_LIST;
        }
        List<Integer> taskIds = trendApiMapper.queryVirtHostConfigIdByGentherCode(gentherCode);
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_LIST;
        }

        // 查询全部用缩写的Ip进行查询
        List<String> shortIps = query.getIps().stream().map(ip -> IpVerify.getShortIPv6(ip)).collect(Collectors.toList());
        infoQuery.setIps(shortIps);
        infoQuery.setOrgIds(query.getOrgIds());
        // 采集器通过关联的id
        infoQuery.setTaskIds(taskIds);

        List<VirtHostInfoPO> virtHostInfoPOS = virtHostInfoApiMapper.selectBySelective(infoQuery);
        if (CollectionUtils.isEmpty(virtHostInfoPOS)) {
            return Collections.EMPTY_LIST;
        }
        return virtHostInfoPOS.stream().map(virtHostInfoPO -> {
            NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
            nodeIpDeviceName.setIp(virtHostInfoPO.getIp());
            nodeIpDeviceName.setDeviceName(virtHostInfoPO.getVirSwitchNames());
            nodeIpDeviceName.setDeviceIp(virtHostInfoPO.getIp());
            return nodeIpDeviceName;
        }).collect(Collectors.toList());
    }


    @Override
    public Map<String, NodeIpDeviceName> batchQueryVirtualHostNode(VirtualHostNodeQuery query) {
        Map<String, NodeIpDeviceName> routeIdAndNodeIpDeviceNameMap = new LinkedHashMap<>();//key值是路径id,value值是节点ip信息
        // 直接从缓存中查询数据
        String cacheKey = CacheKeyGenerator.generateFaultListKey("batchQueryVirtualHostNode", null, null);
        Object redisData = redisUtil.getCompressed(cacheKey);
        if (!Objects.isNull(redisData)) {
            Map<String, NodeIpDeviceName> dataList = ObjectConvertToVarietyUtil.toMap(redisData,NodeIpDeviceName.class);
            if (CollectionUtils.isEmpty(dataList)) {
                return Collections.EMPTY_MAP;
            }
            for (Integer linkId:query.getLinkIds()){
                String routeId = String.valueOf(linkId);
                NodeIpDeviceName nodeIpDeviceName = dataList.get(String.valueOf(routeId));
                if(null != nodeIpDeviceName){
                    routeIdAndNodeIpDeviceNameMap.put(routeId,nodeIpDeviceName);
                }
            }
        }else{
            List<String> gentherCodes = null;//采集器集合
            Map<String, List<Integer>> sysGetherCodeAndIpMap = new LinkedHashMap<>();//key值是采集器code+ip,value值是采集器信息
            if (!CollectionUtils.isEmpty(query.getLinkIds())) {
                List<SysGether> dbSysGethers = trendApiMapper.queryGetherByRouteIds(null, query.getOrgIds());
                List<SysGether> sysGethers = dbSysGethers.stream().filter(sg->query.getLinkIds().contains(sg.getRouteId())).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(sysGethers)) {
                    gentherCodes = sysGethers.stream().map(sg -> sg.getCode()).distinct().collect(Collectors.toList());
                    for (SysGether sysGether : sysGethers) {
                        String key = sysGether.getCode() + sysGether.getIp();
                        if (null != sysGetherCodeAndIpMap.get(key)) {
                            if (!sysGetherCodeAndIpMap.get(key).contains(sysGether.getRouteId())) {
                                sysGetherCodeAndIpMap.get(key).add(sysGether.getRouteId());
                            }
                        } else {
                            List<Integer> routeIds = new ArrayList<>();
                            routeIds.add(sysGether.getRouteId());
                            sysGetherCodeAndIpMap.put(key, routeIds);
                        }
                    }
                }
            }
            if (CollectionUtils.isEmpty(gentherCodes)) {
                return Collections.EMPTY_MAP;
            }
            // 查询全部用缩写的Ip进行查询
            // 这里不能用ip去kile查询，应为会批量查询，效率慢
            // 直接把所有的 ip 查询出来，在程序中进行处理
            List<String> shortIps = query.getIps().stream().map(ip -> IpVerify.getShortIPv6(ip)).collect(Collectors.toList());
            List<VirtHostInfoPO> virtHostInfoPOs = trendApiMapper.queryVirtHostInfoPOByGentherCodes(gentherCodes, shortIps, query.getOrgIds());
            if (CollectionUtils.isEmpty(virtHostInfoPOs)) {
                return Collections.EMPTY_MAP;
            }
            for (Map.Entry<String, List<Integer>> entry : sysGetherCodeAndIpMap.entrySet()) {
                String key = entry.getKey();
                List<Integer> routeIds = entry.getValue();
                virhostFor:
                for (VirtHostInfoPO virtHostInfoPO : virtHostInfoPOs) {
                    if (StringUtils.isNotBlank(virtHostInfoPO.getGentherCodes())) {
                        String[] gentherCodesArr = virtHostInfoPO.getGentherCodes().split(",");
                        List<String> gentherCodesList = Arrays.asList(gentherCodesArr);
                        for (String code : gentherCodesList) {
                            String ipStr = virtHostInfoPO.getIp();
                            if (StringUtils.isBlank(ipStr)) {
                                continue;
                            }
                            // 用;分隔,一个一个判断
                            String[] ips = StringUtils.split(ipStr, BaseConstant.COMMA);
                            for (String ip : ips) {
                                String codeAndIpKey = code + ip;
                                if (key.equals(codeAndIpKey)) {
                                    NodeIpDeviceName nodeIpDeviceName = new NodeIpDeviceName();
                                    // 这里的IP，因为雷巡采集上来的数据就是简写形式的IPv6
                                    nodeIpDeviceName.setIp(ip);
                                    nodeIpDeviceName.setDeviceName(virtHostInfoPO.getVirSwitchNames());
                                    nodeIpDeviceName.setDeviceIp(ip);
                                    nodeIpDeviceName.setRouteIds(entry.getValue());
                                    for (Integer routeId : routeIds) {
                                        routeIdAndNodeIpDeviceNameMap.put(String.valueOf(routeId), nodeIpDeviceName);
                                    }
                                    break virhostFor;
                                }
                            }
                        }
                    }
                }
            }
        }
        return routeIdAndNodeIpDeviceNameMap;
    }

    @Override
    public List<NodeIpDeviceName> findTaskDestIpNameByTaskId(DestIpDeviceNameQuery query) {
        List<Integer> taskIds = query.getTaskIds();
        if (CollectionUtils.isEmpty(taskIds)) {
            return Collections.EMPTY_LIST;
        }
        // 直接从缓存中查询数据
        String cacheKey = CacheKeyGenerator.generateFaultListKey(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME, null, null);
        /*Object o = CacheUtil.get(BaseConstant.TASK_DESTIP_NAME_CACHE_NAME);*/
        Object redisData = redisUtil.getCompressed(cacheKey);
        if (Objects.isNull(redisData)) {
            return Collections.EMPTY_LIST;
        }
        List<SysDialConfigDestIpNamePo> dataList = ObjectConvertToVarietyUtil.toList(redisData,SysDialConfigDestIpNamePo.class);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_LIST;
        }
        return dataList.stream().filter(sysDialConfigDestIpNamePo -> {
            return Objects.nonNull(sysDialConfigDestIpNamePo.getTaskId()) &&
                    taskIds.contains(sysDialConfigDestIpNamePo.getTaskId());
        }).map(sysDialConfigDestIpNamePo -> {
            NodeIpDeviceName ipDeviceName = new NodeIpDeviceName();
            ipDeviceName.setTaskId(sysDialConfigDestIpNamePo.getTaskId());
            ipDeviceName.setDeviceName(sysDialConfigDestIpNamePo.getDestIpName());
            return ipDeviceName;
        }).collect(Collectors.toList());
    }

    @Override
    public List<SpecialDataOperatorCache> findSpecialDataByTaskId(SpecialDataNameQuery query) {
        List<Integer> orgIds = query.getOrgIds();
        if (CollectionUtils.isEmpty(orgIds)) {
            return Collections.EMPTY_LIST;
        }
        long start = System.currentTimeMillis();
        List<SpecialDataOperatorCache> dataList = new ArrayList<>();
        for (Integer orgId : orgIds) {
            String cacheKey = CacheKeyGenerator.generateFaultListKey(BaseConstant.SPECIAL_DATA_OPERATOR_CACHE_NAME, orgId, null);
            Object redisData = redisUtil.getCompressed(cacheKey);
            List<SpecialDataOperatorCache> redisDataList = ObjectConvertToVarietyUtil.toList(redisData,SpecialDataOperatorCache.class);
            if(!CollectionUtils.isEmpty(redisDataList)){
                dataList.addAll(redisDataList);
            }
        }
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_LIST;
        }
        log.info("查询专线运营商数据耗时=" + (System.currentTimeMillis() - start));
        // 按照 id 降序排列
        Collections.sort(dataList, (o1, o2) -> {
            Integer id1 = o1.getId();
            Integer id2 = o1.getId();
            return id2.compareTo(id1);
        });
        return dataList;
    }


}
