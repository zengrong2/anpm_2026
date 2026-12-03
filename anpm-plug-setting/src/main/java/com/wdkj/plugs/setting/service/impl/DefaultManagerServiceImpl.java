package com.wdkj.plugs.setting.service.impl;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import cn.hutool.extra.spring.SpringUtil;
import com.alibaba.fastjson.JSONObject;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.model.po.SysCodeTable;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.setting.dao.IDefaultManagerDao;
import com.wdkj.plugs.setting.service.IDefaultManagerService;
import com.wdkj.plugs.setting.utils.ResultUtils;
import com.wdkj.plugs.utils.enu.BoolStateEnum;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.CycleTimeEnum;
import com.wdkj.plugs.utils.enu.airs.DictAirs;
import com.wdkj.plugs.utils.enu.dicts.*;
import org.apache.commons.lang3.ArrayUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.util.Assert;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class DefaultManagerServiceImpl implements IDefaultManagerService {
	@Autowired
	private LocaleMessage localeMessage;
    protected static final Logger logger = LoggerFactory.getLogger(DefaultManagerServiceImpl.class);

    @Resource
    private IDefaultManagerDao defaultManagerMapper;
    @Autowired
    private ISecretKeyService secretKeyService;

    /**
     * 检查字典配置是否纯真
     *
     * @param airs 字典定义
     * @return 返回 "true" 表示字典配置存在
     */
    private boolean checkDictAirs(DictAirs airs) {
        Integer size = this.defaultManagerMapper.getDefDictConfigSize(
                airs.getCode(),
                airs.getParentCode()
        );
        return Objects.nonNull(size) && size > 0;
    }

    /**
     * 新增字典配置
     * <p>检查字典配置是否存在，不存在则新增该配置</p>
     *
     * @param airs 字典定义
     */
    private void saveDictConfig(DictAirs airs) {
        if (Objects.nonNull(airs)) {
            if (!this.checkDictAirs(airs)) {
                CodeTable config = new CodeTable();
                config.setKey(airs.getCode());
                config.setLable(airs.getLabel());
                config.setParentType(airs.getParentCode());
                config.setValue(airs.getInitDefaultValue());
                config.setUnit(airs.getInitDefaultUnit());
                config.setDescription(airs.getDescription());
                if (StringUtils.isNotEmpty(airs.getDeclaration())) {
                    // 数据库字段限制长度 50 字符
                    if (airs.getDeclaration().length() > FIGURE_50) {
                        config.setUnitDef(airs.getDeclaration().substring(0, 47) + "...");
                    } else {
                        config.setUnitDef(airs.getDeclaration());
                    }
                }
                // 状态（0：无效 1：有效）
                config.setStatus(1);
                int size = this.defaultManagerMapper.insertDefDictConfig(config);
                logger.info("New {} dict config: {}.", size, config);
            }
        }
    }

    /**
     * 新增字典配置组
     * <p>批量新增字典配置，过滤已存在的</p>
     *
     * @param airs 字典配置列表
     */
    private void saveDictConfig(DictAirs[] airs) {
        if (ArrayUtils.isNotEmpty(airs)) {
            for (DictAirs air : airs) {
                this.saveDictConfig(air);
            }
        }
    }

    /**
     * 校验检查字典配置
     *
     * @param airs 字典配置
     */
    private void decideDefConfig(DictAirs airs) {
        if (!this.checkDictAirs(airs)) {
            this.saveDictConfig(DefaultManagerEnum.values());
            this.saveDictConfig(HighFrequencyMonitorEnum.values());
            this.saveDictConfig(OrdinaryDialTestEnum.values());
            this.saveDictConfig(ProbeMonitorEnum.values());
            this.saveDictConfig(RelayCollectEnum.values());
            this.saveDictConfig(UrgentNoticeEnum.values());
            this.saveDictConfig(airs);
        }
    }

    /**
     * 更新字典配置
     *
     * @param value 字典值
     * @param airs  字典定义
     */
    private void updateDictAirs(String value, DictAirs airs) {
        this.updateDictAirs(value, StringUtils.EMPTY, airs);
    }

    /**
     * 更新字典配置
     *
     * @param value 字典值
     * @param unit  字典单位
     * @param airs  字典定义
     */
    private void updateDictAirs(String value, String unit, DictAirs airs) {
        Integer size = this.defaultManagerMapper.updateDefDictConfig(value, unit, airs.getCode(), airs.getParentCode());
        if (Objects.isNull(size) || size <= 0) {
            if (!this.checkDictAirs(airs)) {
                this.saveDictConfig(airs);
                if (this.checkDictAirs(airs)) {
                    this.updateDictAirs(value, unit, airs);
                }
            }
        }
    }

    @Override
    public Result<DefProbeMonitor> getProbeMonitor() {
        this.decideDefConfig(DefaultManagerEnum.PROBE_MONITOR);
        DictAirs airs = ProbeMonitorEnum.HEARTBEAT;
        List<CodeTable> configList = this.defaultManagerMapper.getDefDictConfigList(null, airs.getCode(), airs.getParentCode());
        DefProbeMonitor probeMonitor = new DefProbeMonitor();
        if (!CollectionUtils.isEmpty(configList)) {
            for (CodeTable config : configList) {
                probeMonitor.setHeartbeat(config.getValue());
                probeMonitor.setHeartbeatUnit(config.getUnit());
            }
        }
        return ResultUtils.OK(probeMonitor);
    }

    @Override
    public Result<String> modifyProbeMonitor(DefProbeMonitor def) {
        try {
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getHeartbeatUnit()), localeMessage.getMessage("setting.PHTDU"));
        } catch (Exception e) {
            logger.error("无效的：{}.", e.getMessage());
            return ResultUtils.FAIL(localeMessage.getMessage("setting.Invalid") + e.getMessage());
        }
        this.updateDictAirs(def.getHeartbeat(), def.getHeartbeatUnit(), ProbeMonitorEnum.HEARTBEAT);
        return ResultUtils.OK(DefaultManagerEnum.PROBE_MONITOR.getLabel() + localeMessage.getMessage("setting.CUS"));
    }

    @Override
    public Result<DefUrgentNotice> getUrgentNotice() {
        this.decideDefConfig(DefaultManagerEnum.URGENT_NOTICE);
        List<CodeTable> configList = this.defaultManagerMapper.getDefDictConfigList(null, null,
                DefaultManagerEnum.URGENT_NOTICE.getCode()
        );
        DefUrgentNotice urgentNotice = new DefUrgentNotice();
        if (!CollectionUtils.isEmpty(configList)) {
            DictAirs airs;
            for (CodeTable config : configList) {
                if (Objects.nonNull(airs = UrgentNoticeEnum.getDictAirs(config.getKey()))) {
                    if (UrgentNoticeEnum.CYCLE.equals(airs)) {
                        urgentNotice.setCycle(config.getValue());
                        urgentNotice.setCycleUnit(config.getUnit());
                    } else if (UrgentNoticeEnum.QUANTITY.equals(airs)) {
                        urgentNotice.setQuantity(config.getValue());
                    }
                }
            }
        }
        return ResultUtils.OK(urgentNotice);
    }

    @Override
    public Result<String> modifyUrgentNotice(DefUrgentNotice def) {
        try {
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getCycleUnit()), localeMessage.getMessage("setting.AlarmPeriodT"));
        } catch (Exception e) {
            logger.error("无效的：{}.", e.getMessage());
            return ResultUtils.FAIL(localeMessage.getMessage("setting.Invalid") + e.getMessage());
        }
        this.updateDictAirs(def.getCycle(), def.getCycleUnit(), UrgentNoticeEnum.CYCLE);
        this.updateDictAirs(def.getQuantity(), UrgentNoticeEnum.QUANTITY);
        return ResultUtils.OK(DefaultManagerEnum.URGENT_NOTICE.getLabel() + localeMessage.getMessage("setting.CUS"));
    }

    @Override
    public Result<DefOrdinaryDialTest> getOrdinaryDialTest() {
        this.decideDefConfig(DefaultManagerEnum.ORDINARY_DIAL_TEST);
        List<CodeTable> configList = this.defaultManagerMapper.getDefDictConfigList(null, null,
                DefaultManagerEnum.ORDINARY_DIAL_TEST.getCode()
        );
        DefOrdinaryDialTest ordinaryDialTest = new DefOrdinaryDialTest();
        if (!CollectionUtils.isEmpty(configList)) {
            DictAirs airs;
            for (CodeTable config : configList) {
                if (Objects.nonNull(airs = OrdinaryDialTestEnum.getDictAirs(config.getKey()))) {
                    if (OrdinaryDialTestEnum.PROBE_PORT.equals(airs)) {
                        ordinaryDialTest.setProbePort(config.getValue());
                    } else if (OrdinaryDialTestEnum.UDP_TARGET_PORT.equals(airs)) {
                        ordinaryDialTest.setUdpTargetPort(config.getValue());
                    } else if (OrdinaryDialTestEnum.TCP_TARGET_PORT.equals(airs)) {
                        ordinaryDialTest.setTcpTargetPort(config.getValue());
                    } else if (OrdinaryDialTestEnum.DIAL_FREQUENCY.equals(airs)) {
                        ordinaryDialTest.setDialFrequency(config.getValue());
                        ordinaryDialTest.setDialFrequencyUnit(config.getUnit());
                    } else if (OrdinaryDialTestEnum.START_TTL.equals(airs)) {
                        ordinaryDialTest.setStartTTL(config.getValue());
                    } else if (OrdinaryDialTestEnum.TRACE_LIMIT_HOPS.equals(airs)) {
                        ordinaryDialTest.setTraceLimitHops(config.getValue());
                    } else if (OrdinaryDialTestEnum.INTERRUPT_GENERATION_THRESHOLD.equals(airs)) {
                        ordinaryDialTest.setInterruptGenerationThreshold(config.getValue());
                    } else if (OrdinaryDialTestEnum.DELAY_DEGR_GENERATION_THRESHOLD.equals(airs)) {
                        ordinaryDialTest.setDelayDegrGenerationThreshold(config.getValue());
                    } else if (OrdinaryDialTestEnum.LOSS_DEGR_GENERATION_THRESHOLD.equals(airs)) {
                        ordinaryDialTest.setLossDegrGenerationThreshold(config.getValue());
                    }
                }
            }
        }
        return ResultUtils.OK(ordinaryDialTest);
    }

    @Override
    public Result<String> modifyOrdinaryDialTest(DefOrdinaryDialTest def) {
        try {
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getDialFrequencyUnit()), localeMessage.getMessage("setting.DTFU"));
        } catch (Exception e) {
            logger.error("无效的：{}.", e.getMessage());
            return ResultUtils.FAIL(localeMessage.getMessage("setting.Invalid") + e.getMessage());
        }
        this.updateDictAirs(def.getProbePort(), OrdinaryDialTestEnum.PROBE_PORT);
        this.updateDictAirs(def.getUdpTargetPort(), OrdinaryDialTestEnum.UDP_TARGET_PORT);
        this.updateDictAirs(def.getTcpTargetPort(), OrdinaryDialTestEnum.TCP_TARGET_PORT);
        this.updateDictAirs(def.getDialFrequency(), def.getDialFrequencyUnit(), OrdinaryDialTestEnum.DIAL_FREQUENCY);
        this.updateDictAirs(def.getStartTTL(), OrdinaryDialTestEnum.START_TTL);
        this.updateDictAirs(def.getTraceLimitHops(), OrdinaryDialTestEnum.TRACE_LIMIT_HOPS);
        this.updateDictAirs(def.getInterruptGenerationThreshold(), OrdinaryDialTestEnum.INTERRUPT_GENERATION_THRESHOLD);
        this.updateDictAirs(def.getDelayDegrGenerationThreshold(), OrdinaryDialTestEnum.DELAY_DEGR_GENERATION_THRESHOLD);
        this.updateDictAirs(def.getLossDegrGenerationThreshold(), OrdinaryDialTestEnum.LOSS_DEGR_GENERATION_THRESHOLD);
        return ResultUtils.OK(DefaultManagerEnum.ORDINARY_DIAL_TEST.getLabel() + localeMessage.getMessage("setting.CUS"));
    }

    @Override
    public Result<DefHighFrequencyMonitor> getHighFrequencyMonitor() {
        this.decideDefConfig(DefaultManagerEnum.HIGH_FREQUENCY_MONITOR);
        List<CodeTable> configList = this.defaultManagerMapper.getDefDictConfigList(null, null,
                DefaultManagerEnum.HIGH_FREQUENCY_MONITOR.getCode()
        );
        DefHighFrequencyMonitor highFrequencyMonitor = new DefHighFrequencyMonitor();
        if (!CollectionUtils.isEmpty(configList)) {
            DictAirs airs;
            for (CodeTable config : configList) {
                if (Objects.nonNull(airs = HighFrequencyMonitorEnum.getDictAirs(config.getKey()))) {
                    if (HighFrequencyMonitorEnum.PROBE_PORT.equals(airs)) {
                        highFrequencyMonitor.setProbePort(config.getValue());
                    } else if (HighFrequencyMonitorEnum.UDP_TARGET_PORT.equals(airs)) {
                        highFrequencyMonitor.setUdpTargetPort(config.getValue());
                    } else if (HighFrequencyMonitorEnum.TCP_TARGET_PORT.equals(airs)) {
                        highFrequencyMonitor.setTcpTargetPort(config.getValue());
                    } else if (HighFrequencyMonitorEnum.START_TTL.equals(airs)) {
                        highFrequencyMonitor.setStartTTL(config.getValue());
                    } else if (HighFrequencyMonitorEnum.TRACE_LIMIT_HOPS.equals(airs)) {
                        highFrequencyMonitor.setTraceLimitHops(config.getValue());
                    } else if (HighFrequencyMonitorEnum.WINDOW_SIZE.equals(airs)) {
                        highFrequencyMonitor.setWindowSize(config.getValue());
                    } else if (HighFrequencyMonitorEnum.LOCATION_COUNT.equals(airs)) {
                        highFrequencyMonitor.setLocationCount(config.getValue());
                    } else if (HighFrequencyMonitorEnum.DETERIOR_ATIONALARM.equals(airs)) {
                        highFrequencyMonitor.setDeteriorationAlarm(config.getValue());
                    } else if (HighFrequencyMonitorEnum.DETERIOR_ATIONALARM_STATE.equals(airs)) {
                        highFrequencyMonitor.setDeteriorationAlarmState(config.getValue());
                    }
                }
            }
        }
        return ResultUtils.OK(highFrequencyMonitor);
    }

    @Override
    public Result<String> modifyHighFrequencyMonitor(DefHighFrequencyMonitor def) {
        try {
            Assert.notNull(def.getDeteriorationAlarmState(), localeMessage.getMessage("setting.DAS"));
            Assert.isTrue(BoolStateEnum.hasEnumeratorValues(def.getDeteriorationAlarmState()), localeMessage.getMessage("setting.DAS"));
            float blockThreshold = Float.parseFloat(def.getDeteriorationAlarm());
            Assert.isTrue(blockThreshold >= 0.0F && blockThreshold <= 100.0F, localeMessage.getMessage("setting.DASL01"));
        } catch (Exception e) {
            logger.error("无效的：{}.", e.getMessage());
            return ResultUtils.FAIL(localeMessage.getMessage("setting.Invalid") + e.getMessage());
        }
        this.updateDictAirs(def.getProbePort(), HighFrequencyMonitorEnum.PROBE_PORT);
        this.updateDictAirs(def.getUdpTargetPort(), HighFrequencyMonitorEnum.UDP_TARGET_PORT);
        this.updateDictAirs(def.getTcpTargetPort(), HighFrequencyMonitorEnum.TCP_TARGET_PORT);
        this.updateDictAirs(def.getStartTTL(), HighFrequencyMonitorEnum.START_TTL);
        this.updateDictAirs(def.getTraceLimitHops(), HighFrequencyMonitorEnum.TRACE_LIMIT_HOPS);
        this.updateDictAirs(def.getWindowSize(), HighFrequencyMonitorEnum.WINDOW_SIZE);
        this.updateDictAirs(def.getLocationCount(), HighFrequencyMonitorEnum.LOCATION_COUNT);
        this.updateDictAirs(def.getDeteriorationAlarmState(), HighFrequencyMonitorEnum.DETERIOR_ATIONALARM_STATE);
        this.updateDictAirs(def.getDeteriorationAlarm(), HighFrequencyMonitorEnum.DETERIOR_ATIONALARM);
        return ResultUtils.OK(DefaultManagerEnum.HIGH_FREQUENCY_MONITOR.getLabel() + localeMessage.getMessage("setting.CUS"));
    }

    @Override
    public Result<DefRelayCollect> getRelayCollect() {
        this.decideDefConfig(DefaultManagerEnum.RELAY_COLLECT);
        List<CodeTable> configList = this.defaultManagerMapper.getDefDictConfigList(null, null,
                DefaultManagerEnum.RELAY_COLLECT.getCode()
        );
        DefRelayCollect relayCollect = new DefRelayCollect();
        if (!CollectionUtils.isEmpty(configList)) {
            DictAirs airs;
            for (CodeTable config : configList) {
                if (Objects.nonNull(airs = RelayCollectEnum.getDictAirs(config.getKey()))) {
                    if (RelayCollectEnum.DELAY_LOSS_RATE.equals(airs)) {
                        relayCollect.setDelayLossRate(config.getValue());
                        relayCollect.setDelayLossRateUnit(config.getUnit());
                    } else if (RelayCollectEnum.FLOW.equals(airs)) {
                        relayCollect.setFlow(config.getValue());
                        relayCollect.setFlowUnit(config.getUnit());
                    } else if (RelayCollectEnum.DEVICE.equals(airs)) {
                        relayCollect.setDevice(config.getValue());
                        relayCollect.setDeviceUnit(config.getUnit());
                    } else if (RelayCollectEnum.INTERRUPT_GENERATION_THRESHOLD.equals(airs)) {
                        relayCollect.setInterruptGenerationThreshold(config.getValue());
                    } else if (RelayCollectEnum.DELAY_DEGR_GENERATION_THRESHOLD.equals(airs)) {
                        relayCollect.setDelayDegrGenerationThreshold(config.getValue());
                    } else if (RelayCollectEnum.LOSS_DEGR_GENERATION_THRESHOLD.equals(airs)) {
                        relayCollect.setLossDegrGenerationThreshold(config.getValue());
                    } else if (RelayCollectEnum.BLOCK_THRESHOLD.equals(airs)) {
                        relayCollect.setBlockThreshold(config.getValue());
                    }
                }
            }
        }
        return ResultUtils.OK(relayCollect);
    }

    @Override
    public Result<String> modifyRelayCollect(DefRelayCollect def) {
        try {
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getDelayLossRateUnit()), localeMessage.getMessage("setting.DLRDU"));
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getFlowUnit()), localeMessage.getMessage("setting.FlowDataUnit"));
            Assert.isTrue(CycleTimeEnum.hasEnumeratorValues(def.getDeviceUnit()), localeMessage.getMessage("setting.DIDU"));
            Assert.notNull(def.getBlockThreshold(), localeMessage.getMessage("setting.congestionThreshold"));
            float blockThreshold = Float.parseFloat(def.getBlockThreshold());
            Assert.isTrue(blockThreshold >= 0.0F && blockThreshold <= 100.0F, localeMessage.getMessage("setting.CTL01"));
        } catch (Exception e) {
            logger.error("无效的：{}.", e.getMessage());
            return ResultUtils.FAIL(localeMessage.getMessage("setting.Invalid") + e.getMessage());
        }
        this.updateDictAirs(def.getDelayLossRate(), def.getDelayLossRateUnit(), RelayCollectEnum.DELAY_LOSS_RATE);
        this.updateDictAirs(def.getFlow(), def.getFlowUnit(), RelayCollectEnum.FLOW);
        this.updateDictAirs(def.getDevice(), def.getDeviceUnit(), RelayCollectEnum.DEVICE);
        this.updateDictAirs(def.getInterruptGenerationThreshold(), RelayCollectEnum.INTERRUPT_GENERATION_THRESHOLD);
        this.updateDictAirs(def.getDelayDegrGenerationThreshold(), RelayCollectEnum.DELAY_DEGR_GENERATION_THRESHOLD);
        this.updateDictAirs(def.getLossDegrGenerationThreshold(), RelayCollectEnum.LOSS_DEGR_GENERATION_THRESHOLD);
        this.updateDictAirs(def.getBlockThreshold(), RelayCollectEnum.BLOCK_THRESHOLD);
        return ResultUtils.OK(DefaultManagerEnum.RELAY_COLLECT.getLabel() + localeMessage.getMessage("setting.CUS"));
    }

    @Override
    /***
     *  翻译国际化标签
     */
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DEFAULT_VALUE_MANAGE)
    public List<Map<String, Object>> getCodeTableChildInfos(String parentType) {
        List<Map<String, Object>> map = defaultManagerMapper.getCodeTableChildInfos(parentType);
        if (!CollectionUtils.isEmpty(map)) {
            // 针对于 open 数据库，专门做个 字符串的 转义
            for (Map<String, Object> dataMap : map) {
                for (Map.Entry<String, Object> entry : dataMap.entrySet()) {
                    if (entry.getValue() != null) {
                        dataMap.put(entry.getKey(), entry.getValue().toString().replaceAll("\\\\", ""));
                    }
                }
            }
        }
        return map;
    }

    @Override
    public String bactchUpdateCodeTables(String codes) throws Exception {
        if (StringUtils.isBlank(codes)) {
            throw new Exception(localeMessage.getMessage("setting.UTCPTBE"));
        }
        List<SysCodeTable> codeList = JSONObject.parseArray(codes, SysCodeTable.class);
        if (CollectionUtils.isEmpty(codeList)) {
            return "";
        }
        for (SysCodeTable sysCodeTable : codeList) {
            boolean isEn = false;
            //            如果是valueType是userName  或者 pwd 需要解密
            if (USERNAME.equals(sysCodeTable.getValueType()) || PWD.equals(sysCodeTable.getValueType())) {
                sysCodeTable.setValue(secretKeyService.getRealValueByWeb(sysCodeTable.getValue()));
                isEn = true;
            }
            if (isEn) {
                sysCodeTable.setValue(secretKeyService.enAnddeByServer(sysCodeTable.getValue(), 1));
            }
            CodeTable defDictConfig = defaultManagerMapper.getDefDictConfigById(sysCodeTable.getId());
            if (Objects.isNull(defDictConfig)) {
                defaultManagerMapper.insertDefDictConfigBySelective(sysCodeTable);
            } else {
                sysCodeTable.setValueDef(null);
                defaultManagerMapper.updateByPrimaryKeyBySelective(sysCodeTable);
            }
        }
        return "";
    }

    /**
     * 验证参数
     *
     * @param sysCodeTable
     * @return
     */
    private String checkParams(SysCodeTable sysCodeTable) {
        if (sysCodeTable.getId() == null) {
            return localeMessage.getMessage("backup.idCannotBeEmpty");
        }
        CodeTable codeTable = defaultManagerMapper.getDefDictConfigById(sysCodeTable.getId());
        if (codeTable == null) {
            return localeMessage.getMessage("setting.DVNLE");
        }
        if (sysCodeTable.getId() <= FIGURE_0) {
            return localeMessage.getMessage("setting.idFormatIsIncorrect");
        }
        if (sysCodeTable.getStatus() == null) {
            return localeMessage.getMessage("setting.StatusCannot");
        }
        if (sysCodeTable.getStatus() <= FIGURE_0) {
            return localeMessage.getMessage("setting.SFII");
        }
        if (sysCodeTable.getConceal() == null) {
            return localeMessage.getMessage("setting.HSCBE");
        }
        if (sysCodeTable.getConceal() != FIGURE_0 && sysCodeTable.getConceal() != FIGURE_1 && sysCodeTable.getConceal() != FIGURE_2) {
            return localeMessage.getMessage("setting.HSFII");
        }
        //验证value
//        if (!sysCodeTable.getValueType().equals("checkBox")) {
//            String value = CheckParamsUtils.checkSpecialString(false,sysCodeTable.getValue(),"value",200);
//            if(StringUtils.isNotEmpty(value)){
//                return value;
//            }
//        }

//        if("0".equals(sysCodeTable.getValue())){
//            return "value格式不正确";
//        }
        return "";
    }

    @Override
    /***
     *  翻译国际化标签
     */
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DEFAULT_VALUE_MANAGE)
    public CodeTable getSysCodeTableParam(String key, String parentKey) {
        return defaultManagerMapper.getDefDictConfigByKey(key, parentKey);
    }

    @Override
    public void initLanguage() {
        ILanguageConfigService bean = SpringUtil.getBean(ILanguageConfigService.class);
        if (Objects.nonNull(bean)) {
            bean.initCache();
        }
    }
}
