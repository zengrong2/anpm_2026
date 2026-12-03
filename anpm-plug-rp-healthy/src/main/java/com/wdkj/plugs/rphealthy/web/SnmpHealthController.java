package com.wdkj.plugs.rphealthy.web;

import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.bo.MyPage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.SnmpHealthQuery;
import com.wdkj.plugs.model.vo.VSnmpHealthData;
import com.wdkj.plugs.rphealthy.service.ISnmpHealthService;
import com.wdkj.plugs.utils.convertKbs.ConvertKbsUnitUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.string.StringUtils;


import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.OutputStream;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.LIKE_GECKO;
import static com.wdkj.plugs.utils.constant.BaseConstant.MSIE;

/**
 * Description: Created by zoujian ON 2020/8/20.
 */

@RestController
@RequestMapping("/rphealthy")
public class SnmpHealthController extends MController {

    private static Logger log = LoggerFactory.getLogger(SnmpHealthController.class);

    @Autowired
    private LocaleMessage localeMessage;

    @Resource
    private ISnmpHealthService snmpHealthService;
    @Resource
    public IOrgQueryService orgQueryService;

    @PostMapping("/getSnmpHealthData")
    public Result<?> getSnmpHealthData(HttpServletRequest request, SnmpHealthQuery snmpHealthQuery) {
        Result<?> result = new Result();
        try {
            if (StringUtils.isEmpty(snmpHealthQuery.getStartTime()) || StringUtils.isEmpty(snmpHealthQuery.getEndTime())) {
                result.setMsg(MessageEnum.PARAMETER_ERROR.lable());
                result.setCode(MessageEnum.FAIL.code());
                return result;
            }
            if (Objects.isNull(snmpHealthQuery.getPageNo()) || snmpHealthQuery.getPageNo() <= 0) {
                snmpHealthQuery.setPageNo(1);
            }
            if (Objects.isNull(snmpHealthQuery.getPageSize()) || snmpHealthQuery.getPageSize() <= 0) {
                snmpHealthQuery.setPageSize(10);
            }
            User user = Context.getCurrentUser(request);
            if (snmpHealthQuery.getOrgId() != null) {
                snmpHealthQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(snmpHealthQuery.getOrgId(), user));
            }
            if (Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            } else {
                int roleRange = user.getRoleRange().intValue();
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    snmpHealthQuery.setOrgIds(user.getOrg().getChildrenIds());
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    snmpHealthQuery.setUserId(user.getId());
                }
            }

            // 处理查询粒度
            SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss");
            SimpleDateFormat sdfDay = new SimpleDateFormat("yyyy-MM-dd 00:00:00");
            Calendar startCalendar = Calendar.getInstance();
            startCalendar.setTime(sdf.parse(snmpHealthQuery.getStartTime()));
            Calendar endCalendar = Calendar.getInstance();
            endCalendar.setTime(sdf.parse(snmpHealthQuery.getEndTime()));
            if (startCalendar.get(Calendar.MONTH) == endCalendar.get(Calendar.MONTH)
                    && startCalendar.get(Calendar.DAY_OF_MONTH) == endCalendar.get(Calendar.DAY_OF_MONTH)) {
                snmpHealthQuery.setQueryType(1);// 当天
            } else {
                snmpHealthQuery.setQueryType(2);// 垮天
            }
            // 重新设置查询时间
            snmpHealthQuery.setStartTime(sdfDay.format(startCalendar.getTime()));
            Map<String, Object> pageList = snmpHealthService.getSnmpHealthDataPage(snmpHealthQuery);
            return new Result<>(MessageEnum.SUCCESS, pageList);
        } catch (Exception e) {
            log.error("中继健康档案查询异常：error=>", e);
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.FAIL.code());
            return result;
        }
    }

    @GetMapping("/exportVSnmpHealthData")
//

    public void exportVSnmpHealthData(HttpServletResponse response, HttpServletRequest request,
                                      SnmpHealthQuery snmpHealthQuery, String ids) {
        OutputStream os = null;
        try {
            String fileName = localeMessage.getMessage("rpHealthy.RHRD");
            response.setContentType("application/vnd.ms-excel;charset=utf-8");
            String fileNameStr = "";
            String userAgent = request.getHeader("user-agent").toLowerCase();
            if (userAgent.contains(MSIE) || userAgent.contains(LIKE_GECKO)) {
                fileNameStr = URLEncoder.encode(fileName, "UTF-8");
            } else {
                fileNameStr = new String(fileName.getBytes(), "ISO-8859-1");
            }
            response.setHeader("Content-Disposition", "attachment;fileName=" + fileNameStr);

			// write excel file
			// 1、title
			List<String> titles = new ArrayList<>();
			titles.add(localeMessage.getMessage("analysis.TrunkName"));
			titles.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
			titles.add(localeMessage.getMessage("rpHealthy.localDeviceIp"));
			titles.add(localeMessage.getMessage("analysis.LocalAddress"));
			titles.add(localeMessage.getMessage("analysis.PeerAddress"));
			titles.add(localeMessage.getMessage("rpHealthy.PeerAlias"));
			titles.add(localeMessage.getMessage("analysis.availability"));
			titles.add(localeMessage.getMessage("analysis.ExcellentRate"));
			titles.add(localeMessage.getMessage("pathHealthy.MaximumDelay"));
			titles.add(localeMessage.getMessage("pathHealthy.DelayAverage"));
			titles.add(localeMessage.getMessage("rpHealthy.MPLR"));
			titles.add(localeMessage.getMessage("rpHealthy.APLR"));
			titles.add(localeMessage.getMessage("rpHealthy.MIV"));
			titles.add(localeMessage.getMessage("rpHealthy.AIV"));
			titles.add(localeMessage.getMessage("rpHealthy.MOFR"));
			titles.add(localeMessage.getMessage("rpHealthy.OVA"));

			titles.add(localeMessage.getMessage("rpHealthy.CNOI"));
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

            // 2、data
            List<VSnmpHealthData> infoList = new ArrayList<>();
            Result result = getSnmpHealthData(request, snmpHealthQuery);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return;
            }
            Map<String, Object> data = (HashMap) result.getData();
            MyPage page = new MyPage();
            page.setRecords(data.get("records"));
            page.setTotal((Integer) data.get("total"));
            page.setCurrent((Integer) data.get("current"));
            page.setPages((Integer) data.get("pages"));
            page.setSize((Integer) data.get("size"));
            if (StringUtils.isEmpty(ids)) {
                infoList = (List<VSnmpHealthData>) page.getRecords();
            } else {
                List<VSnmpHealthData> tempInfoList = (List<VSnmpHealthData>) page.getRecords();
                String[] idArray = ids.split(",");
                List idList = Arrays.asList(idArray);
                for (VSnmpHealthData snmpHealthData : tempInfoList) {
                    String id = snmpHealthData.getId() + "";
                    if (idList.contains(id)) {
                        infoList.add(snmpHealthData);
                    }
                }
            }

            List<List<Object>> dataList = new ArrayList<>();
            for (int i = 0; i < infoList.size(); i++) {
                List<Object> tempList = new ArrayList<>();
                VSnmpHealthData snmpHealthData = infoList.get(i);
                tempList.add(snmpHealthData.getRelayName());
                tempList.add(snmpHealthData.getClientName());
                tempList.add(snmpHealthData.getDevIp());
                tempList.add(snmpHealthData.getSrcIp());
                tempList.add(snmpHealthData.getDestIp());
                tempList.add(snmpHealthData.getDestName());
                tempList.add((null != snmpHealthData.getUsableRate() ? snmpHealthData.getUsableRate() : "0") + "%");
                tempList.add((null != snmpHealthData.getGoodRate() ? snmpHealthData.getGoodRate() : "0") + "%");
                tempList.add(snmpHealthData.getMaxDelay() == null || snmpHealthData.getMaxDelay() == -1 ? ""
                        : snmpHealthData.getMaxDelay() + "ms");
                tempList.add(snmpHealthData.getAvgDelay() == null || snmpHealthData.getAvgDelay() == -1 ? ""
                        : snmpHealthData.getAvgDelay() + "ms");
                tempList.add(snmpHealthData.getMaxLossRate() == null || snmpHealthData.getMaxLossRate() == -1 ? ""
                        : snmpHealthData.getMaxLossRate() + "%");
                tempList.add(snmpHealthData.getAvgLossRate() == null || snmpHealthData.getAvgLossRate() == -1 ? ""
                        : snmpHealthData.getAvgLossRate() + "%");

                Double maxInDataTraffic = snmpHealthData.getMaxInDataTraffic() == null || snmpHealthData.getMaxInDataTraffic() == -1 ? null : snmpHealthData.getMaxInDataTraffic();
                tempList.add(maxInDataTraffic == null ? "" : ConvertKbsUnitUtil.kbsUnitCount(maxInDataTraffic));
                Double avgInDataTraffic = snmpHealthData.getAvgInDataTraffic() == null || snmpHealthData.getAvgInDataTraffic() == -1 ? null : snmpHealthData.getAvgInDataTraffic();
                tempList.add(avgInDataTraffic == null ? "" : ConvertKbsUnitUtil.kbsUnitCount(avgInDataTraffic));
                Double maxOutDataTraffic = snmpHealthData.getMaxOutDataTraffic() == null || snmpHealthData.getMaxOutDataTraffic() == -1 ? null : snmpHealthData.getMaxOutDataTraffic();
                tempList.add(maxOutDataTraffic == null ? "" : ConvertKbsUnitUtil.kbsUnitCount(maxOutDataTraffic));
                Double avgOutDataTraffic = snmpHealthData.getAvgOutDataTraffic() == null || snmpHealthData.getAvgOutDataTraffic() == -1 ? null : snmpHealthData.getAvgOutDataTraffic();
                tempList.add(avgOutDataTraffic == null ? "" : ConvertKbsUnitUtil.kbsUnitCount(avgOutDataTraffic));

                Integer brokenCount = snmpHealthData.getBrokenCount();
                Long duration = snmpHealthData.getBrokenDuration();
                Long avgBrokenTime = snmpHealthData.getAvgBrokenTime();

                Integer totalDegradationCount = snmpHealthData.getTotalDegradationCount();
                Long degradationDuration = snmpHealthData.getDegradationDuration();
                Long avgDegradationTime = snmpHealthData.getAvgDegradationTime();

                Integer packetLossDegradationCount = snmpHealthData.getPacketLossDegradationCount();
                Long packetLossDegradationDuration = snmpHealthData.getPacketLossDegradationDuration();
                Long avgPacketLossDegradationTime = snmpHealthData.getAvgPacketLossDegradationTime();


                tempList.add(brokenCount == null ? "" : brokenCount);
                tempList.add(DateUtil.secondToTime(duration));
                tempList.add(DateUtil.secondToTime(avgBrokenTime));

                tempList.add(totalDegradationCount == null ? "" : totalDegradationCount);
                tempList.add(DateUtil.secondToTime(degradationDuration));
                tempList.add(DateUtil.secondToTime(avgDegradationTime));

                tempList.add(packetLossDegradationCount == null ? "" : packetLossDegradationCount);
                tempList.add(DateUtil.secondToTime(packetLossDegradationDuration));
                tempList.add(DateUtil.secondToTime(avgPacketLossDegradationTime));

                dataList.add(tempList);
            }
            os = response.getOutputStream();
            Workbook book = new XSSFWorkbook();
            book.createSheet(localeMessage.getMessage("rpHealthy.RHRD"));
            ExcelUtils.writeDataToWorkbook(titles, dataList, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            os.flush();

        } catch (Exception ee) {
            log.error("中继健康档案导出数据异常 error=>", ee);
        } finally {
            // 关闭文件流
            try {
                if (os != null) {
                    os.close();
                }
            } catch (Exception ee) {

            }

        }

    }

}
