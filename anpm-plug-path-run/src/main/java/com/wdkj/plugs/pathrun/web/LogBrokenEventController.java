package com.wdkj.plugs.pathrun.web;

import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.LogBrokenEventICBCQuery;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.vo.VBrokenEventNumber;
import com.wdkj.plugs.model.vo.VLogBrokenEventLink;
import com.wdkj.plugs.pathrun.service.ILogBrokenEventService;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@RestController

@RequestMapping("/broken")
public class LogBrokenEventController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger log = LoggerFactory.getLogger(LogBrokenEventController.class);
    @Autowired
    private ILogBrokenEventService logBrokenEventService;

    @Resource
    private ILanguageConfigService languageConfigService;

    @PostMapping(value = "/getBrokenEventLinkICBCNumber")
    
    public Result<?> getBrokenEventLinkICBCNumber(LogBrokenEventICBCQuery brokenEventICBCQuery, HttpServletRequest request) {
        log.info("broken/getBrokenEventLinkICBCNumber param is：" + JSONObject.toJSONString(brokenEventICBCQuery));
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = super.currentUserOrgIds(request);
            List<VBrokenEventNumber> list = logBrokenEventService.getBrokenEventLinkNumberIcbc(orgIds, brokenEventICBCQuery);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            log.error("getBrokenEventLinkICBCNumber is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping(value = "/getBrokenEventICBCList")
    
    
    public Result<?> getBrokenEventICBCList(Integer pageNo, Integer pageSize,
                                            LogBrokenEventICBCQuery brokenEventICBCQuery, HttpServletRequest request) {
        log.info("broken/getBrokenEventICBCList param is：" + JSONObject.toJSONString(brokenEventICBCQuery));
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = super.currentUserOrgIds(request);
            PageList<VLogBrokenEventLink> list = logBrokenEventService.getBrokenEventICBCList(orgIds, brokenEventICBCQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VLogBrokenEventLink>(list), pageSize));
        } catch (Exception e) {
            log.error("getBrokenEventLinkNumberIcbc is error:" + e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/excelExportAll")
    
    public Result<?> excelExportAll(HttpServletResponse response, LogBrokenEventICBCQuery brokenEventICBCQuery, HttpServletRequest request) {
        log.info("broken/excelExportAll param is：" + JSONObject.toJSONString(brokenEventICBCQuery));
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            //获得组织id集合
            List<Integer> orgIds = super.currentUserOrgIds(request);

            List<VLogBrokenEventLink> brokenEventList = logBrokenEventService.getBrokenEventICBCList(orgIds, brokenEventICBCQuery, 1, 1000000);
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            Map<String, Map<String, String>> devMap = logBrokenEventService.getDevMap();

            Map<Integer, String> deviceFactoryMap = new HashMap<>(10);
            List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
            if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
                deviceFactoryMap = deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName));
            }

            try {
                for (VLogBrokenEventLink brokenEvent : brokenEventList) {
                    List<Object> list = new ArrayList<Object>();
                    list.add(brokenEvent.getDisplayId());
                    list.add(brokenEvent.getSourceIp());
                    list.add(brokenEvent.getDestIp());
                    Map<String, String> destMap = devMap.get(brokenEvent.getDestIp());
                    list.add(destMap == null ? "" : destMap.get("name"));
                    list.add(destMap == null ? "" : destMap.get("dev_ip"));
                    list.add(destMap == null ? "" : destMap.get("dev"));
                    list.add(destMap == null ? "" : StringUtils.isNotEmpty(destMap.get("factory")) ? deviceFactoryMap.getOrDefault(Integer.parseInt(destMap.get("factory")), "") : "");
                    list.add(destMap == null ? "" : destMap.get("port"));
                    list.add(brokenEvent.getOrgName());
                    list.add(brokenEvent.getStartTs());
                    list.add("0".equals(brokenEvent.getStatus()) ? localeMessage.getMessage("alarmList.NotRestored") : localeMessage.getMessage("alarmList.Restored"));
                    list.add(DateUtil.secondToTime(brokenEvent.getDurationOfTime()));
                    list.add(brokenEvent.getBrokenCount());
                    list.add(DateUtil.secondToTime(brokenEvent.getAverageTime()));
                    excleList.add(list);
                }
                List<String> titleList = logBrokenEventService.getCreateTitleList();
                excelFile(response, titleList, excleList, "fileTemplate/template.xlsx");
            } catch (Exception e) {
                e.printStackTrace();
                log.error("excelExportAll is error:" + e.getMessage(), e);
            }
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            log.error("excelExportAll is error:" + e.getMessage(), e);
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
            log.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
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
}
