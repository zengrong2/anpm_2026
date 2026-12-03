package com.wdkj.plugs.alarm.list.repository.handle;

import cn.hutool.core.bean.BeanUtil;
import com.wdkj.plugs.alarm.list.dao.mysql.IFaultDao;
import com.wdkj.plugs.alarm.list.dao.mysql.engine.FaultExtMapper;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSnmpDevPortDataPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataPO;
import com.wdkj.plugs.model.po.alarm.EngineRoutePO;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/3/27
 * 描述：
 */
public class EngineAlarmRepositoryHandle {

    private final FaultExtMapper faultExtMapper;
    private final IFaultDao faultMapper;

    /***
     *  中继信息的数据 缓存
     */
    private Map<Integer, SnmpRepeat> snmpRepeatCacheMap = new ConcurrentHashMap<>();
    /***
     *  专线信息的数据 缓存
     */
    private Map<Integer, EngineAlarmSpecialDataPO> specialCacheMap = new ConcurrentHashMap<>();
    /***
     *  专线路由信息的数据 缓存
     */
    private Map<Integer, Integer> specialRouteCacheMap = new ConcurrentHashMap<>();
    /***
     *  端口信息的数据 缓存
     */
    private Map<Integer, EngineAlarmSnmpDevPortDataPO> snmpDevPortCacheMap = new ConcurrentHashMap<>();


    public EngineAlarmRepositoryHandle(FaultExtMapper faultExtMapper, IFaultDao faultMapper) {
        this.faultExtMapper = faultExtMapper;
        this.faultMapper = faultMapper;

    }

    public void handle(EngineAlarmVo alarmVo) {
        Integer alarmType = alarmVo.getFaultType();
        Integer dataSource = alarmVo.getDataSource();
        String bizDataId = alarmVo.getBizDataId();
        // 判断 是否是中继信息的数据
        if (Objects.equals(dataSource, BaseConstant.FIGURE_1)) {
            if (CollectionUtils.isEmpty(snmpRepeatCacheMap)) {
                List<SnmpRepeat> snmpReatList = faultMapper.getSnmpReatList(null);
                if (!CollectionUtils.isEmpty(snmpReatList)) {
                    snmpRepeatCacheMap.putAll(snmpReatList.stream().collect(Collectors.toMap(t -> t.getId().intValue(), t -> t)));
                }
            }
            List<Integer> ids = ListUtils.StringToList(bizDataId);
            for (Integer dataId : ids) {
                SnmpRepeat snmpRepeat = snmpRepeatCacheMap.get(dataId);
                if (snmpRepeat != null) {
                    alarmVo.setDestIp(StringUtils.defaultString(snmpRepeat.getDestIp()));
                    alarmVo.setDevIp(StringUtils.defaultString(snmpRepeat.getDevIp()));
                    alarmVo.setSourceIp(StringUtils.defaultString(snmpRepeat.getSrcIp()));
                    break;
                }

            }
        } else {
            if (Objects.equals(alarmType, FaultTypeEnum.SPECIAL_JAM.code())) {
                // 专线数据
                if (CollectionUtils.isEmpty(specialCacheMap)) {
                    List<EngineAlarmSpecialDataPO> specialDataList = faultExtMapper.getSpecialDataList(null);
                    List<EngineAlarmSpecialDataPO> specialMatchFlowDataList = faultExtMapper.getSpecialMatchFlowDataList();
                    Map<Integer, EngineAlarmSpecialDataPO> dataMap = new HashMap<>(specialMatchFlowDataList.size());
                    if (!CollectionUtils.isEmpty(specialMatchFlowDataList)) {
                        specialMatchFlowDataList.forEach(engineAlarmSpecialDataPO -> {
                            dataMap.put(engineAlarmSpecialDataPO.getSpecialId(), engineAlarmSpecialDataPO);
                        });
                    }
                    if (!CollectionUtils.isEmpty(specialDataList)) {
                        specialDataList.forEach(engineAlarm -> {
                            Integer specialId = engineAlarm.getSpecialId();
                            EngineAlarmSpecialDataPO engineAlarmSpecialDataPO = dataMap.get(specialId);
                            if (engineAlarmSpecialDataPO != null) {
                                engineAlarm.setDevIp(engineAlarmSpecialDataPO.getDevIp());
                                engineAlarm.setInterfaceIp(engineAlarmSpecialDataPO.getInterfaceIp());
                            }
                            specialCacheMap.putIfAbsent(specialId, engineAlarm);
                        });
                    }
                }
                // 专线拥塞的 linkIds 需要重新查询
                if (CollectionUtils.isEmpty(specialRouteCacheMap)) {
                    List<EngineRoutePO> specialDataRouteList = faultExtMapper.getSpecialDataRouteList(null);
                    if (!CollectionUtils.isEmpty(specialDataRouteList)) {
                        specialDataRouteList.forEach(engineRoutePO -> {
                            specialRouteCacheMap.putIfAbsent(engineRoutePO.getBizDataId(), engineRoutePO.getId());
                        });
                    }
                }


                List<Integer> ids = ListUtils.StringToList(bizDataId);
                EngineAlarmSpecialDataPO specialData = null;
                for (Integer dataId : ids) {
                    // 专线拥塞的 linkIds 需要重新查询 ,这里单独处理
                    Integer linkIds = specialRouteCacheMap.getOrDefault(dataId, null);
                    if (Objects.nonNull(linkIds)) {
                        alarmVo.setLinkIds(String.valueOf(linkIds));
                    }
                    specialData = specialCacheMap.get(dataId);
                    if (specialData != null) {
                        BeanUtil.copyProperties(specialData, alarmVo);
                        break;
                    }
                }
            } else if (Objects.equals(alarmType, FaultTypeEnum.PORT_JAM.code())) {
                // 端口数据 (biz_data_id 是端口的ID ， 是 snmp_dev_port )
                // 端口数据
                if (CollectionUtils.isEmpty(snmpDevPortCacheMap)) {
                    List<EngineAlarmSnmpDevPortDataPO> snmpDevPortRelDataList = faultExtMapper.getSnmpDevPortDataList();
                    if (!CollectionUtils.isEmpty(snmpDevPortRelDataList)) {
                        snmpDevPortRelDataList.forEach(relData -> {
                            snmpDevPortCacheMap.putIfAbsent(relData.getId(), relData);
                        });
                    }
                }

                List<Integer> ids = ListUtils.StringToList(bizDataId);
                EngineAlarmSnmpDevPortDataPO relData = null;
                for (Integer dataId : ids) {
                    relData = snmpDevPortCacheMap.get(dataId);
                    if (relData != null) {
                        alarmVo.setDeviceAId(relData.getDevId());
                        alarmVo.setDeviceBId(relData.getDevId());
                        alarmVo.setInterfaceAId(relData.getId());
                        alarmVo.setInterfaceBId(relData.getId());
                        break;
                    }
                }
                if (Objects.isNull(alarmVo.getInterfaceAId()) && !CollectionUtils.isEmpty(ids)) {
                    alarmVo.setInterfaceAId(ids.get(0));
                }
                String title = "";
                // 设备A名称（端口）-设备B名称（端口）
                if (StringUtils.isNotBlank(alarmVo.getFaultDesc())) {
                    String faultDesc = alarmVo.getFaultDesc();
                    title = faultDesc.substring(0, faultDesc.indexOf(")") + 1);
                }
                alarmVo.setTitle(title);
            }
        }
    }
}
