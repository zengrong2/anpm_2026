package com.wdkj.plugs.probetask.web;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SysDialConfigLinkQuery;
import com.wdkj.plugs.model.po.EngineRoute;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.vo.SysDialConfigParamApiVO;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.probetask.service.SysDialConfigService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.ProbeTaskTypeEnum;
import com.wdkj.plugs.utils.enu.wifi.ValidMessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;


import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/3/10
 * 描述：
 */
@RestController
@RequestMapping(value = "/probetask")

public class SysDialConfigApiController extends MController {

    private static Logger logger = LoggerFactory.getLogger(SysDialConfigApiController.class);

    @Resource
    private LocaleMessage localeMessage;
    @Resource
    private SysDialConfigService sysDialConfigService;
    @Resource
    private IOrgQueryService orgQueryService;
    @Value("${anpm.dial.detailsUrl:}")
    private String taskDetailsUrl;

    @Value("${anpm.service.address:}")
    private String anpmServer;

    private String urlPrev = "largescreen";


    @RequestMapping(value = "/getDetailsUrlApi", method = {RequestMethod.GET, RequestMethod.POST})

    public Object getDetailsUrlApi(HttpServletRequest request, SysDialConfigLinkQuery sysDialConfigQuery) throws ServiceException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        sysDialConfigQuery.verifyParam();

        SysDialConfig configQuery = new SysDialConfig();
        configQuery.setSourceIp(sysDialConfigQuery.getSourceIp());
        configQuery.setDestIp(sysDialConfigQuery.getDestIp());
        Integer configType = sysDialConfigQuery.getConfigType();
        if (Objects.isNull(configType)) {
            configType = ConfigTypeEnum.ICMP_TRACE.code();
        }
        configQuery.setConfigType(configType);

        SysDialConfig config = sysDialConfigService.getDialConfigBySelective(configQuery);
        if (Objects.isNull(config)) {
            return new Result<>(MessageEnum.IS_NOT_EXIST, "没有拨测任务");
        }
        String url = getDetailsUrl(config.getId());
        logger.info("请求跳转地址为：{}", url);
        Map<String, String> datas = new HashMap<>(2);
        datas.put("code", MessageEnum.SUCCESS.code() + "");
        datas.put("url", url);
        datas.put("msg", MessageEnum.SUCCESS.lable());

        return datas;

    }

    private String getDetailsUrl(Integer id) {
        String url = anpmServer;
        if (StringUtils.isNotBlank(taskDetailsUrl) && StringUtils.isNotEmpty(taskDetailsUrl)) {
            url = taskDetailsUrl;
        }

        // https://10.0.0.99:2021/largescreen/index.html#/taskIndexItem?taskId=1029
        if (!url.contains(urlPrev)) {
            if (!url.endsWith("/")) {
                url += "/";
            }
            url += urlPrev;
            url += "/index.html#/taskIndexItem";
        }
        if (url.contains("?")) {
            url += "&taskId=" + id;
        } else {
            url += "?taskId=" + id;
        }

        return url;
    }


    @PostMapping("/addDialConfigApi")

    public Result<?> addDialConfigApi(SysDialConfigParamApiVO sysDialConfigVO, HttpServletRequest request) throws ServiceException {

        logger.error("新建拨测任务请求数据：{}", JsonUtils.obj2json(sysDialConfigVO));
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        String paramsResult = checkParams(sysDialConfigVO);
        //验证参数
        if (StringUtils.isNotEmpty(paramsResult)) {
            return new Result<>(MessageEnum.FAIL, paramsResult);
        }

        //验证lisence
        Result<?> resultLisence = sysDialConfigService.lisenceCheck();
        if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
            return resultLisence;
        }
        Map<String, String> lisence = (Map<String, String>) resultLisence.getData();
        if (lisence != null) {
            if (BARRE.equals(lisence.get(END_DATE)) && BARRE.equals(lisence.get(BUY_DATE))) {
                return new Result<>(MessageEnum.NO_LICENSE_ERROR);
            }
        }

        SysDialConfig sysDialConfig = new SysDialConfig();

        sysDialConfig.setDestIpName(sysDialConfigVO.getDestIpName());

        sysDialConfig.setShowSourceIp(sysDialConfigVO.getSourceIp());
        sysDialConfig.setSourceIp(IpVerify.getShortIPv6(sysDialConfigVO.getSourceIp()));

        sysDialConfig.setShowDestIp(sysDialConfigVO.getDestIp());
        sysDialConfig.setDestIp(IpVerify.getShortIPv6(sysDialConfigVO.getDestIp()));


        Integer configType = sysDialConfigVO.getConfigType();
        if (Objects.isNull(configType)) {
            configType = ConfigTypeEnum.ICMP_TRACE.code();
        }
        sysDialConfig.setConfigType(configType);

        /*源ip和目标ip不能相同*/
        if (StringUtils.isNotBlank(sysDialConfig.getSourceIp()) && StringUtils.isNotBlank(sysDialConfig.getDestIp())) {
            if (sysDialConfig.getSourceIp().equals(sysDialConfig.getDestIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.SOURCEIPDIFFERENTTARGETIP"));
            }
        }

        // 设置采集器
        VSysGetherVo sysGether = sysDialConfigService.getGethersBySourceIp(sysDialConfig.getSourceIp(), user.getOrgId());
        if (sysGether == null) {
            return new Result<>(MessageEnum.FAIL, "当前机构下面不存在采集器");
        }
        sysDialConfig.setGetherCode(sysGether.getCode());
        sysDialConfig.setWeek("1,2,3,4,5,6,7");
        sysDialConfig.setIsWeek("1");
        sysDialConfig.setStartDate(DateUtil.formatTime(new Date(), "yyyyMMdd"));
        sysDialConfig.setEndDate("20990101");
        sysDialConfig.setTimeList(Lists.newArrayList("0000-2359"));
        sysDialConfig.setIsPaisheng("0");
        sysDialConfig.setParentId(0);
        sysDialConfig.sethFlag(0);
        sysDialConfig.setAlarmForType(1);
        sysDialConfig.setStartState(1);
        sysDialConfig.setSurgeAlarm(1);//路由波动告警
        sysDialConfig.setDestType(5); // 默认未知

        Map<String, Object> map = sysDialConfigService.getDialDefaultConfig();
        String startTtl = String.valueOf(map.get("startTtl"));
        String endTtl = String.valueOf(map.get("endTtl"));
        Integer beThrValue = Integer.parseInt(String.valueOf(map.get("beThrValue")));
        Integer deThrValue = Integer.parseInt(String.valueOf(map.get("deThrValue")));
        Integer lrDeThrValue = Integer.parseInt(String.valueOf(map.get("lrDeThrValue")));
        Integer lrDeContinueNum = Integer.parseInt(String.valueOf(map.get("lrDeContinueNum")));
        Integer lrDeReachPer = Integer.parseInt(String.valueOf(map.get("lrDeReachPer")));
        Integer dialNum = Integer.valueOf(String.valueOf(map.get("dialNum")));
        Integer dialSize = Integer.valueOf(String.valueOf(map.get("dialSize")));
        Integer dialInterval = Integer.valueOf(String.valueOf(map.get("dialFrequency")));
        // 时延劣化灵敏度
        Integer sens = Integer.valueOf(String.valueOf(map.get("sens")));
        // 时延劣化经验值
        Integer delayThreshold = Integer.valueOf(String.valueOf(map.get("delayThreshold")));
        String interruptDeviceType = String.valueOf(map.getOrDefault("interruptDeviceType", ""));

        // --1-15--
        //默认创建普通拨测任务
        sysDialConfig.setOrgId(user.getOrgId());
        sysDialConfig.setMaintainLevel(FIGURE_1);
        sysDialConfig.setSens(sens);
        sysDialConfig.setDynamicIp(0);
        sysDialConfig.setPacketNum(dialNum);
        sysDialConfig.setPacketSize(dialSize);
        sysDialConfig.setDelayThreshold(delayThreshold);
        sysDialConfig.setDialInterval(dialInterval);
        sysDialConfig.setRoutePath("--" + startTtl + "-" + endTtl + "--");
        sysDialConfig.setDeThrValue(deThrValue);
        sysDialConfig.setBeThrValue(beThrValue);
        sysDialConfig.setLrDeThrValue(lrDeThrValue);
        sysDialConfig.setLrDeContinueNum(lrDeContinueNum);
        sysDialConfig.setLrDeReachPer(lrDeReachPer);
        Integer sourcePort = sysDialConfigVO.getSourcePort();
        if (Objects.isNull(sourcePort)) {
            sysDialConfig.setSourcePort(null != map.get("probePort") ? Integer.valueOf(String.valueOf(map.get("probePort"))) : null);
        } else {
            sysDialConfig.setSourcePort(sourcePort);
        }
        Integer destPort = sysDialConfigVO.getDestPort();
        if (Objects.nonNull(destPort)) {
            sysDialConfig.setDestPort(destPort);
        }

        sysDialConfig.setDestIpType(1);
        sysDialConfig.setTaskType(ProbeTaskTypeEnum.MANUAL_TEST.code());
        sysDialConfig.setSurgeAlarm(sysDialConfig.getSurgeAlarm() == null ? 0 : sysDialConfig.getSurgeAlarm());
        String taskCode = sysDialConfigService.setTaskCode(sysDialConfig.getConfigType(), sysDialConfig.getRoutePath());
        sysDialConfig.setTaskNum(taskCode);
        sysDialConfig.setCreatorId(user.getId());
        sysDialConfig.setCreateTime(new Date());
        sysDialConfig.setUpdateTs(new Date());

        if (null != sysDialConfig.getDestType()) {
            if (StringUtils.isNotBlank(interruptDeviceType)) {
                List<String> types = ListUtils.StringToListStr(interruptDeviceType);
                if (types.contains(String.valueOf(sysDialConfig.getDestType()))) {
                    sysDialConfig.setInterruptState(0);
                }
            }
        }

        //根据不同拨测类型，判断端口是否设置值
        sysDialConfig = sysDialConfigService.setRandomPort(sysDialConfig);
        //验证任务是否重复
        List<SysDialConfig> sysDialConfigs = sysDialConfigService.validationTaskAdd(sysDialConfig);
        if (sysDialConfigs != null && sysDialConfigs.size() > 0) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.TASK_REPEAT_ERROR.lable());
        }

        boolean packetNumIsAbove = sysDialConfigService.calculateGetherPacketNum(sysDialConfig.getDialInterval(), sysDialConfig.getPacketNum(), sysDialConfig.getGetherCode(), true);
        if (packetNumIsAbove) {
            VSysGetherVo gethers = sysDialConfigService.getGethersByGetherCode(sysDialConfig.getGetherCode());
            if (null != gethers) {
                return new Result<>(MessageEnum.FAIL, gethers.getName() + localeMessage.getMessage("probeTask.TTPDSBATOTPINATE3PM"));
            }
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.CollectorNumber") + sysDialConfig.getGetherCode() + localeMessage.getMessage("probeTask.TTPDSBATOTPINATE3PM"));
        }
        sysDialConfig = sysDialConfigService.save(sysDialConfig);
        logger.error("新建拨测任务成功，入库数据为：{}", JsonUtils.obj2json(sysDialConfig));
        return new Result<>(MessageEnum.SUCCESS_ADD, sysDialConfig);
    }


    /**
     * 查询任务链路信息
     *
     * @return
     */
    @GetMapping("/queryTaskActiveLink")

    public Result<?> queryTaskActiveLink(HttpServletRequest request, Integer taskId) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        EngineRoute engineActiveRoute = sysDialConfigService.getEngineActiveRoute(taskId);
        if (Objects.nonNull(engineActiveRoute)) {
            return new Result<>(MessageEnum.SUCCESS, engineActiveRoute);
        }
        return new Result<>(MessageEnum.NO_TASK_ERROR, "正在建立任务并分析数据");
    }

    /**
     * 查询任务链路信息
     *
     * @return
     */
    @PostMapping("/queryTaskActiveLink")

    public Result<?> queryTaskActiveLink(HttpServletRequest request, SysDialConfigLinkQuery sysDialConfigQuery) throws ServiceException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        sysDialConfigQuery.verifyParam();
        SysDialConfig configQuery = new SysDialConfig();
        configQuery.setSourceIp(sysDialConfigQuery.getSourceIp());
        configQuery.setDestIp(sysDialConfigQuery.getDestIp());
        Integer configType = sysDialConfigQuery.getConfigType();
        if (Objects.isNull(configType)) {
            configType = ConfigTypeEnum.ICMP_TRACE.code();
        }
        configQuery.setConfigType(configType);

        SysDialConfig config = sysDialConfigService.getDialConfigBySelective(configQuery);
        if (Objects.isNull(config)) {
            return new Result<>(MessageEnum.IS_NOT_EXIST, "没有拨测任务");
        }
        EngineRoute engineActiveRoute = sysDialConfigService.getEngineActiveRoute(config.getId());
        if (Objects.nonNull(engineActiveRoute)) {
            return new Result<>(MessageEnum.SUCCESS, engineActiveRoute);
        }
        return new Result<>(MessageEnum.NO_TASK_ERROR, "正在建立任务并分析数据");
    }

    /**
     * 验证参数
     *
     * @param sysDialConfig
     * @return
     */
    private String checkParams(SysDialConfigParamApiVO sysDialConfig) {

        String error = CheckParamsUtils.nullFilter(sysDialConfig.getSourceIp(), localeMessage.getMessage("probeTask.ProbeIp"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        error = CheckParamsUtils.sqlOrHtmlFilter(sysDialConfig.getSourceIp(), localeMessage.getMessage("probeTask.ProbeIp"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        if (StringUtils.isBlank(sysDialConfig.getSourceIp()) || !IPPoolUtil.isIp(sysDialConfig.getSourceIp())) {
            return localeMessage.getMessage("probeTask.PETCPI");
        }

        if (StringUtils.isBlank(sysDialConfig.getDestIp()) || !IPPoolUtil.isIp(sysDialConfig.getDestIp())) {
            return localeMessage.getMessage("probeTask.PETCTI");
        }

        if (StringUtils.isNotBlank(sysDialConfig.getDestIpName())) {
            if (sysDialConfig.getDestIpName().length() > FIGURE_50) {
                return localeMessage.getMessage("probeTask.O5CAAFTTN");
            }
        }


        if (Objects.nonNull(sysDialConfig.getConfigType())) {
            Integer configType = sysDialConfig.getConfigType();
            if (configType == FIGURE_4 || configType == FIGURE_7) {
                Integer destPort = sysDialConfig.getDestPort();
                Integer sourcePort = sysDialConfig.getSourcePort();

                if (Objects.isNull(sourcePort)) {
                    return localeMessage.getMessage("reachability.PETPP");
                } else {
                    if (sourcePort > FIGURE_60000 || sourcePort < FIGURE_20) {
                        return ValidMessageEnum.outRange(localeMessage.getMessage("probeTask.probePort"), "20", "60000");
                    }
                }

                if (Objects.isNull(destPort) || destPort < FIGURE_20 || destPort > FIGURE_60000) {
                    return ValidMessageEnum.outRange(localeMessage.getMessage("probeTask.targetPort"), "20", "60000");
                }
            }
        }
        return "";
    }


}
