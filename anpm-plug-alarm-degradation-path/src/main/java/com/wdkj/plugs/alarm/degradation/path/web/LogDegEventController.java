package com.wdkj.plugs.alarm.degradation.path.web;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.alarm.degradation.path.service.LogDegradationEventService;
import com.wdkj.plugs.core.constant.DiagnosisConstant;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.LogDegEventGraphQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoQuery;
import com.wdkj.plugs.model.bo.LogDegEventQuery;
import com.wdkj.plugs.model.vo.VDegEventNumber;
import com.wdkj.plugs.model.vo.VLogDegEventLink;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.ResourceUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;


import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * @作者: zzq
 * @创建时间: 2018/12/19 16:12 <br>
 * @描述: 劣化链路分析<br>
 * @备注:
 */
@RestController
@RequestMapping("/logdeg")
public class LogDegEventController extends MController {

    private static Logger logger = LoggerFactory.getLogger(LogDegEventController.class);

    @Autowired
    private LogDegradationEventService logDegradationEventService;

    @Autowired
    private LocaleMessage localeMessage;

    /**
     * 劣化分析列表
     *
     * @param pageNo
     * @param pageSize
     * @param logDegEventQuery
     * @return
     */
    @PostMapping(value = "/getDegEventList")
    public Result<?> getDegEventList(Integer pageNo, Integer pageSize, HttpServletRequest request,
                                     LogDegEventQuery logDegEventQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = super.currentUserOrgIds(request);
            PageList<VLogDegEventLink> list = logDegradationEventService.getDegEventList(orgIds, logDegEventQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VLogDegEventLink>(list), pageSize));
        } catch (ParamException e) {
            logger.error("logdeg-getDegEventList,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            logger.error("logdeg-getDegEventList,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 导出全部excel数据
     *
     * @param logDegEventICBCPojo
     * @return
     */
    @SuppressWarnings("static-access")
    @PostMapping("/excelExportAll")

    public void excelExportAll(HttpServletRequest request, HttpServletResponse response, LogDegEventQuery logDegEventICBCPojo) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) throw new ParamException(MessageEnum.LOGIN_NO.lable());
            List<Integer> orgIds = super.currentUserOrgIds(request);

            List<VLogDegEventLink> degEventList = logDegradationEventService.getDegEventList(orgIds, logDegEventICBCPojo, 1, 100000);
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            Map<String, Map<String, String>> devMap = logDegradationEventService.getDevMap();
            Map<String, String> code2FactoryMap = this.getCode2FactoryMap();

            for (VLogDegEventLink degEvent : degEventList) {
                List<Object> list = new ArrayList<Object>();
                list.add(degEvent.getDisplayId());
                list.add(degEvent.getSourceIp());
                list.add(degEvent.getDestIp());
                Map<String, String> destMap = devMap.get(degEvent.getDestIp());
                list.add(destMap == null ? "" : destMap.get("name"));
                list.add(degEvent.getDegradationType());
                list.add(destMap == null ? "" : destMap.get("dev_ip"));
                list.add(destMap == null ? "" : destMap.get("dev"));
                list.add(destMap == null ? "" : code2FactoryMap.get(destMap.get("factory")));
                list.add(destMap == null ? "" : destMap.get("port"));
                list.add(degEvent.getOrgName());
                list.add(degEvent.getStartTs());
                list.add("0".equals(degEvent.getStatus()) ? localeMessage.getMessage("degradation.no.recovery") : localeMessage.getMessage("degradation.recovered"));
                list.add(secondToTime(degEvent.getDurationOfTime()));
                list.add(degEvent.getDegradationCount());
                list.add(secondToTime(degEvent.getAverageTime()));
                excleList.add(list);
            }
            List<String> titleList = logDegradationEventService.getCrea1teTitleList();
            excelFile(response, titleList, excleList, "fileTemplate/snmpRepeat.xlsx");
        } catch (IOException e) {
            logger.info("logdeg-excelExportAll,error={}", e.getMessage());
        } catch (Exception e) {
            logger.info("logdeg-excelExportAll,error={}", e.getMessage());
            e.printStackTrace();
        }

    }


    /**
     * 劣化链路统计
     *
     * @return
     */
    @PostMapping(value = "/getDegEventLinkNumber")
    public Result<?> getDegEventLinkNumber(HttpServletRequest request, LogDegEventQuery logDegEventICBCPojo) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = super.currentUserOrgIds(request);
            List<VDegEventNumber> list = logDegradationEventService.getDegEventLinkNumber(orgIds, logDegEventICBCPojo);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (ParamException e) {
            logger.error("logdeg-getDegEventLinkNumber,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            logger.error("logdeg-getDegEventLinkNumber,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }


    /**
     * 劣化链路历史列表
     *
     * @param pageNo
     * @param pageSize
     * @return
     */
    @PostMapping(value = "/getDegEvent")
    public Result<?> getDegEvent(Integer pageNo, Integer pageSize, HttpServletRequest request, LogDegEventInfoQuery logDegEventInfoICBCPojo) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = super.currentUserOrgIds(request);
            PageList<VLogDegEventLinkInfo> list = logDegradationEventService.getDegEvent(orgIds, logDegEventInfoICBCPojo, pageNo, pageSize);
            for (VLogDegEventLinkInfo logDegEventLinkInfoVo : list) {

                VLogDegEventLinkInfo.Delay delay = logDegradationEventService.getDegEventDelayMinMax(logDegEventInfoICBCPojo, logDegEventLinkInfoVo);
                VLogDegEventLinkInfo.Loss loss = logDegradationEventService.getDegEventLossMinMax(logDegEventInfoICBCPojo, logDegEventLinkInfoVo);
                logDegEventLinkInfoVo.setDelay(delay);
                logDegEventLinkInfoVo.setLoss(loss);
            }
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VLogDegEventLinkInfo>(list), pageSize));
        } catch (ParamException e) {
            logger.error("logdeg-getDegEvent,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            logger.error("logdeg-getDegEvent,error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }


    /**
     * 链路劣化拓扑图数据
     *
     * @return
     */
    @PostMapping(value = "/getDegEventLinkGraph")
    public Result<?> getDegEventLinkGraph(HttpServletRequest request, LogDegEventGraphQuery logDegEventGraphICBCPojo) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<VLogDegEventLinkGraph> list = logDegradationEventService.getDegEventLinkGraph(logDegEventGraphICBCPojo);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (ParamException e) {
            logger.error("logdeg-getDegEventLinkGraph,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        } catch (Exception e) {
            logger.error("logdeg-getDegEventLinkGraph,error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }


    /**
     * 将秒转换为时间格式
     *
     * @param second
     * @Return java.lang.String
     * @date 2020/1/17
     */
    public String secondToTime(Long second) {
        if (second == null) {
            return "";
        }
        //转换天数
        long days = second / 86400;
        //剩余秒数
        second = second % 86400;
        //转换小时数
        long hours = second / 3600;
        //剩余秒数
        second = second % 3600;
        //转换分钟
        long minutes = second / 60;
        //剩余秒数
        second = second % 60;
        if (0 < days) {
            return days + localeMessage.getMessage("alarmDegradationPath.sky") + hours + localeMessage.getMessage("alarmDegradationPath.Hour") + minutes + localeMessage.getMessage("alarmDegradationPath.point") + second + localeMessage.getMessage("alarmDegradationPath.Second");
        }
        if (0 < hours) {
            return hours + localeMessage.getMessage("alarmDegradationPath.Hour") + minutes + localeMessage.getMessage("alarmDegradationPath.point") + second + localeMessage.getMessage("alarmDegradationPath.Second");
        }
        if (0 < minutes) {
            return minutes + localeMessage.getMessage("alarmDegradationPath.point") + second + localeMessage.getMessage("alarmDegradationPath.Second");
        }
        if (0 < second) {
            return second + localeMessage.getMessage("alarmDegradationPath.Second");
        } else {
            return "";
        }
    }


    public Map<String, String> getCode2FactoryMap() {
        Map<String, String> map = new HashMap<>(12);
        map.put("1", localeMessage.getMessage("alarmDegradationPath.Cisco"));
        map.put("2", localeMessage.getMessage("alarmDegradationPath.Huawei"));
        map.put("3", localeMessage.getMessage("alarmDegradationPath.H3C"));
        return map;
    }

    @PostMapping("/getDevInfo")
    public Result<?> getDevMap(String ip, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            ip = IpVerify.getShortIPv6(ip);
            Map<String, Map<String, String>> map = logDegradationEventService.getDevMap(user);
            Map<String, String> ipMap = map.containsKey(ip) ? map.get(ip) : null;
            return new Result<>(MessageEnum.SUCCESS, ipMap);
        } catch (Exception e) {
            logger.error("getDevInfo Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDevMap")
    public Result<?> getDevMap() {
        try {
            Map<String, Map<String, String>> map = logDegradationEventService.getDevMap();
            return new Result<>(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("getDevMap Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
