package com.wdkj.plugs.netdiscover.service.impl;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.model.bo.NetDataDiscoverQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.to.NetDataDiscoverResult;
import com.wdkj.plugs.netdiscover.dao.mysql.NetDataDiscoverDao;
import com.wdkj.plugs.netdiscover.service.INetDataDiscoverDeviceService;
import com.wdkj.plugs.netdiscover.service.INetDataDiscoverService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.string.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author xiewenjie
 * @date 2022/4/26  16:17
 */
@Service
public class NetDataDiscoverServiceImpl implements INetDataDiscoverService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(NetDataDiscoverServiceImpl.class);

    @Autowired
    private NetDataDiscoverDao netDataDiscoverDao;
    @Autowired
    private RestTemplate restTemplate;
    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;

    @Resource
    private INetDataDiscoverDeviceService netDataDiscoverDeviceService;
    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Override
    public PageList<NetDataDiscoverResult> getPageList(NetDataDiscoverQuery discover, Integer pageNo, Integer pageSize, Integer creatorId) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        PageList<NetDataDiscoverResult> page = null;
        if (languageEnum.getCode() == 2) {
            page = netDataDiscoverDao.getPageList(discover, pageBounds, creatorId, 2);
        } else {
            page = netDataDiscoverDao.getPageList(discover, pageBounds, creatorId, 1);
        }
        if (!CollectionUtils.isEmpty(page)) {
            //处理回显最新的变化
            List<Integer> ids = page.stream().map(netdata->netdata.getId()).collect(Collectors.toList());
            List<NetDataDiscoverChangesRecord> netDataDiscoverChangesRecords = netDataDiscoverDao.findNetDataDiscoverChangesRecordByIds(ids);
            Map<Integer,String> netDataDiscoverChangesRecordMap = new HashMap<>();
            if(!CollectionUtils.isEmpty(netDataDiscoverChangesRecords)){
                for (NetDataDiscoverChangesRecord netDataDiscoverChangesRecord:netDataDiscoverChangesRecords) {
                    String changeContent = NetDataDiscoverChangesTypeEnum.lable(netDataDiscoverChangesRecord.getChangeType())+":"+netDataDiscoverChangesRecord.getChangeContent();
                    netDataDiscoverChangesRecordMap.put(netDataDiscoverChangesRecord.getNetDataDiscoverId(),changeContent);
                }
            }
            page.forEach(netDataDiscoverResult -> {
                if(null != netDataDiscoverChangesRecordMap.get(netDataDiscoverResult.getId())){
                    netDataDiscoverResult.setLatestChanges(netDataDiscoverChangesRecordMap.get(netDataDiscoverResult.getId()));
                }
                String failInfo = netDataDiscoverResult.getFailInfo();
                if (org.apache.commons.lang3.StringUtils.isNotBlank(failInfo)) {
                    String[] failInfoStrs = org.apache.commons.lang3.StringUtils.split(failInfo, BaseConstant.TAB_KEY);
                    if (Objects.nonNull(failInfoStrs) && failInfoStrs.length > 0) {
                        StringBuffer buffer = new StringBuffer();
                        for (String der : failInfoStrs) {
                            String message = EnumTypeHandleUtils.getMessage(der.trim());
                            buffer.append(message);
                            LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
                            if (LanguageEnum.ENGLISH.equals(localeEnum)) {
                                buffer.append(" ");
                            }
                        }
                        netDataDiscoverResult.setFailInfo(buffer.toString());
                    } else {
                        netDataDiscoverResult.setFailInfo(EnumTypeHandleUtils.getMessage(failInfo));
                    }
                }
            });
        }
        return page;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result update(NetDataDiscover netDataDiscover, User user) {
        NetDataDiscover netDataDiscover1 = netDataDiscoverDao.queryInfoById(Integer.valueOf(netDataDiscover.getId()));
        if (netDataDiscover1 == null) {
            return new Result(MessageEnum.IS_NOT_EXIST);
        }
        /*List<Integer> orgIds = getUserOrgIds(user);
        if(!orgIds.contains(netDataDiscover1.getOrgId())){
            return new Result(MessageEnum.ID_NOT_BELONG_ENTERPRISE);
        }*/

        // 添加自定义设备类型
        DeviceType deviceType = netDataDiscoverDeviceService.saveNetDeviceType(netDataDiscover);
        if(Objects.nonNull(deviceType)){
            netDataDiscover.setDeviceType(String.valueOf(deviceType.getId()));
        }
        netDataDiscoverDao.updateByPrimaryKey(netDataDiscover);
        //自动发现数据已生成任务再修改发现数据中的设备类型，拨测任务中的目标设备没有同步更新
        if (StringUtils.isNotEmpty(netDataDiscover.getDeviceType()) && StringUtils.isNotEmpty(netDataDiscover1.getTaskCode())) {
            Map<String, Object> sysDialConfig = netDataDiscoverDao.getSysDialConfigByTaskCode(netDataDiscover1.getTaskCode(), netDataDiscover1.getOrgId());
            if (null != sysDialConfig) {
                /*if(!netDataDiscover.getDeviceType().equals(sysDialConfig.get("destType").toString())){*/
                Integer destType = StringUtils.isNotEmpty(netDataDiscover.getDeviceType()) ? Integer.parseInt(netDataDiscover.getDeviceType()) : null;
                netDataDiscoverDao.updateSysDialConfigByIdAndDeviceType(sysDialConfig.get("id").toString(), destType);
                /*}*/
            }
        }
        LogContent data = new LogContent();
        data.setId(netDataDiscover.getId() != null ? String.valueOf(netDataDiscover.getId()) : "");
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public Result createTasks(List<NetDataDiscover> netDataDiscovers, User user) {
        for (NetDataDiscover netDataDiscover : netDataDiscovers) {
            NetDataDiscover netDataDiscover1 = netDataDiscoverDao.queryInfoById(Integer.valueOf(netDataDiscover.getId()));
            if (netDataDiscover1 == null) {
                return new Result(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            // 判断作业时间段是否有重复 每一个时间段都和当前选择的其他时间段比较看是否有重复
            List<String> listTimeSlot = Arrays.asList(netDataDiscover.getTimeSlot().split(","));
            for (int j = 0; j < listTimeSlot.size(); j++) {
                for (int i = j; i < listTimeSlot.size() - 1; i++) {
                    if (j == listTimeSlot.size() - 1) {
                        break;
                    }
                    String timeSlotStart = listTimeSlot.get(j).split("-")[0];
                    String timeSlotEnd = listTimeSlot.get(j).split("-")[1];
                    if (timeSlotStart.startsWith("0")) { // 如果是0开头的去掉0，转换为int数组比较不能0开头
                        timeSlotStart = timeSlotStart.substring(1, timeSlotStart.length());
                    }
                    if (timeSlotEnd.startsWith("0")) {
                        timeSlotEnd = timeSlotEnd.substring(1, timeSlotEnd.length());
                    }
                    String timeSlotStart1 = listTimeSlot.get(i + 1).split("-")[0];
                    String timeSlotEnd1 = listTimeSlot.get(i + 1).split("-")[1];
                    if (timeSlotStart1.startsWith("0")) {
                        timeSlotStart1 = timeSlotStart1.substring(1, timeSlotStart1.length());
                    }
                    if (timeSlotEnd1.startsWith("0")) {
                        timeSlotEnd1 = timeSlotEnd1.substring(1, timeSlotEnd1.length());
                    }
                    if (judge(new int[]{Integer.valueOf(timeSlotStart), Integer.valueOf(timeSlotEnd)}, new int[]{Integer.valueOf(timeSlotStart1), Integer.valueOf(timeSlotEnd1)})) {
                        return new Result(MessageEnum.FAIL);
                    }
                }
            }
            SysDialConfig sysDialConfig = new SysDialConfig();
            sysDialConfig.setCreatorId(user.getId());
            sysDialConfig.setOrgId(netDataDiscover1.getOrgId());
            if (StringUtils.isNotEmpty(netDataDiscover.getGroupId())) {
                String[] arr = netDataDiscover.getGroupId().split(",");
                List<Integer> listIds = new ArrayList<>();
                for (String groupId : arr) {
                    listIds.add(Integer.valueOf(groupId));
                }
                sysDialConfig.setGroupIds(listIds);
            }
            sysDialConfig.setMaintainLevel(netDataDiscover.getMaintainLevel());
            sysDialConfig.setConfigType(Integer.valueOf(netDataDiscover1.getProtocol()));
            sysDialConfig.setSourceIp(netDataDiscoverDao.getIpByCode(netDataDiscover1.getGetherCode()));
            sysDialConfig.setDestIp(StringUtils.isNotEmpty(netDataDiscover1.getLastDeviceIp()) ? netDataDiscover1.getLastDeviceIp() : netDataDiscover1.getIp());
            sysDialConfig.setLastDeviceIp(netDataDiscover1.getLastDeviceIp());
            sysDialConfig.setDestPort(StringUtils.isNotEmpty(netDataDiscover1.getDestPort()) ? Integer.valueOf(netDataDiscover1.getDestPort()) : null);
//        sysDialConfig.setSourcePort(Integer.valueOf(netDataDiscover.getSourcePort()));
            sysDialConfig.setGetherCode(netDataDiscover1.getGetherCode());
            sysDialConfig.setStartDate(String.valueOf(Math.toIntExact(netDataDiscover.getStartDate())));
            sysDialConfig.setEndDate(String.valueOf(Math.toIntExact(netDataDiscover.getEndDate())));
            sysDialConfig.setTimeList(listTimeSlot);
            if (StringUtils.isNotEmpty(netDataDiscover.getRepeatWeek())) {
                sysDialConfig.setWeek(netDataDiscover.getRepeatWeek());
                sysDialConfig.setIsWeek("1");
            }
            if (org.apache.commons.lang3.StringUtils.isNotBlank(netDataDiscover1.getDeviceType())) {
                sysDialConfig.setDestType(Integer.parseInt(netDataDiscover1.getDeviceType()));
            }
            // 数据中断标识
            sysDialConfig.setInterruptState(1);
            // 路由波动告警
            sysDialConfig.setSurgeAlarm(1);
            List<CodeTable> codeTableList = netDataDiscoverDao.getCodeTableListByParentType("ORDINARY_DIAL_TEST");
            if (null != codeTableList && codeTableList.size() > 0) {

                for (CodeTable codeTable : codeTableList) {

                    if (("INTERRUPT_DEVICE_TYPE").equals(codeTable.getKey())) {
                        if (Objects.nonNull(sysDialConfig.getDestType())) {
                            // 中断判断
                            if (StringUtils.isNotEmpty(codeTable.getValue())) {
                                List<String> types = Arrays.asList(codeTable.getValue().split(","));
                                if (types.contains(String.valueOf(sysDialConfig.getDestType()))) {
                                    sysDialConfig.setInterruptState(0);
                                }
                            }
                        }
                    } else if ("ROUTE_FLAG".equals(codeTable.getKey())) {
                        //路由波动告警开关
                        String value = codeTable.getValue();
                        if (StringUtils.isNotEmpty(value)) {
                            sysDialConfig.setSurgeAlarm("ENABLE".equals(value) ? StatusEnum.STATUS1.code() : StatusEnum.STATUS0.code());
                        }
                    }
                }
            }
            if (null != netDataDiscover1.getRuleId()) {
                NetRuleDiscover netRuleDiscover = netDataDiscoverDao.getNetRuleDiscoverById(netDataDiscover1.getRuleId());
                if (null != netRuleDiscover) {
                    sysDialConfig.setDynamicIp(netRuleDiscover.getDynamicIp());
                }
            }
            // 调用拨测创建任务
            JSONObject res = createSysTask(sysDialConfig);
            if (STRING_1.equals(String.valueOf(res.get(CODE)))) {
                JSONObject jsonObject = (JSONObject) res.get("data");
                String taskCode = String.valueOf(jsonObject.get("taskNum"));
                netDataDiscover.setTaskCode(taskCode);
                netDataDiscover.setFailInfo("");
            } else {
                String msg = String.valueOf(res.get("msg"));
                return new Result(MessageEnum.FAIL, msg);
            }
            netDataDiscoverDao.updateByPrimaryKey(netDataDiscover);
            LogContent data = new LogContent();
            data.setId(netDataDiscover.getId() != null ? String.valueOf(netDataDiscover.getId()) : "");
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }
        return null;
    }

    @Override
    public Result createTask(NetDataDiscover netDataDiscover, User user) {
        Result msg = baseNetDataDiscoverCreateTask(netDataDiscover, user);
        if (msg != null) {
            return msg;
        }
        LogContent data = new LogContent();
        data.setId(netDataDiscover.getId() != null ? String.valueOf(netDataDiscover.getId()) : "");
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());

    }
   /* @Override
    public Result createTask(NetDataDiscover netDataDiscover, User user) {
        String[] split = netDataDiscover.getId().split(",");
        for (String id : split) {
        NetDataDiscover netDataDiscover1 = netDataDiscoverDao.queryInfoById(Integer.valueOf(id));
        if (netDataDiscover1 == null) {
            return new Result(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        // 判断作业时间段是否有重复 每一个时间段都和当前选择的其他时间段比较看是否有重复
        List<String> listTimeSlot = Arrays.asList(netDataDiscover.getTimeSlot().split(","));
        for (int j = 0; j < listTimeSlot.size(); j++) {
            for (int i = j; i < listTimeSlot.size() - 1; i++) {
                if (j == listTimeSlot.size() - 1) {
                    break;
                }
                String timeSlotStart = listTimeSlot.get(j).split("-")[0];
                String timeSlotEnd = listTimeSlot.get(j).split("-")[1];
                if (timeSlotStart.startsWith("0")) { // 如果是0开头的去掉0，转换为int数组比较不能0开头
                    timeSlotStart = timeSlotStart.substring(1, timeSlotStart.length());
                }
                if (timeSlotEnd.startsWith("0")) {
                    timeSlotEnd = timeSlotEnd.substring(1, timeSlotEnd.length());
                }
                String timeSlotStart1 = listTimeSlot.get(i + 1).split("-")[0];
                String timeSlotEnd1 = listTimeSlot.get(i + 1).split("-")[1];
                if (timeSlotStart1.startsWith("0")) {
                    timeSlotStart1 = timeSlotStart1.substring(1, timeSlotStart1.length());
                }
                if (timeSlotEnd1.startsWith("0")) {
                    timeSlotEnd1 = timeSlotEnd1.substring(1, timeSlotEnd1.length());
                }
                if (judge(new int[]{Integer.valueOf(timeSlotStart), Integer.valueOf(timeSlotEnd)}, new int[]{Integer.valueOf(timeSlotStart1), Integer.valueOf(timeSlotEnd1)})) {
                    return new Result(MessageEnum.FAIL);
                }
            }
        }
        SysDialConfig sysDialConfig = new SysDialConfig();
        sysDialConfig.setCreatorId(user.getId());
        sysDialConfig.setOrgId(netDataDiscover1.getOrgId());
        if (StringUtils.isNotEmpty(netDataDiscover.getGroupId())) {
            String[] arr = netDataDiscover.getGroupId().split(",");
            List<Integer> listIds = new ArrayList<>();
            for (String groupId : arr) {
                listIds.add(Integer.valueOf(groupId));
            }
            sysDialConfig.setGroupIds(listIds);
        }
        sysDialConfig.setMaintainLevel(netDataDiscover.getMaintainLevel());
        sysDialConfig.setConfigType(Integer.valueOf(netDataDiscover1.getProtocol()));
        sysDialConfig.setSourceIp(netDataDiscoverDao.getIpByCode(netDataDiscover1.getGetherCode()));
        sysDialConfig.setDestIp(StringUtils.isNotEmpty(netDataDiscover1.getLastDeviceIp()) ? netDataDiscover1.getLastDeviceIp() : netDataDiscover1.getIp());
        sysDialConfig.setLastDeviceIp(netDataDiscover1.getLastDeviceIp());
        sysDialConfig.setDestPort(StringUtils.isNotEmpty(netDataDiscover1.getDestPort()) ? Integer.valueOf(netDataDiscover1.getDestPort()) : null);
//        sysDialConfig.setSourcePort(Integer.valueOf(netDataDiscover.getSourcePort()));
        sysDialConfig.setGetherCode(netDataDiscover1.getGetherCode());
        sysDialConfig.setStartDate(String.valueOf(Math.toIntExact(netDataDiscover.getStartDate())));
        sysDialConfig.setEndDate(String.valueOf(Math.toIntExact(netDataDiscover.getEndDate())));
        sysDialConfig.setTimeList(listTimeSlot);
        if (StringUtils.isNotEmpty(netDataDiscover.getRepeatWeek())) {
            sysDialConfig.setWeek(netDataDiscover.getRepeatWeek());
            sysDialConfig.setIsWeek("1");
        }
        if (org.apache.commons.lang3.StringUtils.isNotBlank(netDataDiscover1.getDeviceType())) {
            sysDialConfig.setDestType(Integer.parseInt(netDataDiscover1.getDeviceType()));
        }
        // 数据中断标识
        sysDialConfig.setInterruptState(1);
        // 路由波动告警
        sysDialConfig.setSurgeAlarm(1);
        List<CodeTable> codeTableList = netDataDiscoverDao.getCodeTableListByParentType("ORDINARY_DIAL_TEST");
        if (null != codeTableList && codeTableList.size() > 0) {

            for (CodeTable codeTable : codeTableList) {

                if (("INTERRUPT_DEVICE_TYPE").equals(codeTable.getKey())) {
                    if (Objects.nonNull(sysDialConfig.getDestType())) {
                        // 中断判断
                        if (StringUtils.isNotEmpty(codeTable.getValue())) {
                            List<String> types = Arrays.asList(codeTable.getValue().split(","));
                            if (types.contains(String.valueOf(sysDialConfig.getDestType()))) {
                                sysDialConfig.setInterruptState(0);
                            }
                        }
                    }
                } else if ("ROUTE_FLAG".equals(codeTable.getKey())) {
                    //路由波动告警开关
                    String value = codeTable.getValue();
                    if (StringUtils.isNotEmpty(value)) {
                        sysDialConfig.setSurgeAlarm("ENABLE".equals(value) ? StatusEnum.STATUS1.code() : StatusEnum.STATUS0.code());
                    }
                }
            }
        }
        if (null != netDataDiscover1.getRuleId()) {
            NetRuleDiscover netRuleDiscover = netDataDiscoverDao.getNetRuleDiscoverById(netDataDiscover1.getRuleId());
            if (null != netRuleDiscover) {
                sysDialConfig.setDynamicIp(netRuleDiscover.getDynamicIp());
            }
        }
        // 调用拨测创建任务
        JSONObject res = createSysTask(sysDialConfig);
        if (STRING_1.equals(String.valueOf(res.get(CODE)))) {
            JSONObject jsonObject = (JSONObject) res.get("data");
            String taskCode = String.valueOf(jsonObject.get("taskNum"));
            netDataDiscover.setTaskCode(taskCode);
            netDataDiscover.setFailInfo("");
        } else {
            String msg = String.valueOf(res.get("msg"));
            return new Result(MessageEnum.FAIL, msg);
        }
        netDataDiscoverDao.updateByPrimaryKey(netDataDiscover);
        LogContent data = new LogContent();
        data.setId(netDataDiscover.getId() != null ? String.valueOf(netDataDiscover.getId()) : "");
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }
        return null;
    }*/

    @Override
    public Map<String, String> queryDataById(Integer id) {
        Map<String, String> netDataDiscover = netDataDiscoverDao.queryDataById(id);
        return netDataDiscover;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result delete(String ids) {
        String[] arr = ids.split(",");
        List<Integer> listIds = new ArrayList<>();
        for (String id : arr) {
            listIds.add(Integer.valueOf(id));
        }
        netDataDiscoverDao.deleteByPrimaryKey(listIds);
        LogContent data = new LogContent();
        data.setId(ids);
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 删除数据有效性处理
     *
     * @param ids
     * @return
     */
    @Override
    public Result<?> validationFlag(List<Integer> ids) {
        for (Integer id : ids) {
            NetDataDiscover bean = netDataDiscoverDao.queryInfoById(id);
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("common.DataDoesNotExist"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 创建任务数据有效性验证
     *
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> createTaskValidationFlag(NetDataDiscover netDataDiscover, boolean statusFlag, User user) {
        if (null == netDataDiscover.getId()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        if (null == netDataDiscover.getStartDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCJST"));
        }
        if (null == netDataDiscover.getEndDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCJET"));
        }
        if (null == netDataDiscover.getMaintainLevel()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCOAML"));
        }
        if (StringUtils.isEmpty(netDataDiscover.getTimeSlot())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCOTP"));
        }
        if (StringUtils.isEmpty(netDataDiscover.getRepeatWeek())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCRP"));
        }
        if (netDataDiscover.getStartDate() > netDataDiscover.getEndDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TJSTCBGTTJET"));
        }
        List<DataTable> codeTableList = netDataDiscoverDao.getCodeTableListByKey("maintainLevel");
        boolean isExistMaintainLevel = false;
        if (!codeTableList.isEmpty()) {
            for (DataTable codeTable : codeTableList) {
                if ((String.valueOf(netDataDiscover.getMaintainLevel())).equals(codeTable.getValue())) {
                    isExistMaintainLevel = true;
                    break;
                }
            }
        }
        if (!isExistMaintainLevel) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCOAML"));
        }
        if (netDataDiscover.getTimeSlot().split(COMMA).length > FIGURE_10) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TPSUT1"));
        }
        Result<?> resultLisence = lisenceCheck();
        if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
            return resultLisence;
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    /*@Override*/
    public Result<?> lisenceCheck() {
        String url = serviceUrl + "/lisence/check";
        Result result = restTemplate.postForObject(url, null, Result.class);
        return new Result<>(result.getCode(), result.getMsg());
    }

    /**
     * 修改数据验证有效性
     *
     * @param netDataDiscover
     * @param statusFlag
     * @param user
     * @return
     */
    @Override
    public Result<?> updateValidationFlag(NetDataDiscover netDataDiscover, boolean statusFlag, User user) {
        if (null == netDataDiscover.getId()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        // DeviceType 不存在就添加
//        if (StringUtils.isEmpty(netDataDiscover.getDeviceType())) {
//            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCDT"));
//        }

//        boolean isExistNetDeviceType = judgeExistDataTable("netDeviceType", String.valueOf(netDataDiscover.getDeviceType()));
//        if (!isExistNetDeviceType) {
//            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETCDT"));
//        }
        if (StringUtils.isEmpty(netDataDiscover.getDeviceType()) && StringUtils.isEmpty(netDataDiscover.getDeviceTypeStr())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCDT"));
        }
//        boolean isExistNetDeviceType = judgeExistDataTable("netDeviceType", String.valueOf(netDataDiscover.getDeviceType()));
//        if (!isExistNetDeviceType) {
//            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("deviceDiscover.PETCDT"));
//        }
        if (null != netDataDiscover.getMaintainLevel()) {
            boolean isExistMaintainLevel = judgeExistDataTable("maintainLevel", String.valueOf(netDataDiscover.getMaintainLevel()));
            if (!isExistMaintainLevel) {
                return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCOAML"));
            }
        }
        if (!StringUtils.isEmpty(netDataDiscover.getIp())) {
            if (!checkIp(netDataDiscover.getIp())) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("backup.PETCI"));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public Group findGroupData(Integer groupId) {
        return netDataDiscoverDao.findGroupById(groupId);
    }

    @Override
    public NetDataDiscover findById(Integer id) {
        return netDataDiscoverDao.findById(id);
    }

    /**
     * 查询字典是否存在对应类型
     *
     * @param key
     * @param compareStr
     * @return
     */
    public boolean judgeExistDataTable(String key, String compareStr) {
        boolean isExist = false;
        List<DataTable> codeTableList = netDataDiscoverDao.getCodeTableListByKey(key);
        if (!codeTableList.isEmpty()) {
            for (DataTable codeTable : codeTableList) {
                if ((compareStr).equals(codeTable.getValue())) {
                    isExist = true;
                    break;
                }
            }
        }
        return isExist;
    }

    /**
     * ip格式校验
     *
     * @param ip
     * @return
     */
    public boolean checkIp(String ip) {
        return IPCheckUtil.isCorrectIp(ip);
    }

    @Override
    public List<NetDataDiscoverResult> queryRuleDiscover(User user) {
        List<Integer> orgIds = getUserOrgIds(user);
        return netDataDiscoverDao.queryRuleDiscover(orgIds);
    }

    /**
     * 获取用户的组织ids
     *
     * @param user
     * @return
     */
    private List<Integer> getUserOrgIds(User user) {
        List<Integer> orgIds = new ArrayList<>();
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds.addAll(user.getOrg().getChildrenIds());
            }
        }
        return orgIds;
    }

    public JSONObject createSysTask(SysDialConfig sysDialConfig) {
        // 手动创建任务
        HttpHeaders headers = new HttpHeaders();
        headers.set("Accept-Language", "zh");
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        if (languageEnum.getCode() == 2) {
            headers.set("Accept-Language", "en");
        }
        HttpEntity<Object> entity = new HttpEntity<>(sysDialConfig, headers);
        String url = serviceUrl + "/probetask/addDialConfigByOther";
        String str = restTemplate.postForObject(url, entity, String.class);
        JSONObject resObj = JSONObject.parseObject(str);
        logger.info("/probetask/addDialConfigByOther result:" + resObj);
        return resObj;
    }

    // 判断A、B两个区间是否有重合
    public static boolean judge(int[] A, int[] B) {
        return Math.max(A[0], B[0]) <= Math.min(A[1], B[1]);
    }

    @Override
    public PageList<NetDataDiscoverChangesRecord> discoverChangesRecordList(User user, Integer netDataDiscoverId, Integer pageNo, Integer pageSize) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<NetDataDiscoverChangesRecord> pageList = netDataDiscoverDao.discoverChangesRecordList(netDataDiscoverId, pageBounds);
        if(!CollectionUtils.isEmpty(pageList)){
            pageList.forEach(it2 -> {
                String changeContent = NetDataDiscoverChangesTypeEnum.lable(it2.getChangeType())+":"+it2.getChangeContent();
                it2.setChangeContent(changeContent);
            });
        }
        return pageList;
    }

    @Override
    public void excelExport(NetDataDiscoverQuery netDataDiscoverQuery, HttpServletResponse response, HttpServletRequest request, Integer creatorId){
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("netDiscover.TALD");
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
            titleList.add(localeMessage.getMessage("netDiscover.dataUplinkIp"));
            titleList.add(localeMessage.getMessage("netDiscover.org"));
            titleList.add(localeMessage.getMessage("netDiscover.collector"));
            titleList.add(localeMessage.getMessage("netDiscover.group"));
            titleList.add(localeMessage.getMessage("netDiscover.level"));
            titleList.add(localeMessage.getMessage("netDiscover.discoveryRule"));
            titleList.add(localeMessage.getMessage("netDiscover.dialType"));
            titleList.add(localeMessage.getMessage("netDiscover.port"));
            titleList.add(localeMessage.getMessage("netDiscover.discoveryTime"));
            titleList.add(localeMessage.getMessage("netDiscover.Change"));
            titleList.add(localeMessage.getMessage("netDiscover.whetherMonitored"));
            titleList.add(localeMessage.getMessage("netDiscover.nodeType"));

            LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
            List<NetDataDiscoverResult> netDataDiscoverResultList = null;
            if(languageEnum.getCode() == 2){
                netDataDiscoverResultList = netDataDiscoverDao.findNetDataDiscoverResultList(netDataDiscoverQuery, creatorId,2);
            }else{
                netDataDiscoverResultList = netDataDiscoverDao.findNetDataDiscoverResultList(netDataDiscoverQuery, creatorId,1);
            }
            if(!CollectionUtils.isEmpty(netDataDiscoverResultList)){
                //处理回显最新的变化
                List<Integer> ids = netDataDiscoverResultList.stream().map(netdata->netdata.getId()).collect(Collectors.toList());
                List<NetDataDiscoverChangesRecord> netDataDiscoverChangesRecords = netDataDiscoverDao.findNetDataDiscoverChangesRecordByIds(ids);
                Map<Integer,String> netDataDiscoverChangesRecordMap = new HashMap<>();
                if(!CollectionUtils.isEmpty(netDataDiscoverChangesRecords)){
                    for (NetDataDiscoverChangesRecord netDataDiscoverChangesRecord:netDataDiscoverChangesRecords) {
                        String changeContent = NetDataDiscoverChangesTypeEnum.lable(netDataDiscoverChangesRecord.getChangeType())+":"+netDataDiscoverChangesRecord.getChangeContent();
                        netDataDiscoverChangesRecordMap.put(netDataDiscoverChangesRecord.getNetDataDiscoverId(),changeContent);
                    }
                }
                netDataDiscoverResultList.forEach(netDataDiscoverResult -> {
                    if(null != netDataDiscoverChangesRecordMap.get(netDataDiscoverResult.getId())){
                        netDataDiscoverResult.setLatestChanges(netDataDiscoverChangesRecordMap.get(netDataDiscoverResult.getId()));
                    }
                    String failInfo = netDataDiscoverResult.getFailInfo();
                    if (org.apache.commons.lang3.StringUtils.isNotBlank(failInfo)) {
                        String[] failInfoStrs = org.apache.commons.lang3.StringUtils.split(failInfo, BaseConstant.TAB_KEY);
                        if (Objects.nonNull(failInfoStrs) && failInfoStrs.length > 0) {
                            StringBuffer buffer = new StringBuffer();
                            for (String der : failInfoStrs) {
                                String message = EnumTypeHandleUtils.getMessage(der.trim());
                                buffer.append(message);
                                LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
                                if (LanguageEnum.ENGLISH.equals(localeEnum)) {
                                    buffer.append(" ");
                                }
                            }
                            netDataDiscoverResult.setFailInfo(buffer.toString());
                        } else {
                            netDataDiscoverResult.setFailInfo(EnumTypeHandleUtils.getMessage(failInfo));
                        }
                    }
                });
            }
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            List<DataTable> dataTableList = this.dataTableQueryService.findDataListByKey("maintainLevel");
            for (NetDataDiscoverResult netDataDiscoverResult : netDataDiscoverResultList) {
                List<Object> list = new ArrayList<Object>();
                String str = StringUtils.isNotEmpty(netDataDiscoverResult.getIp())?netDataDiscoverResult.getIp():"--";
                /*String IP =StringUtils.isNotEmpty(netDataDiscoverResult.getLastDeviceIp())?netDataDiscoverResult.getLastDeviceIp():"--";*/
                /*list.add(str+"("+IP+")");*/
                list.add(str);
                list.add(netDataDiscoverResult.getOrgName());
                list.add(netDataDiscoverResult.getGetherName());
                list.add(netDataDiscoverResult.getGroupName());
                String maintainLevel = null != netDataDiscoverResult.getMaintainLevel()?String.valueOf(netDataDiscoverResult.getMaintainLevel()):"";
                String maintainLevelName = "";
                if(!CollectionUtils.isEmpty(dataTableList)){
                    for (DataTable dataTable:dataTableList) {
                        if(maintainLevel.equals(dataTable.getValue())){
                            maintainLevelName = dataTable.getLable();
                        }
                    }
                }
                list.add(maintainLevelName);
                list.add(netDataDiscoverResult.getName());
                String protocolName = "--";
                String port = netDataDiscoverResult.getPort();
                if(("4").equals(netDataDiscoverResult.getProtocol())){
                    protocolName = "UDP";
                }else if(("5").equals(netDataDiscoverResult.getProtocol())){
                    protocolName = "ICMP";
                    port = "--";
                }else if(("7").equals(netDataDiscoverResult.getProtocol())){
                    protocolName = "TCP";
                }
                list.add(protocolName);
                list.add(port);
                list.add(netDataDiscoverResult.getCreateTime());
                list.add(netDataDiscoverResult.getLatestChanges());
                String monitoringStatus = localeMessage.getMessage("netDiscover.unmonitored");
                if(StringUtils.isNotEmpty(netDataDiscoverResult.getTaskCode())){
                    monitoringStatus = netDataDiscoverResult.getTaskCode();
                }
                list.add(monitoringStatus);
                list.add(netDataDiscoverResult.getDeviceName());
                excleList.add(list);
            }
            os = response.getOutputStream();
            Workbook book = new XSSFWorkbook();
            // 创建工作表
            book.createSheet(localeMessage.getMessage("api.netDataDiscover"));
            ExcelUtils.writeDataToWorkbookStyle(titleList, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            logger.error("下载发现数据列表失败, error=>", e);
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
    @Transactional(rollbackFor = Exception.class)
    public Result batchCreateTask(NetDataDiscover netDataDiscover, User user) {
        if(CollectionUtils.isEmpty(netDataDiscover.getIds())){
            return new Result(MessageEnum.FAIL,localeMessage.getMessage("backup.PETCI"));
        }
        for (Integer id:netDataDiscover.getIds()) {
            netDataDiscover.setId(String.valueOf(id));
            Result msg = baseNetDataDiscoverCreateTask(netDataDiscover, user);
            if (msg != null) {
                return msg;
            }
        }
        LogContent data = new LogContent();
        String commaSeparatedIds = netDataDiscover.getIds().stream().map(Object::toString).collect(Collectors.joining(", "));
        data.setId(commaSeparatedIds);
        return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());

    }

    /**
     * 创建拨测任务
     * @param netDataDiscover
     * @param user
     * @return
     */
    private Result baseNetDataDiscoverCreateTask(NetDataDiscover netDataDiscover, User user) {
        NetDataDiscover netDataDiscover1 = netDataDiscoverDao.queryInfoById(Integer.parseInt(netDataDiscover.getId()));
        if (netDataDiscover1 == null) {
            return new Result(MessageEnum.FAIL,localeMessage.getMessage("backup.PETCI"));
        }
        // 判断作业时间段是否有重复 每一个时间段都和当前选择的其他时间段比较看是否有重复
        List<String> listTimeSlot = Arrays.asList(netDataDiscover.getTimeSlot().split(","));
        for (int j = 0; j < listTimeSlot.size(); j++) {
            for (int i = j; i < listTimeSlot.size() - 1; i++) {
                if (j == listTimeSlot.size() - 1) {
                    break;
                }
                String timeSlotStart = listTimeSlot.get(j).split("-")[0];
                String timeSlotEnd = listTimeSlot.get(j).split("-")[1];
                if (timeSlotStart.startsWith("0")) { // 如果是0开头的去掉0，转换为int数组比较不能0开头
                    timeSlotStart = timeSlotStart.substring(1, timeSlotStart.length());
                }
                if (timeSlotEnd.startsWith("0")) {
                    timeSlotEnd = timeSlotEnd.substring(1, timeSlotEnd.length());
                }
                String timeSlotStart1 = listTimeSlot.get(i + 1).split("-")[0];
                String timeSlotEnd1 = listTimeSlot.get(i + 1).split("-")[1];
                if (timeSlotStart1.startsWith("0")) {
                    timeSlotStart1 = timeSlotStart1.substring(1, timeSlotStart1.length());
                }
                if (timeSlotEnd1.startsWith("0")) {
                    timeSlotEnd1 = timeSlotEnd1.substring(1, timeSlotEnd1.length());
                }
                if (judge(new int[]{Integer.valueOf(timeSlotStart), Integer.valueOf(timeSlotEnd)}, new int[]{Integer.valueOf(timeSlotStart1), Integer.valueOf(timeSlotEnd1)})) {
                    return new Result(MessageEnum.FAIL);
                }
            }
        }
        SysDialConfig sysDialConfig = new SysDialConfig();
        sysDialConfig.setCreatorId(user.getId());
        sysDialConfig.setOrgId(netDataDiscover1.getOrgId());
        if (StringUtils.isNotEmpty(netDataDiscover.getGroupId())) {
            String[] arr = netDataDiscover.getGroupId().split(",");
            List<Integer> listIds = new ArrayList<>();
            for (String groupId : arr) {
                listIds.add(Integer.valueOf(groupId));
            }
            sysDialConfig.setGroupIds(listIds);
        }
        sysDialConfig.setMaintainLevel(netDataDiscover.getMaintainLevel());
        sysDialConfig.setConfigType(Integer.valueOf(netDataDiscover1.getProtocol()));
        sysDialConfig.setSourceIp(netDataDiscoverDao.getIpByCode(netDataDiscover1.getGetherCode()));
        sysDialConfig.setDestIp(StringUtils.isNotEmpty(netDataDiscover1.getLastDeviceIp()) ? netDataDiscover1.getLastDeviceIp() : netDataDiscover1.getIp());
        sysDialConfig.setLastDeviceIp(netDataDiscover1.getLastDeviceIp());
        sysDialConfig.setDestPort(StringUtils.isNotEmpty(netDataDiscover1.getDestPort()) ? Integer.valueOf(netDataDiscover1.getDestPort()) : null);
//        sysDialConfig.setSourcePort(Integer.valueOf(netDataDiscover.getSourcePort()));
        sysDialConfig.setGetherCode(netDataDiscover1.getGetherCode());
        sysDialConfig.setStartDate(String.valueOf(Math.toIntExact(netDataDiscover.getStartDate())));
        sysDialConfig.setEndDate(String.valueOf(Math.toIntExact(netDataDiscover.getEndDate())));
        sysDialConfig.setTimeList(listTimeSlot);
        if (StringUtils.isNotEmpty(netDataDiscover.getRepeatWeek())) {
            sysDialConfig.setWeek(netDataDiscover.getRepeatWeek());
            sysDialConfig.setIsWeek("1");
        }
        if (org.apache.commons.lang3.StringUtils.isNotBlank(netDataDiscover1.getDeviceType())) {
            sysDialConfig.setDestType(Integer.parseInt(netDataDiscover1.getDeviceType()));
        }
        // 数据中断标识
        sysDialConfig.setInterruptState(1);
        // 路由波动告警
        sysDialConfig.setSurgeAlarm(1);
        List<CodeTable> codeTableList = netDataDiscoverDao.getCodeTableListByParentType("ORDINARY_DIAL_TEST");
        if (null != codeTableList && codeTableList.size() > 0) {

            for (CodeTable codeTable : codeTableList) {

                if (("INTERRUPT_DEVICE_TYPE").equals(codeTable.getKey())) {
                    if (Objects.nonNull(sysDialConfig.getDestType())) {
                        // 中断判断
                        if (StringUtils.isNotEmpty(codeTable.getValue())) {
                            List<String> types = Arrays.asList(codeTable.getValue().split(","));
                            if (types.contains(String.valueOf(sysDialConfig.getDestType()))) {
                                sysDialConfig.setInterruptState(0);
                            }
                        }
                    }
                } else if ("ROUTE_FLAG".equals(codeTable.getKey())) {
                    //路由波动告警开关
                    String value = codeTable.getValue();
                    if (StringUtils.isNotEmpty(value)) {
                        sysDialConfig.setSurgeAlarm("ENABLE".equals(value) ? StatusEnum.STATUS1.code() : StatusEnum.STATUS0.code());
                    }
                }
            }
        }
        if(null != netDataDiscover1.getRuleId()){
            NetRuleDiscover netRuleDiscover = netDataDiscoverDao.getNetRuleDiscoverById(netDataDiscover1.getRuleId());
            if(null != netRuleDiscover){
                sysDialConfig.setDynamicIp(netRuleDiscover.getDynamicIp());
            }
        }
        if(null != sysDialConfig.getDestPort()){
            if(0 == sysDialConfig.getDestPort()){
                netDataDiscover1.setDestPort(null);
            }
        }
        // 调用拨测创建任务
        JSONObject res = createSysTask(sysDialConfig);
        if (STRING_1.equals(String.valueOf(res.get(CODE)))) {
            JSONObject jsonObject = (JSONObject) res.get("data");
            String taskCode = String.valueOf(jsonObject.get("taskNum"));
            netDataDiscover.setTaskCode(taskCode);
            netDataDiscover.setFailInfo("");
        } else {
            String msg = String.valueOf(res.get("msg"));
            return new Result(MessageEnum.FAIL, msg);
        }
        netDataDiscoverDao.updateByPrimaryKey(netDataDiscover);
        return null;
    }

    @Override
    public Result<?> batchCreateTaskValidationFlag(NetDataDiscover netDataDiscover, boolean statusFlag, User user) {
        if (CollectionUtils.isEmpty(netDataDiscover.getIds())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        if (null == netDataDiscover.getStartDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCJST"));
        }
        if (null == netDataDiscover.getEndDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCJET"));
        }
        if (null == netDataDiscover.getMaintainLevel()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCOAML"));
        }
        if (StringUtils.isEmpty(netDataDiscover.getTimeSlot())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCOTP"));
        }
        if (StringUtils.isEmpty(netDataDiscover.getRepeatWeek())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.PETCRP"));
        }
        if (netDataDiscover.getStartDate() > netDataDiscover.getEndDate()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TJSTCBGTTJET"));
        }
        List<DataTable> codeTableList = netDataDiscoverDao.getCodeTableListByKey("maintainLevel");
        boolean isExistMaintainLevel = false;
        if (!codeTableList.isEmpty()) {
            for (DataTable codeTable : codeTableList) {
                if ((String.valueOf(netDataDiscover.getMaintainLevel())).equals(codeTable.getValue())) {
                    isExistMaintainLevel = true;
                    break;
                }
            }
        }
        if (!isExistMaintainLevel) {
            return new Result<>(MessageEnum.FAIL.code(), localeMessage.getMessage("netDiscover.PETCOAML"));
        }
        if (netDataDiscover.getTimeSlot().split(COMMA).length > FIGURE_10) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("netDiscover.TPSUT1"));
        }
        Result<?> resultLisence = lisenceCheck();
        if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
            return resultLisence;
        }

        return new Result<>(MessageEnum.SUCCESS);
    }
}
