package com.wdkj.plugs.home.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.home.service.IHomeService;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.bo.HomeQuery;
import com.wdkj.plugs.model.bo.TaskFaultIndicatorsQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.model.po.DashboardFrameComponent;
import com.wdkj.plugs.model.po.PathTopoData;
import com.wdkj.plugs.model.po.sflow.ApplicationMapping;
import com.wdkj.plugs.model.vo.ComponentTaskGroupEnsureData;
import com.wdkj.plugs.model.vo.DashboardFrameComponentDetail;
import com.wdkj.plugs.model.vo.VNodeDegraInfo;
import com.wdkj.plugs.model.vo.VTaskEventInfo;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.utils.cache.CacheUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;


import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.client.RestTemplate;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.text.SimpleDateFormat;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.*;

/**
 * Description: 趋势图 Created by zoujian ON 2020/9/8.
 */
@RestController
@RequestMapping("/home")

public class HomeController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger log = LoggerFactory.getLogger(HomeController.class);

    @Value("${anpm.service.address}")
    private String serverAddress;

    @Autowired
    private RestTemplate restTemplate;
    @Resource
    private IHomeService homeService;


    @Resource
    private IUserQueryService userQueryService;

    @Value("${cacheExpirationTime:300000}")
    private Integer cacheExpirationTime;

    //数据缓存过期时间过期时间 半个小时=60000*30
    @Value("${dataCacheRefreshExpirationTime: 1800000}")
    private Integer dataCacheRefreshExpirationTime;
    @Autowired
    private RedisUtil redisUtil;
    /**
     * 获取大屏服务器时间
     */
    @GetMapping("/getCurrentTime")
    public Result<?> getCurrentDateTime() {
        Date date = new Date();
        String dateStr = DateUtil.formatTime(date, DateUtil.YYYYMMDDHHMMSS);
        long timeSecond = date.getTime() / 1000;
        Map<String, Object> dataMap = new HashMap<>(2);
        dataMap.put("dateTime", dateStr);
        dataMap.put("timestamp", timeSecond);
        return new Result<>(MessageEnum.SUCCESS, dataMap);
    }

    /**
     * 查询链路的故障占比
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getLinkPercent")
    
    public Result<?> getLinkPercent(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            String date = getCurrentTime();
            homeQuery.setStartTime(date + " 00:00:00");
            homeQuery.setEndTime(date + " 23:59:59");
            Map<String, Map<String, Long>> dataMap = homeService.getLinkPercent(homeQuery);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQLFR") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    private String getCurrentTime() {
        LocalDate now = LocalDate.now();
        DateTimeFormatter df = DateTimeFormatter.ofPattern(DateUtil.DAY_FORMAT_STR);
        return df.format(now);
    }

    /**
     * 查询专线的故障占比
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getSpecialPercent")
    
    public Result<?> getSpecialPercent(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            String date = getCurrentTime();
            homeQuery.setStartTime(date + " 00:00:00");
            homeQuery.setEndTime(date + " 23:59:59");
            Map<String, Map<String, Long>> dataMap = homeService.getSpecialPercent(homeQuery);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTFROTDL") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查询中继的故障占比
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getRelayPercent")
    
    public Result<?> getRelayPercent(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            String date = getCurrentTime();
            homeQuery.setStartTime(date + " 00:00:00");
            homeQuery.setEndTime(date + " 23:59:59");
            Map<String, Map<String, Long>> dataMap = homeService.getRelayPercent(homeQuery);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTFP") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 查询链路警告次数趋势
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getLinkFaultTrend")
    
    public Result<?> getLinkFaultTrend(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);

            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            List<Integer> sources = new LinkedList<>();
            sources.add(0);
            sources.add(4);
            homeQuery.setDataSources(sources);
            List<Map<String, Object>> dataMap = homeService.getLinkFaultTrend(homeQuery,false);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTOLWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查询专线警告次数趋势
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getSpecialFaultTrend")
    
    public Result<?> getSpecialFaultTrend(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            List<Integer> sources = new LinkedList<>();
            sources.add(5);
            homeQuery.setDataSources(sources);
            List<Map<String, Object>> dataMap = homeService.getSpecialFaultTrend(homeQuery,false);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTODLWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查询中继警告次数趋势
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getRelayFaultTrend")
    
    public Result<?> getRelayFaultTrend(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            List<Integer> sources = new LinkedList<>();
            sources.add(1);
            homeQuery.setDataSources(sources);
            List<Map<String, Object>> dataMap = homeService.getRelayFaultTrend(homeQuery,false);
            return new Result<>(MessageEnum.SUCCESS, dataMap);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTORWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * @description: 获取节点质差信息 @param @return @author zoujian @date 2020/8/26 19:10
     */
    @PostMapping("/getNodeDegradationInfo")
    
    public Result<List<VNodeDegraInfo>> getNodeDegradationInfo(HttpServletRequest request, HomeQuery homeQuery) {
        try {
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            Calendar nowCalendar = Calendar.getInstance();
            homeQuery.setEndTime(sdf.format(nowCalendar.getTime()));
            // 30 days ago
            nowCalendar.add(Calendar.DAY_OF_MONTH, -7);
            nowCalendar.set(Calendar.HOUR_OF_DAY, 0);
            nowCalendar.set(Calendar.MINUTE, 0);
            nowCalendar.set(Calendar.SECOND, 0);
            homeQuery.setStartTime(sdf.format(nowCalendar.getTime()));
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            List<VNodeDegraInfo> dataList = homeService.getNodeDegradationInfo(homeQuery);
            setSnmpInfo(request, dataList);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTFROALODL") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    //设置节点名称端口信息
    private void setSnmpInfo(HttpServletRequest request, List<VNodeDegraInfo> dataList) {
        String functionName = "/bizIpRPort/query";
        BizIPRPortQuery query = new BizIPRPortQuery();
        List<String> ipList = new ArrayList<String>();
        dataList.forEach(node -> {
            if (node.getNodeIp() != null) {
                ipList.add(node.getNodeIp());
            }
        });
        query.setIpList(ipList);
        Result<?> result = restTemplate.postForObject(serverAddress + functionName, query, Result.class);
        if (result == null || (result.getCode() != MessageEnum.SUCCESS.code())) {
            log.warn(localeMessage.getMessage("home.RTOINF"), request);
            return;
        }
        Object dataObj = result.getData();
        if (dataObj == null) {
            log.warn(localeMessage.getMessage("home.RTOINF"), dataObj);
            return;
        }
        List<BizIpRPort> bizIpRPorts = JsonUtils.jsonToList(JsonUtils.obj2json(dataObj), BizIpRPort.class);
        Map<String, BizIpRPort> ipNameMap = new HashMap<>(12);//ip别名信息
        if (bizIpRPorts != null && !bizIpRPorts.isEmpty()) {
            bizIpRPorts.forEach(bizIpRPort -> {
                ipNameMap.put(bizIpRPort.getIp() + "_" + bizIpRPort.getOrgId(), bizIpRPort);
            });
        }
        for (VNodeDegraInfo vNodeDegraInfo : dataList) {
            BizIpRPort bizIpRPort = ipNameMap.get(vNodeDegraInfo.getNodeIp() + "_" + vNodeDegraInfo.getClientId());
            if (bizIpRPort != null) {
                String name = bizIpRPort.getName();
                if (StringUtils.isNotBlank(name)) {
                    vNodeDegraInfo.setNodeName(name);
                } else {
                    vNodeDegraInfo.setNodeName(bizIpRPort.getAlias());
                }
            }
        }
    }

    /**
     * 拨测任务实时统计分析图
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getProbeTaskPercent")
    
    public Result<?> getProbeTaskPercent(@RequestBody HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            List<ComponentTaskGroupEnsureData> ensureDataReal = homeService.getProbeTaskPercent(homeQuery,false);
            /*List<ComponentTaskGroupEnsureData> ensureData = homeService.getProbeTaskPercent(homeQuery);
            return new Result<>(MessageEnum.SUCCESS, ensureData);*/
            return new Result<>(MessageEnum.SUCCESS, ensureDataReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.DTTSAC") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 中继统计分析图
     */
    @PostMapping("/getSnmpPercent")
    
    public Result<?> getSnmpPercent(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            Map<String, Object> ensureData = homeService.getSnmpPercent(homeQuery,false);
            return new Result<>(MessageEnum.SUCCESS, ensureData);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.RRSAC") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 专线统计分析图
     */
    @PostMapping("/getSPecialRealTimePercent")
    
    public Result<?> getSPecialPercent(HomeQuery homeQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            homeQuery.setOrgIds(orgIds);
            homeQuery.setCreatorId(creatorId);
            Map<String, Object> ensureData = homeService.getSpecialRealTimePercent(homeQuery,false);
            return new Result<>(MessageEnum.SUCCESS, ensureData);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.RSACODL") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 大屏拨测任务实时统计分析图
     *
     * @param homeQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/2/8
     */
    @PostMapping("/getProbeTaskLargeScreenPercent")
    public Result<?> getProbeTaskLargeScreenPercent(@RequestBody HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            String time = DateUtil.formatTime(new Date(), DateUtil.DAY_FORMAT_STR);
            homeQuery.setStartTime(time);
            homeQuery.setEndTime(time);
            //获得组织id集合
            serOrgIds(homeQuery, user);
//            Map<String, Object> dataMap = homeService.getProbeTaskPercent(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getProbeTaskLargeScreenPercent";
            List<ComponentTaskGroupEnsureData> dataMapReal = (List<ComponentTaskGroupEnsureData>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                List<ComponentTaskGroupEnsureData> dataMap = homeService.getProbeTaskPercent(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);

        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.DTTSAC") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 大屏中继统计分析图
     */
    @PostMapping("/getSnmpLargeScreenPercent")
    public Result<?> getSnmpLargeScreenPercent(HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            String time = DateUtil.formatTime(new Date(), DateUtil.DAY_FORMAT_STR);
            homeQuery.setStartTime(time);
            homeQuery.setEndTime(time);
            //获得组织id集合
            serOrgIds(homeQuery, user);
//            Map<String, Object> dataMap = homeService.getSnmpPercent(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getSnmpLargeScreenPercent";
            Map<String, Object> dataMapReal = (Map<String, Object>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                Map<String, Object> dataMap = homeService.getSnmpPercent(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.RRSAC") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 大屏专线统计分析图
     */
    @PostMapping("/getSPecialRealTimeLargeScreenPercent")
    public Result<?> getSPecialLargeScreenPercent(HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            String time = DateUtil.formatTime(new Date(), DateUtil.DAY_FORMAT_STR);
            homeQuery.setStartTime(time);
            homeQuery.setEndTime(time);
            //获得组织id集合
            serOrgIds(homeQuery, user);
//            Map<String, Object> dataMap = homeService.getSpecialRealTimePercent(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getSPecialRealTimeLargeScreenPercent";
            Map<String, Object> dataMapReal = (Map<String, Object>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                Map<String, Object> dataMap = homeService.getSpecialRealTimePercent(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.RSACODL") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 大屏查询链路警告次数趋势
     *
     * @param homeQuery
     */
    @PostMapping("/getLinkFaultLargeScreenTrend")
    public Result<?> getLinkFaultLargeScreenTrend(HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            serOrgIds(homeQuery, user);
            List<Integer> sources = new LinkedList<>();
            sources.add(0);
            sources.add(4);
            homeQuery.setDataSources(sources);
//            List<Map<String, Object>> dataMap = homeService.getLinkFaultTrend(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getLinkFaultLargeScreenTrend";
            List<Map<String, Object>> dataMapReal = (List<Map<String, Object>>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                List<Map<String, Object>> dataMap = homeService.getLinkFaultTrend(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTOLWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 大屏查询专线警告次数趋势
     *
     * @param homeQuery
     */
    @PostMapping("/getSpecialFaultLargeScreenTrend")
    public Result<?> getSpecialFaultLargeScreenTrend(HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            serOrgIds(homeQuery, user);
            List<Integer> sources = new LinkedList<>();
            sources.add(5);
            homeQuery.setDataSources(sources);
//            List<Map<String, Object>> dataMap = homeService.getSpecialFaultTrend(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getSpecialFaultLargeScreenTrend";
            List<Map<String, Object>> dataMapReal = (List<Map<String, Object>>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                List<Map<String, Object>> dataMap = homeService.getSpecialFaultTrend(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTODLWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 大屏查询中继警告次数趋势
     *
     * @param homeQuery
     */
    @PostMapping("/getRelayFaultLargeScreenTrend")
    public Result<?> getRelayFaultLargeScreenTrend(HomeQuery homeQuery) {
        try {
            User user = userQueryService.findByUserId(BaseConstant.FIGURE_1);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            serOrgIds(homeQuery, user);
            List<Integer> sources = new LinkedList<>();
            sources.add(1);
            homeQuery.setDataSources(sources);
//            List<Map<String, Object>> dataMap = homeService.getRelayFaultTrend(homeQuery);
//            return new Result<>(MessageEnum.SUCCESS, dataMap);
            String cacheKey = "getRelayFaultLargeScreenTrend";
            List<Map<String, Object>> dataMapReal = (List<Map<String, Object>>) CacheUtil.get(cacheKey);
            if(null == dataMapReal){
                List<Map<String, Object>> dataMap = homeService.getRelayFaultTrend(homeQuery,false);
                CacheUtil.put(cacheKey,dataMap,cacheExpirationTime);
                dataMapReal = dataMap;
            }
            return new Result<>(MessageEnum.SUCCESS, dataMapReal);
        } catch (Exception e) {
            log.error(localeMessage.getMessage("home.FTQTTORWT") + e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    private void serOrgIds(HomeQuery homeQuery, User user) {
        //获得组织id集合
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                creatorId = user.getId();
            }
        }
        homeQuery.setOrgIds(orgIds);
        homeQuery.setCreatorId(creatorId);
    }

    @PostMapping("/addDashboardFrameComponent")
//    api.addDashboardFrameComponent
    
    public Result<?> addDashboardFrameComponent(@Validated({ValidationOrder.class}) @RequestBody DashboardFrameComponent dashboardFrameComponent, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            //数据有效性校验
            Result<?> result = homeService.checkaFrameComponentParam(dashboardFrameComponent);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            homeService.addDashboardFrameComponent(dashboardFrameComponent);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    @PostMapping("/updateDashboardFrameComponent")
    
    public Result<?> updateDashboardFrameComponent(@Validated({ValidationOrder.class}) @RequestBody DashboardFrameComponent dashboardFrameComponent, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            if(null == dashboardFrameComponent.getId()){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            //数据有效性校验
            Result<?> result = homeService.checkaFrameComponentParam(dashboardFrameComponent);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            homeService.updateDashboardFrameComponent(dashboardFrameComponent);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    @PostMapping("/getDashboardFrameComponent")
    public Result<?> getDashboardFrameComponent(Integer type, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (type == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
        }
        DashboardFrameComponent data = homeService.getDashboardFrameComponent(type);
        return new Result<>(MessageEnum.SUCCESS, data);
    }

    /**
     * 告警列表
     */
    @PostMapping("/getDashboardFrameComponentDetails")
    public Result<?> getDashboardFrameComponentDetails(Integer cachedMaxAlarmId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds = Lists.newArrayList(user.getOrgId());
                }
            }
            if(null == cachedMaxAlarmId){
                cachedMaxAlarmId = 0;
            }
            List<DashboardFrameComponentDetail> dashboardFrameComponentDetails = homeService.getDashboardFrameComponentDetails(orgIds,cachedMaxAlarmId);
            return new Result<>(MessageEnum.SUCCESS, dashboardFrameComponentDetails);
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/findTaskFaultIndicators")
    public Result<?> findTaskFaultIndicators(@RequestBody TaskFaultIndicatorsQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            query.setOrgIds(orgIds);
            query.setCreatorId(creatorId);
            Map<String, Object> pageList = new HashMap<>(12);
            pageList = homeService.findTaskFaultIndicatorsPage(query);
            return new Result<>(MessageEnum.SUCCESS, pageList);
        } catch (Exception e) {
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
