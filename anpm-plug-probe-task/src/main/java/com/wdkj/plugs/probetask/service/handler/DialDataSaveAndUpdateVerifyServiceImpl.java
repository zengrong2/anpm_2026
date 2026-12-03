package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.model.to.DialConfigImportUpdateData;
import com.wdkj.plugs.model.to.SysDialConfigImportResult;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.enu.YesAndNoEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import java.util.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：根据 机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP+目标端口（ICMP协议时不判断该项） 判断数据是否在数据中存在
 */
@Component
public class DialDataSaveAndUpdateVerifyServiceImpl implements IExcelDataVerifyService {


    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;
    @Resource
    private IOrgQueryService orgQueryService;

    private Map<Integer, String> orgDataMap = new HashMap<>(512);

    private final Map<String, Integer> titleNumberRelation = new HashMap<>(50);

    private final Map<String, List<Integer>> dialConfigExistsDataMap = new HashMap<>(512);

    private final List<String> configTypeNames = Lists.newArrayList(
            ConfigTypeEnum.ICMP_TRACE.lable(),
            ConfigTypeEnum.ICMP_PING.lable());

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_SAVE_UPDATE_VERIFY.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }
        return true;
    }

    private boolean isSessionPathTrackTask(Integer sessionPathTrack) {
        return Objects.nonNull(sessionPathTrack) && sessionPathTrack == TypeEnum.TYPE1.code();
    }

    private boolean isTcpTask(Integer configType) {
        return Objects.nonNull(configType) && configType == ConfigTypeEnum.TCP_TRACE_7.code();
    }

    /***
     *
     * 机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP(或目标MAC)+目标端口（ICMP协议时不判断该项）
     */
    @Override
    public Result<String> verifyHandler(Object data) {

        DialConfigImportExcelResult obj = (DialConfigImportExcelResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return new Result<>(MessageEnum.FAIL);
        }
        Integer tcp = getTcpTask(obj);
        String joinKey = getKey(obj);
        if (isTcpTask(tcp)) {
            Integer sessionPathTrackTask = getSessionPathTrackTask(obj);
            if (isSessionPathTrackTask(sessionPathTrackTask)) {
                joinKey = joinKey + "_" + getSessionPathTrackKey(obj);
            }
        }

        String resultData = ADD_STATE;
        List<Integer> list = dialConfigExistsDataMap.get(joinKey);
        if (Objects.nonNull(list)) {
            // 编辑数据
            resultData = UPDATE_STATE;
        }
        Result<String> result = new Result<>(MessageEnum.SUCCESS);
        result.setData(resultData);
        return result;
    }


    private Integer getSessionPathTrackTask(DialConfigImportExcelResult obj) {

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();

        // 会话跟踪路径
        String sessionPathTrack = SysDialConfigTemplateImportExcelEnum.CELL_32.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(sessionPathTrack));

        List<Object> excelData = obj.getData();
        // 会话跟踪路径
        Integer colNumber = titleNumberRelation.getOrDefault(sessionPathTrack, -1);
        Object value = excelData.get(colNumber);
        Integer sessionPathTrackValue = 0;
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            if (Objects.equals(YesAndNoEnum.YES.lable(), value.toString())) {
                sessionPathTrackValue = 1;
            } else if (Objects.equals(YesAndNoEnum.NO.lable(), value.toString())) {
                sessionPathTrackValue = 0;
            }
        }
        return sessionPathTrackValue;

    }

    private Integer getTcpTask(DialConfigImportExcelResult obj) {
        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();

        // 拨测协议
        String taskType = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(taskType));

        List<Object> excelData = obj.getData();
        // 拨测协议
        Integer colNumber = titleNumberRelation.getOrDefault(taskType, -1);
        Object value = excelData.get(colNumber);
        int configType = 0;
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            configType = ConfigTypeEnum.code(value.toString());
        }
        return configType;
    }


    private String getKey(DialConfigImportExcelResult obj) {


        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();

//        数据判断重复的逻辑：
//  取消机构 判断唯一性的条件

//        探针+探针端口+拨测类型（UDP、TCP）+目标（IP/MAC（如果IP、mac同时存在，取mac））+目标端口；
//        探针+拨测类型（ping)+目标（IP/MAC（如果IP、mac同时存在，取mac））

        // 机构
        String orgName = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        // 探针IP
        String sourceIp = SysDialConfigTemplateImportExcelEnum.CELL_4.getName();
        // 探针端口（ICMP协议时不判断该项）
        String sourcePost = SysDialConfigTemplateImportExcelEnum.CELL_5.getName();
        // 拨测协议
        String taskType = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        // 目标IP
        String destIp = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        // 目标MAC
        String destMac = SysDialConfigTemplateImportExcelEnum.CELL_7.getName();
        // 目标端口（ICMP协议时不判断该项）
        String destPost = SysDialConfigTemplateImportExcelEnum.CELL_9.getName();
        // tos
        String tos = SysDialConfigTemplateImportExcelEnum.CELL_27.getName();
        // 会话跟踪路径
        String sessionPathTrack = SysDialConfigTemplateImportExcelEnum.CELL_32.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(orgName, sourceIp, tos, sessionPathTrack, sourcePost, destMac, taskType, destIp, destPost));

        List<Object> excelData = obj.getData();

        List<String> keys = new ArrayList<>(10);
        // 机构
//        Integer colNumber = titleNumberRelation.getOrDefault(orgName, -1);
//        Object value = excelData.get(colNumber);
//        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
//            Integer orgId = 0;
//            for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
//                if (Objects.equals(entry.getValue(), value.toString())) {
//                    orgId = entry.getKey();
//                    break;
//                }
//            }
//            keys.add(String.valueOf(orgId));
//        }
        // 探针IP
        Integer colNumber = titleNumberRelation.getOrDefault(sourceIp, -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            // 如果是IPV6。采用简写的状态
            value = IpVerify.getShortIPv6(value.toString());
            keys.add(value.toString());
        }

        // 拨测协议
        colNumber = titleNumberRelation.getOrDefault(taskType, -1);
        value = excelData.get(colNumber);
        boolean isIcmpType = false;
        // 是否是 TCP 协议
        boolean isTCPType = false;
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            keys.add(String.valueOf(ConfigTypeEnum.code(value.toString())));

            // 是否是 ICMP协议时
            if (configTypeNames.contains(value.toString())) {
                isIcmpType = true;
            }

            isTCPType = ConfigTypeEnum.TCP_TRACE_7.lable().equals(value.toString());
        }

        // 目标IP
        colNumber = titleNumberRelation.getOrDefault(destIp, -1);
        Object destIpValue = excelData.get(colNumber);
        String destIpValueStr = null;
        if (Objects.nonNull(destIpValue) && StringUtils.isNotBlank(destIpValue.toString())) {
            destIpValueStr = destIpValue.toString();
            // 如果是IPV6。采用简写的状态
            destIpValueStr = IpVerify.getShortIPv6(destIpValueStr);
        }

        // 目标MAC
        colNumber = titleNumberRelation.getOrDefault(destMac, -1);
        Object destMacValue = excelData.get(colNumber);
        String destMacValueStr = null;
        if (Objects.nonNull(destMacValue) && StringUtils.isNotBlank(destMacValue.toString())) {
            destMacValueStr = destMacValue.toString();
        }

        if (StringUtils.isNotBlank(destIpValueStr) && StringUtils.isBlank(destMacValueStr)) {
            keys.add(destIpValueStr);
        }

        if (StringUtils.isBlank(destIpValueStr) && StringUtils.isNotBlank(destMacValueStr)) {
            keys.add(destMacValueStr);
        }

        // （如果IP、mac同时存在，取mac）
        if (StringUtils.isNotBlank(destIpValueStr) && StringUtils.isNotBlank(destMacValueStr)) {
            keys.add(destMacValueStr);
        }

        // 是否是 icmp 协议
        if (!isIcmpType) {
            // 目标端口
            colNumber = titleNumberRelation.getOrDefault(destPost, -1);
            value = excelData.get(colNumber);
            if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                keys.add(value.toString());
            }

            // 探针端口
            colNumber = titleNumberRelation.getOrDefault(sourcePost, -1);
            value = excelData.get(colNumber);
            if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                keys.add(value.toString());
            }
        }

        //
        if (!isTCPType) {
            // 获取 TOS 的值
            colNumber = titleNumberRelation.getOrDefault(tos, -1);
            value = excelData.get(colNumber);
            if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                value = String.valueOf(BaseConstant.FIGURE_0);
            }
            keys.add(value.toString());
        }

        String joinKey = StringUtils.join(keys, BaseConstant.UNDERLINE);
        return joinKey;
    }


    private String getSessionPathTrackKey(DialConfigImportExcelResult obj) {


        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();

//        数据判断重复的逻辑：

        // 源IP、目标IP、目标端口、协议、TOS值组合不重复

        // 机构
        String orgName = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        // 探针IP
        String sourceIp = SysDialConfigTemplateImportExcelEnum.CELL_4.getName();
        // 拨测协议
        String taskType = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        // 目标IP
        String destIp = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        // 目标MAC
        String destMac = SysDialConfigTemplateImportExcelEnum.CELL_7.getName();
        // 目标端口（ICMP协议时不判断该项）
        String destPost = SysDialConfigTemplateImportExcelEnum.CELL_9.getName();
        // tos
        String tos = SysDialConfigTemplateImportExcelEnum.CELL_27.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(orgName, sourceIp, tos, destMac, taskType, destIp, destPost));

        List<Object> excelData = obj.getData();

        List<String> keys = new ArrayList<>(10);
        // 机构
//        Integer colNumber = titleNumberRelation.getOrDefault(orgName, -1);
//        Object value = excelData.get(colNumber);
//        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
//            Integer orgId = 0;
//            for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
//                if (Objects.equals(entry.getValue(), value.toString())) {
//                    orgId = entry.getKey();
//                    break;
//                }
//            }
//            keys.add(String.valueOf(orgId));
//        }
        // 探针IP
        Integer colNumber = titleNumberRelation.getOrDefault(sourceIp, -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            // 如果是IPV6。采用简写的状态
            value = IpVerify.getShortIPv6(value.toString());
            keys.add(value.toString());
        }

        // 拨测协议
        colNumber = titleNumberRelation.getOrDefault(taskType, -1);
        value = excelData.get(colNumber);
        boolean isIcmpType = false;
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            keys.add(String.valueOf(ConfigTypeEnum.code(value.toString())));

            // 是否是 ICMP协议时
            if (configTypeNames.contains(value.toString())) {
                isIcmpType = true;
            }
        }

        // 目标IP
        colNumber = titleNumberRelation.getOrDefault(destIp, -1);
        Object destIpValue = excelData.get(colNumber);
        String destIpValueStr = null;
        if (Objects.nonNull(destIpValue) && StringUtils.isNotBlank(destIpValue.toString())) {
            destIpValueStr = destIpValue.toString();
            // 如果是IPV6。采用简写的状态
            destIpValueStr = IpVerify.getShortIPv6(destIpValueStr);
        }

        // 目标MAC
        colNumber = titleNumberRelation.getOrDefault(destMac, -1);
        Object destMacValue = excelData.get(colNumber);
        String destMacValueStr = null;
        if (Objects.nonNull(destMacValue) && StringUtils.isNotBlank(destMacValue.toString())) {
            destMacValueStr = destMacValue.toString();
        }

        if (StringUtils.isNotBlank(destIpValueStr) && StringUtils.isBlank(destMacValueStr)) {
            keys.add(destIpValueStr);
        }

        if (StringUtils.isBlank(destIpValueStr) && StringUtils.isNotBlank(destMacValueStr)) {
            keys.add(destMacValueStr);
        }

        // （如果IP、mac同时存在，取mac）
        if (StringUtils.isNotBlank(destIpValueStr) && StringUtils.isNotBlank(destMacValueStr)) {
            keys.add(destMacValueStr);
        }

        // 是否是 icmp 协议
        if (!isIcmpType) {
            // 目标端口
            colNumber = titleNumberRelation.getOrDefault(destPost, -1);
            value = excelData.get(colNumber);
            if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                keys.add(value.toString());
            }
        }

        // tos
        colNumber = titleNumberRelation.getOrDefault(tos, -1);
        value = excelData.get(colNumber);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            value = String.valueOf(BaseConstant.FIGURE_0);
        }
        keys.add(value.toString());

        String joinKey = StringUtils.join(keys, BaseConstant.UNDERLINE);
        return joinKey;
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        } else {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }

        if (CollectionUtils.isEmpty(orgDataMap)) {
            List<Org> orgs = orgQueryService.queryAllOrg();
            if (!CollectionUtils.isEmpty(orgs)) {
                orgs.forEach(org -> {
                    orgDataMap.put(org.getId(), org.getOrgName());
                });
            }
        }

        // 得到已存在的数据记录
        if (CollectionUtils.isEmpty(dialConfigExistsDataMap)) {
            // 查询所有的任务数据
            // 
            List<SysDialConfigImportResult> importResults = sysDialConfigExtendMapper.queryAllDialConfig();
            if (!CollectionUtils.isEmpty(importResults)) {
                importResults.forEach(importResult -> {
                    // 这里可能存在多条数据
                    String key = importResult.uniqueKey();
                    // 设置 tcp 的 会话路径跟踪
                    if (isSessionPathTrackTask(importResult.getSessionPathTrack()) && isTcpTask(importResult.getConfigType())) {
                        key = key + "_" + importResult.uniqueSessionPathTrackKey();
                    }
                    dialConfigExistsDataMap.putIfAbsent(key, new ArrayList<>(25));
                    dialConfigExistsDataMap.get(key).add(importResult.getId());
                });
            }
        }
    }


    @Override
    public Object convertValue(Object data) {
        DialConfigImportExcelResult obj = (DialConfigImportExcelResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return null;
        }
        Integer tcp = getTcpTask(obj);
        String joinKey = getKey(obj);
        if (isTcpTask(tcp)) {
            Integer sessionPathTrackTask = getSessionPathTrackTask(obj);
            if (isSessionPathTrackTask(sessionPathTrackTask)) {
                joinKey = joinKey + "_" + getSessionPathTrackKey(obj);
            }
        }
        List<Integer> list = dialConfigExistsDataMap.getOrDefault(joinKey, Collections.EMPTY_LIST);
        DialConfigImportUpdateData importUpdateData = new DialConfigImportUpdateData();
        importUpdateData.setTaskIds(list);
        return importUpdateData;
    }

    @Override
    public boolean clearCache() {
        orgDataMap.clear();
        titleNumberRelation.clear();
        dialConfigExistsDataMap.clear();
        return true;
    }
}
