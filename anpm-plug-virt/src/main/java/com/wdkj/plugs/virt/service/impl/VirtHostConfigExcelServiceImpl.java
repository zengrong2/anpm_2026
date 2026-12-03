package com.wdkj.plugs.virt.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.to.VirtHostImportData;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.virt.dao.mysql.VirtHostConfigMapper;
import com.wdkj.plugs.virt.service.IVirtHostConfigExcelService;
import com.wdkj.plugs.virt.service.IVirtHostConfigService;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.ASTERISK;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_2;


/**
 * 虚拟机配置 服务实现类
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
@Service
public class VirtHostConfigExcelServiceImpl implements IVirtHostConfigExcelService {


    private static Logger logger = LoggerFactory.getLogger(VirtHostConfigExcelServiceImpl.class);

    @Resource
    private VirtHostConfigMapper virtHostConfigMapper;

    @Resource
    private IVirtHostConfigService virtHostConfigService;

    @Resource
    private IVirtHostConfigExcelService virtHostConfigExcelService;
    @Resource
    public VirtHostExcelDataVerifyProcessor virtHostExcelDataVerifyProcessor;
    @Resource
    private ISecretKeyService secretKeyService;

    @Override
    public void downloadImportTemplateFile(HttpServletResponse response) {

        downloadImportTemplateFile(response, null, Collections.EMPTY_LIST, getExcelImportTemplatePath());
    }

    @Override
    public void exportSelectData(HttpServletResponse response, User user, VirtHostConfigQuery query) {
        List<List<Object>> dataList = Lists.newLinkedList();
        query.setPageNo(1);
        query.setPageSize(1000000);
        List<VirtHostConfigVo> virtHostConfigVos = virtHostConfigService.page(user, query);
        VirtHostExcelCellEnum[] values = VirtHostExcelCellEnum.exportCell();
        List<String> titleNames = new ArrayList<>(values.length);
        for (VirtHostExcelCellEnum value : values) {
            titleNames.add(value.getLabel());
        }
        if (!CollectionUtils.isEmpty(virtHostConfigVos)) {

            //主机名称、IP、运维等级、机构、采集器、虚拟方式、虚拟机数量、状态、最后采集时间
            List<Object> list = null;
            for (VirtHostConfigVo virtHostConfigVo : virtHostConfigVos) {
                list = Lists.newLinkedList();
                // 宿主机名称
                list.add(StringUtils.defaultIfBlank(virtHostConfigVo.getName(), ""));
                // IP
                list.add(StringUtils.defaultIfBlank(virtHostConfigVo.getIp(), ""));
                // 运维等级
                list.add(StringUtils.defaultIfBlank(MaintainLevelEnum.lable(virtHostConfigVo.getMaintainLevel()), ""));
                // 机构
                list.add(StringUtils.defaultIfBlank(virtHostConfigVo.getOrgName(), ""));
                // 采集器
                list.add(StringUtils.defaultIfBlank(virtHostConfigVo.getGetherName(), ""));
                // 虚拟方式
                VirtHostVmTypeEnum typeEnum = VirtHostVmTypeEnum.of(virtHostConfigVo.getVmHostType());
                if (Objects.nonNull(typeEnum)) {
                    list.add(typeEnum.getLabel());
                } else {
                    list.add("");
                }

                // 虚拟机数量
                if (Objects.nonNull(virtHostConfigVo.getVmNumber())) {
                    list.add(virtHostConfigVo.getVmNumber());
                } else {
                    list.add("");
                }
                // 状态
                if (Objects.nonNull(virtHostConfigVo.getState())) {
                    Integer state = virtHostConfigVo.getState();
//                    0--暂停，1-启用 ,2--主机连接失败，3--主机采集失败，4--采集器离线 ， 5 未检测
                    if (StatusEnum.STATUS0.code() == state) {
                        list.add(StatusEnum.IS_STOP.lable());
                    } else if (StatusEnum.STATUS1.code() == state) {
                        list.add(StatusEnum.IS_START.lable());
                    } else if (StatusEnum.STATUS2.code() == state) {
                        list.add(StatusEnum.IS_START.lable());
                    } else if (StatusEnum.STATUS3.code() == state) {
                        list.add(StatusEnum.IS_START.lable());
                    } else if (StatusEnum.STATUS4.code() == state) {
                        list.add(StatusEnum.IS_START.lable());
                    } else if (StatusEnum.STATUS5.code() == state) {
                        // 未检测
                        list.add(StatusEnum.IS_START.lable());
                    } else {
                        list.add("");
                    }
                } else {
                    list.add("");
                }
                // 最后采集时间
                list.add(StringUtils.defaultIfBlank(virtHostConfigVo.getLastTime(), ""));
                dataList.add(list);
            }
        }
        // 处理数据记录
        excelFile(response, titleNames, dataList);
    }

    private List<List<Object>> getExcelList(InputStream inputStream) throws Exception {
        List<List<Object>> excelList = ExcelUtils.readXlsxFirstSheet(inputStream);
        if (CollectionUtils.isEmpty(excelList)) {
            return Collections.EMPTY_LIST;
        }
        return excelList;
    }

    private List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        int titleSize = title.size();
        for (int i = 0, dataSize = excelList.size(); i < dataSize; i++) {
            List<Object> list = excelList.get(i);
            if (Objects.isNull(list)) {
                continue;
            }
            if (list.size() > titleSize) {
                list = list.subList(0, titleSize);
            }
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < titleSize) {
                list.add("");
            }
            //设置为null数据
            // 记录一下每行  null的数量 如果等于标题数量 证明该行没有数据  删除
            Integer nullNum = 0;
//            判断 当前行 是否存在数据  存在 则  nullNum就失效
            Boolean isExistData = false;
            for (int j = 0, size = list.size(); j < size; j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    nullNum++;
                    list.set(j, "");
                    if (nullNum >= titleSize && !isExistData) {
                        excelList.set(i, null);
                        break;
                    }
                } else {
                    isExistData = true;
                    list.set(j, getStr(String.valueOf(obj)));
                }
                //清空空数据
                if (StringUtils.isNotEmpty(getStr(String.valueOf(obj))) && excelList.get(i) == null) {
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    private String getStr(String value) {
        if (StringUtils.isNotBlank(value)) {
            value = StringUtils.trim(String.valueOf(value));
            if (StringUtils.isNotBlank(value)) {
                value = value.replace("\r|\n|", "");
            }
        }
        return value;

    }

    @Override
    public List<Object> headerColumn(List<Object> titleNameList) {
        // 替换 列头空格和‘*’等符号，排除错误列数据
        List<Object> title = Lists.newLinkedList(titleNameList);
        return title.stream().filter(o -> !Objects.equals(getExcelExportErrorColName(), o.toString()))
                .map(o -> {
                    String titleName = o.toString();
                    if (StringUtils.isNotBlank(titleName)) {
                        titleName = titleName.replaceAll("\\" + ASTERISK, "").trim();
                    }
                    return titleName;
                }).collect(Collectors.toList());
    }

    @Override
    public VExcel readExcel(MultipartFile files, User user) throws Exception {
        //解析excel数据
        List<List<Object>> excelList = getExcelList(files.getInputStream());
        if (CollectionUtils.isEmpty(excelList)) {
            BusinessException.to(MessageEnum.EXEL_EMPTY_FAIL.lable());
        }
        if (excelList.size() < FIGURE_2) {
            BusinessException.to(MessageEnum.EXEL_FAIL.lable());
        }
        //获取表头
        List<Object> title = Lists.newLinkedList(excelList.get(1));
        //移除表头,移除前2行
        excelList.remove(0);
        excelList.remove(0);

        //补全空数据
        excelList = makeUp(title, excelList);
        if (CollectionUtils.isEmpty(excelList)) {
            BusinessException.to(MessageEnum.EXEL_ERROR.lable());
        }
        // 替换 列头空格和‘*’等符号，排除错误列数据
        title = virtHostConfigExcelService.headerColumn(title);
        //检查数据的合法性
        VirtHostImportData importData = new VirtHostImportData();
        importData.setTitle(title);
        importData.setData(excelList);
        importData.setUser(user);
        return virtHostExcelDataVerifyProcessor.excelVerify(importData);
    }

    @Override
    public void adds(VExcel excelPojo, User user) {
        List<List<Object>> lists = excelPojo.getExcleList();
        List<Object> titleNameList = excelPojo.getTitleNameList();
        // 替换 列头空格和‘*’等符号，排除错误列数据
        titleNameList = virtHostConfigExcelService.headerColumn(titleNameList);
        // 重新new 一个对象
        VExcel vExcel = new VExcel();
        vExcel.setTitleNameList(titleNameList);
        vExcel.setExcleList(lists);
        List<VirtHostConfigPO> saveList = virtHostExcelDataVerifyProcessor.getAddDatas(vExcel, user);
        if (!CollectionUtils.isEmpty(saveList)) {
            try {
                for (VirtHostConfigPO config : saveList) {
                    // 对于 用户名与密码 进行加密处理
                    String apiPassword = config.getApiPassword();
                    String apiUser = config.getApiUser();
                    if (StringUtils.isNotBlank(apiPassword)) {
                        config.setApiPassword(secretKeyService.encryptByWeb(apiPassword));
                    }
                    if (StringUtils.isNotBlank(apiUser)) {
                        config.setApiUser(secretKeyService.encryptByWeb(apiUser));
                    }
                    virtHostConfigMapper.insert(config);
                }
            } catch (Exception e) {
                logger.error("保存主机任务失败 error=>", e);
                throw new RuntimeException(e);
            }
        }
    }

    @Override
    public void exportRepeatExcel(HttpServletResponse response, VExcel excelPojo) {
        List<List<Object>> dataList = Lists.newLinkedList();
        List<List<Object>> excelDataList = excelPojo.getRepeatVoList();
        List titleNameList = excelPojo.getTitleNameList();
        // 添加错误详情列
        titleNameList.add(getExcelExportErrorColName());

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
        downloadImportTemplateFile(response, titleNameList, 1, dataList, 2, getExcelImportTemplatePath());
    }

    private void downloadImportTemplateFile(HttpServletResponse response,
                                            List<String> title,
                                            int titleRowIndex,
                                            List<List<Object>> list,
                                            int dataRowStartIndex,
                                            String fileName) {

        try {
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=exportExcel.xlsx");
            OutputStream os = response.getOutputStream();
            Workbook book = getExportExcelWorkbook(fileName);
            ExcelUtils.devWriteDataToWorkbook(book, 0, title, titleRowIndex, list, dataRowStartIndex);
            // 添加 excel 模板下拉列表数据
            addExcelCellDataValidation(book, title);

            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] Error=>", e);
        }
    }

    private void addExcelCellDataValidation(Workbook book, List<String> titleAll) {

        Sheet sheet = book.getSheetAt(0);
        if (Objects.isNull(sheet)) {
            return;
        }

        Map<String, Integer> titleDataMap = Maps.newHashMap();

        int index = 0;
        int cellNumber = -1;
        for (String title : titleAll) {
            titleDataMap.put(title, index);
            index++;
        }

//        * 序号	* 机构	* 采集器编号	宿主机名称	* 运维等级	* 虚拟方式	* 是否启用TLLS	* 采集间隔	* 设备IP	* 端口	* 用户名	* 密码	映射拨测探针
        // 必填项 这只列头标识（修改颜色）
        List<String> mustTitleNameList =
                Lists.newArrayList(
                        VirtHostExcelCellEnum.CELL_0.getLabel(),
                        VirtHostExcelCellEnum.CELL_1.getLabel(),
                        VirtHostExcelCellEnum.CELL_2.getLabel(),
                        VirtHostExcelCellEnum.CELL_4.getLabel(),
                        VirtHostExcelCellEnum.CELL_5.getLabel(),
                        VirtHostExcelCellEnum.CELL_6.getLabel(),
                        VirtHostExcelCellEnum.CELL_8.getLabel(),
                        VirtHostExcelCellEnum.CELL_9.getLabel(),
                        VirtHostExcelCellEnum.CELL_16.getLabel());

        // 字体颜色
        Font redCellStyleFont = getRedCellStyleFont(book);
        final int headRowNum = 1;
        for (String cellName : mustTitleNameList) {
            // 序号
            cellNumber = titleDataMap.getOrDefault(cellName, -1);
            addRequiredIdentification(sheet, headRowNum, cellNumber, redCellStyleFont);
        }

    }

    public void excelFile(HttpServletResponse response,
                          List<String> title,
                          List<List<Object>> list) {

        downloadImportTemplateFile(response, title, list, getExcelExportPath());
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

    private void addRequiredIdentification(Sheet sheet, int headRowNum, int cellNumber, Font redCellStyleFont) {


        Row row = sheet.getRow(headRowNum);
        if (row != null) {
            Cell cell = row.getCell(cellNumber);
            String cellValue = cell.getStringCellValue();
            if (StringUtils.isNotBlank(cellValue)) {
                if (cellValue.matches("\\*")) {
                    return;
                }
                cell.setCellValue("* " + cellValue);
                // 将前 1 个字符设置为红色
                cell.getRichStringCellValue().applyFont((short) 0, (short) 1, redCellStyleFont);
            }

        }

    }

    private Font getRedCellStyleFont(Workbook book) {
        CellStyle redStyle = book.createCellStyle();
        Font redFont = book.createFont();
        redFont.setColor(IndexedColors.RED.getIndex());
        redStyle.setFont(redFont);
        return redFont;
    }

}
