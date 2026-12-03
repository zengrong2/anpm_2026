package com.wdkj.plugs.nodequality.web;

import cn.hutool.core.map.MapUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.NodeQualityEventListQuery;
import com.wdkj.plugs.model.bo.NodeQualityListQuery;
import com.wdkj.plugs.model.bo.NodeQualityQuery;
import com.wdkj.plugs.model.bo.NodeQualityTopQuery;
import com.wdkj.plugs.model.vo.VNodeQualityInfo;
import com.wdkj.plugs.model.vo.VNodeQualityInfoOptimize;
import com.wdkj.plugs.model.vo.VNodeQualityStatistic;
import com.wdkj.plugs.model.vo.VNodeQualityTop;
import com.wdkj.plugs.nodequality.service.INodeQualityService;
import com.wdkj.plugs.nodequality.service.INodeQualityTargetNumberService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.percent.PercentUtils;
import com.wdkj.plugs.utils.string.StringUtils;


import org.apache.poi.ss.usermodel.BorderStyle;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.LIKE_GECKO;
import static com.wdkj.plugs.utils.constant.BaseConstant.MSIE;

/**
 * 　* @description: 链路质差分析
 * 　* @param
 * 　* @return
 * 　* @author xiewenjie
 * 　* @date 2022/5/05
 */
@RestController
@RequestMapping("/nodeQuality")
public class NodeQualityController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static final Logger logger = LoggerFactory.getLogger(NodeQualityController.class);

    @Autowired
    private INodeQualityService nodeQualityService;

    @Resource
    private INodeQualityTargetNumberService nodeQualityTargetNumberService;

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
//    
    
    public Result<?> getTaskNumStatistic(HttpServletRequest request, NodeQualityQuery nodeQualityQuery) {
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
                    nodeQualityQuery.setOrgIdList(orgIds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds.add(user.getOrgId());
                    nodeQualityQuery.setOrgIdList(orgIds);
                }
            }
            if (nodeQualityQuery.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(nodeQualityQuery.getOrgId(), user);
                nodeQualityQuery.setOrgIdList(orgIds);
            }

            VNodeQualityStatistic vTaskNumStatistic = nodeQualityService.getTaskNumber(orgIds, nodeQualityQuery);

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
            return new Result<>(MessageEnum.FAIL);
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
//    
    
    public Result<?> getBrokenTaskTop(HttpServletRequest request, NodeQualityTopQuery nodeQualityTopQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            if (org.apache.commons.lang3.StringUtils.isBlank(nodeQualityTopQuery.getStartTime()) ||
                    org.apache.commons.lang3.StringUtils.isBlank(nodeQualityTopQuery.getEndTime())) {
                return new Result<>(MessageEnum.SUCCESS_QUERY, Collections.EMPTY_LIST);
            }


            if (org.apache.commons.lang3.StringUtils.isNotBlank(nodeQualityTopQuery.getKeyWord())) {
                String error = CheckParamsUtils.checkStringSql(nodeQualityTopQuery.getKeyWord(), localeMessage.getMessage("nodeQuality.Keywords"));
                if (!StringUtils.isEmpty(error)) {
                    return new Result<>(MessageEnum.SUCCESS_QUERY, Collections.EMPTY_LIST);
                }
            }
            List<Integer> orgIds = new ArrayList<>();
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                    nodeQualityTopQuery.setOrgIdList(orgIds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds.add(user.getOrgId());
                    nodeQualityTopQuery.setOrgIdList(orgIds);
                }
            }
            if (nodeQualityTopQuery.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(nodeQualityTopQuery.getOrgId(), user);
                nodeQualityTopQuery.setOrgIdList(orgIds);
            }

            List<VNodeQualityTop> dataList = nodeQualityService.getBrokenAndDegradTaskTop(nodeQualityTopQuery, 1);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            logger.error("查询中断top出错 , error=> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 劣化top5
     *
     * @param request
     * @return
     */
    @PostMapping(value = "/getDegradationTaskTop")
//    
    
    public Result<?> getDegradationTaskTop(HttpServletRequest request, NodeQualityTopQuery nodeQualityTopQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            if (org.apache.commons.lang3.StringUtils.isBlank(nodeQualityTopQuery.getStartTime()) ||
                    org.apache.commons.lang3.StringUtils.isBlank(nodeQualityTopQuery.getEndTime())) {
                return new Result<>(MessageEnum.SUCCESS_QUERY, Collections.EMPTY_LIST);
            }


            if (org.apache.commons.lang3.StringUtils.isNotBlank(nodeQualityTopQuery.getKeyWord())) {
                String error = CheckParamsUtils.checkStringSql(nodeQualityTopQuery.getKeyWord(), localeMessage.getMessage("nodeQuality.Keywords"));
                if (!StringUtils.isEmpty(error)) {
                    return new Result<>(MessageEnum.SUCCESS_QUERY, Collections.EMPTY_LIST);
                }
            }
            List<Integer> orgIds = new ArrayList<>();
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                    nodeQualityTopQuery.setOrgIdList(orgIds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds.add(user.getOrgId());
                    nodeQualityTopQuery.setOrgIdList(orgIds);
                }
            }
            if (nodeQualityTopQuery.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(nodeQualityTopQuery.getOrgId(), user);
                nodeQualityTopQuery.setOrgIdList(orgIds);
            }
            List<VNodeQualityTop> dataList = nodeQualityService.getBrokenAndDegradTaskTop(nodeQualityTopQuery, 2);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            logger.error("查询劣化top出错 , error=> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 故障分析列表
     *
     * @param request
     * @param
     * @return
     */
    @PostMapping(value = "/getTaskAnalysisList")
//


    public Result<?> getTaskAnalysisList(HttpServletRequest request, NodeQualityListQuery nodeQualityListQuery) {
        try {

            if (Objects.isNull(nodeQualityListQuery.getPageNo())) {
                nodeQualityListQuery.setPageNo(1);
            }

            if (Objects.isNull(nodeQualityListQuery.getPageSize())) {
                nodeQualityListQuery.setPageSize(10);
            }


            User user = Context.getCurrentUser(request);
            if (user == null) {
                HttpSession session = request.getSession();
                String tokenId = request.getHeader("tokenId");
                user = (User) session.getAttribute(tokenId);
                if (user == null) {
                    return new Result<>(MessageEnum.LOGIN_NO, localeMessage.getMessage("nodeQuality.pleaseLoginAgain"));
                }
            }

            if (org.apache.commons.lang3.StringUtils.isBlank(nodeQualityListQuery.getStartTime()) ||
                    org.apache.commons.lang3.StringUtils.isBlank(nodeQualityListQuery.getEndTime())) {
                return new Result<>(MessageEnum.SUCCESS_QUERY,
                        new PageList(Collections.EMPTY_LIST,
                                new Paginator(nodeQualityListQuery.getPageNo(), nodeQualityListQuery.getPageSize(), 0)));
            }


            if (org.apache.commons.lang3.StringUtils.isNotBlank(nodeQualityListQuery.getKeyWord())) {
                String error = CheckParamsUtils.checkStringSql(nodeQualityListQuery.getKeyWord(), localeMessage.getMessage("nodeQuality.Keywords"));
                if (!StringUtils.isEmpty(error)) {
                    return new Result<>(MessageEnum.SUCCESS_QUERY,
                            new PageList(Collections.EMPTY_LIST, new Paginator(nodeQualityListQuery.getPageNo(), nodeQualityListQuery.getPageSize(), 0)));
                }
            }

            List<Integer> orgIds = new ArrayList<>();
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                    nodeQualityListQuery.setOrgIdList(orgIds);
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds.add(user.getOrgId());
                    nodeQualityListQuery.setOrgIdList(orgIds);
                }
            }
            if (nodeQualityListQuery.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(nodeQualityListQuery.getOrgId(), user);
                nodeQualityListQuery.setOrgIdList(orgIds);
            }


            if (StringUtils.isNotEmpty(nodeQualityListQuery.getSortName()) && StringUtils.isNotEmpty(nodeQualityListQuery.getSort())) {
                nodeQualityListQuery.setOrderStr(nodeQualityListQuery.getSortName() + " " + nodeQualityListQuery.getSort());
            } else {
                nodeQualityListQuery.setOrderStr("qualityDuration desc");
            }
            if (nodeQualityListQuery.getType() == null) {
                return new Result<>(MessageEnum.SUCCESS_QUERY,
                        new PageList(Collections.EMPTY_LIST, new Paginator(nodeQualityListQuery.getPageNo(), nodeQualityListQuery.getPageSize(), 0)));
            }
            Map<String, Object> pageList = nodeQualityService.getTaskAnalysisListTempOptimize(nodeQualityListQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);
        } catch (Exception e) {
            logger.error("查询任务分析列表出错 , error=> ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 导出全部excel数据
     *
     * @param request
     * @param response
     * @param
     * @return
     */
    /*@GetMapping("/exportTaskAnalysis")
    public void exportTaskAnalysis(HttpServletRequest request, HttpServletResponse response, NodeQualityListQuery nodeQualityListQuery) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("nodeQuality.LSID");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");//file_name = URLEncoder.encode(file_name,"UTF-8");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //title
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("analysis.link"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
            titleList.add(localeMessage.getMessage("analysis.NOTA"));
            Integer eventType = 1;
            if (nodeQualityListQuery.getType().equals(eventType)) {
                titleList.add(localeMessage.getMessage("nodeQuality.NOAE"));
            } else {
                titleList.add(localeMessage.getMessage("analysis.NOAF"));
            }
            titleList.add(localeMessage.getMessage("linkQuality.CNOI"));//中断次数
            titleList.add(localeMessage.getMessage("nodeQuality.AID"));
            titleList.add(localeMessage.getMessage("analysis.CID"));
            titleList.add(localeMessage.getMessage("linkQuality.ISD"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.CNOD"));//劣化次数
            titleList.add(localeMessage.getMessage("nodeQuality.ADOD"));
            titleList.add(localeMessage.getMessage("linkQuality.ATOD"));
            titleList.add(localeMessage.getMessage("linkQuality.DST"));
            titleList.add(localeMessage.getMessage("nodeQuality.CDOQD"));
            titleList.add(localeMessage.getMessage("nodeQuality.QDST"));
            Result<?> result = getTaskAnalysisList(request, nodeQualityListQuery);
            if ((result.getCode() != MessageEnum.SUCCESS.code())) {
                return;
            }
            Map<String, Object> pages = (Map<String, Object>) result.getData();
            List<VNodeQualityInfo> nodeQualityInfoList = castList(pages.get("records"), VNodeQualityInfo.class);
            List<List<Object>> excleList = new ArrayList<List<Object>>(nodeQualityInfoList.size());
            for (VNodeQualityInfo nodeQualityInfo : nodeQualityInfoList) {
                List<Object> list = new ArrayList<Object>();
                list.add(nodeQualityInfo.getPreIp() + "-" + nodeQualityInfo.getCurIp());
                list.add(nodeQualityInfo.getProbeIp());
                list.add(nodeQualityInfo.getDestIpNum());
                list.add(nodeQualityInfo.getAffectEventNum());
                list.add(nodeQualityInfo.getEventNum());
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getBrokenAverageDuration() == null ? 0 : nodeQualityInfo.getBrokenAverageDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getBrokenDuration() == null ? 0 : nodeQualityInfo.getBrokenDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getBrokenAllDuration() == null ? 0 : nodeQualityInfo.getBrokenAllDuration())));
                list.add(nodeQualityInfo.getDegradationEventNum());
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getDegradationAverageDuration() == null ? 0 : nodeQualityInfo.getDegradationAverageDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getDegradationDuration() == null ? 0 : nodeQualityInfo.getDegradationDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getDegradationAllDuration() == null ? 0 : nodeQualityInfo.getDegradationAllDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getQualityDuration() == null ? 0 : nodeQualityInfo.getQualityDuration())));
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getQualityAllDuration() == null ? 0 : nodeQualityInfo.getQualityAllDuration())));

                excleList.add(list);
            }

            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("nodeQuality.LSID"));
            ExcelUtils.writeDataToWorkbook(titleList, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ee) {

                }
            }
        }

    }*/




   /* @GetMapping("/exportTaskAnalysis")
    public void exportTaskAnalysis(HttpServletRequest request, HttpServletResponse response, NodeQualityListQuery nodeQualityListQuery) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("nodeQuality.LSID");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");//file_name = URLEncoder.encode(file_name,"UTF-8");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //title
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("analysis.link"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.impactTasks"));
            Integer eventType = 1;
            if (nodeQualityListQuery.getType().equals(eventType)) {
                titleList.add(localeMessage.getMessage("nodeQuality.NOAE"));
            } else {
                titleList.add(localeMessage.getMessage("analysis.NOAF"));
            }
//            titleList.add(localeMessage.getMessage("nodeQuality.CNOI"));//中断次数
            titleList.add(localeMessage.getMessage("nodeQuality.export.brokenOverlyingCount"));//中断叠加次数
            titleList.add(localeMessage.getMessage("nodeQuality.export.brokenOverlyingDuration"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.delayDegradationOverlyingCount"));//时延劣化叠加次数
            titleList.add(localeMessage.getMessage("nodeQuality.export.delayDegradationOverlyingDuration"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.packetLossDegradationOverlyingCount"));//丢包劣化叠加次数
            titleList.add(localeMessage.getMessage("nodeQuality.export.packetLossDegradationOverlyingDuration"));


            Result<?> result = getTaskAnalysisList(request, nodeQualityListQuery);
            if ((result.getCode() != MessageEnum.SUCCESS.code())) {
                return;
            }
            *//*MyPage<VNodeQualityInfo> pages = (MyPage<VNodeQualityInfo>) result.getData();*//*
            Map<String, Object> pages = (Map<String, Object>) result.getData();
            List<VNodeQualityInfoOptimize> nodeQualityInfoList = castList(pages.get("records"), VNodeQualityInfoOptimize.class);
            List<List<Object>> excleList = new ArrayList<List<Object>>(nodeQualityInfoList.size());
            for (VNodeQualityInfoOptimize nodeQualityInfo : nodeQualityInfoList) {
                List<Object> list = new ArrayList<Object>();
                list.add(nodeQualityInfo.getPreIp() + "-" + nodeQualityInfo.getCurIp());
                list.add(nodeQualityInfo.getProbeIp());
                list.add(nodeQualityInfo.getTaskCount());
                list.add(nodeQualityInfo.getEventAlarmCount());
                list.add(nodeQualityInfo.getBrokenCount());
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getBrokenDuration() == null ? 0 : nodeQualityInfo.getBrokenDuration())));
                list.add(nodeQualityInfo.getDelayCount());
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getDelayDuration() == null ? 0 : nodeQualityInfo.getDelayDuration())));
                list.add(nodeQualityInfo.getPackLossCount());
                list.add(secondToDate(Long.valueOf(nodeQualityInfo.getPackLossDuration() == null ? 0 : nodeQualityInfo.getPackLossDuration())));

                excleList.add(list);
            }

            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("nodeQuality.LSID"));
            ExcelUtils.writeDataToWorkbook(titleList, excleList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ee) {

                }
            }
        }

    }*/


    @GetMapping("/exportTaskAnalysis")
    public void exportTaskAnalysis(HttpServletRequest request, HttpServletResponse response, NodeQualityListQuery nodeQualityListQuery) {
        OutputStream os = null;
        Workbook book = null;
        try {
            String fileName = localeMessage.getMessage("nodeQuality.LSID");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr;
            String userAgent = Optional.ofNullable(request.getHeader("user-agent")).orElse("").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            // title
            List<String> titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("analysis.link"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.SourceIP"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.impactTasks"));
            Integer eventType = 1;
            if (Objects.equals(nodeQualityListQuery.getType(), eventType)) {
                titleList.add(localeMessage.getMessage("nodeQuality.NOAE"));
            } else {
                titleList.add(localeMessage.getMessage("analysis.NOAF"));
            }
            titleList.add(localeMessage.getMessage("nodeQuality.export.brokenOverlyingCount"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.brokenOverlyingDuration"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.delayDegradationOverlyingCount"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.delayDegradationOverlyingDuration"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.packetLossDegradationOverlyingCount"));
            titleList.add(localeMessage.getMessage("nodeQuality.export.packetLossDegradationOverlyingDuration"));

            Result<?> result = getTaskAnalysisList(request, nodeQualityListQuery);
            if ((result.getCode() != MessageEnum.SUCCESS.code())) {
                return;
            }

            Map<String, Object> pages = (Map<String, Object>) result.getData();
            List<VNodeQualityInfoOptimize> nodeQualityInfoList = castList(pages.get("records"), VNodeQualityInfoOptimize.class);
            if (nodeQualityInfoList == null) {
                nodeQualityInfoList = Collections.emptyList();
            }

            // 创建 workbook 和 sheet
            book = new XSSFWorkbook();
            org.apache.poi.ss.usermodel.Sheet sheet = book.createSheet(localeMessage.getMessage("nodeQuality.LSID"));

            // 设置列宽：200（字符宽度单位，POI 使用 1/256 个字符）
            int cols = titleList.size();
            for (int i = 0; i < cols; i++) {
                sheet.setColumnWidth(i, 6000);
            }

            // 表头样式：加粗黑色，居中，边框加粗黑色
            org.apache.poi.ss.usermodel.Font headerFont = book.createFont();
            headerFont.setBold(true);
            headerFont.setColor(org.apache.poi.ss.usermodel.IndexedColors.BLACK.getIndex());
            headerFont.setFontHeightInPoints((short) 12);

            org.apache.poi.ss.usermodel.CellStyle headerStyle = book.createCellStyle();
            headerStyle.setFont(headerFont);
            headerStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            headerStyle.setVerticalAlignment(org.apache.poi.ss.usermodel.VerticalAlignment.CENTER);
            headerStyle.setWrapText(true);
            // 写表头
            org.apache.poi.ss.usermodel.Row headerRow = sheet.createRow(0);
            headerRow.setHeightInPoints(25);
            for (int i = 0; i < titleList.size(); i++) {
                org.apache.poi.ss.usermodel.Cell cell = headerRow.createCell(i);
                cell.setCellValue(titleList.get(i));
                cell.setCellStyle(headerStyle);
            }
            // 数据单元格样式：黑色细边框
            org.apache.poi.ss.usermodel.Font dataFont = book.createFont();
            org.apache.poi.ss.usermodel.CellStyle dataStyle = book.createCellStyle();
            dataStyle.setAlignment(org.apache.poi.ss.usermodel.HorizontalAlignment.CENTER);
            // 写数据行
            int rowIndex = 1;
            for (VNodeQualityInfoOptimize nodeQualityInfo : nodeQualityInfoList) {
                org.apache.poi.ss.usermodel.Row row = sheet.createRow(rowIndex++);
                int cellIndex = 0;

                org.apache.poi.ss.usermodel.Cell c0 = row.createCell(cellIndex++);
                c0.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getPreIp()).orElse("") + "-" + Optional.ofNullable(nodeQualityInfo.getCurIp()).orElse("")));
                c0.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c1 = row.createCell(cellIndex++);
                c1.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getProbeIp()).orElse("")));
                c1.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c2 = row.createCell(cellIndex++);
                c2.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getTaskCount()).orElse(0)));
                c2.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c3 = row.createCell(cellIndex++);
                c3.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getEventAlarmCount()).orElse(0)));
                c3.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c4 = row.createCell(cellIndex++);
                c4.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getBrokenCount()).orElse(0)));
                c4.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c5 = row.createCell(cellIndex++);
                c5.setCellValue(secondToDate((double) (Optional.ofNullable(nodeQualityInfo.getBrokenDuration()).orElse(0))));
                c5.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c6 = row.createCell(cellIndex++);
                c6.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getDelayCount()).orElse(0)));
                c6.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c7 = row.createCell(cellIndex++);
                c7.setCellValue(secondToDate((double) (Optional.ofNullable(nodeQualityInfo.getDelayDuration()).orElse(0))));
                c7.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c8 = row.createCell(cellIndex++);
                c8.setCellValue(String.valueOf(Optional.ofNullable(nodeQualityInfo.getPackLossCount()).orElse(0)));
                c8.setCellStyle(dataStyle);

                org.apache.poi.ss.usermodel.Cell c9 = row.createCell(cellIndex++);
                c9.setCellValue(secondToDate((double) (Optional.ofNullable(nodeQualityInfo.getPackLossDuration()).orElse(0))));
                c9.setCellStyle(dataStyle);
            }

            os = response.getOutputStream();
            book.write(os);
            os.flush();
        } catch (Exception e) {
            e.printStackTrace();
        } finally {
            if (book != null) {
                try {
                    book.close();
                } catch (Exception ignored) { }
            }
            if (os != null) {
                try {
                    os.flush();
                    os.close();
                } catch (Exception ignored) { }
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
        return null;
    }

    /**
     * 秒转换天时分秒
     *
     * @param second
     * @return
     */
    public String secondToDate(double second) {
        Long time = new Long(new Double(second).longValue());
        String strTime = null;
        Long days = time / (60 * 60 * 24);
        Long hours = (time % (60 * 60 * 24)) / (60 * 60);
        Long minutes = (time % (60 * 60)) / 60;
        Long seconds = time % 60;
        if (days > 0) {
            strTime = days + localeMessage.getMessage("alarmDegradationPath.sky") + hours + localeMessage.getMessage("alarmDegradationPath.Hour") + minutes + localeMessage.getMessage("nodeQuality.minute");
        } else if (hours > 0) {
            strTime = hours + localeMessage.getMessage("alarmDegradationPath.Hour") + minutes + localeMessage.getMessage("nodeQuality.minute");
        } else if (minutes > 0) {
            strTime = minutes + localeMessage.getMessage("nodeQuality.minute") + seconds + localeMessage.getMessage("alarmDegradationPath.Second");
        } else {
            strTime = second + localeMessage.getMessage("alarmDegradationPath.Second");
        }
        return strTime;
    }

    /**
     * 链路任务分析事件列表
     *
     * @param nodeQualityEventListQuery
     * @return
     */
    @PostMapping(value = "/getTaskEventList")
//    
    
    public Result<?> getTaskEventList(HttpServletRequest request,
                                      @RequestBody NodeQualityEventListQuery nodeQualityEventListQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            //权限
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                nodeQualityEventListQuery.setCreatorId(user.getId());
            }
            if(Objects.nonNull(nodeQualityEventListQuery.getTaskId())){
                List<Integer> taskIds = nodeQualityEventListQuery.getTaskIds();
                if(CollectionUtils.isEmpty(taskIds)){
                    taskIds = new ArrayList<>();
                }
                taskIds.add(nodeQualityEventListQuery.getTaskId());
                nodeQualityEventListQuery.setTaskIds(taskIds);
            }
            if (StringUtils.isNotBlank(nodeQualityEventListQuery.getTaskidsStr())) {
                List<Integer> taskIds = new ArrayList<>();
                if(!CollectionUtils.isEmpty(nodeQualityEventListQuery.getTaskIds())){
                    taskIds.addAll(nodeQualityEventListQuery.getTaskIds());
                }
                taskIds.addAll(Arrays.stream(nodeQualityEventListQuery.getTaskidsStr().split(",")).map(Integer::parseInt).collect(Collectors.toList()));
                nodeQualityEventListQuery.setTaskIds(taskIds);
            }
            List<Integer> orgIds = new ArrayList<>();
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    orgIds.add(user.getOrgId());
                }
            }
            nodeQualityEventListQuery.setOrgIdList(orgIds);
            Integer queryTargetNumber = nodeQualityEventListQuery.getQueryTargetNumber();
            Object pages = MapUtil.empty();
            if (Objects.nonNull(queryTargetNumber) && TypeEnum.TYPE1.code() == queryTargetNumber) {
                // 影响目标数据列表
                pages = nodeQualityTargetNumberService.getTaskEventList(nodeQualityEventListQuery);
            } else {
                pages = nodeQualityService.getTaskEventList(nodeQualityEventListQuery);
            }
            return new Result<>(MessageEnum.SUCCESS, pages);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询链路任务分析事件列表出错! ={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 链路任务分析事件列表导出
     *
     * @param nodeQualityEventListQuery
     * @return
     */
    @PostMapping(value = "/exportTaskEventList")
    
    public void exportTaskEventList(HttpServletRequest request, HttpServletResponse response,
                                    @RequestBody NodeQualityEventListQuery nodeQualityEventListQuery) throws Exception {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new Exception(MessageEnum.LOGIN_NO.lable());
            }
            //权限
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                nodeQualityEventListQuery.setCreatorId(user.getId());
            }
            Integer queryTargetNumber = nodeQualityEventListQuery.getQueryTargetNumber();
            if (Objects.nonNull(queryTargetNumber) && TypeEnum.TYPE1.code() == queryTargetNumber) {
                // 导出excel
                nodeQualityTargetNumberService.exportTaskEventList(nodeQualityEventListQuery, response);
            }else {
                if(Objects.nonNull(nodeQualityEventListQuery.getTaskId())){
                    List<Integer> taskIds = nodeQualityEventListQuery.getTaskIds();
                    if(CollectionUtils.isEmpty(taskIds)){
                        taskIds = new ArrayList<>();
                    }
                    taskIds.add(nodeQualityEventListQuery.getTaskId());
                    nodeQualityEventListQuery.setTaskIds(taskIds);
                }
                // 导出excel
                nodeQualityService.exportTaskEventList(nodeQualityEventListQuery, response);
            }

        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询链路任务分析事件列表出错! ={}", e.getMessage());
            throw new Exception(MessageEnum.FAIL.lable());
        }
    }

}
