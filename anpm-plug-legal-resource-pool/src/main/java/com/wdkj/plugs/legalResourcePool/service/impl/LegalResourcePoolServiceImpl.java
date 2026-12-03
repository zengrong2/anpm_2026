package com.wdkj.plugs.legalResourcePool.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.legalResourcePool.dao.mysql.LegalResourcePoolDao;
import com.wdkj.plugs.legalResourcePool.service.ILegalResourcePoolService;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.vo.LegalResourcePoolVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.net.URLEncoder;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_0;


/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class LegalResourcePoolServiceImpl implements ILegalResourcePoolService {

    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(LegalResourcePoolServiceImpl.class);

    @Autowired
    private LegalResourcePoolDao legalResourcePoolDao;

    @Autowired
    private KafkaTemplate<String, String> kafkaTemplate;

    @Value("${spring.kafka.topic.illegalAccessAlarm:deviceAlarmTopic}")
    private String topic;

    @Override
    public PageList<LegalResourcePoolVo> getPageList(LegalResourcePoolQuery legalResourcePoolQuery) {
        PageBounds pageBounds = new PageBounds(legalResourcePoolQuery.getPageNo(), legalResourcePoolQuery.getPageSize());
        PageList<LegalResourcePoolVo> pageList = legalResourcePoolDao.getPageList(legalResourcePoolQuery, pageBounds);
        if (!CollectionUtils.isEmpty(pageList)) {
            // 替换用户输入的值
            pageList.forEach(legalResourcePoolVo -> legalResourcePoolVo.copyAttribute());
        }
        return pageList;
    }


    @Override
    public List<LegalResourcePoolVo> findLegalResourcePoolVoList(LegalResourcePoolQuery legalResourcePoolQuery) {
        List<LegalResourcePoolVo> pageList = legalResourcePoolDao.findLegalResourcePoolVoList(legalResourcePoolQuery);
        if (!CollectionUtils.isEmpty(pageList)) {
            // 替换用户输入的值
            pageList.forEach(legalResourcePoolVo -> legalResourcePoolVo.copyAttribute());
        }
        return pageList;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> insert(LegalResourcePool legalResourcePool) {
        LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
        if (null != legalResourcePoolVo) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("legalresourcepool.macIsExist"));
        }
        legalResourcePool.setModifyTime(new Date());
        legalResourcePool.setCreateTime(new Date());
        legalResourcePoolDao.insert(legalResourcePool);
        LogContent data = new LogContent();
        data.setId(legalResourcePool.getId() != null ? String.valueOf(legalResourcePool.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(LegalResourcePool legalResourcePool) {
        LegalResourcePoolVo LegalResourcePoolVo = legalResourcePoolDao.findLegalResourcePoolIdsByMacAndNotId(legalResourcePool.getMac(), legalResourcePool.getId());
        if (null != LegalResourcePoolVo) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("legalresourcepool.macIsExist"));
        }
        legalResourcePool.setModifyTime(new Date());
        // 更新数据
        legalResourcePoolDao.updateByPrimaryKey(legalResourcePool);
        LogContent data = new LogContent();
        data.setId(legalResourcePool.getId() != null ? String.valueOf(legalResourcePool.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 详情
     *
     * @param id
     * @return
     */
    @Override
    public LegalResourcePoolVo queryDataById(Integer id) {
        return legalResourcePoolDao.queryDataById(id);
    }


    @Override
    public Result<?> checkParam(LegalResourcePool legalResourcePool) {
        if (StringUtils.isBlank(legalResourcePool.getMac())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("legalresourcepool.macIsEmpty"));
        }
        if (null == legalResourcePool.getLegalityStatus()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("legalresourcepool.legalityStatusIsEmpty"));
        }
        if (!CheckUtil.checkMAC(legalResourcePool.getMac())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("legalresourcepool.macFormatIncorrect"));
        }
        if (StringUtils.isNotBlank(legalResourcePool.getIp())) {
            if (!IPPoolUtil.isIp(legalResourcePool.getIp())) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("phytopo.correctIp"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(String idsStr) {
        List<Integer> idsList = Arrays.asList(idsStr.split(",")).stream().map(id -> Integer.parseInt(id)).collect(Collectors.toList());
        int groupSize = 1000; // 每个组的最大大小1000
        List<List<Integer>> idsGroups = new ArrayList<>();
        if (idsList.size() > groupSize) {
            for (int i = 0; i < idsList.size(); i += groupSize) {
                List<Integer> group = idsList.stream()
                        .skip(i)
                        .limit(groupSize)
                        .collect(Collectors.toList());
                idsGroups.add(group);
            }
            for (List<Integer> ids : idsGroups) {
                legalResourcePoolDao.deleteByIds(ids);
            }
        } else {
            legalResourcePoolDao.deleteByIds(idsList);
        }
        LogContent data = new LogContent();
        data.setId(idsStr);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 获取非法接入告警开关状态
     *
     * @return
     */
    @Override
    public CodeTable getIllegalAccessAlarmSwitch() {
        return legalResourcePoolDao.getDefDictConfigByKey("ILLEGAL_ACCESSS_ALARM_SWITCH");
    }

    /**
     * 修改非法接入告警开关状态
     *
     * @param id
     * @param status
     * @return
     */
    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> updateIllegalAccessAlarmSwitch(Integer id, Integer status) {
        // 更新数据
        legalResourcePoolDao.updateIllegalAccessAlarmSwitch(id, status);
        LogContent data = new LogContent();
        if (null != status) {
            data.setName(0 == status ? localeMessage.getMessage("legalresourcepool.illegalAccessAlarmSwitchClose") : localeMessage.getMessage("legalresourcepool.illegalAccessAlarmSwitchOpen"));
        }
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    private boolean exec = false;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public synchronized Result<?> updateResourcePool(Boolean isGenerateAlarm) throws JsonProcessingException {
        if (!exec) {
            exec = true;
            try {
                //查询是否在更新中
                SysDataTable legalResourcePoolUpdateStatus = legalResourcePoolDao.getSysDataTableByKey("legalResourcePool");
                //合法资源池更新状态1正在更新，0待更新，当没有正在更新时才进行更新执行，
                if (null != legalResourcePoolUpdateStatus) {
                    if (("0").equals(legalResourcePoolUpdateStatus.getValue())) {
                        String nowTime = DateUtil.formatTime(new Date(), DateUtil.YYYYMMDDHHMMSS);
                        //更新过程中把状态设置成1，防止线程更新形成重复数据，更新完成后把状态设置成待更新状态0
                        Integer status = legalResourcePoolDao.updateLegalResourcePoolUpdateStatus(legalResourcePoolUpdateStatus.getId(), 1, nowTime);
                        if (1 == status) {
                            //所有合法资源池数据
                            List<LegalResourcePool> legalResourcePools = legalResourcePoolDao.findLegalResourcePool();
                            Map<String, LegalResourcePool> allLegalResourcePoolsMap = new HashMap<>();
                            if (!CollectionUtils.isEmpty(legalResourcePools)) {
                                for (LegalResourcePool legalResourcePool : legalResourcePools) {
                                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                                }
                            }
                            //网络邻居mac数据
                            List<Map<String, Object>> resourcePoolNetworkNeighborList = legalResourcePoolDao.resourcePoolNetworkNeighbor();
                            Map<String, List<Map<String, Object>>> localMacResourcePoolNetworkNeighborMap = new HashMap<>();
                            Map<String, List<Map<String, Object>>> toMacResourcePoolNetworkNeighborMap = new HashMap<>();
                            if (!CollectionUtils.isEmpty(resourcePoolNetworkNeighborList)) {
                                for (Map<String, Object> resourcePoolNetworkNeighbor : resourcePoolNetworkNeighborList) {
                                    //本端mac
                                    if (null != localMacResourcePoolNetworkNeighborMap.get(String.valueOf(resourcePoolNetworkNeighbor.get("ifMac")))) {
                                        localMacResourcePoolNetworkNeighborMap.get(String.valueOf(resourcePoolNetworkNeighbor.get("ifMac"))).add(resourcePoolNetworkNeighbor);
                                    } else {
                                        if (null != resourcePoolNetworkNeighbor.get("ifMac")) {
                                            List<Map<String, Object>> localMacResourcePoolNetworkNeighborList = new ArrayList<>();
                                            localMacResourcePoolNetworkNeighborList.add(resourcePoolNetworkNeighbor);
                                            localMacResourcePoolNetworkNeighborMap.put(String.valueOf(resourcePoolNetworkNeighbor.get("ifMac")), localMacResourcePoolNetworkNeighborList);
                                        }
                                    }
                                    //对端mac
                                    if (null != toMacResourcePoolNetworkNeighborMap.get(String.valueOf(resourcePoolNetworkNeighbor.get("toIfMac")))) {
                                        toMacResourcePoolNetworkNeighborMap.get(String.valueOf(resourcePoolNetworkNeighbor.get("toIfMac"))).add(resourcePoolNetworkNeighbor);
                                    } else {
                                        if (null != resourcePoolNetworkNeighbor.get("toIfMac")) {
                                            List<Map<String, Object>> toMacResourcePoolNetworkNeighborList = new ArrayList<>();
                                            toMacResourcePoolNetworkNeighborList.add(resourcePoolNetworkNeighbor);
                                            toMacResourcePoolNetworkNeighborMap.put(String.valueOf(resourcePoolNetworkNeighbor.get("toIfMac")), toMacResourcePoolNetworkNeighborList);
                                        }
                                    }
                                }
                            }

                            //接口信息mac数据
                            /*List<IllegalAlarmDevPortInfo> resourcePoolQueryPortsList = legalResourcePoolDao.resourcePoolQueryPorts();*/
                            //mac信息表数据
                            List<Map<String, Object>> resourcePoolQueryMacList = legalResourcePoolDao.resourcePoolQueryMac();
                            //Arp的mac表数据
                            List<Map<String, Object>> resourcePoolQueryArpList = legalResourcePoolDao.resourcePoolQueryArp();

                            List<Map<String, Object>> snmpDevPortList = legalResourcePoolDao.resourcePoolQuerySnmpDevPortMac();

                            List<String> sendKafkaData = new ArrayList<>();
                            //1开启非法告警开关
                            //优先级：设备管理网络邻居对端-》设备管理网络邻居本端-》设备管理接口信息-》mac表-》Arp
                            if (isGenerateAlarm) {
                                //优先级：设备管理网络邻居对端-》设备管理网络邻居本端-》设备管理接口信息-》mac表-》Arp
							/*
							1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
							2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
							*/
                                handleSwitchOnResourcePoolNetworkNeighborMac(allLegalResourcePoolsMap, localMacResourcePoolNetworkNeighborMap, toMacResourcePoolNetworkNeighborMap, sendKafkaData);
							/*
							3mac信息表数据
							4Arp的mac表数据
							*/
                                handleResourcePoolOtherMac(allLegalResourcePoolsMap, resourcePoolQueryMacList, resourcePoolQueryArpList, 1, snmpDevPortList, sendKafkaData);
                                if (!CollectionUtils.isEmpty(sendKafkaData)) {
                                    for (String sendKafkaDataStr : sendKafkaData) {
                                        kafkaTemplate.send(topic, 0, null, sendKafkaDataStr);
                                    }
                                }
                            } else {
                                //优先级：设备管理网络邻居对端-》设备管理网络邻居本端-》设备管理接口信息-》mac表-》Arp
							/*
							1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
							2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
							*/
                                handleSwitchOffResourcePoolNetworkNeighborMac(allLegalResourcePoolsMap, localMacResourcePoolNetworkNeighborMap, toMacResourcePoolNetworkNeighborMap);
							/*
							3mac信息表数据
							4Arp的mac表数据
							*/
                                handleResourcePoolOtherMac(allLegalResourcePoolsMap, resourcePoolQueryMacList, resourcePoolQueryArpList, 0, snmpDevPortList, sendKafkaData);
                            }
                            String setUpdateTime = DateUtil.formatTime(new Date(), DateUtil.YYYYMMDDHHMMSS);
                            legalResourcePoolDao.updateLegalResourcePoolUpdateStatus(legalResourcePoolUpdateStatus.getId(), 0, setUpdateTime);
                        }
                    }
                }
            } catch (Exception e) {
                e.printStackTrace();
                logger.error("update update  Error={}", e.getMessage());
                return new Result<>(MessageEnum.FAIL, e.getMessage());
            } finally {
                exec = false;
            }
        }
        LogContent data = new LogContent();
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void scheduleUpdateResourcePool() throws JsonProcessingException {
        this.updateResourcePool(true);
    }

    /**
     * 1设备管理接口信息
     * 2mac信息表数据
     * 3Arp的mac表数据
     *
     * @param allLegalResourcePoolsMap
     * @param
     * @param resourcePoolQueryMacList
     * @param resourcePoolQueryArpList
     * @param legalityStatus           0合法，1非法
     */
    private void handleResourcePoolOtherMac(Map<String, LegalResourcePool> allLegalResourcePoolsMap, List<Map<String, Object>> resourcePoolQueryMacList, List<Map<String, Object>> resourcePoolQueryArpList, Integer legalityStatus, List<Map<String, Object>> snmpDevPortList, List<String> sendKafkaData) throws JsonProcessingException {
        //2Arp的mac表数据   当设备管理-》接口信息-》ARP-》通过非法mac匹配MAC时，俩个拓扑点，找到设备名称和ip做为左拓扑点显示，自身拓扑点ip是非法mac这条数据的ip,没有设备名称
        if (!CollectionUtils.isEmpty(resourcePoolQueryArpList)) {
            for (Map<String, Object> resourcePoolQueryArp : resourcePoolQueryArpList) {
                if (null == allLegalResourcePoolsMap.get(String.valueOf(resourcePoolQueryArp.get("ifMac")))) {
                    LegalResourcePool legalResourcePool = new LegalResourcePool();
                    legalResourcePool.setCreateTime(new Date());
                    legalResourcePool.setModifyTime(new Date());
                    legalResourcePool.setDeviceId(null != resourcePoolQueryArp.get("deviceId") ? Integer.parseInt(String.valueOf(resourcePoolQueryArp.get("deviceId"))) : null);
                    if (null != resourcePoolQueryArp.get("ifIp") && !("null").equals(String.valueOf(resourcePoolQueryArp.get("ifIp")))) {
                        legalResourcePool.setIp(String.valueOf(resourcePoolQueryArp.get("ifIp")));

                        // 保存用户输入的数据
                        legalResourcePool.copyAttributeToShow();
                        legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
                    }
                    legalResourcePool.setMac(String.valueOf(resourcePoolQueryArp.get("ifMac")));
                    legalResourcePool.setLegalityStatus(legalityStatus);
                    LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                    if (null != legalResourcePoolVo) {
                        allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                        continue;
                    }
                    legalResourcePoolDao.insert(legalResourcePool);
                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                    if (1 == legalityStatus) {
                        //保存自生拓扑点
                        LegalResourcePoolAccessDevices selfLegalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                        selfLegalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                        selfLegalResourcePoolAccessDevices.setDeviceId(legalResourcePool.getDeviceId());
                        selfLegalResourcePoolAccessDevices.setDeviceName(legalResourcePool.getDeviceName());
                        selfLegalResourcePoolAccessDevices.setIp(legalResourcePool.getIp());
                        selfLegalResourcePoolAccessDevices.setMac(legalResourcePool.getMac());
                        selfLegalResourcePoolAccessDevices.setDirection(-1);
                        selfLegalResourcePoolAccessDevices.setCreateTime(new Date());
                        legalResourcePoolDao.insertLegalResourcePoolAccessDevices(selfLegalResourcePoolAccessDevices);

                        IllegalAlarmData illegalAlarmData = new IllegalAlarmData();
                        //保存告警拓扑左边拓扑
                        LegalResourcePoolAccessDevices legalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                        legalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                        String aliasDeviceName = "--";
                        boolean isExistAliasDeviceName = false;
                        if (null != resourcePoolQueryArp.get("aliasDeviceName") && !("null").equals(String.valueOf(resourcePoolQueryArp.get("aliasDeviceName")))) {
//							aliasDeviceName = "("+String.valueOf(resourcePoolQueryArp.get("aliasDeviceName"))+")";
                            aliasDeviceName = String.valueOf(resourcePoolQueryArp.get("aliasDeviceName"));
                            isExistAliasDeviceName = true;
                        }
                        if (null != resourcePoolQueryArp.get("deviceName") && !("null").equals(String.valueOf(resourcePoolQueryArp.get("deviceName")))) {
//							legalResourcePoolAccessDevices.setDeviceName(String.valueOf(resourcePoolQueryArp.get("deviceName"))+aliasDeviceName);
                            legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(" + String.valueOf(resourcePoolQueryArp.get("deviceName")) + ")");
                        } else {
                            if (isExistAliasDeviceName) {
//								legalResourcePoolAccessDevices.setDeviceName("--"+aliasDeviceName);
                                legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(--)");
                            }
                        }
                        if (null != resourcePoolQueryArp.get("deviceIp") && !("null").equals(String.valueOf(resourcePoolQueryArp.get("deviceIp")))) {
                            legalResourcePoolAccessDevices.setIp(String.valueOf(resourcePoolQueryArp.get("deviceIp")));
                        }
                        legalResourcePoolAccessDevices.setDirection(0);
                        legalResourcePoolAccessDevices.setCreateTime(new Date());
                        legalResourcePoolAccessDevices.setPortName(null != resourcePoolQueryArp.get("ifName") ? String.valueOf(resourcePoolQueryArp.get("ifName")) : null);
                        illegalAlarmData.setLeftDeviceIp(legalResourcePoolAccessDevices.getIp());
                        illegalAlarmData.setLeftDeviceName(legalResourcePoolAccessDevices.getDeviceName());
                        illegalAlarmData.setLeftDevicePort(legalResourcePoolAccessDevices.getPortName());
                        legalResourcePoolDao.insertLegalResourcePoolAccessDevices(legalResourcePoolAccessDevices);

                        illegalAlarmData.setErrorDeviceIp(legalResourcePool.getIp());
                        illegalAlarmData.setErrorDeviceMac(legalResourcePool.getMac());
                        illegalAlarmData.setErrorDeviceName(legalResourcePool.getDeviceName());
                        // 创建ObjectMapper对象
                        ObjectMapper objectMapper = new ObjectMapper();
                        // 将对象转换为JSON字符串
                        illegalAlarmData.setReportTime(DateUtil.getDatelineLong());
                        illegalAlarmData.setLegalResourcePoolId(legalResourcePool.getId());
                        String jsonString = objectMapper.writeValueAsString(illegalAlarmData);

                        /*kafkaTemplate.send(topic,jsonString);*/
//						try {
//							Thread.sleep(10 * 1000);
//						} catch (InterruptedException e1) {
//
//						}
//						kafkaTemplate.send(topic, 0,null, jsonString);
                        sendKafkaData.add(jsonString);
                    }
                }
            }
        }

        //3mac信息表数据  当设备管理-》接口信息-》MAC-》通过非法mac匹配MAC时，俩个拓扑点，找到设备名称和ip做为左拓扑点显示，自身拓扑点只展示mac，没有ip和设备名称
        if (!CollectionUtils.isEmpty(resourcePoolQueryMacList)) {
            for (Map<String, Object> resourcePoolQueryMac : resourcePoolQueryMacList) {
                if (null == allLegalResourcePoolsMap.get(String.valueOf(resourcePoolQueryMac.get("ifMac")))) {
                    LegalResourcePool legalResourcePool = new LegalResourcePool();
                    legalResourcePool.setCreateTime(new Date());
                    legalResourcePool.setModifyTime(new Date());
                    legalResourcePool.setMac(String.valueOf(resourcePoolQueryMac.get("ifMac")));
                    legalResourcePool.setLegalityStatus(legalityStatus);
                    LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                    if (null != legalResourcePoolVo) {
                        allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                        continue;
                    }
                    legalResourcePoolDao.insert(legalResourcePool);
                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                    if (1 == legalityStatus) {
                        //保存自身节点拓扑点
                        LegalResourcePoolAccessDevices selfLegalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                        selfLegalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                        selfLegalResourcePoolAccessDevices.setDeviceId(legalResourcePool.getDeviceId());
                        selfLegalResourcePoolAccessDevices.setDeviceName(legalResourcePool.getDeviceName());
                        selfLegalResourcePoolAccessDevices.setIp(legalResourcePool.getIp());
                        selfLegalResourcePoolAccessDevices.setMac(legalResourcePool.getMac());
                        selfLegalResourcePoolAccessDevices.setDirection(-1);
                        selfLegalResourcePoolAccessDevices.setCreateTime(new Date());
                        legalResourcePoolDao.insertLegalResourcePoolAccessDevices(selfLegalResourcePoolAccessDevices);

                        IllegalAlarmData illegalAlarmData = new IllegalAlarmData();
                        //保存告警拓扑左边拓扑
                        LegalResourcePoolAccessDevices legalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                        legalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                        String aliasDeviceName = "--";
                        boolean isExistAliasDeviceName = false;
                        if (null != resourcePoolQueryMac.get("aliasDeviceName") && !("null").equals(String.valueOf(resourcePoolQueryMac.get("aliasDeviceName")))) {
//							aliasDeviceName = "("+String.valueOf(resourcePoolQueryMac.get("aliasDeviceName"))+")";
                            aliasDeviceName = String.valueOf(resourcePoolQueryMac.get("aliasDeviceName"));
                            isExistAliasDeviceName = true;
                        }
                        if (null != resourcePoolQueryMac.get("deviceName") && !("null").equals(String.valueOf(resourcePoolQueryMac.get("deviceName")))) {
//							legalResourcePoolAccessDevices.setDeviceName(String.valueOf(resourcePoolQueryMac.get("deviceName"))+aliasDeviceName);
                            legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(" + String.valueOf(resourcePoolQueryMac.get("deviceName")) + ")");
                        } else {
                            if (isExistAliasDeviceName) {
//								legalResourcePoolAccessDevices.setDeviceName("--"+aliasDeviceName);
                                legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(--)");
                            }
                        }
                        if (null != resourcePoolQueryMac.get("deviceIp") && !("null").equals(String.valueOf(resourcePoolQueryMac.get("deviceIp")))) {
                            legalResourcePoolAccessDevices.setIp(String.valueOf(resourcePoolQueryMac.get("deviceIp")));
                        }
                        legalResourcePoolAccessDevices.setDirection(0);
                        legalResourcePoolAccessDevices.setCreateTime(new Date());
//						legalResourcePoolAccessDevices.setPortName(snmpDevPortVo.getIfName());
                        illegalAlarmData.setLeftDeviceIp(legalResourcePoolAccessDevices.getIp());
                        illegalAlarmData.setLeftDeviceName(legalResourcePoolAccessDevices.getDeviceName());
                        /*illegalAlarmData.setRightDevicePort(snmpDevPortVo.getIfName());*/
                        legalResourcePoolDao.insertLegalResourcePoolAccessDevices(legalResourcePoolAccessDevices);


                        illegalAlarmData.setErrorDeviceIp(legalResourcePool.getIp());
                        illegalAlarmData.setErrorDeviceMac(legalResourcePool.getMac());
                        illegalAlarmData.setErrorDeviceName(legalResourcePool.getDeviceName());
                        // 创建ObjectMapper对象
                        ObjectMapper objectMapper = new ObjectMapper();
                        // 将对象转换为JSON字符串
                        illegalAlarmData.setReportTime(DateUtil.getDatelineLong());
                        illegalAlarmData.setLegalResourcePoolId(legalResourcePool.getId());
                        String jsonString = objectMapper.writeValueAsString(illegalAlarmData);
                        /*kafkaTemplate.send(topic,jsonString);*/
//						try {
//							Thread.sleep(10 * 1000);
//						} catch (InterruptedException e1) {
//
//						}
//						kafkaTemplate.send(topic, 0,null, jsonString);
                        sendKafkaData.add(jsonString);
                    }
                }
            }
        }
        //处理snmp_dev_port ,端口的mac不需要产生告警，只需要纳入资源池
        if (!CollectionUtils.isEmpty(snmpDevPortList)) {
            for (Map<String, Object> snmpDevPort : snmpDevPortList) {
                if (null == allLegalResourcePoolsMap.get(String.valueOf(snmpDevPort.get("ifMac")))) {
                    LegalResourcePool legalResourcePool = new LegalResourcePool();
                    legalResourcePool.setCreateTime(new Date());
                    legalResourcePool.setModifyTime(new Date());
                    legalResourcePool.setDeviceId(null != snmpDevPort.get("deviceId") ? Integer.parseInt(String.valueOf(snmpDevPort.get("deviceId"))) : null);
                    if (null != snmpDevPort.get("ifIp") && !("null").equals(String.valueOf(snmpDevPort.get("ifIp")))) {
                        legalResourcePool.setIp(String.valueOf(snmpDevPort.get("ifIp")));

                        // 保存用户输入的数据
                        legalResourcePool.copyAttributeToShow();
                        legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
                    }
                    legalResourcePool.setMac(String.valueOf(snmpDevPort.get("ifMac")));
                    legalResourcePool.setLegalityStatus(legalityStatus);
                    LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                    if (null != legalResourcePoolVo) {
                        allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                        continue;
                    }
                    legalResourcePoolDao.insert(legalResourcePool);
                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                }
            }
        }
    }

    /**
     * 1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
     * 2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
     *
     * @param allLegalResourcePoolsMap
     * @param localMacResourcePoolNetworkNeighborMap
     * @param toMacResourcePoolNetworkNeighborMap
     */
    private void handleSwitchOnResourcePoolNetworkNeighborMac(Map<String, LegalResourcePool> allLegalResourcePoolsMap, Map<String, List<Map<String, Object>>> localMacResourcePoolNetworkNeighborMap, Map<String, List<Map<String, Object>>> toMacResourcePoolNetworkNeighborMap, List<String> sendKafkaData) throws JsonProcessingException {
        //1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
        for (Map.Entry<String, List<Map<String, Object>>> entry : toMacResourcePoolNetworkNeighborMap.entrySet()) {
            if (null == allLegalResourcePoolsMap.get(String.valueOf(entry.getValue().get(0).get("toIfMac")))) {
                IllegalAlarmData illegalAlarmData = new IllegalAlarmData();
                LegalResourcePool legalResourcePool = new LegalResourcePool();
                legalResourcePool.setCreateTime(new Date());
                legalResourcePool.setModifyTime(new Date());
                legalResourcePool.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("toDeviceId"))));
                if (null != entry.getValue().get(0).get("toGatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")))) {
                    legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")));
                }
                if (null != entry.getValue().get(0).get("toDeviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toDeviceIp")))) {
                    legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("toDeviceIp")));
                    // 保存用户输入的数据
                    legalResourcePool.copyAttributeToShow();
                    legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
                }
                legalResourcePool.setMac(String.valueOf(entry.getValue().get(0).get("toIfMac")));
                legalResourcePool.setLegalityStatus(1);
                illegalAlarmData.setErrorDeviceIp(legalResourcePool.getIp());
                illegalAlarmData.setErrorDeviceMac(legalResourcePool.getMac());
                illegalAlarmData.setErrorDeviceName(legalResourcePool.getDeviceName());
                LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                if (null != legalResourcePoolVo) {
                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                    continue;
                }
                legalResourcePoolDao.insert(legalResourcePool);
                //保存自生拓扑点
                LegalResourcePoolAccessDevices selfLegalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                selfLegalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                selfLegalResourcePoolAccessDevices.setDeviceId(legalResourcePool.getDeviceId());
                selfLegalResourcePoolAccessDevices.setDeviceName(legalResourcePool.getDeviceName());
                selfLegalResourcePoolAccessDevices.setIp(legalResourcePool.getIp());
                selfLegalResourcePoolAccessDevices.setMac(legalResourcePool.getMac());
                selfLegalResourcePoolAccessDevices.setDirection(-1);
                selfLegalResourcePoolAccessDevices.setCreateTime(new Date());
                legalResourcePoolDao.insertLegalResourcePoolAccessDevices(selfLegalResourcePoolAccessDevices);
                //告警拓扑左边拓扑
                LegalResourcePoolAccessDevices legalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                legalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                legalResourcePoolAccessDevices.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("deviceId"))));
				/*legalResourcePoolAccessDevices.setDeviceName(null != entry.getValue().get(0).get("gatherDeviceName")? String.valueOf(entry.getValue().get(0).get("gatherDeviceName")):"");
				legalResourcePoolAccessDevices.setIp(null != entry.getValue().get(0).get("deviceIp") ? String.valueOf(entry.getValue().get(0).get("deviceIp")):"");*/
                //别名
                String aliasDeviceName = "--";
                boolean isExistAliasDeviceName = false;
                if (null != entry.getValue().get(0).get("aliasDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("aliasDeviceName")))) {
//					aliasDeviceName = "("+String.valueOf(entry.getValue().get(0).get("aliasDeviceName"))+")";
                    aliasDeviceName = String.valueOf(entry.getValue().get(0).get("aliasDeviceName"));
                    isExistAliasDeviceName = true;
                }
                //设备名称
                if (null != entry.getValue().get(0).get("gatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")))) {
//					legalResourcePoolAccessDevices.setDeviceName(String.valueOf(entry.getValue().get(0).get("gatherDeviceName"))+aliasDeviceName);
                    legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(" + String.valueOf(entry.getValue().get(0).get("gatherDeviceName")) + ")");
                } else {
                    if (isExistAliasDeviceName) {
//						legalResourcePoolAccessDevices.setDeviceName("--"+aliasDeviceName);
                        legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(--)");
                    }
                }
                if (null != entry.getValue().get(0).get("deviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("deviceIp")))) {
                    legalResourcePoolAccessDevices.setIp(String.valueOf(entry.getValue().get(0).get("deviceIp")));
                }

                legalResourcePoolAccessDevices.setMac(String.valueOf(entry.getValue().get(0).get("ifMac")));
                legalResourcePoolAccessDevices.setPortName(String.valueOf(entry.getValue().get(0).get("ifName")));
                legalResourcePoolAccessDevices.setDirection(0);
                legalResourcePoolAccessDevices.setCreateTime(new Date());
                illegalAlarmData.setLeftDeviceIp(legalResourcePoolAccessDevices.getIp());
                illegalAlarmData.setLeftDeviceName(legalResourcePoolAccessDevices.getDeviceName());
                illegalAlarmData.setLeftDevicePort(legalResourcePoolAccessDevices.getPortName());
                legalResourcePoolDao.insertLegalResourcePoolAccessDevices(legalResourcePoolAccessDevices);
                if (entry.getValue().size() > 1) {
                    //告警拓扑右边拓扑
                    LegalResourcePoolAccessDevices legalResourcePoolAccessDevicesTwo = new LegalResourcePoolAccessDevices();
                    legalResourcePoolAccessDevicesTwo.setLegalResourcePoolId(legalResourcePool.getId());
                    legalResourcePoolAccessDevicesTwo.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(1).get("deviceId"))));
					/*legalResourcePoolAccessDevicesTwo.setDeviceName(null != entry.getValue().get(1).get("gatherDeviceName")?String.valueOf(entry.getValue().get(1).get("gatherDeviceName")):"");
					legalResourcePoolAccessDevicesTwo.setIp(null != entry.getValue().get(1).get("deviceIp") ? String.valueOf(entry.getValue().get(1).get("deviceIp")):"");*/

                    //别名
                    String aliasDeviceNameTwo = "--";
                    boolean isExistAliasDeviceNameTwo = false;
                    if (null != entry.getValue().get(1).get("aliasDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(1).get("aliasDeviceName")))) {
//						aliasDeviceNameTwo = "("+String.valueOf(entry.getValue().get(1).get("aliasDeviceName"))+")";
                        aliasDeviceNameTwo = String.valueOf(entry.getValue().get(1).get("aliasDeviceName"));
                        isExistAliasDeviceNameTwo = true;
                    }
                    //设备名称
                    if (null != entry.getValue().get(1).get("gatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(1).get("gatherDeviceName")))) {
//						legalResourcePoolAccessDevicesTwo.setDeviceName(String.valueOf(entry.getValue().get(1).get("gatherDeviceName"))+aliasDeviceNameTwo);
                        legalResourcePoolAccessDevicesTwo.setDeviceName(aliasDeviceNameTwo + "(" + String.valueOf(entry.getValue().get(1).get("gatherDeviceName")) + ")");
                    } else {
                        if (isExistAliasDeviceNameTwo) {
//							legalResourcePoolAccessDevicesTwo.setDeviceName("--"+aliasDeviceNameTwo);
                            legalResourcePoolAccessDevicesTwo.setDeviceName(aliasDeviceNameTwo + "(--)");
                        }
                    }
                    if (null != entry.getValue().get(1).get("deviceIp") && !("null").equals(String.valueOf(entry.getValue().get(1).get("deviceIp")))) {
                        legalResourcePoolAccessDevicesTwo.setIp(String.valueOf(entry.getValue().get(1).get("deviceIp")));
                    }

                    legalResourcePoolAccessDevicesTwo.setMac(String.valueOf(entry.getValue().get(1).get("ifMac")));
                    legalResourcePoolAccessDevicesTwo.setPortName(String.valueOf(entry.getValue().get(1).get("ifName")));
                    legalResourcePoolAccessDevicesTwo.setDirection(1);
                    legalResourcePoolAccessDevicesTwo.setCreateTime(new Date());
                    illegalAlarmData.setRightDeviceIp(legalResourcePoolAccessDevicesTwo.getIp());
                    illegalAlarmData.setRightDeviceName(legalResourcePoolAccessDevicesTwo.getDeviceName());
                    illegalAlarmData.setRightDevicePort(legalResourcePoolAccessDevicesTwo.getPortName());
                    legalResourcePoolDao.insertLegalResourcePoolAccessDevices(legalResourcePoolAccessDevicesTwo);
                }
                //把新添加的mac添加到资源池中
                allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                // 创建ObjectMapper对象
                ObjectMapper objectMapper = new ObjectMapper();
                // 将对象转换为JSON字符串
                illegalAlarmData.setReportTime(DateUtil.getDatelineLong());
                illegalAlarmData.setLegalResourcePoolId(legalResourcePool.getId());
                String jsonString = objectMapper.writeValueAsString(illegalAlarmData);
                /*kafkaTemplate.send(topic,jsonString);*/
//				try {
//					Thread.sleep(10 * 1000);
//				} catch (InterruptedException e1) {
//
//				}
                sendKafkaData.add(jsonString);
//				kafkaTemplate.send(topic, 0,null, jsonString);
            }
        }
        //2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
        for (Map.Entry<String, List<Map<String, Object>>> entry : localMacResourcePoolNetworkNeighborMap.entrySet()) {
            if (null == allLegalResourcePoolsMap.get(String.valueOf(entry.getValue().get(0).get("ifMac")))) {
                IllegalAlarmData illegalAlarmData = new IllegalAlarmData();
                LegalResourcePool legalResourcePool = new LegalResourcePool();
                legalResourcePool.setCreateTime(new Date());
                legalResourcePool.setModifyTime(new Date());
                legalResourcePool.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("deviceId"))));
				/*legalResourcePool.setDeviceName(null != entry.getValue().get(0).get("gatherDeviceName")?String.valueOf(entry.getValue().get(0).get("gatherDeviceName")):"");
				legalResourcePool.setIp(null !=entry.getValue().get(0).get("deviceIp") ? String.valueOf(entry.getValue().get(0).get("deviceIp")):"");*/
                if (null != entry.getValue().get(0).get("gatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")))) {
                    legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")));
                }
                if (null != entry.getValue().get(0).get("deviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("deviceIp")))) {
                    legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("deviceIp")));
                    // 保存用户输入的数据
                    legalResourcePool.copyAttributeToShow();
                    legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
                }
                legalResourcePool.setMac(String.valueOf(entry.getValue().get(0).get("ifMac")));
                legalResourcePool.setLegalityStatus(1);
                illegalAlarmData.setErrorDeviceIp(legalResourcePool.getIp());
                illegalAlarmData.setErrorDeviceMac(legalResourcePool.getMac());
                illegalAlarmData.setErrorDeviceName(legalResourcePool.getDeviceName());
                LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                if (null != legalResourcePoolVo) {
                    allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                    continue;
                }
                legalResourcePoolDao.insert(legalResourcePool);
                //保存自生拓扑点
                LegalResourcePoolAccessDevices selfLegalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                selfLegalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                selfLegalResourcePoolAccessDevices.setDeviceId(legalResourcePool.getDeviceId());
                selfLegalResourcePoolAccessDevices.setDeviceName(legalResourcePool.getDeviceName());
                selfLegalResourcePoolAccessDevices.setIp(legalResourcePool.getIp());
                selfLegalResourcePoolAccessDevices.setMac(legalResourcePool.getMac());
                selfLegalResourcePoolAccessDevices.setDirection(-1);
                selfLegalResourcePoolAccessDevices.setCreateTime(new Date());
                legalResourcePoolDao.insertLegalResourcePoolAccessDevices(selfLegalResourcePoolAccessDevices);
                //告警拓扑左边拓扑
                LegalResourcePoolAccessDevices legalResourcePoolAccessDevices = new LegalResourcePoolAccessDevices();
                legalResourcePoolAccessDevices.setLegalResourcePoolId(legalResourcePool.getId());
                legalResourcePoolAccessDevices.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("toDeviceId"))));
				/*legalResourcePoolAccessDevices.setDeviceName(null !=entry.getValue().get(0).get("toGatherDeviceName")?String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")):"");
				legalResourcePoolAccessDevices.setIp(null !=entry.getValue().get(0).get("toDeviceIp") ? String.valueOf(entry.getValue().get(0).get("toDeviceIp")):"");*/
                //别名
                String aliasDeviceName = "--";
                boolean isExistAliasDeviceName = false;
                if (null != entry.getValue().get(0).get("toDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toDeviceName")))) {
//					aliasDeviceName = "("+String.valueOf(entry.getValue().get(0).get("toDeviceName"))+")";
                    aliasDeviceName = String.valueOf(entry.getValue().get(0).get("toDeviceName"));
                    isExistAliasDeviceName = true;
                }
                //设备名称
                if (null != entry.getValue().get(0).get("toGatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")))) {
//					legalResourcePoolAccessDevices.setDeviceName(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName"))+aliasDeviceName);
                    legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(" + String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")) + ")");
                } else {
                    if (isExistAliasDeviceName) {
//						legalResourcePoolAccessDevices.setDeviceName("--"+aliasDeviceName);
                        legalResourcePoolAccessDevices.setDeviceName(aliasDeviceName + "(--)");
                    }
                }
                if (null != entry.getValue().get(0).get("toDeviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toDeviceIp")))) {
                    legalResourcePoolAccessDevices.setIp(String.valueOf(entry.getValue().get(0).get("toDeviceIp")));
                }
                legalResourcePoolAccessDevices.setMac(String.valueOf(entry.getValue().get(0).get("toIfMac")));
                legalResourcePoolAccessDevices.setPortName(String.valueOf(entry.getValue().get(0).get("toIfName")));
                legalResourcePoolAccessDevices.setDirection(1);
                legalResourcePoolAccessDevices.setCreateTime(new Date());
                illegalAlarmData.setRightDeviceIp(legalResourcePoolAccessDevices.getIp());
                illegalAlarmData.setRightDeviceName(legalResourcePoolAccessDevices.getDeviceName());
                illegalAlarmData.setRightDevicePort(legalResourcePoolAccessDevices.getPortName());
                legalResourcePoolDao.insertLegalResourcePoolAccessDevices(legalResourcePoolAccessDevices);
                //把新添加的mac添加到资源池中
                allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
                // 创建ObjectMapper对象
                ObjectMapper objectMapper = new ObjectMapper();
                // 将对象转换为JSON字符串
                illegalAlarmData.setReportTime(DateUtil.getDatelineLong());
                illegalAlarmData.setLegalResourcePoolId(legalResourcePool.getId());
                String jsonString = objectMapper.writeValueAsString(illegalAlarmData);
                /*kafkaTemplate.send(topic,jsonString);*/
//				try {
//					Thread.sleep(10 * 1000);
//				} catch (InterruptedException e1) {
//
//				}
//				kafkaTemplate.send(topic, 0,null, jsonString);
                sendKafkaData.add(jsonString);
            }
        }
    }


    /**
     * 1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
     * 2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
     *
     * @param allLegalResourcePoolsMap
     * @param localMacResourcePoolNetworkNeighborMap
     * @param toMacResourcePoolNetworkNeighborMap
     */
    private void handleSwitchOffResourcePoolNetworkNeighborMac(Map<String, LegalResourcePool> allLegalResourcePoolsMap, Map<String, List<Map<String, Object>>> localMacResourcePoolNetworkNeighborMap, Map<String, List<Map<String, Object>>> toMacResourcePoolNetworkNeighborMap) {
        //1设备管理网络邻居对端：通过非法mac匹配对端mac找到本端设备ip和设备名称可能有多个，只找俩个，因此拼接告警拓扑图有俩个或三个节点
        for (Map.Entry<String, List<Map<String, Object>>> entry : toMacResourcePoolNetworkNeighborMap.entrySet()) {
            if (null == allLegalResourcePoolsMap.get(String.valueOf(entry.getValue().get(0).get("toIfMac")))) {
                LegalResourcePool legalResourcePool = new LegalResourcePool();
                legalResourcePool.setCreateTime(new Date());
                legalResourcePool.setModifyTime(new Date());
                legalResourcePool.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("toDeviceId"))));
				/*legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")));
				legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("toDeviceIp")));*/
                if (null != entry.getValue().get(0).get("toGatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")))) {
                    legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("toGatherDeviceName")));
                }
                if (null != entry.getValue().get(0).get("toDeviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("toDeviceIp")))) {
                    legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("toDeviceIp")));

                    // 保存用户输入的数据
                    legalResourcePool.copyAttributeToShow();
                    legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));

                }
                legalResourcePool.setMac(String.valueOf(entry.getValue().get(0).get("toIfMac")));
                legalResourcePool.setLegalityStatus(0);
                LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                if (null != legalResourcePoolVo) {
                    continue;
                }
                legalResourcePoolDao.insert(legalResourcePool);
                //把新添加的mac添加到资源池中
                allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
            }
        }
        //2设备管理网络邻居本端：通过非法mac匹配本端mac找到对端设备ip和设备名称可能存在多个，只找一个，因此拼接告警拓扑图有俩个节点
        for (Map.Entry<String, List<Map<String, Object>>> entry : localMacResourcePoolNetworkNeighborMap.entrySet()) {
            if (null == allLegalResourcePoolsMap.get(String.valueOf(entry.getValue().get(0).get("ifMac")))) {
                LegalResourcePool legalResourcePool = new LegalResourcePool();
                legalResourcePool.setCreateTime(new Date());
                legalResourcePool.setModifyTime(new Date());
                legalResourcePool.setDeviceId(Integer.parseInt(String.valueOf(entry.getValue().get(0).get("deviceId"))));
				/*legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")));
				legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("deviceIp")));*/
                if (null != entry.getValue().get(0).get("gatherDeviceName") && !("null").equals(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")))) {
                    legalResourcePool.setDeviceName(String.valueOf(entry.getValue().get(0).get("gatherDeviceName")));
                }
                if (null != entry.getValue().get(0).get("deviceIp") && !("null").equals(String.valueOf(entry.getValue().get(0).get("deviceIp")))) {
                    legalResourcePool.setIp(String.valueOf(entry.getValue().get(0).get("deviceIp")));

                    // 保存用户输入的数据
                    legalResourcePool.copyAttributeToShow();
                    legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));
                }
                legalResourcePool.setMac(String.valueOf(entry.getValue().get(0).get("ifMac")));
                legalResourcePool.setLegalityStatus(0);
                LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoByMac(legalResourcePool.getMac());
                if (null != legalResourcePoolVo) {
                    continue;
                }
                legalResourcePoolDao.insert(legalResourcePool);
                //把新添加的mac添加到资源池中
                allLegalResourcePoolsMap.put(legalResourcePool.getMac(), legalResourcePool);
            }
        }
    }

    @Override
    public void excelExport(LegalResourcePoolQuery legalResourcePoolQuery, HttpServletResponse response, HttpServletRequest request) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("legalresourcepool.TALD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_MSIE) || userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);
            //标题
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("legalresourcepool.deviceName"));
            titleList.add("IP");
            titleList.add("MAC");
            titleList.add(localeMessage.getMessage("legalresourcepool.describe"));
            titleList.add(localeMessage.getMessage("legalresourcepool.legitimacy"));
            List<LegalResourcePoolVo> legalResourcePoolVoList = this.findLegalResourcePoolVoList(legalResourcePoolQuery);
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            for (LegalResourcePoolVo legalResourcePoolVo : legalResourcePoolVoList) {
                List<Object> list = new ArrayList<Object>();
                list.add(legalResourcePoolVo.getDeviceName());
                list.add(legalResourcePoolVo.getIp());
                list.add(legalResourcePoolVo.getMac());
                list.add(legalResourcePoolVo.getRemarks());
                list.add(null != legalResourcePoolVo.getLegalityStatus() && 0 == legalResourcePoolVo.getLegalityStatus() ? localeMessage.getMessage("legalresourcepool.legal") : localeMessage.getMessage("legalresourcepool.illegal"));
                excleList.add(list);
            }
            os = response.getOutputStream();
            Workbook book = new XSSFWorkbook();
            // 创建工作表
            book.createSheet(localeMessage.getMessage("api.legalresourcepool"));
            ExcelUtils.writeDataToWorkbookStyle(titleList, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            logger.error("下载拨测质差分析列表失败, error=>", e);
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ee) {

                }
            }
        }
    }

    @Override
    public Result readExcel(MultipartFile files, HttpServletRequest request) {
        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
        try {
            //解析excel数据
            List<List<Object>> excleList = this.getExcleList(files);
            //第一排是提示需去掉
            excleList.remove(0);
            //获取表头
            List<Object> title = excleList.get(0);
            //验证模板
            boolean flag = this.checkTitleList(title);
            if (!flag) {
                throw new ParamException(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
            //移除表头
            excleList.remove(0);
            //补全空数据
            excleList = this.makeUp(title, excleList);
            //检查数据
            VExcel excelPojo = this.checkdataList(title, excleList);
            //专线号 去重
            Map<String, List<Object>> excleMap = this.getExcleMap(excelPojo, 2);
            //检查数据是否存在
            checkRepeat(excelPojo, excleMap);

            result.setData(excelPojo);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (IOException e) {
            result.setMsg(localeMessage.getMessage("rpManger.ReadFailedFile"));
            result.setCode(MessageEnum.FAIL.code());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (Exception e) {
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.SYS_ERROR.code());
            logger.info("repeat-readExcel,error={}", e.getMessage());
            e.printStackTrace();

        }
        return result;
    }

    private void checkRepeat(VExcel excelPojo, Map<String, List<Object>> excleMap) {

        List<LegalResourcePool> repeatVoList = legalResourcePoolDao.findLegalResourcePool();
        List<String> repeatVoMacList = repeatVoList.stream().map(data -> data.getMac()).collect(Collectors.toList());
        List<List<Object>> excleList = new ArrayList<>();
        for (Map.Entry<String, List<Object>> entry : excleMap.entrySet()) {
            List<Object> objects = entry.getValue();
            // 更新 mac 地址判断重复
            if (!repeatVoMacList.contains(entry.getKey())) {
                excleList.add(objects);
                excelPojo.getExcleList().remove(objects);
            }
        }
        for (List<Object> list : excelPojo.getExcleList()) {
            list.add(localeMessage.getMessage("legalresourcepool.dataIsExist"));
        }
        /*Collections.reverse(excelPojo.getExcleList());*/
        excelPojo.getRepeatVoList().addAll(excelPojo.getExcleList());
        excelPojo.setExcleList(excleList);
    }


    public Map<String, List<Object>> getExcleMap(VExcel excelPojo, Integer... arr) {

        Map<String, List<Object>> map = new HashMap<>(12);
        List<List<Object>> excleList = new ArrayList<>();

        for (List<Object> list : excelPojo.getExcleList()) {
            String key = "";
            for (Integer index : arr) {
                // IP 采用缩写形式
                key += IpVerify.getShortIPv6(String.valueOf(list.get(index)));
            }
            if (map.get(key) == null || "".equals(String.valueOf(map.get(key)))) {
                map.put(key, list);
                excleList.add(list);
            }
            /*excleList.add(list);*/
        }

        excelPojo.setExcleList(excleList);
        return map;
    }

    public List<List<Object>> getExcleList(MultipartFile file) throws IOException {
        if (file == null) {throw new ParamException(MessageEnum.FILE_NULL.lable());}
        InputStream inputStream = file.getInputStream();
        return ExcelUtils.readXlsxFirstSheet(inputStream);
    }

    public boolean checkTitleList(List<Object> titleList) throws IOException {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        if (titleTemplateList == null || titleTemplateList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        if (titleList.size() != titleTemplateList.size()) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }

        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                return false;
            }
        }

        return true;
    }

    public List<String> getTitleList() throws IOException {
        List<List<Object>> excelTemplate = getTemplateList();
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(1)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }

    private List<List<Object>> getTemplateList() throws IOException {
        String filename = getTemplatePath();

        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        return ExcelUtils.readXlsxFirstSheet(is);
    }


    public String getTemplatePath() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return "fileTemplate/legalresourcepool_en.xlsx";
        }
        return "fileTemplate/legalresourcepool.xlsx";
    }

    public List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0; i < excelList.size(); i++) {
            List<Object> list = excelList.get(i);
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < title.size()) {
                list.add("");
            }
            //设置为null数据
            for (int j = 0; j < list.size(); j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    list.set(j, "");
                } else {
                    list.set(j, replaceBlank(String.valueOf(obj)));
                }
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {  //清空空数据
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    public static String replaceBlank(String str) {
        String s = "";
        if (str != null) {
//            Matcher m = P3.matcher(str);
//            s = m.replaceAll("");
            s = str;
        }
        return s;
    }

    public VExcel checkdataList(List<Object> title, List<List<Object>> excleList) {
        title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new ArrayList<>();
        List<List<Object>> completeList = new ArrayList<>();
        Map<String, List<Object>> mapRepeat = new HashMap<>(12);
        for (List<Object> list : excleList) {
            List<Object> checkdata = checkdata(title, list, mapRepeat);
            if (checkdata == null) {
                repeatVoList.add(list);
            } else {
                completeList.add(checkdata);
            }
        }
        excelPojo.setExcleList(completeList);
        excelPojo.setRepeatVoList(repeatVoList);
        return excelPojo;
    }

    public List<Object> checkdata(List<Object> title, List<Object> data, Map<String, List<Object>> mapRepeat) {

        Object obj = data.get(0);
        if (obj != null && !"".equals(String.valueOf(obj))) {
            if (String.valueOf(obj).length() > 60) {
                data.add("[" + title.get(0) + "]" + localeMessage.getMessage("legalresourcepool.deviceNameLengthCannotExceed"));
                return null;
            }
        }
        obj = data.get(1);
        if (obj != null && !"".equals(String.valueOf(obj))) {
            if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
        }

        obj = data.get(2);
        Object macObject = obj;
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(2) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (!CheckUtil.checkMAC(String.valueOf(obj))) {
            data.add("[" + title.get(2) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
            return null;
        }
        //把mac的小写转成大写
        data.set(2, String.valueOf(obj).toUpperCase());

        obj = data.get(3);
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(3) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        }

        obj = data.get(4);
        if (obj != null && !"".equals(String.valueOf(obj))) {
            if (String.valueOf(obj).length() > 400) {
                data.add("[" + title.get(4) + "]" + localeMessage.getMessage("legalresourcepool.describeLengthCannotExceed"));
                return null;
            }
        }
        //判断表格中重复得数据
        if (null == mapRepeat.get(String.valueOf(macObject))) {
            mapRepeat.put(String.valueOf(macObject), data);
        } else {
            data.add("[" + title.get(2) + "]" + localeMessage.getMessage("legalresourcepool.macDuplication"));
            return null;
        }
        return data;
    }

    public static boolean isIp(String ip) {
        return IPPoolUtil.isIp(ip);
    }

    /**
     * 下载模板
     *
     * @param response
     * @param title
     * @param list
     * @throws IOException
     */
    @Override
    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list) throws IOException {
        String filename = "";
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            filename = "fileTemplate/legalresourcepool_en.xlsx";
        } else {
            filename = "fileTemplate/legalresourcepool.xlsx";
        }
        OutputStream os = null;
        InputStream is = null;
        try {
            os = response.getOutputStream();
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
            File file = null;
            try {
                file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
            } catch (Exception e) {
                logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
            }
            if (file == null) {
                String path = System.getProperty("user.dir") + File.separator + filename;
                file = new File(path);
            }
            is = new FileInputStream(file);
            Workbook book = new XSSFWorkbook(is);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (IOException e) {
            logger.error("excelFile error:{}", e.getMessage());
        } finally {
            if (os != null) {
                os.close();
            }
            if (is != null) {
                is.close();
            }
        }
    }

    /**
     * 导出重复项
     *
     * @param request
     * @param response
     * @param jsonStr
     * @throws IOException
     */
    @Override
    public void repeatExcelExport(HttpServletRequest request, HttpServletResponse response, String jsonStr) throws IOException {
        JSONObject jsonObject = JSON.parseObject(jsonStr);
        VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
        List<String> titleList = this.getTitleList();
        //添加备注项
        titleList.add(EnumTypeHandleUtils.getMessage("rpManger.ErrorRemarks"));
        List<List<Object>> excleList = new ArrayList<>();
        //因为第一行需要提示语所以标题添加到第二行
        List<Object> firstLineList = new ArrayList<>();
        for (String title : titleList) {
            firstLineList.add(title);
        }
        excleList.add(firstLineList);
        //然后把提示语写到第一行
        List<String> titleListNew = new ArrayList<>();
        titleListNew.add("1、带“*”为必填项；");
        for (List<Object> list : excelPojo.getRepeatVoList()) {
            if (list.size() > titleList.size()) {
                list.remove(list.size() - 1);
            }
            excleList.add(list);
        }
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("legalresourcepool.TALD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_MSIE) || userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);
            os = response.getOutputStream();
            Workbook book = new XSSFWorkbook();
            // 创建工作表
            book.createSheet(localeMessage.getMessage("api.legalresourcepool"));
            ExcelUtils.writeDataToWorkbookStyle(titleListNew, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            logger.error("下载拨测质差分析列表失败, error=>", e);
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ee) {

                }
            }
        }
    }


    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result excelInsert(List<List<Object>> repeatVoList) {
        for (List<Object> list : repeatVoList) {
            LegalResourcePool legalResourcePool = new LegalResourcePool();
            legalResourcePool.setCreateTime(new Date());
            legalResourcePool.setModifyTime(new Date());
            if (null != list.get(0)) {
                legalResourcePool.setDeviceName(String.valueOf(list.get(0)));
            }
            if (null != list.get(1)) {
                legalResourcePool.setIp(String.valueOf(list.get(1)));
            }
            if (null != list.get(2)) {
                legalResourcePool.setMac(String.valueOf(list.get(2)));
            }
            if (null != list.get(3)) {
                if (String.valueOf(list.get(3)).equals(localeMessage.getMessage("legalresourcepool.legal"))) {
                    legalResourcePool.setLegalityStatus(0);
                } else {
                    legalResourcePool.setLegalityStatus(1);
                }
            }
            legalResourcePool.setRemarks(String.valueOf(list.get(4)));
            if (StringUtils.isNotBlank(legalResourcePool.getMac())) {
                legalResourcePool.setMac(legalResourcePool.getMac().toUpperCase());
            }
            // 保存全写与缩写的形式
            legalResourcePool.copyAttributeToShow();
            legalResourcePool.setIp(IpVerify.getShortIPv6(legalResourcePool.getIp()));

            legalResourcePoolDao.insert(legalResourcePool);
        }
        return new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
    }


    @Override
    public List<FaultLinkRouteResult> getTopologyByAlarmId(Integer alarmId) {
        List<FaultLinkRouteResult> result = new LinkedList<>();
        List<LegalResourcePoolAccessDevices> legalResourcePoolAccessDevicesList = legalResourcePoolDao.findLegalResourcePoolAccessDevicesByAlarmId(alarmId);
        if (!CollectionUtils.isEmpty(legalResourcePoolAccessDevicesList)) {
			/*LegalResourcePoolVo legalResourcePoolVo = legalResourcePoolDao.getLegalResourcePoolVoById(legalResourcePoolAccessDevicesList.get(0).getLegalResourcePoolId());
			if(null != legalResourcePoolVo){*/
            Optional<LegalResourcePoolAccessDevices> oneselfLegalResourcePoolAccessDevices = legalResourcePoolAccessDevicesList.stream().filter(data -> -1 == data.getDirection()).findFirst();
            Optional<LegalResourcePoolAccessDevices> rightLegalResourcePoolAccessDevices = legalResourcePoolAccessDevicesList.stream().filter(data -> 0 == data.getDirection()).findFirst();
            Optional<LegalResourcePoolAccessDevices> leftLegalResourcePoolAccessDevices = legalResourcePoolAccessDevicesList.stream().filter(data -> 1 == data.getDirection()).findFirst();
            if (rightLegalResourcePoolAccessDevices.isPresent()) {
                FaultLinkRouteResult rightFaultLinkRoute = new FaultLinkRouteResult();
                // 查询设备名称
                String deviceNameOne = rightLegalResourcePoolAccessDevices.get().getDeviceName();
                if (StringUtils.isNotBlank(deviceNameOne) && !"null".equals(deviceNameOne)) {
                    rightFaultLinkRoute.setDeviceName(deviceNameOne);
                }
                rightFaultLinkRoute.setIP1(rightLegalResourcePoolAccessDevices.get().getIp());
                rightFaultLinkRoute.setIsBroken(0);
                rightFaultLinkRoute.setIsSpecial(0);
                rightFaultLinkRoute.setIsBuquan(0);
                rightFaultLinkRoute.setIsReached(0);
                rightFaultLinkRoute.setSuspect(false);
                result.add(rightFaultLinkRoute);
            }
            FaultLinkRouteResult faultLinkRoute = new FaultLinkRouteResult();
            // 查询设备名称
            String deviceName = oneselfLegalResourcePoolAccessDevices.get().getDeviceName();
            StringBuffer sourceDeviceName = new StringBuffer();
            boolean isExistdeviceName = false;
            if (StringUtils.isNotBlank(deviceName) && !"null".equals(deviceName)) {
                sourceDeviceName.append(deviceName);
                isExistdeviceName = true;
            }
            if (StringUtils.isNotBlank(oneselfLegalResourcePoolAccessDevices.get().getMac())) {
                if (isExistdeviceName) {
                    sourceDeviceName.append("<br><br>");
                }
                sourceDeviceName.append(oneselfLegalResourcePoolAccessDevices.get().getMac());
            }
            faultLinkRoute.setDeviceName(sourceDeviceName.toString());
            faultLinkRoute.setIP1(oneselfLegalResourcePoolAccessDevices.get().getIp());
            faultLinkRoute.setIsBroken(3);
            faultLinkRoute.setIsSpecial(0);
            faultLinkRoute.setIsBuquan(0);
            faultLinkRoute.setIsReached(0);
            faultLinkRoute.setSuspect(false);
            result.add(faultLinkRoute);
            if (leftLegalResourcePoolAccessDevices.isPresent()) {
                FaultLinkRouteResult leftFaultLinkRoute = new FaultLinkRouteResult();
                // 查询设备名称
                String deviceNameTow = leftLegalResourcePoolAccessDevices.get().getDeviceName();
                if (StringUtils.isNotBlank(deviceNameTow) && !"null".equals(deviceNameTow)) {
                    leftFaultLinkRoute.setDeviceName(deviceNameTow);
                }
                leftFaultLinkRoute.setIP1(leftLegalResourcePoolAccessDevices.get().getIp());
                leftFaultLinkRoute.setIsBroken(0);
                leftFaultLinkRoute.setIsSpecial(0);
                leftFaultLinkRoute.setIsBuquan(0);
                leftFaultLinkRoute.setIsReached(0);
                leftFaultLinkRoute.setSuspect(false);
                result.add(leftFaultLinkRoute);
            }
            /*}*/
        }
        return result;
    }


    @Override
    @Transactional(rollbackFor = Exception.class)
    public void inertTecentHistory(User user, TecentHistorySubmit submit) {
        Integer dealStatus = submit.getDealStatus();
        Integer processStatus = 0;
        if (FIGURE_0 == dealStatus) {
            processStatus = 1;
            legalResourcePoolDao.updateEngineAlarmRecoveryedById(submit.getReportId());
        }
        Integer intoResourcePoolStatus = submit.getIntoResourcePoolStatus();
        if (1 == intoResourcePoolStatus) {
            List<LegalResourcePoolAccessDevices> legalResourcePoolAccessDevicesList = legalResourcePoolDao.findLegalResourcePoolAccessDevicesListByAlarmId(submit.getReportId());
            if (!CollectionUtils.isEmpty(legalResourcePoolAccessDevicesList)) {
                LegalResourcePool legalResourcePool = new LegalResourcePool();
                legalResourcePool.setMac(legalResourcePoolAccessDevicesList.stream().filter(lr -> -1 == lr.getDirection()).findFirst().get().getMac());
                legalResourcePool.setModifyTime(new Date());
                legalResourcePool.setLegalityStatus(0);
                legalResourcePoolDao.updateByPrimaryKeyStatus(legalResourcePool);
            }
        }
        IllegalAccessAlarmProcessRecords reportTrack = new IllegalAccessAlarmProcessRecords();
        reportTrack.setProcessUserId(user.getId());
        reportTrack.setAlarmId(submit.getReportId());
        reportTrack.setRemarks(submit.getContent());
        reportTrack.setProcessStatus(processStatus);
        reportTrack.setProcessTime(new Date());
        reportTrack.setOrgId(user.getOrgId());
        legalResourcePoolDao.saveIllegalAccessAlarmProcessRecords(reportTrack);
    }

    @Override
    public PageList<IllegalAccessAlarmProcessRecords> getIllegalAccessAlarmProcessRecordsListByAlarmId(Integer reportId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 查询数据分页
        return legalResourcePoolDao.getIllegalAccessAlarmProcessRecordsListByAlarmId(reportId, pageBounds);
    }
}
