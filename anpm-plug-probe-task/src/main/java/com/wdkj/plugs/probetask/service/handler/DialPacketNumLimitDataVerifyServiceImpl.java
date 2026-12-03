package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.to.DialConfigImportDataPacketNumVerifyResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.probetask.service.SysDialConfigService;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/31
 * 描述： 所有任务加起来发包数据每分钟不允许大于3万 的数据包验证
 */
@Component
public class DialPacketNumLimitDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(8);

    private Map<Integer, String> orgDataMap = Maps.newLinkedHashMap();

    @Resource
    private IOrgQueryService orgQueryService;

    @Autowired
    private SysDialConfigService sysDialConfigService;

    private Integer defaultDialFrequency = 0;
    private Integer defaultDialNum = 0;
    /*private final double limitMaxPacketNumTotal = 30000D;*/

    @Value(value = "${anpm.limitmax.packetnumtotal:30000}")
    private Integer limitMaxPacketNumTotalInt;

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_PACKET_NUM_LIMIT_VERIFY.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }
        return data instanceof DialConfigImportDataPacketNumVerifyResult;
    }

    @Override
    public Result<Object> verifyHandler(Object data) {

        DialConfigImportDataPacketNumVerifyResult obj = (DialConfigImportDataPacketNumVerifyResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return new Result<>(MessageEnum.FAIL);
        }
        String getherIpCell = SysDialConfigTemplateImportExcelEnum.CELL_4.getName();
        String dialIntervalCell = SysDialConfigTemplateImportExcelEnum.CELL_15.getName();
        String packetNumCell = SysDialConfigTemplateImportExcelEnum.CELL_16.getName();

        String orgCell = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        String gatherPortCell = SysDialConfigTemplateImportExcelEnum.CELL_5.getName();
        String configTypeCell = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        String destIpCell = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        String destPortCell = SysDialConfigTemplateImportExcelEnum.CELL_9.getName();

        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(getherIpCell, dialIntervalCell, packetNumCell, orgCell, gatherPortCell, configTypeCell, destIpCell, destPortCell));

        List<List<Object>> dataList = (List<List<Object>>) obj.getDataList();

        Integer getherIpIndex = titleNumberRelation.getOrDefault(getherIpCell, -1);
        Integer dialIntervalIndex = titleNumberRelation.getOrDefault(dialIntervalCell, -1);
        Integer packetNumIndex = titleNumberRelation.getOrDefault(packetNumCell, -1);
        Integer orgIndex = titleNumberRelation.getOrDefault(orgCell, -1);
        Integer gatherPortIndex = titleNumberRelation.getOrDefault(gatherPortCell, -1);
        Integer configTypeIndex = titleNumberRelation.getOrDefault(configTypeCell, -1);
        Integer destIpIndex = titleNumberRelation.getOrDefault(destIpCell, -1);
        Integer destPortIndex = titleNumberRelation.getOrDefault(destPortCell, -1);

        final double oneMinute = 60d;

        List<List<Object>> resExcleList = Lists.newLinkedList();
        List<List<Object>> resRepeatVoList = Lists.newLinkedList();

        // 采集器数据
        // 根据采集器进行分组
        Map<Object, List<List<Object>>> groupMap = dataList.stream().collect(Collectors.groupingBy(p -> p.get(getherIpIndex)));
        for (Map.Entry<Object, List<List<Object>>> entry : groupMap.entrySet()) {

            String getherIpStr = entry.getKey().toString();

            List<List<Object>> value = entry.getValue();

            List<String> keyList = new ArrayList<>();
            //总和
            double sumPacketNum = value.stream().mapToDouble(p -> {

                Object orgName = p.get(orgIndex);
                Object getherIp = p.get(getherIpIndex);
                Object gatherPort = p.get(gatherPortIndex);
                Object taskTypeCode = p.get(configTypeIndex);
                Object destIp = p.get(destIpIndex);
                Object destPortStr = p.get(destPortIndex);
                Object dialIntervalData = p.get(dialIntervalIndex);
                Object packetNumData = p.get(packetNumIndex);


                String destPort = "", sourcePort = "";

                Integer configType = ConfigTypeEnum.code(taskTypeCode.toString());
                Integer orgId = getOrgId(orgName.toString());

                if (ConfigTypeEnum.ICMP_TRACE.code() == configType || ConfigTypeEnum.ICMP_PING.code() == configType) {
                    destPort = "";
                    sourcePort = "";
                } else {
                    destPort = destPortStr.toString();
                    sourcePort = gatherPort.toString();
                }
                // IPV6简写
                if (Objects.nonNull(destIp) && StringUtils.isNotBlank(destIp.toString())) {
                    destIp = IpVerify.getShortIPv6(destIp.toString());
                }
                String key = String.format("%s,%s,%s,%s,%s,%s", orgId, getherIp.toString(), sourcePort, configType, destIp, destPort);
                keyList.add(key);

                Integer dialInterval = 0;
                if (Objects.nonNull(dialIntervalData) && StringUtils.isNotBlank(dialIntervalData.toString())) {
                    dialInterval = getDialInterval(dialIntervalData.toString());
                } else {
                    dialInterval = defaultDialFrequency;
                }

                Integer packetNum = 0;
                if (Objects.nonNull(packetNumData) && StringUtils.isNotBlank(packetNumData.toString())) {
                    packetNum = Integer.valueOf(packetNumData.toString());
                } else {
                    packetNum = defaultDialNum;
                }

                if (dialInterval < 60) {
                    //计算每分钟发包次数=60s/频率
                    BigDecimal packetCountDecimal = new BigDecimal(oneMinute / dialInterval.doubleValue());
                    double packetCount = packetCountDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                    //计算发包总次数=每分钟发包次数*发包数量
                    return packetCount * packetNum.doubleValue();
                } else {
                    //计算每分钟发包次数=频率/60s
                    BigDecimal packetCountDecimal = new BigDecimal(dialInterval.doubleValue() / oneMinute);
                    double packetCount = packetCountDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                    //计算发包总次数=发包数量/每分钟发包次数
                    BigDecimal packetDecimal = new BigDecimal(packetNum.doubleValue() / packetCount);
                    return packetDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                }
            }).sum();

            double packetNumData = sysDialConfigService.calculateGetherPacketNumByGetherIp(getherIpStr, keyList);
            double limitMaxPacketNumTotal = limitMaxPacketNumTotalInt.doubleValue();
            if ((sumPacketNum + packetNumData) > limitMaxPacketNumTotal) {
                for (List<Object> list : value) {
                    list.add(localeMessage.getMessage("probeTask.dataProbe") + getherIpStr + localeMessage.getMessage("probeTask.TPDOATINATE3PM"));
                }
                resRepeatVoList.addAll(value);
            } else {
                resExcleList.addAll(value);
            }
        }
        VExcel resultData = new VExcel();
        resultData.setExcleList(resExcleList);
        resultData.setRepeatVoList(resRepeatVoList);

        Result<Object> result = new Result<>(MessageEnum.SUCCESS);
        result.setData(resultData);
        return result;
    }


    private Integer getDialInterval(String dialIntervalStr) {
        Integer dialInterval = 0;
        if (dialIntervalStr.contains(localeMessage.getMessage("alarmDegradationPath.Second"))) {
            String dialIntervalStrArr[] = dialIntervalStr.split(localeMessage.getMessage("alarmDegradationPath.Second"));
            dialInterval = null != dialIntervalStrArr[0] ? Integer.parseInt(dialIntervalStrArr[0]) : 0;
        } else if (dialIntervalStr.contains(localeMessage.getMessage("nodeQuality.minute"))) {
            String dialIntervalStrArr[] = dialIntervalStr.split(localeMessage.getMessage("nodeQuality.minute"));
            dialInterval = null != dialIntervalStrArr[0] ? Integer.parseInt(dialIntervalStrArr[0]) * 60 : 0;
        } else if (dialIntervalStr.contains(localeMessage.getMessage("alarmDegradationPath.Hour"))) {
            String dialIntervalStrArr[] = dialIntervalStr.split(localeMessage.getMessage("alarmDegradationPath.Hour"));
            dialInterval = null != dialIntervalStrArr[0] ? Integer.parseInt(dialIntervalStrArr[0]) * 60 * 60 : 0;
        }
        return dialInterval;
    }

    private Integer getOrgId(String orgName) {
        Integer orgId = 0;
        for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
            if (Objects.equals(entry.getValue(), orgName)) {
                orgId = entry.getKey();
                break;
            }
        }
        return orgId;
    }


    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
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

        if (defaultDialFrequency <= 0) {
            Map<String, Object> dialDefaultConfig = sysDialConfigService.getDialDefaultConfig();
            if (!CollectionUtils.isEmpty(dialDefaultConfig)) {
                // 发包频率
                // 数据库中默认为 秒
                Object dialFrequency = dialDefaultConfig.get("dialFrequency");
                if (Objects.nonNull(dialFrequency) && StringUtils.isNotBlank(dialFrequency.toString())) {
                    // 发包频率
                    defaultDialFrequency = Integer.valueOf(dialFrequency.toString());
                } else {
                    defaultDialNum = 0;
                }
                Object dialNum = dialDefaultConfig.get("dialNum");
                if (Objects.nonNull(dialNum) && StringUtils.isNotBlank(dialNum.toString())) {
                    // 发包个数
                    defaultDialNum = Integer.valueOf(dialNum.toString());
                } else {
                    defaultDialNum = 0;
                }
            }
        }
    }

    @Override
    public Object convertValue(Object data) {
        return data;
    }

    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        orgDataMap.clear();
        defaultDialFrequency = 0;
        return true;
    }
}
