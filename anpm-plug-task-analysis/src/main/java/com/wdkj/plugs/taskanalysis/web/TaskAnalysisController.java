package com.wdkj.plugs.taskanalysis.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.taskanalysis.service.ITaskAnalysisService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.num.NumberUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;



import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.*;

/**
 * 　* @description: 任务分析（路径分析）
 * 　* @param
 * 　* @return
 * 　* @author zoujian
 * 　* @date 2021/3/30 17:26
 */
@RestController
@RequestMapping("/taskanalysis")
public class TaskAnalysisController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static final Logger logger = LoggerFactory.getLogger(TaskAnalysisController.class);

    @Autowired
    private ITaskAnalysisService taskAnalysisService;
    @Autowired
    public IOrgQueryService orgQueryService;

    /**
     * 任务数量统计
     *
     * @param request
     * @param
     * @return
     */
    @PostMapping(value = "/getTaskNumStatistic")
    
    public Result<?> getTaskNumStatistic(HttpServletRequest request, @RequestBody TaskAnalysisQuery taskAnalysisQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = new ArrayList<>();

            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                    taskAnalysisQuery.setOrgIdList(orgIds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    taskAnalysisQuery.setUserId(user.getId());
                }
            }

            if (taskAnalysisQuery.getOrgId() != null) {
                taskAnalysisQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(taskAnalysisQuery.getOrgId(), user));
            }
            VTaskNumStatistic vTaskNumStatistic = taskAnalysisService.getTaskNumber(orgIds, taskAnalysisQuery);

            //计算百分比
            Integer total = vTaskNumStatistic.getTotalTaskNum();
            total = total == null ? 0 : total;
            if (vTaskNumStatistic.getBrokenTaskNum() != null) {
                vTaskNumStatistic.setBrokenPercent(PercentUtils.getPercent(vTaskNumStatistic.getBrokenTaskNum(), total));
            }

            if (vTaskNumStatistic.getDegradationTaskNum() != null) {
                vTaskNumStatistic.setDegradationPercent(PercentUtils.getPercent(vTaskNumStatistic.getDegradationTaskNum(), total));
            }

            if (vTaskNumStatistic.getNormalTaskNum() != null) {
                vTaskNumStatistic.setNormalPercent(PercentUtils.getPercent(vTaskNumStatistic.getNormalTaskNum(), total));
            } else {
                vTaskNumStatistic.setNormalPercent("0");
            }
            return new Result<>(MessageEnum.SUCCESS, vTaskNumStatistic);
        } catch (Exception e) {
            logger.error("查询任务数量统计出错={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 中断top5
     *
     * @param request
     * @param
     * @return
     */
    @PostMapping(value = "/getBrokenTaskTop")
    
    public Result<?> getBrokenTaskTop(HttpServletRequest request, @RequestBody TaskAnalysisTopQuery taskAnalysisTopQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = new ArrayList<>();
            if (taskAnalysisTopQuery.getOrgId() == null) {
                if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                } else {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                        taskAnalysisTopQuery.setOrgIdList(orgIds);
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        taskAnalysisTopQuery.setUserId(user.getId());
                    }
                }
            }
            if (taskAnalysisTopQuery.getOrgId() != null) {
                taskAnalysisTopQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(taskAnalysisTopQuery.getOrgId(), user));
            }
            //排序字段处理
            StringBuffer orderStr = new StringBuffer("");
            if (!StringUtils.isEmpty(taskAnalysisTopQuery.getTimesOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisTopQuery.getTimesOrder()) ||
                        BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisTopQuery.getTimesOrder())) {
                    orderStr.append(" , ");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_TIMES).append("  ");
                    orderStr.append(taskAnalysisTopQuery.getTimesOrder());
                }
            }
            if (!StringUtils.isEmpty(taskAnalysisTopQuery.getDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisTopQuery.getDurationOrder()) ||
                        BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisTopQuery.getDurationOrder())) {
                    orderStr.append(" , ");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION).append("  ");
                    orderStr.append(taskAnalysisTopQuery.getDurationOrder());
                }
            }
            if (orderStr.length() > 0) {
                taskAnalysisTopQuery.setOrderStr(orderStr.substring(1, orderStr.length()));
            }
            if (StringUtils.isEmpty(orderStr.toString())) {//默认排序
                orderStr.append(" ");
                orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION).append("  ");
                orderStr.append(BaseConstant.SORT_DESC).append("  ");
                taskAnalysisTopQuery.setOrderStr(orderStr.toString());
            }
            List<VTaskAnalysisTop> dataList = taskAnalysisService.getBrokenAndDegradTaskTop(taskAnalysisTopQuery, 1);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询中断top出错={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 劣化top5
     *
     * @param request
     * @param taskAnalysisTopQuery
     * @return
     */
    @PostMapping(value = "/getDegradationTaskTop")
    
    public Result<?> getDegradationTaskTop(HttpServletRequest request, @RequestBody TaskAnalysisTopQuery taskAnalysisTopQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = new ArrayList<>();
            if (taskAnalysisTopQuery.getOrgId() == null) {
                if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                } else {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                        taskAnalysisTopQuery.setOrgIdList(orgIds);
                    } else if (Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                        taskAnalysisTopQuery.setOrgIdList(orgIds);
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        taskAnalysisTopQuery.setUserId(user.getId());
                    }
                }
            }

            if (taskAnalysisTopQuery.getOrgId() != null) {
                taskAnalysisTopQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(taskAnalysisTopQuery.getOrgId(), user));
            }
            //排序字段处理
            StringBuffer orderStr = new StringBuffer("");
            if (!StringUtils.isEmpty(taskAnalysisTopQuery.getTimesOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisTopQuery.getTimesOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisTopQuery.getTimesOrder())) {
                    orderStr.append(" , ");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_TIMES).append("  ");
                    orderStr.append(taskAnalysisTopQuery.getTimesOrder());
                }
            }
            if (!StringUtils.isEmpty(taskAnalysisTopQuery.getDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisTopQuery.getDurationOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisTopQuery.getDurationOrder())) {
                    orderStr.append(" , ");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION).append("  ");
                    orderStr.append(taskAnalysisTopQuery.getDurationOrder());
                }
            }
            if (orderStr.length() > 0) {
                taskAnalysisTopQuery.setOrderStr(orderStr.substring(1, orderStr.length()));
            }
            if (StringUtils.isEmpty(orderStr.toString())) {//默认排序
                orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION).append("  ");
                orderStr.append(BaseConstant.SORT_DESC).append(" ");
                taskAnalysisTopQuery.setOrderStr(orderStr.toString());
            }
            List<VTaskAnalysisTop> dataList = taskAnalysisService.getBrokenAndDegradTaskTop(taskAnalysisTopQuery, 2);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            logger.error("查询劣化top出错={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 故障分析列表
     *
     * @param request
     * @param taskAnalysisListQuery
     * @return
     */
    @PostMapping(value = "/getTaskAnalysisList")
    public Result<?> getTaskAnalysisList(HttpServletRequest request, @RequestBody TaskAnalysisListQuery taskAnalysisListQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                HttpSession session = request.getSession();
                String tokenId = request.getHeader("tokenId");
                user = (User) session.getAttribute(tokenId);
                if (user == null) {
                    return new Result<>(MessageEnum.LOGIN_NO, localeMessage.getMessage("nodeQuality.pleaseLoginAgain"));
                }
            }
            if (taskAnalysisListQuery.getOrgId() != null) {
                taskAnalysisListQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(taskAnalysisListQuery.getOrgId(), user));
            }
            List<Integer> orgIds = new LinkedList<>();
            if (taskAnalysisListQuery.getOrgId() == null) {
                if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                } else {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                        taskAnalysisListQuery.setOrgIdList(orgIds);
                    } else if (Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                        taskAnalysisListQuery.setOrgIdList(orgIds);
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        taskAnalysisListQuery.setUserId(user.getId());
                    }
                }
            }

            //排序处理
            StringBuffer orderStr = new StringBuffer("");
            if (!StringUtils.isEmpty(taskAnalysisListQuery.getUseableRateOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisListQuery.getUseableRateOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisListQuery.getUseableRateOrder())) {
                    orderStr.append(",");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE).append("  ");
                    orderStr.append(taskAnalysisListQuery.getUseableRateOrder());
                }
            }
            if (!StringUtils.isEmpty(taskAnalysisListQuery.getGoodRateOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisListQuery.getGoodRateOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisListQuery.getGoodRateOrder())) {
                    orderStr.append(",");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_GOOD_RATE).append("  ");
                    orderStr.append(taskAnalysisListQuery.getGoodRateOrder());
                }
            }

            if (!StringUtils.isEmpty(taskAnalysisListQuery.getLatestTimeOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisListQuery.getLatestTimeOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisListQuery.getLatestTimeOrder())) {
                    orderStr.append(",");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_LATEST_EVENT_TIME).append("  ");
                    orderStr.append(taskAnalysisListQuery.getLatestTimeOrder());
                }
            }

            if (!StringUtils.isEmpty(taskAnalysisListQuery.getBrokenDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisListQuery.getBrokenDurationOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisListQuery.getBrokenDurationOrder())) {
                    orderStr.append(",");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_BROKEN_DURATION).append("  ");
                    orderStr.append(taskAnalysisListQuery.getBrokenDurationOrder());
                }
            }

            if (!StringUtils.isEmpty(taskAnalysisListQuery.getDegradationDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskAnalysisListQuery.getDegradationDurationOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskAnalysisListQuery.getDegradationDurationOrder())) {
                    orderStr.append(",");
                    orderStr.append(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DEGRADATION_DURATION).append("  ");
                    orderStr.append(taskAnalysisListQuery.getDegradationDurationOrder());
                }
            }
            if (orderStr.length() > 0) {
                taskAnalysisListQuery.setOrderStr(orderStr.substring(1, orderStr.length()));
            } else {
                String orderByStr = String.format(" %s  %s ", BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_USEABLE_RATE, BaseConstant.SORT_ASC);
                taskAnalysisListQuery.setOrderStr(orderByStr);
            }
            Map<String, Object> pagesMap = taskAnalysisService.getTaskAnalysisList(taskAnalysisListQuery);
            return new Result<>(MessageEnum.SUCCESS, pagesMap);
        } catch (Exception e) {
            logger.error("查询任务分析列表出错，error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 导出全部excel数据
     *
     * @param request
     * @param response
     * @param taskAnalysisListQuery
     * @return
     */
    @SuppressWarnings("unchecked")
    @GetMapping("/exportTaskAnalysis")
    
    public void exportTaskAnalysis(HttpServletRequest request, HttpServletResponse response, TaskAnalysisListQuery taskAnalysisListQuery) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("taskAnalysis.TALD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_MSIE) || userAgent.contains(BaseConstant.REQUEST_HEADER_USERAGENT_LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //title
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("pathHealthy.TaskNumber"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.TargetIP"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.targetName"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titleList.add(localeMessage.getMessage("common.Group"));
            titleList.add(localeMessage.getMessage("analysis.availability"));
            titleList.add(localeMessage.getMessage("analysis.ExcellentRate"));
//            titleList.add(localeMessage.getMessage("nodeQuality.CNOI"));
            titleList.add(localeMessage.getMessage("pathHealthy.CNOI"));
            titleList.add(localeMessage.getMessage("nodeQuality.AID"));
            titleList.add(localeMessage.getMessage("analysis.CID"));
//            titleList.add(localeMessage.getMessage("alarmDegradationPath.CNOD"));
            titleList.add(localeMessage.getMessage("pathHealthy.CNOD"));
//            titleList.add(localeMessage.getMessage("nodeQuality.ADOD"));
            titleList.add(localeMessage.getMessage("pathHealthy.ADOD"));
            titleList.add(localeMessage.getMessage("pathHealthy.ATOD"));
            // 丢包劣化
            titleList.add(localeMessage.getMessage("pathHealthy.PLCNOD"));
            titleList.add(localeMessage.getMessage("pathHealthy.PLADOD"));
            titleList.add(localeMessage.getMessage("pathHealthy.PLATOD"));

            Result<?> result = getTaskAnalysisList(request, taskAnalysisListQuery);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return;
            }
            Map<String, Object> pages = (Map<String, Object>) result.getData();
            List<VTaskAnalysisInfo> taskAnalysisList = castList(pages.get("records"), VTaskAnalysisInfo.class);
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            for (VTaskAnalysisInfo taskAnalysisInfo : taskAnalysisList) {
                List<Object> list = new ArrayList<Object>();
                list.add(taskAnalysisInfo.getTaskNum());
                list.add(taskAnalysisInfo.getSourceIp());
                list.add(taskAnalysisInfo.getDestIp());
                list.add(taskAnalysisInfo.getDestName());
                list.add(taskAnalysisInfo.getOrgName());
                list.add(taskAnalysisInfo.getGroupNames());
                list.add(taskAnalysisInfo.getUseableRate() == null ? "--" : NumberUtils.keepPrecisionString(taskAnalysisInfo.getUseableRate(), 2) + "%");
                list.add(taskAnalysisInfo.getGoodRate() == null ? "--" : NumberUtils.keepPrecisionString(taskAnalysisInfo.getGoodRate(), 2) + "%");
                list.add(taskAnalysisInfo.getBrokenCount());
                list.add(secondDeal(taskAnalysisInfo.getAvgBrokenTime()));
                list.add(secondDeal(taskAnalysisInfo.getBrokenDuration()));
                list.add(taskAnalysisInfo.getDegradationCount());
                list.add(secondDeal(taskAnalysisInfo.getAvgDegradationTime()));
                list.add(secondDeal(taskAnalysisInfo.getDegradationDuration()));

                // 丢包劣化
                list.add(taskAnalysisInfo.getPacketLossDegradationCount());
                list.add(secondDeal(taskAnalysisInfo.getAvgPacketLossDegradationTime()));
                list.add(secondDeal(taskAnalysisInfo.getPacketLossDegradationDuration()));

                excleList.add(list);
            }

            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("taskAnalysis.IPALD"));
            ExcelUtils.writeDataToWorkbook(titleList, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            logger.error("下载拨测质差分析列表失败, error=>", e);
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ex) {
                    logger.error("下载拨测质差分析列表失败, error=>", ex);
                }
            }
        }

    }

    /**
     * object转list
     *
     * @param obj
     * @param clazz
     * @param <T>
     * @return
     */
    public static <T> List<T> castList(Object obj, Class<T> clazz) {
        List<T> result = new ArrayList<T>();
        if (obj instanceof List<?>) {
            for (Object o : (List<?>) obj) {
                result.add(clazz.cast(o));
            }
            return result;
        }
        return Collections.EMPTY_LIST;
    }

    private String secondDeal(Long second) {
        if (second == null) {
            return "";
        }
        String secondToTime = DateUtil.secondToTime(second);
        if (StringUtils.isEmpty(secondToTime)) {
            return localeMessage.getMessage("pathRun.0Seconds");
        }
        return secondToTime;
    }


    /**
     * 路径拓扑
     *
     * @param taskEventListQuery
     * @return
     */
    @PostMapping(value = "/getTaskList")
    
    public Result<?> getTaskList(HttpServletRequest request, @RequestBody TaskEventListQuery taskEventListQuery) {
        PageList<VTaskEventInfo> pages = taskAnalysisService.getTaskEventList(taskEventListQuery);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(pages, (ArrayList<VTaskEventInfo>) pages, taskEventListQuery.getPageSize()));
    }

    /**
     * 任务分析事件列表
     *
     * @param taskEventListQuery
     * @return
     */
    @PostMapping(value = "/getTaskEventList")
    
    public Result<?> getTaskEventList(HttpServletRequest request,
                                      @RequestBody TaskEventListQuery taskEventListQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //权限
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                taskEventListQuery.setCreatorId(user.getId());
            }
            if (StringUtils.isNotEmpty(taskEventListQuery.getLastEventTimeOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskEventListQuery.getLastEventTimeOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskEventListQuery.getLastEventTimeOrder())) {
                    taskEventListQuery.setFieldName(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_LAST_ACTIVETS);
                    taskEventListQuery.setOrderBy(taskEventListQuery.getLastEventTimeOrder());
                }
            } else if (StringUtils.isNotEmpty(taskEventListQuery.getEventDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskEventListQuery.getEventDurationOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskEventListQuery.getEventDurationOrder())) {
                    taskEventListQuery.setFieldName("\"" + BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION_OF_TIME + "\"");
                    taskEventListQuery.setOrderBy(taskEventListQuery.getEventDurationOrder());
                }
            }
            if (StringUtils.isNotEmpty(taskEventListQuery.getStartTimeOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(taskEventListQuery.getStartTimeOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(taskEventListQuery.getStartTimeOrder())) {
                    taskEventListQuery.setFieldName("\"" + BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_START_TS + "\"");
                    taskEventListQuery.setOrderBy(taskEventListQuery.getStartTimeOrder());
                }
            } else {
                taskEventListQuery.setLastEventTimeOrder(null);
                taskEventListQuery.setEventDurationOrder(null);
            }
            PageList<VTaskEventInfo> pages = taskAnalysisService.getTaskEventList(taskEventListQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(pages, (ArrayList<VTaskEventInfo>) pages, taskEventListQuery.getPageSize()));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询中断路径分析事件列表出错! ={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 导出任务分析事件列表
     *
     * @param taskEventListQuery
     * @return
     */
    @PostMapping(value = "/exportTaskEventList")
    
    public void exportTaskEventList(HttpServletRequest request,
                                    HttpServletResponse response,
                                    @RequestBody TaskEventListQuery export) throws Exception {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new Exception(MessageEnum.LOGIN_NO.lable());
            }
            //权限
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                export.setCreatorId(user.getId());
            }
            if (StringUtils.isNotEmpty(export.getLastEventTimeOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(export.getLastEventTimeOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(export.getLastEventTimeOrder())) {
                    export.setFieldName(BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_LAST_ACTIVETS);
                    export.setOrderBy(export.getLastEventTimeOrder());
                }
            } else if (StringUtils.isNotEmpty(export.getEventDurationOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(export.getEventDurationOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(export.getEventDurationOrder())) {
                    export.setFieldName("\"" + BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_DURATION_OF_TIME + "\"");
                    export.setOrderBy(export.getEventDurationOrder());
                }
            }
            if (StringUtils.isNotEmpty(export.getStartTimeOrder())) {
                if (BaseConstant.SORT_ASC.equalsIgnoreCase(export.getStartTimeOrder())
                        || BaseConstant.SORT_DESC.equalsIgnoreCase(export.getStartTimeOrder())) {
                    export.setFieldName("\"" + BaseConstant.TASK_ANALYSIS_TABLE_SORT_FIELD_START_TS + "\"");
                    export.setOrderBy(export.getStartTimeOrder());
                }
            } else {
                export.setLastEventTimeOrder(null);
                export.setEventDurationOrder(null);
            }

            // 生成Excel流文件
            taskAnalysisService.exportTaskEventList(export, response);

        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询中断路径分析事件列表出错 error=> ", e);
            throw new Exception(MessageEnum.FAIL.lable());

        }
    }


    /**
     * 获取拓扑图的丢包和时延数据
     *
     * @param taskAnalysisTopologyQuery
     * @return
     */
    @PostMapping(value = "/getRouteTopology")
    
    public Result<?> getRouteTopology(HttpServletRequest request,
                                      @RequestBody TaskAnalysisTopologyQuery taskAnalysisTopologyQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<VTaskRouteTopology> data = taskAnalysisService.getRouteTopology(taskAnalysisTopologyQuery, user);
            return new Result<>(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("获取拓扑图的丢包和时延数据出错 ={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
