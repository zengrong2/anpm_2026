package com.wdkj.plugs.probetask.service.handler;

import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.model.to.DialConfigImportExcelUpdateResult;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.dao.SysDialConfigMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述： 组装excel 数据，为数据库的数据记录
 */
@Component
public class DialInsertDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;


    private static Logger logger = LoggerFactory.getLogger(DialInsertDataVerifyServiceImpl.class);

    private final Map<String, Integer> titleNumberRelation = new HashMap<>(40);
    private final Map<Integer, Org> orgDataMap = new HashMap<>(50);
    private final Map<Integer, List<OrgGroupData>> groupNameDataMap = new HashMap<>(50);
    private final Map<String, String> getherDataMap = new HashMap<>(50);
    private final Map<String, String> destTypeDataMap = new HashMap<>(10);
    private final Map<String, String> dialIntervalDataMap = new HashMap<>(10);

    @Resource
    private ILanguageConfigService languageConfigService;

    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;
    @Resource
    private SysDialConfigMapper sysDialConfigMapper;
    @Resource
    private IDataTableQueryService dataTableQueryService;

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_BUILD_DB_PARAM.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }
        return data instanceof DialConfigImportExcelResult;
    }

    public List<Integer> handleOwnAndBranchOrgIds(Integer orgId) {
        String treeNumber = sysDialConfigExtendMapper.getOrgTreeNumberByOrgId(orgId);
        List<Integer> ownAndBranchOrgIds = new ArrayList<>();
        if (StringUtils.isNotBlank(treeNumber)) {
            ownAndBranchOrgIds = sysDialConfigExtendMapper.findOwnAndBranchOrgIdByTreeNumber(treeNumber);
        }
        return ownAndBranchOrgIds;
    }

    @Override
    public Result<String> verifyHandler(Object data) {
        return new Result<>(MessageEnum.SUCCESS);
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, Object userObj, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }

        if (CollectionUtils.isEmpty(orgDataMap)) {
            User user = (User) userObj;
            List<Org> orgs = null;
            // 当前机构下面的子机构
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            if (CollectionUtils.isEmpty(orgIds)) {
                orgs = orgQueryService.queryAllOrg();
            } else {
                orgs = orgQueryService.queryOrgByIds(orgIds);
            }
            if (!CollectionUtils.isEmpty(orgs)) {
                orgs.forEach(org -> {
                    orgDataMap.put(org.getId(), org);
                });
            }
        }

        if (CollectionUtils.isEmpty(groupNameDataMap)) {
            User user = (User) userObj;
            // 分组按照机构来查询
            for (Map.Entry<Integer, Org> entry : orgDataMap.entrySet()) {
                Org org = entry.getValue();
                // 机构 org 下面的子机构
                List<Integer> orgIdTempAll = orgQueryService.findChildrenOrgAndDepartById(org.getId(), user);
                List<Group> groupList = sysDialConfigExtendMapper.queryAllGroup(orgIdTempAll);
                groupNameDataMap.putIfAbsent(org.getId(), Lists.newArrayList());
                if (!CollectionUtils.isEmpty(groupList)) {

                    List<OrgGroupData> orgGroupDataList = groupList.stream().map(group -> {
                        String groupName = group.getName();
                        String groupMessage = languageConfigService.getGroupMessage(group.getId(), LanguageUnits.getDefaultLocaleEnum());
                        if (StringUtils.isNotBlank(groupMessage)) {
                            groupName = groupMessage;
                        }
                        OrgGroupData orgGroupData = new OrgGroupData();
                        orgGroupData.setId(group.getId());
                        orgGroupData.setName(groupName);
                        return orgGroupData;
                    }).collect(Collectors.toList());

                    groupNameDataMap.get(org.getId()).addAll(orgGroupDataList);
                }
            }
        }

        if (CollectionUtils.isEmpty(getherDataMap)) {
            // 机构数据
            for (Map.Entry<Integer, Org> entry : orgDataMap.entrySet()) {
                Org org = entry.getValue();
//                List<Integer> orgIds = handleOwnAndBranchOrgIds(org.getId());
                //查询组织下的探针ip集合
//                List<SysGether> probeIpList = sysDialConfigExtendMapper.queryGetherAll(orgIds);

                List<SysGether> probeIpList = sysDialConfigExtendMapper.getGetherListByAuthorizedOrgId(org.getId());

                if (!CollectionUtils.isEmpty(probeIpList)) {
                    probeIpList.forEach(probe -> {
                        getherDataMap.put(org.getId() + "_" + probe.getIp(), probe.getCode());
                    });
                }
            }
        }

        if (CollectionUtils.isEmpty(destTypeDataMap)) {
            //查询目标类型配置的信息数据
//            List<DataTable> dataTables = dataTableQueryService.findDataListByKey(SysDataTableParam.NET_DEVICE_TYPE_KEY);
            List<DataTable> dataTables = dataTableQueryService.findDeviceTypeList();
            if (!CollectionUtils.isEmpty(dataTables)) {
                dataTables.forEach(dataTable -> {
                    destTypeDataMap.put(dataTable.getLable(), dataTable.getValue());
                });
            }
        }

        if (CollectionUtils.isEmpty(dialIntervalDataMap)) {
            List<JSONObject> frequencys = sysDialConfigMapper.getDict("probe_task_frequency");
            if (!CollectionUtils.isEmpty(frequencys)) {
                frequencys.forEach(jsonObject -> {
                    String label = jsonObject.getString("lable");
                    if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                        String fnkey = jsonObject.getString("fn_key");
                        if (StringUtils.isNotBlank(fnkey)) {
                            String message = languageConfigService.getMessage(fnkey, LanguageUnits.getDefaultLocaleEnum());
                            if (StringUtils.isNotBlank(message)) {
                                label = message;
                            }
                        }
                    }
                    String value = jsonObject.getString("value");
                    dialIntervalDataMap.put(label, value);
                });
            }
        }


    }

    @Override
    public Object convertValue(Object data) {
        if (Objects.isNull(data)) {
            return null;
        }
        if (data instanceof DialConfigImportExcelUpdateResult) {
            // 编辑数据
            return buildUpdateModel((DialConfigImportExcelUpdateResult) data);
        } else if (data instanceof DialConfigImportExcelResult) {
            // 新增
            return buildModel((DialConfigImportExcelResult) data);
        }
        return null;
    }

    /***
     * 获取编辑的数据
     */
    private SysDialConfig buildUpdateModel(DialConfigImportExcelUpdateResult obj) {

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return null;
        }
        // 初始化数据
        initData(excelTitleRelations, obj.getUser(), Lists.newArrayList(SysDialConfigTemplateImportExcelEnum.getLabel()));

        SysDialConfig config = new SysDialConfig();
        // TODO 暂时写死
        config.setSessionPathTrack(0);

        List<Object> data = obj.getData();

        List<SysDialConfigTemplateImportExcelEnum> noUpdateCell = Lists.newArrayList(SysDialConfigTemplateImportExcelEnum.noUpdateCell());

        SysDialConfigTemplateImportExcelEnum[] values = SysDialConfigTemplateImportExcelEnum.values();
        for (SysDialConfigTemplateImportExcelEnum value : values) {

            SysDialConfigTemplateImportExcelEnum importExcelEnum =
                    noUpdateCell.stream().filter(excelEnum -> value.equals(excelEnum)).findFirst().orElse(null);

            if (Objects.nonNull(importExcelEnum)) {
                continue;
            }
            buildDialConfig(config, value, data);
        }
        return config;
    }

    private SysDialConfig buildModel(DialConfigImportExcelResult obj) {

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return null;
        }
        // 初始化数据
        initData(excelTitleRelations, obj.getUser(), Lists.newArrayList(SysDialConfigTemplateImportExcelEnum.getLabel()));

        SysDialConfig config = new SysDialConfig();
        // TODO 暂时写死
        config.setSessionPathTrack(0);

        List<Object> data = obj.getData();

        SysDialConfigTemplateImportExcelEnum[] values = SysDialConfigTemplateImportExcelEnum.values();
        for (SysDialConfigTemplateImportExcelEnum value : values) {
            buildDialConfig(config, value, data);
        }
        return config;
    }

    public void buildDialConfig(SysDialConfig config, SysDialConfigTemplateImportExcelEnum value, List<Object> data) {
        if (SysDialConfigTemplateImportExcelEnum.CELL_0.equals(value)) {
            // 序号列
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_0);
            if (Objects.nonNull(dataValue)) {
                config.setSerialNumber(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_1.equals(value)) {
            // 机构
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_1);
            if (Objects.nonNull(dataValue)) {
                Integer orgId = null;
                for (Map.Entry<Integer, Org> entry : orgDataMap.entrySet()) {
                    if (Objects.equals(entry.getValue().getOrgName(), dataValue.toString())) {
                        orgId = entry.getKey();
                        break;
                    }
                }
                config.setOrgId(orgId);
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_2.equals(value)) {
            // 分组
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_2);
            if (Objects.nonNull(dataValue)) {
                // 先获取机构
                Integer orgId = -1;
                Object orgDataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_1);
                if (Objects.nonNull(orgDataValue)) {
                    for (Map.Entry<Integer, Org> entry : orgDataMap.entrySet()) {
                        if (Objects.equals(entry.getValue().getOrgName(), orgDataValue.toString())) {
                            orgId = entry.getKey();
                            break;
                        }
                    }
                }
                List<OrgGroupData> orgGroupData = groupNameDataMap.get(orgId);
                if (CollectionUtils.isEmpty(orgGroupData)) {
                    orgGroupData = new ArrayList<>();
                }
                String[] groupNames = StringUtils.split(dataValue.toString(), BaseConstant.COMMA);
                List<Integer> groupIds = new LinkedList<>();
                Set<String> addGroupNameAll = new HashSet<>();
                boolean existsFlag = false;
                for (String groupName : groupNames) {
                    existsFlag = false;
                    for (OrgGroupData entry : orgGroupData) {
                        if (entry.getName().equals(groupName)) {
                            groupIds.add(entry.getId());
                            existsFlag = true;
                            break;
                        }
                    }
                    if (!existsFlag) {
                        addGroupNameAll.add(groupName);
                    }
                }
                config.setGroupIds(groupIds);
                // 添加自定义分组
                if (!CollectionUtils.isEmpty(addGroupNameAll)) {
                    config.setGroupNames(Lists.newArrayList(addGroupNameAll));
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_3.equals(value)) {
            // 拨测类型
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_3);
            if (Objects.nonNull(dataValue)) {
                config.setConfigType(ConfigTypeEnum.code(dataValue.toString()));
                // 判断是否 UDP Trace SIP 类型协议
                if (ConfigTypeEnum.UDP_TRACE_SIP.lable().equalsIgnoreCase(dataValue.toString())) {
                    config.setSipPro(1);
                } else {
                    config.setSipPro(0);
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_4.equals(value)) {
            // 探针IP
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_4);
            if (Objects.nonNull(dataValue)) {
                // 简写Ipv6格式
                config.setSourceIp(dataValue.toString());
                // 采集器编码
                config.setGetherCode(getherDataMap.getOrDefault(config.getOrgId() + "_" +
                        IpVerify.getShortIPv6(dataValue.toString()), null));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_5.equals(value)) {
            // 探针端口
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_5);
            if (Objects.nonNull(dataValue)) {
                Integer configType = config.getConfigType();
                if (Objects.isNull(configType)) {
                    Object configTypeValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_3);
                    if (Objects.nonNull(configTypeValue)) {
                        configType = ConfigTypeEnum.code(configTypeValue.toString());
                    }
                }
                if (ConfigTypeEnum.ICMP_TRACE.code() == configType ||
                        ConfigTypeEnum.ICMP_PING.code() == configType) {
                    config.setSourcePort(null);
                } else {
                    config.setSourcePort(Integer.valueOf(dataValue.toString()));
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_6.equals(value)) {
            // 目标IP
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_6);
            if (Objects.nonNull(dataValue)) {
                // 简写Ipv6格式
                config.setDestIp(dataValue.toString());
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_7.equals(value)) {
            // MAC
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_7);
            if (Objects.nonNull(dataValue)) {
                config.setDestMac(dataValue.toString());
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_8.equals(value)) {
            // 是否为动态IP
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_8);
            if (Objects.nonNull(dataValue)) {
                Integer state = null;
                if (Objects.equals(YesAndNoEnum.YES.lable(), dataValue.toString())) {
                    state = 1;
                } else if (Objects.equals(YesAndNoEnum.NO.lable(), dataValue.toString())) {
                    state = 0;
                }
                config.setDynamicIp(state);
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_9.equals(value)) {
            // 目标端口
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_9);
            if (Objects.nonNull(dataValue)) {
                Integer configType = config.getConfigType();
                if (Objects.isNull(configType)) {
                    Object configTypeValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_3);
                    if (Objects.nonNull(configTypeValue)) {
                        configType = ConfigTypeEnum.code(configTypeValue.toString());
                    }
                }
                if (ConfigTypeEnum.ICMP_TRACE.code() == configType ||
                        ConfigTypeEnum.ICMP_PING.code() == configType) {
                    config.setDestPort(null);
                } else {
                    config.setDestPort(Integer.valueOf(dataValue.toString()));
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_10.equals(value)) {
            // 目标名称
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_10);
            if (Objects.nonNull(dataValue)) {
                config.setDestIpName(dataValue.toString());
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_11.equals(value)) {
            // 起始TTL
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_11);
            if (Objects.nonNull(dataValue)) {
                config.setStartTtl(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_12.equals(value)) {
            // 起始TTL
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_12);
            if (Objects.nonNull(dataValue)) {
                config.setEndTtl(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_13.equals(value)) {
            // 运维等级
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_13);
            if (Objects.nonNull(dataValue)) {
                config.setMaintainLevel(MaintainLevelEnum.code(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_14.equals(value)) {
            // 目标类型
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_14);
            if (Objects.nonNull(dataValue)) {
                String destType = destTypeDataMap.getOrDefault(dataValue.toString(), null);
                if (Objects.nonNull(destType)) {
                    config.setDestType(Integer.valueOf(destType));
                    config.setDestTypeName(dataValue.toString());
                } else {
                    // 添加自定义目标类型
                    config.setDestType(null);
                    config.setAddDestTypeName(dataValue.toString());
                    config.setDestTypeName(dataValue.toString());
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_15.equals(value)) {
            // 拨测频率
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_15);
            if (Objects.nonNull(dataValue)) {
                String dialInterval = dialIntervalDataMap.getOrDefault(dataValue.toString(), null);
                if (Objects.nonNull(dialInterval)) {
                    config.setDialInterval(Integer.valueOf(dialInterval));
                } else {
                    config.setDialInterval(null);
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_16.equals(value)) {
            // 发包个数
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_16);
            if (Objects.nonNull(dataValue)) {
                config.setPacketNum(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_17.equals(value)) {
            // 包大小
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_17);
            if (Objects.nonNull(dataValue)) {
                if (Objects.equals(dataValue.toString(), localeMessage.getMessage("probeTask.MinimumBytes"))) {
                    config.setPacketSize(-1);
                } else {
                    config.setPacketSize(Integer.valueOf(dataValue.toString()));
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_18.equals(value)) {
            // 中断阈值
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_18);
            if (Objects.nonNull(dataValue)) {
                config.setBeThrValue(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_19.equals(value)) {
            // 时延劣化阈值
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_19);
            if (Objects.nonNull(dataValue)) {
                config.setDeThrValue(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_20.equals(value)) {
            // 丢包劣化阈值
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_20);
            if (Objects.nonNull(dataValue)) {
                String[] lossDegradationThresholds = StringUtils.split(dataValue.toString(), ",");
                if (lossDegradationThresholds.length == BaseConstant.FIGURE_3) {
                    config.setLrDeThrValue(Integer.valueOf(lossDegradationThresholds[0]));
                    config.setLrDeContinueNum(Integer.valueOf(lossDegradationThresholds[1]));
                    config.setLrDeReachPer(Integer.valueOf(lossDegradationThresholds[2]));
                }
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_21.equals(value)) {
            // 路由波动告警
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_21);
            if (Objects.nonNull(dataValue)) {
                Integer state = null;
                if (Objects.equals(YesAndNoEnum.YES.lable(), dataValue.toString())) {
                    state = 1;
                } else if (Objects.equals(YesAndNoEnum.NO.lable(), dataValue.toString())) {
                    state = 0;
                }
                config.setSurgeAlarm(state);
            }

        } else if (SysDialConfigTemplateImportExcelEnum.CELL_22.equals(value)) {
            // 定位到目标中断时不产生中断事件
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_22);
            if (Objects.nonNull(dataValue)) {
                Integer state = null;
                if (Objects.equals(YesAndNoEnum.NO.lable(), dataValue.toString())) {
                    state = 1;
                } else if (Objects.equals(YesAndNoEnum.YES.lable(), dataValue.toString())) {
                    state = 0;
                }
                config.setInterruptState(state);
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_23.equals(value)) {
            // 时延劣化灵敏度
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_23);
            if (Objects.nonNull(dataValue)) {
                config.setSens(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_24.equals(value)) {
            // 时延劣化经验值
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_24);
            if (Objects.nonNull(dataValue)) {
                config.setDelayThreshold(Integer.valueOf(dataValue.toString()));
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_25.equals(value)) {
            // 所在位置
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_25);
            if (Objects.nonNull(dataValue)) {
                config.setLocation(dataValue.toString());
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_26.equals(value)) {
            // 跨NAT监测
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_26);
            Integer state = 0;
            if (Objects.nonNull(dataValue)) {
                Integer configType = config.getConfigType();
                if (Objects.isNull(configType)) {
                    Object configTypeValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_3);
                    if (Objects.nonNull(configTypeValue)) {
                        configType = ConfigTypeEnum.code(configTypeValue.toString());
                    }
                }
                if (ConfigTypeEnum.ICMP_TRACE.code() == configType ||
                        ConfigTypeEnum.ICMP_PING.code() == configType) {
                    state = 0;
                } else {
                    if (Objects.equals(YesAndNoEnum.YES.lable(), dataValue.toString())) {
                        state = 1;
                    } else if (Objects.equals(YesAndNoEnum.NO.lable(), dataValue.toString())) {
                        state = 0;
                    }
                }
            }
            config.setNetState(state);
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_32.equals(value)) {
            Object dataValue = this.getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_32);
            if (Objects.nonNull(dataValue)) {
                Integer configType = config.getConfigType();
                if (Objects.isNull(configType)) {
                    Object configTypeValue = this.getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_3);
                    if (Objects.nonNull(configTypeValue)) {
                        configType = ConfigTypeEnum.code(configTypeValue.toString());
                    }
                }

                if (ConfigTypeEnum.TCP_TRACE_7.code() == configType) {
                    if (Objects.equals(YesAndNoEnum.YES.lable(), dataValue.toString())) {
                        config.setSessionPathTrack(1);
                    } else if (Objects.equals(YesAndNoEnum.NO.lable(), dataValue.toString())) {
                        config.setSessionPathTrack(0);
                    }
                } else {
                    config.setSessionPathTrack(0);
                }
            } else {
                config.setSessionPathTrack(0);
            }
        } else if (SysDialConfigTemplateImportExcelEnum.CELL_27.equals(value)) {
            // TOS值
            Object dataValue = getDataValue(data, SysDialConfigTemplateImportExcelEnum.CELL_27);
            Integer tosValue = 0;
            if (Objects.nonNull(dataValue)) {
                tosValue = Integer.valueOf(dataValue.toString());
            }
            config.setTosValue(tosValue);
        } else {
            logger.info("没有找到相应处理器");
        }
    }

    /***
     * 排除非法字符
     */
    private Object getDataValue(List<Object> excelData, SysDialConfigTemplateImportExcelEnum excelEnum) {
        Integer colNumber = titleNumberRelation.getOrDefault(excelEnum.getName(), -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value.toString()) && StringUtils.isNotBlank(value.toString())) {
            // 排除 --
            if (!BaseConstant.BARRE.equalsIgnoreCase(value.toString())) {
                return value;
            }
        }
        return null;
    }

    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        orgDataMap.clear();
        groupNameDataMap.clear();
        getherDataMap.clear();
        destTypeDataMap.clear();
        dialIntervalDataMap.clear();
        return false;
    }

    static class OrgGroupData {
        private Integer id;
        private String name;

        public Integer getId() {
            return id;
        }

        public void setId(Integer id) {
            this.id = id;
        }

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }
    }
}
