package com.wdkj.plugs.virt.service.impl;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.exception.BusinessException;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.VirtHostConfigPO;
import com.wdkj.plugs.model.to.VirtHostImportData;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import com.wdkj.plugs.virt.dao.mysql.VirtHostConfigMapper;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.time.LocalDateTime;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;
import static com.wdkj.plugs.utils.enu.VirtHostExcelCellEnum.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/29
 * 描述：
 */
@Component
public class VirtHostExcelDataVerifyProcessor {

    private final Map<VirtHostExcelCellEnum, ExcelVerifyHandler> verifyHandler = new HashMap<>(VirtHostExcelCellEnum.values().length);

    private ExcelVerifyHandler defaultExcelVerifyHandler;

    private ExcelVerifyHandler saveDbExcelVerifyHandler;

    private volatile boolean initialize = false;

    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private VirtHostConfigMapper virtHostConfigMapper;

    private final String errorTemplateInfoPrefix = "序号%s错误:";

    public String getErrorTemplateInfoPrefix() {
        return EnumTypeHandleUtils.getMessage("SysDialConfigExportExcelEnum.ExportErrorMessage", errorTemplateInfoPrefix);
    }

    private static Logger logger = LoggerFactory.getLogger(VirtHostExcelDataVerifyProcessor.class);

    public VExcel excelVerify(VirtHostImportData importData) {
        try {
            if (!initialize) {
                synchronized (verifyHandler) {
                    if (!initialize) {
                        initDefault();
                        initialize = true;
                    }
                }
            }
            excelTitle(importData.getTitle());
            // 全部正确
            VExcel vExcel = doExcelVerifyData(importData);
            // 将错误数据进行排序
            sortExcelData(vExcel);
            return vExcel;
        } catch (Exception e) {
            logger.error("excel 导入失败, error => ", e);
            BusinessException.to(e.getMessage());
        } finally {
            clearCacheData();
        }
        return null;
    }

    private VExcel doExcelVerifyData(VirtHostImportData importData) {
        List<Object> title = importData.getTitle();
        Integer errorColIndex = null;
        if (!CollectionUtils.isEmpty(title)) {
            errorColIndex = title.size();
        }
        VExcel excelPojo = new VExcel();
        // 错误的数据
        List<List<Object>> repeatVoList = Lists.newLinkedList();
        // 正确的数据
        List<List<Object>> completeList = Lists.newLinkedList();

        // 具体的数据
        List<List<Object>> data = importData.getData();

        List<VirtHostImportExcelTitleRelation> excelTitleRelations = getExcelTitleRelation(importData);
        // 导入导出模板的任务编号列索引号
        VirtHostSerialNumberObject serialNumberCellIndex = getSerialNumberCellIndex(excelTitleRelations);
        VirtHostExcelCellEnum[] values = getImportVirtHostExcelCellEnum();
        for (List<Object> list : data) {
            //检查数据合法性
            VirtHostImportExcelResult excelResult = new VirtHostImportExcelResult(list, errorColIndex, excelTitleRelations);
            // (1)如果导出模板在导入，RowIndex 就是任务编号的列序号，
            // (2)如果下载模板在导入，RowIndex 就是excel中的序号列，
            excelResult.setRowIndex(serialNumberCellIndex.getRowIndex());
            excelResult.setUser(importData.getUser());
            excelResult.setErrorPromptPrefix(serialNumberCellIndex.getErrorPromptPrefix());
            if (checkData(excelResult, values)) {
                repeatVoList.add(list);
            } else {
                completeList.add(list);
            }
        }
        excelPojo.setExcleList(completeList);
        excelPojo.setRepeatVoList(repeatVoList);
        excelPojo.setTitleNameList(importData.getTitle());
        return excelPojo;
    }

    private VirtHostExcelCellEnum[] getImportVirtHostExcelCellEnum() {
        return VirtHostExcelCellEnum.importCell();
    }

    private ExcelVerifyHandler getExcelVerifyHandler(VirtHostExcelCellEnum configVerifyEnum) {
        return verifyHandler.getOrDefault(configVerifyEnum, defaultExcelVerifyHandler);
    }


    /***
     *  得到excel 错误信息
     */
    private String getDataErrorMag(VirtHostImportExcelResult excelDTO, VirtHostExcelCellEnum[] values) {
        if (Objects.isNull(values)) {
            values = getImportVirtHostExcelCellEnum();
        }
        List<String> errorMsg = Lists.newLinkedList();
        ExcelVerifyHandler excelVerifyHandler = null;
        // 获取验证的数据列
        for (VirtHostExcelCellEnum configVerifyEnum : values) {
            excelVerifyHandler = getExcelVerifyHandler(configVerifyEnum);
            if (Objects.isNull(excelVerifyHandler)) {
                continue;
            }
            // 执行验证的逻辑方法
            Result<String> verifyHandler = excelVerifyHandler.doVerifyHandler(excelDTO);
            if (MessageEnum.SUCCESS.code() != verifyHandler.getCode()) {
                // 添加错误信息
                errorMsg.add(verifyHandler.getMsg());
            }
        }
        if (!CollectionUtils.isEmpty(errorMsg)) {
            return StringUtils.join(errorMsg, BaseConstant.SEMICOLON_CN);
        }
        return null;
    }


    /***
     * 验证数据,是否有错误的数据
     */
    public boolean checkData(VirtHostImportExcelResult excelDTO, VirtHostExcelCellEnum[] values) {
        // 获取错误信息
        String errorStr = getDataErrorMag(excelDTO, values);
        if (StringUtils.isNotBlank(errorStr)) {
            errorStr = String.format("%s %s",
                    String.format(excelDTO.getErrorPromptPrefix(), excelDTO.getData().get(excelDTO.getRowIndex())),
                    errorStr);
            // 添加错误列的数据
            if (Objects.nonNull(excelDTO.getErrorColIndex())) {
                // excelDTO.getErrorColIndex()
                // 补位置元素，防止元素越界
                if (excelDTO.getErrorColIndex() >= excelDTO.getData().size()) {
                    excelDTO.getData().add(errorStr);
                } else {
                    excelDTO.getData().set(excelDTO.getErrorColIndex(), errorStr);
                }
            } else {
                excelDTO.getData().add(errorStr);
            }
            return true;
        }
        return false;
    }

    private VirtHostSerialNumberObject getSerialNumberCellIndex(List<VirtHostImportExcelTitleRelation> excelTitleRelations) {

        Integer serialNumberCellIndex = null;
        // 序号%s错误:
        String errorInfo = getErrorTemplateInfoPrefix();
        // 下载模板导入
        VirtHostImportExcelTitleRelation titleRelation = excelTitleRelations.stream().filter(relation -> Objects.equals(relation.getTitle(), VirtHostExcelCellEnum.CELL_0.getLabel())).findFirst().orElse(null);
        if (Objects.nonNull(titleRelation)) {
            serialNumberCellIndex = titleRelation.getColNumber();
        }
        return new VirtHostSerialNumberObject(serialNumberCellIndex, errorInfo);
    }

    /***
     * 得到 excel 表中的导入列的对应关系
     */
    public List<VirtHostImportExcelTitleRelation> getExcelTitleRelation(VirtHostImportData importData) {
        List<Object> title = Lists.newArrayList(importData.getTitle());
        if (CollectionUtils.isEmpty(title)) {
            return Collections.EMPTY_LIST;
        }
        List<VirtHostImportExcelTitleRelation> titleErrorMsg = Lists.newLinkedList();
        int index = 0;
        for (Object titleName : title) {
            titleErrorMsg.add(new VirtHostImportExcelTitleRelation(titleName.toString(), index));
            index++;
        }
        return titleErrorMsg;
    }


    private void clearCacheData() {
        VirtHostExcelCellEnum[] importVirtHostExcelCellEnum = getImportVirtHostExcelCellEnum();
        ExcelVerifyHandler excelVerifyHandler;
        for (VirtHostExcelCellEnum excelCellEnum : importVirtHostExcelCellEnum) {
            excelVerifyHandler = verifyHandler.get(excelCellEnum);
            if (Objects.nonNull(excelVerifyHandler)) {
                excelVerifyHandler.clearCache();
            }
        }
        if (Objects.nonNull(defaultExcelVerifyHandler)) {
            defaultExcelVerifyHandler.clearCache();
        }
        if (Objects.nonNull(saveDbExcelVerifyHandler)) {
            saveDbExcelVerifyHandler.clearCache();
        }
    }

    /***
     * 排序列数据，按照序号从小到大进行排列
     */
    private void sortExcelData(VExcel excel) {
        List<List<Object>> repeatVoList = excel.getRepeatVoList();
        if (!CollectionUtils.isEmpty(excel.getRepeatVoList())) {
            // 列对应的关系
            String name = VirtHostExcelCellEnum.CELL_0.getLabel();

            int index = 0, serialNumberCellIndex = -1;
            for (Object titleName : excel.getTitleNameList()) {
                if (name.equalsIgnoreCase(titleName.toString())) {
                    serialNumberCellIndex = index;
                    break;
                }
                index++;
            }
            final Integer serialNumberCell = serialNumberCellIndex;
            Collections.sort(repeatVoList, (o1, o2) -> {
                // 序号列
                Integer value1 = getSerialNumber(o1.get(serialNumberCell));
                Integer value2 = getSerialNumber(o2.get(serialNumberCell));
                if (value1.equals(value2)) {
                    return 0;
                }
                return value1.compareTo(value2);
            });
            excel.setRepeatVoList(repeatVoList);
        }
    }


    private Integer getSerialNumber(Object serialNumber) {
        Integer value = -1;
        try {
            if (Objects.nonNull(serialNumber) && StringUtils.isNotBlank(serialNumber.toString())) {
                value = Integer.valueOf(serialNumber.toString());
            }
        } catch (Exception e) {
            logger.error("导入任务序号填写错误");
        }
        return value;
    }


    private void excelTitle(List<Object> titleNameArrays) {

        if (CollectionUtils.isEmpty(titleNameArrays)) {
            //模板数据为空
            logger.error("当前 excel 表头信息数据为空");
            BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostIPVerify.NMPCWFFTCEH"));
        }
        // 到导入的excel模板列数据
        List<String> titleNameList =
                Lists.newArrayList(titleNameArrays)
                        .stream().map(o -> o.toString()).collect(Collectors.toList());

        boolean processor = false;
        // 模板的表头列信息
        VirtHostExcelCellEnum[] virtHostExcelCellEnums = VirtHostExcelCellEnum.importCell();
        List<String> tableTitleName = new ArrayList<>(virtHostExcelCellEnums.length);
        for (VirtHostExcelCellEnum excelCellEnum : virtHostExcelCellEnums) {
            tableTitleName.add(excelCellEnum.getLabel());
        }
        // 判断 导入的excel了表头中是否全部存在 模板的列信息
        int total = 0;
        for (String templateCell : tableTitleName) {
            if (titleNameList.contains(templateCell)) {
                total++;
            }
        }
        if (total >= tableTitleName.size()) {
            processor = true;
        }
        if (!processor) {
            BusinessException.to(EnumTypeHandleUtils.getMessage("VirtHostIPVerify.NMPCWFFTCEH"));
        }
    }

    public List<VirtHostConfigPO> getAddDatas(VExcel excelData, User user) {
        // 根据表头信息获取具体的处理器
        this.excelTitle(excelData.getTitleNameList());
        VirtHostImportData importData = new VirtHostImportData();
        importData.setTitle(excelData.getTitleNameList());
        importData.setData(excelData.getExcleList());
        importData.setUser(user);
        // 入库数据
        return buildModel(importData);
    }

    private List<VirtHostConfigPO> buildModel(VirtHostImportData importData) {
        List<List<Object>> addDataList = importData.getData();
        List<VirtHostConfigPO> saveList = new LinkedList<>();
        if (!CollectionUtils.isEmpty(addDataList)) {

            List<VirtHostImportExcelTitleRelation> excelTitleRelation = getExcelTitleRelation(importData);
            // 新增数据的处理器
            ExcelVerifyHandler dataDbService = saveDbExcelVerifyHandler;
            // 新增数据
            for (List<Object> list : addDataList) {
                VirtHostImportExcelResult excelResult = new VirtHostImportExcelResult(list, excelTitleRelation);
                excelResult.setUser(importData.getUser());
                Object value = dataDbService.convertValue(excelResult);
                if (Objects.isNull(value)) {
                    continue;
                }
                VirtHostConfigPO virtHostConfigPO = (VirtHostConfigPO) value;
                saveList.add(virtHostConfigPO);
            }
        }

        // 去重操作 导入模板存在重复数据时上传表格序号最大的那条数据
        // TODO 暂时没做

        // 返回结果
        return saveList;
    }

    static class VirtHostImportExcelTitleRelation {
        /***
         * 表格列头名称
         */
        private String title;
        /***
         * 列号
         */
        private Integer colNumber;

        public VirtHostImportExcelTitleRelation() {
        }

        public VirtHostImportExcelTitleRelation(String title, Integer colNumber) {
            this.title = title;
            this.colNumber = colNumber;
        }

        public String getTitle() {
            return title;
        }

        public void setTitle(String title) {
            this.title = title;
        }

        public Integer getColNumber() {
            return colNumber;
        }

        public void setColNumber(Integer colNumber) {
            this.colNumber = colNumber;
        }
    }

    static class VirtHostSerialNumberObject {
        private final Integer rowIndex;
        private final String errorPromptPrefix;


        public VirtHostSerialNumberObject(Integer rowIndex, String errorPromptPrefix) {
            this.rowIndex = rowIndex;
            this.errorPromptPrefix = errorPromptPrefix;
        }

        public Integer getRowIndex() {
            return rowIndex;
        }

        public String getErrorPromptPrefix() {
            return errorPromptPrefix;
        }
    }


    public class VirtHostImportExcelResult {

        // data  excel 每一行的数据
        private List<Object> data;
        // 表格头与excel中的数据列的对应关系
        private final List<VirtHostImportExcelTitleRelation> excelTitleRelations;

        // 错误信息显示的列号
        private Integer errorColIndex;

        // data 数据对应的excel的行号
        private Integer rowIndex;

        private Object user;

        private String errorPromptPrefix;

        public String getErrorPromptPrefix() {
            return errorPromptPrefix;
        }

        public void setErrorPromptPrefix(String errorPromptPrefix) {
            this.errorPromptPrefix = errorPromptPrefix;
        }

        public VirtHostImportExcelResult(List<Object> data, Integer errorColIndex, List<VirtHostImportExcelTitleRelation> excelTitleRelations) {
            this.data = data;
            this.errorColIndex = errorColIndex;
            this.excelTitleRelations = excelTitleRelations;
        }

        public VirtHostImportExcelResult(List<Object> data, List<VirtHostImportExcelTitleRelation> excelTitleRelations) {
            this.data = data;
            this.excelTitleRelations = excelTitleRelations;

        }

        public Object getUser() {
            return user;
        }

        public void setUser(Object user) {
            this.user = user;
        }

        public Integer getErrorColIndex() {
            return errorColIndex;
        }

        public void setErrorColIndex(Integer errorColIndex) {
            this.errorColIndex = errorColIndex;
        }

        public List<Object> getData() {
            return data;
        }

        public void setData(List<Object> data) {
            this.data = data;
        }

        public List<VirtHostImportExcelTitleRelation> getExcelTitleRelations() {
            return excelTitleRelations;
        }

        public Integer getRowIndex() {
            return rowIndex;
        }

        public void setRowIndex(Integer rowIndex) {
            this.rowIndex = rowIndex;
        }
    }

    interface ExcelVerifyHandler {

        default boolean clearCache() {
            return true;
        }

        default Object convertValue(Object o) {
            return o;
        }

        Result<String> doVerifyHandler(VirtHostImportExcelResult result);
    }

    protected abstract class AbstractExcelVerifyHandler implements ExcelVerifyHandler {

        @Override
        public Result<String> doVerifyHandler(VirtHostImportExcelResult result) {
            return new Result<>(MessageEnum.SUCCESS);
        }

        public void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations,
                             Map<String, Integer> titleNumberRelation,
                             List<String> colNames) {
            if (CollectionUtils.isEmpty(titleNumberRelation)) {
                excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                        colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
                ).forEach(dialConfigImportExcelTitleRelation -> {
                    titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
                });
            }
        }

    }

    public boolean getSpace(String valStr) {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return false;
        }
        String pattern = ".*\\s.*";
        String aCase = valStr.toLowerCase();
        if (Pattern.matches(pattern, aCase)) {
            return true;
        }
        if (aCase.contains(SPACE)) {
            return true;
        }
        return false;
    }


    private void initDefault() {
//       * 序号	* 机构	* 采集器编号	宿主机名称	* 运维等级	* 虚拟方式	* 设备IP	* 端口	* 用户名	* 密码	映射拨测探针
        // 序号
        verifyHandler.put(VirtHostExcelCellEnum.CELL_0, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            private Map<Integer, Integer> serialNumberDuplicationDataMap = new HashMap<>(512);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                serialNumberDuplicationDataMap.clear();
                return true;
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = VirtHostExcelCellEnum.CELL_0.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer number = -1;
                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();
                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    try {
                        number = Integer.valueOf(value.toString());
                        if (number < 1) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.lessOne"));
//                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                        }
                    } catch (Exception e) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.portInt"));
//                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                    }
                }
                if (number >= 1 && errorMsg.length() == 0) {
                    Integer serialNumber = serialNumberDuplicationDataMap.getOrDefault(number, null);
                    if (Objects.nonNull(serialNumber)) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemInputIs"));
                    } else {
                        serialNumberDuplicationDataMap.put(number, number);
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 机构、采集器编码、重复数据的验证
        verifyHandler.put(VirtHostExcelCellEnum.CELL_1, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            private Map<Integer, String> orgDataMap = new HashMap<>(50);
            private Map<Integer, List<SysGether>> orgGetherDataMap = new HashMap<>(50);
            // 唯一 ， value 为 机构
            private Map<String, Integer> existsDataMap = new HashMap<>(512);


            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                orgDataMap.clear();
                orgGetherDataMap.clear();
                existsDataMap.clear();
                return true;
            }

            public void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations,
                                 Map<String, Integer> titleNumberRelation, Object userObj,
                                 List<String> colNames) {
                super.initData(excelTitleRelations, titleNumberRelation, colNames);
                if (CollectionUtils.isEmpty(orgDataMap)) {
                    User user = (User) userObj;
                    List<Org> orgs = null;
                    List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
                    if (CollectionUtils.isEmpty(orgIds)) {
                        orgs = orgQueryService.queryAllOrg();
                    } else {
                        orgs = orgQueryService.queryOrgByIds(orgIds);
                    }
                    if (!CollectionUtils.isEmpty(orgs)) {
                        orgs.forEach(org -> {
                            orgDataMap.put(org.getId(), org.getOrgName());
                        });
                    }
                }

                if (CollectionUtils.isEmpty(orgGetherDataMap)) {
                    // 机构数据
                    for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                        Integer orgId = entry.getKey();
                        //查询组织下的采集器集合
                        List<SysGether> probeList = virtHostConfigMapper.getSnmpListByAuthorizedOrgId(orgId);
                        orgGetherDataMap.putIfAbsent(orgId, Lists.newLinkedList());
                        if (!CollectionUtils.isEmpty(probeList)) {
                            orgGetherDataMap.get(orgId).addAll(probeList);
                        }
                    }
                }

                if (CollectionUtils.isEmpty(existsDataMap)) {
                    // 查询已经存在的数据记录
                    VirtHostConfigQuery configQuery = new VirtHostConfigQuery();
                    configQuery.setOrgIds(Lists.newArrayList(orgDataMap.keySet()));
                    PageBounds pageBounds = new PageBounds(1, 1000000);
                    PageList<VirtHostConfigPO> virtHostConfigLists = virtHostConfigMapper.selectBySelective(configQuery, pageBounds);
                    if (!CollectionUtils.isEmpty(virtHostConfigLists)) {
                        virtHostConfigLists.forEach(virtHostConfigPO -> {
                            existsDataMap.put(virtHostConfigPO.getUniqueKey(), virtHostConfigPO.getId());
                        });
                    }
                }
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }


                // 机构
                String orgTitleName = VirtHostExcelCellEnum.CELL_1.getLabel();
                // 采集器
                String getherCodeTitleName = VirtHostExcelCellEnum.CELL_2.getLabel();
                // 设备IP
                String ipTitleName = VirtHostExcelCellEnum.CELL_6.getLabel();

                initData(excelTitleRelations, titleNumberRelation, obj.getUser(), Lists.newArrayList(ipTitleName, orgTitleName, getherCodeTitleName));

                List<Object> excelData = obj.getData();
                StringBuffer errorMsg = new StringBuffer();

                // 机构
                Integer colNumber = titleNumberRelation.getOrDefault(orgTitleName, -1);
                Object value = excelData.get(colNumber);

                String orgValue = null;
                Integer orgId = null;
                boolean orgExists = true;
                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + orgTitleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    Collection<String> orgNames = orgDataMap.values();
                    if (CollectionUtils.isEmpty(orgNames)) {
                        orgNames = Lists.newArrayList();
                    }
                    if (!orgNames.contains(value.toString())) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + orgTitleName + EnumTypeHandleUtils.getMessage("probeTask.DoesNotExist"));
//                        errorMsg.append("[" + orgTitleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                        orgExists = false;
                    } else {
                        orgValue = value.toString();
                        for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                            if (Objects.equals(entry.getValue(), value.toString())) {
                                orgId = entry.getKey();
                                break;
                            }
                        }
                    }
                }

                Integer getherId = null;
                if (orgExists) {
                    // 探针IP
                    colNumber = titleNumberRelation.getOrDefault(getherCodeTitleName, -1);
                    Object getherCodeValue = excelData.get(colNumber);
                    if (Objects.isNull(getherCodeValue) || StringUtils.isBlank(getherCodeValue.toString())) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + getherCodeTitleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                    } else {
                        // 机构
                        //查询组织下的探针ip集合
                        List<SysGether> getherList = orgGetherDataMap.getOrDefault(orgId, Lists.newLinkedList());
                        String probeCode = getherCodeValue.toString();
                        SysGether sysGether = getherList.stream().filter(gether -> {
                            return Objects.equals(gether.getCode(), probeCode);
                        }).findFirst().orElse(null);
                        if (null == sysGether) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(BaseConstant.SEMICOLON_CN);
                            }
                            errorMsg.append(EnumTypeHandleUtils.getMessage("snmpTask.TCDNEUTO") + probeCode + ")");
                        } else {
                            getherId = sysGether.getId();
                        }
                    }
                }

                colNumber = titleNumberRelation.getOrDefault(ipTitleName, -1);
                Object ipValueObj = excelData.get(colNumber);
                String ipValue = null;
                if (Objects.nonNull(ipValueObj) && StringUtils.isNotBlank(ipValueObj.toString())) {
                    if (IPCheckUtil.isCorrectIp(ipValueObj.toString())) {
                        // 用简写判断重复
                        ipValue = IpVerify.getShortIPv6(ipValueObj.toString());
                    }
                }

                // 判断重复数据
                if (Objects.nonNull(getherId) && StringUtils.isNotBlank(ipValue)) {
                    Integer orgTempId = orgId == null ? -1 : orgId;
                    String key = getherId + BaseConstant.COLON_SEPARATOR_2 + ipValue;
                    Integer existsOrgId = existsDataMap.getOrDefault(key, null);
                    if (existsOrgId != null) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(BaseConstant.SEMICOLON_CN);
                        }
                        String errorMsgStr = "";
                        if (existsOrgId.equals(orgTempId)) {
                            errorMsgStr = String.format(EnumTypeHandleUtils.getMessage("VirtHostIPVerify.Exists2"), orgValue);
                        } else {
                            errorMsgStr = EnumTypeHandleUtils.getMessage("VirtHostIPVerify.Exists");
                        }
                        errorMsg.append(errorMsgStr);
                    } else {
                        existsDataMap.put(key, orgTempId);
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 宿主机名称
        verifyHandler.put(CELL_3, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                return true;
            }


            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = CELL_3.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();
                if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                    if (value.toString().length() > FIGURE_60) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.length"));
                    } else {
                        String valStr = value.toString();
                        //判断是否有特殊字符（空格）
                        if (getSpace(valStr)) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.space"));
                        } else {
                            List<String> list = CheckUtil.extractChineseCharacters(valStr);
                            boolean verify = false;
                            // 一个中文算两个字符
                            if (!CollectionUtils.isEmpty(list) && list.size() > BaseConstant.FIGURE_60 / BaseConstant.FIGURE_2) {
                                verify = true;
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.chinese.length"));
                            }
                            // 英文状态
                            List<String> listEn = CheckUtil.extractEnglishCharacters(valStr);
                            if (!CollectionUtils.isEmpty(listEn) && listEn.size() > BaseConstant.FIGURE_60) {
                                if (!verify) {
                                    verify = true;
                                    if (errorMsg.length() > 0) {
                                        errorMsg.append(SEMICOLON_CN);
                                    }
                                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.length"));
                                }
                            }

                            if (list.size() * BaseConstant.FIGURE_2 + listEn.size() > BaseConstant.FIGURE_60) {
                                if (!verify) {
                                    verify = true;
                                    if (errorMsg.length() > 0) {
                                        errorMsg.append(SEMICOLON_CN);
                                    }
                                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.length"));
                                }
                            }
                        }
                    }
                }
                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 运维等级
        verifyHandler.put(CELL_4, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            private Map<Integer, String> maintainLevelDataMap = new HashMap<>(5);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                maintainLevelDataMap.clear();
                return true;
            }

            @Override
            public void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations, Map<String, Integer> titleNumberRelation, List<String> colNames) {
                super.initData(excelTitleRelations, titleNumberRelation, colNames);
                if (CollectionUtils.isEmpty(maintainLevelDataMap)) {
                    for (MaintainLevelEnum value : MaintainLevelEnum.values()) {
                        maintainLevelDataMap.put(value.code(), value.lable());
                    }
                }
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = CELL_4.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();
                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    Collection<String> maintainLevels = maintainLevelDataMap.values();
                    if (!maintainLevels.contains(value.toString())) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.TheDataIsIllegal"));
//                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                    }
                }
                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 虚拟方式、端口验证、是否启用Socket
        verifyHandler.put(VirtHostExcelCellEnum.CELL_5, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            private Map<Integer, String> vmTypeMap = new HashMap<>(5);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                vmTypeMap.clear();
                return true;
            }

            @Override
            public void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations, Map<String, Integer> titleNumberRelation, List<String> colNames) {
                super.initData(excelTitleRelations, titleNumberRelation, colNames);
                if (CollectionUtils.isEmpty(vmTypeMap)) {
                    for (VirtHostVmTypeEnum value : VirtHostVmTypeEnum.values()) {
                        vmTypeMap.put(value.getCode(), value.getLabel());
                    }
                }
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }

                // 虚拟方式
                String titleName = VirtHostExcelCellEnum.CELL_5.getLabel();
                // 端口
                String portTitleName = VirtHostExcelCellEnum.CELL_7.getLabel();
                // TLLS 验证
                String tllsTitleName = VirtHostExcelCellEnum.CELL_15.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName, portTitleName, tllsTitleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();

                StringBuffer errorMsg = new StringBuffer();

                // 虚拟方式
                Object value = excelData.get(colNumber);
                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    Collection<String> maintainLevels = vmTypeMap.values();
                    if (!maintainLevels.contains(value.toString())) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.error"));
                    } else {

                        // 当 虚拟方式 为 VMware 时, 端口不要，tlls 不要
                        // 当 虚拟方式 为 KVM  时, 端口必填，tlls 必填
                        Integer code = VirtHostVmTypeEnum.getCode(value.toString());
                        if (VirtHostVmTypeEnum.KVM.getCode().equals(code)) {

                            // 端口 验证
                            colNumber = titleNumberRelation.getOrDefault(portTitleName, -1);

                            Object portValue = excelData.get(colNumber);

                            if (Objects.isNull(portValue) || StringUtils.isBlank(portValue.toString())) {
                                // 设置默认端口
                            } else {
                                Integer number = null;
                                try {
                                    number = Integer.valueOf(portValue.toString());
                                    if (number < FIGURE_0 || number > FIGURE_65535) {
                                        if (errorMsg.length() > 0) {
                                            errorMsg.append(SEMICOLON_CN);
                                        }
                                        errorMsg.append("[" + portTitleName + EnumTypeHandleUtils.getMessage("interfaceManager.port"));
                                    }
                                } catch (Exception e) {
                                    if (errorMsg.length() > 0) {
                                        errorMsg.append(SEMICOLON_CN);
                                    }
                                    errorMsg.append("[" + portTitleName + EnumTypeHandleUtils.getMessage("interfaceManager.portInt"));
                                }
                            }


                            // ttls 验证
                            colNumber = titleNumberRelation.getOrDefault(tllsTitleName, -1);
                            Object tllsObjectValue = excelData.get(colNumber);
                            if (Objects.isNull(tllsObjectValue) || StringUtils.isBlank(tllsObjectValue.toString())) {
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append("[" + tllsTitleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                            } else {
                                String valueStr = tllsObjectValue.toString().toLowerCase();
                                if (!Objects.equals(YesAndNoEnum.YES.lable(), valueStr) &&
                                        !Objects.equals(YesAndNoEnum.NO.lable(), valueStr)) {
                                    if (errorMsg.length() > 0) {
                                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                                    }
                                    errorMsg.append("[" + tllsTitleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                                }
                            }

                        }
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // IP
        verifyHandler.put(CELL_6, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                return true;
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = CELL_6.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();
                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    if (!IPCheckUtil.isCorrectIp(value.toString())) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.ip"));
//                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IIEI"));
                    }
                }


                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 端口 （默认实现，起到占位的作用）
        verifyHandler.put(VirtHostExcelCellEnum.CELL_7, new AbstractExcelVerifyHandler() {
            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 用户名
        verifyHandler.put(VirtHostExcelCellEnum.CELL_8, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                return true;
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = VirtHostExcelCellEnum.CELL_8.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();

                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    if (value.toString().length() > FIGURE_60) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.length"));
                    } else {
                        if (getSpace(value.toString())) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.space"));
                        } else {
                            String error = CheckParamsUtils.checkStringToBlankSpaceAndChinese(value.toString(), titleName);
                            if (StringUtils.isNotBlank(error)) {
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.spaceandchinese"));
                            }
                        }
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 密码
        verifyHandler.put(VirtHostExcelCellEnum.CELL_9, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                return true;
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }
                String titleName = VirtHostExcelCellEnum.CELL_9.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);
                StringBuffer errorMsg = new StringBuffer();

                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.ItemCannotBe"));
                } else {
                    if (value.toString().length() > FIGURE_60) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.length"));
                    } else {
                        if (getSpace(value.toString())) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.space"));
                        } else {
                            String error = CheckParamsUtils.checkStringToBlankSpaceAndChinese(value.toString(), titleName);
                            if (StringUtils.isNotBlank(error)) {
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("interfaceManager.spaceandchinese"));
                            }
                        }
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }
        });
        // 映射拨测探针
        verifyHandler.put(VirtHostExcelCellEnum.CELL_10, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            private Map<Integer, List<SysGether>> orgGetherDataList = new HashMap<>(50);
            private Map<Integer, String> orgDataMap = new HashMap<>(50);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                orgGetherDataList.clear();
                orgDataMap.clear();
                return true;
            }

            private void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations,
                                  Map<String, Integer> titleNumberRelation, Object userObject, List<String> colNames) {
                super.initData(excelTitleRelations, titleNumberRelation, colNames);

                if (CollectionUtils.isEmpty(orgDataMap)) {
                    User user = (User) userObject;
                    List<Org> orgs = null;
                    List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
                    if (CollectionUtils.isEmpty(orgIds)) {
                        orgs = orgQueryService.queryAllOrg();
                    } else {
                        orgs = orgQueryService.queryOrgByIds(orgIds);
                    }
                    if (!CollectionUtils.isEmpty(orgs)) {
                        orgs.forEach(org -> {
                            orgDataMap.put(org.getId(), org.getOrgName());
                        });
                    }
                }

                if (CollectionUtils.isEmpty(orgGetherDataList)) {
                    //查询组织下的拨测探针集合
                    for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                        Integer orgId = entry.getKey();
                        //查询组织下的拨测探针集合
                        List<SysGether> probeList = virtHostConfigMapper.getProbeListByAuthorizedOrgId(orgId);
                        orgGetherDataList.putIfAbsent(orgId, Lists.newArrayList());
                        if (!CollectionUtils.isEmpty(probeList)) {
                            orgGetherDataList.get(orgId).addAll(probeList);
                        }
                    }
                }
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }

                // 机构
                String orgTitleName = VirtHostExcelCellEnum.CELL_1.getLabel();

                // 映射探针
                String titleName = VirtHostExcelCellEnum.CELL_10.getLabel();

                List<Object> excelData = obj.getData();

                initData(excelTitleRelations, titleNumberRelation, obj.user, Lists.newArrayList(titleName, orgTitleName));


                StringBuffer errorMsg = new StringBuffer();

                Integer colNumber = titleNumberRelation.getOrDefault(orgTitleName, -1);
                Object orgValue = excelData.get(colNumber);

                boolean orgExists = false;
                Integer orgId = null;
                if (Objects.nonNull(orgValue) && StringUtils.isNotBlank(orgValue.toString())) {
                    for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                        if (Objects.equals(entry.getValue(), orgValue.toString())) {
                            orgId = entry.getKey();
                            orgExists = true;
                            break;
                        }
                    }
                }
                // 存在才验证
                if (orgExists) {
                    // 得到拨测探针
                    colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                    Object value = excelData.get(colNumber);

                    if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
                        // 防止有多个
                        List<SysGether> gethers = orgGetherDataList.getOrDefault(orgId, Lists.newArrayList());

                        List<String> getherCode = ListUtils.StringToListStr(value.toString());
                        for (String code : getherCode) {
                            SysGether getherExists = gethers.stream().filter(gether -> Objects.equals(gether.getCode(), code)).findFirst().orElse(null);
                            if (getherExists == null) {
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append(EnumTypeHandleUtils.getMessage("probeTask.TPIDNEUTO.CODE") + code + ")");
                            }
                        }
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }


        });
        // 是否启用Socket
        verifyHandler.put(VirtHostExcelCellEnum.CELL_15, new AbstractExcelVerifyHandler() {
            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                return new Result<>(MessageEnum.SUCCESS);
            }

        });
        // 采集间隔
        verifyHandler.put(VirtHostExcelCellEnum.CELL_16, new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                return true;
            }

            @Override
            public Result<String> doVerifyHandler(VirtHostImportExcelResult obj) {
                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return new Result<>(MessageEnum.FAIL);
                }

                String titleName = VirtHostExcelCellEnum.CELL_16.getLabel();

                initData(excelTitleRelations, titleNumberRelation, Lists.newArrayList(titleName));

                Integer colNumber = titleNumberRelation.getOrDefault(titleName, -1);
                List<Object> excelData = obj.getData();
                Object value = excelData.get(colNumber);

                StringBuffer errorMsg = new StringBuffer();

                if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(SEMICOLON_CN);
                    }
                    errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.CanNotBeEmpty"));
                } else {
                    try {
                        // 1-9999正整数，默认60
                        Integer startTtl = Integer.parseInt(value.toString());
                        if (startTtl < FIGURE_1 || startTtl > FIGURE_9999) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IIMBGTOET1"));
                        }
                    } catch (Exception e) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + titleName + EnumTypeHandleUtils.getMessage("probeTask.IncorrectInput"));
                    }
                }

                if (errorMsg.length() > 0) {
                    return new Result<>(MessageEnum.FAIL, errorMsg.toString());
                }
                return new Result<>(MessageEnum.SUCCESS);
            }


        });
        // 入库处理数据
        saveDbExcelVerifyHandler = new AbstractExcelVerifyHandler() {

            private Map<String, Integer> titleNumberRelation = new HashMap<>(1);
            // 机构
            private Map<Integer, String> orgDataMap = new HashMap<>(50);
            // 采集器
            private Map<Integer, List<SysGether>> orgGetherDataMap = new HashMap<>(50);
            // 映射拨测探针
            private Map<Integer, List<SysGether>> orgProbeDataMap = new HashMap<>(50);

            @Override
            public boolean clearCache() {
                titleNumberRelation.clear();
                orgDataMap.clear();
                orgGetherDataMap.clear();
                orgProbeDataMap.clear();
                return true;
            }

            @Override
            public Object convertValue(Object o) {
                if (o instanceof VirtHostImportExcelResult) {
                    return build((VirtHostImportExcelResult) o);
                }
                return o;
            }


            public void initData(List<VirtHostImportExcelTitleRelation> excelTitleRelations,
                                 Map<String, Integer> titleNumberRelation, Object userObj,
                                 List<String> colNames) {
                super.initData(excelTitleRelations, titleNumberRelation, colNames);
                if (CollectionUtils.isEmpty(orgDataMap)) {
                    User user = (User) userObj;
                    List<Org> orgs = null;
                    List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
                    if (CollectionUtils.isEmpty(orgIds)) {
                        orgs = orgQueryService.queryAllOrg();
                    } else {
                        orgs = orgQueryService.queryOrgByIds(orgIds);
                    }
                    if (!CollectionUtils.isEmpty(orgs)) {
                        orgs.forEach(org -> {
                            orgDataMap.put(org.getId(), org.getOrgName());
                        });
                    }
                }

                if (CollectionUtils.isEmpty(orgGetherDataMap)) {
                    // 机构数据
                    for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                        Integer orgId = entry.getKey();
                        //查询组织下的采集器集合
                        List<SysGether> probeList = virtHostConfigMapper.getSnmpListByAuthorizedOrgId(orgId);
                        orgGetherDataMap.putIfAbsent(orgId, Lists.newArrayList());
                        if (!CollectionUtils.isEmpty(probeList)) {
                            orgGetherDataMap.get(orgId).addAll(probeList);
                        }
                    }
                }

                if (CollectionUtils.isEmpty(orgProbeDataMap)) {
                    //查询组织下的拨测探针集合
                    for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                        Integer orgId = entry.getKey();
                        //查询组织下的拨测探针集合
                        List<SysGether> probeList = virtHostConfigMapper.getProbeListByAuthorizedOrgId(orgId);
                        orgProbeDataMap.putIfAbsent(orgId, Lists.newArrayList());
                        if (!CollectionUtils.isEmpty(probeList)) {
                            orgProbeDataMap.get(orgId).addAll(probeList);
                        }
                    }
                }

            }


            private Object build(VirtHostImportExcelResult obj) {

                List<VirtHostImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
                if (CollectionUtils.isEmpty(excelTitleRelations)) {
                    return null;
                }

                List<Object> data = obj.getData();

                VirtHostExcelCellEnum[] values = VirtHostExcelCellEnum.importCell();
                List<String> titleNames = new ArrayList<>(values.length);
                for (VirtHostExcelCellEnum value : values) {
                    titleNames.add(value.getLabel());
                }
                // 初始化数据
                initData(excelTitleRelations, titleNumberRelation, obj.getUser(), titleNames);

                VirtHostConfigPO config = new VirtHostConfigPO();
                config.setState(StatusEnum.STATUS1.code());
                config.setCreateTime(LocalDateTime.now());
                config.setUpdateTs(Long.valueOf(DateUtil.getTs()));

                for (VirtHostExcelCellEnum value : values) {
                    buildDialConfig(config, value, data);
                }
                return config;
            }

            /***
             * 排除非法字符
             */
            private Object getDataValue(List<Object> excelData, VirtHostExcelCellEnum excelEnum) {
                Integer colNumber = titleNumberRelation.getOrDefault(excelEnum.getLabel(), -1);
                Object value = excelData.get(colNumber);
                if (Objects.nonNull(value.toString()) && StringUtils.isNotBlank(value.toString())) {
                    // 排除 --
                    if (!BaseConstant.BARRE.equalsIgnoreCase(value.toString())) {
                        return value;
                    }
                }
                return null;
            }

            private void buildDialConfig(VirtHostConfigPO config, VirtHostExcelCellEnum value, List<Object> data) {
                switch (value) {
                    case CELL_0: {
                        logger.info("序号列不处理");
                        break;
                    }
                    case CELL_1: {
                        // 机构
                        Object dataValue = getDataValue(data, CELL_1);
                        if (Objects.nonNull(dataValue)) {
                            Integer orgId = null;
                            for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                                if (Objects.equals(entry.getValue(), dataValue.toString())) {
                                    orgId = entry.getKey();
                                    break;
                                }
                            }
                            config.setOrgId(orgId);
                        }
                        break;
                    }
                    case CELL_2: {
                        // 采集器编号
                        Object dataValue = getDataValue(data, CELL_2);
                        if (Objects.nonNull(dataValue)) {
                            List<SysGether> values = orgGetherDataMap.getOrDefault(config.getOrgId(), Lists.newArrayList());
                            Integer getherId = null;
                            for (SysGether gether : values) {
                                if (Objects.equals(gether.getCode(), dataValue.toString())) {
                                    getherId = gether.getId();
                                    break;
                                }
                            }
                            config.setGetherId(getherId);
                        }
                        break;
                    }
                    case CELL_3: {
                        // 宿主机名称
                        Object dataValue = getDataValue(data, CELL_3);
                        if (Objects.nonNull(dataValue)) {
                            config.setName(dataValue.toString());
                        }
                        break;
                    }
                    case CELL_4: {
                        Object dataValue = getDataValue(data, CELL_4);
                        if (Objects.nonNull(dataValue)) {
                            config.setMaintainLevel(MaintainLevelEnum.code(dataValue.toString()));
                        }
                        break;
                    }
                    case CELL_5: {
                        Object dataValue = getDataValue(data, CELL_5);
                        if (Objects.nonNull(dataValue)) {
                            config.setVmHostType(VirtHostVmTypeEnum.getCode(dataValue.toString()));
                        }
                        break;
                    }
                    case CELL_6: {
                        Object dataValue = getDataValue(data, CELL_6);
                        if (Objects.nonNull(dataValue)) {
                            config.setIp(dataValue.toString());
                        }
                        break;
                    }
                    case CELL_7: {
                        Object dataValue = getDataValue(data, CELL_5);
                        if (Objects.nonNull(dataValue)) {
                            Integer code = VirtHostVmTypeEnum.getCode(dataValue.toString());
                            if (VirtHostVmTypeEnum.KVM.getCode().equals(code)) {
                                Object portDataValue = getDataValue(data, CELL_7);
                                if (Objects.nonNull(portDataValue)) {
                                    config.setApiPort(Integer.valueOf(portDataValue.toString()));
                                } else {
                                    // 默认端口
                                    config.setApiPort(16509);
                                }
                            } else {
                                config.setApiPort(0);
                            }
                        }
                        break;
                    }
                    case CELL_8: {
                        Object dataValue = getDataValue(data, CELL_8);
                        if (Objects.nonNull(dataValue)) {
                            config.setApiUser(dataValue.toString());
                        }
                        break;
                    }
                    case CELL_9: {
                        Object dataValue = getDataValue(data, CELL_9);
                        if (Objects.nonNull(dataValue)) {
                            config.setApiPassword(dataValue.toString());
                        }
                        break;
                    }
                    case CELL_10: {
                        // 拨测探针
                        Object dataValue = getDataValue(data, CELL_10);
                        if (Objects.nonNull(dataValue)) {

                            List<String> codes = ListUtils.StringToListStr(dataValue.toString());
                            List<SysGether> values = orgProbeDataMap.getOrDefault(config.getOrgId(), Lists.newArrayList());
                            List<String> updateCodes = new ArrayList<>();
                            for (String code : codes) {
                                SysGether sysGether = values.stream().filter(gether -> Objects.equals(gether.getCode(), code)).findFirst().orElse(null);
                                if (Objects.nonNull(sysGether)) {
                                    updateCodes.add(code);
                                }
                            }
                            if (!CollectionUtils.isEmpty(updateCodes)) {
                                config.setProbeId(StringUtils.join(updateCodes, ","));
                            }

                        }
                        break;
                    }
                    case CELL_15: {
                        // 启用TLLS
                        Object dataValue = getDataValue(data, CELL_15);
                        if (Objects.nonNull(dataValue)) {
                            Object dataVirtHostVmTypeValue = getDataValue(data, CELL_5);
                            if (Objects.nonNull(dataVirtHostVmTypeValue)) {
                                Integer code = VirtHostVmTypeEnum.getCode(dataVirtHostVmTypeValue.toString());
                                if (VirtHostVmTypeEnum.VM_WARE.getCode().equals(code)) {
                                    config.setKvmTls(null);
                                    break;
                                }
                            }
                            Integer tlls = null;
                            String valueStr = dataValue.toString().toLowerCase();
                            if (Objects.equals(YesAndNoEnum.NO.lable(), valueStr)) {
                                tlls = YesAndNoEnum.NO.code();
                            } else if (Objects.equals(YesAndNoEnum.YES.lable(), valueStr)) {
                                tlls = YesAndNoEnum.YES.code();
                            }
                            config.setKvmTls(tlls);
                        }
                        break;
                    }
                    case CELL_16: {
                        // 采集周期
                        Object dataValue = getDataValue(data, CELL_16);
                        if (Objects.nonNull(dataValue)) {
                            config.setGetherInterval(Integer.valueOf(dataValue.toString()));
                        }
                        break;
                    }
                }
            }


        };

        // 默认的处理器
        defaultExcelVerifyHandler = (result) -> {
            return new Result<>(MessageEnum.SUCCESS);
        };
    }

}
