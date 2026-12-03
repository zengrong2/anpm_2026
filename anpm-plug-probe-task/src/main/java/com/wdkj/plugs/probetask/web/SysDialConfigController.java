package com.wdkj.plugs.probetask.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IDataTableQueryService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.DashboardTaskQuery;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.DialConfigExportRepeatResult;
import com.wdkj.plugs.model.to.DialConfigImportData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.probetask.service.*;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.enu.sort.ProbeSortFieldEnum;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.sysparam.SystemParam;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.FileNotFoundException;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @作者: liupan
 * @创建时间: 2021/3/22 <br>
 * @备注:
 */
@RestController
@RequestMapping(value = "/probetask")
public class SysDialConfigController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(SysDialConfigController.class);
    @Autowired
    private SysDialConfigService sysDialConfigService;
    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired
    private IUserQueryService userService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Resource
    private IDataTableQueryService dataTableQueryService;
    @Resource
    private ISysDialConfigExportExcelService sysDialConfigExportExcelService;
    @Resource
    private ISysDialConfigImportExcelServiceAdapter sysDialConfigImportExcelServiceAdapter;
    @Resource
    private ISysDialConfigImportDataRecordServer sysDialConfigImportDataRecordServer;

    /**
     * 任务策略列表
     *
     * @return
     */
    @PostMapping("/list")
    public Result<?> selectTaskStrategyList(@RequestBody SysDialConfigQuery sysDialConfigQuery,
                                            HttpServletRequest request) {
        try {
            logger.info("sysDialConfigQuery:{}", sysDialConfigQuery);
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (sysDialConfigQuery.getOrgId() != null) {
                sysDialConfigQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(sysDialConfigQuery.getOrgId(), user));
            }
            if (sysDialConfigQuery.getSource() != null) {
                String[] sourcerr = sysDialConfigQuery.getSource().split("-");
                sysDialConfigQuery.setSource(sourcerr.length > 0 ? sourcerr[0] : null);
            }

            String error = CheckParamsUtils.checkStringSql(sysDialConfigQuery.getSource(), "");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(sysDialConfigQuery.getPageNo(), sysDialConfigQuery.getPageSize(), 0)));
            }
            MyPage<VSysDialConfigVo> myPage = sysDialConfigService.selectTaskStrategyList(sysDialConfigQuery,user);
            return new Result<>(MessageEnum.SUCCESS, myPage);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /*@PostMapping("/list")
    @ApiImplicitParams({@ApiImplicitParam(name = "pageNo", paramType = "query", dataType = "int", required = true, value = "当前页数，以1开始", example = "0"), @ApiImplicitParam(name = "pageSize", paramType = "query", dataType = "int", required = true, value = "每页显示记录数", example = "10")})
    public Result<?> selectTaskStrategyList(@RequestBody SysDialConfigQuery sysDialConfigQuery,
                                            HttpServletRequest request) {
        try {
            logger.info("sysDialConfigQuery:{}", sysDialConfigQuery);
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (sysDialConfigQuery.getOrgId() != null) {
                sysDialConfigQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(sysDialConfigQuery.getOrgId(), user));
            }
            if (sysDialConfigQuery.getSource() != null) {
                String[] sourcerr = sysDialConfigQuery.getSource().split("-");
                sysDialConfigQuery.setSource(sourcerr.length > 0 ? sourcerr[0] : null);
            }

            String error = CheckParamsUtils.checkStringSql(sysDialConfigQuery.getSource(), "");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(sysDialConfigQuery.getPageNo(), sysDialConfigQuery.getPageSize(), 0)));
            }

            String fieldName = "", sort = "";
            Integer pageNo = sysDialConfigQuery.getPageNo();
            Integer pageSize = sysDialConfigQuery.getPageSize();
            //如果不传递排序字段，默认为update_ts
            if (!SortFieldVerifyUtils.contrast(ProbeSortFieldEnum.getList(), sysDialConfigQuery.getFieldName(), sysDialConfigQuery.getOrderBy())) {
                sysDialConfigQuery.setFieldName("update_ts");
                sysDialConfigQuery.setOrderBy("desc");
            } else {
                if (Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), sysDialConfigQuery.getFieldName())) {
                    fieldName = sysDialConfigQuery.getFieldName();
                    sort = sysDialConfigQuery.getOrderBy();
                    // 查询所有的数据出来
                    sysDialConfigQuery.setPageNo(1);
                    sysDialConfigQuery.setPageSize(100000);
                }
            }
            String source = sysDialConfigQuery.getSource();
            if (StringUtils.isNotBlank(source)) {
                sysDialConfigQuery.setSource(null);
                // 查询所有的数据出来
                sysDialConfigQuery.setPageNo(1);
                sysDialConfigQuery.setPageSize(100000);
            }

            // 查询组下面的任务ID
            List<Map<String, Object>> groupMapList = new LinkedList<>();
            if (!CollectionUtils.isEmpty(sysDialConfigQuery.getGroupIds())) {
                groupMapList = sysDialConfigService.findGroupByTaskIds(Lists.newArrayList(sysDialConfigQuery.getGroupIds()));
                if (CollectionUtils.isEmpty(groupMapList)) {
                    // 给一个默认值
                    sysDialConfigQuery.setTaskIds(Lists.newArrayList(-9999));
                } else {
                    sysDialConfigQuery.setTaskIds(
                            groupMapList.stream().filter(map -> null != map.get("taskid")).map(map -> {
                                return Integer.valueOf(map.getOrDefault("taskid", 0).toString());
                            }).collect(Collectors.toList()));
                }
            }
            MyPage<VSysDialConfigVo> myPage = sysDialConfigService.selectList(user, sysDialConfigQuery, sysDialConfigQuery.getPageNo(), sysDialConfigQuery.getPageSize());
            List<VSysDialConfigVo> recordList = (List<VSysDialConfigVo>) myPage.getRecords();

            Map<String, VSysGetherVo> gethersDataMap = new LinkedHashMap<>();
            Map<Integer, Integer> taskNumLink = new LinkedHashMap<>();
            Map<Integer, String> dialTaskTime = new LinkedHashMap<>();
            Map<Integer, EngineRoute> engineRouteNewDataMap = new LinkedHashMap<>();
            List<CodeTable> dialTaskErrorInfo = new LinkedList<>();

            if (!CollectionUtils.isEmpty(recordList)) {

                // 查询目标名称
                Map<Integer, String> destIpNameDataMap = sysDialConfigService.queryDialConfigVoDestIpName(recordList.stream().map(VSysDialConfigVo::getId).collect(Collectors.toList()));
                recordList = recordList.stream().filter(sysDialConfigVo -> {
                    sysDialConfigVo.setDestIpName(destIpNameDataMap.getOrDefault(sysDialConfigVo.getId(), ""));
                    return true;
                }).filter(sysDialConfigVo -> {
                    if (StringUtils.isBlank(source)) {
                        return true;
                    }
                    return com.wdkj.plugs.utils.string.StringUtils.matchKeyWord(source,
                            sysDialConfigVo.getShowSourceIp(), sysDialConfigVo.getShowDestIp(), sysDialConfigVo.getDestMac(),
                            sysDialConfigVo.getTaskNum(), sysDialConfigVo.getDestIpName(), sysDialConfigVo.getRoutePath());
                }).collect(Collectors.toList());


                List<Integer> ids = recordList.stream().map(VSysDialConfigVo::getId).collect(Collectors.toList());

                // 查询路径数
                if (CollectionUtils.isEmpty(taskNumLink)) {
                    List<EngineRouteTaskLinkNumPo> engineRouteCountAll = sysDialConfigService.getEngineRouteCount(ids);
                    if (!CollectionUtils.isEmpty(engineRouteCountAll)) {
                        taskNumLink = engineRouteCountAll.stream().collect(Collectors.toMap(EngineRouteTaskLinkNumPo::getTaskId, EngineRouteTaskLinkNumPo::getNumLink));
                    }
                }

                if (CollectionUtils.isEmpty(dialTaskTime)) {
                    List<DialTaskTimePo> dateTimes = sysDialConfigService.getDateTimes(ids);
                    if (!CollectionUtils.isEmpty(dateTimes)) {
                        dialTaskTime = dateTimes.stream().collect(Collectors.toMap(DialTaskTimePo::getTaskId, DialTaskTimePo::getTime));
                    }
                }

                if (CollectionUtils.isEmpty(gethersDataMap)) {
                    // 获取当前是否有异常信息
                    List<VSysGetherVo> gethers = sysDialConfigService.getGethers(recordList.stream().map(VSysDialConfigVo::getGetherCode).collect(Collectors.toList()));
                    if (!CollectionUtils.isEmpty(gethers)) {
                        gethers.forEach(vSysGetherVo -> {
                            gethersDataMap.put(vSysGetherVo.getCode(), vSysGetherVo);
                        });
                    }
                }

                // 最新活跃时间
                if (CollectionUtils.isEmpty(engineRouteNewDataMap)) {
                    List<EngineRoute> engineRouteAll = sysDialConfigService.getNewestRoute(ids);
                    if (!CollectionUtils.isEmpty(engineRouteAll)) {
                        engineRouteNewDataMap = engineRouteAll.stream().collect(Collectors.toMap(EngineRoute::getBizDataId, t -> t));
                    }
                }


                dialTaskErrorInfo = sysDialConfigService.getCodeTableListByParentType("DIAL_TASK_ERROR_INFO");
                if (CollectionUtils.isEmpty(dialTaskErrorInfo)) {
                    dialTaskErrorInfo = new LinkedList<>();
                }
                // 查询分组
                groupMapList = sysDialConfigService.findGroupInfosByTaskIds(ids);
                sysDialConfigExportExcelService.getGroupMapList(groupMapList);
            } else {
                groupMapList = new LinkedList<>();
            }

            for (VSysDialConfigVo sysDialConfigVo : recordList) {
                // 转换成用户输入的值
                sysDialConfigVo.copyAttribute();
                sysDialConfigVo.setTimeList(dialTaskTime.getOrDefault(sysDialConfigVo.getId(), null));
                //  获取路径数
                Integer numLink = taskNumLink.getOrDefault(sysDialConfigVo.getId(), null);
                if (Objects.nonNull(numLink)) {
                    sysDialConfigVo.setUrlNum(Long.valueOf(numLink));
                }
                String lastUpdateTs = sysDialConfigVo.getUpdateTs();//获取拨测任务更新时间

                EngineRoute engineRoute = engineRouteNewDataMap.getOrDefault(sysDialConfigVo.getId(), null);
                if (engineRoute != null) {
                    // 最新活跃时间
                    sysDialConfigVo.setUpdateTs(engineRoute.getReportTimeFormat());
                    sysDialConfigVo.setLinkSourceIp(engineRoute.getShowSourceIp());
                } else {
                    sysDialConfigVo.setUpdateTs("--");
                }

                List<Map<String, Object>> groupInfosMap = groupMapList.stream().filter(it -> it.get("taskid").equals(sysDialConfigVo.getId())).collect(Collectors.toList());
                if (groupInfosMap.size() > 0) {
                    List<Integer> groupIds = groupInfosMap.stream().filter(group -> null != group.get("groupId")).map(m -> (Integer) m.get("groupId")).collect(Collectors.toList());
                    List<String> groupNameList = groupInfosMap.stream().filter(group -> null != group.get("groupName")).map(m -> m.get("groupName").toString()).collect(Collectors.toList());
                    sysDialConfigVo.setGroupIds(groupIds);
                    sysDialConfigVo.setGroupNames(groupNameList.stream().collect(Collectors.joining(",")));
                } else {
                    sysDialConfigVo.setGroupIds(null);
                    sysDialConfigVo.setGroupNames("--");
                }
                sysDialConfigQuery.setParentId(sysDialConfigVo.getId());
                //赋值运行状态
                if (Objects.isNull(sysDialConfigVo.getRunState())) {
                    if (sysDialConfigVo.getStartState() != 1) {
                        sysDialConfigVo.setRunState(StatusEnum.STATUS4.code());
                    } else {
                        sysDialConfigVo.setRunState(StatusEnum.STATUS1.code());
                    }
                }
//                如果任务是暂停状态，不需要添加异常信息
                if (Objects.nonNull(sysDialConfigVo.getStartState()) && sysDialConfigVo.getStartState() == 0) {
                    //与任务编码为xxx的任务重复！
                    if (StringUtils.isNotBlank(sysDialConfigVo.getSuspendRepeatTaskNum())) {
                        sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.duplicateTaskNumOne") + sysDialConfigVo.getSuspendRepeatTaskNum() + localeMessage.getMessage("probeTask.duplicateTaskNumTwo"));
                    }
                    continue;
                }
                // 获取当前是否有异常信息
                VSysGetherVo gether = gethersDataMap.get(sysDialConfigVo.getGetherCode());
                //  离线
                if (Objects.nonNull(sysDialConfigVo.getDynamicIp()) && sysDialConfigVo.getDynamicIp() == 1 && (StringUtils.isBlank(sysDialConfigVo.getDestMac()) || StringUtils.isBlank(sysDialConfigVo.getDestIp()))) {
//                    CodeTable codeTable = dialTaskErrorInfo.stream().filter(code -> "DYNAMIC_IP_NO_MATCH".equals(code.getKey())).findFirst().orElse(new CodeTable(localeMessage.getMessage("probeTask.TTODINTAMTIAMBSTDT")));
//                    sysDialConfigVo.setErrorInfo(codeTable.getLable());
                    sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.TTODINTAMTIAMBSTDT"));
                } else if (gether != null && gether.getStatus() == 2) {
//                    CodeTable gether_offline = dialTaskErrorInfo.stream().filter(code -> {"GETHER_OFFLINE".equals(code.getKey())).findFirst().orElse(new CodeTable(localeMessage.getMessage("probeTask.TPIOPCTP")));
//                    sysDialConfigVo.setErrorInfo(gether_offline.getLable());
                    sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.TPIOPCTP"));
                } else {
                    //   判断是否超过设定周期上报
                    CodeTable not_reported = dialTaskErrorInfo.stream().filter(code -> "NOT_REPORTED".equals(code.getKey())).findFirst().orElse(new CodeTable(localeMessage.getMessage("probeTask.NDRFMTP"), "3"));
                    String updateTs = sysDialConfigVo.getUpdateTs();
                    Integer cycles = Integer.valueOf(not_reported.getValue());
                    Integer dialInterval = sysDialConfigVo.getDialInterval();
                    int outSecond = dialInterval * cycles;
                    //  最新上报时间
                    LocalDateTime compareTime = null;
                    try {
                        //  最新上报时间  如果没得最新上报时间 就用任务创建时间
                        compareTime = LocalDateTime.parse(updateTs, DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS));
                    } catch (Exception e) {
//                        compareTime = sysDialConfigVo.getCreateTime();
                    }
                    // 允许最晚上报时间
                    LocalDateTime lastTime = LocalDateTime.now().minusSeconds(outSecond);
//                    Long lastUpdateTsStamp = DateUtil.dateToStampTwo(lastUpdateTs);
//                    Long lastActiveTsStamp = DateUtil.dateToStampTwo(updateTs);
                    Long lastUpdateTsStamp = StringUtils.isNotBlank(lastUpdateTs) && !("--").equals(lastUpdateTs) ? DateUtil.dateToStampTwo(lastUpdateTs) : 0L;
                    Long lastActiveTsStamp = StringUtils.isNotBlank(updateTs) && !("--").equals(updateTs) ? DateUtil.dateToStampTwo(updateTs) : 0L;
                    if (compareTime != null && compareTime.isBefore(lastTime) && lastUpdateTsStamp < lastActiveTsStamp) {
                        sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.NDRFMTP").replace("{}", String.valueOf(cycles)));
                    }
                }
            }

            if (Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), fieldName) || StringUtils.isNotBlank(source)) {
                if (Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), fieldName)) {
                    if (ASC.equals(sort)) {
                        recordList = recordList.stream().sorted(Comparator.comparing(VSysDialConfigVo::getUrlNum, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
                    } else {
                        recordList = recordList.stream().sorted(Comparator.comparing(VSysDialConfigVo::getUrlNum, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
                    }
                }
                List<List<VSysDialConfigVo>> partition = Lists.partition(recordList, pageSize);

                myPage = new MyPage<>();
                myPage.setTotal(recordList.size());
                myPage.setSize(pageSize);
                myPage.setCurrent(pageNo);
                myPage.setPages(recordList.size() % pageSize != 0 ? (recordList.size() / pageSize) + 1 : recordList.size() / pageSize);
                if (CollectionUtils.isEmpty(partition) || pageNo > partition.size()) {
                    myPage.setRecords(Collections.EMPTY_LIST);
                } else {
                    myPage.setRecords(partition.get(pageNo - 1));
                }
            }
            return new Result<>(MessageEnum.SUCCESS, myPage);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 任务链路查询
     *
     * @return
     */
    @PostMapping("/setChildren")
    public Result<?> setChildren(HttpServletRequest request, @Valid @ModelAttribute SysDialConfigQuery sysDialConfigQuery) {
        PageList<EngineRoute> engineRoutes = sysDialConfigService.getEngineRoutes(sysDialConfigQuery);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(engineRoutes, new ArrayList<>(engineRoutes), sysDialConfigQuery.getPageSize()));
    }

    /**
     * 任务策略列表（首页添加构建使用的接口）
     *
     * @return
     */
    @PostMapping("/dashboardTaskList")
    public Result<?> dashboardTaskList(HttpServletRequest request, DashboardTaskQuery dashboardTaskQuery) {
        try {

            if (Objects.isNull(dashboardTaskQuery.getPageNo())) {
                dashboardTaskQuery.setPageNo(1);
            }
            if (Objects.isNull(dashboardTaskQuery.getPageSize())) {
                dashboardTaskQuery.setPageSize(10);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            // 查询组下面的任务ID
            List<Map<String, Object>> groupMapList = new LinkedList<>();
            if (!CollectionUtils.isEmpty(dashboardTaskQuery.getGroupIds())) {
                groupMapList = sysDialConfigService.findGroupByTaskIds(Lists.newArrayList(dashboardTaskQuery.getGroupIds()));
                if (CollectionUtils.isEmpty(groupMapList)) {
                    // 给一个默认值
                    dashboardTaskQuery.setTaskIds(Lists.newArrayList(-9999));
                } else {
                    dashboardTaskQuery.setTaskIds(
                            groupMapList.stream().map(map -> {
                                return Integer.valueOf(map.getOrDefault("taskid", 0).toString());
                            }).collect(Collectors.toList()));
                }
            }
            PageList<VDashboardTaskVo> sysDialConfigVoList = sysDialConfigService.dashboardTaskList(user, dashboardTaskQuery);
            if (!CollectionUtils.isEmpty(sysDialConfigVoList)) {
                List<Integer> ids = sysDialConfigVoList.stream().map(VDashboardTaskVo::getId).distinct().collect(Collectors.toList());
                // 查询分组
                groupMapList = sysDialConfigService.findGroupInfosByTaskIds(ids);
                if (CollectionUtils.isEmpty(groupMapList)) {
                    groupMapList = Lists.newLinkedList();
                }
                for (VDashboardTaskVo vDashboardTaskVo : sysDialConfigVoList) {
                    // 替换用户输入的值
                    vDashboardTaskVo.copyAttribute();
                    List<Map<String, Object>> groupInfosMap = groupMapList.stream().filter(it -> it.get("taskid").equals(vDashboardTaskVo.getId())).collect(Collectors.toList());
                    if (groupInfosMap.size() > 0) {
                        List<Integer> groupIds = groupInfosMap.stream().filter(group -> null != group.get("groupId")).map(m -> (Integer) m.get("groupId")).collect(Collectors.toList());
                        List<String> groupNameList = groupInfosMap.stream().filter(group -> null != group.get("groupName")).map(m -> m.get("groupName").toString()).collect(Collectors.toList());
                        vDashboardTaskVo.setGroupIds(groupIds);
                        vDashboardTaskVo.setGroupNames(groupNameList.stream().collect(Collectors.joining(",")));
                    } else {
                        vDashboardTaskVo.setGroupIds(null);
                        vDashboardTaskVo.setGroupNames("--");
                    }
                }
            }
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(sysDialConfigVoList, new ArrayList<VDashboardTaskVo>(sysDialConfigVoList), dashboardTaskQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 任务策略列表（首页添加构建使用的接口）
     *
     * @return
     */
    @PostMapping("/data")
    public Result<?> data(HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<VDashboardTaskVo> sysDialConfigVoList = sysDialConfigService.data(orgIds);
            return new Result<>(MessageEnum.SUCCESS, sysDialConfigVoList);
        } catch (Exception e) {
            logger.error("Query task strategy List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 验证参数
     *
     * @param sysDialConfig
     * @return
     */
    private String checkParams(SysDialConfig sysDialConfig) throws ServiceException {
        if (!"1".equals(sysDialConfig.getIsWeek()) && !"0".equals(sysDialConfig.getIsWeek())) {
            return localeMessage.getMessage("common.ParameterError");
        }
        // 分组
        if (!CollectionUtils.isEmpty(sysDialConfig.getGroupIds())) {
            List<Integer> groupIds = sysDialConfig.getGroupIds();
            for (Integer groupId : groupIds) {
                if (groupId < 0) {
                    return localeMessage.getMessage("deviceDiscover.PETCG");
                }
            }
            boolean isDelGroup = sysDialConfigService.isDelGroup(groupIds);
            if (isDelGroup) {
                return localeMessage.getMessage("deviceDiscover.PETCG");
            }
        }
        // 如果分组Id和自定义分组都为空的话， 就报错
//        if (CollectionUtils.isEmpty(sysDialConfig.getGroupIds()) &&
//                CollectionUtils.isEmpty(sysDialConfig.getGroupNames())) {
//            return localeMessage.getMessage("probeTask.GROUPNAME");
//        }

        if (!CollectionUtils.isEmpty(sysDialConfig.getGroupNames())) {
            //验证分组名称
            for (String groupName : sysDialConfig.getGroupNames()) {

                String error = CheckParamsUtils.nullFilter(groupName, localeMessage.getMessage("group.GroupName"));
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                    return error;
                }
                error = CheckParamsUtils.sqlOrHtmlFilterContainsSpecialChars(groupName, localeMessage.getMessage("group.GroupName"));
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                    return error;
                }
                error = CheckParamsUtils.checkStringLength(groupName, localeMessage.getMessage("group.GroupName"), 50);
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                    return error;
                }
            }
        }


        if (StringUtils.isNotBlank(sysDialConfig.getAddDestTypeName())) {
            String addDestTypeName = sysDialConfig.getAddDestTypeName();
            //验证目标类型
            String error = CheckParamsUtils.nullFilter(addDestTypeName, localeMessage.getMessage("probeTask.targetType"));
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                return error;
            }
            error = CheckParamsUtils.sqlOrHtmlFilterContainsSpecialChars(addDestTypeName, localeMessage.getMessage("probeTask.targetType"));
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                return error;
            }
            error = CheckParamsUtils.checkStringLength(addDestTypeName, localeMessage.getMessage("probeTask.targetType"), FIGURE_40);
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                return error;
            }
        }


        //验证机构
        String error = CheckParamsUtils.nullFilter(sysDialConfig.getOrgId(), localeMessage.getMessage("alarmDegradationPath.mechanism"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }


        Org org = orgQueryService.findOrgById(sysDialConfig.getOrgId());
        if (org == null) {
            return localeMessage.getMessage("checkoutReport.PETCO");
        }

        //验证是否是专线
        if (Objects.nonNull(sysDialConfig.getIsSpecial())) {
            if (sysDialConfig.getIsSpecial() != 1 && sysDialConfig.getIsSpecial() != 0) {
                return localeMessage.getMessage("probeTask.PECWIIADL");
            }
        }

        // 运维等级
        error = CheckParamsUtils.nullFilter(sysDialConfig.getMaintainLevel(), localeMessage.getMessage("deviceDiscover.OAML"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        List<DataTable> dataTables = dataTableQueryService.findDataListByKey(SystemParam.MAINTAIN_LEVEL);
        if (!CollectionUtils.isEmpty(dataTables)) {
            String maintainLevelStr = String.valueOf(sysDialConfig.getMaintainLevel());
            DataTable dt = dataTables.stream().filter(dataTable -> {
                return dataTable.getValue().equals(maintainLevelStr);
            }).findFirst().orElse(null);
            if (dt == null) {
                return localeMessage.getMessage("netDiscover.PETCOAML");
            }
        }

        //验证拨测类型
        error = CheckParamsUtils.nullFilter(sysDialConfig.getConfigType(), localeMessage.getMessage("probeTask.DialTestType"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        if (sysDialConfig.getConfigType() != FIGURE_2 &&
                sysDialConfig.getConfigType() != FIGURE_4 &&
                sysDialConfig.getConfigType() != FIGURE_5 &&
                sysDialConfig.getConfigType() != FIGURE_7) {
            return localeMessage.getMessage("probeTask.PETCDTT");
        }


        error = CheckParamsUtils.nullFilter(sysDialConfig.getSourceIp(), localeMessage.getMessage("probeTask.ProbeIp"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        error = CheckParamsUtils.sqlOrHtmlFilter(sysDialConfig.getSourceIp(), localeMessage.getMessage("probeTask.ProbeIp"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        if (!IPPoolUtil.isIp(sysDialConfig.getSourceIp())) {
            return localeMessage.getMessage("probeTask.PETCPI");
        }
//       新增时， 目标ip和目标mac只能其中一个   修改时不用判断
        if (sysDialConfig.getId() == null) {
            if (StringUtils.isNotBlank(sysDialConfig.getDestIp()) && StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
                return localeMessage.getMessage("probeTask.OOOTTIATMIATBE");
            }
        }
        if (StringUtils.isBlank(sysDialConfig.getDestIp()) && StringUtils.isBlank(sysDialConfig.getDestMac())) {
            return localeMessage.getMessage("probeTask.EALOTIATM");
        }
        if (StringUtils.isNotBlank(sysDialConfig.getDestIp()) && !IPPoolUtil.isIp(sysDialConfig.getDestIp())) {
            return localeMessage.getMessage("probeTask.PETCTI");
        }
        if (StringUtils.isNotBlank(sysDialConfig.getDestMac()) && !CheckUtil.checkMAC(sysDialConfig.getDestMac())) {
            return localeMessage.getMessage("deviceDiscover.PETCMA");
        }

        //目标ip缩写ipv6
        if (StringUtils.isNotBlank(sysDialConfig.getDestIp())) {
            sysDialConfig.setDestIp(IpVerify.getShortIPv6(sysDialConfig.getDestIp()));
        }

//        判断发包参数是否正确
//        只有新增时 才判断
        if (Objects.isNull(sysDialConfig.getId())) {
            sysDialConfigService.checkPacketParam(sysDialConfig.getDialInterval(), sysDialConfig.getPacketNum(), sysDialConfig.getPacketSize());
        }

        // 验证 tos value , 新增才会验证
        if (Objects.isNull(sysDialConfig.getId())) {
            Integer tosValue = sysDialConfig.getTosValue();
            if (Objects.isNull(tosValue)) {
                return localeMessage.getMessage("probeTask.TOS");
            } else {
                if (tosValue < FIGURE_0 || tosValue > FIGURE_7) {
                    return localeMessage.getMessage("probeTask.TOS_ERROR");
                }
            }
        }

        if (StringUtils.isNotBlank(sysDialConfig.getRespondIp())) {
            String[] respondIps = sysDialConfig.getRespondIp().split(",");
            for (String respondIp : respondIps) {
                error = CheckParamsUtils.sqlOrHtmlFilter(respondIp, localeMessage.getMessage("probeTask.responseIp"));
                if (StringUtils.isNotEmpty(error)) {
                    return error;
                }
                if (!IPPoolUtil.isIp(respondIp)) {
                    return localeMessage.getMessage("probeTask.PETCRI");
                }
            }
        }

        if (StringUtils.isNotBlank(sysDialConfig.getDestIpName())) {
//            error = CheckParamsUtils.sqlOrHtmlFilter(sysDialConfig.getDestIpName(), "目标名称");
//            if (StringUtils.isNotEmpty(error)) {
//                return error;
//            }
            if (sysDialConfig.getDestIpName().length() > FIGURE_50) {
                return localeMessage.getMessage("probeTask.O5CAAFTTN");
            }
        }

        if (Objects.nonNull(sysDialConfig.getDestType())) {
            error = CheckParamsUtils.nullFilter(sysDialConfig.getDestType(), localeMessage.getMessage("analysis.targetType"));
            if (StringUtils.isNotEmpty(error)) {
                return error;
            }
            if (null != sysDialConfig.getDestType()) {
                List<Integer> deviceTypes = sysDialConfigService.getDeviceTypeByDestType(sysDialConfig.getDestType());
                if (CollectionUtils.isEmpty(deviceTypes)) {
                    return localeMessage.getMessage("probeTask.PETCTT");
                }
            }

//            List<DataTable> destTypeDataTables = dataTableQueryService.findDataListByKey(SystemParam.NET_DEVICE_TYPE);
//            if (!CollectionUtils.isEmpty(destTypeDataTables)) {
//                String destTypeStr = String.valueOf(sysDialConfig.getDestType());
//                DataTable dt = destTypeDataTables.stream().filter(dataTable -> {
//                    return dataTable.getValue().equals(destTypeStr);
//                }).findFirst().orElse(null);
//                if (dt == null) {
//                    return localeMessage.getMessage("probeTask.PETCTT");
//                }
//            }
        }

        if (Objects.nonNull(sysDialConfig.getInterruptState())) {
            SysDialConfigInterruptStateEnum of = SysDialConfigInterruptStateEnum.of(sysDialConfig.getInterruptState());
            if (Objects.isNull(of)) {
                return localeMessage.getMessage("probeTask.PETCVTETNIEIGWTTII");
            }
        }

        if (Objects.nonNull(sysDialConfig.getBeThrValue())) {
            Integer beThrValue = sysDialConfig.getBeThrValue();
            if (beThrValue < 0 || beThrValue > FIGURE_1000) {
                return localeMessage.getMessage("probeTask.TIGTOAIO0");
            }
        }

        if (Objects.nonNull(sysDialConfig.getDeThrValue())) {
            Integer deThrValue = sysDialConfig.getDeThrValue();
            if (deThrValue < 0 || deThrValue > FIGURE_1000) {
                return localeMessage.getMessage("probeTask.TQDTOAIO0");
            }
        }

        if (Objects.nonNull(sysDialConfig.getLrDeThrValue())) {

            error = CheckParamsUtils.nullFilter(sysDialConfig.getLrDeThrValue(), localeMessage.getMessage("probeTask.PLDGT"));
            if (StringUtils.isNotEmpty(error)) {
                return error;
            }
            if (sysDialConfig.getLrDeThrValue() > FIGURE_100) {
                return localeMessage.getMessage("probeTask.TPLDGTIOATE1");
            }
        }

        if (Objects.nonNull(sysDialConfig.getLrDeContinueNum())) {

            Integer lrDeContinueNum = sysDialConfig.getLrDeContinueNum();
            if (lrDeContinueNum < 0 || lrDeContinueNum > FIGURE_1000) {
                return localeMessage.getMessage("probeTask.O0IAFTNOPLDA");
            }
        }

        if (Objects.nonNull(sysDialConfig.getLrDeReachPer())) {

            error = CheckParamsUtils.nullFilter(sysDialConfig.getLrDeReachPer(), localeMessage.getMessage("probeTask.achieve"));
            if (StringUtils.isNotEmpty(error)) {
                return error;
            }
            if (sysDialConfig.getLrDeReachPer() > FIGURE_100) {
                return localeMessage.getMessage("probeTask.O1IATBEWR");
            }
        }

        if (StringUtils.isNotBlank(sysDialConfig.getRoutePath())) {

            String routePath = sysDialConfig.getRoutePath().replaceAll("--", "");
            String[] routePaths = routePath.split("-");
            if (routePaths.length < FIGURE_2) {
                return localeMessage.getMessage("probeTask.PETCPN");
            }

            int startTTl = 0, endTTl = 0;
            try {
                startTTl = Integer.valueOf(routePaths[0]);
                endTTl = Integer.valueOf(routePaths[1]);

                if (startTTl < 1 || endTTl > FIGURE_30) {
                    return localeMessage.getMessage("probeTask.PETCPN");
                }
                if (startTTl > endTTl) {
                    return localeMessage.getMessage("probeTask.PETCPN");
                }
            } catch (Exception e) {
                return localeMessage.getMessage("probeTask.TSHNOAPIGT0TBE");
            }
            if (startTTl > endTTl) {
                return localeMessage.getMessage("probeTask.TSTCBGTTTLHC");
            }
        }

        if (Objects.nonNull(sysDialConfig.getSurgeAlarm())) {
            if (sysDialConfig.getSurgeAlarm() < 0 ||
                    sysDialConfig.getSurgeAlarm() > 1) {
                return localeMessage.getMessage("probeTask.PETCRFA");
            }
        }


        // 时间段
        List<String> timeList = sysDialConfig.getTimeList();
        if (!CollectionUtils.isEmpty(timeList)) {
            if (timeList.size() > FIGURE_10) {
                return localeMessage.getMessage("netDiscover.O0IAFTTP");
            }
            List<Integer[]> repeatValue = new LinkedList<>();
            try {
                for (String time : timeList) {
                    if (StringUtils.isBlank(time)) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }
                    String[] times = time.split("-");
                    if (times.length != 2) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }

                    Integer startTime = Integer.valueOf(times[0]);
                    Integer endTime = Integer.valueOf(times[1]);

                    repeatValue.add(new Integer[]{startTime, endTime});
                }

                int size = repeatValue.size();
                if (size > 1) {
                    boolean timesFlag = false;
                    for (int i = 0; i < size - 1; i++) {
                        Integer[] tempI = repeatValue.get(i);
                        for (int j = i + 1; j < size; j++) {
                            if ((repeatValue.get(j)[1] <= tempI[0] || repeatValue.get(j)[0] >= tempI[1])) {
                                timesFlag = true;
                            } else {
                                timesFlag = false;
                                break;
                            }
                        }
                        if (!timesFlag) {
                            break;
                        }
                    }
                    if (!timesFlag) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }
                }
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCTP");
            }
        }

        Date startTime = null;
        if (Objects.isNull(sysDialConfig.getStartDate())) {
            return localeMessage.getMessage("backup.PETCST");
        }
        String startTimeStr = String.valueOf(sysDialConfig.getStartDate());
        if (startTimeStr.length() != FIGURE_8) {
            return localeMessage.getMessage("backup.PETCST");
        }
        try {
            startTime = DateUtil.formatTime(String.valueOf(sysDialConfig.getStartDate()), "yyyyMMdd");
        } catch (Exception e) {
            return localeMessage.getMessage("backup.PETCST");
        }

        if (startTime == null) {
            return localeMessage.getMessage("backup.PETCST");
        }

        Date endTime = null;
        if (Objects.isNull(sysDialConfig.getEndDate())) {
            return localeMessage.getMessage("backup.PETCET");
        }
        String endTimeStr = String.valueOf(sysDialConfig.getEndDate());
        if (endTimeStr.length() != FIGURE_8) {
            return localeMessage.getMessage("backup.PETCET");
        }
        try {
            endTime = DateUtil.formatTime(String.valueOf(sysDialConfig.getEndDate()), "yyyyMMdd");
        } catch (Exception e) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (endTime == null) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (startTime == null && endTime != null) {
            return localeMessage.getMessage("backup.PETCST");
        }

        if (startTime != null && endTime == null) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (startTime != null && endTime != null) {
            if (startTime.compareTo(endTime) > 0) {
                return localeMessage.getMessage("probeTask.TETCBGTTST");
            }
        }

        Integer isWeek = Integer.valueOf(sysDialConfig.getIsWeek());
        if (Objects.nonNull(isWeek)) {
            if (isWeek < 0 || isWeek > 1) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
            if (isWeek == 1 && StringUtils.isBlank(sysDialConfig.getWeek())) {
                return localeMessage.getMessage("probeTask.PETRP");
            }
            if (isWeek == 0 && StringUtils.isNotBlank(sysDialConfig.getWeek())) {
                return localeMessage.getMessage("probeTask.PEWTIARP");
            }
        }

        if (StringUtils.isNotBlank(sysDialConfig.getWeek())) {
            String[] weeks = sysDialConfig.getWeek().split(",");
            if (weeks.length > FIGURE_7) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
            try {
                int wk = -1;
                for (String week : weeks) {
                    wk = Integer.valueOf(week);
                    if (wk <= 0 || wk > 7) {
                        return localeMessage.getMessage("netDiscover.PETCRP");
                    }
                }
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
        }

        Integer dialInterval = sysDialConfig.getDialInterval();
        if (Objects.nonNull(dialInterval)) {
            if (dialInterval <= 0) {
                return localeMessage.getMessage("probeTask.PETCPDTI");
            }
        }

        Integer startState = sysDialConfig.getStartState();
        if (Objects.nonNull(startState)) {
            if (startState < 0) {
                return localeMessage.getMessage("probeTask.PETCSP");
            }

        }
        return "";
    }

    private String checkTimeList(SysDialConfig sysDialConfig) throws ServiceException {

        if (!"1".equals(sysDialConfig.getIsWeek()) && !"0".equals(sysDialConfig.getIsWeek())) {
            return localeMessage.getMessage("common.ParameterError");
        }
        Date startTime = null;
        String startTimeStr = String.valueOf(sysDialConfig.getStartDate());
        if (startTimeStr.length() != FIGURE_8) {
            return localeMessage.getMessage("backup.PETCST");
        }
        try {
            startTime = DateUtil.formatTime(String.valueOf(sysDialConfig.getStartDate()), "yyyyMMdd");
        } catch (Exception e) {
            return localeMessage.getMessage("backup.PETCST");
        }

        if (startTime == null) {
            return localeMessage.getMessage("backup.PETCST");
        }

        Date endTime = null;
        if (Objects.isNull(sysDialConfig.getEndDate())) {
            return localeMessage.getMessage("backup.PETCET");
        }
        String endTimeStr = String.valueOf(sysDialConfig.getEndDate());
        if (endTimeStr.length() != FIGURE_8) {
            return localeMessage.getMessage("backup.PETCET");
        }
        try {
            endTime = DateUtil.formatTime(String.valueOf(sysDialConfig.getEndDate()), "yyyyMMdd");
        } catch (Exception e) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (endTime == null) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (startTime == null && endTime != null) {
            return localeMessage.getMessage("backup.PETCST");
        }

        if (startTime != null && endTime == null) {
            return localeMessage.getMessage("backup.PETCET");
        }

        if (startTime != null && endTime != null) {
            if (startTime.compareTo(endTime) > 0) {
                return localeMessage.getMessage("probeTask.TETCBGTTST");
            }
        }

        Integer isWeek = Integer.valueOf(sysDialConfig.getIsWeek());
        if (Objects.nonNull(isWeek)) {
            if (isWeek < 0 || isWeek > 1) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
            if (isWeek == 1 && StringUtils.isBlank(sysDialConfig.getWeek())) {
                return localeMessage.getMessage("probeTask.PETRP");
            }
            if (isWeek == 0 && StringUtils.isNotBlank(sysDialConfig.getWeek())) {
                return localeMessage.getMessage("probeTask.PEWTIARP");
            }
        }

        if (StringUtils.isNotBlank(sysDialConfig.getWeek())) {
            String[] weeks = sysDialConfig.getWeek().split(",");
            if (weeks.length > FIGURE_7) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
            try {
                int wk = -1;
                for (String week : weeks) {
                    wk = Integer.valueOf(week);
                    if (wk <= 0 || wk > 7) {
                        return localeMessage.getMessage("netDiscover.PETCRP");
                    }
                }
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCRP");
            }
        }

        List<String> timeList = sysDialConfig.getTimeList();
        if (!CollectionUtils.isEmpty(timeList)) {
            if (timeList.size() > FIGURE_10) {
                return localeMessage.getMessage("netDiscover.O0IAFTTP");
            }
            List<Integer[]> repeatValue = new LinkedList<>();
            try {
                for (String time : timeList) {
                    if (StringUtils.isBlank(time)) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }
                    String[] times = time.split("-");
                    if (times.length != 2) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }

                    Integer startTime1 = Integer.valueOf(times[0]);
                    Integer endTime1 = Integer.valueOf(times[1]);

                    repeatValue.add(new Integer[]{startTime1, endTime1});
                }

                int size = repeatValue.size();
                if (size > 1) {
                    boolean timesFlag = false;
                    for (int i = 0; i < size - 1; i++) {
                        Integer[] tempI = repeatValue.get(i);
                        for (int j = i + 1; j < size; j++) {
                            if ((repeatValue.get(j)[1] <= tempI[0] || repeatValue.get(j)[0] >= tempI[1])) {
                                timesFlag = true;
                            } else {
                                timesFlag = false;
                                break;
                            }
                        }
                        if (!timesFlag) {
                            break;
                        }
                    }
                    if (!timesFlag) {
                        return localeMessage.getMessage("netDiscover.PETCTP");
                    }
                }
            } catch (Exception e) {
                return localeMessage.getMessage("netDiscover.PETCTP");
            }
        }
        return null;
    }

    //    获取发包频率数据
    @PostMapping("/getTaskFrequency")
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    public Result<?> getTaskFrequency() {
        return new Result<>(MessageEnum.SUCCESS, sysDialConfigService.getTaskFrequency());
    }

    @PostMapping("/getDnatTaskFrequency")
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    public Result<?> getDnatTaskFrequency() {
        return new Result<>(MessageEnum.SUCCESS, sysDialConfigService.getDnatTaskFrequency());
    }

    @PostMapping("/addDialConfig")
    public Result<?> addDialConfig(@Valid @ModelAttribute SysDialConfigVO sysDialConfigVO, HttpServletRequest request) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // 保存用户输入的值
            sysDialConfigVO.copyAttributeToShow();
            if (IpVerify.verifyIPv6(sysDialConfigVO.getSourceIp())) {
                sysDialConfigVO.setShowSourceIp(sysDialConfigVO.getSourceIp());
                sysDialConfigVO.setSourceIp(IpVerify.getShortIPv6(sysDialConfigVO.getSourceIp()));
            } else {
                sysDialConfigVO.setShowSourceIp(sysDialConfigVO.getSourceIp());
            }
            if (IpVerify.verifyIPv6(sysDialConfigVO.getDestIp())) {
                sysDialConfigVO.setShowDestIp(sysDialConfigVO.getDestIp());
                sysDialConfigVO.setDestIp(IpVerify.getShortIPv6(sysDialConfigVO.getDestIp()));
            } else {
                sysDialConfigVO.setShowDestIp(sysDialConfigVO.getDestIp());
            }
            StringBuffer ids = new StringBuffer();
            StringBuffer taskCodes = new StringBuffer();
            StringBuffer portsFiled = new StringBuffer();
            StringBuffer portsSuccess = new StringBuffer();
            String[] ports = sysDialConfigVO.getDestPort().split(",");
            if (ports.length > FIGURE_10) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.O1TPAATBE"));
            }
            for (String destPort : ports) {
                SysDialConfig sysDialConfig = new SysDialConfig();
                BeanUtils.copyProperties(sysDialConfigVO, sysDialConfig);
                if (StringUtils.isNotBlank(destPort)) {
                    sysDialConfig.setDestPort(Integer.valueOf(destPort));
                }
                String paramsResult = checkParams(sysDialConfig);
                //验证参数
                if (StringUtils.isNotEmpty(paramsResult)) {
                    return new Result<>(MessageEnum.FAIL, paramsResult);
                }
                Integer orgId = sysDialConfig.getOrgId();
                if (orgId == null) {
                    orgId = user.getOrgId();
                }
                List<Integer> orgIds = new LinkedList<>();
                try {
                    orgIds = orgQueryService.findChildrenOrgAndDepartById(sysDialConfig.getOrgId() == null ? user.getOrgId() : sysDialConfig.getOrgId(), user);
                } catch (Exception ex) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
                }
                if (!orgIds.contains(orgId)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
                }
                Org org = orgQueryService.findOrgById(sysDialConfig.getOrgId() == null ? user.getOrgId() : sysDialConfig.getOrgId());
                //1：机构，2：部门
                if (org.getOrgType().equals(1)) {
                    orgIds = new ArrayList<>();
                }
                if (org.getOrgType().equals(2)) {
                    /*Org porg = orgQueryService.findOneParentOrgById(sysDialConfig.getOrgId() == null ? user.getOrgId() : sysDialConfig.getOrgId());
                    if (porg != null) {
                        orgIds.add(porg.getId());
                    }*/
                    Integer parentOrgId = org.getParentId();
                    orgIds = orgQueryService.findChildrenOrgAndDepartById(parentOrgId, user);
                }
                List<VSysGetherVo> getherList = sysDialConfigService.getGetherList(orgIds, sysDialConfig.getConfigType());
                String gethercode = sysDialConfig.getGetherCode();
                Boolean iscode = getherList.stream().anyMatch(item -> item.getCode().equals(gethercode));
                if (!iscode) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCCN"));
                }
                VSysGetherVo gethers = sysDialConfigService.getGethers(orgIds, sysDialConfig.getGetherCode(), sysDialConfig.getSourceIp());
                if (gethers == null) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCCN"));
                }
                //验证lisence
                Result<?> resultLisence = sysDialConfigService.lisenceCheck();
                if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
                    return resultLisence;
                }
                Map<String, String> lisence = (Map<String, String>) resultLisence.getData();
                if (lisence != null) {
                    if ("--".equals(lisence.get("endDate")) && "--".equals(lisence.get("buyDate"))) {
                        return new Result<>(MessageEnum.FAIL);
                    }
                }
                //根据不同拨测类型，判断端口是否设置值
                sysDialConfig = sysDialConfigService.setRandomPort(sysDialConfig);
                if (!CollectionUtils.isEmpty(sysDialConfig.getGroupIds())) {
                    //判断分组是否被删除
                    boolean isDelGroup = sysDialConfigService.isDelGroup(sysDialConfig.getGroupIds());
                    if (isDelGroup) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCGI"));
                    }
                }
                sysDialConfig.setDestIpType(1);
                sysDialConfig.setTaskType(ProbeTaskTypeEnum.MANUAL_TEST.code());
                sysDialConfig.setUpdateTs(new Date());
                sysDialConfig.setSurgeAlarm(sysDialConfig.getSurgeAlarm() == null ? 0 : sysDialConfig.getSurgeAlarm());
                String taskCode = sysDialConfigService.setTaskCode(sysDialConfig.getConfigType(), sysDialConfig.getRoutePath());
                sysDialConfig.setTaskNum(taskCode);
                sysDialConfig.setCreatorId(user.getId());
                if (StringUtils.isNotEmpty(sysDialConfig.getRespondIp())) {
                    String[] arr = sysDialConfig.getRespondIp().split(",");
                    if (arr.length > 10) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCRI"));
                    }
                    String taskNum = sysDialConfigService.findpathByRespondIp(arr, sysDialConfig.getSourceIp());
                    if (taskNum != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCRI"));
                    }
                }
                //验证端口范围
                Result<?> resultPort = sysDialConfigService.validationPort(ProbeTaskTypeEnum.MANUAL_TEST.code(), sysDialConfig.getConfigType(), sysDialConfig.getSourcePort(), sysDialConfig.getDestPort());
                if (resultPort.getCode() != MessageEnum.SUCCESS.code()) {
                    return resultPort;
                }
                //验证任务是否重复
                List<SysDialConfig> sysDialConfigs = sysDialConfigService.validationTaskAdd(sysDialConfig);
                if (sysDialConfigs != null && sysDialConfigs.size() > 0) {
                    portsFiled.append(sysDialConfig.getDestPort()).append(",");
                    continue;
                }
                boolean packetNumIsAbove = sysDialConfigService.calculateGetherPacketNum(sysDialConfig.getDialInterval(), sysDialConfig.getPacketNum(), sysDialConfig.getGetherCode(), true);
                if (packetNumIsAbove) {
                    return new Result<>(MessageEnum.FAIL, gethers.getName() + localeMessage.getMessage("probeTask.TTPDSBATOTPINATE3PM"));
                }
                /*源ip和目标ip不能相同*/
                if (StringUtils.isNotBlank(sysDialConfig.getSourceIp()) && StringUtils.isNotBlank(sysDialConfig.getDestIp())) {
                    if (sysDialConfig.getSourceIp().equals(sysDialConfig.getDestIp())) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.SOURCEIPDIFFERENTTARGETIP"));
                    }
                }
                sysDialConfigService.save(sysDialConfig);
                portsSuccess.append(sysDialConfig.getDestPort()).append(",");
                ids.append(sysDialConfig.getId()).append(",");
                taskCodes.append(taskCode).append(",");
            }
            if (portsSuccess.length() == 0 && portsFiled.length() != 0) {//说明都是重复的端口  直接提醒
                return new Result<>(MessageEnum.FAIL, MessageEnum.TASK_REPEAT_ERROR.lable());
            }
            LogContent data = new LogContent();
            data.setId(ids.toString().substring(0, ids.length() - 1));
            data.setCode(taskCodes.toString().substring(0, taskCodes.length() - 1));
//            如果有重复的端口  没有添加 需要提醒
            if (portsFiled.length() != 0) {
                // 不知道为啥子编译失败
//                 return new Result<>(MessageEnum.SUCCESS, String.format("新建成功,添加成功端口：%s,重复端口：%s",portsSuccess.substring(0,portsSuccess.length()-1),portsFiled.substring(0,portsFiled.length()-1)),data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
                // 换一种写法
                Result re = new Result<>(MessageEnum.SUCCESS,
                        data,
                        com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
                re.setMsg(String.format(localeMessage.getMessage("probeTask.CSSAPDP"), portsSuccess.substring(0, portsSuccess.length() - 1), portsFiled.substring(0, portsFiled.length() - 1)));
                return re;
            }
            return new Result<>(MessageEnum.SUCCESS_ADD, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("addDialConfig  Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/update")
    public Result<?> updateSysDialConfig(@Valid SysDialConfig sysDialConfig, HttpServletRequest request) throws Exception {
        try {
            //修改增加校验信息
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // 提前处理下IP地址
            sysDialConfig.setShowDestIp(sysDialConfig.handleNatShowDestIp());
            sysDialConfig.setDestIp(sysDialConfig.handleNatDestIp());
            // 保存用户输入的值
            sysDialConfig.copyAttributeToShow();
            //验证参数
            String paramsResult = checkParams(sysDialConfig);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            if (Objects.isNull(sysDialConfig.gethFlag())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PEWIIAN"));
            } else {
                if (sysDialConfig.gethFlag() != 1 && sysDialConfig.gethFlag() != 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PECWIIAN"));
                }
            }
            // 保存简写，后面的数据都用简写判断重复。
            sysDialConfig.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
            sysDialConfig.setDestIp(IpVerify.getShortIPv6(sysDialConfig.getDestIp()));

            Integer orgId = sysDialConfig.getOrgId();
            if (orgId == null) {
                orgId = user.getOrgId();
            }
            List<Integer> orgIds = new LinkedList<>();
            try {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(sysDialConfig.getOrgId() == null ? user.getOrgId() : sysDialConfig.getOrgId(), user);
            } catch (Exception ex) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
            }
            if (!orgIds.contains(orgId)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
            }
            Org org = orgQueryService.findOrgById(sysDialConfig.getOrgId() == null ? user.getOrgId() : sysDialConfig.getOrgId());
            //1：机构，2：部门
            if (org.getOrgType().equals(1)) {
                orgIds = new ArrayList<>();
            }
            if (org.getOrgType().equals(2)) {
                Integer parentOrgId = org.getParentId();
                orgIds = orgQueryService.findChildrenOrgAndDepartById(parentOrgId, user);
            }
            List<VSysGetherVo> getherList = sysDialConfigService.getGetherList(orgIds, sysDialConfig.getConfigType());
            String sourceIp = sysDialConfig.getSourceIp();
            Boolean isContain = getherList.stream().anyMatch(item -> item.getIp().equals(sourceIp));
            if (!isContain) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPI"));
            }
            String gethercode = sysDialConfig.getGetherCode();
            Boolean iscode = getherList.stream().anyMatch(item -> item.getCode().equals(gethercode));
            if (!iscode) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPI"));
            }
            VSysGetherVo gethers = sysDialConfigService.getGethers(orgIds, sysDialConfig.getGetherCode(), sysDialConfig.getSourceIp());
            if (gethers == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPI"));
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(sysDialConfig.getId() + "", false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            if (CollectionUtils.isEmpty(sysDialConfig.getGroupIds())) {
                //判断分组是否被删除
                boolean isDelGroup = sysDialConfigService.isDelGroup(sysDialConfig.getGroupIds());
                if (isDelGroup) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCGI"));
                }
            }
            /*源ip和目标ip不能相同*/
            if (StringUtils.isNotBlank(sysDialConfig.getSourceIp()) && StringUtils.isNotBlank(sysDialConfig.getDestIp())) {
                if (sysDialConfig.getSourceIp().equals(sysDialConfig.getDestIp())) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.SOURCEIPDIFFERENTTARGETIP"));
                }
            }
            /*boolean packetNumIsAbove = sysDialConfigService.calculateGetherPacketNum(sysDialConfig.getDialInterval(),sysDialConfig.getPacketNum(),sysDialConfig.getGetherCode(),false);
            if (packetNumIsAbove) {
                return new Result<>(MessageEnum.FAIL, gethers.getName() + localeMessage.getMessage("probeTask.TTPDSBATOTPINATE3PM"));
            }*/
            /*sysDialConfig.setUpdateTs(new Date());*/
            sysDialConfigService.updateById(sysDialConfig);
            LogContent data = new LogContent();
            data.setId(sysDialConfig.getId() != null ? String.valueOf(sysDialConfig.getId()) : "");
            data.setCode(sysDialConfig.getTaskNum());
            return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update probe task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/updateTaskPlans")
    public Result<?> updateTaskPlans(String ids, @Valid SysDialConfig sysDialConfig) throws Exception {
        try {
            //验证时间段
            String paramsResult = checkTimeList(sysDialConfig);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }


            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(ids, false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            sysDialConfigService.updateTaskPlans(ids, sysDialConfig);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_dial_config", "task_num", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update updateTaskPlans Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/updateAlarmConfig")
    public Result<?> updateAlarmConfig(SysDialAlarmQuery sysDialAlarmQuery, Integer highInterruptState) throws Exception {
        try {
            if (StringUtils.isEmpty(sysDialAlarmQuery.getIds())) {
                return new Result<>(MessageEnum.FAIL, "paramter 'ids' is not null");
            }
            if (sysDialAlarmQuery.getType() == 1) {
                if (Objects.nonNull(sysDialAlarmQuery.getInterruptState())) {
                    SysDialConfigInterruptStateEnum of = SysDialConfigInterruptStateEnum.of(sysDialAlarmQuery.getInterruptState());
                    if (Objects.isNull(of)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.WTAIEPTEWLTTI"));
                    }
                }
            } else if (sysDialAlarmQuery.getType() == FIGURE_2) {
                if (Objects.nonNull(highInterruptState)) {
                    SysDialConfigInterruptStateEnum of = SysDialConfigInterruptStateEnum.of(highInterruptState);
                    if (Objects.isNull(of)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.WTAIEPTEWLTTI"));
                    }
                }
                sysDialAlarmQuery.setInterruptState(highInterruptState);
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(sysDialAlarmQuery.getIds(), false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            LogContent data = new LogContent();
            data.setId(sysDialAlarmQuery.getIds());
            if (StringUtils.isNotEmpty(sysDialAlarmQuery.getIds())) {
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_dial_config", "task_num", "id", sysDialAlarmQuery.getIds()));
            } else {
                data.setName(sysAuditLogQueryService.queryNameById("sys_dial_config", "task_num", "id", sysDialAlarmQuery.getId() + ""));
            }
            sysDialConfigService.updateAlarmConfig(sysDialAlarmQuery);
            return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (
                Exception e) {
            logger.error("updateAlarmConfig Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    @PostMapping("/status")
    public Result<?> updateStatus(String ids, Integer startState) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(ids, false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return sysDialConfigService.updateStatus(ids, startState, null);
        } catch (Exception e) {
            logger.error("upate startState Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/suspend")
    public Result<?> suspend(String ids, Integer startState) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(ids, false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return sysDialConfigService.updateStatus(ids, startState, null);
        } catch (Exception e) {
            logger.error("upate startState Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/begin")
    public Result<?> begin(String ids, Integer startState) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(ids, false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            return sysDialConfigService.updateStatus(ids, startState, null);
        } catch (Exception e) {
            logger.error("upate startState Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getLinkListByTaskId")
    public Result getLinkListByTaskId(Integer taskId, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        try {
            List<VChildrenSysDialConfigVo> childrenList = sysDialConfigService.getLinkListByTaskId(taskId);
            return new Result<>(MessageEnum.SUCCESS, childrenList);
        } catch (Exception e) {
            e.printStackTrace();
        }
        return new Result(MessageEnum.NO_SATISFIED_DATA);
    }

    @PostMapping("/delete")
    public Result<?> delete(String ids) {
        try {

            String error = CheckParamsUtils.nullFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            try {
                List<Integer> taskIds = ListUtils.StringToList(ids);
                if (!CollectionUtils.isEmpty(taskIds)) {
                    Integer taskId = taskIds.stream().filter(id -> {
                        return id <= 0;
                    }).findFirst().orElse(null);
                    if (taskId != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                    }
                }

            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            //数据有效性校验
            Result<?> result = sysDialConfigService.validationFlag(ids, false);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            // 查询拨测是否关联了专线,
            // 27454 【V4.8.8】【拨测任务管理】拨测任务关联了专线，应该不允许删除拨测任务，给予提示信息：“当前拨测关联了专线，不能进行删除操作”
            Integer count = sysDialConfigService.queryDialConfigAssociatedSpecial(ListUtils.StringToList(ids));
            if (Objects.nonNull(count) && count > 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.Associated.dedicated.error"));
            }
            Result<?> result2 = sysDialConfigService.delete(ids, null);
            return result2;
        } catch (Exception e) {
            logger.error("delete task strategy Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/ipValidation")
    public Result<?> ipValidation(SysDialConfigQuery sysDialConfigQuery) throws Exception {
        try {
            //目标ip缩写ipv6
            sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfigQuery.getDestIp()));
            sysDialConfigService.ipValidation(sysDialConfigQuery);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("ipValidation Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/validationTask")
    public Result<?> validationTask(SysDialConfig sysDialConfig) {
        try {
            List<SysDialConfig> sysDialConfigs = sysDialConfigService.validationTask(sysDialConfig);
            if (sysDialConfigs != null && sysDialConfigs.size() > 0) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.TASK_REPEAT_ERROR.lable());
            }
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("validationTask Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/isHasProbe")
    public Result<?> isHasProbe(String sourceIp) {

        try {
            // 简写方式进行查询
            sourceIp = IpVerify.getShortIPv6(sourceIp);
            boolean flag = sysDialConfigService.getProbeByIp(sourceIp);
            if (flag) {
                return new Result<>(MessageEnum.SUCCESS);
            } else {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PROBE_ERROR.lable());
            }
        } catch (Exception e) {
            logger.error("isHasProbe Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getGroupIds")
    public Result<?> getGroupIds(Integer id) {

        try {
            List<Integer> groupIds = sysDialConfigService.getGroupIds(id);
            return new Result<>(MessageEnum.SUCCESS, groupIds);
        } catch (Exception e) {
            logger.error("getGroupIds Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * excel导出任务节点
     *
     * @return
     */
    @PostMapping("/excelTaskNodeExport")
    public void excelTaskNodeExport(HttpServletRequest request, HttpServletResponse response, String taskIds) throws Exception {
        User user = Context.getCurrentUser(request);
        try {
            SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
            if (StringUtils.isNotBlank(taskIds)) {
                sysDialConfigQuery.setTaskIds(ListUtils.StringToList(taskIds));
                sysDialConfigExportExcelService.exportTaskNodeSelectData(response, user, sysDialConfigQuery);
            }
        } catch (Exception e) {
            logger.error("导出excel异常：error=>", e);
        }
    }

    /**
     * 重复excel数据导出
     *
     * @return
     */
    @PostMapping("/repeatExcelExport")
    @Deprecated
    public void repeatExcelExport(HttpServletResponse response,
                                  Integer recordId) throws Exception {

        try {
            // 判断是否存在
            SysDialConfigImportDataRecordPO dialConfigImportDataRecord = sysDialConfigImportDataRecordServer.getById(recordId);
            if (Objects.isNull(dialConfigImportDataRecord)) {
                throw new RuntimeException(MessageEnum.PARAMETER_ERROR.lable());
            }
            VExcel excelPojo = JsonUtils.json2pojo(dialConfigImportDataRecord.getContent(), VExcel.class);
            IExcelDataVerifyProcessor processor = sysDialConfigImportExcelServiceAdapter.getServiceProcessorByTableTitle(excelPojo.getTitleNameList());
            String exportFilePath = processor.getExportFilePath(excelPojo.getTitleNameList());
            DialConfigExportRepeatResult repeatResult = new DialConfigExportRepeatResult();
            repeatResult.setDataList(excelPojo.getRepeatVoList());
            repeatResult.setTitleNameList(excelPojo.getTitleNameList());
            repeatResult.setExportFilePath(exportFilePath);
            sysDialConfigExportExcelService.exportRepeatExcel(response, repeatResult);
        } catch (Exception e) {
            logger.error("导出excel异常：error=>", e);
        }
    }


    /**
     * excel数据导出
     *
     * @return
     */
    @PostMapping("/excelExport")
    public void excelExport(HttpServletRequest request, HttpServletResponse response, String taskIds) throws Exception {
        User user = Context.getCurrentUser(request);
        try {
            SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
            if (StringUtils.isNotBlank(taskIds)) {
                sysDialConfigQuery.setTaskIds(ListUtils.StringToList(taskIds));
            }
            sysDialConfigExportExcelService.exportSelectData(request, response, user, sysDialConfigQuery);
        } catch (Exception e) {
            logger.error("导出excel异常：error=>", e);
        }
    }

    /**
     * 导出全部excel数据
     *
     * @return
     */
    @PostMapping("/excelExportAll")
    public void excelExportAll(HttpServletResponse response,
                               SysDialConfigQuery sysDialConfigQuery,
                               String groupList,
                               HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        try {
            if (StringUtils.isNotBlank(groupList)) {
                sysDialConfigQuery.setGroupIds(ListUtils.StringToList(groupList));
            }
            if (!CollectionUtils.isEmpty(sysDialConfigQuery.getGroupIds())) {
                List<Map<String, Object>> groupMapList = sysDialConfigService.findGroupByTaskIds(Lists.newArrayList(sysDialConfigQuery.getGroupIds()));
                if (CollectionUtils.isEmpty(groupMapList)) {
                    // 给一个默认值
                    sysDialConfigQuery.setTaskIds(Lists.newArrayList(BaseConstant.FIGURE_INVALID));
                } else {
                    sysDialConfigQuery.setTaskIds(
                            groupMapList.stream().map(map -> Integer.valueOf(map.getOrDefault("taskid", 0).toString()))
                                    .collect(Collectors.toList()));
                }
            }
            sysDialConfigExportExcelService.exportAllData(request, response, user, sysDialConfigQuery);
        } catch (Exception e) {
            logger.error("excelExportAll error ", e);
        }
    }


    /**
     * 导入excel
     *
     * @param files
     * @return
     */
    @PostMapping("/readExcel")
    public Result<?> readExcel(MultipartFile files, HttpServletRequest request) throws ServiceException, FileNotFoundException {
        fileFormatCheck("xlsx", files);
        try {
            if (Objects.isNull(files)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //解析excel数据
            List<List<Object>> excelList = sysDialConfigService.getExcelList(files.getInputStream());
            if (CollectionUtils.isEmpty(excelList)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_EMPTY_FAIL.lable());
            }
            if (excelList.size() < FIGURE_2) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_FAIL.lable());
            }
            //获取表头
            List<Object> title = Lists.newLinkedList(excelList.get(1));
            //移除表头,移除前2行
            excelList.remove(0);
            excelList.remove(0);

            //lisence限制
            Integer lisenceNum = sysDialConfigService.getLisenceNum();
            if (Objects.isNull(lisenceNum)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.LICENSE_NUM_ERROR.lable());
            }
            //补全空数据
            excelList = sysDialConfigService.makeUp(title, excelList);
            if (CollectionUtils.isEmpty(excelList)) {
                return new Result<>(MessageEnum.EXEL_ERROR);
            }
            // 替换 列头空格和‘*’等符号，排除错误列数据
            title = sysDialConfigExportExcelService.headerColumn(title);
            IExcelDataVerifyProcessor processor = sysDialConfigImportExcelServiceAdapter.getServiceProcessorByTableTitle(title);
            //检查数据的合法性
            DialConfigImportData importData = new DialConfigImportData();
            importData.setTitle(title);
            importData.setData(excelList);
            importData.setUser(user);
            importData.setLisenceNum(lisenceNum);
            VExcel excelPojo = processor.excelVerify(importData);
            // 判断 所有任务加起来发包数据每分钟不允许大于3万的逻辑 在 类 DialPacketNumLimitDataVerifyServiceImpl 中
            SysDialConfigImportDataRecordPO dataRecord = sysDialConfigImportDataRecordServer.save(SysDialConfigImportDataRecordPO.create(excelPojo));
            if (excelPojo == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.ERTPCTTF"));
            }
            excelPojo.setRecordId(dataRecord.getId());
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.ERTPCTTF"));
        }
    }

    /**
     * 保存excel数据
     *
     * @return
     */
    @PostMapping("/readExcelSave")
    public Result<?> readExcelSave(Integer recordId,
                                   SysDialConfigQuery sysDialConfigQuery,
                                   HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            //验证lisence
            Integer licenseNum = sysDialConfigService.getLisenceNum();
            if (Objects.isNull(licenseNum)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.LICENSE_NUM_ERROR.lable());
            }

            SysDialConfigImportDataRecordPO dialConfigImportDataRecord = sysDialConfigImportDataRecordServer.getById(recordId);
            if (Objects.isNull(dialConfigImportDataRecord)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }

            VExcel excelPojo = JsonUtils.json2pojo(dialConfigImportDataRecord.getContent(), VExcel.class);
            if (Objects.isNull(excelPojo) || CollectionUtils.isEmpty(excelPojo.getExcleList())) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_SUCCESS_ENPTY_ERROR.lable());
            }

            List<List<Object>> lists = excelPojo.getExcleList();
            List<Object> titleNameList = excelPojo.getTitleNameList();
            // 替换 列头空格和‘*’等符号，排除错误列数据
            titleNameList = sysDialConfigExportExcelService.headerColumn(titleNameList);
            // 重新new 一个对象
            VExcel vExcel = new VExcel();
            vExcel.setTitleNameList(titleNameList);
            vExcel.setExcleList(lists);
            sysDialConfigService.adds(vExcel, sysDialConfigQuery, user, licenseNum);
            // 导入成功后，删除导入记录表
            sysDialConfigImportDataRecordServer.delete(recordId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("probe readExcelSave Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 默认值列表
     */
    @PostMapping("/getSetingList")
    public Result<?> getSetingList() {
        try {
            List<VSysSetting> sysSettingList = sysDialConfigService.getSetingList();
            return new Result<>(MessageEnum.SUCCESS, sysSettingList);
        } catch (Exception e) {
            logger.error("Query getSetingList Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 模板下载
     *
     * @param response
     */
    @PostMapping("/download")
    public void download(HttpServletResponse response) {
        try {
            sysDialConfigExportExcelService.downloadImportTemplateFile(response);
        } catch (Exception e) {
            logger.error("download templeate sysDialConfig.xlsx  Error=>", e);
        }
    }


    @PostMapping("/queryTaskInfo")
    public Result<?> queryTaskInfo(Integer[] idList, HttpServletResponse response) {
        try {
            List<SysDialConfig> sysDialConfigList = sysDialConfigService.queryTaskInfo(idList);
            return new Result<>(MessageEnum.SUCCESS, sysDialConfigList);
        } catch (Exception e) {
            logger.error("Query getSetingList Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/queryTaskInfoByPo")
    public Result<?> queryTaskInfo(@RequestBody RequestList data, HttpServletResponse response) {
        try {
            Integer[] idList = data.getIdList();
            List<SysDialConfig> sysDialConfigList = sysDialConfigService.queryTaskInfoByIds(idList);
            return new Result<>(MessageEnum.SUCCESS, sysDialConfigList);
        } catch (Exception e) {
            logger.error("Query getSetingList Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/addDialConfigByOther")
    public Result<?> addDialConfigByOther(@RequestBody SysDialConfig sysDialConfig) {
        try {
            User user = userService.findByUserId(sysDialConfig.getCreatorId());
            if (ObjectUtils.isEmpty(sysDialConfig)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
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

            // --1-15--
            //           默认创建普通拨测任务
            sysDialConfig.setSens(sens);
            if (null == sysDialConfig.getDynamicIp()) {
                sysDialConfig.setDynamicIp(0);
            }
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
            sysDialConfig.setSourcePort(null != map.get("probePort") ? Integer.valueOf(String.valueOf(map.get("probePort"))) : null);
            if (sysDialConfig.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
            }
            if (sysDialConfig.getMaintainLevel() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETOAML"));
            }
            if (sysDialConfig.getMaintainLevel() != 1 && sysDialConfig.getMaintainLevel() != FIGURE_2 && sysDialConfig.getMaintainLevel() != FIGURE_3) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETOAML"));
            }
            if (sysDialConfig.getConfigType() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PEPPTDTT"));
            }
            if (sysDialConfig.getConfigType() != FIGURE_2 && sysDialConfig.getConfigType() != FIGURE_4 && sysDialConfig.getConfigType() != FIGURE_5 && sysDialConfig.getConfigType() != FIGURE_7) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCDTT"));
            }
            if (StringUtils.isBlank(sysDialConfig.getSourceIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETPI"));
            }
            if (!IPCheckUtil.isCorrectIp(sysDialConfig.getSourceIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPI"));
            }

            if (StringUtils.isBlank(sysDialConfig.getDestIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETTAI"));
            }
            if (sysDialConfig.getStartDate() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterStart"));
            }
            if (sysDialConfig.getEndDate() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterEnd"));
            }
            if (sysDialConfig.getIsSpecial() != null) {
                if (sysDialConfig.getIsSpecial() != 1 && sysDialConfig.getIsSpecial() != 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPWIIADL"));
                }
            }

            if (sysDialConfig.getEndDate() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterEnd"));
            }
            if (!IPCheckUtil.isCorrectIp(sysDialConfig.getDestIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCTAI"));
            }

            if (StringUtils.isBlank(sysDialConfig.getSourceIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETPI"));
            }
            if (!IPCheckUtil.isCorrectIp(sysDialConfig.getSourceIp())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCPI"));
            }
            // 保存用户录入的Ip地址
            sysDialConfig.copyAttributeToShow();
            // 探针ip 简写
            sysDialConfig.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
            // 目标 ip 简写
            sysDialConfig.setDestIp(IpVerify.getShortIPv6(sysDialConfig.getDestIp()));
            Integer orgId = sysDialConfig.getOrgId();
            if (orgId == null) {
                orgId = user.getOrgId();
            }
            List<Integer> orgIds = new ArrayList<>();
            try {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId == null ? user.getOrgId() : orgId, user);
            } catch (Exception ex) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
            }
            if (!orgIds.contains(orgId)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.PETCOI"));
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

            //验证端口范围
            Result<?> resultPort = sysDialConfigService.validationPort(ProbeTaskTypeEnum.MANUAL_TEST.code(), sysDialConfig.getConfigType(), sysDialConfig.getSourcePort(), sysDialConfig.getDestPort());
            if (resultPort.getCode() != MessageEnum.SUCCESS.code()) {
                return resultPort;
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
            //当存在上一联设备类型IP时需要验证平台以上联IP为目标节点创建任务；（注意：同采集器下，该上联IP与目标IP和探针下其它所有任务经过的节点不重复时才创建任务）
            Result<?> resultDestIpPassNode = sysDialConfigService.validationDestIpPassNode(sysDialConfig);
            if (resultDestIpPassNode.getCode() != MessageEnum.SUCCESS.code()) {
                return new Result<>(MessageEnum.FAIL, resultDestIpPassNode.getMsg());
            }
            //判断分组是否被删除
            boolean isDelGroup = sysDialConfigService.isDelGroup(sysDialConfig.getGroupIds());
            if (isDelGroup) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCGI"));
            }
            sysDialConfig.setDestIpType(1);
            sysDialConfig.setTaskType(ProbeTaskTypeEnum.MANUAL_TEST.code());
            sysDialConfig.setUpdateTs(new Date());
            sysDialConfig.setSurgeAlarm(sysDialConfig.getSurgeAlarm() == null ? 0 : sysDialConfig.getSurgeAlarm());
            String taskCode = sysDialConfigService.setTaskCode(sysDialConfig.getConfigType(), sysDialConfig.getRoutePath());
            sysDialConfig.setTaskNum(taskCode);
            sysDialConfig.setCreatorId(user.getId());
//        	sysDialConfig.setGetherCode(sysGether.getCode());
            if (StringUtils.isNotEmpty(sysDialConfig.getRespondIp())) {
                String[] arr = sysDialConfig.getRespondIp().split(",");
                if (arr.length > FIGURE_10) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TMNORISI1"));
                }
                String taskNum = sysDialConfigService.findpathByRespondIp(arr, sysDialConfig.getSourceIp());
                if (taskNum != null) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TRIAEA") + taskNum + localeMessage.getMessage("probeTask.RIICIT"));
                }
            }
            /*源ip和目标ip不能相同*/
            if (StringUtils.isNotBlank(sysDialConfig.getSourceIp()) && StringUtils.isNotBlank(sysDialConfig.getDestIp())) {
                if (sysDialConfig.getSourceIp().equals(sysDialConfig.getDestIp())) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.SOURCEIPDIFFERENTTARGETIP"));
                }
            }
            sysDialConfigService.save(sysDialConfig);
            return new Result<>(MessageEnum.SUCCESS, sysDialConfig);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("addDialConfig  Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/findRouteBarChartByTaskId")
    public Result<?> findRouteBarChartByTaskId(HttpServletRequest request, SysDialConfigQuery sysDialConfigQuery) {

        try {
            List<RouteBarChart> routeBarCharts = sysDialConfigService.findRouteBarChartByTaskId(sysDialConfigQuery);
            return new Result<>(MessageEnum.SUCCESS, routeBarCharts);
        } catch (Exception e) {
            logger.error("getGroupIds Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/findDestIpToMac")
    public Result<?> findDestIpToMac(HttpServletRequest request,
                                     @RequestParam(required = false) String mac,
                                     @RequestParam(required = false) Integer id,
                                     @RequestParam(required = false) String getherCode) {

        try {
            List<SysDialConfigDynamicIpVO> datas = sysDialConfigService.findDestIpToMac(mac, getherCode, id);
            return new Result<>(MessageEnum.SUCCESS, datas);
        } catch (Exception e) {
            logger.error("getGroupIds Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
