package com.wdkj.plugs.probetask.service.impl;

import cn.hutool.core.collection.ListUtil;
import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.PageUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.*;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.DashboardTaskQuery;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.po.route.DialTaskTimePo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.DialConfigImportData;
import com.wdkj.plugs.model.to.SysDialConfigExcelHandleResult;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.probetask.dao.BizIPRPortMappper;
import com.wdkj.plugs.probetask.dao.OperatorMessageMapper;
import com.wdkj.plugs.probetask.dao.SysDialConfigMapper;
import com.wdkj.plugs.probetask.service.*;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.enu.sort.ProbeSortFieldEnum;
import com.wdkj.plugs.utils.enu.wifi.ValidMessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.interceptor.TransactionAspectSupport;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestTemplate;

import java.io.InputStream;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Predicate;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

@Service
public class SysDialConfigServiceImpl implements SysDialConfigService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(SysDialConfigServiceImpl.class);
    @Autowired
    private SysDialConfigMapper sysDialConfigMapper;
    @Autowired
    private RestTemplate restTemplate;
    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private OperatorMessageService operatorMessageService;

    @Autowired
    private OperatorMessageMapper operatorMessageMapper;

    @Resource
    private ISysDialConfigImportExcelServiceAdapter sysDialConfigImportExcelServiceAdapter;

    @Resource
    private ISysDialConfigImportExcelAddGroupService sysDialConfigImportExcelAddGroupService;

    @Resource
    private SysDialConfigService sysDialConfigService;
    @Resource
    private BizIPRPortMappper bizIPRPortMappper;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Resource
    private ISysDialConfigDestIpNameServer sysDialConfigDestIpNameServer;


    @Autowired
    private TrendRestTemplateTaskApi trendRestTemplateApi;

    @Value(value = "${anpm.limitmax.packetnumtotal:30000}")
    private Integer limitMaxPacketNumTotalInt;

    @Resource
    private ISysDialConfigEditOrgRecordService sysDialConfigEditOrgRecordService;

    @Autowired
    private SysDialConfigDeleteEventServerImpl sysDialConfigDeleteEventServer;

    @Override
    public MyPage<VSysDialConfigVo> selectTaskStrategyList(SysDialConfigQuery sysDialConfigQuery, User user) {
        String fieldName = "", sort = "";
        Integer pageNo = sysDialConfigQuery.getPageNo();
        Integer pageSize = sysDialConfigQuery.getPageSize();
        //如果不传递排序字段，默认为update_ts
        if (!SortFieldVerifyUtils.contrast(ProbeSortFieldEnum.getList(), sysDialConfigQuery.getFieldName(), sysDialConfigQuery.getOrderBy())) {
            sysDialConfigQuery.setFieldName("update_ts");
            sysDialConfigQuery.setOrderBy("desc");
        } else {
            // 放到了数据库里面排序了。
//            if (Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), sysDialConfigQuery.getFieldName())) {
//                fieldName = sysDialConfigQuery.getFieldName();
//                sort = sysDialConfigQuery.getOrderBy();
//                // 查询所有的数据出来
//                sysDialConfigQuery.setPageNo(1);
//                sysDialConfigQuery.setPageSize(100000);
//            }
        }
        // 关键字查询
        String source = sysDialConfigQuery.getSource();
        if (StringUtils.isNotBlank(source)) {
            sysDialConfigQuery.setSource(null);
            // 查询所有的数据出来
            sysDialConfigQuery.setPageNo(1);
            sysDialConfigQuery.setPageSize(100000);
        }
        long start = System.currentTimeMillis();
        MyPage<VSysDialConfigVo> myPage = this.selectList(user, sysDialConfigQuery, sysDialConfigQuery.getPageNo(), sysDialConfigQuery.getPageSize());
        List<VSysDialConfigVo> recordList = (List<VSysDialConfigVo>) myPage.getRecords();
        logger.info("拨测任务查询耗时:{}", (System.currentTimeMillis() - start));
        Map<String, VSysGetherVo> gethersDataMap = new LinkedHashMap<>();
        Map<Integer, String> dialTaskTime = new LinkedHashMap<>();
        List<CodeTable> dialTaskErrorInfo = new LinkedList<>();
        Map<Integer, String> orgNameMap = new LinkedHashMap<>();
        Map<Integer, String> groupNameMap = new LinkedHashMap<>();

        if (!CollectionUtils.isEmpty(recordList)) {

            List<Integer> ids = recordList.stream().map(VSysDialConfigVo::getId).collect(Collectors.toList());
            List<String> getherCodes = recordList.stream().filter(conf -> null != conf.getGetherCode()).map(VSysDialConfigVo::getGetherCode).distinct().collect(Collectors.toList());
            List<Integer> orgIds = recordList.stream().filter(conf -> null != conf.getOrgId()).map(VSysDialConfigVo::getOrgId).distinct().collect(Collectors.toList());

            // 异步执行
            //查询目标名称信息
            Map<Integer, String> destIpNameDataMap = new LinkedHashMap<>();
            CompletableFuture<Map<Integer, String>> destIpNameDataMapFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                Map<Integer, String> dbDestIpNameDataMap = this.queryDialConfigVoDestIpName(ids);
                logger.info("拨测任务-queryDialConfigVoDestIpName-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(dbDestIpNameDataMap)) {
                    return dbDestIpNameDataMap;
                }
                return Collections.emptyMap();
            });
            //查询作业周期信息
            CompletableFuture<Map<Integer, String>> dialTaskTimeFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                List<DialTaskTimePo> dateTimes = Lists.newArrayList();
                if (ids.size() >= FIGURE_1000) {
                    dateTimes = this.getDateTimes(null);
                } else {
                    dateTimes = this.getDateTimes(ids);
                }
                logger.info("拨测任务-getDateTimes-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(dateTimes)) {
                    return dateTimes.stream().collect(Collectors.toMap(DialTaskTimePo::getTaskId, DialTaskTimePo::getTime));
                }
                return Collections.emptyMap();
            });
            //查询采集器信息
            CompletableFuture<Map<String, VSysGetherVo>> gethersDataMapFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                List<VSysGetherVo> gethers = this.getGethers(getherCodes);
                logger.info("拨测任务-getGethers-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(gethers)) {
                    return gethers.stream().collect(Collectors.toMap(VSysGetherVo::getCode, vSysGetherVo -> vSysGetherVo));
                }
                return Collections.emptyMap();
            });

            //查询组织机构名称信息
            CompletableFuture<Map<Integer, String>> orgNameMapFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                List<OrgVo> orgVos = this.findSysOrgByOrgIds(orgIds);
                logger.info("拨测任务-findSysOrgByOrgIds-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(orgVos)) {
                    return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
                }

                return Collections.emptyMap();
            });

            //查询任务错误提示信息
            CompletableFuture<List<CodeTable>> dialTaskErrorInfoFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                List<CodeTable> dialTaskErrorInfos = this.getCodeTableListByParentType("DIAL_TASK_ERROR_INFO");
                logger.info("拨测任务-getCodeTableListByParentType-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(dialTaskErrorInfos)) {
                    return dialTaskErrorInfos;
                }

                return Collections.emptyList();
            });
            //查询分组信息
            CompletableFuture<Map<Integer, String>> groupNameMapFuture = CompletableFuture.supplyAsync(() -> {
                long start2 = System.currentTimeMillis();
                List<Group> groupList = sysDialConfigMapper.queryGroups();
                logger.info("拨测任务-queryGroups-查询耗时:{}", (System.currentTimeMillis() - start2));
                if (!CollectionUtils.isEmpty(groupList)) {
                    return groupList.stream().collect(Collectors.toMap(Group::getId, Group::getName));
                }

                return Collections.emptyMap();
            });
            // 等待查询完成
            CompletableFuture.allOf(destIpNameDataMapFuture, dialTaskTimeFuture, gethersDataMapFuture, orgNameMapFuture, dialTaskErrorInfoFuture, groupNameMapFuture).join();
            try {
                destIpNameDataMap = destIpNameDataMapFuture.get();
                dialTaskTime = dialTaskTimeFuture.get();
                gethersDataMap = gethersDataMapFuture.get();
                orgNameMap = orgNameMapFuture.get();
                dialTaskErrorInfo = dialTaskErrorInfoFuture.get();
                groupNameMap = groupNameMapFuture.get();
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }
            //根据目标名称过滤
            Map<Integer, String> finalDestIpNameDataMap = destIpNameDataMap;
            long start2 = System.currentTimeMillis();
            recordList = recordList.stream().filter(sysDialConfigVo -> {
                sysDialConfigVo.setDestIpName(finalDestIpNameDataMap.getOrDefault(sysDialConfigVo.getId(), ""));
                return true;
            }).filter(sysDialConfigVo -> {
                if (StringUtils.isBlank(source)) {
                    return true;
                }
                return com.wdkj.plugs.utils.string.StringUtils.matchKeyWord(source,
                        sysDialConfigVo.getShowSourceIp(), sysDialConfigVo.getShowDestIp(), sysDialConfigVo.getDestMac(),
                        sysDialConfigVo.getTaskNum(), sysDialConfigVo.getDestIpName(), sysDialConfigVo.getRoutePath());
            }).collect(Collectors.toList());

            logger.info("拨测任务-recordList-查询耗时:{}", (System.currentTimeMillis() - start2));
        }

        for (VSysDialConfigVo sysDialConfigVo : recordList) {
            // 转换成用户输入的值
            sysDialConfigVo.copyAttribute();
            sysDialConfigVo.setTimeList(dialTaskTime.getOrDefault(sysDialConfigVo.getId(), null));
            sysDialConfigVo.setOrgName(orgNameMap.getOrDefault(sysDialConfigVo.getOrgId(), null));
            String lastUpdateTs = sysDialConfigVo.getUpdateTs();//获取拨测任务更新时间
            if (StringUtils.isNotBlank(sysDialConfigVo.getLastReportTs())) {
                sysDialConfigVo.setUpdateTs(sysDialConfigVo.getLastReportTs());
            } else {
                sysDialConfigVo.setUpdateTs("--");
            }
            //设置分组信息
            sysDialConfigVo.setGroupIds(null);
            sysDialConfigVo.setGroupNames("--");
            if (StringUtils.isNotBlank(sysDialConfigVo.getGroupIdsStr())) {
                List<Integer> validGroupIds = Arrays.stream(sysDialConfigVo.getGroupIdsStr().split(",")).map(String::trim).
                        filter(StringUtils::isNotBlank).map(Integer::parseInt).filter(groupNameMap::containsKey).collect(Collectors.toList());
                // 如果有有效的组ID，则更新配置
                if (!validGroupIds.isEmpty()) {
                    sysDialConfigVo.setGroupIds(validGroupIds);
                    // 获取对应的组名称
                    String groupNames = validGroupIds.stream().map(groupNameMap::get).collect(Collectors.joining(","));
                    sysDialConfigVo.setGroupNames(groupNames);
                }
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
            //如果任务是暂停状态，不需要添加异常信息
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
                sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.TTODINTAMTIAMBSTDT"));
            } else if (gether != null && gether.getStatus() == 2) {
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
                }
                // 允许最晚上报时间
                LocalDateTime lastTime = LocalDateTime.now().minusSeconds(outSecond);
                Long lastUpdateTsStamp = StringUtils.isNotBlank(lastUpdateTs) && !("--").equals(lastUpdateTs) ? DateUtil.dateToStampTwo(lastUpdateTs) : 0L;
                Long lastActiveTsStamp = StringUtils.isNotBlank(updateTs) && !("--").equals(updateTs) ? DateUtil.dateToStampTwo(updateTs) : 0L;
                if (compareTime != null && compareTime.isBefore(lastTime) && lastUpdateTsStamp < lastActiveTsStamp) {
                    sysDialConfigVo.setErrorInfo(localeMessage.getMessage("probeTask.NDRFMTP").replace("{}", String.valueOf(cycles)));
                }
            }
        }
        if (StringUtils.isNotBlank(source)) {
            // Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), fieldName) ||
            // 放到了数据库里面排序了。
//            if (Objects.equals(ProbeSortFieldEnum.URLNUM.lable(), fieldName)) {
//                if (ASC.equals(sort)) {
//                    recordList = recordList.stream().sorted(Comparator.comparing(VSysDialConfigVo::getUrlNum, Comparator.nullsLast(Long::compareTo))).collect(Collectors.toList());
//                } else {
//                    recordList = recordList.stream().sorted(Comparator.comparing(VSysDialConfigVo::getUrlNum, Comparator.nullsFirst(Long::compareTo)).reversed()).collect(Collectors.toList());
//                }
//            }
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
        return myPage;
    }

    @Override
    public MyPage<VSysDialConfigVo> selectAllPage(User user, SysDialConfigQuery sysDialConfigQuery, Integer pageNo, Integer pageSize) {
        if (sysDialConfigQuery.getFieldName() != null) {
            if (BaseConstant.UPDATE_TS.equals(sysDialConfigQuery.getFieldName())) {
                sysDialConfigQuery.setFieldName("sdc.update_ts");
            }
            if (BaseConstant.URL_NUM.equals(sysDialConfigQuery.getFieldName())) {
                sysDialConfigQuery.setFieldName("urlNum");
            }
        }
        MyPage<VSysDialConfigVo> myPage = new MyPage<VSysDialConfigVo>();
        myPage.setSize(pageSize);
        myPage.setCurrent(pageNo);

        Integer userId = null;
        List<Integer> orgIds = new LinkedList<>();
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                userId = user.getId();
            }
        }
        Integer count = sysDialConfigMapper.selectListCount(userId, orgIds, sysDialConfigQuery);
        if (count <= 0) {
            return myPage;
        }
        int pageLength = 100;
        int totalPage = PageUtil.totalPage(count, pageLength);
        List<VSysDialConfigVo> vSysDialConfigVos = new LinkedList<>();
        for (int pageIndex = 1; pageIndex <= totalPage; pageIndex++) {
            PageList<VSysDialConfigVo> dialConfiAll = sysDialConfigMapper.selectList(userId, orgIds, sysDialConfigQuery, (pageIndex - 1) * pageLength, pageLength);
            if (!CollectionUtils.isEmpty(dialConfiAll)) {
                vSysDialConfigVos.addAll(dialConfiAll);
            }
        }
        myPage.setTotal(count);
        myPage.setPages(count % pageSize != 0 ? (count / pageSize) + 1 : count / pageSize);
        myPage.setRecords(vSysDialConfigVos);
        return myPage;
    }

    @Override
    public MyPage<VSysDialConfigVo> selectList(User user, SysDialConfigQuery sysDialConfigQuery, Integer pageNo, Integer pageSize) {
        if (sysDialConfigQuery.getFieldName() != null) {
            if (BaseConstant.UPDATE_TS.equals(sysDialConfigQuery.getFieldName())) {
                sysDialConfigQuery.setFieldName("sdc.update_ts");
            }
            if (BaseConstant.URL_NUM.equals(sysDialConfigQuery.getFieldName())) {
                sysDialConfigQuery.setFieldName("urlNum");
            }
        }
        //查询任务总数
        MyPage<VSysDialConfigVo> myPage = new MyPage<VSysDialConfigVo>();
        myPage.setSize(pageSize);
        myPage.setCurrent(pageNo);
//        测试  查询监测状态
        List<Integer> orgIdList = new LinkedList<>();
        List<VSysDialConfigVo> pageList = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            Integer count = sysDialConfigMapper.selectListNum(null, null, sysDialConfigQuery, null, null);
            if (count != null) {
                myPage.setTotal(count);
                myPage.setPages(count % pageSize != 0 ? (count / pageSize) + 1 : count / pageSize);
                pageList = sysDialConfigMapper.selectList(null, null, sysDialConfigQuery, (pageNo - 1) * pageSize, pageSize);
                myPage.setRecords(pageList);
            }
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIdList.addAll(user.getOrg().getChildrenIds());
                Integer count = sysDialConfigMapper.selectListNum(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, null, null);
                if (count != null) {
                    myPage.setTotal(count);
                    myPage.setPages(count % pageSize != 0 ? (count / pageSize) + 1 : count / pageSize);
                    pageList = sysDialConfigMapper.selectList(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, (pageNo - 1) * pageSize, pageSize);
                    myPage.setRecords(pageList);
                }
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIdList.addAll(user.getOrg().getChildrenIds());
                Integer count = sysDialConfigMapper.selectListNum(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, null, null);
                if (count != null) {
                    myPage.setTotal(count);
                    myPage.setPages(count % pageSize != 0 ? (count / pageSize) + 1 : count / pageSize);
                    pageList = sysDialConfigMapper.selectList(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, (pageNo - 1) * pageSize, pageSize);
                    myPage.setRecords(pageList);
                }
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                Integer count = sysDialConfigMapper.selectListNum(user.getId(), null, sysDialConfigQuery, null, null);
                if (count != null) {
                    myPage.setTotal(count);
                    myPage.setPages(count % pageSize != 0 ? (count / pageSize) + 1 : count / pageSize);
                    pageList = sysDialConfigMapper.selectList(user.getId(), null, sysDialConfigQuery, (pageNo - 1) * pageSize, pageSize);
                    myPage.setRecords(pageList);
                }
            }
        }
        if (!CollectionUtils.isEmpty(orgIdList)) {
            sysDialConfigQuery.setOrgIdList(orgIdList);
        }
        return myPage;
    }

    @Override
    public List<VDashboardTaskVo> data(List<Integer> orgIds) {
        long start = System.currentTimeMillis();
        List<VDashboardTaskVo> vDashboardTaskVoPage = sysDialConfigMapper.data(orgIds);
        vDashboardTaskVoPage.forEach(vDashboardTaskVo -> {
            // 替换用户输入的值
            vDashboardTaskVo.copyAttribute();
        });
        logger.info("路径拓扑信息查询耗时=" + (System.currentTimeMillis() - start));
        return vDashboardTaskVoPage;
    }

    @Override
    public PageList<VDashboardTaskVo> dashboardTaskList(User user, DashboardTaskQuery dashboardTaskQuery) {
        PageBounds pageBounds = new PageBounds(dashboardTaskQuery.getPageNo(), dashboardTaskQuery.getPageSize());
        List<Integer> orgIds = new ArrayList<>();
        Integer userId = null;
        if (null != dashboardTaskQuery.getOrgId()) {
            List<Integer> childrenOrgAndDepartOrgIds = orgQueryService.findChildrenOrgAndDepartById(dashboardTaskQuery.getOrgId(), user);
            if (null != childrenOrgAndDepartOrgIds && childrenOrgAndDepartOrgIds.size() > 0) {
                orgIds.addAll(childrenOrgAndDepartOrgIds);
            }
        } else {
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    userId = user.getId();
                }
            }
        }
        long start = System.currentTimeMillis();
        PageList<VDashboardTaskVo> vDashboardTaskVoPage = sysDialConfigMapper.dashboardTaskList(userId, orgIds, dashboardTaskQuery, pageBounds);
        logger.info("路径拓扑信息查询耗时=" + (System.currentTimeMillis() - start));
        return vDashboardTaskVoPage;
        /*return sysDialConfigMapper.dashboardTaskList(userId, orgIds, dashboardTaskQuery, pageBounds);*/
    }

    @Override
    public Map<String, Object> selectChildrenTaskStrategyCount(Integer parentId) {
        return sysDialConfigMapper.selectChildrenTaskStrategyCount(parentId);
    }

    @Override
    public List<Map<String, Object>> selectChildrenTaskStrategyCountList(List<Integer> ids) {
        return sysDialConfigMapper.selectChildrenTaskStrategyCountList(ids);
    }

    @Override
    public List<VSysGetherVo> getGetherList(List<Integer> orgIds, Integer type) {
        return sysDialConfigMapper.getGetherList(orgIds, type);
    }

    @Override
    public VSysGetherVo getGethers(List<Integer> orgIds, String getherCode, String sourceIp) {
        return sysDialConfigMapper.getGethers(orgIds, getherCode, sourceIp);
    }

    @Override
    public List<VSysGetherVo> getGethers(List<String> getherCodeAll) {
        return sysDialConfigMapper.getherCodeAll(getherCodeAll);
    }

    @Override
    public VSysGetherVo getGethersByGetherCode(String getherCode) {
        return sysDialConfigMapper.getGethersByGetherCode(getherCode);
    }

    @Override
    public VSysGetherVo getGethersBySourceIp(String sourceIp, Integer orgId) {
        return sysDialConfigMapper.getGethersBySourceIp(sourceIp, orgId);
    }


    public List<OrgVo> findSysOrgByOrgIds(List<Integer> orgIds) {
        return sysDialConfigMapper.findSysOrgByOrgIds(orgIds);
    }

    @Override
    public Integer queryDialConfigAssociatedSpecial(List<Integer> ids) {
        return sysDialConfigMapper.queryDialConfigAssociatedSpecial(ids);
    }

    @Override
    public SysDialConfig getDialConfigBySelective(SysDialConfig sysDialConfig) {
        //探针+探针端口+拨测类型（UDP、TCP）+目标（IP/MAC（如果IP、mac同时存在，取mac））+目标端口；
//        探针+拨测类型（ping)+目标（IP/MAC（如果IP、mac同时存在，取mac））
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        // 增加机构条件限制
//        sysDialConfigQuery.setOrgId(sysDialConfig.getOrgId());
        sysDialConfigQuery.setParentId(StatusEnum.STATUS0.code());
        sysDialConfigQuery.setIsPaisheng(String.valueOf(StatusEnum.STATUS0.code()));
        sysDialConfigQuery.setConfigType(sysDialConfig.getConfigType());
        sysDialConfigQuery.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
        sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfig.handleNatDestIp()));
        if (Objects.nonNull(sysDialConfig.getSourcePort())) {
            sysDialConfigQuery.setSourcePort(sysDialConfig.getSourcePort());
        }
        if (Objects.nonNull(sysDialConfig.getDestPort())) {
            sysDialConfigQuery.setDestPort(sysDialConfig.getDestPort());
        }
        if (StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        return sysDialConfigMapper.selectBySelective(sysDialConfigQuery);
    }

    @Override
    public List<VChildrenSysDialConfigVo> selectChildrenTaskStrategyList(SysDialConfigQuery sysDialConfigQuery) {
        return sysDialConfigMapper.selectChildrenTaskStrategyList(sysDialConfigQuery);
    }

    @Override
    public List<VChildrenSysDialConfigVo> selectChildrenTaskByparIds(List<Integer> parids) {
        return sysDialConfigMapper.selectChildrenTaskByparIds(parids);
    }

    @Override
    public List<VChildrenSysDialConfigVo> getLinkListByTaskId(Integer pid) {
        return sysDialConfigMapper.getLinkListByTaskId(pid);
    }

    @Override
    public List<Integer> getDeviceTypeByDestType(Integer destType) {
        return sysDialConfigMapper.getDeviceTypeByDestType(destType);
    }

    @Override
    public List<SysDialConfigDynamicIpVO> findDestIpToMac(String mac, String getherCode, Integer taskId) {
        SysDialConfig config = null;
        if (Objects.nonNull(taskId)) {
            // 编辑的时候，如果查询的ip为空 ， 就会会显任务的目标IP回来。
            config = sysDialConfigMapper.selectByPrimaryKey(taskId);
        }
        List<SysDialConfigDynamicIpVO> destIpToMac = sysDialConfigMapper.findDestIpToMac(mac, getherCode);
        if (CollectionUtils.isEmpty(destIpToMac)) {
            // 编辑的时候，如果查询的ip为空 ， 就会会显任务的目标IP回来。
            if (Objects.nonNull(config)) {
                SysDialConfigDynamicIpVO dynamicIpVO = new SysDialConfigDynamicIpVO();
                dynamicIpVO.setDestIp(config.getDestIp());
                dynamicIpVO.setMac(mac);
                dynamicIpVO.setId(FIGURE_INVALID);
                return Lists.newArrayList(dynamicIpVO);
            }
            return Collections.EMPTY_LIST;
        }
        Map<String, SysDialConfigDynamicIpVO> dataMap = new HashMap<>();
        destIpToMac.forEach(sysDialConfigDynamicIpVO -> {
            if (!IpVerify.isLocalPrivateIpv6(sysDialConfigDynamicIpVO.getDestIp())) {
                dataMap.put(sysDialConfigDynamicIpVO.getDestIp(), sysDialConfigDynamicIpVO);
            }
        });
        String destIp = Objects.isNull(config) ? "" : config.getDestIp();
        // 如果查询出来，没得拨测任务的IP，就够短拼接一个IP
        // 这种情况针对于 nat 的任务类型。
        SysDialConfigDynamicIpVO taskDestIpVo = dataMap.getOrDefault(destIp, null);
        if (Objects.isNull(taskDestIpVo)) {
            SysDialConfigDynamicIpVO dynamicIpVO = new SysDialConfigDynamicIpVO();
            dynamicIpVO.setDestIp(destIp);
            dynamicIpVO.setMac(mac);
            dynamicIpVO.setId(FIGURE_INVALID);
            dataMap.put(destIp, dynamicIpVO);
        }

        return Lists.newArrayList(dataMap.values());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<?> updateStatus(String ids, Integer startState, Integer count) {
        String[] array = ids.split(",");
        if (count == null) {
            count = 0;
        }
        try {
            List<Integer> idsInt = Arrays.stream(array).map(Integer::parseInt).collect(Collectors.toList());
            // 分批查询
            List<List<Integer>> taskIdsList = Lists.partition(idsInt, FIGURE_2000);
            List<SysDialConfig> sysDialConfigs = new LinkedList<>();
            taskIdsList.forEach(idAll -> {
                List<SysDialConfig> sysDialConfigTemp = sysDialConfigMapper.findUpdateSysDialConfigByIds(idAll);
                if (!CollectionUtils.isEmpty(sysDialConfigTemp)) {
                    sysDialConfigs.addAll(sysDialConfigTemp);
                }
            });

//            List<SysDialConfig> sysDialConfigs = sysDialConfigMapper.findUpdateSysDialConfigByIds(idsInt);
            Map<Integer, SysDialConfig> sysDialConfigMap = sysDialConfigs.stream().collect(Collectors.toMap(SysDialConfig::getId, config -> config));
            List<SysDialConfig> batchUpdateSysDialConfigs = new ArrayList<>();
            List<SpecialProbeState> batchUpdateSpecialProbeStates = new ArrayList<>();
            for (String id : array) {
                SysDialConfig sysDialConfig = new SysDialConfig();
                sysDialConfig.setId(Integer.parseInt(id));
                /*SysDialConfig byIds = sysDialConfigMapper.getById(Integer.parseInt(id));*/
                SysDialConfig byId = sysDialConfigMap.getOrDefault(Integer.parseInt(id), null);
                if (startState == 1) {
                    // 果更新为启动时，动态ip任务没有匹配  则更新未匹配状态
                    if (byId.getDynamicIp() == 1 && (StringUtils.isBlank(byId.getDestIp()) || StringUtils.isBlank(byId.getDestMac()))) {
                        sysDialConfig.setStartState(3);
                    } else {
                        sysDialConfig.setStartState(startState);
                    }
                } else {
                    sysDialConfig.setStartState(startState);
                }
                sysDialConfig.setUpdateTs(new Date());
                sysDialConfig.setPauseTs(DateUtil.getTs());
//                sysDialConfigMapper.updateByPrimaryKeySelective(sysDialConfig);
                batchUpdateSysDialConfigs.add(sysDialConfig);
                //专线状态
                int state;
                //如果关联了拨测则拨测任务状态同时修改
                //当拨测任务暂停时(startState == 0),专线状态 0:未关联，1：已启用，2：已暂停，3：删除中
                if (startState == 0) {
                    state = 2;
                } else {
                    state = startState;
                }
                SpecialProbeState specialProbeState = new SpecialProbeState();
                specialProbeState.setId(Integer.parseInt(id));
                specialProbeState.setStartState(state);
                batchUpdateSpecialProbeStates.add(specialProbeState);
                /*sysDialConfigMapper.updateSpecialProbeState(state, Integer.parseInt(id));*/
            }
            if (!CollectionUtils.isEmpty(batchUpdateSysDialConfigs)) {
                sysDialConfigMapper.batchUpdateByPrimaryKeySelective(batchUpdateSysDialConfigs);
            }
            if (!CollectionUtils.isEmpty(batchUpdateSpecialProbeStates)) {
                sysDialConfigMapper.batchUpdateSpecialProbeState(batchUpdateSpecialProbeStates);
            }
        } catch (Exception e) {
            count++;
            logger.error("拨测删除失败：" + e.toString());
            //手工回滚异常
            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
            logger.error("拨测删除失败,开始第" + count + "次补偿重试");
            if (count < FIGURE_3) {
                sysDialConfigService.updateStatus(ids, startState, count);
            } else {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.OFPTA"));
            }
        }
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_dial_config", "task_num", "id", ids));
        return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public List<SysDialConfig> ipValidation(SysDialConfigQuery sysDialConfigQuery) throws Exception {
        sysDialConfigQuery.setParentId(0);
        sysDialConfigQuery.setConfigType(8);
        sysDialConfigQuery.setRoutePath("%-" + sysDialConfigQuery.getRoutePath() + "-%-%");
        List<SysDialConfig> list = sysDialConfigMapper.getListBy(sysDialConfigQuery);
        String str = ipSectionCheck(sysDialConfigQuery.getDestIp(), list);
        if (str != null) {
            throw new Exception(str);
        }
        return list;
    }

    public String ipSectionCheck(String dest_ip, List<SysDialConfig> list) {
        if (dest_ip == null) {
            return null;
        }
        String[] ipSections = dest_ip.split("\\+");
        for (String ipSection : ipSections) {
            IPPoolUtil netsVo = IPPoolUtil.getEndIP(ipSection);
            long startVo = IPPoolUtil.ip2int(netsVo.getStartIP());
            long endVo = IPPoolUtil.ip2int(netsVo.getEndIP());
            for (SysDialConfig sysDialConfig : list) {
                String[] arr = sysDialConfig.getDestIp().split("\\+");
                for (String str : arr) {
                    IPPoolUtil nets = IPPoolUtil.getEndIP(str);
                    long start = IPPoolUtil.ip2int(nets.getStartIP());
                    long end = IPPoolUtil.ip2int(nets.getEndIP());
                    if (!(startVo > end || endVo < start))
                        return localeMessage.getMessage("probeTask.DuplicateIP") + ipSection;
                }
            }
        }
        return null;
    }

    //根据不同拨测类型，判断端口是否设置值
    @Override
    public SysDialConfig setRandomPort(SysDialConfig sysDialConfig) {
        if (sysDialConfig.getConfigType() == ConfigTypeEnum.ICMP_PING.code()) {//ICMP Ping
            sysDialConfig.setSourcePort(2);
            sysDialConfig.setDestPort(60000);
//            sysDialConfig.setDestPort(random(33434, 33768));
        } else if (sysDialConfig.getConfigType() == ConfigTypeEnum.UDP_TRACE_4.code()) {//UDP Trace
            if (sysDialConfig.getSourcePort() == null) {
                sysDialConfig.setSourcePort(random(20000, 60000));
            }
            if (sysDialConfig.getDestPort() == null) {
                sysDialConfig.setDestPort(random(20, 60000));
            }

        } else if (sysDialConfig.getConfigType() == ConfigTypeEnum.ICMP_TRACE.code()) {//ICMP Trace
            sysDialConfig.setSourcePort(5);
            sysDialConfig.setDestPort(60000);
        } else if (sysDialConfig.getConfigType() == ConfigTypeEnum.TCP_TRACE_7.code()) {//TCP Trace
            if (sysDialConfig.getSourcePort() == null) {
                sysDialConfig.setSourcePort(random(20000, 60000));
            }

            if (sysDialConfig.getDestPort() == null) {
                sysDialConfig.setDestPort(random(20, 60000));
            }

        } else if (sysDialConfig.getConfigType() == ConfigTypeEnum.PING.code()) {
            String[] arr = sysDialConfig.getRoutePath().split("-");
            if (BaseConstant.STRING_1.equals(arr[1])) {//UDP Ping
                if (sysDialConfig.getSourcePort() == null) {
                    sysDialConfig.setSourcePort(random(20, 60000));
                }

                if (sysDialConfig.getDestPort() == null) {
                    sysDialConfig.setDestPort(random(33434, 33768));
                }

            } else if (BaseConstant.STRING_2.equals(arr[1])) {//ICMP Ping
                sysDialConfig.setSourcePort(3);
                sysDialConfig.setDestPort(60000);
//                    sysDialConfig.setDestPort(random(33434, 33768));
            } else if (STRING_3.equals(arr[1])) {//TCP Ping
                if (sysDialConfig.getSourcePort() == null) {
                    sysDialConfig.setSourcePort(random(20, 60000));
                }
                if (sysDialConfig.getDestPort() == null) {
                    sysDialConfig.setDestPort(random(20, 60000));
                }

            }
        }
        return sysDialConfig;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public Result<?> delete(String ids, Integer count) {
        LogContent data = new LogContent();
        data.setId(ids);
        data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_dial_config", "task_num", "id", ids));

        List<Integer> idList = ListUtils.StringToList(ids);
        //任务id写入待清除任务clean_task_excute表中
        sysDialConfigMapper.batchInsertCleanTaskExcute(idList, new Date());
        /***
         *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
         *  具体的删除逻辑请参见类：
         *  @see SysDialConfigDeleteEventServerImpl#handle(com.wdkj.plugs.probetask.service.impl.SysDialConfigDeleteEventServerImpl.SysDialConfigDeleteEvent)
         */
        sysDialConfigDeleteEventServer.delete(idList);

        return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }


//    @Transactional(rollbackFor = Exception.class)
//    @Override
//    public Result<?> delete(String ids, Integer count) {
//        LogContent data = new LogContent();
//        data.setId(ids);
//        data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_dial_config", "task_num", "id", ids));
//        String[] arr = ids.split(",");
//        if (count == null) {
//            count = 0;
//        }
//        try {
//            List<Integer> diaIdsList = Arrays.stream(arr).map(Integer::parseInt).collect(Collectors.toList());
//            // 分批查询
//            List<List<Integer>> taskIdAll = Lists.partition(diaIdsList, FIGURE_1000);
//            List<SysDialConfig> sysDialConfigs = new LinkedList<>();
//            taskIdAll.forEach(idAll -> {
//                List<SysDialConfig> sysDialConfigTemp = sysDialConfigMapper.findSysDialConfigByIds(idAll);
//                if (!CollectionUtils.isEmpty(sysDialConfigTemp)) {
//                    sysDialConfigs.addAll(sysDialConfigTemp);
//                }
//            });
//            List<SysDialConfig> batchUpdatePaishengAndUpdateTs = new ArrayList<>();
//            List<SysDialConfig> batchUpdatePaisheng = new ArrayList<>();
//            List<Integer> batchUpdateIds = new ArrayList<>();
//            List<String> batchTaskNum = new ArrayList<>();
//            for (int i = 0; i < diaIdsList.size(); i++) {
//                SysDialConfig sysDialConfig = null;
//                for (SysDialConfig dia : sysDialConfigs) {
//                    if (diaIdsList.get(i).equals(dia.getId())) {
//                        sysDialConfig = dia;
//                        break;
//                    }
//                }
//                if (sysDialConfig == null) {
//                    continue;
//                }
//                sysDialConfig.setIsPaisheng("2");
//                sysDialConfig.setUpdateTs(new Date());
//                batchUpdatePaishengAndUpdateTs.add(sysDialConfig);
//                //查询子任务，更新子任务
////                SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
////                sysDialConfigQuery.setParentId(diaIdsList.get(i));
////                List<SysDialConfig> list = sysDialConfigMapper.getListBy(sysDialConfigQuery);
////                for (SysDialConfig sysDialConfig1 : list) {
////                    sysDialConfig1.setIsPaisheng("2");
////                    batchUpdatePaisheng.add(sysDialConfig1);
////                }
//                batchUpdateIds.add(diaIdsList.get(i));
//                //删除消息配置任务信息
//                List<Map<String, String>> taskIdsList = sysDialConfigMapper.getMsgConfigCon(arr[i]);
//                if (taskIdsList != null && taskIdsList.size() > 0) {
//                    for (Map<String, String> map : taskIdsList) {
//                        String taskIds = map.get("probeTaskIds");
//                        if (StringUtils.isNotBlank(taskIds)) {
//                            List<String> idsList = ListUtil.toList(taskIds.split(","));
//                            idsList.remove(arr[i]);
//                            String idStr = String.valueOf(map.get("id"));
//                            if (StringUtils.isNotBlank(idStr)) {
//                                if (CollectionUtils.isEmpty(idsList)) {
//                                    logger.error("删除任务，删除任务关联的消息推送数据 ， id：{}", idStr);
//                                    sysDialConfigMapper.deleteMsgConById(Integer.parseInt(idStr));
//                                } else {
//                                    sysDialConfigMapper.updateMsgConById(Integer.parseInt(idStr), StringUtils.join(idsList, ","));
//                                }
//                            }
//                        }
//                    }
//                }
//                //修改发现数据的检测任务关联
//                if (StringUtils.isNotBlank(sysDialConfig.getTaskNum())) {
//                    batchTaskNum.add(sysDialConfig.getTaskNum());
//                }
//            }
//            String nowTime = DateUtil.formatTime(new Date());
//            Long nowTimeStamp = DateUtil.dateToStampTwo(nowTime);
//            if (!CollectionUtils.isEmpty(batchUpdatePaishengAndUpdateTs)) {
//                sysDialConfigMapper.batchUpdatePaishengAndUpdateTs(batchUpdatePaishengAndUpdateTs, nowTimeStamp);
//            }
//            if (!CollectionUtils.isEmpty(batchUpdatePaisheng)) {
//                //更新子任务
//                sysDialConfigMapper.batchUpdatePaisheng(batchUpdatePaisheng, nowTimeStamp);
//            }
//            if (!CollectionUtils.isEmpty(batchUpdateIds)) {
//                //delete tasktime
//                sysDialConfigMapper.batchDeleteDialTaskTime(batchUpdateIds);
//                //删除分组关系
////                sysDialConfigMapper.batchDeleteSnmpGoupRelById(batchUpdateIds);
//                //删除专线匹配任务
//                sysDialConfigMapper.batchUpdateSpecialProbeTask(batchUpdateIds);
////                 删除任务关联目标名称表
////                sysDialConfigDestIpNameDao.deleteByTaskId(batchUpdateIds);
//                // 删除修改机构记录表
//                sysDialConfigEditOrgRecordService.deleteByTaskIds(batchUpdateIds);
//            }
//            if (!CollectionUtils.isEmpty(batchTaskNum)) {
//                //修改发现数据的检测任务关联
//                sysDialConfigMapper.batchUpdateNetDataDiscoverByTaskNum(batchTaskNum);
//            }
//            if (!CollectionUtils.isEmpty(diaIdsList)) {
//                //处理删除端对端拓扑数据
//                sysDialConfigMapper.batchUpdatePeertopeerTopologyByTaskIds(diaIdsList);
//                //删除物理拓扑线路信息
//                sysDialConfigMapper.batchDeleteDialTask(diaIdsList);
//                // 删除mysql链路质差相关任务的链路关联表
//                /*sysDialConfigMapper.deleteNodeRouteData(diaIdsList);
//                // 删除clickhouse链路质差相关任务
//                sysDialConfigClickMapper.deleteTaskDataCount(diaIdsList);*/
//                //任务id写入待清除任务clean_task_excute表中
//                sysDialConfigMapper.batchInsertCleanTaskExcute(diaIdsList, new Date());
//                List<OperatorMessage> operatorMessages = new LinkedList<>();
//                for (Integer diaId : diaIdsList) {
//                    OperatorMessage operatorMessage = operatorMessageService.saveDeleteMessage(diaId, 0);
//                    operatorMessages.add(operatorMessage);
//                }
//                operatorMessageMapper.batchInsertOperatorMessage(operatorMessages);
//                //删除仪表盘-监测目标任务
//                sysDialConfigMapper.batchDeleteDashboardComponentCoordinateByTaskIds(diaIdsList);
//                sysDialConfigMapper.batchDeleteDashboardMonitorTargetSpreadTaskByTaskIds(diaIdsList);
//            }
//        } catch (Exception e) {
//            count++;
//            logger.error("拨测删除失败：" + e.toString());
//            //手工回滚异常
//            TransactionAspectSupport.currentTransactionStatus().setRollbackOnly();
//            logger.error("拨测删除失败,开始第" + count + "次补偿重试");
//            if (count < FIGURE_3) {
//                sysDialConfigService.delete(ids, count);
//            } else {
//                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.OFPTA"));
//            }
//        }
//
//        return new Result<>(MessageEnum.SUCCESS, data, com.wdkj.plugs.core.enu.EventTypeEnum.EVENT_TYPE_SEVEN.code());
//    }

    /**
     * 高频拨测
     *
     * @param sysDialConfig
     * @return
     */
    @Override
    public List<SysDialConfig> validationTask(SysDialConfig sysDialConfig) {
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        sysDialConfigQuery.setParentId(StatusEnum.STATUS0.code());
        sysDialConfigQuery.setIsPaisheng(String.valueOf(StatusEnum.STATUS0.code()));
        // 使用简写查询
        sysDialConfigQuery.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
        sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfig.handleNatDestIp()));

        sysDialConfigQuery.setConfigType(sysDialConfig.getConfigType());
        sysDialConfigQuery.setOrgId(sysDialConfig.getOrgId());
        if (
                sysDialConfig.getConfigType() == ConfigTypeEnum.UDP_TRACE_4.code() ||
                        sysDialConfig.getConfigType() == ConfigTypeEnum.TCP_TRACE_7.code()
                        || sysDialConfig.getConfigType() == ConfigTypeEnum.PING.code()
                        || sysDialConfig.getConfigType() == ConfigTypeEnum.UDP_PING.code()) {//如果是手动拨测，要判断端口
            sysDialConfigQuery.setSourcePort(sysDialConfig.getSourcePort());
            sysDialConfigQuery.setDestPort(sysDialConfig.getDestPort());
        }
//        //如果是高频,调整参数核对五元组
        if (sysDialConfig.getConfigType() == ConfigTypeEnum.PING.code()) {
            String[] array = sysDialConfig.getRoutePath().split("-");
            if (array.length >= FIGURE_2) {
                sysDialConfigQuery.setRoutePath(array[1]);
            }
        }
        List<SysDialConfig> list = sysDialConfigMapper.getListBy(sysDialConfigQuery);
        return list;
    }

    /**
     * 普通拨测
     *
     * @param sysDialConfig
     * @return
     */
    @Override
    public List<SysDialConfig> validationTaskAdd(SysDialConfig sysDialConfig) {
//        探针+探针端口+拨测类型（UDP、TCP）+目标（IP/MAC（如果IP、mac同时存在，取mac））+目标端口；
//        探针+拨测类型（ping)+目标（IP/MAC（如果IP、mac同时存在，取mac））
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        // 增加机构条件限制
//        sysDialConfigQuery.setOrgId(sysDialConfig.getOrgId());
        sysDialConfigQuery.setParentId(StatusEnum.STATUS0.code());
        sysDialConfigQuery.setIsPaisheng(String.valueOf(StatusEnum.STATUS0.code()));
        sysDialConfigQuery.setConfigType(sysDialConfig.getConfigType());
        sysDialConfigQuery.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
        sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfig.handleNatDestIp()));

        Integer configType = sysDialConfig.getConfigType();
        if (configType == ConfigTypeEnum.UDP_TRACE_4.code() || configType == ConfigTypeEnum.TCP_TRACE_7.code()) {
            if (Objects.nonNull(sysDialConfig.getSourcePort())) {
                sysDialConfigQuery.setSourcePort(sysDialConfig.getSourcePort());
            }
            if (Objects.nonNull(sysDialConfig.getDestPort())) {
                sysDialConfigQuery.setDestPort(sysDialConfig.getDestPort());
            }
        }
        // TOS 的值
        // ICMP任务：三元组+TOS值不重复；
        // UDP任务（常规、SIP）：五元组+TOS值不重复；
        // TCP 任务不判断 TOS 值
        if (configType != ConfigTypeEnum.TCP_TRACE_7.code()) {
            sysDialConfigQuery.setTosValue(sysDialConfig.getTosValue());
        }


        if (StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        // IP/MAC（如果IP、mac同时存在，取mac
        if (StringUtils.isNotBlank(sysDialConfig.getDestIp()) &&
                StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestIp(null);
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        List<SysDialConfig> list = sysDialConfigMapper.getListBy(sysDialConfigQuery);
        if (CollectionUtils.isEmpty(list) &&
                configType == ConfigTypeEnum.TCP_TRACE_7.code() && isSessionPathTrackTask(sysDialConfig)) {
            // 若为会话路径跟踪任务和tcp任务再进一步判断：五元组不重复，且源IP、目标IP、目标端口、协议、TOS值组合不重复
            list = validationTaskSessionPathTrackRepeat(sysDialConfig);

        }
        return list;
    }

    /***
     *  判断 源IP、目标IP、目标端口、协议、TOS值组合不重复
     */
    private List<SysDialConfig> validationTaskSessionPathTrackRepeat(SysDialConfig sysDialConfig) {

        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();

        sysDialConfigQuery.setParentId(StatusEnum.STATUS0.code());
        sysDialConfigQuery.setIsPaisheng(String.valueOf(StatusEnum.STATUS0.code()));
        sysDialConfigQuery.setConfigType(sysDialConfig.getConfigType());
        sysDialConfigQuery.setSourceIp(IpVerify.getShortIPv6(sysDialConfig.getSourceIp()));
        sysDialConfigQuery.setDestIp(IpVerify.getShortIPv6(sysDialConfig.handleNatDestIp()));

        Integer configType = sysDialConfig.getConfigType();
        if (configType == ConfigTypeEnum.UDP_TRACE_4.code() || configType == ConfigTypeEnum.TCP_TRACE_7.code()) {
            if (Objects.nonNull(sysDialConfig.getDestPort())) {
                sysDialConfigQuery.setDestPort(sysDialConfig.getDestPort());
            }
        }
        // TOS 的值
        sysDialConfigQuery.setTosValue(sysDialConfig.getTosValue());

        if (StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        // IP/MAC（如果IP、mac同时存在，取mac
        if (StringUtils.isNotBlank(sysDialConfig.getDestIp()) &&
                StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfigQuery.setDestIp(null);
            sysDialConfigQuery.setDestMac(sysDialConfig.getDestMac());
        }
        return sysDialConfigMapper.getListBy(sysDialConfigQuery);
    }

    /***
     * 是否是会话路径跟踪的任务
     * @author zxq(956607644 @ qq.com)
     * @date 2025/5/28 12:56
     * @param sysDialConfig

     * @return boolean
     */
    private boolean isSessionPathTrackTask(SysDialConfig sysDialConfig) {
        return Objects.nonNull(sysDialConfig.getSessionPathTrack()) && sysDialConfig.getSessionPathTrack() == TypeEnum.TYPE1.code();
    }


    @Override
    public String setTaskCode(Integer configType, String routePath) {
        String yymmdd = DateUtil.getDayTime(new Date());
        if (configType == 1) {
            return "UTra" + yymmdd + getFourRandom("UTra" + yymmdd);
        } else if (configType == ConfigTypeEnum.TCP_TRACE_7.code()) {
            return "TTra" + yymmdd + getFourRandom("TTra" + yymmdd);
        } else if (configType == ConfigTypeEnum.ICMP_PING.code()) {
            return "IPing" + yymmdd + getFourRandom("IPing" + yymmdd);
        } else if (configType == ConfigTypeEnum.UDP_TRACE_4.code()) {
            return "UTra" + yymmdd + getFourRandom("UTra" + yymmdd);
        } else if (configType == ConfigTypeEnum.ICMP_TRACE.code()) {
            return "ITra" + yymmdd + getFourRandom("ITra" + yymmdd);
        } else if (configType == ConfigTypeEnum.TCP_TRACE_7.code()) {
            return "TTra" + yymmdd + getFourRandom("TTra" + yymmdd);
        } else if (configType == ConfigTypeEnum.PING.code()) {
            String[] array = routePath.split("-");
            if (STRING_1.equals(array[1])) {
                return "UPing" + yymmdd + getFourRandom("UPing" + yymmdd);
            } else if (STRING_2.equals(array[1])) {
                return "IPing" + yymmdd + getFourRandom("IPing" + yymmdd);
            } else if (STRING_3.equals(array[1])) {
                return "TPing" + yymmdd + getFourRandom("TPing" + yymmdd);
            }
        }
        return null;
    }

    public String getFourRandom(String taskNumPart) {
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        sysDialConfigQuery.setIsPaisheng("0");
        sysDialConfigQuery.setTaskNum(taskNumPart);
        SysDialConfig sysDialConfig = sysDialConfigMapper.getOneByDesc(sysDialConfigQuery);

        if (sysDialConfig == null || sysDialConfig.getTaskNum() == null) {
            return STRING_0001;
        }

        String taskNum = sysDialConfig.getTaskNum();
        String substring = taskNum.substring(taskNum.length() - 4, taskNum.length());
        int num = Integer.parseInt(substring);
        return String.format("%04d", num + 1);

    }

    @Override
    public SysDialConfig handleNatTask(SysDialConfig sysDialConfig) {
        // 是否net类型任务 , 目标IP拼接端口号加上_T结尾。
        if (Objects.nonNull(sysDialConfig.getNetState()) &&
                TypeEnum.TYPE1.code() == sysDialConfig.getNetState()) {

            String destPortStr = "";
            Integer configType = sysDialConfig.getConfigType();
            if (Objects.nonNull(configType) && (configType != FIGURE_4 || configType != FIGURE_7)) {
                destPortStr = String.valueOf(sysDialConfig.getDestPort());
            }
            String showDestIp = sysDialConfig.getShowDestIp();
            String destIp = sysDialConfig.getDestIp();
            // 是否包含 _T 结尾
            if (StringUtils.isNotBlank(showDestIp) && !StringUtils.endsWith(showDestIp, NAT_TASK_DEST_IP_END)) {
                showDestIp = StringUtils.join(new String[]{showDestIp, destPortStr, NAT_TASK_DEST_IP_END}, UNDERLINE);
                sysDialConfig.setShowDestIp(showDestIp);
            }
            // 是否包含 _T 结尾
            if (StringUtils.isNotBlank(destIp) && !StringUtils.endsWith(destIp, NAT_TASK_DEST_IP_END)) {
                destIp = StringUtils.join(new String[]{destIp, destPortStr, NAT_TASK_DEST_IP_END}, UNDERLINE);
                sysDialConfig.setDestIp(destIp);
            }
        }
        return sysDialConfig;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public SysDialConfig save(SysDialConfig sysDialConfig) throws ServiceException {

        // 先处理nat任务
        sysDialConfigService.handleNatTask(sysDialConfig);
        sysDialConfig.setCreateTime(new Date());
        //创建任务编号
        String taskCode = this.setTaskCode(sysDialConfig.getConfigType(), sysDialConfig.getRoutePath());
        sysDialConfig.setTaskNum(taskCode);
        Map<String, Object> puTongMap = getDialDefaultConfig();
        if (Objects.isNull(sysDialConfig.getDelayThreshold())) {
//        获取默认值
            Integer delayThreshold = Integer.valueOf(String.valueOf(puTongMap.getOrDefault("delayThreshold", null)));
            sysDialConfig.setDelayThreshold(delayThreshold);
        }
        if (Objects.isNull(sysDialConfig.getSens())) {
            Integer sens = Integer.valueOf(String.valueOf(puTongMap.getOrDefault("sens", null)));
            sysDialConfig.setSens(sens);
        }
        //同步增加与更新IP与端口对照信息
        BizIpRPort bizIpRPort = new BizIpRPort();
        bizIpRPort.setIp(sysDialConfig.getDestIp());
        bizIpRPort.setAlias(sysDialConfig.getDestIpName());
        if (sysDialConfig.getConfigType() != FIGURE_2 && sysDialConfig.getConfigType() != FIGURE_5) {
            bizIpRPort.setPort(sysDialConfig.getDestPort() == null ? null : sysDialConfig.getDestPort().toString());
        }
//        只有当拨测类型为4   为 UDP Tarce时 sipPro才有其他值
        if (sysDialConfig.getConfigType() != FIGURE_4) {
            sysDialConfig.setSipPro(null);
        }
        bizIpRPort.setOrgId(sysDialConfig.getOrgId());
        sysBizIpPort(bizIpRPort);
//        当配置为动态ip时，默认的startStat状态为3  意思为：未匹配，  等待定时服务extract将其匹配后改为1
        if (sysDialConfig.getDynamicIp() == 1) {
            sysDialConfig.setStartState(3);
        }
        if (StringUtils.isNotBlank(sysDialConfig.getDestMac())) {
            sysDialConfig.setDestMac(sysDialConfig.getDestMac().toUpperCase());
        }

        List<Group> groups = sysDialConfigImportExcelAddGroupService.saveGroup(sysDialConfig);
        if (!CollectionUtils.isEmpty(groups)) {
            List<Integer> groupIds = sysDialConfig.getGroupIds();
            if (CollectionUtils.isEmpty(groupIds)) {
                groupIds = new ArrayList<>(groups.size());
            }
            groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));
            // 重新设置
            sysDialConfig.setGroupIds(groupIds);
        }

//        SysDataTable dataTable = sysDialConfigImportExcelAddGroupService.saveNetDeviceType(sysDialConfig);
//        if (Objects.nonNull(dataTable)) {
//            sysDialConfig.setDestType(Integer.valueOf(dataTable.getValue()));
//        }
        if (StringUtils.isNotBlank(sysDialConfig.getAddDestTypeName())) {
            DeviceType deviceType = sysDialConfigMapper.findDeviceNameByName(sysDialConfig.getAddDestTypeName());
            if (null != deviceType) {
                sysDialConfig.setDestType(deviceType.getId());
            } else {
                DeviceType newDeviceType = new DeviceType();
                newDeviceType.setRemarks(sysDialConfig.getAddDestTypeName());
                newDeviceType.setName(sysDialConfig.getAddDestTypeName());
                newDeviceType.setShowCode("OT");
                sysDialConfigMapper.insertDeviceType(newDeviceType);
                sysDialConfig.setDestType(newDeviceType.getId());
            }
        }

        try {
            sysDialConfigMapper.insertSelective(sysDialConfig);
        } catch (Exception e) {
            logger.error("添加失败, eee=>", e);
            Integer tempDiaMaxId = sysDialConfigMapper.getSysDialConfigMaxId();
            if (null != tempDiaMaxId) {
                sysDialConfig.setId(tempDiaMaxId.intValue() + 50);
            } else {
                sysDialConfig.setId(50);
            }
            sysDialConfigMapper.insertSelective(sysDialConfig);
        }

        // 添加机构修改记录记录表
        sysDialConfigEditOrgRecordService.add(SysDialConfigEditOrgRecordPO.create(0, sysDialConfig.getOrgId(), sysDialConfig.getId(), sysDialConfig.getCreatorId()));
        // 添加目标名称的显示问题。
        sysDialConfigService.updateTaskDestIpName(sysDialConfig);
        //保存执行时间段
        sysDialConfigService.saveDialTaskTime(sysDialConfig);
        //保存分组与任务的关联表信息
        if (sysDialConfig.getGroupIds() != null && sysDialConfig.getGroupIds().size() > 0) {
            for (Integer groupId : sysDialConfig.getGroupIds()) {
                sysDialConfigMapper.saveSnmpGroupRel(sysDialConfig.getId(), groupId);
            }
        }
        return sysDialConfig;
    }


    public void sysBizIpPort(BizIpRPort bizIpRPort) {
        //同步增加与更新IP与端口对照信息
        BizIpRPort bean = bizIPRPortMappper.findByIpAndOrgId(bizIpRPort.getIp(), bizIpRPort.getOrgId());
        if (Objects.isNull(bean)) {
            bizIPRPortMappper.save(bizIpRPort);
        } else {
            bizIpRPort.setId(bean.getId());
            bizIpRPort.setName(StringUtils.defaultIfBlank(bizIpRPort.getName(), ""));
            bizIpRPort.setAlias(StringUtils.defaultIfBlank(bizIpRPort.getAlias(), ""));
            bizIPRPortMappper.update(bizIpRPort);
        }
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateById(SysDialConfig sysDialConfig) throws ServiceException {
        // 重新保存数据
        List<Group> groups = sysDialConfigImportExcelAddGroupService.saveGroup(sysDialConfig);
        if (!CollectionUtils.isEmpty(groups)) {
            List<Integer> groupIds = sysDialConfig.getGroupIds();
            if (CollectionUtils.isEmpty(groupIds)) {
                groupIds = new ArrayList<>(groups.size());
            }
            groupIds.addAll(groups.stream().map(Group::getId).collect(Collectors.toList()));

            // 重新设置
            sysDialConfig.setGroupIds(groupIds);
        }

//        SysDataTable dataTable = sysDialConfigImportExcelAddGroupService.saveNetDeviceType(sysDialConfig);
        if (StringUtils.isNotBlank(sysDialConfig.getAddDestTypeName())) {
            DeviceType deviceType = sysDialConfigMapper.findDeviceNameByName(sysDialConfig.getAddDestTypeName());
            if (null != deviceType) {
                sysDialConfig.setDestType(deviceType.getId());
            } else {
                DeviceType newDeviceType = new DeviceType();
                newDeviceType.setRemarks(sysDialConfig.getAddDestTypeName());
                newDeviceType.setName(sysDialConfig.getAddDestTypeName());
                newDeviceType.setShowCode("OT");
                sysDialConfigMapper.insertDeviceType(newDeviceType);
                sysDialConfig.setDestType(newDeviceType.getId());
            }
        }
//        if (Objects.nonNull(dataTable)) {
//            sysDialConfig.setDestType(Integer.valueOf(dataTable.getValue()));
//        }
        //
        SysDialConfig config = sysDialConfigMapper.selectByPrimaryKey(sysDialConfig.getId());
        if (config != null) {
            // "dynamic_ip" = 1 and "start_state"  = 3
            // 是动态IP，并且没有匹配数据
            if (Objects.equals(TypeEnum.TYPE1.code(), config.getDynamicIp())) {
                if (Objects.equals(TypeEnum.TYPE3.code(), config.getStartState())) {
                    // 并且没有匹配数据 , 修改成已经匹配
                    sysDialConfig.setStartState(TypeEnum.TYPE1.code());
                }
                // 动态IP，要更新
                sysDialConfigService.handleNatTask(sysDialConfig);
            } else {
                // 如果不是动态IP，就不更新
                sysDialConfig.setDestIp(null);
                sysDialConfig.setShowDestIp(null);
            }

            // 两个机构不相等，就添加一条修改任务机构的数据
            Integer oldOrgId = config.getOrgId();
            Integer newOrgId = sysDialConfig.getOrgId();
            if (!Objects.equals(oldOrgId, newOrgId)) {
                // 添加机构修改记录记录表
                sysDialConfigEditOrgRecordService.add(SysDialConfigEditOrgRecordPO.create(oldOrgId, newOrgId, sysDialConfig.getId(), sysDialConfig.getCreatorId()));
            }
        }
        // 更新本身数据
        sysDialConfigMapper.updateByPrimaryKeySelective(sysDialConfig);

        // 还原之前的值，为下面提供服务
        sysDialConfig.setDestIp(sysDialConfig.getNetDestIp());
        sysDialConfig.setShowDestIp(sysDialConfig.getNetShowDestIp());

        //同步增加与更新IP与端口对照信息
        BizIpRPort bizIpRPort = new BizIpRPort();
        bizIpRPort.setIp(sysDialConfig.getDestIp());
        bizIpRPort.setAlias(sysDialConfig.getDestIpName());
        if (sysDialConfig.getConfigType() != FIGURE_2 && sysDialConfig.getConfigType() != FIGURE_5) {
            bizIpRPort.setPort(sysDialConfig.getDestPort() == null ? null : sysDialConfig.getDestPort().toString());
        }
        bizIpRPort.setOrgId(sysDialConfig.getOrgId());
        sysBizIpPort(bizIpRPort);
        //删除执行时间段
        sysDialConfigMapper.deleteDialTaskTime(sysDialConfig.getId());
        //保存执行时间段
        sysDialConfigService.saveDialTaskTime(sysDialConfig);
        // 先删除该任务的分组关联关系，再保存最新的分组
        sysDialConfigMapper.deleteSnmpGoupRelById(sysDialConfig.getId());
        // 更新 拨测任务的 目标名称
        sysDialConfigService.updateTaskDestIpName(sysDialConfig);
        // 保存分组与任务的关联表信息
        if (sysDialConfig.getGroupIds() != null && sysDialConfig.getGroupIds().size() > 0) {
            for (Integer groupId : sysDialConfig.getGroupIds()) {
                sysDialConfigMapper.saveSnmpGroupRel(sysDialConfig.getId(), groupId);
            }
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void importExcelDataUpdate(SysDialConfig sysDialConfig) throws ServiceException {
        sysDialConfigMapper.updateByPrimaryKeySelective(sysDialConfig);
        // 先删除该任务的分组关联关系，再保存最新的分组
        sysDialConfigMapper.deleteSnmpGoupRelById(sysDialConfig.getId());
        // 更新 拨测任务的 目标名称
        sysDialConfigService.updateTaskDestIpName(sysDialConfig);
        // 保存分组与任务的关联表信息
        if (sysDialConfig.getGroupIds() != null && sysDialConfig.getGroupIds().size() > 0) {
            for (Integer groupId : sysDialConfig.getGroupIds()) {
                sysDialConfigMapper.saveSnmpGroupRel(sysDialConfig.getId(), groupId);
            }
        }
    }

    /***
     *  修改任务目标名称
     */
    @Override
//    @Transactional(rollbackFor = Exception.class)
    public void updateTaskDestIpName(SysDialConfig config) {

        SysDialConfigDestIpNamePo namePo = new SysDialConfigDestIpNamePo();
        namePo.setTaskId(config.getId());
        namePo.setOrgId(config.getOrgId());
        namePo.setIp(config.getDestIp());
        namePo.setDestIpName(config.getDestIpName());
        sysDialConfigDestIpNameServer.addCache(namePo);
//        // 先删除拨测任务的名称
//        sysDialConfigDestIpNameDao.deleteByTaskId(Lists.newArrayList(config.getId()));
//        // 目标名称不为空
//        if (StringUtils.isNotBlank(config.getDestIpName())) {
//            // 设置拨测任务的名称
//            SysDialConfigDestIpNamePo namePo = new SysDialConfigDestIpNamePo();
//            namePo.setIp(config.getDestIp());
//            namePo.setDestIpName(config.getDestIpName());
//            namePo.setOrgId(config.getOrgId());
//            namePo.setTaskId(config.getId());
//            sysDialConfigDestIpNameDao.save(namePo);
//        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveDialTaskTime(SysDialConfig sysDialConfig) {
        List<String> timeList = sysDialConfig.getTimeList();
        if (Objects.isNull(timeList)) {
            return;
        }
        for (String taskTime : timeList) {
            String[] time = taskTime.split("-");
            DialTaskTime dialTaskTime = new DialTaskTime();
            dialTaskTime.setDialConfigId(sysDialConfig.getId());
            dialTaskTime.setStartTime(time[0]);
            dialTaskTime.setEndTime(time[1]);
            sysDialConfigMapper.saveDialTaskTime(dialTaskTime);
        }
    }

    /**
     * 处理拨测任务目标ip名称
     *
     * @param taskIds
     */
    @Override
    public Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds) {
        DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
        query.setTaskIds(taskIds);
        List<NodeIpDeviceName> dataList = trendRestTemplateApi.findTaskDestIpNameByTaskId(query);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_MAP;
        }
        return dataList.stream().filter(node -> StringUtils.isNotBlank(node.getDeviceName())).collect(Collectors.toMap(NodeIpDeviceName::getTaskId, NodeIpDeviceName::getDeviceName));
    }

    @Override
    public List<VSysDialConfigVo> selectAllList(User user, SysDialConfigQuery sysDialConfigQuery) {
        String source = sysDialConfigQuery.getSource();
        if (StringUtils.isNotBlank(source)) {
            sysDialConfigQuery.setSource(null);
        }
        List<VSysDialConfigVo> list = null;
        if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            list = sysDialConfigMapper.selectList(null, null, sysDialConfigQuery, null, null);
        } else {
            int roleRange = user.getRoleRange().intValue();
            if (Role.AUTH_PERM_ALL == roleRange) {
                list = sysDialConfigMapper.selectList(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, null, null);
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                list = sysDialConfigMapper.selectList(null, user.getOrg().getChildrenIds(), sysDialConfigQuery, null, null);
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                list = sysDialConfigMapper.selectList(user.getId(), null, sysDialConfigQuery, null, null);
            }
        }
        // 查询目标名称
        Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(list.stream().map(VSysDialConfigVo::getId).collect(Collectors.toList()));
        list = list.stream().filter(VSysDialConfigVo -> {
            VSysDialConfigVo.setDestIpName(destIpNameDataMap.getOrDefault(VSysDialConfigVo.getId(), ""));
            return true;
        }).filter(sysDialConfigVo -> {
            if (StringUtils.isBlank(source)) {
                return true;
            }
            return com.wdkj.plugs.utils.string.StringUtils.matchKeyWord(source,
                    sysDialConfigVo.getShowSourceIp(), sysDialConfigVo.getShowDestIp(), sysDialConfigVo.getDestMac(),
                    sysDialConfigVo.getTaskNum(), sysDialConfigVo.getDestIpName(), sysDialConfigVo.getRoutePath());
        }).collect(Collectors.toList());

        return list;
    }

    @Override
    public List<List<Object>> getExcelList(InputStream inputStream) throws Exception {
        List<List<Object>> excelList = ExcelUtils.readXlsxFirstSheet(inputStream);
        if (CollectionUtils.isEmpty(excelList)) {
            return Collections.EMPTY_LIST;
        }
        return excelList;
    }

    @Override
    public List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        int titleSize = title.size();

        for (int i = 0, dataSize = excelList.size(); i < dataSize; i++) {
            List<Object> list = excelList.get(i);
            if (Objects.isNull(list)) {
                continue;
            }
            if (list.size() > titleSize) {
                list = list.subList(0, titleSize);
            }
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < titleSize) {
                list.add("");
            }
            //设置为null数据
            // 记录一下每行  null的数量 如果等于标题数量 证明该行没有数据  删除
            Integer nullNum = 0;
//            判断 当前行 是否存在数据  存在 则  nullNum就失效
            Boolean isExistData = false;
            for (int j = 0, size = list.size(); j < size; j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    nullNum++;
                    list.set(j, "");
                    if (nullNum >= titleSize && !isExistData) {
                        excelList.set(i, null);
                        break;
                    }
                } else {
                    isExistData = true;
                    list.set(j, getStr(String.valueOf(obj)));
                }
                //清空空数据
                if (StringUtils.isNotEmpty(getStr(String.valueOf(obj))) && excelList.get(i) == null) {
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    private String getStr(String value) {
        if (StringUtils.isNotBlank(value)) {
            value = StringUtils.trim(String.valueOf(value));
            if (StringUtils.isNotBlank(value)) {
                value = value.replace("\r|\n|", "");
            }
        }
        return value;

    }

    @Override
    public List<List<Object>> checkIpSection(VExcel excelPojo, SysDialConfigQuery sysDialConfigQuery) throws Exception {
        List<List<Object>> excleList = new ArrayList<>();
        SysDialConfigQuery query = new SysDialConfigQuery();
        query.setRoutePath(sysDialConfigQuery.getRoutePath());
        query.setSourceIp(sysDialConfigQuery.getSourceIp());
        List<SysDialConfig> sysDialConfigList = ipValidation(query);
        SysDialConfig sysDialConfigVo = new SysDialConfig();
        sysDialConfigVo.setRoutePath(sysDialConfigQuery.getRoutePath());
        sysDialConfigVo.setSourceIp(sysDialConfigQuery.getSourceIp());
        for (List<Object> objects : excelPojo.getExcleList()) {
            query.setDestIp(String.valueOf(objects.get(4)));
            sysDialConfigVo.setDestIp(query.getDestIp());
            String str = ipSectionCheck(query.getDestIp(), sysDialConfigList);
            if (str != null) {
                objects.add(localeMessage.getMessage("probeTask.ASTASC"));
                excelPojo.getRepeatVoList().add(objects);
            } else {
                sysDialConfigList.add(sysDialConfigVo);
                excleList.add(objects);
            }
        }
        return excleList;
    }

    @Override
    public List<List<Object>> checkSysProbeIpedConfig(VExcel excelPojo) {
        //验证探针是否存在
        List<List<Object>> excleList = new ArrayList<>();
        for (List<Object> list : excelPojo.getExcleList()) {
            String ip = String.valueOf(list.get(1));
            boolean isProbe = getProbeByIp(ip);
            if (isProbe) {
                excleList.add(list);
            } else {
                list.add(localeMessage.getMessage("probeTask.TPDNE"));
                excelPojo.getRepeatVoList().add(list);
            }
        }
        return excleList;
    }

    @Override
    public List<CodeTable> getCodeTableListByParentType(String parentType) {
        return sysDialConfigMapper.getCodeTableListByParentType(parentType);
    }

    @Override
    public List<DataTable> getDataTableByKey(String key) {
        return sysDialConfigMapper.getDataTableByKey(key);
    }

    @Override
    public List<EngineRouteTaskLinkNumPo> getEngineRouteCount(List<Integer> ids) {
        List<EngineRouteTaskLinkNumPo> result = new LinkedList<>();
        if (CollectionUtils.isEmpty(ids)) {
            // 导出全部
            List<EngineRouteTaskLinkNumPo> engineRouteAll = sysDialConfigMapper.getEngineRouteCount(null);
            if (!CollectionUtils.isEmpty(engineRouteAll)) {
                result.addAll(engineRouteAll);
            }
        } else {
            if (ids.size() >= FIGURE_1000) {
                List<EngineRouteTaskLinkNumPo> engineRouteCount = sysDialConfigMapper.getEngineRouteCount(null);
                if (!CollectionUtils.isEmpty(engineRouteCount)) {
                    result.addAll(engineRouteCount);
                }
            } else {
                List<EngineRouteTaskLinkNumPo> engineRouteCount = sysDialConfigMapper.getEngineRouteCount(ids);
                if (!CollectionUtils.isEmpty(engineRouteCount)) {
                    result.addAll(engineRouteCount);
                }
            }
        }
        return result;
    }

    @Override
    public List<EngineRouteView> getNewestRoute(List<Integer> taskIds) {
        List<EngineRouteView> result = new LinkedList<>();
        if (CollectionUtils.isEmpty(taskIds)) {
            // 导出全部
            Integer lastMaxId = 0;
            boolean execFlag = true;
            while (execFlag) {
                List<EngineRouteView> engineRouteAll = sysDialConfigMapper.getNewestRoutePage(lastMaxId);
                if (CollectionUtils.isEmpty(engineRouteAll)) {
                    execFlag = false;
                    break;
                }
                int size = engineRouteAll.size();
                lastMaxId = engineRouteAll.get(size - 1).getId();
                result.addAll(engineRouteAll);
            }
        } else {
            List<List<Integer>> partition = Lists.partition(taskIds, FIGURE_1000);
            for (List<Integer> taskAll : partition) {
                List<EngineRouteView> engineRouteAll = sysDialConfigMapper.getNewestRoute(taskAll);
                if (!CollectionUtils.isEmpty(engineRouteAll)) {
                    result.addAll(engineRouteAll);
                }

            }
        }
        return result;
    }

    @Override
    public Boolean calculateGetherPacketNum(Integer dialIntervalTemp, Integer packetNumTemp, String getherCode, Boolean isAdd) {
        List<SysDialConfig> sysDialConfigs = sysDialConfigMapper.findSysDialConfigByGetherCode(getherCode);
        /*double limitMaxPacketNumTotal = 30000d;*/
        double limitMaxPacketNumTotal = limitMaxPacketNumTotalInt.doubleValue();
        double packetNumTotal = 0d;
        double oneMinute = 60d;
        for (SysDialConfig sysDialConfig : sysDialConfigs) {
            Integer dialInterval = sysDialConfig.getDialInterval();
            Integer packetNum = sysDialConfig.getPacketNum();
            packetNumTotal = calculateTaskPacketNum(packetNumTotal, oneMinute, dialInterval, packetNum);
        }
        if (null != isAdd) {
            packetNumTotal = calculateTaskPacketNum(packetNumTotal, oneMinute, dialIntervalTemp, packetNumTemp);
        }
        if (packetNumTotal > limitMaxPacketNumTotal) {
            return true;
        }
        return false;
    }

    /**
     * 计算任务的发包数
     *
     * @param packetNumTotal
     * @param oneMinute
     * @param dialInterval
     * @param packetNum
     * @return
     */
    private double calculateTaskPacketNum(double packetNumTotal, double oneMinute, Integer dialInterval, Integer packetNum) {
        if (null != dialInterval) {
            /**
             * 小于60s时，计算每分钟发包次数=60s/频率，计算发包总次数=每分钟发包次数*发包数量
             * 大于60s时，计算每分钟发包次数=频率/60s，计算发包总次数=发包数量/每分钟发包次数
             */
            if (dialInterval < 60) {
                //计算每分钟发包次数=60s/频率
                BigDecimal packetCountDecimal = new BigDecimal(oneMinute / dialInterval.doubleValue());
                double packetCount = packetCountDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                //计算发包总次数=每分钟发包次数*发包数量
                packetNumTotal = packetNumTotal + packetCount * packetNum.doubleValue();
            } else {
                //计算每分钟发包次数=频率/60s
                BigDecimal packetCountDecimal = new BigDecimal(dialInterval.doubleValue() / oneMinute);
                double packetCount = packetCountDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                //计算发包总次数=发包数量/每分钟发包次数
                BigDecimal packetDecimal = new BigDecimal(packetNum.doubleValue() / packetCount);
                double packet = packetDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                packetNumTotal = packetNumTotal + packet;
            }
        }
        return packetNumTotal;
    }

    //获取普通拨测默认值
    @Override
    public Map<String, Object> getDialDefaultConfig() {
        Map<String, Object> map = new HashMap<>(12);
        List<CodeTable> codeTableList = getCodeTableListByParentType("ORDINARY_DIAL_TEST");
        for (CodeTable codeTable : codeTableList) {
            if ("INTERRUPT_GENERATION_THRESHOLD".equals(codeTable.getKey())) {//中断生成阈值
                map.put("beThrValue", codeTable.getValue());
            }
            if ("DELAY_DEGR_GENERATION_THRESHOLD".equals(codeTable.getKey())) {//时延劣化生成阈值
                map.put("deThrValue", codeTable.getValue());
            }
            if ("LOSS_DEGR_GENERATION_THRESHOLD".equals(codeTable.getKey())) {//丢包劣化生成阈值
                map.put("lrDeThrValue", codeTable.getValue());
            }
            if ("LOSS_DEGR_GENERATION_DIAL_CON".equals(codeTable.getKey())) {//连续
                map.put("lrDeContinueNum", codeTable.getValue());
            }
            if ("LOSS_DEGR_GENERATION_DIAL_REACH".equals(codeTable.getKey())) {//达到
                map.put("lrDeReachPer", codeTable.getValue());
            }
            if ("ROUTE_FLAG".equals(codeTable.getKey())) {//路由波动告警开关
                map.put("routeFlag", codeTable.getValue());
            }
            if ("START_TTL".equals(codeTable.getKey())) {//起始TTL
                map.put("startTtl", codeTable.getValue());
            }
            if ("TRACE_LIMIT_HOPS".equals(codeTable.getKey())) {//Trace受限跳数
                map.put("endTtl", codeTable.getValue());
            }
            if ("PROBE_PORT".equals(codeTable.getKey())) {//探针端口
                map.put("probePort", codeTable.getValue());
            }
            // 定位到目标中断时不产生中断事件的设备类型
            if ("INTERRUPT_DEVICE_TYPE".equalsIgnoreCase(codeTable.getKey())) {
                // 设备类型默认值选项 是否定位到目标中断时不产生中断事件（0 不产生,1 产生）
                // 交换机、路由器、windows服务器、linux服务器 摄像头、打印机、未知、路由/交换
                map.put("interruptDeviceType", codeTable.getValue());
            }
//           发包频率
            if ("DIAL_FREQUENCY".equals(codeTable.getKey())) {
                map.put("dialFrequency", codeTable.getValue());
            }
//            发包个数
            if ("DIAL_NUM".equals(codeTable.getKey())) {
                map.put("dialNum", codeTable.getValue());
            }
//            发包大小
            if ("DIAL_SIZE".equals(codeTable.getKey())) {
                map.put("dialSize", codeTable.getValue());
            }
//           // 时延劣化经验值
            if ("EVENT_DELAY_DEGRADATION_THRESHOLD".equals(codeTable.getKey())) {
                map.put("delayThreshold", codeTable.getValue());
            }
            // 时延劣化灵敏度
            if ("EVENT_DELAY_DEGRADATION_SENSITIVITY".equals(codeTable.getKey())) {
                map.put("sens", codeTable.getValue());
            }

        }
        return map;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void adds(VExcel excelData, SysDialConfigQuery sysDialConfigQuery, User user, Integer licenseNum) {
        //普通拨测默认值
        Map<String, Object> puToMap = getDialDefaultConfig();
        Integer beThrValue = Integer.parseInt(String.valueOf(puToMap.get("beThrValue")));
        Integer deThrValue = Integer.parseInt(String.valueOf(puToMap.get("deThrValue")));
        Integer lrDeThrValue = Integer.parseInt(String.valueOf(puToMap.get("lrDeThrValue")));
        Integer lrDeContinueNum = Integer.parseInt(String.valueOf(puToMap.get("lrDeContinueNum")));
        Integer lrDeReachPer = Integer.parseInt(String.valueOf(puToMap.get("lrDeReachPer")));
        Integer routeFlag = "ENABLE".equals(String.valueOf(puToMap.get("routeFlag"))) ? StatusEnum.STATUS1.code() : StatusEnum.STATUS0.code();
        // 定位到目标中断时不产生中断事件的设备类型 , 默认值可以有多个
        String interruptDeviceType = String.valueOf(puToMap.getOrDefault("interruptDeviceType", ""));
        Integer dialFrequency = Integer.valueOf(String.valueOf(puToMap.get("dialFrequency")));
        Integer dialNum = Integer.valueOf(String.valueOf(puToMap.get("dialNum")));
        Integer dialSize = Integer.valueOf(String.valueOf(puToMap.get("dialSize")));
        Integer startTtl = Integer.valueOf(String.valueOf(puToMap.get("startTtl")));
        Integer endTtl = Integer.valueOf(String.valueOf(puToMap.get("endTtl")));
        Integer delayThreshold = Integer.valueOf(String.valueOf(puToMap.get("delayThreshold")));
        Integer sens = Integer.valueOf(String.valueOf(puToMap.get("sens")));

        // 根据表头信息获取具体的处理器
        IExcelDataVerifyProcessor processor = sysDialConfigImportExcelServiceAdapter.getServiceProcessorByTableTitle(excelData.getTitleNameList());
        DialConfigImportData importData = new DialConfigImportData();
        importData.setTitle(excelData.getTitleNameList());
        importData.setData(excelData.getExcleList());
        importData.setUser(user);
        SysDialConfigExcelHandleResult handleResult = processor.buildModel(importData, new ExcelDataVerifyServiceProcessor<SysDialConfig>() {
            @Override
            public SysDialConfig exec(SysDialConfig data) {

                // 编辑不需要这些参数的设置
                if (Objects.isNull(data.getId())) {
                    // 新增操作

                    //设置默认值
                    if (Objects.isNull(data.getDeThrValue())) {
                        data.setDeThrValue(deThrValue);
                    }
                    if (Objects.isNull(data.getBeThrValue())) {
                        data.setBeThrValue(beThrValue);
                    }
                    if (Objects.isNull(data.getLrDeThrValue())) {
                        data.setLrDeThrValue(lrDeThrValue);
                    }
                    if (Objects.isNull(data.getLrDeContinueNum())) {
                        data.setLrDeContinueNum(lrDeContinueNum);
                    }
                    if (Objects.isNull(data.getLrDeReachPer())) {
                        data.setLrDeReachPer(lrDeReachPer);
                    }
                    if (Objects.isNull(data.getDialInterval())) {
                        data.setDialInterval(dialFrequency);
                    }
                    if (Objects.isNull(data.getPacketNum())) {
                        data.setPacketNum(dialNum);
                    }
                    if (Objects.isNull(data.getPacketSize())) {
                        data.setPacketSize(dialSize);
                    }
                    // 时延劣化经验值
                    if (Objects.isNull(data.getDelayThreshold())) {
                        data.setDelayThreshold(delayThreshold);
                    }
                    // 时延劣化灵敏度
                    if (Objects.isNull(data.getSens())) {
                        data.setSens(sens);
                    }

                    // 路由波动告警
                    if (Objects.isNull(data.getSurgeAlarm())) {
                        data.setSurgeAlarm(routeFlag);
                    }

                    if (Objects.isNull(data.getInterruptState())) {
                        // 目标类型数据
                        Integer interruptState = SysDialConfigInterruptStateEnum.INTERRUPT.getCode();
                        if (StringUtils.isNotBlank(data.getDestTypeName())) {
                            if (StringUtils.isBlank(interruptDeviceType)) {
                                interruptState = SysDialConfigInterruptStateEnum.INTERRUPT.getCode();
                            }
                            String[] deviceTypeIds = interruptDeviceType.split(",");
                            for (String types : deviceTypeIds) {
                                if (data.getDestTypeName().equalsIgnoreCase(types)) {
                                    interruptState = SysDialConfigInterruptStateEnum.NO_INTERRUPT.getCode();
                                    break;
                                }
                            }
                        }
                        data.setInterruptState(interruptState);
                    }

                    //起始TTL
                    Integer startTtlValue = startTtl;
                    if (Objects.nonNull(data.getStartTtl())) {
                        startTtlValue = data.getStartTtl();
                    }
                    //TTL受限跳数
                    Integer endTtlValue = endTtl;
                    if (Objects.nonNull(data.getEndTtl())) {
                        endTtlValue = data.getEndTtl();
                    }

                    // 设置path
                    data.setRoutePath("--" + startTtlValue + "-" + endTtlValue + "--");

                } else {
                    // 编辑操作
                    if (Objects.nonNull(data.getStartTtl()) && Objects.nonNull(data.getEndTtl())) {
                        // //起始TTL--TTL受限跳数
                        // 设置path
                        data.setRoutePath("--" + data.getStartTtl() + "-" + data.getEndTtl() + "--");
                    }
                }
                // 编辑不需要这些参数的设置
                if (Objects.isNull(data.getId())) {

                    //设置默认参数
                    data.setTaskType(sysDialConfigQuery.getTaskType());
                    data.setStartDate(String.valueOf(sysDialConfigQuery.getStartDate()));
                    data.setStartTime(sysDialConfigQuery.getStartTime());
                    data.setEndDate(String.valueOf(sysDialConfigQuery.getEndDate()));
                    data.setEndTime(sysDialConfigQuery.getEndTime());
                    data.setWeek(sysDialConfigQuery.getWeek());
                    data.setIsWeek(String.valueOf(sysDialConfigQuery.getIsWeek()));
                    data.setTimeList(sysDialConfigQuery.getTimeList());

                    data.setCreatorId(user.getId());
                    data.setDestIpType(1);
                    data.setIsPaisheng("0");
                    /*data.setUpdateTs(new Date());*/
                    //根据不同拨测类型，判断端口是否设置值
                    data = setRandomPort(data);
                }
                return data;
            }
        });

        // 入库数据
        List<SysDialConfig> saveList = handleResult.getSaveList();
        List<SysDialConfig> updateList = handleResult.getUpdateList();
        if (!CollectionUtils.isEmpty(saveList)) {
            if (Objects.nonNull(licenseNum) && licenseNum > 0) {
                // 控制 license 数量
                if (licenseNum < saveList.size()) {
                    List<List<SysDialConfig>> partition = Lists.partition(saveList, licenseNum);
                    if (!CollectionUtils.isEmpty(partition)) {
                        saveList = partition.get(0);
                    }
                }
                try {
                    sysDialConfigImportExcelAddGroupService.saveGroupAndNetDeviceType(saveList, user);
                    for (SysDialConfig config : saveList) {
                        // 保存用户填写的值
                        config.copyAttributeToShow();
                        config.setDestIp(IpVerify.getShortIPv6(config.getDestIp()));
                        config.setSourceIp(IpVerify.getShortIPv6(config.getSourceIp()));

                        sysDialConfigService.save(config);
                    }
                } catch (Exception e) {
                    logger.error("保存拨测任务失败 error=>", e);
                    throw new RuntimeException(e);
                }
            }
        }
        if (!CollectionUtils.isEmpty(updateList)) {
            try {
                // 批量添加机构修改记录
                sysDialConfigEditOrgRecordService.batchSave(updateList, user);
                sysDialConfigImportExcelAddGroupService.saveGroupAndNetDeviceType(updateList, user);
                for (SysDialConfig config : updateList) {

                    // 保存用户填写的值
                    config.copyAttributeToShow();
                    config.setDestIp(IpVerify.getShortIPv6(config.getDestIp()));
                    config.setSourceIp(IpVerify.getShortIPv6(config.getSourceIp()));

                    sysDialConfigService.importExcelDataUpdate(config);
                }
            } catch (Exception e) {
                logger.error("修改拨测任务失败 error=>", e);
                throw new RuntimeException(e);
            }
        }
    }


    public static Integer random(Integer Min, Integer Max) {
        return Min + (int) (Math.random() * ((Max - Min) + 1));
    }

    @Override
    public Result<?> validationPort(Integer taskType, Integer configType, Integer sourcePort, Integer destPort) throws Exception {
        Boolean isConform = false;
        if (taskType == ProbeTaskTypeEnum.MANUAL_TEST.code() && configType == FIGURE_4) {
            isConform = true;
        } else if (taskType == ProbeTaskTypeEnum.MANUAL_TEST.code() && configType == FIGURE_7) {
            isConform = true;
        } else if (taskType == ProbeTaskTypeEnum.HIGH_FREQUENCY.code() && configType == FIGURE_1) {
            isConform = true;
        } else if (taskType == ProbeTaskTypeEnum.HIGH_FREQUENCY.code() && configType == FIGURE_3) {
            isConform = true;
        }
        if (isConform) {
            if (sourcePort == null || sourcePort > FIGURE_60000 || sourcePort < FIGURE_20) {
                return new Result<>(MessageEnum.FAIL, ValidMessageEnum.outRange(localeMessage.getMessage("probeTask.probePort"), "20", "60000"));
            }
            if (destPort == null || destPort < FIGURE_20 || destPort > FIGURE_60000) {
                return new Result<>(MessageEnum.FAIL, ValidMessageEnum.outRange(localeMessage.getMessage("probeTask.targetPort"), "20", "60000"));
            }

        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public List<VSysSetting> getSetingList() {

        return sysDialConfigMapper.getSetingList();
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateAlarmConfig(SysDialAlarmQuery sysDialAlarmQuery) {
        /*sysDialAlarmQuery.setUpdateTs(new Date());*/
        if (StringUtils.isNotEmpty(sysDialAlarmQuery.getIds())) {
            if (sysDialAlarmQuery.getType() == 1) {
                //修改手动拨测告警
                List<Integer> ids = ListUtils.StringToList(sysDialAlarmQuery.getIds());
                for (Integer id : ids) {
                    sysDialAlarmQuery.setId(id);
                    sysDialConfigMapper.updateManualAlarm(sysDialAlarmQuery);
                }
            } else {
                List<Integer> ids = ListUtils.StringToList(sysDialAlarmQuery.getIds());
                for (Integer id : ids) {
                    String routePath = sysDialConfigMapper.getRoutePath(id);
                    String[] s = routePath.split("-");
                    if (s.length < 4) {
                        continue;
                    }
                    String r = s[0] + "-" + s[1] + "-" + s[2] + "-" + s[3] + "-" + sysDialAlarmQuery.getLrEventReportRate() + "-" + sysDialAlarmQuery.getHighWindow();
                    sysDialAlarmQuery.setRoutePath(r);
                    sysDialAlarmQuery.setId(id);
                    //修改高频告警
                    sysDialConfigMapper.updateHighAlarm(sysDialAlarmQuery);
                }

            }
        }

    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public Map<String, Map<String, String>> getDevMap() {
        ResponseEntity<Result> resBody = restTemplate.postForEntity(serviceUrl + "/logdeg/getDevMap", null, Result.class);
        return (Map<String, Map<String, String>>) resBody.getBody().getData();
    }

    @Override
    public String getTaskType(Integer config_type) {
        if (config_type == ConfigTypeEnum.UDP_PING.code() || config_type == ConfigTypeEnum.TCP_TRACE_7.code()) {
            return ProbeTaskTypeEnum.B_CLASS.lable();
        } else if (config_type == ConfigTypeEnum.ICMP_PING.code() || config_type == ConfigTypeEnum.UDP_TRACE_4.code()
                || config_type == ConfigTypeEnum.ICMP_TRACE.code() || config_type == ConfigTypeEnum.TCP_TRACE_7.code()) {
            return ProbeTaskTypeEnum.MANUAL_TEST.lable();
        } else if (config_type == ConfigTypeEnum.PING.code()) {
            return ProbeTaskTypeEnum.HIGH_FREQUENCY.lable();
        }
        return "";
    }

    @Override
    public boolean getProbeByIp(String ip) {
        List<SysGether> list = sysDialConfigMapper.getProbeByIp(ip);
        if (list.size() > 0) {
            return true;
        }
        return false;
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void updateTaskPlans(String ids, SysDialConfig sysDialConfig) {
        List<Integer> idList = ListUtils.StringToList(ids);
        for (Integer dialConfidId : idList) {
            sysDialConfig.setId(dialConfidId);
//            sysDialConfigMapper.deleteDialTaskTime(dialConfidId);
            //保存执行时间段
//            saveDialTaskTime(sysDialConfig);
        }
        sysDialConfigMapper.batachUpdateByPrimaryKeySelective(sysDialConfig, idList);
        sysDialConfigMapper.batchDeleteDialTaskTime(idList);
//        保存执行时间段
        /*saveDialTaskTime(sysDialConfig);*/
        if (!CollectionUtils.isEmpty(idList)) {
            for (Integer id : idList) {
                List<String> timeList = sysDialConfig.getTimeList();
                if (Objects.isNull(timeList)) {
                    return;
                }
                for (String taskTime : timeList) {
                    String[] time = taskTime.split("-");
                    DialTaskTime dialTaskTime = new DialTaskTime();
                    dialTaskTime.setDialConfigId(id);
                    dialTaskTime.setStartTime(time[0]);
                    dialTaskTime.setEndTime(time[1]);
                    sysDialConfigMapper.saveDialTaskTime(dialTaskTime);
                }
            }
        }
    }

    @Override
    public Result<?> validationFlag(String ids, boolean statusFlag) {

        List<Integer> idList = ListUtils.StringToList(ids);

        Integer id = idList.stream().filter(taskId -> taskId <= 0).findAny().orElse(null);
        if (id != null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.correctId"));
        }
        List<SysDialConfigStartStatePo> allList = sysDialConfigMapper.selectStartStateByPrimaryKey(idList);
        if (CollectionUtils.isEmpty(allList) || allList.size() != idList.size()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.correctId"));
        }
        if (statusFlag) {
            for (SysDialConfigStartStatePo bean : allList) {
                if (Objects.nonNull(bean.getStartState()) &&
                        bean.getStartState() == StatusEnum.STATUS1.code()) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.START_IS_NOT_DELETE.lable());
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public List<Map<String, Object>> getRunState() {
        return sysDialConfigMapper.getRunState();
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Result<?> lisenceCheck() {
        String url = serviceUrl + "/lisence/check";
        Result result = restTemplate.postForObject(url, null, Result.class);
        return new Result<>(result.getCode(), result.getMsg());
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    @Override
    public Integer getLisenceNum() {
        Integer addNum = 0;
        String url = serviceUrl + "/lisence/check";
        Result result = restTemplate.postForObject(url, null, Result.class);
        if (result.getCode() == MessageEnum.SUCCESS.code()) {
            Map<String, String> lisence = (Map<String, String>) result.getData();
            addNum = Integer.parseInt(lisence.get("addNum"));//剩余数量
        }
        return addNum;
    }

    @Override
    public SysGether getProbeByIpAndOrgId(String sourceIp, Integer orgId) {
        return sysDialConfigMapper.getProbeByIpAndOrgId(sourceIp, orgId);
    }

    @Override
    public boolean isDelGroup(List<Integer> groupIds) {
        if (groupIds == null) {
            return false;
        }
        if (groupIds.size() == 0) {
            return false;
        }
        for (Integer groupId : groupIds) {
            Group bean = sysDialConfigMapper.getGroupById(groupId);
            if (bean == null) {
                return true;
            }
        }
        return false;
    }

    @Override
    public List<Integer> getGroupIds(Integer id) {
        return sysDialConfigMapper.getGroupIdsById(id);
    }

    @Override
    public List<SysDialConfig> queryTaskInfo(Integer[] idList) {
        return sysDialConfigMapper.queryTaskInfo(Arrays.asList(idList));
    }

    @Override
    public List<SysDialConfig> queryTaskInfoByIds(Integer[] idList) {
        return sysDialConfigMapper.queryTaskInfoByIds(Arrays.asList(idList));
    }

    @Override
    public String findpathByRespondIp(String[] idList, String sourceIp) {
        return sysDialConfigMapper.findpathByRespondIp(idList, sourceIp);
    }

    /**
     * 1判断是否未上一联ip是否为探针IP,
     * 2判断上一联Ip是否与拨测任务的目标IP和拨测任务的路径route_path中存在
     *
     * @param sysDialConfig
     * @return
     */
    @Override
    public Result<?> validationDestIpPassNode(SysDialConfig sysDialConfig) {
        if (StringUtils.isNotBlank(sysDialConfig.getLastDeviceIp())) {
            //1判断是否未上一联ip是否为探针IP,2判断上一联Ip是否与拨测任务的目标IP和拨测任务的路径route_path中存在
            // 这里用简写来查询
            SysGether sysGether = sysDialConfigMapper.getSysGetherByProbeCodeAndLastDeviceIp(sysDialConfig.getGetherCode(), IpVerify.getShortIPv6(sysDialConfig.getDestIp()));
            if (null != sysGether) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TPIITPIADNGADTT"));
            }
            //获取所有的任务id通过采集器code和企业id
            List<SysDialConfig> sysDialConfigList = sysDialConfigMapper.findSysDialConfigByGetherCodeAndOrgId(sysDialConfig.getGetherCode(), sysDialConfig.getOrgId());
            if (null != sysDialConfigList && sysDialConfigList.size() > 0) {
                List<Integer> sysDialConfigIds = sysDialConfigList.stream().map(m -> m.getId()).collect(Collectors.toList());
                List<String> sysDialConfigDestIpIds = sysDialConfigList.stream().filter(m -> StringUtils.isNotBlank(m.getDestIp())).map(m -> m.getDestIp()).distinct().collect(Collectors.toList());
                //判断探针上报上一联IP是否存在目标ip经过
                boolean isExistDestIp = sysDialConfigDestIpIds.stream().anyMatch(new Predicate<String>() {
                    @Override
                    public boolean test(String s) {
                        return s.equals(sysDialConfig.getDestIp());
                    }
                });
                if (isExistDestIp) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.UTSCTUIITSATTIOTDTTATNPBAODTTUTP"));
                }
                //获取任务的同采集器下，该上联IP与拨测任务的目标IP和route_path路径下所有任务经过的节点
                // 用简写来查询
                List<SysDialConfig> sysDialConfigs = sysDialConfigMapper.findSysDialConfigByParentIdsAndLastDeviceIp(sysDialConfigIds, IpVerify.getShortIPv6(sysDialConfig.getDestIp()));
                if (null != sysDialConfigs && sysDialConfigs.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.UTSCTUIITSATTIOTDTTATNPBAODTTUTP"));
                }
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public List<Map<String, Object>> findGroupInfosByTaskId(Integer id) {
        return sysDialConfigMapper.findGroupInfosByTaskId(id);
    }

    @Override
    public List<Map<String, Object>> findGroupInfosByTaskIds(List<Integer> ids) {
        List<Map<String, Object>> dataMap = new LinkedList<>();
        if (CollectionUtils.isEmpty(ids)) {
            // 导出全部
            Integer lastMaxId = 0;
            boolean execFlag = true;
            while (execFlag) {
                List<Map<String, Object>> groupInfosByTaskIds = sysDialConfigMapper.findGroupInfosByTaskIdPage(lastMaxId);
                if (CollectionUtils.isEmpty(groupInfosByTaskIds)) {
                    execFlag = false;
                    break;
                }
                int size = groupInfosByTaskIds.size();
                lastMaxId = MapUtil.getInt(groupInfosByTaskIds.get(size - 1), "taskid", -1);
                if (lastMaxId < 0) {
                    execFlag = false;
                }
                dataMap.addAll(groupInfosByTaskIds);
            }
        } else {
            List<List<Integer>> lists = Lists.partition(ids, FIGURE_1000);
            for (List<Integer> idAll : lists) {
                List<Map<String, Object>> groupInfosByTaskIds = sysDialConfigMapper.findGroupInfosByTaskIds(idAll);
                if (!CollectionUtils.isEmpty(groupInfosByTaskIds)) {
                    dataMap.addAll(groupInfosByTaskIds);
                }
            }
        }
        return dataMap;
    }

    @Override
    public List<Map<String, Object>> findGroupByTaskIds(List<Integer> groupIds) {
        return sysDialConfigMapper.findGroupByTaskIds(groupIds);
    }

    @Override
    public List<DialTaskTimePo> getDateTimes(List<Integer> taskIds) {
        return sysDialConfigMapper.getDateTimes(taskIds);
    }


    /**
     * 获取字典中发包频率
     *
     * @return
     */
    @Override
    public List<JSONObject> getTaskFrequency() {
        List<JSONObject> frequencys = sysDialConfigMapper.getDict("probe_task_frequency");
        frequencys.stream().forEach(f -> {
            String remarks = f.getString("remarks");
            f.put("value", f.getInteger("value"));
            JSONObject remarkJSON = JSON.parseObject(remarks);
            f.put("option", remarkJSON);
        });
        return frequencys;
    }

    @Override
    public List<JSONObject> getDnatTaskFrequency() {
        List<JSONObject> frequencys = sysDialConfigMapper.getDict("probe_dnat_task_frequency");
        frequencys.stream().forEach(f -> {
            String remarks = f.getString("remarks");
            f.put("value", f.getInteger("value"));
            JSONObject remarkJSON = JSON.parseObject(remarks);
            f.put("option", remarkJSON);
        });
        return frequencys;
    }

    @Override
    public void checkPacketParam(Integer dialInterval, Integer packetNum, Integer packetSize) throws ServiceException {
        List<JSONObject> taskFrequency = getTaskFrequency();
        Boolean isExistInterval = false;
        for (JSONObject f : taskFrequency) {
            if (f.getInteger("value").equals(dialInterval)) {
                isExistInterval = true;
                JSONObject option = f.getJSONObject("option");
                JSONArray sizeArray = option.getJSONArray("size");
                JSONArray numArray = option.getJSONArray("num");
                Boolean isExistNum = false;
                for (Object num : numArray) {
                    Integer numInt = Integer.valueOf(num.toString());
                    if (numInt.equals(packetNum)) {
                        isExistNum = true;
                        break;
                    }
                }
                if (!isExistNum) {
                    throw new ServiceException(localeMessage.getMessage("probeTask.PETCNOP"));
                }
                Boolean isExistSize = false;
                for (Object size : sizeArray) {
                    Integer sizeInt = Integer.valueOf(size.toString());
                    if (sizeInt.equals(packetSize)) {
                        isExistSize = true;
                        break;
                    }
                }
                if (!isExistSize) {
                    throw new ServiceException(localeMessage.getMessage("probeTask.PETCPS"));
                }
                break;
            }

        }
        if (!isExistInterval) {
            throw new ServiceException(localeMessage.getMessage("probeTask.PETCDF"));
        }
    }

    @Override
    public PageList<EngineRoute> getEngineRoutes(SysDialConfigQuery sysDialConfigQuery) {
        PageBounds pageBounds = new PageBounds(sysDialConfigQuery.getPageNo(), (sysDialConfigQuery.getPageSize()));
        if (StringUtils.isNotEmpty(sysDialConfigQuery.getStartTime())) {
            Long aLong = DateUtil.dateToStampTwo(sysDialConfigQuery.getStartTime());
            sysDialConfigQuery.setStartTimeLong(aLong);
        }
        if (StringUtils.isNotEmpty(sysDialConfigQuery.getEndTime())) {
            Long aLong = DateUtil.dateToStampTwo(sysDialConfigQuery.getEndTime());
            sysDialConfigQuery.setEndTimeLong(aLong);
        }
        PageList<EngineRoute> engineRoutes = sysDialConfigMapper.getEngineRoutes(sysDialConfigQuery, pageBounds);
        engineRoutes.forEach(engineRoute -> {
//            获取任务编号
            SysDialConfig sysDialConfig = sysDialConfigMapper.getById(engineRoute.getBizDataId());
            engineRoute.setTaskNum(sysDialConfig.getTaskNum());
            engineRoute.setTaskType(sysDialConfig.getConfigType());
            if (engineRoute.getReportTime() != null) {
                Long reportTime = Long.valueOf(engineRoute.getReportTime()) * 1000;
                engineRoute.setReportTimeFormat(DateUtil.timeToStr(reportTime));
            }
            if (engineRoute.getCreateTime() != null) {
                Long creatTime = Long.valueOf(engineRoute.getCreateTime()) * 1000;
                engineRoute.setCreateTimeFormat(DateUtil.timeToStr(creatTime));
            }

        });
        return engineRoutes;
    }

    @Override
    public EngineRoute getEngineActiveRoute(Integer taskId) {
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        sysDialConfigQuery.setTaskId(taskId);
        sysDialConfigQuery.setPageNo(1);
        sysDialConfigQuery.setPageSize(1);
        // 查询活跃的路径信息
        sysDialConfigQuery.setRouteStatus(1);
        PageList<EngineRoute> engineRoutes = getEngineRoutes(sysDialConfigQuery);
        if (CollectionUtils.isEmpty(engineRoutes)) {
            return null;
        }
        return engineRoutes.get(0);
    }

    @Override
    public PageList<EngineRoute> getEngineRoutesByTaskId(Integer taskId) {
        SysDialConfigQuery sysDialConfigQuery = new SysDialConfigQuery();
        sysDialConfigQuery.setTaskId(taskId);
        sysDialConfigQuery.setPageNo(1);
        sysDialConfigQuery.setPageSize(99999);
        return getEngineRoutes(sysDialConfigQuery);
    }

    @Override
    public List<RouteBarChart> findRouteBarChartByTaskId(SysDialConfigQuery sysDialConfigQuery) {
        if (sysDialConfigQuery.getStartTime() != null) {
            Long aLong = DateUtil.dateToStampTwo(sysDialConfigQuery.getStartTime());
            sysDialConfigQuery.setStartTimeLong(aLong);
        }
        if (sysDialConfigQuery.getEndTime() != null) {
            Long aLong = DateUtil.dateToStampTwo(sysDialConfigQuery.getEndTime());
            sysDialConfigQuery.setEndTimeLong(aLong);
        }
        int configType = sysDialConfigMapper.queryTaskConfigTypeById(sysDialConfigQuery.getTaskId());
        List<RouteBarChart> resRouteBarCharts = new ArrayList<>();
        List<RouteBarChart> routeBarCharts = sysDialConfigMapper.findRouteBarChartByTaskId(sysDialConfigQuery);
        if (null != routeBarCharts && routeBarCharts.size() > 0) {
            Integer totalTime = 0;
            for (int i = 0; i < routeBarCharts.size(); i++) {
                routeBarCharts.get(i).setTaskType(String.valueOf(configType));
                Integer reportTime = routeBarCharts.get(i).getReportTime();
                if (0 == i) {
                    totalTime += Math.abs(reportTime - sysDialConfigQuery.getStartTimeLong().intValue());
                    routeBarCharts.get(i).setStratTime(sysDialConfigQuery.getStartTimeLong().intValue());
                    routeBarCharts.get(i).setEndTime(reportTime);
                } else {
                    Integer lastOneReportTime = routeBarCharts.get(i - 1).getReportTime();
                    totalTime += Math.abs(reportTime - lastOneReportTime);
                    routeBarCharts.get(i).setStratTime(lastOneReportTime);
                    routeBarCharts.get(i).setEndTime(reportTime);
                }
                routeBarCharts.get(i).setRouteId(routeBarCharts.get(i).getOldRouteId());
                routeBarCharts.get(i).setRouteCode(routeBarCharts.get(i).getOldRouteCode());
                resRouteBarCharts.add(routeBarCharts.get(i));
            }
            Integer lastReportTime = routeBarCharts.get(routeBarCharts.size() - 1).getReportTime();
            totalTime += Math.abs(sysDialConfigQuery.getEndTimeLong().intValue() - lastReportTime);
            RouteBarChart lastRouteBarChart = new RouteBarChart();
            lastRouteBarChart.setStratTime(lastReportTime);
            lastRouteBarChart.setEndTime(sysDialConfigQuery.getEndTimeLong().intValue());
            lastRouteBarChart.setRouteId(routeBarCharts.get(routeBarCharts.size() - 1).getNewRouteId());
            RouteBarChart lastNewRouteCode = sysDialConfigMapper.getEngineRouteCodeByRouteId(lastRouteBarChart.getRouteId());
            lastRouteBarChart.setRouteCode(lastNewRouteCode.getRouteCode());
            lastRouteBarChart.setActiveRoute(true);
            resRouteBarCharts.add(lastRouteBarChart);
            for (RouteBarChart routeBarChart : resRouteBarCharts) {
                Integer currtTime = Math.abs(routeBarChart.getEndTime() - routeBarChart.getStratTime());
                double percentageNum = totalTime > 0 ? currtTime.doubleValue() / totalTime.doubleValue() : 0;
                BigDecimal bigDecimal = new BigDecimal(percentageNum * 100);
                Double percentage = bigDecimal.setScale(2, BigDecimal.ROUND_HALF_UP).doubleValue();
                routeBarChart.setPercentage(percentage);
            }
        } else {
            RouteBarChart lastRouteBarChart = sysDialConfigMapper.getRouteBarChartLastByTaskId(sysDialConfigQuery, null);
            if (null != lastRouteBarChart) {
                lastRouteBarChart.setTaskType(String.valueOf(configType));
                lastRouteBarChart.setStratTime(sysDialConfigQuery.getStartTimeLong().intValue());
                lastRouteBarChart.setEndTime(sysDialConfigQuery.getEndTimeLong().intValue());
                lastRouteBarChart.setPercentage(100d);
                lastRouteBarChart.setActiveRoute(true);
                resRouteBarCharts.add(lastRouteBarChart);
            } else {
                RouteBarChart firstRouteBarChart = sysDialConfigMapper.getRouteBarChartFirstByTaskId(sysDialConfigQuery);
                if (null != firstRouteBarChart) {
                    firstRouteBarChart.setTaskType(String.valueOf(configType));
                    if (firstRouteBarChart.getStratTime() < sysDialConfigQuery.getStartTimeLong().intValue()) {
                        firstRouteBarChart.setStratTime(sysDialConfigQuery.getStartTimeLong().intValue());
                    }
                    if (firstRouteBarChart.getEndTime() > sysDialConfigQuery.getEndTimeLong().intValue()) {
                        firstRouteBarChart.setEndTime(sysDialConfigQuery.getEndTimeLong().intValue());
                    }
                    if (firstRouteBarChart.getStratTime() > firstRouteBarChart.getEndTime()) {
                        Integer stratTime = firstRouteBarChart.getStratTime();
                        Integer endTime = firstRouteBarChart.getEndTime();
                        firstRouteBarChart.setEndTime(stratTime);
                        firstRouteBarChart.setStratTime(endTime);
                    }
                    firstRouteBarChart.setPercentage(100d);
                    firstRouteBarChart.setActiveRoute(true);
                    resRouteBarCharts.add(firstRouteBarChart);
                }
            }
        }
        return resRouteBarCharts;
    }

    @Override
    public List<EngineRoute> findEngineRouteByTaskIds(SysDialConfigQuery sysDialConfigQuery) {
        return sysDialConfigMapper.findEngineRouteByTaskIds(sysDialConfigQuery);
    }

    @Override
    public List<NodeIpDeviceName> findDeviceDestNameByOrgIds(List<Integer> orgIds) {
        return sysDialConfigMapper.findDeviceDestNameByOrgIds(orgIds);
    }

    @Override
    public List<NodeIpDeviceName> findDeviceInterfaceNameByOrgIdsAndProbeIds(List<Integer> orgIds, List<String> getherCodes) {
        return sysDialConfigMapper.findDeviceInterfaceNameByOrgIdsAndProbeIds(orgIds, getherCodes);
    }

    @Override
    public List<NodeIpDeviceName> findDeviceNameByOrgIdsAndProbeIds(List<Integer> orgIds, List<Integer> probeIds) {
        return sysDialConfigMapper.findDeviceNameByOrgIdsAndProbeIds(orgIds, probeIds);
    }

    @Override
    public List<SysGether> findSysGetherByProbeIds(List<Integer> probeIds) {
        return sysDialConfigMapper.findSysGetherByProbeIds(probeIds);
    }

    @Override
    public List<TaskNodeDeviceInterfaceIpData> findTaskNodeDeviceInterfaceIpData(List<Integer> orgIds) {
        return sysDialConfigMapper.findTaskNodeDeviceInterfaceIpData(orgIds);
    }

    @Override
    public Double calculateGetherPacketNumByGetherIp(String getherIp, List<String> keyList) {
        List<SysDialConfig> sysDialConfigs = sysDialConfigMapper.calculateGetherPacketNumByGetherIp(getherIp, keyList);
        double packetNumTotal = 0d;
        double oneMinute = 60d;
        for (SysDialConfig sysDialConfig : sysDialConfigs) {
            Integer dialInterval = sysDialConfig.getDialInterval();
            Integer packetNum = sysDialConfig.getPacketNum();
            packetNumTotal = calculateTaskPacketNum(packetNumTotal, oneMinute, dialInterval, packetNum);
        }
        return packetNumTotal;
    }
}
