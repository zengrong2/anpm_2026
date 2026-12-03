package com.wdkj.plugs.devicediscover.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.dao.IOrgQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.devicediscover.dao.DeviceDao;
import com.wdkj.plugs.devicediscover.dao.DeviceDiscoveryDataDao;
import com.wdkj.plugs.devicediscover.dao.DeviceRestartLogMapper;
import com.wdkj.plugs.devicediscover.dao.IDeviceMangerOperatorMessageMapper;
import com.wdkj.plugs.devicediscover.dao.click.DeviceDetailClickDao;
import com.wdkj.plugs.devicediscover.service.*;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.*;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VRingCmd;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.DisposableBean;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static com.wdkj.plugs.utils.topo.topology.ComUtil.distinctByKey;

/**
 * @class: DeviceServiceImpl
 * @description:
 * @author: lh
 * @create: 2023-02-28 17:07
 **/

@Service
public class DeviceServiceImpl implements DeviceService, InitializingBean, DisposableBean {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DeviceServiceImpl.class);

    private static final Pattern P3 = Pattern.compile("\\s*|\t|\r|\n");

    @Autowired
    private DeviceDao deviceDao;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private IOrgQueryDao iOrgQueryDao;
    @Autowired
    private IDevPortService devPortService;
    @Autowired
    private DeviceDiscoveryDataDao deviceDiscoveryDataDao;

    @Autowired
    private DeviceDetailClickDao deviceDetailClickDao;

    @Autowired
    private HttpServletResponse response;
    @Autowired
    private RestTemplate restTemplate;

    @Resource
    private IDeviceTypeService deviceTypeService;
    @Resource
    private IDeviceFactoryService deviceFactoryService;

    @Resource
    private IDeviceAddGroupAndDeviceTypeService deviceAddGroupAndDeviceTypeService;
    @Resource
    private IDeviceExcelTemplateService deviceExcelTemplateService;

    @Resource
    private DeviceService deviceService;

    @Resource
    private DeviceRestartLogMapper deviceRestartLogMapper;

    @Resource
    private ILanguageConfigService languageConfigService;
    @Resource
    private IDeviceMangerOperatorMessageService deviceMangerOperatorMessageService;

    @Resource
    private IDeviceMangerOperatorMessageMapper deviceMangerOperatorMessageMapper;

    @Autowired
    private DeviceDeleteEventServerImpl deviceDeleteEventServer;

    @Autowired
    private DeviceExcelImportEventServerImpl excelImportEventServer;

    @Autowired
    private DeviceImportVerifyService deviceImportVerifyService;

    private List<DeviceType> deviceTypes = new ArrayList<>();
    private List<DeviceFactory> deviceFactorys = new ArrayList<>();

    @Value("${spring.kafka.topic.deleteDevName:SNMP4_Web_Console_Notice}")
    private String topic;
    @Value("${anpm.service.testserverip:https://127.0.0.1:2021}")
    private String testserverip;

    public static final int FIGURE_10 = 10;

    public static final int FIGURE_100 = 100;

    public static final int FIGURE_1000 = 1000;

    public static final int FIGURE_10000 = 10000;

    public static final int FIGURE_100000 = 100000;

    public static final String IPV4_PATTERN = "^((25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)\\.){3}" +
            "(25[0-5]|2[0-4][0-9]|[01]?[0-9][0-9]?)$";


    private PageList<Device> list(DeviceQuery query, List<Integer> orgIds, String[] groupIds) {
        try {
            Map<Integer, String> deviceTypeMap = new HashMap<>();
            Map<Integer, String> deviceFactoryMap = new HashMap<>();
            Map<Integer, String> orgNameMap = new HashMap<>();
            Map<String, String> getherNameMap = new HashMap<>();
            Map<Integer, Integer> portNumberMap = new HashMap<>();
            Map<Integer, String> deviceVoucherMap = new HashMap<>();
            deviceService.init();
            // 查询机构
            List<Org> orgList = orgQueryService.queryAllOrg();
            if (!CollectionUtils.isEmpty(orgList)) {
                orgNameMap.putAll(orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName)));
            }
            // 查询采集器的名称
            List<SysGether> getherList = deviceDao.queryGetherAll();
            if (!CollectionUtils.isEmpty(getherList)) {
                getherNameMap.putAll(getherList.stream().collect(Collectors.toMap(SysGether::getCode, SysGether::getName)));
            }

            if (!CollectionUtils.isEmpty(deviceTypes)) {
                deviceTypeMap.putAll(deviceTypes.stream().collect(Collectors.toMap(DeviceType::getId, DeviceType::getName)));
            }
            if (!CollectionUtils.isEmpty(deviceFactorys)) {
                deviceFactoryMap.putAll(deviceFactorys.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName)));
            }
            // 查询设备凭证
            List<DeviceVoucher> deviceVoucherList = deviceDao.findDeviceVoucher(orgIds);
            if (!CollectionUtils.isEmpty(deviceVoucherList)) {
                deviceVoucherMap.putAll(deviceVoucherList.stream().collect(Collectors.toMap(DeviceVoucher::getId, DeviceVoucher::getName)));
            }
            PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
            PageList<Device> list = deviceDao.list(query, orgIds, pageBounds, groupIds);
            if (!CollectionUtils.isEmpty(list)) {
                List<Integer> devIds = list.stream().map(Device::getId).collect(Collectors.toList());
                List<DevicePortNumber> devicePortNumber;
                if (devIds.size() >= BaseConstant.FIGURE_2000) {
                    // 查询全部
                    devicePortNumber = deviceDao.queryPortNumber(null);
                } else {
                    devicePortNumber = deviceDao.queryPortNumber(devIds);
                }
                if (!CollectionUtils.isEmpty(devicePortNumber)) {
                    portNumberMap.putAll(devicePortNumber.stream().collect(Collectors.toMap(DevicePortNumber::getDevId, DevicePortNumber::getPortNumber)));
                }
            }
            for (Device device : list) {
                // 处理Telnet/SSH设备凭证名称
                device.setTsVoucherName(deviceVoucherMap.getOrDefault(device.getTsVoucherId(), ""));
                // 处理SNMP设备凭证名称
                device.setVoucherName(deviceVoucherMap.getOrDefault(device.getVoucherId(), ""));
                // 处理设备
                if (Objects.nonNull(device.getSystemUpTime()) && device.getSystemUpTime() < 0L) {
                    device.setSystemUpTime(null);
                }
                // 替换用户输入的值
                device.copyAttribute();
                // 替换设备类型
                device.setDeviceTypeName(deviceTypeMap.getOrDefault(device.getDeviceType(), ""));
                device.setFactoryName(deviceFactoryMap.getOrDefault(device.getFactory(), ""));
                device.setOrgName(orgNameMap.getOrDefault(device.getOrgId(), ""));
                device.setGetherName(getherNameMap.getOrDefault(device.getGetherCode(), ""));
                device.setPortNum(portNumberMap.getOrDefault(device.getId(), 0));
            }
            return list;
        } finally {
            deviceService.clear();
        }
    }

    @Override
    public PageList<Device> list(DeviceQuery query, List<Integer> orgIds) {
        if (org.apache.commons.lang3.StringUtils.isNotBlank(query.getFieldName())) {
            if ("systemUpTime".equalsIgnoreCase(query.getFieldName())) {
                query.setFieldName("d.system_up_time");
            }
        }
        String[] groupIds = null;
        if (StringUtils.isNotEmpty(query.getGroupIds())) {
            groupIds = query.getGroupIds().split(",");
        }
        if (FILTER_TASK.equals(query.getFilterTask())) {
            List<Integer> devIds = deviceDao.querySnmpDevInfoDevIds();
            query.setDevIds(devIds);
        }
        if (Objects.nonNull(query.getGetherId())) {
            String getherCode = deviceDao.queryGetherCodeByGetherId(query.getGetherId());
            query.setGetherCode(org.apache.commons.lang3.StringUtils.defaultString(getherCode, STRING_INVALID));
        }
        PageList<Device> devices = list(query, orgIds, groupIds);
//        List<Device> total = list.stream().filter(distinctByKey(b -> b.getGetherCode() + "_" + b.getDeviceIp())).collect(Collectors.toList());
//        Paginator paginator = new Paginator(query.getPageNo(), query.getPageSize(), total.size());
//        PageList<Device> devices = new PageList<>(total.stream().skip((query.getPageNo() - 1) * query.getPageSize())
//                .limit(query.getPageSize()).collect(Collectors.toList()), paginator);
//        setPorts(devices);
        // errorStatus为2，重复ip，已暂停
        devices.stream().forEach(device -> {
            Integer errorStatus = device.getErrorStatus();
            if (Objects.nonNull(errorStatus) && TypeEnum.TYPE2.code() == errorStatus) {
                device.setStatus(2);
            }
        });
        return devices;
    }

    @Override
    public List<Device> data(List<Integer> orgIds) {
        List<Device> deviceDataList = deviceDao.getDeviceDataList(orgIds);
        if (!CollectionUtils.isEmpty(deviceDataList)) {
            deviceDataList.forEach(Device::copyAttribute);
        }
        return deviceDataList;
    }


    @Override
    public List<DevPort> findPortByDeviceId(Integer deviceId) {
        DevPort devPort = new DevPort();
        devPort.setExtend("exclude");
        devPort.setDevId(deviceId);
        return devPortService.queryList(devPort);
    }

    /**
     * 封装端口信息
     *
     * @param list
     */
    private void setPorts(PageList<Device> list) {
        if (CollectionUtils.isEmpty(list)) {
            return;
        }
        DevPort devPort = new DevPort();
        devPort.setExtend("exclude");
        List<DevPort> portList = devPortService.queryList(devPort);

        if (CollectionUtils.isEmpty(portList)) {
            return;
        }
        Map<Integer, List<DevPort>> postMap = new HashMap<>(12);
        for (DevPort p : portList) {
            List<DevPort> newPortList = postMap.getOrDefault(p.getDevId(), Lists.newArrayList());
            newPortList.add(p);
            postMap.put(p.getDevId(), newPortList);
        }
        for (Device l : list) {
            l.setDevPorts(postMap.getOrDefault(l.getId(), Lists.newArrayList()));
        }
    }

    @Override
    public List<Device> queryDevList(DeviceQuery query, List<Integer> orgIds) {
        String[] groupIds = null;
        if (StringUtils.isNotEmpty(query.getGroupIds())) {
            groupIds = query.getGroupIds().split(",");
        }
        query.setPageNo(1);
        query.setPageSize(100000);
        List<Device> list = null;
        if (Objects.nonNull(query.getQueryListState()) && TypeEnum.TYPE1.code() == query.getQueryListState()) {
            // 查询设备下拉列表 ， 不需要那么多字段 ， 就直接返回了
            list = deviceDao.listDeviceNameAll(query, orgIds, groupIds);
        } else {
            list = list(query, orgIds, groupIds);
            List<Integer> devIds = list.stream().map(Device::getId).collect(Collectors.toList());
            List<DevPort> devPorts = null;
            if (devIds.size() < FIGURE_500) {
                devPorts = devPortService.queryPortList(devIds);
            } else {
                devPorts = devPortService.queryPortList(null);
            }
            Map<Integer, List<DevPort>> dataMap = devPorts.stream().collect(Collectors.groupingBy(DevPort::getDevId));
            for (Device l : list) {
                // 替换成用户输入的值
                l.copyAttribute();
                l.setDevPorts(dataMap.getOrDefault(l.getId(), Collections.EMPTY_LIST));
            }
        }
        if (CollectionUtils.isEmpty(list)) {
            return list;
        }

        return list;
    }


    private void valitedGroupAndDestTypeData(Device device) {
        if (!CollectionUtils.isEmpty(device.getGroupNames())) {
            //验证分组名称
            for (String groupName : device.getGroupNames()) {

                String error = CheckParamsUtils.checkStringLength(groupName, localeMessage.getMessage("group.GroupName"), 50);
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                    throw new ParamException(error);
                }
            }
        }
        if (org.apache.commons.lang3.StringUtils.isNotBlank(device.getAddDestTypeName())) {
            // 属性 DeviceType 和 AddDestTypeName 只能有一个有值
            device.setDeviceType(null);
            String addDestTypeName = device.getAddDestTypeName();
            //验证目标类型
            String error = CheckParamsUtils.checkStringLength(addDestTypeName, localeMessage.getMessage("deviceDiscover.EquipmentType"), FIGURE_40);
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                throw new ParamException(error);
            }
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public synchronized int add(Device device) {

        if (Objects.isNull(device.getDeviceType())) {
            device.setDeviceType(5);
        }
        if (StringUtils.isEmpty(device.getDeviceModel())) {
            device.setDeviceModel("default");
        }
        // 验证自定义分组和设备类型
        valitedGroupAndDestTypeData(device);
        //数据校验
        valitedData(device);

        //校验机构id
        checkOrgId(device.getOrgId());

        // 保存分组信息
        List<Group> groups = deviceAddGroupAndDeviceTypeService.saveGroup(device);
        if (!CollectionUtils.isEmpty(groups)) {
            List<Integer> groupIds = new ArrayList<>(20);
            if (!StringUtils.isEmpty(device.getGroupIds())) {
                groupIds = ListUtils.StringToList(device.getGroupIds());
            }
            groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
            // 重新设置
            device.setGroupIds(org.apache.commons.lang3.StringUtils.join(groupIds, ","));
        }

        // 保存设备类型
        DeviceType deviceType = deviceAddGroupAndDeviceTypeService.saveDeviceType(device);
        if (Objects.nonNull(deviceType)) {
            device.setDeviceType(deviceType.getId());
        }

        //校验名称是否重复
//       List<Device> list = deviceDao.getDataByNameAndOrgId(device.getDeviceName(),device.getOrgId());
//       if (list.size() > 0){
//           throw new ParamException("该名称已存在");
//       }
//        //根据采集器编码、设备ip验证唯一
        Integer count = deviceDao.devCheckUnique(device.getGetherCode(), device.getDeviceIp(), device.getId());
        if (count > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDAE"));
        }
        //如果设备编码为空，需要根据规则自动生成编码
        if (StringUtils.isEmpty(device.getDeviceCode())) {
            device.setDeviceCode(deviceService.getCode(device));
        }
        if (device.getDelFlag() == null) {
            device.setDelFlag(0);
        }

        Integer deviceTypeId = device.getDeviceType();
        Integer factoryId = device.getFactory();
        String showDeviceModel = device.getShowDeviceModel();
        DeviceModel deviceModel = deviceDao.getDeviceModel(deviceTypeId, factoryId, showDeviceModel);
        device.setModelId(deviceModel.getId());

        device.setDeviceModel(deviceDao.getModelCode(showDeviceModel));
        /*if (IpVerify.verifyIPv6(device.getDeviceIp())) {
            device.setShowDeviceIp(device.getDeviceIp());
            device.setDeviceIp(IpVerify.getShortIPv6(device.getDeviceIp()));
        } else {
            device.setShowDeviceIp(device.getDeviceIp());
        }*/
        int i = deviceDao.add(device);

        String isExist = setInterfaces(device);
        if (StringUtils.isNotEmpty(isExist)) {
            throw new ParamException(isExist);
        }

        if (device.getDevPorts() != null && !device.getDevPorts().isEmpty()) {
            int nowTime = DateUtil.getNowTime();
            for (DevPort devPort : device.getDevPorts()) {
                devPort.addIp();
                devPort.setCreateTs(nowTime);
            }
            //添加设备端口数据
            devPortService.batchInsert(device.getDevPorts(), device.getId());
        }
        if (device.getDataId() != null) {
            deviceDao.updateData(device.getDataId(), device.getId());
        }
        //保存分组与设备的关系
//        saveGroup(device);

        return i;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public synchronized void addDeviceGroup(String ids, Integer groupId) {
        List<String> devIds = Arrays.asList(ids.split(","));
        for (String devId : devIds) {
            Integer devIdInt = Integer.parseInt(devId);
            Device beforeDevice = deviceDao.getById(devIdInt);
            if (null != beforeDevice) {
                Device device = new Device();
                BeanUtils.copyProperties(beforeDevice, device);
                List<Integer> groupIds = new ArrayList<>();
                if (!StringUtils.isEmpty(device.getGroupIds())) {
                    groupIds = ListUtils.StringToList(device.getGroupIds());
                }
                if (!groupIds.contains(groupId)) {
                    groupIds.add(groupId);
                }
                // 重新设置
                device.setGroupIds(org.apache.commons.lang3.StringUtils.join(groupIds, ","));
                deviceDao.updateGroupIds(device);
                //保存设备分组和中继的关系
                saveGroup(device, beforeDevice);
                //保存设备分组和rping的关系
                batchRpingTaskRGroup(groupId, devIdInt);
            }
        }
    }

    /**
     * 批量插入rping任务与分组的关系
     *
     * @param groupId
     * @param devIdInt
     */
    private void batchRpingTaskRGroup(Integer groupId, Integer devIdInt) {
        List<Integer> rpingIds = deviceDao.findRpingTaskRGroupByDevId(devIdInt);
        if (!CollectionUtils.isEmpty(rpingIds)) {
            List<RpingTaskRGroup> rpingTaskRGroups = new ArrayList<>();
            for (Integer rpingId : rpingIds) {
                RpingTaskRGroup rpingTaskRGroup = new RpingTaskRGroup();
                rpingTaskRGroup.setGroupId(groupId);
                rpingTaskRGroup.setTaskId(rpingId);
                rpingTaskRGroups.add(rpingTaskRGroup);
            }
            //分批插入
            int batchSize = 500;
            for (int start = 0; start < rpingTaskRGroups.size(); start += batchSize) {
                int end = Math.min(start + batchSize, rpingTaskRGroups.size());
                List<RpingTaskRGroup> batchList = rpingTaskRGroups.subList(start, end);
                deviceDao.insertRpingTaskRGroupBatch(batchList);
            }
        }
    }

    @Override
    public Result<?> devGroupParamValidate(String ids, Integer groupId) {
        //验证描述
        String error = CheckParamsUtils.nullFilter(ids, localeMessage.getMessage("group.DialTestTask"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = CheckParamsUtils.sqlOrHtmlFilter(ids, localeMessage.getMessage("group.DialTestTask"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = CheckParamsUtils.nullFilter(groupId, localeMessage.getMessage("group.groupId"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        return null;
    }

    /**
     * 保存分组与设备的关系
     *
     * @param device
     */
    private void saveGroup(Device device, Device beforeDevice) {
        if (StringUtils.isNotEmpty(device.getGroupIds())) {
            //先删除该任务的分组关联关系，再保存最新的分组
            if (device.getId() != null) {
                deviceDao.deleteSnmpGoupRelById(device.getId());
            }
            //保存分组与任务的关联表信息
            //4.0版本 调整 需要查询设备表的groupIds，然后把设备id、任务id保存到关联表
            String[] groupIds = device.getGroupIds().split(",");
            if (groupIds != null && groupIds.length > 0) {
                for (String groupId : groupIds) {
                    deviceDao.saveSnmpGroupRel(Integer.valueOf(groupId), device.getId());
                }
            }
            //修改分组管理中继与设备之间的关系
            Integer snmpDevInfoId = deviceDao.getSnmpDevInfoIdByDevId(device.getId());
            if (groupIds != null && groupIds.length > 0) {
                for (String groupId : groupIds) {
                    Integer groupIdInt = Integer.parseInt(groupId);
                    List<Integer> taskIds = deviceDao.findSnmpTaskRGroupByGroupId(groupIdInt);
                    if (!taskIds.contains(snmpDevInfoId)) {
                        deviceDao.insertSnmpTaskRGroup(snmpDevInfoId, groupIdInt);
                    }
                }
            }
            String[] beforeGroupIds = null;
            if (!ObjectUtils.isEmpty(beforeDevice.getGroupIds())) {
                beforeGroupIds = beforeDevice.getGroupIds().split(",");
            }
            if (beforeGroupIds != null && beforeGroupIds.length > 0) {
                List<String> beforeGroupIdsList = Arrays.asList(beforeGroupIds);
                if (groupIds != null && groupIds.length > 0) {
                    List<String> newGroupIdsIdsList = Arrays.asList(groupIds);
                    for (String beforeGroupId : beforeGroupIdsList) {
                        if (!newGroupIdsIdsList.contains(beforeGroupId)) {
                            deviceDao.deleteSnmpTaskRGroupByGroupIdAndTaskId(snmpDevInfoId, beforeGroupId);
                            deviceDao.deleteSnmpTaskRGroupByGroupIdAndDevId(device.getId(), beforeGroupId);
                        }
                    }
                } else {
                    deviceDao.deleteSnmpTaskRGroupByGroupIdsAndTaskId(snmpDevInfoId, beforeGroupIdsList);
                }

            }

        }
    }

    private String setInterfaces(Device device) {
        String result = "";
        if (device.getDevPorts() != null && device.getDevPorts().size() > 0) {
            List<DevPort> list = device.getDevPorts();

            List<DevPort> newList = new ArrayList<>();

            for (DevPort entity : list) {
                if (StringUtils.isNotEmpty(entity.getIfMac()) && !CheckUtil.checkMAC(entity.getIfMac())) {
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCMA"));
                }
                if (StringUtils.isNotEmpty(entity.getIfIp()) && !IPCheckUtil.isCorrectIp(entity.getIfIp())) {
                    return localeMessage.getMessage("deviceDiscover.PETCPI");
                }
                if (StringUtils.isEmpty(entity.getIfName())) {
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PETPN"));
                }
                if (entity.getIfName().length() > FIGURE_20) {
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PNILT1C"));
                }
                entity.setDevId(device.getId());
                Integer deviceInterface = devPortService.queryIsExist(entity);
                if (deviceInterface == 0) {
                    newList.add(entity);
                } else {
//                    result = "端口名称：["+ entity.getIfName() +"]、IP、MAC已重复";
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PortName") + entity.getIfName() + localeMessage.getMessage("deviceDiscover.duplicated"));
                }

            }
            device.setDevPorts(newList);
        }
        return result;
    }

    /**
     * 设备类型+设备厂商+时间+自增长编号。示例：WJHW2022120400001
     *
     * @return
     */
    @Override
    public String getCode(Device device) {
        String deviceCode = "";
        // 这里利用 where 来生成code，防止重复。
        do {
            String yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
            Integer maxId = deviceDao.queryMaxId();
            String code = "";
            if (maxId == null) {
                code = "00001";
            } else {
                maxId = maxId + 1;
                if (maxId < FIGURE_10) {
                    code = "0000" + maxId;
                } else if (maxId < FIGURE_100) {
                    code = "000" + maxId;
                } else if (maxId < FIGURE_1000) {
                    code = "00" + maxId;
                } else if (maxId < FIGURE_10000) {
                    code = "0" + maxId;
                } else if (maxId < FIGURE_100000) {
                    code = "" + maxId;
                } else {
                    code = "" + maxId;
                }
            }

            //查询设备类型用于生成设备规则的字段
            Integer deviceType = device.getDeviceType();
            String deviceTypeShowCode = deviceDao.queryDevTypeShowCode(deviceType);
            if (StringUtils.isEmpty(deviceTypeShowCode)) {
                deviceTypeShowCode = "";
            }
            //查询设备厂商用于生成设备规则的字段
            Integer factory = device.getFactory();
            String factoryShowCode = deviceDao.queryFactoryShowCode(factory);
            if (StringUtils.isEmpty(factoryShowCode)) {
                factoryShowCode = "";
            }
            deviceCode = deviceTypeShowCode + factoryShowCode + yearMonthDay + code;

            int exists = deviceDao.queryDeviceCodeIsExists(deviceCode);
            if (exists <= 0) {
                break;
            }
            logger.error("生成设备编码:{},重复,重新生成", deviceCode);
            try {
                Thread.sleep(100);
            } catch (Exception e) {
                logger.error("生成设备编码，休眠1秒");
            }
        } while (true);
        return deviceCode;
    }

    @Override
    public List<InterfaceDataTable> findListByKey(InterfaceDataTable interfaceDataTable) {
        return deviceDao.findListByKey(interfaceDataTable);
    }

    @Override
    public void init() {
        this.deviceTypes = deviceTypeService.queryList();
        this.deviceFactorys = deviceFactoryService.queryList();
    }

    @Override
    public void clear() {
        this.deviceTypes.clear();
        this.deviceFactorys.clear();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int update(Device device) {

        //校验需要修改的数据是否存在
        Device byId = getById(device.getId());
        if (byId == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDHBDPRI"));
        }
//        标记一下 厂商是否更新
        Boolean factoryChange = false;
        if (!byId.getFactory().equals(device.getFactory())) {
            factoryChange = true;
        }
        // 验证自定义分组和设备类型
        valitedGroupAndDestTypeData(device);
        //校验机构id
        checkOrgId(device.getOrgId());

        // 保存分组信息
        List<Group> groups = deviceAddGroupAndDeviceTypeService.saveGroup(device);
        if (!CollectionUtils.isEmpty(groups)) {
            List<Integer> groupIds = new ArrayList<>(20);
            if (!StringUtils.isEmpty(device.getGroupIds())) {
                groupIds = ListUtils.StringToList(device.getGroupIds());
            }
            groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
            // 重新设置
            device.setGroupIds(org.apache.commons.lang3.StringUtils.join(groupIds, ","));
        }

        // 保存设备类型
        DeviceType deviceType = deviceAddGroupAndDeviceTypeService.saveDeviceType(device);
        if (Objects.nonNull(deviceType)) {
            device.setDeviceType(deviceType.getId());
        }

//        Device deviceDaoById = deviceDao.getById(device.getId());
        // 更新设备类型ID  20260112设备修改设备类型Id保存

//        Integer modelId = deviceDaoById.getModelId();
//        if (modelId != null) {
        Integer deviceTypeId = device.getDeviceType();
        Integer factoryId = device.getFactory();
        String showDeviceModel = device.getShowDeviceModel();
        DeviceModel deviceModel = deviceDao.getDeviceModel(deviceTypeId, factoryId, showDeviceModel);
        device.setModelId(deviceModel.getId());
//        }

        //校验名称是否重复
//        List<Device> list = deviceDao.getDataByNameAndOrgId(device.getDeviceName(),device.getOrgId());
//        for (Device data : list) {
//            if (!StringUtils.isEmpty(data.getDeviceName()) && !data.getId().equals(data.getId())){
//                throw new ParamException("该名称已存在");
//            }
//        }
        //根据采集器编码、设备ip验证唯一
        Integer count = deviceDao.devCheckUnique(device.getGetherCode(), device.getDeviceIp(), device.getId());
        if (count > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDAE"));
        }
        //数据校验
        valitedData(device);

        List<DevPort> devPortList = device.getDevPorts();
        if (devPortList != null && devPortList.size() > 0) {
            //id不存在放入addList中，新增端口
            List<DevPort> addList = new ArrayList<>();
            //id存在放入delList中，删除除了delList中的端口
            List<Integer> delList = new ArrayList<>();
            int ts = DateUtil.getNowTime();
            for (DevPort entity : devPortList) {
                entity.addIp();
                if (StringUtils.isNotEmpty(entity.getIfName())
                        || StringUtils.isNotEmpty(entity.getIfMac())
                        || StringUtils.isNotEmpty(entity.getIfIp())) {
                    if (entity.getId() != null) {
                        devPortService.update(entity);
                        delList.add(entity.getId());
                    } else {
                        entity.setCreateTs(ts);
                        addList.add(entity);
                    }
                }

            }
            //删除除了delList中的端口
            if (delList != null && delList.size() > 0) {
                //查询排除当前ids的端口
                List<Integer> ids = devPortService.queryByNotIds(device.getId(), delList);
                if (ids != null && ids.size() > 0) {
                    //根据需要删除的端口ids查询是否关联线路
                    Integer[] portIds = ids.toArray(new Integer[delList.size()]);
                    int linkCount = deviceDao.queryPhysicTopoLinksByIds(null, portIds);
                    if (linkCount > 0) {
                        throw new ParamException(localeMessage.getMessage("deviceDiscover.TPHBAWALACBD"));
                    }

                    devPortService.batchDelete(ids, device.getId());
                }
//                deleteAssociationData(null,portIds);
            }

            //新增端口
            if (addList != null && addList.size() > 0) {
                devPortService.batchInsert(addList, device.getId());
            }
        } else {
            if (device.getId() != null) {

                //根据设备id查询端口id
                DevPort devPort = new DevPort();
                devPort.setDevId(device.getId());
                devPort.setExtend("exclude");
                List<DevPort> ports = devPortService.queryList(devPort);
                if (ports != null && ports.size() > 0) {
                    List<Integer> portList = new ArrayList<>();
                    for (DevPort p : ports) {
                        portList.add(p.getId());
                    }
                    //根据端口ids删除相关表数据
                    Integer[] portIds = portList.toArray(new Integer[portList.size()]);
                    int linkCount = deviceDao.queryPhysicTopoLinksByIds(null, portIds);
                    if (linkCount > 0) {
                        throw new ParamException(localeMessage.getMessage("deviceDiscover.TPHBAWALACBD"));
                    }
//                    deleteAssociationData(null,portIds);
                    devPortService.batchDelete(portList, device.getId());
                }

            }
        }
        //保存分组与设备的关系
        saveGroup(device, byId);
//        修改设备的类型后，需要将关联的任务的指标也改成默认的
        if (factoryChange) {
            updateTask(device);
        }
        device.setDeviceModel(deviceDao.getModelCode(device.getShowDeviceModel()));

        //设备厂商型号变更后需重新设置rping任务的命令
        List<RpingTask> taskList = deviceDao.queryRpingTaskByDeviceId(device.getId());
        if (taskList != null && taskList.size() > 0) {
            this.setCmdParam(device, taskList);
            deviceDao.batchUpdateRpingTask(taskList);
        }

        return deviceDao.update(device);
    }

    void setCmdParam(Device device, List<RpingTask> taskList) {
        RpingQuery rpingQuery = new RpingQuery();
        rpingQuery.setFactoryId(device.getFactory());
        rpingQuery.setModelId(device.getModelId());
        String cmdParam = "";

        List<VRingCmd> cmdList = deviceDao.queryRpingCmd(rpingQuery);
        if (cmdList != null) {
            VRingCmd cmd = cmdList.get(0);
            for (RpingTask task : taskList) {
                String srcIp = task.getLocalIp();
                String destIp = task.getPeerIp();
                String pingCount = String.valueOf(task.getPacketNum());
                String packSize = task.getPacketSize() != -1 ? cmd.getPacketSizeArg() + " " + task.getPacketSize() : "";
                String timeOut = String.valueOf(task.getTimeout() * cmd.getTimeRate());
                String vpnArg = task.getVpnInstance() != null ? cmd.getVpnArg() + " " + task.getVpnInstance() : "";

                if (destIp.matches(IPV4_PATTERN)) {
                    cmdParam = cmd.getIpv4Cmd();
                } else {
                    cmdParam = cmd.getIpv6Cmd();
                }
                cmdParam = cmdParam.replace("#src_ip", srcIp)
                        .replace("#ping_count", pingCount)
                        .replace("#pack_size", packSize)
                        .replace("#time_out", timeOut)
                        .replace("#vpn_arg", vpnArg)
                        .replace("#dest_ip", destIp);
                task.setCmdParam(cmdParam);
                task.setRsFormat(cmd.getRsFormat());
            }
        }

    }

    /**
     * 设备更新后如果有关联的采集任务 需要更新起任务的采集指标
     *
     * @param device
     */
    @Transactional(rollbackFor = Exception.class)
    public void updateTask(Device device) {
        List<JSONObject> tasks = deviceDao.getSnmpTaskByDevId(device.getId());
        if (tasks.size() != 0) {
            JSONObject task = tasks.get(0);
//            修改任务
            deviceDao.updateSnmpDevInfo(device.getFactory(), task.getInteger("id"));
            JSONObject snmpTaskUpdateObject = new JSONObject();
//            更新后  指标中只有中继信息  rateType=1的指标才会更改
            snmpTaskUpdateObject.put("taskId", task.getInteger("id"));
            snmpTaskUpdateObject.put("rateType", 1);
//            思科 默认
            if (device.getFactory().equals(FIGURE_1)) {
                snmpTaskUpdateObject.put("operationType", 3);
            } else if (device.getFactory().equals(FIGURE_2)) {
                snmpTaskUpdateObject.put("operationType", 4);
            } else if (device.getFactory().equals(FIGURE_3)) {
                snmpTaskUpdateObject.put("operationType", 2);
            }
            deviceDao.updateSnmpTask(snmpTaskUpdateObject);
        }


    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public int delete(Integer[] ids) {

        //TODO  删除逻辑待处理
        int i = deviceDao.querySnmpDevInfoByDevId(ids);
        if (i > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDHBAWACTACBD"));
        }
        //TODO 判断线路是否存在
        int linkCount = deviceDao.queryPhysicTopoLinksByIds(ids, null);
        if (linkCount > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.TDHBAWALACBD"));
        }
        //TODO 判断是否存在关联的rping任务
        int rpingTaskCount = deviceDao.queryRpingDevInfoByDevId(ids);
        if (rpingTaskCount > 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.RpingTask"));
        }

        //TODO 删除设备
        int sucCount = deviceDao.delete(ids);
        if (sucCount > 0) {
            //任务id写入待清除任务clean_task_excute表中
            deviceDao.batchInsertCleanTaskExcute(Lists.newArrayList(ids), new Date());
            /***
             *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
             *  具体的删除逻辑请参见类：
             *  @see DeviceDeleteEventServerImpl#handle(com.wdkj.plugs.devicediscover.service.impl.DeviceDeleteEventServerImpl.DeviceDeleteEvent)
             */
            deviceDeleteEventServer.delete(ids);
        }
        return sucCount;
    }

    @Override
    public void sendKafkaMessage(Integer[] ids) {
        if (ids != null && ids.length > 0) {
//        TODO 发送kafka成功，才删除设备
            for (Integer id : ids) {
                kafkaCode(id);
            }
        }
    }

    @Override
    public void deletePostChangeAlarmData(Integer[] ids) {
        // 表engine_alarm_derive_history、engine_alarm_derive 中的 rel_id 就是 端口所对应的设备ID
        // 删除端口状态改变告警信息
        // 13 端口状态变更告警
        List<Integer> relIds = Lists.newArrayList(ids);
        List<Integer> alarmTypes = Lists.newArrayList(13);
        // 主表的ID
        List<Integer> alarmIdAll = deviceDao.getEngineAlarmIdByDevId(relIds, alarmTypes);
        if (!CollectionUtils.isEmpty(alarmIdAll)) {

            List<List<Integer>> lists = Lists.partition(alarmIdAll, FIGURE_500);

            for (List<Integer> idAll : lists) {
                // 删除告警表
                deviceDao.deleteEngineAlarmByAlarmIds(idAll, alarmTypes, FIGURE_0);
                deviceDao.deleteEngineAlarmDeriveHistoryByAlarmIds(alarmIdAll, alarmTypes, FIGURE_0);

                // 删除历史表
                deviceDao.deleteEngineAlarmByAlarmIds(idAll, alarmTypes, FIGURE_1);
                deviceDao.deleteEngineAlarmDeriveHistoryByAlarmIds(alarmIdAll, alarmTypes, FIGURE_1);

            }
        }
//        deviceDao.deleteEngineAlarmByDevIds(relIds, alarmTypes, FIGURE_0);
//        deviceDao.deleteEngineAlarmDeriveHistoryByDevIds(relIds, alarmTypes, FIGURE_0);
//
//
//
//        deviceDao.deleteEngineAlarmByDevIds(relIds, alarmTypes, FIGURE_1);
//        deviceDao.deleteEngineAlarmDeriveHistoryByDevIds(relIds, alarmTypes, FIGURE_1);

    }

    @Override
    public void deleteAlarmDataOther(Integer[] ids) {
        // 删除 端口拥塞告警和端口状态改变告警
        // 查询设置对应的所有的端口ID
        // 10 端口流量告警
        // 12 设备非法接入告警
        // 14 端口双工告警
        List<Integer> devIds = Lists.newArrayList(ids);
        List<Integer> postIds = deviceDao.getDevicePostIdByDevId(devIds);
        if (!CollectionUtils.isEmpty(postIds)) {
            // 查询端口所对应的告警主表ID
            List<Integer> alarmTypes = Lists.newArrayList(10, 12, 14);
            // 主表的ID
            List<Integer> alarmIdAll = deviceDao.getEngineAlarmIdByDevId(postIds, alarmTypes);
            if (!CollectionUtils.isEmpty(alarmIdAll)) {
                List<List<Integer>> lists = Lists.partition(alarmIdAll, FIGURE_500);

                for (List<Integer> idAll : lists) {
                    // 删除告警表
                    deviceDao.deleteEngineAlarmByAlarmIds(idAll, alarmTypes, FIGURE_0);
                    deviceDao.deleteEngineAlarmDeriveHistoryByAlarmIds(alarmIdAll, alarmTypes, FIGURE_0);

                    // 删除历史表
                    deviceDao.deleteEngineAlarmByAlarmIds(idAll, alarmTypes, FIGURE_1);
                    deviceDao.deleteEngineAlarmDeriveHistoryByAlarmIds(alarmIdAll, alarmTypes, FIGURE_1);

                }
            }

//            // 删除告警表
//            deviceDao.deleteEngineAlarmByPostIds(postIds, alarmTypes, FIGURE_0);
//            deviceDao.deleteEngineAlarmDeriveHistoryByPostIds(postIds, alarmTypes, FIGURE_0);
//
//            // 删除历史表
//            deviceDao.deleteEngineAlarmByPostIds(postIds, alarmTypes, FIGURE_1);
//            deviceDao.deleteEngineAlarmDeriveHistoryByPostIds(postIds, alarmTypes, FIGURE_1);

        }

        List<Integer> snmpRepeatIds = deviceDao.getSnmpRpeatByDevId(devIds);
        if (!CollectionUtils.isEmpty(snmpRepeatIds)) {
            // 删除所有的 设备关联的中继信息告警
            List<OperatorMessage> operatorMessages = new LinkedList<>();
            for (Integer diaId : snmpRepeatIds) {
                OperatorMessage operatorMessage = deviceMangerOperatorMessageService.saveDeleteMessage(diaId, 1);
                operatorMessages.add(operatorMessage);
            }
            deviceMangerOperatorMessageMapper.batchInsertOperatorMessage(operatorMessages);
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
        param.put("type", 0);
        param.put("create_ts", DateUtil.getNowTime());
        paramMap.add("topic", topic);
        paramMap.add("queryParam", param);
        ResponseEntity<Result> entity = restTemplate.postForEntity(testserverip, paramMap, Result.class);
        if (entity == null || entity.getBody() == null) {
            return 0;
        }
        return entity.getBody().getCode();
    }

    /**
     * 删除线路表、端口表、mac表、arp表、端口关系表
     *
     * @param devIds
     */
    private void deleteAssociationData(Integer[] devIds, Integer[] portIds) {
        deviceDao.deletePhysicTopoLinksByIds(devIds, portIds);
        deviceDao.deleteSnmpDevPortByIds(devIds, portIds);
        deviceDao.deleteSnmpDevMacByIds(devIds, portIds);
        deviceDao.deleteSnmpDevArpByIds(devIds, portIds);
        deviceDao.deleteSnmpPortRelByIds(devIds, portIds);
    }

    @Override
    public Device getById(Integer id) {
        Device device = deviceDao.getById(id);
        if (device != null) {
            //保存用户输入的值
            device.copyAttribute();
        }

        return device;
    }

    @Override
    public void excelExport(DeviceQuery query, List<Integer> orgIds) throws IOException {

        try {
            String[] groupIds = null;
            if (StringUtils.isNotEmpty(query.getGroupIds())) {
                groupIds = query.getGroupIds().split(",");
            }
            query.setPageNo(1);
            query.setPageSize(100000);
            List<Device> deviceList = list(query, orgIds, groupIds);
            deviceList = deviceList.stream().filter(distinctByKey(b -> b.getGetherCode()
                    + b.getDeviceIp()))
                    .collect(Collectors.toList());
            List<List<Object>> excelList = new ArrayList<>();

            Map<Integer, String> deviceTypeMap = new HashMap<>();
            Map<Integer, String> deviceFactoryMap = new HashMap<>();
            deviceService.init();
            if (!CollectionUtils.isEmpty(deviceTypes)) {
                deviceTypeMap.putAll(deviceTypes.stream().collect(Collectors.toMap(DeviceType::getId, DeviceType::getName)));
            }
            if (!CollectionUtils.isEmpty(deviceFactorys)) {
                deviceFactoryMap.putAll(deviceFactorys.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName)));
            }

            deviceList.stream().forEach(k -> {
                List<Object> list = new ArrayList<>();

                String devName = k.getDeviceName();
                String sysName = k.getSysname();
                if (StringUtils.isNotEmpty(devName) && StringUtils.isNotEmpty(sysName)) {
                    devName = sysName + "(" + devName + ")";
                } else if (StringUtils.isEmpty(devName) && StringUtils.isNotEmpty(sysName)) {
                    devName = sysName;
                }

                list.add(k.getDeviceCode());
                list.add(devName);
                list.add(k.getShowDeviceIp());
//            list.add(DevTypeEnum.lable(k.getDeviceType()));
                list.add(deviceTypeMap.getOrDefault(k.getDeviceType(), ""));
                // TODO这里要修改
//                list.add(DevFactoryEnum.lable(k.getFactory()));
                list.add(deviceFactoryMap.getOrDefault(k.getFactory(), ""));
                list.add(k.getShowDeviceModel());
                list.add(k.getOrgName());
                list.add(k.getGroupName());
                list.add(k.getGetherName());
                list.add(MaintainLevelEnum.lable(k.getMaintainLevel()));
                list.add(k.getPortNum());
                list.add(k.getStatus() == 0 ? DevStatusEnum.lable(0) : k.getStatus() == 1 ? DevStatusEnum.lable(1) : DevStatusEnum.lable(2));
                list.add(k.getVoucherName());
                list.add(k.getTsVoucherName());
                excelList.add(list);
            });

            List<String> titleList = getCreateTitleList();
            excelFile(response, titleList, excelList, "fileTemplate/template.xlsx", 0);
        } catch (Exception e) {
            throw e;
        } finally {
            deviceService.clear();
        }

    }

    @Override
    public void download(HttpServletResponse response) throws IOException {

        String fileName = "fileTemplate/deviceInfo.xlsx";

        if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
            fileName = "fileTemplate/deviceInfo_en.xlsx";
        }

        deviceExcelTemplateService.downloadTemplate(response, fileName);
    }

    @Override
    public VExcel readExcel(MultipartFile file, HttpServletRequest request) throws Exception {

        InputStream inputStream = file.getInputStream();
        //解析excel数据
        List<List<Object>> excelList = getExcelList(inputStream);
        //获取表头
        List<Object> title = excelList.get(1);
        //移除表头
        excelList.remove(0);
        excelList.remove(0);

        //补全空数据
        excelList = makeUp(title, excelList);
        User user = Context.getCurrentUser(request);
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        //数据校验与封装
        return verificationAndEncapsulation(title, excelList, orgIds);

    }

    @Override
    public List<List<Object>> getExcleList(MultipartFile file) {
        try {
            InputStream inputStream = file.getInputStream();
            return ExcelUtils.readXlsxFirstSheet(inputStream);
        } catch (IOException e) {
            e.printStackTrace();
        }
        return null;
    }

    /**
     * 具体逻辑处理
     *
     * @param excelList
     */
    private VExcel verificationAndEncapsulation(List<Object> title, List<List<Object>> excelList, List<Integer> orgIds) {

        try {
            //TODO 数据校验与封装逻辑待处理
            title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
            VExcel excelPojo = new VExcel();
            List<List<Object>> repeatVoList = new ArrayList<>();
            List<List<Object>> completeList = new ArrayList<>();
            deviceService.init();
            DeviceImportVerifyServiceImpl.QueryDeviceDTO queryData
                    = deviceImportVerifyService.queryData(orgIds);
            Map<String, String> map = new HashMap<>();
            for (int i = 0; i < excelList.size(); i++) {
                List<Object> list = excelList.get(i);
                List<Object> checkdata = checkdata(list, orgIds, map, queryData);
                if (checkdata != null) {
                    checkdata.add(i + 1);
                    repeatVoList.add(checkdata);
                } else {
                    completeList.add(list);
                }
            }
            excelPojo.setExcleList(completeList);
            excelPojo.setRepeatVoList(repeatVoList);
            return excelPojo;
        } catch (Exception e) {
            throw e;
        } finally {
            deviceService.clear();
        }
    }

    public List<Object> checkdata(List<Object> data,
                                  List<Integer> orgIds, Map<String, String> map,
                                  DeviceImportVerifyServiceImpl.QueryDeviceDTO queryData) {

        // 机构，分组，设备code，设备IP，设备产商，设备型号
        String errorMsg = "";
        Device device = new Device();
        //机构
        String orgName = addsCheckOrg(device, data, orgIds, queryData.getUserOrgList());
        if (StringUtils.isNotEmpty(orgName)) {
            errorMsg = orgName + "；" + errorMsg;
        }
        //采集器编号
        String getherCode = addsCheckGetherCode(device, data, orgIds, queryData.getGetherList());
        if (StringUtils.isNotEmpty(getherCode)) {
            errorMsg = getherCode + "；" + errorMsg;
        }
        //分组
        String group = addsCheckGroup(device, data, queryData.getGroupList());
        if (StringUtils.isNotEmpty(group)) {
            errorMsg = group + "；" + errorMsg;
        }
        //设备编码
        String deviceCode = addsCheckDeviceCode(device, data, map, queryData.getDeviceCodeList());
        if (StringUtils.isNotEmpty(deviceCode)) {
            errorMsg = deviceCode + "；" + errorMsg;
        }
        //设备名称
        String deviceName = addsCheckDeviceName(device, data);
        if (StringUtils.isNotEmpty(deviceName)) {
            errorMsg = deviceName + "；" + errorMsg;
        }
        //设备IP
        String deviceIp = addsCheckDeviceIp(device, data, orgIds, queryData.getDeviceList());
        if (StringUtils.isNotEmpty(deviceIp)) {
            errorMsg = deviceIp + "；" + errorMsg;
        }
        //运维等级
        String maintainLevel = addsCheckMaintainLevel(device, data);
        if (StringUtils.isNotEmpty(maintainLevel)) {
            errorMsg = maintainLevel + "；" + errorMsg;
        }
        //设备厂商
        String factory = addsCheckFactory(device, data);
        if (StringUtils.isNotEmpty(factory)) {
            errorMsg = factory + "；" + errorMsg;
        }
        //设备型号
        String modelName = addsCheckModelName(device, data, queryData.getDeviceModelList());
        if (StringUtils.isNotEmpty(modelName)) {
            errorMsg = modelName + ";" + errorMsg;
        }
        //snmp凭证
        String voucherName = addsCheckVoucherName(device, data, orgIds, queryData.getDeviceVoucherList());
        if (StringUtils.isNotEmpty(voucherName)) {
            errorMsg = "SNMP" + voucherName + "；" + errorMsg;
        }
        //tssh凭证
        String tsshVoucherName = addsCheckTsshVoucherName(device, data, orgIds, queryData.getDeviceVoucherList());
        if (StringUtils.isNotEmpty(tsshVoucherName)) {
            errorMsg = "Telnet/SSH" + tsshVoucherName + "；" + errorMsg;
        }
        // 设备类型
        String deviceType = addsCheckDeviceType(device, data);
        if (StringUtils.isNotEmpty(deviceType)) {
            errorMsg = deviceType + "；" + errorMsg;
        }
        // 重复值校验
        String duplicateValue = duplicateValueCheck(data, map);
        if (StringUtils.isNotEmpty(duplicateValue)) {
            errorMsg = duplicateValue + "；" + errorMsg;
        }
        if (StringUtils.isNotEmpty(errorMsg)) {
            data.add(errorMsg);
            return data;
        }
        return null;
    }

    private List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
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
//                    list.set(j, replaceBlank(String.valueOf(obj)));
                    list.set(j, String.valueOf(obj));
                }

                //清空空数据
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));

        return excelList;
    }

    private static String replaceBlank(String str) {
        String dest = "";
        if (str != null) {
            Matcher m = P3.matcher(str);
            dest = m.replaceAll("");
        }
        return dest;
    }

    private List<List<Object>> getExcelList(InputStream inputStream) throws Exception {

        List<List<Object>> excelList = ExcelUtils.readXlsxFirstSheet(inputStream);
        List<Object> title = new ArrayList<>();
        for (Object obj : excelList.get(1)) {
            if (StringUtils.isNotEmpty((String) obj)) {
                title.add(String.valueOf(obj));
            }
        }
        checkTitleList(title);
        return excelList;
    }

    private void checkTitleList(List<Object> titleList) throws Exception {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.isEmpty()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.THINF"));
        }

        if (titleTemplateList == null || titleTemplateList.isEmpty()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        }

        if (titleList.size() != titleTemplateList.size()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        }

        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                throw new Exception(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
        }
    }

    @Override
    public String getTemplatePath() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return "fileTemplate/deviceInfo_en.xlsx";
        }
        return "fileTemplate/deviceInfo.xlsx";
    }

    @Override
    public List<String> getTitleList() throws IOException {
        String fileName = getTemplatePath();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
        } catch (Exception e) {
            logger.info("GetResource[ClassPathResource] deviceInfo.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + fileName;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        List<List<Object>> excelTemplate = ExcelUtils.readXlsxFirstSheet(is);
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(1)) {
            if (StringUtils.isNotEmpty((String) obj)) {
                title.add(String.valueOf(obj));
            }
        }
        return title;
    }

    @Override
    public void repeatExcelExport(HttpServletResponse res, String jsonStr) {
        JSONObject jsonObject = JSON.parseObject(jsonStr);
        VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
        List<String> titleList = null;
        try {
            titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titleList.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
            titleList.add(localeMessage.getMessage("deviceDiscover.DeviceName"));
            titleList.add(localeMessage.getMessage("interfaceManager.ErrorDetails"));//添加错误详情
            List<List<Object>> repeatVoList = new ArrayList<>();
            for (List<Object> list : excelPojo.getRepeatVoList()) {
//                if (list.size() > titleList.size()) {
//                    list.remove(list.size() - 1);
//                }
                List<Object> newList = new ArrayList<>();
                newList.add(list.get(0));
                newList.add(list.get(5));
                newList.add(list.get(4));
                newList.add(list.get(12));
                repeatVoList.add(newList);
            }
            excelFile(res, titleList, repeatVoList, "fileTemplate/template.xlsx", 0);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }

    private List<String> getCreateTitleList() {

        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("deviceDiscover.equipmentNumber"));
        title.add(localeMessage.getMessage("deviceDiscover.DeviceNamealias"));
        title.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
        title.add(localeMessage.getMessage("deviceDiscover.EquipmentType"));
        title.add(localeMessage.getMessage("deviceDiscover.EM"));
        title.add(localeMessage.getMessage("deviceDiscover.DeviceModel"));
        title.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
        title.add(localeMessage.getMessage("analysis.Group"));
        title.add(localeMessage.getMessage("deviceDiscover.Collector"));
        title.add(localeMessage.getMessage("deviceDiscover.operationLevel"));
        title.add(localeMessage.getMessage("deviceDiscover.port"));
        title.add(localeMessage.getMessage("deviceDiscover.monitoringStatus"));
        //新加SNMP凭证和Telnet/SSH凭证
        title.add(localeMessage.getMessage("device.discovery.snmp.credential"));
        title.add(localeMessage.getMessage("device.discovery.tssh.credential"));
        return title;
    }


    private void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String
            filename, int flag) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=deviceInfo.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] deviceInfo.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        if (flag == 0) {
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        } else {
            ExcelUtils.devWriteDataToWorkbook(title, list, book, 0);
        }

        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }


    /**
     * 数据校验
     *
     * @param device
     */
    private void valitedData(Device device) {

        String name = device.getDeviceName();
        String groupIds = device.getGroupIds();
        Integer voucherId = device.getVoucherId();

        if (!StringUtils.isEmpty(name)) {

            if (name.length() > FIGURE_100) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.DNILT1C"));
            }

            // 中文版本验证空格和特殊字符
            LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
            if (LanguageEnum.CHINESE.equals(localeEnum)) {

                //不能有空格
//                if (name.contains(SPACE)) {
//                    throw new ParamException(localeMessage.getMessage("deviceDiscover.DNCHS"));
//                }
                //不能有特殊字符 ~!@#$%^&*()_+<>:”{}|
//                String pattern = ".*[*?!&￥$%^#/@\";:><\\]\\[}{\\=+\\\\|》《。，、？’‘“”~`].*$";
//                if (Pattern.matches(pattern, name)) {
//                    throw new ParamException(localeMessage.getMessage("deviceDiscover.DNCHSC"));
//                }
            }
        }

        if (!StringUtils.isEmpty(groupIds)) {
            String[] split = groupIds.split(",");
            for (String str : split) {
                boolean matches = str.matches(BaseConstant.POSITIVE);
                if (!matches) {
                    throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCGI"));
                }
            }
        }

        if (voucherId != null) {
            boolean matches = voucherId.toString().matches(BaseConstant.POSITIVE);
            if (!matches) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PECC"));
            }
        }

        if (StringUtils.isNotEmpty(device.getDeviceCode())) {
            if (device.getDeviceCode().length() > FIGURE_30) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.DNILT1C"));
            }
            Integer count = deviceDao.queryByCode(device.getDeviceCode(), device.getId());
            if (count > 0) {
                throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCDN"));
            }
        }
        if (device.getId() != null) {
            String isExist = setInterfaces(device);
            if (StringUtils.isNotEmpty(isExist)) {
                throw new ParamException(isExist);
            }
        }

    }

    private void checkOrgId(Integer orgId) {
        Org org = iOrgQueryDao.findOrgById(orgId);
        if (org == null) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.PETCOI"));
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void adds(List<List<Object>> excelList, HttpServletRequest request, User user) {
        try {
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            DeviceImportVerifyServiceImpl.QueryDeviceDTO queryData
                    = deviceImportVerifyService.queryData(orgIds);

            deviceService.init();

            List<Device> deviceList = new LinkedList<>();
            // 生成code
            String yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
            // 最大的数据Id
            AtomicInteger deviceMaxId = new AtomicInteger(queryData.getDevideMaxId());
            for (List<Object> list : excelList) {
                Device device = new Device();
                device.setCreatorId(user.getId());
                device.setCreateTime(new Date());
                // 2024年4月25日 修改 18567 BUG
                // 如果设备类型 不填写，不能默认给一个未知的类型。
                //  device.setDeviceType(5);
                //机构
                String orgName = addsCheckOrg(device, list, orgIds, queryData.getUserOrgList());
                if (StringUtils.isNotEmpty(orgName)) {
                    throw new ParamException(orgName);
                }
                //采集器编号
                String getherCode = addsCheckGetherCode(device, list, orgIds, queryData.getGetherList());
                if (StringUtils.isNotEmpty(getherCode)) {
                    throw new ParamException(getherCode);
                }
                //分组
                String group = addsCheckGroup(device, list, queryData.getGroupList());
                if (StringUtils.isNotEmpty(group)) {
                    throw new ParamException(group);
                }
                //设备编码
                String deviceCode = addsCheckDeviceCode(device, list, null, queryData.getDeviceCodeList());
                if (StringUtils.isNotEmpty(deviceCode)) {
                    throw new ParamException(deviceCode);
                }
                //设备名称
                String deviceName = addsCheckDeviceName(device, list);
                if (StringUtils.isNotEmpty(deviceName)) {
                    throw new ParamException(deviceName);
                }
                //设备IP
                String deviceIp = addsCheckDeviceIp(device, list, orgIds, queryData.getDeviceList());
                if (StringUtils.isNotEmpty(deviceIp)) {
                    throw new ParamException(deviceIp);
                }
                //运维等级
                String maintainLevel = addsCheckMaintainLevel(device, list);
                if (StringUtils.isNotEmpty(maintainLevel)) {
                    throw new ParamException(maintainLevel);
                }
                //设备厂商
                String factory = addsCheckFactory(device, list);
                if (StringUtils.isNotEmpty(factory)) {
                    throw new ParamException(factory);
                }
                //设备型号
                String modelName = addsCheckModelName(device, list, queryData.getDeviceModelList());
                if (StringUtils.isNotEmpty(modelName)) {
                    throw new ParamException(modelName);
                }
                //snmp凭证
                String voucherName = addsCheckVoucherName(device, list, orgIds, queryData.getDeviceVoucherList());
                if (StringUtils.isNotEmpty(voucherName)) {
                    throw new ParamException(voucherName);
                }
                //Telnet/SSH
                String tsVoucherName = addsCheckTsshVoucherName(device, list, orgIds, queryData.getDeviceVoucherList());
                if (StringUtils.isNotEmpty(tsVoucherName)) {
                    throw new ParamException(tsVoucherName);
                }
                //设备类型
                String deviceType = addsCheckDeviceType(device, list);
                if (StringUtils.isNotEmpty(deviceType)) {
                    throw new ParamException(deviceType);
                }


                // 保存用户输入的值
                device.copyAttributeToShow();
                device.setDeviceIp(IpVerify.getShortIPv6(device.getDeviceIp()));

                String deviceModelCode = device.getDeviceModelCode();
                if (StringUtils.isNotBlank(deviceModelCode)) {
                    device.setDeviceModel(deviceModelCode);
                }
                // 设置设备的编码
                //如果设备编码为空，需要根据规则自动生成编码
                if (StringUtils.isBlank(device.getDeviceCode())) {
                    device.setDeviceCode(getBatchCode(device, yearMonthDay, deviceMaxId, queryData.getDeviceCodeList()));
                }

                deviceList.add(device);
            }

            if (!CollectionUtils.isEmpty(deviceList)) {

                /***
                 *  这里采用异步处理 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
                 *  具体的删除逻辑请参见类：
                 *  @see DeviceExcelImportEventServerImpl#handle(com.wdkj.plugs.devicediscover.service.impl.DeviceExcelImportEventServerImpl.DeviceImportEvent)
                 */
                excelImportEventServer.importExcel(deviceList);
            }
        } catch (Exception e) {
            logger.error("添加报错 ， error", e);
            throw new RuntimeException(e);
        } finally {
            deviceService.clear();
        }
    }

    private String getMaxIdCode(AtomicInteger atc) {
        String code = "";
        if (atc == null) {
            code = "00001";
            atc.set(1);
        } else {
            int maxId = atc.incrementAndGet();
            if (maxId < FIGURE_10) {
                code = "0000" + maxId;
            } else if (maxId < FIGURE_100) {
                code = "000" + maxId;
            } else if (maxId < FIGURE_1000) {
                code = "00" + maxId;
            } else if (maxId < FIGURE_10000) {
                code = "0" + maxId;
            } else if (maxId < FIGURE_100000) {
                code = "" + maxId;
            } else {
                code = "" + maxId;
            }
        }
        return code;
    }

    private String getBatchCode(Device device, String yearMonthDay, AtomicInteger deviceMaxId, Set<String> deviceCodeList) {
        if (StringUtils.isBlank(yearMonthDay)) {
            yearMonthDay = DateUtil.formatTime(new Date(), "yyyyMMdd");
        }
        String code = getMaxIdCode(deviceMaxId);
        String deviceTypeShowCode = "";
        String factoryShowCode = "";
        //查询设备类型用于生成设备规则的字段
        Integer deviceType = device.getDeviceType();
        DeviceType existsDeviceType = deviceTypes.stream().filter(dev -> {
            return Objects.equals(dev.getId(), deviceType);
        }).findFirst().orElse(null);
        if (Objects.nonNull(existsDeviceType)) {
            deviceTypeShowCode = existsDeviceType.getShowCode();
        }
        //查询设备厂商用于生成设备规则的字段
        Integer factory = device.getFactory();
        DeviceFactory deviceFactory = deviceFactorys.stream().filter(dev -> {
            return Objects.equals(dev.getId(), factory);
        }).findFirst().orElse(null);
        if (Objects.nonNull(deviceFactory)) {
            factoryShowCode = deviceFactory.getShowCode();
        }
        String deviceCodePrev = deviceTypeShowCode + factoryShowCode + yearMonthDay;
        String devideCode = deviceCodePrev + code;
        boolean contains = deviceCodeList.contains(devideCode);
        // 重新生成coe
        while (contains) {
            code = getMaxIdCode(deviceMaxId);
            devideCode = deviceCodePrev + code;
            contains = deviceCodeList.contains(devideCode);
        }
        return devideCode;
    }


    /**
     * 检查机构并赋值
     *
     * @param device
     * @param list
     * @param orgIds
     * @param orgList
     * @return
     */
    private String addsCheckOrg(Device device, List<Object> list, List<Integer> orgIds, List<Org> orgList) {

        if (Objects.isNull(list.get(0))) {
            return localeMessage.getMessage("deviceDiscover.PEO");
        }
        String orgName = String.valueOf(list.get(0));

        List<Org> orgListTemp = orgList.stream().filter(org -> {
            return StringUtils.equals(org.getOrgName(), orgName) &&
                    orgIds.contains(org.getId());
        }).collect(Collectors.toList());

//        List<Org> orgList = deviceDao.queryOrgByName(orgName, orgIds);

        if (orgListTemp == null || orgListTemp.size() == 0) {
            return localeMessage.getMessage("deviceDiscover.ODNE");
        }

        device.setOrgId(orgListTemp.get(0).getId());
        return "";
    }

    /**
     * 重复值校验
     *
     * @param map
     * @param list
     * @return
     */
    private String duplicateValueCheck(List<Object> list, Map<String, String> map) {
        // 机构加上设备IP判断重复
        if (ObjectUtils.isEmpty(map.get(list.get(0) + "_" + IpVerify.getShortIPv6(list.get(5).toString())))) {
            map.put(list.get(0) + "_" + list.get(5), "exist");
            return "";
        } else {
            return localeMessage.getMessage("deviceDiscover.duplicate");
        }
    }

    /**
     * 检查采集器编号并赋值
     *
     * @param device
     * @param list
     * @param getherList
     * @return
     */
    private String addsCheckGetherCode(Device device, List<Object> list, List<Integer> orgIds, List<SysGether> getherList) {

        if (Objects.isNull(list.get(1))) {
            return localeMessage.getMessage("deviceDiscover.PETCN");
        }
        String getherCode = String.valueOf(list.get(1));

        if (getherCode.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.DNILT1C");
        }

        // 用设备数据的机构Id
        Integer orgId = device.getOrgId();
        SysGether existsSysGether = getherList.stream().filter(sysGether -> {
            boolean equals = StringUtils.equals(sysGether.getCode(), getherCode);
            if (equals) {
                String authorizedOrgIds = sysGether.getAuthorizedOrgIds();
                if (StringUtils.isBlank(authorizedOrgIds)) {
                    return false;
                }
                List<Integer> getherOrgId = ListUtils.StringToList(authorizedOrgIds);
                return getherOrgId.contains(orgId);
            }
            return false;
        }).findAny().orElse(null);
//        Integer count = deviceDao.queryByGetherCodeAndAuthorizedOrg(getherCode, orgId);
        if (existsSysGether == null) {
            return localeMessage.getMessage("deviceDiscover.TCNDNE");
        }
        device.setGetherCode(getherCode);
        return "";
    }

    /**
     * 检查分组并赋值
     *
     * @param device
     * @param list
     * @param groupList
     * @return
     */
    private String addsCheckGroup(Device device, List<Object> list, List<Group> groupList) {

        if (Objects.isNull(list.get(FIGURE_2))) {
            return "";
        }
        String group = String.valueOf(list.get(2));
        if (StringUtils.isEmpty(group)) {
            return "";
        }
        if (group.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.Group");
        }
        String[] groupArr = group.split(",");
        Set<Integer> groupIds = new HashSet<>(10);
        Set<String> groupNames = new HashSet<>(10);
        for (String name : groupArr) {

//            Integer id = deviceDao.queryIdByGroup(name, device.getOrgId());

            Group existsGroup =
                    groupList.stream().filter(g -> {
                        return Objects.equals(device.getOrgId(), g.getOrgId()) &&
                                StringUtils.equals(name, g.getName());
                    }).findFirst().orElse(null);

//            deviceDao.queryIdByGroup(name, device.getOrgId());
            if (existsGroup == null) {
                groupNames.add(name);
                String error = CheckParamsUtils.checkStringLength(name, localeMessage.getMessage("group.GroupName"), 50);
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                    return error;
                }
//                return localeMessage.getMessage("deviceDiscover.GroupDoesNot");
            } else {
                groupIds.add(existsGroup.getId());
            }
        }
        if (!CollectionUtils.isEmpty(groupIds)) {
            device.setGroupIds(org.apache.commons.lang3.StringUtils.join(groupIds, ","));
        }
        if (!CollectionUtils.isEmpty(groupNames)) {
            device.setGroupNames(Lists.newArrayList(groupNames));
        }

        return "";
    }

    /**
     * 检查设备编码并赋值
     *
     * @param device
     * @param list
     * @param deviceCodeList
     * @return
     */
    private String addsCheckDeviceCode(Device device, List<Object> list, Map<String, String> map,
                                       Set<String> deviceCodeList) {

        if (ObjectUtils.isEmpty(list.get(FIGURE_3))) {
            return "";
        }

        String deviceCode = String.valueOf(list.get(3));

        if (deviceCode.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.DNILT1C");
        }

        if (map != null) {
            // read-excel校验
            if (map.get("devCode_" + deviceCode) == null) {
                map.put("devCode_" + deviceCode, "exist");
            } else {
                return localeMessage.getMessage("deviceDiscover.DDN");
            }
        }

//        Integer count = deviceDao.queryIdByDeviceCode(deviceCode);
        if (deviceCodeList.contains(deviceCode)) {
            return localeMessage.getMessage("deviceDiscover.DDN");
        }
        device.setDeviceCode(deviceCode);
        return "";
    }

    /**
     * 检查设备名称并赋值
     *
     * @param device
     * @param list
     * @return
     */
    private String addsCheckDeviceName(Device device, List<Object> list) {

        if (Objects.isNull(list.get(FIGURE_4))) {
            return "";
        }
        String deviceName = String.valueOf(list.get(4));
//        List<Device> devices = deviceDao.getDataByNameAndOrgId(deviceName,device.getOrgId());
//        if(devices != null && devices.size() > 0){
//            return "请输入正确的设备名称";
//        }
        //根据采集器编码、设备ip验证唯一
//        Integer count = deviceDao.devCheckUnique(device.getGetherCode(),device.getDeviceIp(),device.getId());
//        if(count > 0){
//            throw new ParamException("该设备已存在");
//        }
        if (deviceName.length() > FIGURE_100) {
            return localeMessage.getMessage("deviceDiscover.DNILT1C");
        }
        // 中文版本验证空格和特殊字符
//        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
//        if (LanguageEnum.CHINESE.equals(localeEnum)) {
        //不能有空格
//            if (deviceName.contains(SPACE)) {
//                return localeMessage.getMessage("deviceDiscover.DNCHS");
//            }
////        //不能有特殊字符 ~!@#$%^&*()_+<>:”{}|
//            String pattern = ".*[*?!&￥$%^#/@\";:><\\]\\[}{\\=+\\\\|》《。，、？’‘“”~`].*$";
//            if (Pattern.matches(pattern, deviceName)) {
//                return localeMessage.getMessage("deviceDiscover.DNCHSC");
//            }
//        }
        device.setDeviceName(deviceName);
        return "";
    }

    /**
     * 检查设备IP并赋值
     *
     * @param device
     * @param list
     * @param orgIds
     * @param deviceList
     * @return
     */
    private String addsCheckDeviceIp(Device device, List<Object> list, List<Integer> orgIds, List<Device> deviceList) {

        if (Objects.isNull(list.get(FIGURE_5))) {
            return localeMessage.getMessage("deviceDiscover.PETDI");
        }
        String getherCode = String.valueOf(list.get(1));
        String deviceIp = String.valueOf(list.get(5));
        if (!IPCheckUtil.isCorrectIp(deviceIp)) {
            return localeMessage.getMessage("deviceDiscover.PETCDI");
        }

        // 用简写来判断重复
        String shortDeviceIp = IpVerify.getShortIPv6(deviceIp);

//        List<Device> devices = deviceDao.getDataByIpAndOrgId(deviceIp,device.getOrgId());
//        if(devices != null && devices.size() > 0){
//            return "IP重复";
//        }

        Device existsDevice = deviceList.stream().filter(dev -> {
            return StringUtils.equals(dev.getGetherCode(), getherCode) &&
                    StringUtils.equals(dev.getDeviceIp(), shortDeviceIp) &&
                    (Objects.nonNull(device.getId()) ? Objects.equals(device.getId(), dev.getId()) : true);

        }).findAny().orElse(null);
        //根据采集器的授权机构、设备ip验证唯一
//        Integer count = deviceDao.devCheckUnique(getherCode, shortDeviceIp, device.getId());
        if (existsDevice != null) {
            return localeMessage.getMessage("deviceDiscover.TDAE");
        }
        device.setDeviceIp(deviceIp);
        return "";
    }

    /**
     * 检查运维等级并赋值
     *
     * @param device
     * @param list
     * @return
     */
    private String addsCheckMaintainLevel(Device device, List<Object> list) {

        if (Objects.isNull(list.get(FIGURE_6))) {
            return localeMessage.getMessage("deviceDiscover.PETOAML");
        }
        String maintainLevel = String.valueOf(list.get(6));
        if (Objects.equals(MaintainLevelEnum.lable(FIGURE_1), maintainLevel)) {
            device.setMaintainLevel(1);
        } else if (Objects.equals(MaintainLevelEnum.lable(FIGURE_2), maintainLevel)) {
            device.setMaintainLevel(2);
        } else if (Objects.equals(MaintainLevelEnum.lable(FIGURE_3), maintainLevel)) {
            device.setMaintainLevel(3);
        } else {
            return localeMessage.getMessage("deviceDiscover.OAMLCOBLOTOT");
        }
        return "";
    }

    /**
     * 检查设备厂商并赋值
     *
     * @param device
     * @param list
     * @return
     */
    private String addsCheckFactory(Device device, List<Object> list) {

        if (Objects.isNull(list.get(FIGURE_7))) {
            return "";
//            return localeMessage.getMessage("deviceDiscover.PETDM");
        }

        Object o = list.get(FIGURE_7);
        if (Objects.isNull(o) || org.apache.commons.lang3.StringUtils.isBlank(o.toString())) {
            return "";
        }

        String factoryName = String.valueOf(list.get(7));
        if (factoryName.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.manufacturer");
        }
        DeviceFactory existsDeviceFactory = deviceFactorys.stream().filter(deviceFactory -> {
            return StringUtils.equals(deviceFactory.getName(), factoryName);
        }).findAny().orElse(null);
//        Integer id = deviceDao.queryIdByFactoryName(factoryName);
        if (existsDeviceFactory == null) {
            return localeMessage.getMessage("deviceDiscover.EMDNE");
        }
        device.setFactory(existsDeviceFactory.getId());
        return "";
    }

    /**
     * 检查设备型号并赋值
     *
     * @param device
     * @param list
     * @param deviceModelList
     * @return
     */
    private String addsCheckModelName(Device device, List<Object> list, List<DeviceModel> deviceModelList) {

        if (Objects.isNull(list.get(FIGURE_8))) {
            return "";
//            return localeMessage.getMessage("deviceDiscover.PETDM");
        }


        Object o = list.get(FIGURE_8);
        if (Objects.isNull(o) || org.apache.commons.lang3.StringUtils.isBlank(o.toString())) {
            return "";
        }


        // 设备型号 是根据 设备类型 和 设备厂商 组合查询的数据
        // 设备类型
        Integer deviceType = -1;
        String deviceTypeName = String.valueOf(list.get(FIGURE_11));
        DeviceType deviceTypeObj = this.deviceTypes.stream().filter(dt -> {
            return Objects.equals(deviceTypeName, dt.getName());
        }).findFirst().orElse(null);
        if (deviceTypeObj != null) {
            deviceType = deviceTypeObj.getId();
        }

        // 设备型号
        String modelName = String.valueOf(list.get(8));

        Integer finalDeviceType = deviceType;
        DeviceModel existsDeviceModel = deviceModelList.stream().filter(deviceModel -> {
            return StringUtils.equals(deviceModel.getName().trim(), modelName.trim()) &&
                    Objects.equals(finalDeviceType, deviceModel.getDeviceType());
        }).findAny().orElse(null);
//        Integer count = deviceDao.queryIdByModelName(modelName, null, deviceType);
        if (existsDeviceModel == null) {
            return localeMessage.getMessage("deviceDiscover.DMDNE");
        }

        // 设备厂商
        Integer factory = device.getFactory();
        if (factory == null) {
            // 设置个默认值
            factory = -1;
        }
        Integer finalFactory = factory;
        existsDeviceModel = deviceModelList.stream().filter(deviceModel -> {
            return StringUtils.equals(deviceModel.getName().trim(), modelName.trim()) &&
                    Objects.equals(finalDeviceType, deviceModel.getDeviceType()) &&
                    Objects.equals(finalFactory, deviceModel.getDeviceFactory());
        }).findAny().orElse(null);
//        Integer count1 = deviceDao.queryIdByModelName(modelName, factory, deviceType);
        if (existsDeviceModel == null) {
            return localeMessage.getMessage("deviceDiscover.DMMDNM");
        }


        device.setDeviceModel(modelName);
        device.setShowDeviceModel(modelName);
        device.setDeviceModelCode(existsDeviceModel.getCode());
        device.setModelId(existsDeviceModel.getId());
        return "";
    }

    /**
     * 检查凭证并赋值
     *
     * @param device
     * @param list
     * @param deviceVoucherList
     * @return
     */
    private String addsCheckVoucherName(Device device, List<Object> list, List<Integer> orgIds, List<DeviceVoucher> deviceVoucherList) {
        if (Objects.isNull(list.get(FIGURE_9))) {
            return "";
        }
        Object o = list.get(FIGURE_9);
        if (Objects.isNull(o) || org.apache.commons.lang3.StringUtils.isBlank(o.toString())) {
            return "";
        }
        String voucherName = String.valueOf(list.get(9));
        if (voucherName.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.voucherName");
        }
        List<Integer> ids = getDeviceVoucherList(voucherName, orgIds, deviceVoucherList);
        if (CollectionUtils.isEmpty(ids)) {
            return localeMessage.getMessage("deviceDiscover.CDNE");
        }
        // 如果有多条
        if (ids.size() > FIGURE_1) {
            // 获取自生机构的凭证
            ids = getDeviceVoucherList(voucherName, Lists.newArrayList(device.getOrgId()), deviceVoucherList);
            if (CollectionUtils.isEmpty(ids)) {
                return localeMessage.getMessage("deviceDiscover.CDNE");
            }
            if (ids.size() > FIGURE_1) {
                return localeMessage.getMessage("deviceDiscover.CDNE_REPEAT");
            }
        }
        device.setVoucherId(ids.get(0));
        return "";
    }

    private List<Integer> getDeviceVoucherList(String voucherName, List<Integer> orgIds, List<DeviceVoucher> deviceVoucherList) {
        List<Integer> ids = deviceVoucherList.stream().filter(deviceVoucher -> {
            return StringUtils.equals(deviceVoucher.getName(), voucherName) &&
                    Objects.equals(deviceVoucher.getVoucherType(), 3) &&
                    orgIds.contains(deviceVoucher.getOrgId());
        }).map(DeviceVoucher::getId).collect(Collectors.toList());
//        List<Integer> ids = deviceDao.queryIdByVoucherNameAndType(voucherName, orgIds, 3);
        return ids;
    }

    private List<Integer> getDeviceVoucherTsshList(String voucherName, List<Integer> orgIds, List<DeviceVoucher> deviceVoucherList) {
        List<Integer> ids = deviceVoucherList.stream().filter(deviceVoucher -> {
            return StringUtils.equals(deviceVoucher.getName(), voucherName) &&
                    Objects.equals(deviceVoucher.getVoucherType(), 1) &&
                    orgIds.contains(deviceVoucher.getOrgId());
        }).map(DeviceVoucher::getId).collect(Collectors.toList());
//       //        List<Integer> ids = deviceDao.queryIdByVoucherNameAndType(voucherName, orgIds, 1);
        return ids;
    }

    private String addsCheckTsshVoucherName(Device device, List<Object> list, List<Integer> orgIds, List<DeviceVoucher> deviceVoucherList) {
        if (Objects.isNull(list.get(FIGURE_10))) {
            return "";
        }
        Object o = list.get(FIGURE_10);
        if (Objects.isNull(o) || org.apache.commons.lang3.StringUtils.isBlank(o.toString())) {
            return "";
        }
        String voucherName = String.valueOf(list.get(FIGURE_10));
        if (voucherName.length() > FIGURE_50) {
            return localeMessage.getMessage("deviceDiscover.voucherName");
        }
        List<Integer> ids = getDeviceVoucherTsshList(voucherName, orgIds, deviceVoucherList);
//        List<Integer> ids = deviceDao.queryIdByVoucherNameAndType(voucherName, orgIds, 1);
        if (CollectionUtils.isEmpty(ids)) {
            return localeMessage.getMessage("deviceDiscover.CDNE");
        }
        if (ids.size() > FIGURE_1) {
            // 获取自生机构的凭证
            ids = getDeviceVoucherTsshList(voucherName, Lists.newArrayList(device.getOrgId()), deviceVoucherList);
            if (CollectionUtils.isEmpty(ids)) {
                return localeMessage.getMessage("deviceDiscover.CDNE");
            }
            if (ids.size() > FIGURE_1) {
                return localeMessage.getMessage("deviceDiscover.CDNE_REPEAT");
            }
        }
        device.setTsVoucherId(ids.get(0));
        return "";
    }

    /**
     * 检查设备类型并赋值
     *
     * @param device
     * @param list
     * @return
     */
    private String addsCheckDeviceType(Device device, List<Object> list) {
        if (ObjectUtils.isEmpty(list.get(FIGURE_11))) {
            return "";
        }

        Object o = list.get(FIGURE_11);
        if (Objects.isNull(o) || org.apache.commons.lang3.StringUtils.isBlank(o.toString())) {
            return "";
        }

        String deviceTypeName = String.valueOf(list.get(FIGURE_11));
        DeviceType deviceType = this.deviceTypes.stream().filter(dt -> {
            return Objects.equals(deviceTypeName, dt.getName());
        }).findFirst().orElse(null);
        if (deviceType == null) {
            //         不存在就创建

//
//            //验证目标类型
//            String error = CheckParamsUtils.checkStringLength(deviceTypeName, localeMessage.getMessage("deviceDiscover.EquipmentType"), FIGURE_40);
////            String error = CheckParamsUtils.checkStringLength(deviceTypeName, localeMessage.getMessage("deviceDiscover.DeviceType"), FIGURE_40);
//            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
//                return error;
//            }
//            device.setAddDestTypeName(deviceTypeName);
//            device.setDeviceType(null);
            return localeMessage.getMessage("deviceDiscover.devType");
        } else {
            device.setDeviceType(deviceType.getId());
            device.setAddDestTypeName(null);
            return "";
        }
    }

    @Override
    public PageList<DeviceRestartLog> queryRestartLog(DeviceRestartLogQuery query) {
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<DeviceRestartLog> page = deviceRestartLogMapper.page(query, pageBounds);
        if (!CollectionUtils.isEmpty(page)) {
            page.forEach(deviceRestartLog -> {
                Integer restartTs = deviceRestartLog.getRestartTs();
                if (Objects.nonNull(restartTs) && restartTs >= 0) {
                    deviceRestartLog.setRestartTime(DateUtil.timeStampToDateStr(restartTs * 1000L, DateUtil.YYYYMMDDHHMMSS));
                }

                Integer currentGetherTs = deviceRestartLog.getCurrentGetherTs();
                if (Objects.nonNull(currentGetherTs) && currentGetherTs >= 0) {
                    deviceRestartLog.setCurrentGetherTime(DateUtil.timeStampToDateStr(currentGetherTs * 1000L, DateUtil.YYYYMMDDHHMMSS));
                }

                if (Objects.nonNull(deviceRestartLog.getLastGetherValue())) {
                    deviceRestartLog.setLastGetherValueStr(DateUtil.secondToTime(Long.valueOf(deviceRestartLog.getLastGetherValue())));
                }

                Integer lastGetherTs = deviceRestartLog.getLastGetherTs();
                if (Objects.nonNull(lastGetherTs) && lastGetherTs >= 0) {
                    deviceRestartLog.setLastGetherTime(DateUtil.timeStampToDateStr(lastGetherTs * 1000L, DateUtil.YYYYMMDDHHMMSS));
                }

                if (Objects.nonNull(deviceRestartLog.getCurrentGetherValue())) {
                    deviceRestartLog.setCurrentGetherValueStr(DateUtil.secondToTime(Long.valueOf(deviceRestartLog.getCurrentGetherValue())));
                }

            });
        }
        return page;
    }

    @Override
    public void destroy() throws Exception {
        deviceService.clear();
    }

    @Override
    public void afterPropertiesSet() throws Exception {
        deviceService.init();
    }
}
