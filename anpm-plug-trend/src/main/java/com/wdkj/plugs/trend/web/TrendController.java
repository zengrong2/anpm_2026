package com.wdkj.plugs.trend.web;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.bo.TrendQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.VSysDialConfigVo;
import com.wdkj.plugs.model.vo.VTrendEntity;
import com.wdkj.plugs.model.vo.VTrendPointInfo;
import com.wdkj.plugs.trend.service.ITrendService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;


import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestTemplate;

import jakarta.servlet.http.HttpServletRequest;
import java.io.UnsupportedEncodingException;
import java.net.URLDecoder;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * Description: 趋势图
 * Created by zoujian ON 2020/9/8.
 */
@RestController
@RequestMapping("/trend")
public class TrendController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(TrendController.class);

    private Map<String, BizIpRPort> ipNameMap = new HashMap<>(12);//ip别名信息
    //是否是科来接口
    @Value("${kelai.enable:false}")
    boolean isKelai;
    @Autowired
    private ITrendService trendService;

    @Autowired
    private RestTemplate restTemplate;

    @Value("${anpm.service.address}")
    private String serverAddress;

    private DateTimeFormatter pattern = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
    private DateTimeFormatter dfHour = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDD000000);


    @PostMapping("/getDelayAndLostTrendNoLogin")
    
    public Result<VTrendEntity<VTrendPointInfo>> getDelayAndLostTrendNoLogin(HttpServletRequest request, @RequestBody TrendQuery trendQuery) {
        Result result = new Result();
        try {
            //validate common parameters
            validateCommonParams(trendQuery, result);
            // 默认为1
            if (Objects.isNull(trendQuery.getQueryType())) {
                trendQuery.setQueryType(1);
            }
            if (StringUtils.isEmpty(trendQuery.getLinkId())) {
                // 通过   sourceIp、 destIp 查询拨测任务数据
                // 为了兼容 API 接口的调用
                if (StringUtils.isBlank(trendQuery.getNodeIp()) && StringUtils.isBlank(trendQuery.getPreNodeIp())) {
                    result.setData(null);
                    result.setMsg("nodeIP 和 preNodeIp 参数不能为空");
                    result.setCode(MessageEnum.FAIL.code());
                    return result;
                }
                trendQuery.setSourceIp(trendQuery.getPreNodeIp());
                trendQuery.setDestIp(trendQuery.getNodeIp());
                // 查询任务当前的活跃路径信息
                SysDialConfig configQuery = new SysDialConfig();
                configQuery.setSourceIp(IpVerify.getShortIPv6(trendQuery.getSourceIp()));
                configQuery.setDestIp(IpVerify.getShortIPv6(trendQuery.getDestIp()));
                // 处理 configType
                Integer configType = trendQuery.getConfigType();
                if (Objects.isNull(configType)) {
                    configType = ConfigTypeEnum.ICMP_TRACE.code();
                }
                configQuery.setConfigType(configType);

                EngineRoute engineRoute = trendService.getEngineActiveRouteBySelective(configQuery);
                if (engineRoute == null) {
                    result.setData(null);
                    SysGether gether = trendService.getGetherBySourceIp(configQuery.getSourceIp());
                    if (gether == null) {
                        result.setMsg("采集器不存在");
                        result.setCode(MessageEnum.GATHER_IS_NULL.code());
                    } else {
                        SysDialConfig config = trendService.getTaskByDestIp(configQuery.getSourceIp(), configQuery.getDestIp(), configType);
                        if (Objects.isNull(config)) {
                            result.setMsg("拨测任务不存在");
                            result.setCode(MessageEnum.IS_NOT_EXIST.code());
                        } else {
                            result.setMsg("正在建立任务并分析数据");
                            result.setCode(MessageEnum.NO_TASK_ERROR.code());
                        }
                    }
                    return result;
                }

                trendQuery.setLinkId(engineRoute.getId() + "");
                trendQuery.setPreNodeIp(engineRoute.getSourceIp());
                trendQuery.setNodeIp(engineRoute.getDestIp());
            }
            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }
            if (trendQuery.getQueryType() != TrendQuery.QUERY_LINK && trendQuery.getQueryType() != TrendQuery.QUERY_NODES) {
                result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
                result.setCode(MessageEnum.FAIL.code());
                return result;
            }
            int queryLevel = -1;
            //level： 4秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendQuery.getStartTime(), trendQuery.getEndTime(), TrendUtils.DELAYLOSE_TREND_TYPE, trendQuery.isHigh());
            trendQuery.setLevel(level.ordinal());
            queryLevel = level.ordinal();
            String endTime = trendQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            if (localDateTime.format(dfHour).equals(endTime)) {
                LocalDateTime ld = localDateTime.plusSeconds(1);
                trendQuery.setEndTime(ld.format(pattern));
            }
            VTrendEntity trendEntity = trendService.getDelayAndLostTrend(trendQuery);
            if (trendEntity != null) {
                LinkInfo linkInfo = trendService.getLinkInfoByIp(trendQuery.getLinkId(), trendQuery.getNodeIp(), trendQuery.getPreNodeIp());
                trendEntity.setLevel(queryLevel == -1 ? trendQuery.getLevel() : queryLevel);
                //设置节点名称、端口
                setSnmpInfo(request, trendEntity, trendQuery.getPreNodeIp(), trendQuery.getNodeIp(), trendQuery.getDevIp(), linkInfo, trendQuery.getTaskFlag());
                setNamePort(trendEntity, trendQuery.getLinkIds());
            }

            result.setData(trendEntity);
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setCode(MessageEnum.SUCCESS.code());
            return result;
        } catch (Exception e) {
            log.error(localeMessage.getMessage("trend.FTODPLTG"), e.getMessage());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }

    @PostMapping("/getDelayAndLostTrend")
    
    public Result<VTrendEntity<VTrendPointInfo>> getDelayAndLostTrend(HttpServletRequest request, @RequestBody TrendQuery trendQuery) {
        Result result = new Result();
        try {
            //validate common parameters
            validateCommonParams(trendQuery, result);
            if (trendQuery.getQueryType() != TrendQuery.QUERY_LINK && trendQuery.getQueryType() != TrendQuery.QUERY_NODES) {
                result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
                result.setCode(MessageEnum.FAIL.code());
                return result;
            }
            int queryLevel = -1;
            //level： 4秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendQuery.getStartTime(), trendQuery.getEndTime(), TrendUtils.DELAYLOSE_TREND_TYPE, trendQuery.isHigh());
            trendQuery.setLevel(level.ordinal());
            queryLevel = level.ordinal();
            String endTime = trendQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            if (localDateTime.format(dfHour).equals(endTime)) {
                LocalDateTime ld = localDateTime.plusSeconds(1);
                trendQuery.setEndTime(ld.format(pattern));
            }
            VTrendEntity trendEntity = trendService.getDelayAndLostTrend(trendQuery);
            if (trendEntity != null && StringUtils.isNotBlank(trendQuery.getLinkId())) {
                LinkInfo linkInfo = trendService.getLinkInfoByIp(trendQuery.getLinkId(), trendQuery.getNodeIp(), trendQuery.getPreNodeIp());
                trendEntity.setLevel(queryLevel == -1 ? trendQuery.getLevel() : queryLevel);
                //设置节点名称、端口
                setSnmpInfo(request, trendEntity, trendQuery.getPreNodeIp(), trendQuery.getNodeIp(), trendQuery.getDevIp(), linkInfo, trendQuery.getTaskFlag());
                setNamePort(trendEntity, trendQuery.getLinkIds());
            }

            result.setData(trendEntity);
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setCode(MessageEnum.SUCCESS.code());
            return result;
        } catch (Exception e) {
            log.error(localeMessage.getMessage("trend.FTODPLTG"), e.getMessage());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }

    private void setNamePort(VTrendEntity trendEntity, List<Integer> linkIds) {
        //类型为 ICMP 则不显示端口
        VSysDialConfigVo dialconfig = trendService.getPathType(linkIds);
        if (dialconfig != null && (dialconfig.getConfigType() == ConfigTypeEnum.ICMP_PING.code()
                || dialconfig.getConfigType() == ConfigTypeEnum.ICMP_TRACE.code())) {
            trendEntity.setPort(null);
        }
        if (dialconfig != null && dialconfig.getConfigType() == ConfigTypeEnum.PING.code()
                && dialconfig.getRoutePath().indexOf(BaseConstant.COLON_SEPARATOR_2) != -1
                && String.valueOf(ConfigTypeEnum.ICMP_PING.code()).equals(dialconfig.getRoutePath().split(BaseConstant.COLON_SEPARATOR_2)[1])) {
            trendEntity.setPort(null);
        }
    }


    @PostMapping("/getLinkTrend")
    
    public Result<VTrendEntity<VTrendPointInfo>> getLinkTrend(HttpServletRequest request, TrendQuery trendQuery) {
        Result result = new Result();
        if (isKelai) {
            String method = request.getMethod();
            log.info(localeMessage.getMessage("trend.TIRPAMI"), trendQuery.toString(), request.getQueryString().toString(), request.getRequestURI(), method);
            log.info(localeMessage.getMessage("trend.TrendTypeIs"), request.getParameter("trendType"));
            log.info(localeMessage.getMessage("trend.TheRequestMethod"), method);
            Enumeration<String> enumeration = request.getHeaderNames();
            while (enumeration.hasMoreElements()) {
                String name = (String) enumeration.nextElement();
                String values = request.getHeader(name);
                log.info(localeMessage.getMessage("trend.TRH"), values);
            }
        }
        if (org.apache.commons.lang3.StringUtils.isBlank(trendQuery.getTrendType())) {
            if (isKelai) {
                log.info("trendQuery.TrendType: {}", trendQuery.getTrendType());
            }
            String queryString = null;
            try {
                queryString = URLDecoder.decode(request.getQueryString(), "UTF-8");
            } catch (UnsupportedEncodingException e) {
                e.printStackTrace();
            }
            String[] array = org.apache.commons.lang3.StringUtils.split(queryString, BaseConstant.COLON_SEPARATOR_3);
            trendQuery = new TrendQuery();
            if (array.length > 0) {
                for (String s : array) {
                    String[] kAndv = s.split(BaseConstant.COLON_SEPARATOR_4);
                    if (kAndv.length > 1) {
                        if ("trendType".equals(kAndv[0])) {
                            trendQuery.setTrendType(kAndv[1]);
                        }
                        if ("preNodeIp".equals(kAndv[0])) {
                            trendQuery.setPreNodeIp(kAndv[1]);
                        }
                        if ("nodeIp".equals(kAndv[0])) {
                            trendQuery.setNodeIp(kAndv[1]);
                        }
                        if ("linkId".equals(kAndv[0])) {
                            trendQuery.setLinkId(kAndv[1]);
                        }
                        if ("level".equals(kAndv[0])) {
                            trendQuery.setLevel(Integer.parseInt(kAndv[1]));
                        }
                        if ("startTime".equals(kAndv[0])) {
                            trendQuery.setStartTime(kAndv[1]);
                        }
                        if ("endTime".equals(kAndv[0])) {
                            trendQuery.setEndTime(kAndv[1]);
                        }
                        if ("queryType".equals(kAndv[0])) {
                            trendQuery.setQueryType(Integer.parseInt(kAndv[1]));
                        }
                        if ("pageNo".equals(kAndv[0])) {
                            trendQuery.setPageNo(Integer.parseInt(kAndv[1]));
                        }
                        if ("pageSize".equals(kAndv[0])) {
                            trendQuery.setPageSize(Integer.parseInt(kAndv[1]));
                        }
                    }
                }
            }
            if (org.apache.commons.lang3.StringUtils.isBlank(trendQuery.getTrendType())) {
                return new Result(MessageEnum.FAIL.code(), localeMessage.getMessage("trend.PPTTCT"));
            }
        }
        Integer tt;
        try {
            tt = Integer.parseInt(trendQuery.getTrendType());
        } catch (NumberFormatException e) {
            return new Result(MessageEnum.FAIL.code(), localeMessage.getMessage("trend.TCTINS"));
        }

        if (tt == FIGURE_1) {
            trendQuery.setTaskFlag(0);
            return getDelayAndLostTrend(request, trendQuery);
        } else if (tt == FIGURE_2) {
            return getGoodAndUsableRateTrend(request, trendQuery);
        } else {
            return new Result(MessageEnum.FAIL.code(), localeMessage.getMessage("trend.TCTINS"));
        }
    }


    @PostMapping("/getGoodAndUsableRateTrend")
    
    
    public Result<VTrendEntity<VTrendPointInfo>> getGoodAndUsableRateTrend(HttpServletRequest request,
                                                                           @RequestBody TrendQuery trendQuery) {
        Result result = new Result();
        try {
            //validate common parameters
            if (StringUtils.isEmpty(trendQuery.getLinkId())) {
                result.setData(null);
                result.setMsg(localeMessage.getMessage("trend.NeedToPassLinkId"));
                result.setCode(MessageEnum.SUCCESS.code());
                return result;
            }
            validateCommonParams(trendQuery, result);

            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }

            //get level by duration
            int queryLevel = -1;
            Integer levelParam = trendQuery.getLevel();
            if (levelParam == null) {
                trendQuery.setManualZoom(0);
                //level： 4秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
                TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendQuery.getStartTime(), trendQuery.getEndTime(), TrendUtils.RATE_TREND_TYPE, trendQuery.isHigh());
                trendQuery.setLevel(level.ordinal());
                queryLevel = level.ordinal();
            } else {
                trendQuery.setManualZoom(1);
            }
            String endTime = trendQuery.getEndTime();
            LocalDateTime localDateTime = LocalDateTime.parse(endTime, pattern);
            if (localDateTime.format(dfHour).equals(endTime)) {
                LocalDateTime ld = localDateTime.plusSeconds(1);
                trendQuery.setEndTime(ld.format(pattern));
            }
            VTrendEntity trendEntity = trendService.getGoodAndUsableRateTrend(trendQuery);
            if (trendEntity != null) {
                LinkInfo linkInfo = trendService.getLinkInfoByIds(trendQuery.getLinkIds());
                trendEntity.setLevel(queryLevel == -1 ? trendQuery.getLevel() : queryLevel);
                //设置节点名称、端口
                setSnmpInfo(request, trendEntity, trendQuery.getPreNodeIp(), trendQuery.getNodeIp(), trendQuery.getDevIp(), linkInfo, null);
                setNamePort(trendEntity, trendQuery.getLinkIds());
            }

            result.setData(trendEntity);
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setCode(MessageEnum.SUCCESS.code());
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            log.error(localeMessage.getMessage("trend.FTOARGAGRTC"), e.getMessage());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }


    @PostMapping("/getDataTrend")
//    
    
    
    public Result<VTrendEntity<VTrendPointInfo>> getDataTrend(HttpServletRequest request,
                                                              @RequestBody TrendQuery trendQuery) {
        Result result = new Result();
        try {
            // validate common parameters
            validateCommonParams(trendQuery, result);
            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }
            if (trendQuery.getSnmp() == null) {
                result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
                result.setCode(MessageEnum.FAIL.code());
                return result;
            }

            User user = Context.getCurrentUser(request);
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                trendQuery.setCreatorId(user.getId());
            }
            getDataTrendData(request, trendQuery, result);

            return result;
        } catch (Exception e) {
            log.error("获取流量趋势图失败 error = > ", e);
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }

    private void getDataTrendData(HttpServletRequest request, @RequestBody TrendQuery trendQuery, Result result) {
        //get level by duration
        int queryLevel = -1;
        Integer levelParam = trendQuery.getLevel();
        if (levelParam == null) {
            //level： 4秒，3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(trendQuery.getStartTime(), trendQuery.getEndTime(), TrendUtils.DELAYLOSE_TREND_TYPE, trendQuery.isHigh());
            queryLevel = level.ordinal();
            trendQuery.setLevel(level.ordinal());
        }

        VTrendEntity trendEntity = null;
        // 是否查询专线的流量数据
        Integer flowSpeciaId = trendQuery.getFlowSpeciaId();
        if (Objects.nonNull(flowSpeciaId)) {
            // 判断专线是否匹配的端口， 如果不存在，就回去 端口 ，存在就取专线
            SpecialMatchFlow specialMatchFlow = trendService.querySpecialMatchFlow(flowSpeciaId);
            if (Objects.isNull(specialMatchFlow)) {
                trendEntity = trendService.getDataTrend(trendQuery);
            } else {
                trendEntity = trendService.getSpecialDataTrend(trendQuery);
            }
        } else {
            trendEntity = trendService.getDataTrend(trendQuery);
        }
        if (trendEntity != null) {
            trendEntity.setLevel(queryLevel == -1 ? trendQuery.getLevel() : queryLevel);
            //设置节点名称、端口
            LinkInfo linkInfo = trendService.getLinkInfoByIds(trendQuery.getLinkIds());
            setSnmpInfo(request, trendEntity, trendQuery.getPreNodeIp(), trendQuery.getNodeIp(), trendQuery.getDevIp(), linkInfo, trendQuery.getTaskFlag());
        }

        result.setData(trendEntity);
        result.setMsg(MessageEnum.SUCCESS.lable());
        result.setCode(MessageEnum.SUCCESS.code());
        result.setInfo(trendQuery.getInfo());
    }

    @PostMapping("/getDataTrendNoLogin")
//    
    
    
    public Result<VTrendEntity<VTrendPointInfo>> getDataTrendNoLogin(HttpServletRequest request,
                                                                     @RequestBody TrendQuery trendQuery) {
        Result result = new Result();
        try {
            // validate common parameters
            validateCommonParams(trendQuery, result);
            if (result.getCode() == MessageEnum.FAIL.code()) {
                return result;
            }
            if (trendQuery.getSnmp() == null) {
                result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
                result.setCode(MessageEnum.FAIL.code());
                return result;
            }
            //get level by duration
            getDataTrendData(request, trendQuery, result);
            return result;
        } catch (Exception e) {
            log.error("获取流量趋势图失败 error = > ", e);
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }


    public Result validateCommonParams(TrendQuery trendQuery, Result result) {
        if (StringUtils.isEmpty(trendQuery.getNodeIp()) && StringUtils.isBlank(trendQuery.getDestIp())) {
            result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
        if (StringUtils.isEmpty(trendQuery.getPreNodeIp()) && StringUtils.isBlank(trendQuery.getSourceIp())) {
            result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }

        if (StringUtils.isEmpty(trendQuery.getStartTime()) || StringUtils.isEmpty(trendQuery.getEndTime())) {
            result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }

        result.setCode(MessageEnum.SUCCESS.code());
        return result;
    }

    //设置节点名称端口信息
    private void setSnmpInfo(HttpServletRequest request, VTrendEntity trendEntity, String srcIp, String destIp, String devIp, LinkInfo linkInfo, Integer taskFlag) {
        try {
            if (Objects.isNull(trendEntity)) {
                return;
            }
            if(linkInfo == null){
                linkInfo = new LinkInfo();
            }
            // 全部用简写查询
            srcIp = IpVerify.getShortIPv6(srcIp);
            destIp = IpVerify.getShortIPv6(destIp);
            devIp = IpVerify.getShortIPv6(devIp);

            String functionName = "/bizIpRPort/query";
            HttpHeaders headers = new HttpHeaders();
            headers.add("tokenId", request.getHeader("tokenId"));
            BizIPRPortQuery query = new BizIPRPortQuery();
            List<String> ipList = Lists.newLinkedList();
            ipList.add(srcIp);
            ipList.add(destIp);
            query.setIpList(ipList);
            Result result = restTemplate.postForObject(serverAddress + functionName, query, Result.class);
            if (result == null || (result.getCode() != MessageEnum.SUCCESS.code())) {
                return;
            }
            Object dataObj = result.getData();
            if (Objects.isNull(dataObj)) {
                return;
            }
            List<BizIpRPort> bizIpRPorts = JsonUtils.jsonToList(JsonUtils.obj2json(dataObj), BizIpRPort.class);
            if (CollectionUtils.isEmpty(bizIpRPorts)) {
                return;
            }
            //ip别名信息
            Map<String, BizIpRPort> ipNameMap = new HashMap<>(12);
            if (!CollectionUtils.isEmpty(bizIpRPorts)) {
                bizIpRPorts.forEach(bizIpRPort -> {
                    ipNameMap.put(bizIpRPort.getIp() + "_" + bizIpRPort.getOrgId(), bizIpRPort);
                });
            }

            if (null != ipNameMap && ipNameMap.containsKey(srcIp + UNDERLINE + linkInfo.getOrgId())) {
                BizIpRPort ipRPort = ipNameMap.get(srcIp + "_" + linkInfo.getOrgId());
                if (StringUtils.isNotEmpty(ipRPort.getName())) {//设备名称
                    trendEntity.setPreName(ipRPort.getName());
                } else {
                    trendEntity.setPreName(ipRPort.getAlias());
                }
                trendEntity.setPrePort(ipRPort.getPort());
            }

            if (taskFlag != null) {
                // taskFlag为1时，即标识拨测请求，从linkInfo获取本端设备名和端口
                // taskFlag为2时，即标识中继请求，从snmp_repeat获取信息
                if (taskFlag == FIGURE_1) {
                    trendEntity.setName(linkInfo.getDestName());
                    trendEntity.setPort(linkInfo.getDestDevPort());
                } else if (taskFlag == FIGURE_2) {
                    Map<String, String> map = trendService.getDevNameAndPort(srcIp, destIp, devIp);
                    if (map != null && !map.isEmpty()) {
                        trendEntity.setPreName(map.get("devName"));
                        trendEntity.setPrePort(map.get("devPort"));
                        trendEntity.setName(map.get("peerName"));
                        trendEntity.setPort(map.get("peerPort"));
                    }
                }
            } else {
                if (ipNameMap.containsKey(destIp + UNDERLINE + linkInfo.getOrgId())) {
                    BizIpRPort ipRPort = ipNameMap.get(destIp + "_" + linkInfo.getOrgId());
                    if (StringUtils.isNotEmpty(ipRPort.getName())) {//设备名称
                        trendEntity.setName(ipRPort.getName());
                    } else {
                        trendEntity.setName(ipRPort.getAlias());
                    }
                    trendEntity.setPort(ipRPort.getPort());
                }
            }
        } catch (Exception ee) {
            log.error("处理错误 error=>", ee);
        }
    }
}
