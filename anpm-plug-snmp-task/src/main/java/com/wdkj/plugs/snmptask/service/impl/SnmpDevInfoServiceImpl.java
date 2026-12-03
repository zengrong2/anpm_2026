package com.wdkj.plugs.snmptask.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SnmpDevInfoQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.po.device.DeviceVoucher;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VSnmpDevInfoVo;
import com.wdkj.plugs.snmptask.dao.ISnmpDevInfoDao;
import com.wdkj.plugs.snmptask.service.ISnmpDevInfoService;
import com.wdkj.plugs.snmptask.service.ISnmpTaskService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.util.ResourceUtils;
import org.springframework.web.client.RestTemplate;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * description:snmp任务
 * author: liupan
 * date: 2020-03-16 18:17
 **/

@Service
public class SnmpDevInfoServiceImpl implements ISnmpDevInfoService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(SnmpDevInfoServiceImpl.class);

    private static final String TASK_UPDATE_QUEUE = "cacheUpdateTopic";
    private static final Pattern P3 = Pattern.compile("\\s*|\t|\r|\n");
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private ISnmpDevInfoDao snmpDevInfoMapper;
    @Autowired
    private ISnmpTaskService snmpTaskService;
    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;


    @Value("${spring.kafka.topic.deleteDevName:SNMP4_Web_Console_Notice}")
    private String topic;
    @Value("${anpm.service.testserverip:https://127.0.0.1:2021}")
    private String testserverip;

    @Resource
    private RestTemplate restTemplate;
    @Autowired
    private ISecretKeyService secretKeyService;

    @Autowired
    private ISnmpDevInfoService snmpDevInfoService;
    @Resource
    private ILanguageConfigService languageConfigService;
    @Autowired
    private SnmpDevInfoDeleteEventServerImpl snmpDevInfoDeleteEventServer;
    @Autowired
    private SnmpDevInfoStatusUpdateEventServerImpl snmpDevInfoStatusUpdateEventServer;

    @Override
    public PageList<VSnmpDevInfoVo> list(SnmpDevInfoQuery snmpDevInfoQuery, User user, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        if (StringUtils.isNotBlank(snmpDevInfoQuery.getFieldName())) {
            if (BaseConstant.CREATE_TIME.equalsIgnoreCase(snmpDevInfoQuery.getFieldName())) {
                if (BaseConstant.ASC.equalsIgnoreCase(snmpDevInfoQuery.getOrderBy())
                        || BaseConstant.DESC.equalsIgnoreCase(snmpDevInfoQuery.getOrderBy())) {
                    snmpDevInfoQuery.setFieldName("sdi.create_time");
                } else {
                    snmpDevInfoQuery.setFieldName("sdi.create_time");
                    snmpDevInfoQuery.setOrderBy(BaseConstant.DESC);
                }
            } else if (BaseConstant.LINK_NUM.equalsIgnoreCase(snmpDevInfoQuery.getFieldName())) {
                if (BaseConstant.ASC.equalsIgnoreCase(snmpDevInfoQuery.getOrderBy())
                        || BaseConstant.DESC.equalsIgnoreCase(snmpDevInfoQuery.getOrderBy())) {
                    snmpDevInfoQuery.setFieldName("lineNum");
                } else {
                    snmpDevInfoQuery.setFieldName("lineNum");
                    snmpDevInfoQuery.setOrderBy(BaseConstant.DESC);
                }
            }
        }

        if (snmpDevInfoQuery.getGroupIds() != null) {
            Collections.sort(snmpDevInfoQuery.getGroupIds());
        }
        PageList<VSnmpDevInfoVo> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            pageList = (PageList<VSnmpDevInfoVo>) snmpDevInfoMapper.queryByPage(null, null, snmpDevInfoQuery, pageBounds);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                pageList = (PageList<VSnmpDevInfoVo>) snmpDevInfoMapper.queryByPage(null, user.getOrg().getChildrenIds(), snmpDevInfoQuery, pageBounds);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                pageList = (PageList<VSnmpDevInfoVo>) snmpDevInfoMapper.queryByPage(null, user.getOrg().getChildrenIds(), snmpDevInfoQuery, pageBounds);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                pageList = (PageList<VSnmpDevInfoVo>) snmpDevInfoMapper.queryByPage(user.getId(), null, snmpDevInfoQuery, pageBounds);
            }
        }

        Map<Integer, String> deviceTypeMap = new HashMap<>(50);
        Map<Integer, String> deviceFactoryMap = new HashMap<>(50);
        Map<Integer, String> orgNameMap = new HashMap<>(50);
        Map<Integer, SysGether> getherNameMap = new HashMap<>(50);
        Map<Integer, String> groupMap = new HashMap<>(50);
        Map<Integer, String> deviceVoucherMap = new HashMap<>(50);
        // 查询机构
        List<Org> orgList = orgQueryService.queryAllOrg();
        if (!CollectionUtils.isEmpty(orgList)) {
            orgNameMap.putAll(orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName)));
        }
        // 查询采集器的名称
        List<SysGether> getherList = snmpDevInfoMapper.queryGetherAll();
        if (!CollectionUtils.isEmpty(getherList)) {
            getherNameMap.putAll(getherList.stream().collect(Collectors.toMap(SysGether::getId, t -> t)));
        }
        List<DeviceType> deviceTypeMessage = languageConfigService.getDeviceTypeMessage(LanguageUnits.getDefaultLocaleEnum());
        if (!CollectionUtils.isEmpty(deviceTypeMessage)) {
            deviceTypeMap.putAll(deviceTypeMessage.stream().collect(Collectors.toMap(DeviceType::getId, DeviceType::getName)));
        }
        List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
        if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
            deviceFactoryMap.putAll(deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName)));
        }
        List<DeviceVoucher> deviceVoucherLIst = snmpDevInfoMapper.queryDeviceVoucher();
        if (!CollectionUtils.isEmpty(deviceVoucherLIst)) {
            deviceVoucherMap.putAll(deviceVoucherLIst.stream().collect(Collectors.toMap(DeviceVoucher::getId, DeviceVoucher::getName)));
        }
        //获取所有分组
        List<Group> groups = snmpDevInfoService.queryGroups();
        if (!CollectionUtils.isEmpty(groups)) {
            groupMap.putAll(groups.stream().collect(Collectors.toMap(Group::getId, Group::getName)));
        }
        List<CodeTable> snmpTaskErrorInfo = snmpDevInfoService.getCodeTableByParentType("SNMP_TASK_ERROR_INFO");

        //查看所有不是重复采集任务的设备id的采集任务编码
        // 大于 1000 个设备，查询全部
        /*List<Integer> devIds = null;
        if (!CollectionUtils.isEmpty(pageList) && pageList.size() <= BaseConstant.FIGURE_1000) {
            devIds = pageList.stream().map(VSnmpDevInfoVo::getDevId).collect(Collectors.toList());
            snmpDevInfoQuery.setDevIds(devIds);
        }*/
//        根据设备的状态信息 添加上错误信息
        Map<String, List<String>> vSnmpDevInfoVoTaskCodeMap = handleSnmpDevInfoVoTaskCodeMap(snmpDevInfoQuery, user);

        pageList.forEach(snmp -> {
            // 替换 设备Ip 为用户直接输入的显示
            snmp.copyAttribute();
            snmp.setDevTypeName(deviceTypeMap.getOrDefault(snmp.getDevType(), ""));
            snmp.setDevFactoryName(deviceFactoryMap.getOrDefault(snmp.getDevFactory(), ""));
            snmp.setOrgName(orgNameMap.getOrDefault(snmp.getOrgId(), ""));
            snmp.setVoucherName(deviceVoucherMap.getOrDefault(snmp.getVoucherId(), ""));
            SysGether gether = getherNameMap.getOrDefault(snmp.getGetherId(), null);
            if (gether != null) {
                snmp.setGetherName(gether.getName());
                snmp.setGetherStatus(gether.getStatus());
            }
//           离线
            if (snmp.getGetherStatus() != null && snmp.getGetherStatus().equals(BaseConstant.FIGURE_2)) {
                Optional<CodeTable> getherOffline = snmpTaskErrorInfo.stream().filter(errorInfo -> "GETHER_OFFLINE".equals(errorInfo.getKey())).findFirst();
                snmp.setErrorInfo(getherOffline.get().getLable());
            } else
//            snmp访问异常  增加 21:license  讨论后bug27309过期不提示，22:license 不足 23 中继信息重复
                if (snmp.getErrorStatus() != null) {
                    if (snmp.getErrorStatus().equals(BaseConstant.FIGURE_1)) {
                        Optional<CodeTable> getherOffline = snmpTaskErrorInfo.stream().filter(errorInfo -> "ACCESS_ERROR".equals(errorInfo.getKey())).findFirst();
                        snmp.setErrorInfo(getherOffline.get().getLable());
                    } else if (snmp.getErrorStatus().equals(BaseConstant.FIGURE_2)) {
                        Optional<CodeTable> repeatedCollection = snmpTaskErrorInfo.stream().filter(errorInfo -> "REPEATED_COLLECTION".equals(errorInfo.getKey())).findFirst();
                        List<String> repeatTaskCodes = vSnmpDevInfoVoTaskCodeMap.get(snmp.getRepeatDevId());
                        if (!CollectionUtils.isEmpty(repeatTaskCodes)) {
                            snmp.setErrorInfo(repeatedCollection.get().getLable() + ":" + repeatTaskCodes.stream().collect(Collectors.joining(",")));
                        } else {
                            snmp.setErrorInfo(localeMessage.getMessage("snmpTask.REPEATTASKRESTART"));
                        }
                        snmp.setStatus(1);
                    }/*else if (snmp.getErrorStatus().equals(BaseConstant.FIGURE_21)) {
                        Optional<CodeTable> licenseExpired = snmpTaskErrorInfo.stream().filter(errorInfo -> "LICENSE_EXPIRED".equals(errorInfo.getKey())).findFirst();
                        snmp.setErrorInfo(licenseExpired.get().getLable());
                    }*/ else if (snmp.getErrorStatus().equals(BaseConstant.FIGURE_22)) {
                        Optional<CodeTable> licenseInsufficient = snmpTaskErrorInfo.stream().filter(errorInfo -> "LICENSE_INSUFFICIENT".equals(errorInfo.getKey())).findFirst();
                        snmp.setErrorInfo(licenseInsufficient.get().getLable());
                    } else if (snmp.getErrorStatus().equals(BaseConstant.FIGURE_23)) {
                        Optional<CodeTable> licenseInsufficient = snmpTaskErrorInfo.stream().filter(errorInfo -> "REPEATED_SNMP_REPEAT".equals(errorInfo.getKey())).findFirst();

                        String errorInfo = licenseInsufficient.get().getLable();

                        if (snmp.getRepeatSnmpNo() != null && snmp.getRepeatSnmpNo().length() > 0) {
                            errorInfo = licenseInsufficient.get().getLable() + localeMessage.getMessage("snmpTask.repeatedsnmprepeat") + snmp.getRepeatSnmpNo();
                        }
                        snmp.setErrorInfo(errorInfo);
                    }
                }
            //根据设备分组ids遍历封装数据给前端显示
            String groupIds = snmp.getGroupIds();
            if (StringUtils.isNotEmpty(groupIds)) {
                String[] groupArr = groupIds.split(",");
                ArrayList<String> groupNames = new ArrayList<>();
                for (String g : groupArr) {
                    String name = (String) groupMap.get(Integer.valueOf(g));
                    if (StringUtils.isNotEmpty(name)) {
                        groupNames.add(name);
                    }
                }
                snmp.setGroupNames(StringUtils.join(groupNames, ","));
            }
        });
        return pageList;
    }

    /**
     * 查看所有不是重复采集任务的设备id的采集任务编码
     *
     * @param snmpDevInfoQuery
     * @param user
     */
    private Map<String, List<String>> handleSnmpDevInfoVoTaskCodeMap(SnmpDevInfoQuery snmpDevInfoQuery, User user) {
        Map<String, List<String>> vSnmpDevInfoVoTaskCodeMap = Maps.newHashMap();
        List<VSnmpDevInfoVo> VSnmpDevInfoVoList = snmpDevInfoMapper.findVSnmpDevInfoVoList2(null, user.getOrg().getChildrenIds(), snmpDevInfoQuery);

        for (VSnmpDevInfoVo vSnmpDevInfoVo : VSnmpDevInfoVoList) {
            if (null != vSnmpDevInfoVo.getErrorStatus() && 2 == vSnmpDevInfoVo.getErrorStatus()) {
                continue;
            }
            String devId = String.valueOf(vSnmpDevInfoVo.getDevId());
            vSnmpDevInfoVoTaskCodeMap.putIfAbsent(devId, Lists.newLinkedList());
            vSnmpDevInfoVoTaskCodeMap.get(devId).add(vSnmpDevInfoVo.getTaskCode());
        }
        return vSnmpDevInfoVoTaskCodeMap;
    }

    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.CODE_TABLE_MANAGE)
    @Override
    public List<CodeTable> getCodeTableByParentType(String parentType) {
        return snmpDevInfoMapper.getCodeTableByParentType(parentType);
    }

    /**
     * 根据设备id查询任务数量
     *
     * @param id
     * @return
     */
    @Override
    public int checkTaskCount(Integer id) {
        return snmpDevInfoMapper.queryByDevId(id);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String save(SnmpDevInfo snmpDevInfo, SysGether gether) {
        //devIds 多少个设备id，新增多少条任务
        String[] devIds = snmpDevInfo.getDevIds().split(",");
        String taskCode = "";
        for (String devId : devIds) {
            Integer id = Integer.valueOf(devId);
            Device dev = snmpDevInfoMapper.getByDevId(id);
            snmpDevInfo.setDevFactory(String.valueOf(dev.getFactory()));
            int taskCount = checkTaskCount(id);
            if (taskCount > 0) {
                continue;
            }
            // 设置设备的OrgId
            snmpDevInfo.setOrgId(dev.getOrgId());
            snmpDevInfo.setDevId(id);
            snmpDevInfo.setUpdateTime(new Date());
            snmpDevInfo.setCreateTime(new Date());
            snmpDevInfo.setLastUpdateTs(DateUtil.getTs());
            snmpDevInfo.setStatus(StatusEnum.STATUS0.code());//默认已启动
            snmpDevInfo.setDelFlag(StatusEnum.STATUS0.code());
            //因为设置告警参数移到中继信息管理模块，前端还会传值，所以这里置为空
            snmpDevInfo.setBeThrValue(null);
            snmpDevInfo.setDeThrValue(null);
            snmpDevInfo.setLrDeThrValue(null);

            snmpDevInfoMapper.insertSelective(snmpDevInfo);
            snmpDevInfoMapper.updateDevStatus(1, dev.getId());
            //设置任务编码,使用自增id作为后缀
            taskCode = getTaskCode(snmpDevInfo);
            snmpDevInfoMapper.setTaskCode(taskCode, snmpDevInfo.getId());

            List<SnmpTask> taskList = snmpDevInfo.getTaskList();
            if (taskList != null && taskList.size() > 0) {
                snmpTaskService.inserts(taskList, snmpDevInfo.getId(), gether, dev.getFactory());
            }
            //保存分组与任务的关联表信息
            //4.0版本 调整 需要查询设备表的groupIds，然后把设备id、任务id保存到关联表
            if (dev != null && StringUtils.isNotEmpty(dev.getGroupIds())) {
                String[] groupIds = dev.getGroupIds().split(",");
                if (groupIds != null && groupIds.length > 0) {
                    for (String groupId : groupIds) {
                        snmpDevInfoMapper.saveSnmpGroupRel(snmpDevInfo.getId(), Integer.valueOf(groupId), dev.getId());
                    }
                }
            }
            ;
            //新增采集任务时需要给发现数据添加任务编码
            Integer dataId = snmpDevInfoMapper.queryDataByDevId(dev.getId());
            if (dataId != null) {
                snmpDevInfoMapper.updateData(taskCode, dataId);
            }
        }
        return taskCode;
    }

    private String getTaskCode(SnmpDevInfo snmpDevInfo) {
        Integer id = snmpDevInfo.getId();
        String code = String.valueOf(id);
        if (id < BaseConstant.FIGURE_10) {
            code = "000" + code;
        } else if (id >= BaseConstant.FIGURE_10 && id < BaseConstant.FIGURE_100) {
            code = "00" + code;
        } else if (id >= BaseConstant.FIGURE_100 && id < BaseConstant.FIGURE_1000) {
            code = "0" + code;
        }
        String date = LocalDate.now().toString().replace("-", "");
        String taskCode = "";

        if (StringUtils.isNotEmpty(snmpDevInfo.getDevFactory())) {
            String showCode = snmpDevInfoMapper.queryFactoryCodeById(Integer.valueOf(snmpDevInfo.getDevFactory()));
            if (StringUtils.isNotEmpty(showCode)) {
                taskCode = showCode.concat(date).concat(code);
            }
//            if ("1".equals(snmpDevInfo.getDevFactory())) {
//                //cisco
//                taskCode = "CS".concat(date).concat(code);
//            } else if ("2".equals(snmpDevInfo.getDevFactory())) {
//                //HUAWEI
//                taskCode = "HW".concat(date).concat(code);
//            } else {
//                //H3C
//                taskCode = "H3C".concat(date).concat(code);
//            }
        }
        return taskCode;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void update(SnmpDevInfo snmpDevInfo, SysGether gether, SnmpDevInfo bean) {
        Device dev = snmpDevInfoMapper.getByDevId(snmpDevInfo.getDevId());
        snmpDevInfo.setUpdateTime(new Date());
        snmpDevInfo.setLastUpdateTs(DateUtil.getTs());
        snmpDevInfoMapper.updateById(snmpDevInfo);
        snmpTaskService.deleteByDevId(snmpDevInfo.getId());
        List<SnmpTask> taskList = snmpDevInfo.getTaskList();
        if (taskList != null) {
            snmpTaskService.inserts(taskList, snmpDevInfo.getId(), gether, dev.getFactory());
        }
        //如果修改了组织则要修改中继信息的组织
        if (!Objects.equals(snmpDevInfo.getOrgId(), bean.getOrgId()) || !Objects.equals(snmpDevInfo.getGetherId(), bean.getGetherId())) {
            snmpDevInfoMapper.updateSnmpReaeptOrgIdByDevId(snmpDevInfo.getOrgId(), snmpDevInfo.getGetherId(), snmpDevInfo.getId());
        }
        //先删除该任务的分组关联关系，再保存最新的分组
        snmpDevInfoMapper.deleteSnmpGoupRelById(snmpDevInfo.getId(), snmpDevInfo.getDevId());
        //保存分组与任务的关联表信息
        //4.0版本 调整 需要查询设备表的groupIds，然后把设备id、任务id保存到关联表

        if (dev != null && StringUtils.isNotEmpty(dev.getGroupIds())) {
            String[] groupIds = dev.getGroupIds().split(",");
            if (groupIds != null && groupIds.length > 0) {
                for (String groupId : groupIds) {
                    snmpDevInfoMapper.saveSnmpGroupRel(snmpDevInfo.getId(), Integer.valueOf(groupId), dev.getId());
                }
            }
        }
        ;
    }

    @Override
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.GROUP)
    public List<Group> queryGroups() {
        return snmpDevInfoMapper.queryGroups();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void delete(String ids) {

        try {
            List<Integer> idList = ListUtils.StringToList(ids);
            //2026.01.12 增加验证：当前任务有专线关联，不能直接删除
            int spCount = snmpDevInfoMapper.selectSpecialDataAllByRepeatIds(idList);
            if (spCount > 0) {
                throw new Exception(localeMessage.getMessage("snmpTask.delete.DedicatedLine"));
            }
            //任务id写入待清除任务clean_task_excute表中
            snmpDevInfoMapper.batchInsertCleanTaskExcute(idList, new Date());
            /***
             *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
             *  具体的删除逻辑请参见类：
             *  @see SnmpDevInfoDeleteEventServerImpl#handle(com.wdkj.plugs.snmptask.service.impl.SnmpDevInfoDeleteEventServerImpl.SnmpDevInfoDeleteEvent)
             */
            snmpDevInfoDeleteEventServer.delete(idList);
        } catch (Exception e) {
            logger.error("删除snmp任务失败，ids: {}", ids, e);
            throw new RuntimeException(StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : "删除snmp任务失败", e);
        }
    }


    @Override
    public OperatorMessage saveMessage(Integer dataId, Integer dataSource, OperatorTypeEnumEnum operatorType, String info) {
        OperatorMessage message = new OperatorMessage();
        message.setType(operatorType.getValue());
        message.setInfo(StringUtils.defaultIfBlank(info, ""));
        message.setSendType(1);
        message.setSendQueueName(TASK_UPDATE_QUEUE);
        message.setSendCount(0);
        message.setStatus(0);
        message.setConfirmFlag(0);
        message.setTaskId(dataId);
        message.setOperatorTime(System.currentTimeMillis() / 1000);
        message.setTaskType(dataSource);
        return message;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateStatus(String ids, Integer status, String repeatDevIds) {

        List<Integer> isList = ListUtils.StringToList(ids);
        List<Integer> devIds = snmpDevInfoMapper.findSnmpDevInfoByDevId(isList);
        snmpDevInfoMapper.updateStatusByIds(isList, status, new Date());
        if (StringUtils.isNotBlank(repeatDevIds)) {
            List<String> repeatDevIdsStr = Arrays.asList(repeatDevIds.split(","));
            List<Integer> repeatDevIdsInt = repeatDevIdsStr.stream().map(Integer::parseInt).collect(Collectors.toList());
            snmpDevInfoMapper.updateDeviceRepeatedErrorStatusByIds(repeatDevIdsInt);
        }
        /***
         *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
         *  具体的删除逻辑请参见类：
         *  @see SnmpDevInfoStatusUpdateEventServerImpl#handle(com.wdkj.plugs.snmptask.service.impl.SnmpDevInfoStatusUpdateEventServerImpl.SnmpDevInfoStatusUpdateEvent)
         */
        snmpDevInfoStatusUpdateEventServer.updateStatus(isList, devIds, status);
    }

    @Override
    public void sendKafkaMessage(Integer devId) {
        int count = 5;
        try {
            do {
                int kafkaSuc = kafkaCode(devId);
                if (kafkaSuc == MessageEnum.SUCCESS_ACTION.code()) {
                    break;
                }
                count--;
            } while (count > 0);
        } catch (Exception e) {
            logger.error("向雷巡发送kafka信息失败，devId:{} , 方法： com.wdkj.plugs.snmptask.service.impl.SnmpDevInfoServiceImpl.updateStatus", devId);
        }
    }

    /**
     * 根据设备id发送kafka消息
     *
     * @param devId
     * @return
     */
    private int kafkaCode(Integer devId) {
        MultiValueMap<String, Object> paramMap = new LinkedMultiValueMap<>();
        Map<String, Object> param = new HashMap<>(12);
        param.put("id", devId);
        //0 设备 1 端口
        param.put("type", 4);
        param.put("create_ts", DateUtil.getNowTime());
        paramMap.add("topic", topic);
        paramMap.add("queryParam", param);
        ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
        if (entity == null || entity.getBody() == null) {
            return 0;
        }
        return entity.getBody().getCode();
    }


    @Override
    public SnmpDevInfo getById(Integer id) {
        SnmpDevInfo snmpDevInfo = snmpDevInfoMapper.selectByPrimaryKey(id);
        if (snmpDevInfo != null) {
            // 替换用户输入的值
            snmpDevInfo.copyAttribute();
            snmpDevInfo.setTaskList(snmpTaskService.getListByDevId(snmpDevInfo.getId()));
//            snmpDevInfo.setGroupIds(snmpDevInfoMapper.getGroupIdsById(id));
        }
        return snmpDevInfo;
    }

    @Override
    public List<SnmpDevInfo> verify(SnmpDevInfoQuery snmpDevInfoQuery) {

        return snmpDevInfoMapper.getByDevIpAndDeleteFlag(snmpDevInfoQuery.getDevIp(), 0);
    }

    @Override
    public List<VSnmpDevInfoVo> getList(SnmpDevInfoQuery snmpDevInfoQuery, User user) {
        List<VSnmpDevInfoVo> list = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            list = snmpDevInfoMapper.getList(null, null, snmpDevInfoQuery);
        } else {
            int roleRange = user.getRoleRange();
            if (Role.AUTH_PERM_ALL == roleRange) {
                list = snmpDevInfoMapper.getList(null, user.getOrg().getChildrenIds(), snmpDevInfoQuery);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                list = snmpDevInfoMapper.getList(null, user.getOrg().getChildrenIds(), snmpDevInfoQuery);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                list = snmpDevInfoMapper.getList(user.getId(), null, snmpDevInfoQuery);
            }
        }
        if (!CollectionUtils.isEmpty(list)) {
            list.forEach(VSnmpDevInfoVo::copyAttribute);
        }
        return list;
    }

    @Override
    public List<String> getCreateTitleList() {
        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("snmpTask.taskCoding"));
        title.add(localeMessage.getMessage("deviceDiscover.Collector"));
        title.add(localeMessage.getMessage("deviceDiscover.OAML"));
        title.add(localeMessage.getMessage("deviceDiscover.DeviceName"));
        title.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
        title.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
        title.add(localeMessage.getMessage("analysis.Group"));
        title.add(localeMessage.getMessage("deviceDiscover.EM"));
        title.add(localeMessage.getMessage("deviceDiscover.DeviceModel"));
        title.add(localeMessage.getMessage("deviceDiscover.EquipmentType"));
        title.add(localeMessage.getMessage("snmpTask.NumberOfTrunk"));
        title.add(localeMessage.getMessage("alarmDegradationPath.state"));
        return title;
    }

    @Override
    public List<String> getTitleList() throws IOException {
        String fileName = "fileTemplate/snmpDevInfo.xlsx";
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] snmpDevInfo.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + fileName;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        List<List<Object>> excelTemplate = ExcelUtils.readXlsxFirstSheet(is);
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(1)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }

    @Override
    public List<List<Object>> getExcleList(InputStream inputStream) throws Exception {
        List<List<Object>> excleList = ExcelUtils.readXlsxFirstSheet(inputStream);
        checkTitleList(excleList.get(1));
        return excleList;
    }

    private void checkTitleList(List<Object> titleList) throws Exception {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.size() == 0)
            throw new Exception(localeMessage.getMessage("deviceDiscover.THINF"));
        if (titleTemplateList == null || titleTemplateList.size() == 0)
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        if (titleList.size() != titleTemplateList.size())
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                throw new Exception(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
        }
    }

    @Override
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
        String dest = "";
        if (str != null) {
            Matcher m = P3.matcher(str);
            dest = m.replaceAll("");
        }
        return dest;
    }

    @Override
    public VExcel checkdataList(List<Object> title, List<List<Object>> excelList, SnmpDevInfo snmpDevInfo, Integer orgParentId) {
        title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new ArrayList<>();
        List<List<Object>> completeList = new ArrayList<>();
        for (List<Object> list : excelList) {
            List<Object> checkdata = checkdata(title, list, snmpDevInfo, orgParentId);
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

    private List<Object> checkdata(List<Object> title, List<Object> data, SnmpDevInfo snmpDevInfo, Integer orgParentId) {
        List<String> LEVEL_STR = Arrays.asList(localeMessage.getMessage("snmpTask.Level1"), localeMessage.getMessage("snmpTask.Level2"), localeMessage.getMessage("snmpTask.LevelThree"));

//		如果orgParentId不为空 则表示 选中组织为部门  可以选用起上级部门采集器
        List<SysGether> getherList = null;
        if (orgParentId != null) {
            getherList = snmpDevInfoMapper.getGetherListByOrgId(orgParentId);//查询组织下的采集器集合
        } else {
            getherList = snmpDevInfoMapper.getGetherListByOrgId(snmpDevInfo.getOrgId());//查询组织下的采集器集合
        }
//		序号非必需  不用校验
//        Object obj = data.get(0);//序号
//        if(obj==null||"".equals(String.valueOf(obj))){
//            data.add("["+title.get(0)+"]项不能为空！");
//            return null;
//        }
        Object obj = data.get(1);//设备ip
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
            return null;
        } else if (!isIp(String.valueOf(obj))) {
            data.add("[" + title.get(1) + localeMessage.getMessage("snmpTask.FII"));
            return null;
        }

        obj = data.get(2);//设备名称
        if (obj != null && !"".equals(String.valueOf(obj))) {
            if (String.valueOf(obj).length() > BaseConstant.FIGURE_64) {
                data.add("[" + title.get(2) + localeMessage.getMessage("snmpTask.LCE6"));
                return null;
            }
        }

        obj = data.get(3);//采集器
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(3) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
            return null;
        } else {
            String getherName = String.valueOf(obj).trim();//采集器名称
            SysGether getherBean = getSysGetherByName(getherName, getherList);
            if (getherBean == null) {
                data.add(localeMessage.getMessage("snmpTask.TCDNEUTO") + getherName + ")");
                return null;
            }
            data.set(3, getherBean.getId());
        }

        obj = data.get(4);//snmp版本
        Integer snmpVersion = null;
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(4) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
            return null;
        } else {
            snmpVersion = SnmpVersonEnum.code(String.valueOf(obj).trim());
            if (snmpVersion == null) {
                data.add("[" + title.get(4) + localeMessage.getMessage("snmpTask.WrongName"));
                return null;
            }
            data.set(4, snmpVersion);
        }

        obj = data.get(5);//snmp端口
        if (obj == null || "".equals(String.valueOf(obj))) {
            data.add("[" + title.get(5) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
            return null;
        } else {
            if (String.valueOf(obj).length() > BaseConstant.FIGURE_6) {
                data.add("[" + title.get(5) + localeMessage.getMessage("snmpTask.LCE6"));
                return null;
            }
            if (!IPPoolUtil.isNum(String.valueOf(obj))) {
                data.add("[" + title.get(5) + localeMessage.getMessage("probeTask.MustBeANumber"));
                return null;
            }
        }

        //判断v1，v2版本的参数
        if (snmpVersion == SnmpVersonEnum.SNMP_V1.code() ||
                snmpVersion == SnmpVersonEnum.SNMP_V2.code()
        ) {
            obj = data.get(6);//community
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(6) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else {
                if (String.valueOf(obj).length() > BaseConstant.FIGURE_20) {
                    data.add("[" + title.get(6) + localeMessage.getMessage("snmpTask.LCE2"));
                    return null;
                }
            }
        } else {
            //判断v3版本的数据
            Integer securityLevel = 0;
            obj = data.get(7);//安全级别
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(7) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
                return null;
            } else {
                securityLevel = SecurityLevelEnum.code(String.valueOf(obj).trim());
                if (securityLevel == null) {
                    data.add("[" + title.get(7) + localeMessage.getMessage("snmpTask.WrongName"));
                    return null;
                }
                data.set(7, securityLevel);
            }

            obj = data.get(8);//用户名
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(8) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else {
                if (String.valueOf(obj).length() > BaseConstant.FIGURE_20) {
                    data.add("[" + title.get(8) + localeMessage.getMessage("snmpTask.LCE2"));
                    return null;
                }
//	        	通过加密到前端
                data.set(8, secretKeyService.encryptByWeb(String.valueOf(obj)));
            }

            obj = data.get(9);//上下文名称
            if (obj != null && !"".equals(String.valueOf(obj))) {
                if (String.valueOf(obj).length() > BaseConstant.FIGURE_20) {
                    data.add("[" + title.get(9) + localeMessage.getMessage("snmpTask.LCE2"));
                    return null;
                }
            }

            //如果安全级别是验证，无加密和验证，加密
            if (securityLevel == SecurityLevelEnum.SECURITY_LEVEL_2.code() ||
                    securityLevel == SecurityLevelEnum.SECURITY_LEVEL_3.code()) {
                obj = data.get(10);//验证协议
                if (obj == null || "".equals(String.valueOf(obj))) {
                    data.add("[" + title.get(10) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                    return null;
                } else {
                    Integer authProtocol = AuthProtocolEnum.code(String.valueOf(obj).trim());
                    if (authProtocol == null) {
                        data.add("[" + title.get(10) + localeMessage.getMessage("snmpTask.WrongName"));
                        return null;
                    }
                    data.set(10, authProtocol);
                }

                obj = data.get(11);//验证密码
                if (obj == null || "".equals(String.valueOf(obj))) {
                    data.add("[" + title.get(11) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
                    return null;
                } else {
                    if (String.valueOf(obj).length() > BaseConstant.FIGURE_20) {
                        data.add("[" + title.get(11) + localeMessage.getMessage("snmpTask.LCE2"));
                        return null;
                    }
                    data.set(11, secretKeyService.encryptByWeb(String.valueOf(obj)));

                }
            }
            //验证，加密
            if (securityLevel == SecurityLevelEnum.SECURITY_LEVEL_3.code()) {
                obj = data.get(12);//私有协议
                if (obj == null || "".equals(String.valueOf(obj))) {
                    data.add("[" + title.get(12) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                    return null;
                } else {
                    Integer privateProtocol = PrivateProtocolEnum.code(String.valueOf(obj).trim());
                    if (privateProtocol == null) {
                        data.add("[" + title.get(12) + localeMessage.getMessage("snmpTask.WrongName"));
                        return null;
                    }
                    data.set(12, privateProtocol);
                }

                obj = data.get(13);//加密密码
                if (obj == null || "".equals(String.valueOf(obj))) {
                    data.add("[" + title.get(13) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
                    return null;
                } else {
                    if (String.valueOf(obj).length() > BaseConstant.FIGURE_20) {
                        data.add("[" + title.get(13) + localeMessage.getMessage("snmpTask.LCE2"));
                        return null;
                    }
                    data.set(13, secretKeyService.encryptByWeb(String.valueOf(obj)));

                }
                obj = data.get(14); // 运维等级
                if (obj == null || "".equals(String.valueOf(obj))) {
                    data.add("[" + title.get(14) + localeMessage.getMessage("snmpTask.CanNotBeEmpty"));
                    return null;
                } else if (!LEVEL_STR.contains(String.valueOf(obj))) {
                    data.add("[" + title.get(14) + localeMessage.getMessage("snmpTask.inputError"));
                    return null;
                }
            }
        }
        return data;
    }

    @Override
    public void checkRepeat(VExcel excelPojo, SnmpDevInfo snmpDevInfo) {
        //过滤excl重复数据
        excelPojo = getExcleMap(excelPojo, snmpDevInfo);
        List<List<Object>> addList = new ArrayList<List<Object>>();//验证后可以新增集合
        List<List<Object>> repeatList = excelPojo.getRepeatVoList();//验证重复数据新增集合
        for (List<Object> objects : excelPojo.getExcleList()) {
            SnmpDevInfo snmpquery = new SnmpDevInfo();
            snmpquery.setOrgId(snmpDevInfo.getOrgId());
            snmpquery.setDevIp(objects.get(1).toString());
            if (StringUtils.isNotBlank(snmpquery.getDevIp())) {
                snmpquery.setDevIp(IpVerify.getShortIPv6(snmpquery.getDevIp()));
            }
//			snmpquery.setGetherId(Integer.parseInt(objects.get(3).toString()));
//			snmpquery.setDevFactory(snmpDevInfo.getDevFactory());
//			snmpquery.setDevModel(snmpDevInfo.getDevModel());
//			snmpquery.setTaskList(snmpDevInfo.getTaskList());
            Result<?> result = validationCheck(snmpquery);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                objects.add(result.getMsg());
                repeatList.add(objects);
                continue;
            }
            addList.add(objects);
        }
        excelPojo.setExcleList(addList);
    }

    public SysGether getSysGetherByName(String name, List<SysGether> getherMapList) {
        for (SysGether gether : getherMapList) {
            if (name.equals(gether.getName())) {
                return gether;
            }
        }
        return null;
    }

    public VExcel getExcleMap(VExcel excelPojo, SnmpDevInfo snmpDevInfo) {
        Map<String, List<Object>> map = new HashMap<>(12);
        List<List<Object>> excleList = new ArrayList<>();
        for (List<Object> list : excelPojo.getExcleList()) {
            String devIp = String.valueOf(list.get(1)).trim();//设备ip
            // 判断重复用简写方式
            if (StringUtils.isNotBlank(devIp)) {
                devIp = IpVerify.getShortIPv6(devIp);
            }
            String key = devIp + "_" + snmpDevInfo.getOrgId();//过滤掉相同组织下的设备ip
            if (!map.containsKey(key)) {
                map.put(key, list);
                excleList.add(list);
            }
        }
        excelPojo.setExcleList(excleList);
        return excelPojo;
    }

    //过滤excl重复数据
//	public VExcel getExcleMap(VExcel excelPojo) {
//		Map<String, List<Object>> map = new HashMap<>(12);
//        List<List<Object>> excleList = new ArrayList<>();
//        for(List<Object> list: excelPojo.getExcleList()){
//            String devIp = String.valueOf(list.get(1)).trim();//设备ip
//            String getherName = String.valueOf(list.get(3)).trim();//采集器
//            String snmpV = String.valueOf(list.get(4)).trim();//snmp版本
//            String snmpPort = String.valueOf(list.get(5)).trim();//snmp端口
//            String key=devIp+"_"+getherName+"_"+snmpV+"_"+snmpPort;
//            if(!map.containsKey(key)) {
//                map.put(key, list);
//                excleList.add(list);
//            }
//        }
//        excelPojo.setExcleList(excleList);
//        return excelPojo;
//	}


    public static boolean isIp(String ip) {
        return IPPoolUtil.isIp(ip);
    }

    @Override
    public List<SnmpDevInfo> getListByDeleteFlag(Integer deleteFlag) {
        return snmpDevInfoMapper.getByDeleteFlag(deleteFlag);
    }

    @Override
    public void excelAdds(List<List<Object>> excleList, SnmpDevInfo snmpDevInfo) throws ServiceException {
        List<String> LEVEL_STR = Arrays.asList(localeMessage.getMessage("snmpTask.Level1"), localeMessage.getMessage("snmpTask.Level2"), localeMessage.getMessage("snmpTask.LevelThree"));
        List<String> DEVICE_TYPE = Arrays.asList(localeMessage.getMessage("backup.server"), localeMessage.getMessage("snmpTask.switch"), localeMessage.getMessage("snmpTask.router"), localeMessage.getMessage("snmpTask.firewall"));
        for (List<Object> list : excleList) {
            Integer snmpV = Integer.parseInt(list.get(4).toString());//snmp版本
            SnmpDevInfo sdi = new SnmpDevInfo();
            sdi.setGroupIds(snmpDevInfo.getGroupIds());
            sdi.setCreatorId(snmpDevInfo.getCreatorId());
            sdi.setDevIp(String.valueOf(list.get(1)));

            // 保存全写
            sdi.copyAttributeToShow();
            // ipv6 简写
            if (StringUtils.isNotBlank(sdi.getDevIp())) {
                sdi.setDevIp(IpVerify.getShortIPv6(sdi.getDevIp()));
            }
            Object devName = list.get(2);
            if (devName != null) {
                sdi.setDevName(String.valueOf(devName));
            }
            sdi.setDevFactory(snmpDevInfo.getDevFactory());
            sdi.setDevModel(snmpDevInfo.getDevModel());
            sdi.setOrgId(snmpDevInfo.getOrgId());
            sdi.setGetherId(Integer.parseInt(list.get(3).toString()));
            sdi.setSnmpVersion(snmpV);
            sdi.setSnmpPort(Integer.parseInt(list.get(5).toString()));
            if (snmpV == SnmpVersonEnum.SNMP_V1.code() || snmpV == SnmpVersonEnum.SNMP_V2.code()) {
                sdi.setCommunity(list.get(6).toString());
            } else {
                Integer securityLevel = Integer.parseInt(list.get(7).toString());
                sdi.setSecurityLevel(securityLevel);
                sdi.setSecurityName(secretKeyService.enAnddeByServer(secretKeyService.getRealValueByWeb(list.get(8).toString()), 1));
                sdi.setContextName(list.get(9).toString());
                if (securityLevel == SecurityLevelEnum.SECURITY_LEVEL_2.code() ||
                        securityLevel == SecurityLevelEnum.SECURITY_LEVEL_3.code()) {
                    sdi.setEncryptType(Integer.parseInt(list.get(10).toString()));
                    sdi.setEncryptPassword(secretKeyService.enAnddeByServer(secretKeyService.getRealValueByWeb(list.get(11).toString()), 1));
                }
                if (securityLevel == SecurityLevelEnum.SECURITY_LEVEL_3.code()) {
                    sdi.setPrivacyType(Integer.parseInt(list.get(12).toString()));
                    sdi.setPrivacyPassword(secretKeyService.enAnddeByServer(secretKeyService.getRealValueByWeb(list.get(13).toString()), 1));
                }
            }
            String level = list.get(14).toString();
            if (LEVEL_STR.get(0).equals(level)) {
                sdi.setMaintainLevel(1);
            } else if (LEVEL_STR.get(1).equals(level)) {
                sdi.setMaintainLevel(2);
            } else {
                sdi.setMaintainLevel(3);
            }
            String deviceType = list.get(15).toString();
            if (DEVICE_TYPE.get(0).equals(deviceType)) {
                sdi.setDevType(1);
            } else if (DEVICE_TYPE.get(1).equals(deviceType)) {
                sdi.setDevType(2);
            } else if (DEVICE_TYPE.get(2).equals(deviceType)) {
                sdi.setDevType(3);
            } else if (DEVICE_TYPE.get(3).equals(deviceType)) {
                sdi.setDevType(4);
            }
            sdi.setTaskList(snmpDevInfo.getTaskList());
            SysGether gether = new SysGether();
            gether.setId(sdi.getGetherId());
            save(sdi, gether);
        }
    }

    @Override
    public void updateAlarmConfig(Map<String, Object> param) {
        String ids = String.valueOf(param.get("ids"));
        if (ids == null || BaseConstant.NULL.equals(ids)) {
            return;
        }
        if (BaseConstant.ALL.equals(ids)) {
            param.put("ids", null);
        }
        snmpDevInfoMapper.updateAlarmConfig(param);
    }

    @Override
    public SysGether getGetherById(Integer getherId) {

        return snmpDevInfoMapper.getGetherById(getherId);
    }

    @Override
    public boolean isStartFlag(String ids) {
        String[] array = ids.split(",");
        List<Integer> idList = new ArrayList<Integer>();
        for (String id : array) {
            idList.add(Integer.parseInt(id));
        }
        SnmpDevInfoQuery query = new SnmpDevInfoQuery();
        query.setIdList(idList);
        query.setStatus(0);//启动
        Integer count = snmpDevInfoMapper.getCountByIds(query);
        if (count > 0) {
            return true;
        }
        return false;
    }

    @Override
    public Result<?> validation(String ids, boolean statusFlag) {
        String[] array = ids.split(",");
        int snmpId = 0;
        for (String id : array) {
            // 防止传字符串类型
            try {
                snmpId = Integer.parseInt(id);
                if (snmpId < 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PleaseEnterCorrect"));
                }
            } catch (Exception e) {
                logger.error("参数ID传递错误 ， 只能是数字的ID  , id = {} ", id);
                continue;
            }
            SnmpDevInfo snmpDevInfo = snmpDevInfoMapper.getById(snmpId);
            if (snmpDevInfo == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
            }
            if (statusFlag) {//启动不能删除
                if (snmpDevInfo.getStatus() == StatusEnum.STATUS0.code()) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.START_IS_NOT_DELETE.lable());
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public Result<?> validationCheck(SnmpDevInfo snmpDevInfo) {
        //根据组织id，设备ip验证是否唯一
        List<SnmpDevInfo> devIdList = snmpDevInfoMapper.getByOrgIdAndDevIp(snmpDevInfo);
        if (devIdList.size() > 0) {
            return new Result<>(MessageEnum.SNMP_TASK_VALIDATION_ERROR, MessageEnum.SNMP_TASK_VALIDATION_ERROR.lable());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    //根据采集器，设备ip，厂商，型号，采集指标，作业类型验证，2021-06-04注释
//	@Override
//	public Result<?> validationCheck(SnmpDevInfo snmpDevInfo) {
//		//先根据采集器，设备ip，厂商，型号查询是否存在该任务，如果不存在该任务，则可以添加
//		List<Integer> devIdList=snmpDevInfoMapper.getDevIdListBy(snmpDevInfo);
//		if(devIdList.size()==0) {
//			return new Result<>(MessageEnum.SUCCESS);
//		}
//		List<SnmpTask> addTaskList = snmpDevInfo.getTaskList();
//		for(Integer devId:devIdList) {
//			List<SnmpTask> oldTaskList=snmpTaskMapper.getListByDevId(devId);
//			//对比新增任务的指标和数据库任务的指标是否重复
//			boolean isHasTask=isHasTask(addTaskList,oldTaskList);
//			if(isHasTask) {
//				return new Result<>(MessageEnum.SNMP_TASK_VALIDATION_ERROR,MessageEnum.SNMP_TASK_VALIDATION_ERROR.lable());
//			}
//		}
//		return new Result<>(MessageEnum.SUCCESS);
//	}

    public boolean isHasTask(List<SnmpTask> addTaskList, List<SnmpTask> oldTaskList) {
        for (SnmpTask addTask : addTaskList) {
            if (addTask.getRateType() == null) {
                continue;
            }
            for (SnmpTask oldTask : oldTaskList) {
                if (oldTask.getRateType() == null) {
                    continue;
                }
                if (Objects.equals(addTask.getRateType().intValue(), oldTask.getRateType().intValue())) {
                    //判断如果是时延和丢包，要判断作业类型是否相同
                    if (addTask.getRateType().intValue() == RateTypeEnum.DELAY_LOSS.code()) {
                        if (Objects.equals(addTask.getOperationType(), oldTask.getOperationType())) {
                            return true;
                        }
                    } else {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Result<?> lisenceCheck() {
        String url = serviceUrl + "/lisence/check";
        Result result = restTemplate.postForObject(url, null, Result.class);
        return new Result<>(result.getCode(), result.getMsg());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public Integer getLisenceNum() {
        Integer addNum = 0;
        String url = serviceUrl + "/lisence/check";
        Result result = restTemplate.postForObject(url, null, Result.class);
        if (result.getCode() == MessageEnum.SUCCESS.code()) {
            Map<String, String> lisence = (Map<String, String>) result.getData();
            addNum = Integer.parseInt(lisence.get("addNum"));//剩余数量
        }
        return addNum;
    }

    @Override
    public boolean isDelGroup(List<Integer> groupIds) {
        if (groupIds == null) {
            return false;
        }
        if (groupIds.size() == 0) {
            return false;
        }
        for (Integer groupId : groupIds) {
            if (groupId < 0) {
                return true;
            }
            Group bean = snmpDevInfoMapper.getGroupById(groupId);
            if (bean == null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public int getDevModelCount(String devModel) {
        return snmpDevInfoMapper.getDevModelCount(devModel);
    }

    @Override
    public Device getByDevId(Integer devId) {
        return snmpDevInfoMapper.getByDevId(devId);
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public String addSnmpDevInfo(SnmpDevInfo snmpDevInfo) {
        //devIds 多少个设备id，新增多少条任务
        List<Integer> devIds = ListUtils.StringToList(snmpDevInfo.getDevIds());
        String taskCode = "";
        for (Integer id : devIds) {
            Device dev = snmpDevInfoMapper.getByDevId(id);
            snmpDevInfo.setDevFactory(String.valueOf(dev.getFactory()));
            int taskCount = checkTaskCount(id);
            if (taskCount > 0) {
                continue;
            }
            // 设置 采集器ID
            if (Objects.isNull(snmpDevInfo.getGetherId())) {
                snmpDevInfo.setGetherId(dev.getGetherId());
            }
            snmpDevInfo.setDevId(id);
            snmpDevInfo.setUpdateTime(new Date());
            snmpDevInfo.setCreateTime(new Date());
            snmpDevInfo.setLastUpdateTs(DateUtil.getTs());
            snmpDevInfo.setStatus(StatusEnum.STATUS0.code());//默认已启动
            snmpDevInfo.setDelFlag(StatusEnum.STATUS0.code());
            //因为设置告警参数移到中继信息管理模块，前端还会传值，所以这里置为空
            snmpDevInfo.setBeThrValue(null);
            snmpDevInfo.setDeThrValue(null);
            snmpDevInfo.setLrDeThrValue(null);
            // 保存设备orgId保存设备orgId
            snmpDevInfo.setOrgId(dev.getOrgId());

            snmpDevInfoMapper.insertSelective(snmpDevInfo);
            snmpDevInfoMapper.updateDevStatus(1, dev.getId());
            //设置任务编码,使用自增id作为后缀
            taskCode = getTaskCode(snmpDevInfo);
            snmpDevInfoMapper.setTaskCode(taskCode, snmpDevInfo.getId());

            //保存分组与任务的关联表信息
            //4.0版本 调整 需要查询设备表的groupIds，然后把设备id、任务id保存到关联表
            if (dev != null && StringUtils.isNotEmpty(dev.getGroupIds())) {
                String[] groupIds = dev.getGroupIds().split(",");
                if (groupIds != null && groupIds.length > 0) {
                    for (String groupId : groupIds) {
                        snmpDevInfoMapper.saveSnmpGroupRel(snmpDevInfo.getId(), Integer.valueOf(groupId), dev.getId());
                    }
                }
            }
            ;
            List<SnmpTask> taskList = snmpDevInfo.getTaskList();
            if (taskList != null && taskList.size() > 0) {
                SysGether gether = snmpDevInfoMapper.getGetherById(snmpDevInfo.getGetherId());
                if (gether != null) {
                    snmpTaskService.inserts(taskList, snmpDevInfo.getId(), gether, dev.getFactory());
                }

            }

            //新增采集任务时需要给发现数据添加任务编码
            Integer dataId = snmpDevInfoMapper.queryDataByDevId(dev.getId());
            if (dataId != null) {
                snmpDevInfoMapper.updateData(taskCode, dataId);
            }
        }
        return taskCode;
    }
}
