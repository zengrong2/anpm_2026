package com.wdkj.plugs.snmptask.service.impl;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.RpingQuery;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VRingVo;
import com.wdkj.plugs.model.vo.VRpingExcel;
import com.wdkj.plugs.snmptask.dao.IRpingTaskDao;
import com.wdkj.plugs.snmptask.service.IRpingExportExcelService;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.ResourceUtils;

import javax.annotation.Resource;
//import javax.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.*;

/**
 * description:rping任务导出
 **/

@Service
@Transactional(rollbackFor = Exception.class)
public class RpingExportExcelServiceImpl implements IRpingExportExcelService {

	@Autowired
    private IRpingTaskDao rpingTaskDao;
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private HttpServletResponse response;

    @Resource
    RpingTaskServiceImpl rpingTaskService;


    private static Logger logger = LoggerFactory.getLogger(RpingExportExcelServiceImpl.class);

    private static final String FILE_TEMPLATE = "fileTemplate/template.xlsx";

    private static String EXCEL_EXPORT_PATH = "fileTemplate/rping_export.xlsx";

    private static String EXCEL_EXPORT_PATH_EN = "fileTemplate/rping_export_en.xlsx";



    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.DIAL_TASK_FREQUENCY)
    public List<JSONObject> getTaskFrequency() {
        return rpingTaskDao.queryDialInterval();
    }

    @Override
    public void excelExport(RpingQuery rpingQuery,User user) throws IOException {

        rpingQuery.setPageNo(1);
        rpingQuery.setPageSize(500000);
        //拨测周期
        List<JSONObject> dialInterval = this.getTaskFrequency();
        Map<String, String> valueLabelMap = new HashMap<>();

        for (JSONObject jsonObject : dialInterval) {
            // 直接从JSONObject获取值，避免中间转换
            String mapValue = jsonObject.getString("value");
            String mapLabel = jsonObject.getString("lable");

            if (mapValue != null && mapLabel != null) {
                valueLabelMap.put(mapValue, mapLabel);
            }
        }

        List<List<Object>> excelList = new ArrayList<>();
        PageList<VRingVo> list = rpingTaskService.queryRpingTasklist(rpingQuery,user);

        //处理数据
        for (VRingVo vo : list) {
            List<Object> list1 = new ArrayList<>();
            list1.add(vo.getTaskCode());
            list1.add(vo.getOrgName());
            list1.add(vo.getGroupNames());
            list1.add(vo.getGetherCode());
            list1.add(vo.getGetherName());
            list1.add(MaintainLevelEnum.lable(vo.getMaintainLevel()));
            list1.add(vo.getDeviceName());
            list1.add(vo.getDeviceIp());
            list1.add(vo.getShowLocalIp());
            list1.add(vo.getShowPeerIp());
            list1.add(valueLabelMap.get(vo.getDialInterval()));
            list1.add(vo.getPacketNum());
            if (LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())) {
                list1.add(vo.getPacketSize() == -1?"default":vo.getPacketSize());
            }else {
                list1.add(vo.getPacketSize() == -1?"默认":vo.getPacketSize());
            }
            list1.add(vo.getTimeout());
            list1.add(vo.getVpnInstance());
            list1.add(RpingTaskStatusEnum.lable(vo.getTaskState()));
            excelList.add(list1);
        }
        //创建标题
        List<String> titleList = getCreateTitleList();
        //创建文件
        excelFile(response, titleList, excelList, FILE_TEMPLATE, 0);
    }


    private void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String
            filename, int flag) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=rping.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] rping.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        if (flag == 0) {
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        } else {
            ExcelUtils.devWriteDataToWorkbook(title, list, book, 0);
        }

        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }

    private List<String> getCreateTitleList() {


        List<String> title = new ArrayList<>();
        title.add(localeMessage.getMessage("snmpTask.taskCoding"));
        title.add(localeMessage.getMessage("rping.org"));
        title.add(localeMessage.getMessage("rping.group"));
        title.add(localeMessage.getMessage("rping.Collector.code"));
        title.add(localeMessage.getMessage("deviceDiscover.Collector"));
        title.add(localeMessage.getMessage("deviceDiscover.OAML"));
        title.add(localeMessage.getMessage("deviceDiscover.DeviceName"));
        title.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
        title.add(localeMessage.getMessage("rping.localIp"));
        title.add(localeMessage.getMessage("rping.peerIp"));
        title.add(localeMessage.getMessage("rping.dialInterval"));
        title.add(localeMessage.getMessage("rping.packetNum"));
        title.add(localeMessage.getMessage("rping.packetSize"));
        title.add(localeMessage.getMessage("rping.timeout"));
        title.add(localeMessage.getMessage("rping.vpnInstance"));
        title.add(localeMessage.getMessage("alarmDegradationPath.state"));
        return title;
    }



    public Workbook getExportExcelWorkbook(String excelPath) {
        String excelExportPath = excelPath;
        Workbook book = null;
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + excelExportPath);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource]  {}  Error={}", excelExportPath, e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + excelExportPath;
            file = new File(path);
        }
        try {
            InputStream is = new FileInputStream(file);
            book = new XSSFWorkbook(is);
        } catch (FileNotFoundException e) {
            logger.error("文件： {}，没有找到  Error=>", excelExportPath, e);
        } catch (IOException e) {
            logger.error("Error=>", e);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
        if (Objects.isNull(book)) {
            logger.error("------------------------------");
            logger.error("GetResource[ClassPathResource:{}] Workbook is null", excelExportPath);
            logger.error("------------------------------");
        }
        return book;
    }

    /**
     * 异常数据导出
     *
     */
    @Override
    public void repeatExcelExport(HttpServletResponse res, List<List<Object>> repeatVoList) {
        List<String> titleList = null;
        try {
            titleList = new ArrayList<>();
            titleList.add(localeMessage.getMessage("applicationMapping.No"));
            titleList.add(localeMessage.getMessage("alarmDegradationPath.mechanism"));
            titleList.add(localeMessage.getMessage("rping.gether"));
            titleList.add(localeMessage.getMessage("deviceDiscover.deviceIp"));
            titleList.add(localeMessage.getMessage("interfaceManager.ErrorDetails"));
            List<List<Object>> newRepeatVoList = new ArrayList<>();
            if (repeatVoList != null && repeatVoList.size() > 0){
                for (List<Object> list : repeatVoList) {
                    List<Object> newList = new ArrayList<>();
                    if (list.size() > 14){
                        newList.add(list.get(25));
                        newList.add(list.get(1));
                        newList.add(list.get(4));
                        newList.add(list.get(7));
                        newList.add(list.get(24));
                    }else {
                        newList.add(list.get(11));
                        newList.add(list.get(0));
                        newList.add(list.get(1));
                        newList.add(list.get(2));
                        newList.add(list.get(10));
                    }
                    newRepeatVoList.add(newList);
                }
            }
            excelFile(res, titleList, newRepeatVoList, "fileTemplate/template.xlsx", 0);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }
}
