package com.wdkj.plugs.flowAnalysis.service.impl;

import cn.hutool.core.lang.UUID;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.flowAnalysis.dao.click.IApplicationMappingMapper;
import com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedExportExcelService;
import com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedServer;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.po.sflow.ApplicationMapping;
import com.wdkj.plugs.model.po.sflow.ApplicationMappingExpanded;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedExportExcelService.ApplicationMappingExpandedExportLanguage.*;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_60;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/12/26
 * 描述：
 */
@Service
public class ApplicationMappingExpandedExportExcelServiceImpl implements IApplicationMappingExpandedExportExcelService {

    @Resource
    private LocaleMessage localeMessage;
    @Resource
    private IApplicationMappingExpandedServer applicationMappingExpandedServer;

    @Resource
    private IApplicationMappingMapper applicationMappingMapper;

    private static Logger logger = LoggerFactory.getLogger(ApplicationMappingExpandedExportExcelServiceImpl.class);


    @Override
    public void exportSelectData(HttpServletResponse response, User user, ApplicationMappingExpandedQuery query) {
        exportAllData(response, user, query);
    }

    @Override
    public void exportAllData(HttpServletResponse response, User user, ApplicationMappingExpandedQuery query) {

        List<List<Object>> dataList = Lists.newLinkedList();
        List<ApplicationMapping> mappingList = applicationMappingExpandedServer.selectAll(query);
        if (!CollectionUtils.isEmpty(mappingList)) {

            List<Object> list = null;
            Integer index = 1;
            for (ApplicationMapping mapping : mappingList) {
                list = Lists.newLinkedList();

                list.add(index);
                list.add(StringUtils.defaultIfBlank(mapping.getName(), ""));
                list.add(Objects.isNull(mapping.getPort()) || mapping.getPort() == 0 ? "" : mapping.getPort());
                list.add(StringUtils.defaultIfBlank(mapping.getIp(), ""));
                dataList.add(list);
                index++;
            }
        }
        // 处理数据记录
        excelFile(response, getExportExcelTitle(), 0, dataList, 1, getExcelExportPath());
    }

    @Override
    public void download(HttpServletResponse response) {
        downloadImportTemplateFile(response, null, Collections.EMPTY_LIST, getExcelTemplateExportPath());
    }

    @Override
    public VExcel readExcel(User user, List<Object> title, List<List<Object>> excelList, List<Integer> orgIds) {

        try {
            // 添加错误信息列
            title.add(getExcelExportErrorColName());
            VExcel excelPojo = new VExcel();
            List<List<Object>> repeatVoList = new ArrayList<>(50);
            List<List<Object>> completeList = new ArrayList<>(50);
            for (int i = 0; i < excelList.size(); i++) {
                List<Object> list = excelList.get(i);
                List<Object> checkData = checkData(title, list, orgIds);
                if (checkData == null) {
                    repeatVoList.add(list);
                } else {
                    completeList.add(list);
                }
            }


            // 判断是否唯一性 1、判断excel表中是否重复，2、验证数据库中是否重复
            if (!CollectionUtils.isEmpty(completeList)) {
                Map<String, Boolean> existsMap = new HashMap<>();
                // 判断重复取消查询当前机构下的数据
                ApplicationMappingExpandedQuery query = new ApplicationMappingExpandedQuery();
//                query.setOrgIds(orgIds);
                List<String> existsDbList = new ArrayList<>(100);
                List<ApplicationMapping> list = applicationMappingMapper.selectAllBySelective(query);
                if (!CollectionUtils.isEmpty(list)) {
                    existsDbList = list.stream().map(ApplicationMapping::toUniquenessKey).collect(Collectors.toList());
                }
                Iterator<List<Object>> iterator = completeList.iterator();
                while (iterator.hasNext()) {
                    List<Object> objects = iterator.next();
                    String key = getKey(objects);
                    boolean exists = false;
                    if (existsMap.containsKey(key)) {
                        // 重复了
                        exists = true;
                    } else {
                        // 放入对象
                        existsMap.put(key, true);
                    }
                    // 判断数据里面是否重复了。
                    if (existsDbList.contains(key)) {
                        exists = true;
                    }
                    // 确实重复了
                    if (exists) {
                        objects.add(localeMessage.getMessage("common.DataDuplication"));
                        repeatVoList.add(objects);
                        iterator.remove();
                    }
                }


                // 1、判断和数据里面是否相交
                if (!CollectionUtils.isEmpty(completeList) && !CollectionUtils.isEmpty(list)) {

                    // 验证是否相交
                    List<ApplicationMappingExpanded> applicationMappingExpandeds = new ArrayList<>(list.size() * 2);
                    for (ApplicationMapping mapping : list) {
                        applicationMappingExpandedServer.handleMapping(mapping);
                        applicationMappingExpandeds.addAll(mapping.getMappingExpandeds());
                    }

                    // 验证是否相交(判断和数据库中是否相交)
                    iterator = completeList.iterator();
                    while (iterator.hasNext()) {
                        List<Object> objects = iterator.next();
                        ApplicationMapping mapping = new ApplicationMapping();
                        // 设置IP信息
                        mapping.setIp(objects.get(3).toString());
                        // 端口
                        String post = objects.get(2).toString();
                        if (StringUtils.isNotBlank(post)) {
                            mapping.setPort(Integer.valueOf(post));
                        }

                        applicationMappingExpandedServer.handleMapping(mapping);
                        // 比较填写的IP是否有重复
                        String errorMsg = applicationMappingExpandedServer.validDuplicateIpMappingToError(mapping);
                        if (StringUtils.isNotBlank(errorMsg)) {
                            objects.add(errorMsg);
                            repeatVoList.add(objects);
                            iterator.remove();
                            continue;
                        }

                        List<ApplicationMappingExpanded> mappingExpandeds = mapping.getMappingExpandeds();
                        for (ApplicationMappingExpanded expanded : mappingExpandeds) {
                            for (ApplicationMappingExpanded applicationMappingExpanded : applicationMappingExpandeds) {
                                // 网段不一致，就直接跳过。
                                if (!StringUtils.equals(expanded.getIpPrefix(), applicationMappingExpanded.getIpPrefix())) {
                                    continue;
                                }
                                String ip1 = expanded.getStartIp() + "-" + expanded.getEndIp();
                                String ip2 = applicationMappingExpanded.getStartIp() + "-" + applicationMappingExpanded.getEndIp();
                                // ip 是否相交、端口号相同
                                if (IpVerify.ipRange1IntersectIpRange(ip1, ip2) && Objects.equals(expanded.getPort(), applicationMappingExpanded.getPort())) {
                                    objects.add(localeMessage.getMessage("deviceDiscover.TISOWTISOER"));
                                    repeatVoList.add(objects);
                                    iterator.remove();
                                    continue;
                                }
                            }
                        }

                    }

                    // 2、判断和表格中的其他元素是否相交
                    List<MappingObj> mappingObjs = MappingObj.to(completeList);
                    // 得到表格中的所有数据
                    List<ApplicationMappingExpanded> applicationMappingList = getExcelDataAll(mappingObjs);

                    int size = applicationMappingList.size();
                    // 判断两个网段是否包含了
                    for (int i = 0; i < size; i++) {
                        ApplicationMappingExpanded expanded = applicationMappingList.get(i);

                        for (int j = 0; j < size; j++) {

                            ApplicationMappingExpanded applicationMappingExpanded = applicationMappingList.get(j);
                            // 如果网段不一致，就直接跳过
                            if (!StringUtils.equals(expanded.getIpPrefix(), applicationMappingExpanded.getIpPrefix())) {
                                continue;
                            }
                            if (StringUtils.equals(expanded.getId(), applicationMappingExpanded.getId())) {
                                continue;
                            }
                            String ip1 = expanded.getStartIp() + "-" + expanded.getEndIp();
                            String ip2 = applicationMappingExpanded.getStartIp() + "-" + applicationMappingExpanded.getEndIp();
                            // 端口相同，IP 相交
                            if (IpVerify.ipRange1IntersectIpRange(ip1, ip2) && Objects.equals(expanded.getPort(), applicationMappingExpanded.getPort())) {
                                String parentId = expanded.getParentId();
                                MappingObj obj = mappingObjs.stream().filter(mappingObj -> {
                                    return StringUtils.equals(mappingObj.getId(), parentId);
                                }).findFirst().orElse(null);
                                if (Objects.nonNull(obj) && !obj.isDelete()) {
                                    obj.setDelete(true);
                                    obj.getObj().add(localeMessage.getMessage("deviceDiscover.TISOWTISOER"));
                                    repeatVoList.add(obj.getObj());
                                }
                            }
                        }
                    }

                    // 删除重复的元素数据
                    completeList = removeCompleteList(completeList,
                            mappingObjs.stream().filter(MappingObj::isDelete).map(MappingObj::getIndex).collect(Collectors.toList()));
                }
            }


            excelPojo.setExcleList(completeList);
            excelPojo.setTitleNameList(title);
            excelPojo.setRepeatVoList(repeatVoList);
            return excelPojo;
        } catch (Exception e) {
            throw e;
        }
    }

    private List<List<Object>> removeCompleteList(List<List<Object>> completeList, List<Integer> indexs) {
        if (CollectionUtils.isEmpty(indexs)) {
            return completeList;
        }
        List<List<Object>> completeLists = new ArrayList<>(completeList.size());
        Integer i = 0;
        for (List<Object> objects : completeList) {
            if (!indexs.contains(i)) {
                completeLists.add(objects);
            }
            i++;
        }
        return completeLists;
    }


    private List<ApplicationMappingExpanded> getExcelDataAll(List<MappingObj> completeList) {
        if (CollectionUtils.isEmpty(completeList)) {
            return Collections.EMPTY_LIST;
        }

        List<ApplicationMappingExpanded> applicationMappingExpandedList = new ArrayList<>();

        for (MappingObj expanded : completeList) {
            List<Object> objects = expanded.getObj();
            ApplicationMapping mapping = new ApplicationMapping();
            // 设置 唯一值
            mapping.setId(expanded.getId());
            // 设置IP信息
            mapping.setIp(objects.get(3).toString());
            // 端口
            String post = objects.get(2).toString();
            if (StringUtils.isNotBlank(post)) {
                mapping.setPort(Integer.valueOf(post));
            }
            applicationMappingExpandedServer.handleMapping(mapping);
            applicationMappingExpandedList.addAll(mapping.getMappingExpandeds());
        }
        return applicationMappingExpandedList;
    }

    public String getKey(List<Object> objects) {
        return StringUtils.join(
                new String[]{
                        StringUtils.defaultIfBlank(objects.get(1).toString(), ""),
                        StringUtils.defaultIfBlank(objects.get(2).toString(), ""),
                        StringUtils.defaultIfBlank(objects.get(3).toString(), "")},
                "_");
    }

    public List<Object> checkData(List<Object> title, List<Object> data, List<Integer> orgIds) {

        // 序号,应用名称，端口，ip
        Object value = data.get(0);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            data.add(localeMessage.getMessage("applicationMapping.no.empty"));
            return null;
        } else {
            try {
                Integer.valueOf(value.toString());
            } catch (Exception e) {
                data.add(localeMessage.getMessage("applicationMapping.no.error"));
                return null;
            }
        }
        // 应用名称
        value = data.get(1);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            data.add(localeMessage.getMessage("applicationMapping.name.error"));
            return null;
        } else {
            String valStr = value.toString();
            if (valStr.length() > FIGURE_60) {
                data.add(localeMessage.getMessage("applicationMapping.name.length.error"));
                return null;
            }
        }

        // 端口
        value = data.get(2);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            try {
                Integer val = Integer.valueOf(value.toString());
                if (val < BaseConstant.FIGURE_1 || val > BaseConstant.FIGURE_65535) {
                    data.add(localeMessage.getMessage("applicationMapping.port.error"));
                    return null;
                }
            } catch (Exception e) {
                logger.error("导入数据端口信息输入有误");
                data.add(localeMessage.getMessage("applicationMapping.port.error"));
                return null;
            }
        }
        // ip
        value = data.get(3);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            data.add(localeMessage.getMessage("applicationMapping.ip.empty.error"));
            return null;
        } else {
            String mappingIp = value.toString();
            if (mappingIp.length() > BaseConstant.FIGURE_60) {
                data.add(localeMessage.getMessage("applicationMapping.ip.length.error"));
                return null;
            }
            if (!validMappingIp(mappingIp)) {
                data.add(localeMessage.getMessage("applicationMapping.ip.error"));
                return null;
            }
        }

        return data;
    }

    /***
     * 验证IP信息
     */
    @Override
    public boolean validMappingIp(String mappingIp) {
        try {
            ApplicationMapping mapping = new ApplicationMapping();
            mapping.setIp(mappingIp);
            mapping.checkParam();
            applicationMappingExpandedServer.handleMapping(mapping);
        } catch (Exception e) {
            logger.error("验证IP不通过,error=>", e);
            return false;
        }
        return true;
    }

    @Override
    public List<List<Object>> getExcelList(InputStream inputStream) throws Exception {
        List<List<Object>> excelList = ExcelUtils.readXlsxFirstSheet(inputStream);
        List<Object> title = new ArrayList<>();
        for (Object obj : excelList.get(1)) {
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty((String) obj)) {
                title.add(String.valueOf(obj));
            }
        }
        checkTitleList(title);
        return excelList;
    }

    private void checkTitleList(List<Object> titleList) throws Exception {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.isEmpty()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        if (titleTemplateList == null || titleTemplateList.isEmpty()) {
            throw new Exception(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                throw new Exception(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
        }
    }


    private List<String> getExportExcelTitle() {
        List<String> titleList = new ArrayList<>();
        titleList.add(localeMessage.getMessage("applicationMapping.No"));
        titleList.add(localeMessage.getMessage("applicationMapping.name"));
        titleList.add(localeMessage.getMessage("applicationMapping.port"));
        titleList.add(localeMessage.getMessage("applicationMapping.ip"));
        return titleList;
    }


    @Override
    public void repeatExcelExport(HttpServletResponse response, VExcel excel) {
        List<List<Object>> dataList = Lists.newLinkedList();
        // 重复的数据
        List<List<Object>> excelDataList = excel.getRepeatVoList();
        // 标题列
        List titleNameList = excel.getTitleNameList();
        // 添加错误详情列
//        titleNameList.add(getExcelExportErrorColName());

        if (!CollectionUtils.isEmpty(excelDataList)) {
            List<Object> list = null;
            int titleSize = titleNameList.size();
            for (List<Object> objects : excelDataList) {

                list = Lists.newLinkedList();

                for (int index = 0; index < titleSize; index++) {
                    list.add(objects.get(index));
                }
                dataList.add(list);
            }
        }
        // 处理数据记录
        excelFile(response, titleNameList, 1, dataList, 2, getExcelTemplateExportPath());
    }


    @Override
    public List<String> getTitleList() {
        String fileName = getExcelTemplateExportPath();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + fileName);
        } catch (Exception e) {
            logger.info("GetResource[ClassPathResource] deviceInfo.xlsx  Error={}", e.getMessage());
        }
        try {
            if (file == null) {
                String path = System.getProperty("user.dir") + File.separator + fileName;
                file = new File(path);
            }
            InputStream is = new FileInputStream(file);
            List<List<Object>> excelTemplate = ExcelUtils.readXlsxFirstSheet(is);
            List<String> title = new ArrayList<>();
            for (Object obj : excelTemplate.get(1)) {
                if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty((String) obj)) {
                    title.add(String.valueOf(obj));
                }
            }
            return title;
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    public void excelFile(HttpServletResponse response,
                          List<String> title,
                          Integer titleRowIndex,
                          List<List<Object>> list,
                          Integer dataRowIndex,
                          String path) {
        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(path);
            ExcelUtils.devWriteDataToWorkbook(book, 0, title, titleRowIndex, list, dataRowIndex);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book, title);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    private void addExcelCellDataValidation(Workbook book, List<String> titleAll) {
        Map<String, Integer> titleDataMap = Maps.newHashMap();
        int index = 0;
        for (String title : titleAll) {
            if (!title.matches("\\*")) {
                continue;
            }
            titleDataMap.put(title, index);
            index++;
        }

        if (CollectionUtils.isEmpty(titleDataMap)) {
            return;
        }
        Sheet sheet = book.getSheetAt(0);
        if (Objects.isNull(sheet)) {
            return;
        }
        // 字体颜色
        Font redCellStyleFont = getRedCellStyleFont(book);
        final int headRowNum = 1;
        for (Map.Entry<String, Integer> entry : titleDataMap.entrySet()) {
            addRequiredIdentification(sheet, headRowNum, entry.getValue(), redCellStyleFont);
        }
    }


    private Font getRedCellStyleFont(Workbook book) {
        CellStyle redStyle = book.createCellStyle();
        Font redFont = book.createFont();
        redFont.setColor(IndexedColors.RED.getIndex());
        redStyle.setFont(redFont);
        return redFont;
    }

    private void addRequiredIdentification(Sheet sheet, int headRowNum, int cellNumber, Font redCellStyleFont) {


        Row row = sheet.getRow(headRowNum);
        if (row != null) {
            Cell cell = row.getCell(cellNumber);
            String cellValue = cell.getStringCellValue();
            if (StringUtils.isNotBlank(cellValue)) {
                cellValue = cellValue.replaceAll("\\*", "");
                cell.setCellValue("* " + cellValue);
                // 将前 1 个字符设置为红色
                cell.getRichStringCellValue().applyFont((short) 0, (short) 1, redCellStyleFont);
            }

        }

    }

    /***
     * 下载原始模板数据
     */
    public void downloadImportTemplateFile(HttpServletResponse response,
                                           List<String> title,
                                           List<List<Object>> list,
                                           String fileName) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(fileName);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }


    public Workbook getExportExcelWorkbook(String excelPath) {
        if (StringUtils.isBlank(excelPath)) {
            excelPath = getExcelExportPath();
        }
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

    static class MappingObj {
        private String id;
        private Integer index;
        private List<Object> obj;
        private boolean delete;

        public boolean isDelete() {
            return delete;
        }

        public void setDelete(boolean delete) {
            this.delete = delete;
        }

        public static List<MappingObj> to(List<List<Object>> completeList) {
            List<MappingObj> mappingObjs = new ArrayList<>(completeList.size());
            Integer index = 0;
            for (List<Object> objects : completeList) {
                MappingObj obj = new MappingObj();
                obj.setId(UUID.fastUUID().toString().replaceAll("-", ""));
                obj.setIndex(index++);
                obj.setObj(objects);
                obj.setDelete(false);
                mappingObjs.add(obj);
            }
            return mappingObjs;
        }

        public Integer getIndex() {
            return index;
        }

        public void setIndex(Integer index) {
            this.index = index;
        }

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }

        public List<Object> getObj() {
            return obj;
        }

        public void setObj(List<Object> obj) {
            this.obj = obj;
        }
    }

}
