package com.wdkj.plugs.dashboard.repository.handle;

import cn.hutool.core.bean.BeanUtil;
import com.wdkj.plugs.dashboard.dao.DashboardEngineAlarmMapper;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSnmpDevPortDataPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataPO;
import com.wdkj.plugs.model.po.alarm.EngineRoutePO;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmVo;
import com.wdkj.plugs.model.vo.dashboard.DashboardEngineAlarmVo;
import com.wdkj.plugs.utils.enu.FaultTypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/7
 * 描述：
 */
public class DashboardEngineAlarmRepository {

    private final DashboardEngineAlarmMapper faultExtMapper;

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


    private final Integer snmpDataSource = 1;

    public DashboardEngineAlarmRepository(DashboardEngineAlarmMapper faultExtMapper) {
        this.faultExtMapper = faultExtMapper;
    }

    public static List<Integer> toList(String listStr) {

        if (StringUtils.isBlank(listStr)) {
            return Collections.EMPTY_LIST;
        }
        List<Integer> list = new LinkedList<Integer>();
        String[] listArr = StringUtils.split(listStr, ",");
        for (String id : listArr) {
            list.add(Integer.parseInt(id));
        }
        return list;
    }

    public void handle(DashboardEngineAlarmVo alarmVo) {
        Integer alarmType = alarmVo.getFaultType();
        Integer dataSource = alarmVo.getDataSource();
        String bizDataId = alarmVo.getBizDataId();
        // 判断 是否是中继信息的数据
        if (Objects.equals(dataSource, snmpDataSource)) {
            if (CollectionUtils.isEmpty(snmpRepeatCacheMap)) {
                List<SnmpRepeat> snmpReatList = faultExtMapper.getSnmpReatList(null);
                if (!CollectionUtils.isEmpty(snmpReatList)) {
                    snmpRepeatCacheMap.putAll(snmpReatList.stream().collect(Collectors.toMap(t -> t.getId().intValue(), t -> t)));
                }
            }
            List<Integer> ids = toList(bizDataId);
            for (Integer dataId : ids) {
                SnmpRepeat snmpRepeat = snmpRepeatCacheMap.get(dataId);
                if (snmpRepeat != null) {
                    alarmVo.setDestIp(StringUtils.defaultString(snmpRepeat.getDestIp()));
                    alarmVo.setDevIp(StringUtils.defaultString(snmpRepeat.getDevIp()));
                    alarmVo.setSourceIp(StringUtils.defaultString(snmpRepeat.getSrcIp()));
                    break;
                }

            }
        }
        if (Objects.equals(alarmType, FaultTypeEnum.SPECIAL_JAM.code())) {
            // 专线数据
            if (CollectionUtils.isEmpty(specialCacheMap)) {
                List<EngineAlarmSpecialDataPO> specialDataList = faultExtMapper.getSpecialDataList(null);
                if (!CollectionUtils.isEmpty(specialDataList)) {
                    for (EngineAlarmSpecialDataPO engineAlarm : specialDataList) {
                        specialCacheMap.putIfAbsent(engineAlarm.getSpecialId(), engineAlarm);
                    }
                }
            }

            // 专线拥塞的 linkIds 需要重新查询
            if (CollectionUtils.isEmpty(specialRouteCacheMap)) {
                List<EngineRoutePO> specialDataRouteList = faultExtMapper.getSpecialDataRouteList(null);
                if (!CollectionUtils.isEmpty(specialDataRouteList)) {
                    for (EngineRoutePO engineRoutePO : specialDataRouteList) {
                        specialRouteCacheMap.putIfAbsent(engineRoutePO.getBizDataId(), engineRoutePO.getId());
                    }
                }
            }


            List<Integer> ids = toList(bizDataId);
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
//            if (Objects.nonNull(specialData)) {
//                alarmVo.setTitle(String.format("%s(%s-%s)", specialData.getSpecialName(), specialData.getSpecialAip(), specialData.getSpecialZip()));
//            }
        } else if (Objects.equals(alarmType, FaultTypeEnum.PORT_JAM.code())) {
            // 端口数据 (biz_data_id 是端口的ID ， 是 snmp_dev_port )
            // 端口数据
            if (CollectionUtils.isEmpty(snmpDevPortCacheMap)) {
                List<EngineAlarmSnmpDevPortDataPO> snmpDevPortRelDataList = faultExtMapper.getSnmpDevPortDataList();
                if (!CollectionUtils.isEmpty(snmpDevPortRelDataList)) {
                    for (EngineAlarmSnmpDevPortDataPO relData : snmpDevPortRelDataList) {
                        snmpDevPortCacheMap.putIfAbsent(relData.getId(), relData);
                    }
                }
            }

            List<Integer> ids = toList(bizDataId);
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
