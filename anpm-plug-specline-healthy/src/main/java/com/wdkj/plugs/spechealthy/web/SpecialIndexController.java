package com.wdkj.plugs.spechealthy.web;

import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.InternationalizationControlService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.vo.VSpecialFaultTime;
import com.wdkj.plugs.model.vo.VSpecialIndex;
import com.wdkj.plugs.model.vo.VSpecialIndexSortInfo;
import com.wdkj.plugs.spechealthy.service.ISpecialIndexService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.sort.SpecialSortFieldEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.utils.verify.SortFieldVerifyUtils;


import org.apache.commons.lang3.StringUtils;
import org.apache.poi.hssf.usermodel.HSSFCellStyle;
import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.xssf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_62;
import static com.wdkj.plugs.utils.constant.BaseConstant.MSIE_UP;

/**
 * @ClassName SpecialIndexController
 * @Author Mr.xie
 * @Date 2020/1/14 14:48
 */
@RestController
@RequestMapping("/specialIndex")

public class SpecialIndexController extends MController {

    private static Logger log = LoggerFactory.getLogger(SpecialIndexController.class);

    @Resource
    private ISpecialIndexService specialIndexService;

    @Resource
    public IOrgQueryService orgQueryService;

    @Resource
    private InternationalizationControlService internationalizationControlService;
    @Resource
    private ILanguageConfigService languageConfigService;

    /**
     * 查询专线运营商无责优良率、可用率
     *
     * @param specialIndexQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/14
     */
    @PostMapping("/getOptNrGoodRate")
    
    @Deprecated
    public Result<?> getOptNrGoodRate(HttpServletRequest request, @RequestBody SpecialIndexQuery specialIndexQuery) {
        try {
            if (StringUtils.isNotBlank(specialIndexQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specialIndexQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specialIndexQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specialIndexQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }
            specialIndexQuery.setOrgIds(getClientSubset(request));
            Map<String, List<Map<String, Object>>> list = specialIndexService.getOptExtractNrGoodRate(specialIndexQuery);
            return new Result<>(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable(), list);
        } catch (Exception e) {
            log.error("专线健康档案 利用率查询错误error=>", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable());
        }

    }

    /**
     * 查询专线指标列表
     *
     * @param specialIndexQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/14
     */
    @PostMapping("/getSpecialIndexList")
    
    public Result<?> getSpecialIndexList(HttpServletRequest request, @RequestBody SpecialIndexQuery specialIndexQuery) {
        try {
            if (StringUtils.isNotBlank(specialIndexQuery.getStartTime()) &&
                    StringUtils.isNotBlank(specialIndexQuery.getEndTime())) {
                DateTimeFormatter dateFormat = DateTimeFormatter.ofPattern(DateUtil.YYYYMMDDHHMMSS);
                LocalDateTime beginTime = LocalDateTime.parse(specialIndexQuery.getStartTime(), dateFormat);
                LocalDateTime endTime = LocalDateTime.parse(specialIndexQuery.getEndTime(), dateFormat);
                if (Duration.between(beginTime, endTime).toDays() > FIGURE_62) {
                    return new Result(MessageEnum.FAIL, MessageEnum.SNMP_TREND_TIME_PARAM_ERROR.lable());
                }
            }

            User user = Context.getCurrentUser(request);
            specialIndexQuery.setOrgIds(getClientSubset(request));

            if (Objects.nonNull(specialIndexQuery.getOrgId())) {
                specialIndexQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(specialIndexQuery.getOrgId(), user));
            }

            if (!SortFieldVerifyUtils.contrast(SpecialSortFieldEnum.getList(), specialIndexQuery.getFieldName(), specialIndexQuery.getOrderBy())) {
                specialIndexQuery.setFieldName(null);
                specialIndexQuery.setOrderBy(null);
            }

            specialIndexQuery.setExportAll(null);
            Map<String, Object> list = specialIndexService.getSpecialExtractIndexListNew(specialIndexQuery, user);
            return new Result<>(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable(), list);
        } catch (Exception e) {
            log.error(EnumTypeHandleUtils.getMessage("speclineHealthy.QTDLILE"), e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 查询专线可用率和优良率趋势图
     *
     * @param specialIndexQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/17
     */
    @PostMapping("/getGoodRateTrend")
    
    public Result<?> getGoodRateTrend(HttpServletRequest request, @RequestBody SpecialIndexQuery specialIndexQuery) {
        try {
            specialIndexQuery.setOrgIds(getClientSubset(request));
            Map<String, Object> result = specialIndexService.getGoodRateTrend(specialIndexQuery);
            return new Result<>(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable(), result);
        } catch (Exception e) {
            log.error(EnumTypeHandleUtils.getMessage("speclineHealthy.QTDLARAERTCE"), e);
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 查询专线地图统计列表
     *
     * @param specialIndexQuery
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/14
     */
    @PostMapping("/getSpecDataList")
    
    public Result<?> getSpecDataList(HttpServletRequest request, SpecialIndexQuery specialIndexQuery) {
        try {
            String provinceCode = request.getParameter("provinceCode");
            if (provinceCode == null && specialIndexQuery.getProvinceCode() == null) {
                return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("speclineHealthy.PCBE"));
            }
            if (StringUtils.isBlank(specialIndexQuery.getProvinceCode())) {
                specialIndexQuery.setProvinceCode(provinceCode);
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            specialIndexQuery.setStartTime(DateUtil.date2Str(new Date(), "yyyy-MM-dd 00:00:00"));
            specialIndexQuery.setEndTime(DateUtil.date2Str(new Date(), "yyyy-MM-dd 23:59:59"));
            List<VSpecialIndex> list = specialIndexService.getSpecialExtractMap(specialIndexQuery, user);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            log.error(EnumTypeHandleUtils.getMessage("speclineHealthy.QTDLMSL"), e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 导出专线列表数据
     *
     * @param data
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/17
     */
    @PostMapping("/exportSpecialIndexList")
    
    public void exportSpecialIndexList(String data, SpecialIndexQuery param,
                                       HttpServletResponse response, HttpServletRequest request) {
        OutputStream out = null;
        try {

            if(StringUtils.isNotBlank(param.getGroupIdStr())){
                param.setGroupIds(ListUtils.StringToList(param.getGroupIdStr()));
            }

            List<VSpecialIndexSortInfo> result = new LinkedList<>();

            if (Objects.isNull(param.getExportAll())) {
                if (StringUtils.isNotBlank(data)) {
                    List<Object> list = JsonUtils.json2ListRecursion(data);
                    for (Object o : list) {
                        result.add(JsonUtils.object2pojo(o, VSpecialIndexSortInfo.class));
                    }
                }
            } else {

                User user = Context.getCurrentUser(request);
                param.setOrgIds(getClientSubset(request));

                if (Objects.nonNull(param.getOrgId())) {
                    param.setOrgs(orgQueryService.findChildrenOrgAndDepartById(param.getOrgId(), user));
                }

                if (!SortFieldVerifyUtils.contrast(SpecialSortFieldEnum.getList(), param.getFieldName(), param.getOrderBy())) {
                    param.setFieldName(null);
                    param.setOrderBy(null);
                }

                result = specialIndexService.querySpecialExportIndexList(param, user);
            }


            // 现更改逻辑，如果有数据则显示数据(包括0)，若无数据则返回空，
           /* for (VSpecialIndex vSpecialIndex : result) {
                if (vSpecialIndex.getSpecialFault().getBrokenCount()==null||vSpecialIndex.getSpecialFault().getBrokenCount() == 0) {
                    vSpecialIndex.getSpecialFault().setBrokenAvgTime(null);
                }
                if (vSpecialIndex.getSpecialFault().getSumDegrCount()==null||vSpecialIndex.getSpecialFault().getSumDegrCount() == 0) {
                    vSpecialIndex.getSpecialFault().setDegradationAvgTime(null);
                }
            }*/

            // 查询ip信息
            Map<String, Map<String, String>> devMap = specialIndexService.getDevMap();

            // 准备导出
            String sheetName = EnumTypeHandleUtils.getMessage("speclineHealthy.PLIL");

            XSSFWorkbook xw = new XSSFWorkbook();
            XSSFSheet xs = xw.createSheet(sheetName);
            XSSFRow rowHead = xs.createRow(0);
            // 设置行高
            rowHead.setHeight((short) 400);
            // 设置边框
            XSSFCellStyle style = xw.createCellStyle();
            XSSFFont font = xw.createFont();
            // 设置粗体字体
            style.setFont(font);
            // 设置背景色
            style.setFillForegroundColor(HSSFColor.GREY_25_PERCENT.index);
            style.setFillPattern(HSSFCellStyle.SOLID_FOREGROUND);
            // 设置底边框
            style.setBorderBottom(HSSFCellStyle.BORDER_THIN);
            // 设置底边框颜色
            style.setBottomBorderColor(HSSFColor.BLACK.index);
            // 设置左边框
            style.setBorderLeft(HSSFCellStyle.BORDER_THIN);
            // 设置左边框颜色
            style.setLeftBorderColor(HSSFColor.BLACK.index);
            // 设置右边框
            style.setBorderRight(HSSFCellStyle.BORDER_THIN);
            // 设置右边框颜色
            style.setRightBorderColor(HSSFColor.BLACK.index);
            // 设置顶边框
            style.setBorderTop(HSSFCellStyle.BORDER_THIN);
            // 设置顶边框颜色
            style.setTopBorderColor(HSSFColor.BLACK.index);
            // 水平居中
            style.setAlignment(HorizontalAlignment.CENTER);
            // 垂直居中
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            // 处理标题行并设置样式
            List<String> headList = getHeadList();
            for (int i = 0; i < headList.size(); i++) {
                // 设置行宽
                xs.setColumnWidth(i, 256 * 14 + 184);

                XSSFCell cell = rowHead.createCell(i);
                cell.setCellStyle(style);
                cell.setCellValue(headList.get(i));
            }


            Map<String, String> map = new HashMap<>(6);
            List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
            if (!CollectionUtils.isEmpty(internationOperatorList)) {
                for (DataTable dataTable : internationOperatorList) {
                    map.put(dataTable.getValue(), dataTable.getLable());
                }
            }


            Map<Integer, String> deviceFactoryMap = new HashMap<>(10);
            List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
            if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
                deviceFactoryMap = deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName));
            }

            // 处理数据
            int i = 0;
            for (VSpecialIndexSortInfo specialIndex : result) {
                int index = 0;
                XSSFRow rowi = xs.createRow(++i);
                rowi.createCell(index++).setCellValue(param.getStartTime() + "-" + param.getEndTime());
                rowi.createCell(index++).setCellValue(specialIndex.getSpecialNum());
                rowi.createCell(index++).setCellValue(specialIndex.getName());
                rowi.createCell(index++).setCellValue(specialIndex.getGroupNames());
                rowi.createCell(index++).setCellValue(specialIndex.getSpecialAIp());
                rowi.createCell(index++).setCellValue(specialIndex.getSpecialZIp());

                Map<String, String> aMap = devMap.get(specialIndex.getSpecialAIp());
                Map<String, String> zMap = devMap.get(specialIndex.getSpecialZIp());
                rowi.createCell(index++).setCellValue(aMap != null ? (StringUtils.isBlank(aMap.get("name")) ? "" : aMap.get("name")) : "");
                rowi.createCell(index++).setCellValue(specialIndex.getSpecialZIpName());
                rowi.createCell(index++).setCellValue(aMap != null ? (StringUtils.isBlank(aMap.get("dev_ip")) ? "" : aMap.get("dev_ip")) : "");
                rowi.createCell(index++).setCellValue(zMap != null ? (StringUtils.isBlank(zMap.get("dev_ip")) ? "" : zMap.get("dev_ip")) : "");
                rowi.createCell(index++).setCellValue(aMap != null ? (StringUtils.isBlank(aMap.get("dev")) ? "" : aMap.get("dev")) : "");
                rowi.createCell(index++).setCellValue(zMap != null ? (StringUtils.isBlank(zMap.get("dev")) ? "" : zMap.get("dev")) : "");
                rowi.createCell(index++).setCellValue(aMap != null ? (StringUtils.isBlank(aMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(aMap.get("factory")), "")) : "");
                rowi.createCell(index++).setCellValue(zMap != null ? (StringUtils.isBlank(zMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(zMap.get("factory")), "")) : "");
                rowi.createCell(index++).setCellValue(aMap != null ? (StringUtils.isBlank(aMap.get("port")) ? "" : aMap.get("port")) : "");
                rowi.createCell(index++).setCellValue(zMap != null ? (StringUtils.isBlank(zMap.get("port")) ? "" : zMap.get("port")) : "");

                if (Objects.nonNull(specialIndex.getOperator())) {
                    rowi.createCell(index++).setCellValue(map.getOrDefault(String.valueOf(specialIndex.getOperator()), ""));
                } else {
                    rowi.createCell(index++).setCellValue("");
                }

                rowi.createCell(index++).setCellValue(specialIndex.getOrgName());
                rowi.createCell(index++).setCellValue(specialIndex.getDisplayId());
                rowi.createCell(index++).setCellValue(specialIndex.getGoodRate() == null ? "" : specialIndex.getGoodRate() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getUseRate() == null ? "" : specialIndex.getUseRate() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getNrGoodRate() == null ? "" : specialIndex.getNrGoodRate() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getNrUseRate() == null ? "" : specialIndex.getNrUseRate() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getFlowIntoUse() == null ? "" : specialIndex.getFlowIntoUse() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getFlowOutUse() == null ? "" : specialIndex.getFlowOutUse() + "");

                rowi.createCell(index++).setCellValue(specialIndex.getAvgDelay() == null ? "" : specialIndex.getAvgDelay() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getMaxDelay() == null ? "" : specialIndex.getMaxDelay() + "");
                //rowi.createCell(index++).setCellValue(specialIndex.getMinDelay() == null ? "" : specialIndex.getMinDelay() + "");//最小时延
                rowi.createCell(index++).setCellValue(specialIndex.getAvgLoseRate() == null ? "" : specialIndex.getAvgLoseRate() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getMaxLoseRate() == null ? "" : specialIndex.getMaxLoseRate() + "");
                //rowi.createCell(index++).setCellValue(specialIndex.getMinLoseRate() == null ? "" : specialIndex.getMinLoseRate() + "");//最小丢包率

                rowi.createCell(index++).setCellValue(specialIndex.getAvgFlowIntoSpeed() == null ? "" : specialIndex.getAvgFlowIntoSpeed() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getMaxFlowIntoSpeed() == null ? "" : specialIndex.getMaxFlowIntoSpeed() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getAvgFlowOutSpeed() == null ? "" : specialIndex.getAvgFlowOutSpeed() + "");
                rowi.createCell(index++).setCellValue(specialIndex.getMaxFlowOutSpeed() == null ? "" : specialIndex.getMaxFlowOutSpeed() + "");

                VSpecialFaultTime fault = specialIndex.getSpecialFault();

                rowi.createCell(index++).setCellValue(fault.getBrokenCount() == null ? "" : fault.getBrokenCount() + "");
                rowi.createCell(index++).setCellValue(secondToTime(fault.getBrokenTime()));
                rowi.createCell(index++).setCellValue(fault.getBrokenAvgTime() == null ? "" : secondToTime(fault.getBrokenAvgTime().longValue()));

                rowi.createCell(index++).setCellValue(fault.getDegradationCount() == null ? "" : fault.getDegradationCount() + "");
                rowi.createCell(index++).setCellValue(secondToTime(fault.getDegradationTime()));
                rowi.createCell(index++).setCellValue(fault.getDegradationAvgTime() == null ? "" : secondToTime(fault.getDegradationAvgTime().longValue()));

                rowi.createCell(index++).setCellValue(fault.getLoseDeCount() == null ? "" : fault.getLoseDeCount() + "");
                rowi.createCell(index++).setCellValue(secondToTime(fault.getLrDegradationTime()));
                rowi.createCell(index++).setCellValue(fault.getAvgPacketLossDegradationTime() == null ? "" : secondToTime(fault.getAvgPacketLossDegradationTime().longValue()));

            }

            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
            String fileTime = formatter.format(new Date());
            String fileName = EnumTypeHandleUtils.getMessage("speclineHealthy.PLIL") + fileTime + "-" + (int) ((Math.random() * 9 + 1) * 1000) + ".xlsx";
            // 解决不同浏览器下载文件名乱码
            String agent = request.getHeader("User-Agent");
            String finalFileName = null;
            if (null != agent && -1 != agent.indexOf(MSIE_UP) || null != agent
                    && -1 != agent.indexOf("Trident") || null != agent && -1 != agent.indexOf("Edge")) {
                // 解决IE/edge浏览器中文乱码
                finalFileName = URLEncoder.encode(fileName, "UTF8");
            } else {
                // 其他浏览器中文乱码
                finalFileName = new String(fileName.getBytes("GBK"), StandardCharsets.ISO_8859_1);
            }
            // 设置头部信息
            response.setHeader("Content-disposition", "attachment;filename=" + finalFileName);
            out = response.getOutputStream();
            xw.write(out);

        } catch (Exception e) {
            log.info(EnumTypeHandleUtils.getMessage("speclineHealthy.EDLLD"), e);
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    log.info(EnumTypeHandleUtils.getMessage("reachability.OSCF"), e.getMessage());
                }
            }
        }
    }

    private List<String> getHeadList() {
        List<String> headList = new ArrayList<>();
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.StatisticsTime"));   //"统计时间"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.DedicatedLine"));  //"专线号"
        headList.add(EnumTypeHandleUtils.getMessage("analysis.PrivateLineName"));  //"专线名称"
        headList.add(EnumTypeHandleUtils.getMessage("common.Group"));  //"分组"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.PrivateLineAend"));  //"专线A端IP"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.PrivateLineZ"));  //"专线Z端IP"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.ATAODL"));  //"专线A端别名"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.ATZEOTDL"));  //"专线Z端别名"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.AsideDeviceIp"));  //"A端设备ip"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.ZendDeviceIp"));  //"Z端设备ip"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.AsideDevice"));  //"A端设备名"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.ZendDeviceName"));  //"Z端设备名"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.AEM"));  //"A端设备厂商"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.ZEM"));  //"Z端设备厂商"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.AsidePortNumber"));  //"A端端口号"
        headList.add(EnumTypeHandleUtils.getMessage("specialdata.ZsidePortNumber"));  //"Z端端口号"
        headList.add(EnumTypeHandleUtils.getMessage("analysis.Operator"));  //"运营商"
        headList.add(EnumTypeHandleUtils.getMessage("alarmDegradationPath.mechanism"));  //"机构"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.TIN"));  //"任务标识编号"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.ExcellentRate"));  //"优良率（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.availability"));  //"可用率（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.EAGR"));  //"优良率[免责]（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.AR"));  //"可用率[免责]（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.IUR"));  //"入利用率（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.OUR"));  //"出利用率（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.AverageDelay"));  //"平均时延（ms）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.MaximumDelay"));  //"最大时延（ms）"
        //headList.add("最小时延（ms）");
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.APLR"));  //"平均丢包率（%）"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.MPLR"));  //"最大丢包率（%）"
        //headList.add("最小丢包率（%）");

        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.AIV"));  //"入流速平均值"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.MIV"));  //"入流速最大值"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.OVA"));  //"出流速平均值"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.MOFR"));  //"出流速最大值"

        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.NOI"));  //"中断次数"
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.CID"));  //"中断累计时长"
        headList.add(EnumTypeHandleUtils.getMessage("nodeQuality.AID"));  //"中断平均时长"

        // 时延劣化
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.Deterioration")); // 时延劣化累计次数
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.ATOD")); //时延劣化累计时长
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.ADOD")); // 时延劣化平均时长

        // 丢包劣化
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.PLDeterioration"));// 丢包劣化累计次数
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.PLATOD")); //丢包劣化累计时长
        headList.add(EnumTypeHandleUtils.getMessage("speclineHealthy.PLADOD"));// 丢包劣化平均时长


        return headList;
    }

    public String getClientSubset(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            throw new RuntimeException(EnumTypeHandleUtils.getMessage("nodeQuality.pleaseLoginAgain"));
        }
        List<Integer> orgList = user.getOrg().getChildrenIds();
        if (CollectionUtils.isEmpty(orgList)) {
            return user.getOrgId().toString();
        }
        return StringUtils.join(orgList, ",");
    }

    public static String secondToTime(Long second) {
        if (Objects.isNull(second)) {
            return "";
        }
        if (second == 0) {
            return "0";
        }
        return DateUtil.secondToTime(second);
    }
}




