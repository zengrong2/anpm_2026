package com.wdkj.plugs.rpquality.web;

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
import com.wdkj.plugs.model.bo.SnmpQualityQuery;
import com.wdkj.plugs.model.bo.TaskEventListQuery;
import com.wdkj.plugs.model.vo.VSnmpEventInfo;
import com.wdkj.plugs.model.vo.VSnmpQualityInfo;
import com.wdkj.plugs.model.vo.VSnmpQualityMap;
import com.wdkj.plugs.rpquality.service.ISnmpQualityService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.sort.RpEventSortFieldEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

import static com.wdkj.plugs.utils.constant.BaseConstant.LIKE_GECKO;
import static com.wdkj.plugs.utils.constant.BaseConstant.MSIE;

/**
 * @author zj
 */

@RestController
@RequestMapping(value = "/rpquality")
public class SnmpQualityController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SnmpQualityController.class);

    @Autowired
    private ISnmpQualityService snmpQualityService;
    @Autowired
    public IOrgQueryService orgQueryService;

    @PostMapping("/selectData")
//    
    
    
    public Result<VSnmpQualityMap> selectData(SnmpQualityQuery snmpQualityQuery, HttpServletRequest request) {
        Result<VSnmpQualityMap> result = new Result<>();
        try {
            /**
             * 获取当前用户机构权限
             */
            User user = Context.getCurrentUser(request);
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    snmpQualityQuery.setOrgIds(user.getOrg().getChildrenIds());
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    snmpQualityQuery.setUserId(user.getId());
                }
            }
            if (snmpQualityQuery.getOrgId() != null) {
                snmpQualityQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(snmpQualityQuery.getOrgId(), user));
            }
            VSnmpQualityMap vSnmpQualityMap = snmpQualityService.selectDatas(snmpQualityQuery);
            result.setData(vSnmpQualityMap);
            result.setCode(MessageEnum.SUCCESS.code());
            return result;
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("查询中继质差分析统计接口异常={}", e.getMessage());
            return new Result(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable(), result);
        }
    }

    /**
     * 查询中继统计指标
     * 可分页查询
     *
     * @return Result
     */
    @PostMapping("/selectLinkCountIndexData")
//    
    
    
    public Result<MyPage<VSnmpQualityInfo>> selectLinkCountIndexData(Integer pageNo, Integer pageSize,
                                                                     SnmpQualityQuery snmpQualityQuery, HttpServletRequest request) {

        Result result = new Result<>();
        try {
            if (pageNo == null || pageNo <= 0) {
                pageNo = 1;
            }

            if (pageSize == null || pageSize <= 0) {
                pageSize = 10;
            }
            if (StringUtils.isEmpty(snmpQualityQuery.getFieldName()) && StringUtils.isEmpty(snmpQualityQuery.getOrderBy())) {
                snmpQualityQuery.setFieldName("interruptTimeCountNum");
                snmpQualityQuery.setOrderBy("desc");
            }

            User user = Context.getCurrentUser(request);
            if (snmpQualityQuery.getOrgId() != null) {
                snmpQualityQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(snmpQualityQuery.getOrgId(), user));
            }
            if (user != null) {
                if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                } else {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        snmpQualityQuery.setOrgIds(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        snmpQualityQuery.setUserId(user.getId());
                    }
                }
            }


            VSnmpQualityMap resultPage = snmpQualityService.selectLinkCountIndexData(pageNo, pageSize, snmpQualityQuery);
            result.setCode(MessageEnum.SUCCESS.code());
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setData(resultPage);
        } catch (Exception e) {
            logger.error("查询中继统计指标列表异常 error =>", e);
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
        }
        return result;
    }

    /**
     * 查询链路详情
     * 可分页查询
     *
     * @return
     */
    @PostMapping("/selectLinkEvent")
//    
    
    
    public Result<MyPage<VSnmpEventInfo>> selectLinkEvent(HttpServletRequest request,
                                                          @RequestBody SnmpQualityQuery snmpQualityQuery) {
        if (snmpQualityQuery.getPageNo() == null || snmpQualityQuery.getPageSize() == null) {
            return new Result(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR);
        }
        try {
            //权限
            User user = Context.getCurrentUser(request);
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                snmpQualityQuery.setUserId(user.getId());
            }
            if (!SortFieldVerifyUtils.contrast(RpEventSortFieldEnum.getList(), snmpQualityQuery.getFieldName(), snmpQualityQuery.getOrderBy())) {
                snmpQualityQuery.setFieldName(null);
                snmpQualityQuery.setOrderBy(null);
            }
            //获取数据
            MyPage<VSnmpEventInfo> resultPage = snmpQualityService.selectEventData(snmpQualityQuery.getPageNo(), snmpQualityQuery.getPageSize(), snmpQualityQuery, snmpQualityQuery.getTaskId());
            Result result = new Result<>();
            result.setCode(MessageEnum.SUCCESS.code());
            result.setMsg(MessageEnum.SUCCESS.lable());
            result.setData(resultPage);
            return result;
        } catch (Exception e) {
            logger.error("查询单个链路事件列表异常 error=>", e);
            return new Result(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /**
     * 导出任务分析事件列表
     *
     * @param export
     * @return
     */
    @PostMapping(value = "/exportLinkEvent")
    
    public void exportTaskEventList(HttpServletRequest request,
                                    HttpServletResponse response,
                                    @RequestBody SnmpQualityQuery export) throws Exception {
        if (export.getPageNo() == null || export.getPageSize() == null) {
            throw new Exception(MessageEnum.LOGIN_NO.lable());
        }
        try {
            //权限
            User user = Context.getCurrentUser(request);
            if (user != null && !Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName()) && Role.AUTH_PERM_SELF == user.getRoleRange().intValue()) {
                export.setUserId(user.getId());
            }
            if (!SortFieldVerifyUtils.contrast(RpEventSortFieldEnum.getList(), export.getFieldName(), export.getOrderBy())) {
                export.setFieldName(null);
                export.setOrderBy(null);
            }
                // 生成Excel流文件
            snmpQualityService.exportTaskEventList(export, response);

        } catch (Exception e) {
            logger.error("查询单个链路事件列表异常 error=>", e);
            throw new Exception(MessageEnum.FAIL.lable());
        }
    }

    @GetMapping("/exportRelayExcel")
//	
    
    
    public void exportRelayExcel(HttpServletResponse response, HttpServletRequest request, Integer pageNo, Integer pageSize, SnmpQualityQuery snmpQualityQuery) {
        OutputStream os = null;
        try {

            pageNo = 1;
            pageSize = 100000;
            snmpQualityQuery.setPageNo(pageNo);
            snmpQualityQuery.setPageSize(pageSize);
            String fileName = localeMessage.getMessage("rpQuality.RPQR");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = null;
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.toString().getBytes(), "ISO-8859-1");//file_name = URLEncoder.encode(file_name,"UTF-8");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

            //write excel file
            //1、title
            List<String> titles = new ArrayList<>();
            titles.add(localeMessage.getMessage("analysis.TrunkName"));
            titles.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titles.add(localeMessage.getMessage("rpQuality.LocalDeviceIP"));
            titles.add(localeMessage.getMessage("analysis.LocalAddress"));
            titles.add(localeMessage.getMessage("analysis.PeerAddress"));
            titles.add(localeMessage.getMessage("rpHealthy.PeerAlias"));
            titles.add(localeMessage.getMessage("analysis.availability"));
            titles.add(localeMessage.getMessage("analysis.ExcellentRate"));
            titles.add(localeMessage.getMessage("pathHealthy.CNOI"));
            titles.add(localeMessage.getMessage("analysis.CID"));
            titles.add(localeMessage.getMessage("nodeQuality.AID"));
            // 时延劣化
            titles.add(localeMessage.getMessage("pathHealthy.CNOD"));
            titles.add(localeMessage.getMessage("pathHealthy.ATOD"));
            titles.add(localeMessage.getMessage("pathHealthy.ADOD"));
            // 丢包劣化
            titles.add(localeMessage.getMessage("pathHealthy.PLCNOD"));
            titles.add(localeMessage.getMessage("pathHealthy.PLATOD"));
            titles.add(localeMessage.getMessage("pathHealthy.PLADOD"));

            //2、data
            List<VSnmpQualityInfo> infoList = new ArrayList<>();
            snmpQualityQuery.setExportState(true);
            Result result = selectLinkCountIndexData(pageNo, pageSize, snmpQualityQuery, request);

            VSnmpQualityMap data = (VSnmpQualityMap) result.getData();
            if (data == null) {
                return;
            }

            MyPage<VSnmpQualityInfo> resultPage = (MyPage<VSnmpQualityInfo>) data.getPages();
            if (resultPage == null) {
                return;
            }
            infoList = (List<VSnmpQualityInfo>) resultPage.getRecords();

            List<List<Object>> dataList = new ArrayList<>();
            for (int i = 0; i < infoList.size(); i++) {
                List<Object> tempList = new ArrayList<>();
                VSnmpQualityInfo cityNetLinkCount = infoList.get(i);
                tempList.add(cityNetLinkCount.getSourceName());
                tempList.add(cityNetLinkCount.getOrgName());
                tempList.add(cityNetLinkCount.getDevIp());
                tempList.add(cityNetLinkCount.getSourceIp());
                tempList.add(cityNetLinkCount.getDestIp());
                tempList.add(cityNetLinkCount.getDestName());
                tempList.add(cityNetLinkCount.getUsableRate() + "%");
                tempList.add(null != cityNetLinkCount.getGoodRate() ? cityNetLinkCount.getGoodRate() : 0 + "%");
                Integer brokenCount = cityNetLinkCount.getBrokenCount();
                Integer totalDegradationCount = cityNetLinkCount.getTotalDegrCount();
                Integer packetLossDegradationCount = cityNetLinkCount.getPacketLossDegradationCount();
                tempList.add(brokenCount == null ? 0 : brokenCount);
                tempList.add(cityNetLinkCount.getInterruptTimeCountNum() != null ? DateUtil.secondToTime(Long.parseLong(cityNetLinkCount.getInterruptTimeCountNum() + "")) : 0);
                tempList.add(DateUtil.secondToTime(cityNetLinkCount.getAvgBrokenLongTime()));
                tempList.add(totalDegradationCount == null ? 0 : totalDegradationCount);
                tempList.add(cityNetLinkCount.getInferTimeCountNum() != null ? DateUtil.secondToTime(Long.parseLong(cityNetLinkCount.getInferTimeCountNum() + "")) : 0);
                tempList.add(DateUtil.secondToTime(cityNetLinkCount.getAvgDegrLongTime()));

                tempList.add(packetLossDegradationCount == null ? 0 : packetLossDegradationCount);
                tempList.add(cityNetLinkCount.getPacketLossDegradationDuration() != null ? DateUtil.secondToTime(Long.parseLong(cityNetLinkCount.getPacketLossDegradationDuration() + "")) : 0);
                tempList.add(DateUtil.secondToTime(cityNetLinkCount.getAvgPacketLossDegradationTime()));


                dataList.add(tempList);
            }
            os = response.getOutputStream();

            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("rpQuality.RPQR"));
            ExcelUtils.writeDataToWorkbook(titles, dataList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();

        } catch (Exception ee) {
            logger.error("导出中继质差分析列表异常 error => ", ee);
        } finally {
            //关闭文件流
            try {
                if (os != null) {
                    os.flush();
                    os.close();
                }
            } catch (Exception ee) {
            }
        }


    }
}
