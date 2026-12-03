package com.wdkj.plugs.rppath.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SnmpExportQuary;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.vo.VSnmpIpPairVo;
import com.wdkj.plugs.rppath.service.IRpPathService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.DevFactoryEnum;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.flow.DataUnitUtils;
import com.wdkj.plugs.utils.string.StringUtils;
import com.wdkj.plugs.utils.trend.TrendUtils;




import org.apache.poi.hssf.usermodel.HSSFCellStyle;
import org.apache.poi.hssf.usermodel.HSSFFont;
import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.util.CellRangeAddress;
import org.apache.poi.xssf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * snmp监测控制器类
 */
@RestController
@RequestMapping("/rppath")

public class RpPathController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(RpPathController.class);
    @Autowired
    public IOrgQueryService orgQueryService;

    @Resource
    private IRpPathService rpPathService;

    /**
     * 设备ip,时间段，开始时间，结束时间，源ip,目标ip,限制不能超过30天
     *
     * @return
     */
    @PostMapping("/getTrend")
    
    public Result<?> getTrend(SnmpQuery snmpQuery) {
        try {
            LocalDateTime beginTime = snmpQuery.getBeginTime();
            LocalDateTime endTime = snmpQuery.getEndTime();
            if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
            }
            VSnmpIpPairVo trend = rpPathService.getTrend(snmpQuery);
            if(Objects.nonNull(trend)){
                // 替换成用户输入的值
                trend.copyAttribute();
            }
            return new Result(MessageEnum.SUCCESS, trend);
        } catch (Exception e) {
            logger.error("getDevIpList Error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/getDevIpList")
    
    
    public Result<?> getDevIpList(HttpServletRequest request, Integer factory, Integer orgId) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (Objects.isNull(orgId)) {
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        creatorId = user.getId();
                    }
                }
            } else {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
                orgId = null;
            }

            //获得组织id集合
            List<String> ipList = rpPathService.getDevIpList(factory, orgId, orgIds, creatorId);
            return new Result<>(MessageEnum.SUCCESS, ipList);
        } catch (Exception e) {
            logger.error("getDevIpList Error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查询snmp监测趋势列表
     *
     * @date 2021/3/25
     */
    @PostMapping("/getTrendList")
    
    public Result<?> getTrendList(@RequestBody SnmpQuery snmpQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (snmpQuery.getOrgId() != null) {
                snmpQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(snmpQuery.getOrgId(), user));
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
            snmpQuery.setOrgIds(orgIds);
            snmpQuery.setCreatorId(creatorId);
            LocalDateTime beginTime = snmpQuery.getBeginTime();
            LocalDateTime endTime = snmpQuery.getEndTime();
            if (Duration.between(beginTime, endTime).toHours() > FIGURE_12) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.SNMP_TIME_PARAM_ERROR.lable());
            }

            PageList<VSnmpIpPairVo> list = rpPathService.getTrendList(snmpQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), snmpQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("查询snmp监测趋势列表失败：error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 通过linkId查询snmp监测趋势列表
     *
     * @date 2021/3/25
     */
    @PostMapping("/getTrendListByLinkId")
    
    public Result<?> getTrendListByLinkId(SnmpQuery snmpQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }

            if (snmpQuery.getBeginTime() == null) {
                return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("backup.PETCST"));
            }
            if (snmpQuery.getEndTime() == null) {
                return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("model.PETCET"));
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
            if (Objects.nonNull(snmpQuery.getBeginTime()) && Objects.nonNull(snmpQuery.getEndTime())) {
                if (Duration.between(snmpQuery.getBeginTime(), snmpQuery.getEndTime()).toDays() > FIGURE_62) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            DateTimeFormatter formatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
            String beginTime = formatter.format(snmpQuery.getBeginTime());
            String endTime = formatter.format(snmpQuery.getEndTime());
            // level 4 秒， 3 秒(仅高频ping适用)，2 分钟，1 小时，0 天
            TrendUtils.QUERY_LEVEL level = TrendUtils.getNewLevelByQueryTimeAndTrendType(beginTime, endTime, TrendUtils.DELAYLOSE_TREND_TYPE, false);
            snmpQuery.setLevel(level.ordinal());
            snmpQuery.setOrgIds(orgIds);
            snmpQuery.setCreatorId(creatorId);
            VSnmpIpPairVo vSnmpIpPairVo = rpPathService.getTrendListByLinkId(snmpQuery);
            return new Result<>(MessageEnum.SUCCESS, vSnmpIpPairVo);
        } catch (Exception e) {
            logger.error("查询snmp监测趋势列表失败：error=>", e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @GetMapping("/exportSnmpTrend")
    
    public void exportSnmpTrend(SnmpQuery snmpQuery, SnmpExportQuary snmpExportQuary, HttpServletRequest request, HttpServletResponse response) {
        OutputStream out = null;
        try {
            VSnmpIpPairVo trend = rpPathService.getTrend(snmpQuery);
            //准备导出
            VSnmpIpPairVo snmpIpPairVo = rpPathService.getRepeatInfo(snmpQuery.getLinkId(),snmpQuery);
            if (Objects.isNull(snmpIpPairVo)) {
                snmpIpPairVo = new VSnmpIpPairVo();
            }else{
                // 替换成 用户输入的值
                snmpIpPairVo.copyAttribute();
            }
            XSSFWorkbook workbook = new XSSFWorkbook();
            if (snmpIpPairVo.getOrgId() != null) {
                String orgName = rpPathService.getOrgNameById(snmpIpPairVo.getOrgId());
                snmpExportQuary.setOrgName(orgName);
            }
            createDelayLossSheet(snmpQuery, snmpExportQuary, trend, workbook, snmpIpPairVo);
            createFlowSheet(snmpQuery, snmpExportQuary, trend, workbook, snmpIpPairVo);

            String fileName = localeMessage.getMessage("rpPath.snmpMonitoring") + DateUtil.getNowTime() + "-" + (int) ((Math.random() * 9 + 1) * 1000) + ".xlsx";
            //解决不同浏览器下载文件名乱码
            String agent = request.getHeader("User-Agent");
            String finalFileName = null;
            if (null != agent && -1 != agent.indexOf(MSIE_UP) || null != agent
                    && -1 != agent.indexOf("Trident") || null != agent && -1 != agent.indexOf("Edge")
            ) {//解决IE/edge浏览器中文乱码
                finalFileName = URLEncoder.encode(fileName, "UTF8");
            } else {//其他浏览器中文乱码
                finalFileName = new String(fileName.getBytes("GBK"), "iso-8859-1");
            }
            //设置头部信息
            response.setHeader("Content-disposition", "attachment;filename=" + finalFileName);
            out = response.getOutputStream();
            workbook.write(out);

        } catch (Exception e) {
            logger.error("导出snmp监测数据失败 eroor=>", e);
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    logger.error("os流关闭失败 error=>", e);
                }
            }
        }
    }

    private void createFlowSheet(SnmpQuery snmpQuery, SnmpExportQuary snmpExportQuary, VSnmpIpPairVo trend, XSSFWorkbook workbook, VSnmpIpPairVo snmpIpPairVo) {
        String sheetName = localeMessage.getMessage("rpPath.FlowRateInformation");
        XSSFSheet sheet = workbook.createSheet(sheetName);

        XSSFRow rowHead = sheet.createRow(0);
        //创建标题行
        XSSFCell cell = rowHead.createCell(0);
        //设置列宽
        sheet.setColumnWidth(0, 60 * 30);
        sheet.setColumnWidth(1, 190 * 30);
        sheet.setColumnWidth(2, 130 * 30);
        sheet.setColumnWidth(3, 150 * 30);

        cell.setCellValue(localeMessage.getMessage("rpPath.SOI"));
        //合并列
        for (int i = 0; i < FIGURE_8; i++) {
            sheet.addMergedRegion(new CellRangeAddress(i, i, 0, 3));
        }
        sheet.createFreezePane(4, 10, 4, 10);
        //设置字体样式
        XSSFCellStyle cellStyle = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        //设置粗体
        font.setBoldweight(HSSFFont.BOLDWEIGHT_BOLD);
        cellStyle.setFont(font);
        cell.setCellStyle(cellStyle);
        //创建标题行
        sheet.createRow(1).createCell(0).setCellValue(localeMessage.getMessage("rpPath.mechanism") + (snmpExportQuary.getOrgName() == null ? "" : snmpExportQuary.getOrgName()));
//        sheet.createRow(2).createCell(0).setCellValue("运营商：" + (snmpExportQuary.getOperatorName() == null ? "" : snmpExportQuary.getOperatorName()));
        sheet.createRow(2).createCell(0).setCellValue(localeMessage.getMessage("rpPath.CollectionDevice") + (snmpQuery.getDevIp() == null ? "" : snmpQuery.getDevIp()));
        sheet.createRow(3).createCell(0).setCellValue(localeMessage.getMessage("rpPath.CEM") + (snmpIpPairVo.getDevFactory() == null ? "" : snmpIpPairVo.getDevFactory()));
        sheet.createRow(4).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalAddress") + (snmpQuery.getSrcIp() == null ? "" : snmpQuery.getSrcIp()));
        sheet.createRow(5).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalAlias") + (snmpIpPairVo.getSrcName() == null ? "" : snmpIpPairVo.getSrcName()));
        sheet.createRow(6).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalDeviceName") + (snmpIpPairVo.getDevName() == null ? "" : snmpIpPairVo.getDevName()));
        sheet.createRow(7).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalPortNumber") + (snmpIpPairVo.getDevPort() == null ? "" : snmpIpPairVo.getDevPort()));

        //设置边框
        XSSFCellStyle style = workbook.createCellStyle();
        //设置粗体字体
        style.setFont(font);
        // 设置背景色
        style.setFillForegroundColor(HSSFColor.GREY_25_PERCENT.index);
        style.setFillPattern(HSSFCellStyle.SOLID_FOREGROUND);
        //设置底边框;
        style.setBorderBottom(HSSFCellStyle.BORDER_THIN);
        //设置底边框颜色;
        style.setBottomBorderColor(HSSFColor.BLACK.index);
        //设置左边框;
        style.setBorderLeft(HSSFCellStyle.BORDER_THIN);
        //设置左边框颜色;
        style.setLeftBorderColor(HSSFColor.BLACK.index);
        //设置右边框;
        style.setBorderRight(HSSFCellStyle.BORDER_THIN);
        //设置右边框颜色;
        style.setRightBorderColor(HSSFColor.BLACK.index);
        //设置顶边框;
        style.setBorderTop(HSSFCellStyle.BORDER_THIN);
        //设置顶边框颜色;
        style.setTopBorderColor(HSSFColor.BLACK.index);
        //水平居中
        style.setAlignment(HorizontalAlignment.CENTER);
        //垂直居中
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        XSSFRow row = sheet.createRow(8);
        XSSFCell cell1 = row.createCell(0);
        XSSFCell cell2 = row.createCell(1);
        XSSFCell cell3 = row.createCell(2);
        XSSFCell cell4 = row.createCell(3);
        cell1.setCellStyle(style);
        cell2.setCellStyle(style);
        cell3.setCellStyle(style);
        cell4.setCellStyle(style);
        cell1.setCellValue(localeMessage.getMessage("analysis.serialNumber"));
        cell2.setCellValue(localeMessage.getMessage("analysis.time"));
        cell3.setCellValue(localeMessage.getMessage("rpPath.InflowVelocity"));
        cell4.setCellValue(localeMessage.getMessage("rpPath.OutletFlowRate"));

        int i = 8;
        int index;
        int num = 0;
        for (int j = 0; j < trend.getFlowIntos().size(); j++) {
            String flowInto = trend.getFlowIntos().get(j)[1];
            String flowOut = trend.getFlowOuts().get(j)[1];
            boolean intoFlag = "".equals(flowInto);
            boolean outFlag = "".equals(flowOut);
            if (intoFlag && outFlag) {
                continue;
            }
            index = 0;
            XSSFRow rowi = sheet.createRow(++i);
            rowi.createCell(index++).setCellValue(++num);
            rowi.createCell(index++).setCellValue(trend.getFlowIntos().get(j)[0]);

            rowi.createCell(index++).setCellValue("null".equals(flowInto) || intoFlag ? DataUnitUtils.convertDataUnit(0.0) : DataUnitUtils.convertDataUnit(Double.parseDouble(flowInto)));

            rowi.createCell(index++).setCellValue("null".equals(flowOut) || outFlag ? DataUnitUtils.convertDataUnit(0.0) : DataUnitUtils.convertDataUnit(Double.parseDouble(flowOut)));
        }
    }

    private void createDelayLossSheet(SnmpQuery snmpQuery, SnmpExportQuary snmpExportQuary, VSnmpIpPairVo trend, XSSFWorkbook workbook, VSnmpIpPairVo snmpIpPairVo) {
        String sheetName = localeMessage.getMessage("rpPath.DPLI");
        XSSFSheet sheet = workbook.createSheet(sheetName);

        XSSFRow rowHead = sheet.createRow(0);
        //创建标题行
        XSSFCell cell = rowHead.createCell(0);
        //设置列宽
        sheet.setColumnWidth(0, 60 * 30);
        sheet.setColumnWidth(1, 190 * 30);
        sheet.setColumnWidth(2, 130 * 30);
        sheet.setColumnWidth(3, 150 * 30);

        cell.setCellValue(localeMessage.getMessage("rpPath.SOI"));
        //合并列
        for (int i = 0; i < FIGURE_15; i++) {
            sheet.addMergedRegion(new CellRangeAddress(i, i, 0, 3));
        }
        sheet.createFreezePane(4, 17, 4, 17);
        //设置字体样式
        XSSFCellStyle cellStyle = workbook.createCellStyle();
        XSSFFont font = workbook.createFont();
        //设置粗体
        font.setBoldweight(HSSFFont.BOLDWEIGHT_BOLD);
        cellStyle.setFont(font);
        cell.setCellStyle(cellStyle);

        //创建标题行
        sheet.createRow(1).createCell(0).setCellValue(localeMessage.getMessage("rpPath.RelayName") + (snmpIpPairVo.getRepeatName() == null ? "" : snmpIpPairVo.getRepeatName()));
        sheet.createRow(2).createCell(0).setCellValue(localeMessage.getMessage("rpPath.mechanism") + (snmpExportQuary.getOrgName() == null ? "" : snmpExportQuary.getOrgName()));
//        sheet.createRow(3).createCell(0).setCellValue("运营商：" + (snmpExportQuary.getOperatorName() == null ? "" : snmpExportQuary.getOperatorName()));
        sheet.createRow(3).createCell(0).setCellValue(localeMessage.getMessage("rpPath.CollectionDevice") + (snmpQuery.getDevIp() == null ? "" : snmpQuery.getDevIp()));
        sheet.createRow(4).createCell(0).setCellValue(localeMessage.getMessage("rpPath.CEM") + (snmpIpPairVo.getDevFactory() == null ? "" : snmpIpPairVo.getDevFactory()));
        sheet.createRow(5).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalAddress") + (snmpQuery.getSrcIp() == null ? "" : snmpQuery.getSrcIp()));
        sheet.createRow(6).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PeerAddress") + (snmpQuery.getDestIp() == null ? "" : snmpQuery.getDestIp()));
        sheet.createRow(7).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalAlias") + (snmpIpPairVo.getSrcName() == null ? "" : snmpIpPairVo.getSrcName()));
        sheet.createRow(8).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PeerAlias") + (snmpIpPairVo.getDestName() == null ? "" : snmpIpPairVo.getDestName()));
        sheet.createRow(9).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalDeviceName") + (snmpIpPairVo.getDevName() == null ? "" : snmpIpPairVo.getDevName()));
        sheet.createRow(10).createCell(0).setCellValue(localeMessage.getMessage("rpPath.LocalPortNumber") + (snmpIpPairVo.getDevPort() == null ? "" : snmpIpPairVo.getDevPort()));
        sheet.createRow(11).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PeerDeviceIp") + (snmpIpPairVo.getPeerIp() == null ? "" : snmpIpPairVo.getPeerIp()));
        sheet.createRow(12).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PeerDeviceName") + (snmpIpPairVo.getPeerName() == null ? "" : snmpIpPairVo.getPeerName()));
        sheet.createRow(13).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PEM") + (snmpIpPairVo.getPeerFactory() == null ? "" : snmpIpPairVo.getPeerFactory()));
        sheet.createRow(14).createCell(0).setCellValue(localeMessage.getMessage("rpPath.PeerPortNumber") + (snmpIpPairVo.getPeerPort() == null ? "" : snmpIpPairVo.getPeerPort()));

        //设置边框
        XSSFCellStyle style = workbook.createCellStyle();
        //设置粗体字体
        style.setFont(font);
        // 设置背景色
        style.setFillForegroundColor(HSSFColor.GREY_25_PERCENT.index);
        style.setFillPattern(HSSFCellStyle.SOLID_FOREGROUND);
        //设置底边框;
        style.setBorderBottom(HSSFCellStyle.BORDER_THIN);
        //设置底边框颜色;
        style.setBottomBorderColor(HSSFColor.BLACK.index);
        //设置左边框;
        style.setBorderLeft(HSSFCellStyle.BORDER_THIN);
        //设置左边框颜色;
        style.setLeftBorderColor(HSSFColor.BLACK.index);
        //设置右边框;
        style.setBorderRight(HSSFCellStyle.BORDER_THIN);
        //设置右边框颜色;
        style.setRightBorderColor(HSSFColor.BLACK.index);
        //设置顶边框;
        style.setBorderTop(HSSFCellStyle.BORDER_THIN);
        //设置顶边框颜色;
        style.setTopBorderColor(HSSFColor.BLACK.index);
        //水平居中
        style.setAlignment(HorizontalAlignment.CENTER);
        //垂直居中
        style.setVerticalAlignment(VerticalAlignment.CENTER);
        XSSFRow row = sheet.createRow(15);
        XSSFCell cell1 = row.createCell(0);
        XSSFCell cell2 = row.createCell(1);
        XSSFCell cell3 = row.createCell(2);
        XSSFCell cell4 = row.createCell(3);
        cell1.setCellStyle(style);
        cell2.setCellStyle(style);
        cell3.setCellStyle(style);
        cell4.setCellStyle(style);
        cell1.setCellValue(localeMessage.getMessage("analysis.serialNumber"));
        cell2.setCellValue(localeMessage.getMessage("analysis.time"));
        cell3.setCellValue(localeMessage.getMessage("rpPath.Delayms"));
        cell4.setCellValue(localeMessage.getMessage("rpPath.PacketLossRate"));

        int i = 15;
        int index;
        int num = 0;
        for (int j = 0; j < trend.getDelays().size(); j++) {
            String delay = trend.getDelays().get(j)[1];
            String lossRate = trend.getLossRates().get(j)[1];
            if (StringUtils.isEmpty(delay) && StringUtils.isEmpty(lossRate)) {
                continue;
            }
            index = 0;
            XSSFRow rowi = sheet.createRow(++i);
            rowi.createCell(index++).setCellValue(++num);
            rowi.createCell(index++).setCellValue(trend.getDelays().get(j)[0]);
            rowi.createCell(index++).setCellValue(StringUtils.isEmpty(delay) ? "--" : delay);

            rowi.createCell(index++).setCellValue(StringUtils.isEmpty(lossRate) ? "--" : lossRate);
        }
    }

}
