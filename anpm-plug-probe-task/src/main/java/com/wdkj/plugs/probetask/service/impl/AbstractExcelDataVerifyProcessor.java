package com.wdkj.plugs.probetask.service.impl;

import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.to.*;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigExportImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.ExcelDataVerifyServiceProcessor;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyProcessor;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.TypeEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.BeansException;
import org.springframework.context.ApplicationContext;
import org.springframework.context.ApplicationContextAware;
import org.springframework.util.CollectionUtils;

import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/2
 * 描述：
 */
public abstract class AbstractExcelDataVerifyProcessor implements IExcelDataVerifyProcessor, ApplicationContextAware {

    private final String errorTemplateInfoPrefix = "序号%s错误:";

    private static Logger logger = LoggerFactory.getLogger(AbstractExcelDataVerifyProcessor.class);

    private DialConfigBaseExcelDataVerifyProcessor dialConfigBaseExcelDataVerifyProcessor;

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) throws BeansException {
        this.dialConfigBaseExcelDataVerifyProcessor = applicationContext.getBean(DialConfigBaseExcelDataVerifyProcessor.class);
        Objects.requireNonNull(dialConfigBaseExcelDataVerifyProcessor, "处理类不存在");
    }

    public String getErrorTemplateInfoPrefix() {
        return EnumTypeHandleUtils.getMessage("SysDialConfigExportExcelEnum.ExportErrorMessage", errorTemplateInfoPrefix);
    }

    /***
     * 获取表格原始的列头
     */
    public abstract List<String> getTableTitleName();

    // 新增要验证的数据
    public abstract SysDialConfigVerifyEnum[] getAddExecSysDialConfigVerifyType();

    public abstract IExcelDataVerifyService getIExcelDataVerifyService(SysDialConfigVerifyEnum configVerifyEnum);

    // 编辑要验证的类型
    public SysDialConfigVerifyEnum[] getUpdateExecSysDialConfigVerifyType() {
        return new SysDialConfigVerifyEnum[]{
                SysDialConfigVerifyEnum.DIAL_ORG_GROUP_PARAM,
                SysDialConfigVerifyEnum.DIAL_TTL_PARAM,
                SysDialConfigVerifyEnum.DIAL_MAINTAIN_LEVEL_AND_DEVICE_TYPE_PARAM,
                SysDialConfigVerifyEnum.DIAL_DEST_IP_NAME_PARAM,
                SysDialConfigVerifyEnum.DIAL_ALARM_PARAM,
                SysDialConfigVerifyEnum.DIAL_DELAY_THRESHOLD_SENS_PARAM,
        };
    }

    // dialConfigBaseExcelDataVerifyProcessor.doExcelVerify 执行完过后，有错误要验证的类型
    public SysDialConfigVerifyEnum[] getRepeatErrroExecSysDialConfigVerifyType() {
        return new SysDialConfigVerifyEnum[]{
                SysDialConfigVerifyEnum.DIAL_TTL_PARAM,
                SysDialConfigVerifyEnum.DIAL_MAINTAIN_LEVEL_AND_DEVICE_TYPE_PARAM,
                SysDialConfigVerifyEnum.DIAL_DEST_IP_NAME_PARAM,
                SysDialConfigVerifyEnum.DIAL_PARAM_PARAM,
                SysDialConfigVerifyEnum.DIAL_ALARM_PARAM,
                SysDialConfigVerifyEnum.DIAL_DELAY_THRESHOLD_SENS_PARAM
        };
    }


    public IExcelDataVerifyService getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum configVerifyEnum) {
        IExcelDataVerifyService dataDbService = getIExcelDataVerifyService(configVerifyEnum);
        if (Objects.isNull(dataDbService)) {
            logger.error("找不到数据库的处理器");
            throw new RuntimeException("找不到数据库的处理器");
        }
        return dataDbService;
    }


    /***
     * 判断数据是编辑还是新增
     */
    public ExcelDataObject getExcelDataSaveOrUpdateObject(DialConfigImportData importData) {
        // 判断是保存还是编辑
        // 参见 类 ： DialDataSaveAndUpdateVerifyServiceImpl
        IExcelDataVerifyService dataDbService = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_SAVE_UPDATE_VERIFY);
        List<List<Object>> updateDataList = Lists.newLinkedList();
        List<List<Object>> addDataList = Lists.newLinkedList();
        // 正确的数据
        List<List<Object>> dataList = importData.getData();
        // 列对应的关系
        List<DialConfigImportExcelTitleRelation> excelTitleRelation = getExcelTitleRelation(importData);

        // 验证是否有编辑的数据
        for (List<Object> list : dataList) {
            DialConfigImportExcelResult excelResult = new DialConfigImportExcelResult(list, excelTitleRelation);
            excelResult.setUser(importData.getUser());
            Result<String> verifyHandler = dataDbService.verifyHandler(excelResult);
            if (MessageEnum.SUCCESS.code() == verifyHandler.getCode()) {
                if (IExcelDataVerifyService.ADD_STATE.equals(verifyHandler.getData().toString())) {
                    addDataList.add(list);
                } else {
                    updateDataList.add(list);
                }
            }
        }
        return new ExcelDataObject(updateDataList, addDataList);
    }

    /***
     * 所有任务加起来发包数据每分钟不允许大于3万 的判断处理逻辑
     * @author zxq(956607644 @ qq.com)
     * @date 2023/8/31 10:58
     * @param
     */
    public VExcel handleLimitMaxPacketNumTotal(DialConfigImportData importData) {

        // 参见处理类 ： DialPacketNumLimitDataVerifyServiceImpl
        IExcelDataVerifyService service = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_PACKET_NUM_LIMIT_VERIFY);
        // 列对应的关系
        List<DialConfigImportExcelTitleRelation> excelTitleRelation = getExcelTitleRelation(importData);
        DialConfigImportDataPacketNumVerifyResult excelResult = new DialConfigImportDataPacketNumVerifyResult(null, excelTitleRelation);
        excelResult.setUser(importData.getUser());
        // 正确的数据
        excelResult.setDataList(importData.getData());
        Result<Object> result = service.verifyHandler(excelResult);
        if (MessageEnum.SUCCESS.code() == result.getCode()) {
            return (VExcel) result.getData();

        }
        return new VExcel();
    }


    /***
     * 排序列数据，按照序号从小到大进行排列
     */
    private void sortExcelData(VExcel excel) {
        List<List<Object>> repeatVoList = excel.getRepeatVoList();
        if (!CollectionUtils.isEmpty(excel.getRepeatVoList())) {
            // 列对应的关系
            String name = SysDialConfigExportImportExcelEnum.CELL_0.getName();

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
            logger.error("导入拨测任务序号填写错误");
        }
        return value;
    }

    /***
     *  验证 excel 数据
     */
    @Override
    public VExcel excelVerify(DialConfigImportData importData) {

        try {
            // 机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP+目标端口（ICMP协议时不判断该项）
            // 1. 先通过 唯一性判断 当前excel数据是编辑还是修改。
            // 2. 新增 走新增的判断逻辑
            // 3. 编辑走编辑的判断逻辑
            // TODO 验证 机构+探针IP+探针端口（ICMP协议时不判断该项）+拨测协议+目标IP+目标端口（ICMP协议时不判断该项） 是否合法
            VExcel vExcel1 = dialConfigBaseExcelDataVerifyProcessor.doExcelVerify(importData);
            // 如果有错，直接返回
            if (!CollectionUtils.isEmpty(vExcel1.getRepeatVoList())) {
                // 有一部分正确的数据
                if (!CollectionUtils.isEmpty(vExcel1.getExcleList())) {
                    VExcel vExcel = doExcelVerifyData(importData, vExcel1);
                    if (!CollectionUtils.isEmpty(vExcel.getExcleList())) {
                        vExcel1.setExcleList(vExcel.getExcleList());
                    } else {
                        vExcel1.setExcleList(Collections.EMPTY_LIST);
                    }
                    if (!CollectionUtils.isEmpty(vExcel.getRepeatVoList())) {
                        vExcel1.getRepeatVoList().addAll(vExcel.getRepeatVoList());
                    }
                }
                addRepeatDataOtherVerifyData(importData, vExcel1);
                sortExcelData(vExcel1);
                return vExcel1;
            }

            // 全部正确
            VExcel vExcel = doExcelVerifyData(importData, vExcel1);
            sortExcelData(vExcel);
            return vExcel;
        } catch (Exception e) {
            logger.error("excel 导入失败, error => ", e);
            throw new RuntimeException(e);
        } finally {
            this.clearCacheData();
        }
    }

    protected void addRepeatDataOtherVerifyData(DialConfigImportData importData, VExcel vExcel) {

        List<List<Object>> repeatVoList = vExcel.getRepeatVoList();
        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }
        List<DialConfigImportExcelTitleRelation> excelTitleRelations = getExcelTitleRelation(importData);
        SysDialConfigVerifyEnum[] values = getRepeatErrroExecSysDialConfigVerifyType();
        for (List<Object> list : repeatVoList) {
            //检查数据合法性
            DialConfigImportExcelResult excelResult = new DialConfigImportExcelResult(list, excelTitleRelations);
            excelResult.setUser(importData.getUser());
            String dataErrorMag = getDataErrorMag(excelResult, values);
            if (StringUtils.isNotBlank(dataErrorMag)) {
                int lastDataIndex = list.size() - 1;
                Object o = list.get(lastDataIndex);
                if (Objects.nonNull(o)) {
                    String error = String.format("%s%s%s", o.toString(), BaseConstant.SEMICOLON_CN, dataErrorMag);
                    list.set(lastDataIndex, error);
                }
            }
        }

    }

    private VExcel doExcelVerifyData(DialConfigImportData importData, VExcel vExcel1) {

        VExcel vExcel = new VExcel();
        vExcel.setTitleNameList(importData.getTitle());
        vExcel.setRepeatVoList(Lists.newLinkedList());
        vExcel.setExcleList(Lists.newLinkedList());

        // 正确的数据（得到编辑和新增的数据记录）
        ExcelDataObject excelDataSaveOrUpdateObject = getExcelDataSaveOrUpdateObject(new DialConfigImportData()
                .setData(vExcel1.getExcleList())
                .setTitle(importData.getTitle())
                .setLisenceNum(importData.getLisenceNum())
                .setUser(importData.getUser()));

        if (!CollectionUtils.isEmpty(excelDataSaveOrUpdateObject.getAddDataList())) {
            // 新增数据
            DialConfigImportData addImportData = new DialConfigImportData()
                    .setData(excelDataSaveOrUpdateObject.getAddDataList())
                    .setUser(importData.getUser())
                    .setLisenceNum(importData.getLisenceNum())
                    .setTitle(importData.getTitle());
            // 验证新增的数据是否合法
            VExcel addExcel = doExcelVerify(addImportData, getAddExecSysDialConfigVerifyType());
            // 错误的数据
            if (!CollectionUtils.isEmpty(addExcel.getRepeatVoList())) {
                vExcel.getRepeatVoList().addAll(addExcel.getRepeatVoList());
            }

            // 正确的数据
            if (!CollectionUtils.isEmpty(addExcel.getExcleList())) {
                // 截取license的数量
                Integer lisenceNum = importData.getLisenceNum();
                // 如果 lisenceNum 等于或者小于 0 的时候，就不处理新增的数据了。只处理编辑的数据了
                if (Objects.nonNull(lisenceNum) && lisenceNum > 0) {

                    List<List<Object>> excleList = addExcel.getExcleList();
                    if (excleList.size() > lisenceNum) {
                        List<List<List<Object>>> partition = Lists.partition(excleList, lisenceNum);
                        if (!CollectionUtils.isEmpty(partition)) {
                            excleList = partition.get(0);
                        }
                    }

                    // 对于新增的数据数据，需要进行发包数大小的验证(所有任务加起来发包数据每分钟不允许大于3万)。
                    VExcel excelDataObject = handleLimitMaxPacketNumTotal(
                            new DialConfigImportData()
                                    .setData(excleList)
                                    .setUser(importData.getUser())
                                    .setTitle(importData.getTitle()));

                    if (!CollectionUtils.isEmpty(excelDataObject.getRepeatVoList())) {
                        vExcel.getRepeatVoList().addAll(excelDataObject.getRepeatVoList());
                    }

                    if (!CollectionUtils.isEmpty(excelDataObject.getExcleList())) {
                        vExcel.getExcleList().addAll(excelDataObject.getExcleList());
                    }
                }
            }

        }

        // 对于编辑数据进行 验证
        if (!CollectionUtils.isEmpty(excelDataSaveOrUpdateObject.getUpdateDataList())) {
            // 编辑数据
            DialConfigImportData update = new DialConfigImportData()
                    .setData(excelDataSaveOrUpdateObject.getUpdateDataList())
                    .setUser(importData.getUser())
                    .setLisenceNum(importData.getLisenceNum())
                    .setTitle(importData.getTitle());

            VExcel updateExcel = doExcelVerify(update, getUpdateExecSysDialConfigVerifyType());
            if (!CollectionUtils.isEmpty(updateExcel.getRepeatVoList())) {
                vExcel.getRepeatVoList().addAll(updateExcel.getRepeatVoList());
            }
            if (!CollectionUtils.isEmpty(updateExcel.getExcleList())) {
                vExcel.getExcleList().addAll(updateExcel.getExcleList());
            }
        }
        return vExcel;
    }


    /***
     * 得到序号列
     * @author zxq(956607644 @ qq.com)
     * @date 2023/8/30 10:56
     * @param excelTitleRelations

     * @return java.lang.Integer
     */
    private SerialNumberObject getSerialNumberCellIndex(List<DialConfigImportExcelTitleRelation> excelTitleRelations) {

        Integer serialNumberCellIndex = null;
        // 序号%s错误:
        String errorInfo = getErrorTemplateInfoPrefix();
        // 下载模板导入
        DialConfigImportExcelTitleRelation titleRelation = excelTitleRelations.stream().filter(relation -> Objects.equals(relation.getTitle(), SysDialConfigExportImportExcelEnum.CELL_0.getName())).findFirst().orElse(null);
        if (Objects.nonNull(titleRelation)) {
            serialNumberCellIndex = titleRelation.getColNumber();
        }
        return new SerialNumberObject(serialNumberCellIndex, errorInfo);
    }

    public VExcel doExcelVerify(DialConfigImportData importData) {
        return doExcelVerify(importData, getAddExecSysDialConfigVerifyType());
    }

    /***
     * 执行方法
     */
    public VExcel doExcelVerify(DialConfigImportData importData, SysDialConfigVerifyEnum[] values) {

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

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = getExcelTitleRelation(importData);
        // 导入导出模板的任务编号列索引号
        SerialNumberObject serialNumberCellIndex = getSerialNumberCellIndex(excelTitleRelations);
        for (List<Object> list : data) {
            //检查数据合法性
            DialConfigImportExcelResult excelResult = new DialConfigImportExcelResult(list, errorColIndex, excelTitleRelations);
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

    /***
     * 得到 excel 表中的导入列的对应关系
     */
    public List<DialConfigImportExcelTitleRelation> getExcelTitleRelation(DialConfigImportData importData) {
        List<Object> title = Lists.newArrayList(importData.getTitle());
        if (CollectionUtils.isEmpty(title)) {
            return Collections.EMPTY_LIST;
        }
        List<DialConfigImportExcelTitleRelation> titleErrorMsg = Lists.newLinkedList();
        int index = 0;
        for (Object titleName : title) {
            titleErrorMsg.add(new DialConfigImportExcelTitleRelation(titleName.toString(), index));
            index++;
        }
        return titleErrorMsg;
    }


    /***
     *  得到excel 错误信息
     */
    private String getDataErrorMag(DialConfigImportExcelResult excelDTO, SysDialConfigVerifyEnum[] values) {
        List<String> errorMsg = Lists.newLinkedList();
        // 获取验证的数据列
        if (Objects.isNull(values)) {
            values = getAddExecSysDialConfigVerifyType();
        }
        IExcelDataVerifyService excelDataVerifyService = null;
        for (SysDialConfigVerifyEnum configVerifyEnum : values) {
            excelDataVerifyService = getIExcelDataVerifyService(configVerifyEnum);
            if (Objects.isNull(excelDataVerifyService)) {
                logger.info("excel 验证处理器 找不到 : {}", configVerifyEnum.getName());
                continue;
            }
            if (!excelDataVerifyService.verifyBefore(excelDTO)) {
                logger.info("excel 处理器 前置处理器不通过 : {}", configVerifyEnum.getName());
                continue;
            }
            // 执行验证的逻辑方法
            Result<String> verifyHandler = excelDataVerifyService.verifyHandler(excelDTO);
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
    public boolean checkData(DialConfigImportExcelResult excelDTO, SysDialConfigVerifyEnum[] values) {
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

    @Override
    public void clearCacheData() {
        SysDialConfigVerifyEnum[] values = getAddExecSysDialConfigVerifyType();
        for (SysDialConfigVerifyEnum configVerifyEnum : values) {
            getIExcelDataVerifyService(configVerifyEnum).clearCache();
        }
        values = getUpdateExecSysDialConfigVerifyType();
        for (SysDialConfigVerifyEnum configVerifyEnum : values) {
            getIExcelDataVerifyService(configVerifyEnum).clearCache();
        }

        // 清除公用缓存存储
        values = dialConfigBaseExcelDataVerifyProcessor.getAddExecSysDialConfigVerifyType();
        for (SysDialConfigVerifyEnum configVerifyEnum : values) {
            getIExcelDataVerifyService(configVerifyEnum).clearCache();
        }

        values = dialConfigBaseExcelDataVerifyProcessor.getUpdateExecSysDialConfigVerifyType();
        for (SysDialConfigVerifyEnum configVerifyEnum : values) {
            getIExcelDataVerifyService(configVerifyEnum).clearCache();
        }

        // 入库操作的清除缓存
        IExcelDataVerifyService verifyService = getIExcelDataVerifyService(SysDialConfigVerifyEnum.DIAL_BUILD_DB_PARAM);
        if (Objects.nonNull(verifyService)) {
            verifyService.clearCache();
        }
        verifyService = getIExcelDataVerifyService(SysDialConfigVerifyEnum.DIAL_SAVE_UPDATE_VERIFY);
        if (Objects.nonNull(verifyService)) {
            verifyService.clearCache();
        }

        verifyService = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_PACKET_NUM_LIMIT_VERIFY);
        if (Objects.nonNull(verifyService)) {
            verifyService.clearCache();
        }
    }


    @Override
    public SysDialConfigExcelHandleResult buildModel(DialConfigImportData importData,
                                                     ExcelDataVerifyServiceProcessor<SysDialConfig> processor) {

        try {
            // 得到编辑和保存的数据
            ExcelDataObject excelDataSaveOrUpdateObject = getExcelDataSaveOrUpdateObject(importData);

            List<List<Object>> addDataList = excelDataSaveOrUpdateObject.getAddDataList();
            List<List<Object>> updateDataList = excelDataSaveOrUpdateObject.getUpdateDataList();


            List<DialConfigImportExcelTitleRelation> excelTitleRelation = getExcelTitleRelation(importData);

            List<SysDialConfig> saveList = Lists.newLinkedList();
            List<SysDialConfig> updateList = Lists.newLinkedList();

            if (!CollectionUtils.isEmpty(updateDataList)) {
                // 参见：DialDataSaveAndUpdateVerifyServiceImpl
                IExcelDataVerifyService dataDbService = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_SAVE_UPDATE_VERIFY);

                // 参见：DialInsertDataVerifyServiceImpl
                IExcelDataVerifyService updateDataDbService = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_BUILD_DB_PARAM);

                // 数据编辑数据
                for (List<Object> list : updateDataList) {
                    // 得到编辑数据的ID
                    DialConfigImportExcelResult excelResult = new DialConfigImportExcelResult(list, excelTitleRelation);
                    excelResult.setUser(importData.getUser());
                    Object value = dataDbService.convertValue(excelResult);
                    if (Objects.isNull(value)) {
                        // 如果没得就用新增接口
                        addDataList.add(list);
                        continue;
                    }
                    List<Integer> dialConfigIds = null;
                    if (value instanceof DialConfigImportUpdateData) {
                        DialConfigImportUpdateData configImportUpdateData = (DialConfigImportUpdateData) value;
                        if (CollectionUtils.isEmpty(configImportUpdateData.getTaskIds())) {
                            addDataList.add(list);
                            continue;
                        }
                        dialConfigIds = configImportUpdateData.getTaskIds();
                    } else if (value instanceof Integer) {
                        Integer dialConfigId = (Integer) value;
                        if (dialConfigId <= 0) {
                            addDataList.add(list);
                            continue;
                        }
                        dialConfigIds = Lists.newArrayList(dialConfigId);
                    } else {
                        continue;
                    }

                    // 转换编辑的数据对象 SysDialConfig
                    DialConfigImportExcelUpdateResult updateResult = new DialConfigImportExcelUpdateResult(list, excelTitleRelation);
                    updateResult.setUser(importData.getUser());
                    Object dataValue = updateDataDbService.convertValue(updateResult);
                    if (Objects.isNull(dataValue)) {
                        continue;
                    }
                    SysDialConfig dialConfig = (SysDialConfig) dataValue;
                    // 设置更新数据的ID
                    dialConfig.setId(dialConfigIds.get(0));
                    if (Objects.nonNull(processor)) {
                        dialConfig = processor.exec(dialConfig);
                    }
                    // 多条数据
                    for (Integer dialConfigId : dialConfigIds) {
                        SysDialConfig updateConfig = buildUpdateModel(dialConfig);
                        // 设置更新数据的ID
                        updateConfig.setId(dialConfigId);
                        updateList.add(updateConfig);
                    }
                }
            }

            if (!CollectionUtils.isEmpty(addDataList)) {
                // 新增数据的处理器
                // 参见：DialInsertDataVerifyServiceImpl
                IExcelDataVerifyService dataDbService = getExcelDataVerifyServiceObject(SysDialConfigVerifyEnum.DIAL_BUILD_DB_PARAM);
                // 新增数据
                for (List<Object> list : addDataList) {
                    DialConfigImportExcelResult excelResult = new DialConfigImportExcelResult(list, excelTitleRelation);
                    excelResult.setUser(importData.getUser());
                    Object value = dataDbService.convertValue(excelResult);
                    if (Objects.isNull(value)) {
                        continue;
                    }
                    SysDialConfig dialConfig = (SysDialConfig) value;
                    // 执行自定义方法
                    if (Objects.nonNull(processor)) {
                        dialConfig = processor.exec(dialConfig);
                    }
                    saveList.add(dialConfig);
                }
            }

            // 去重操作 导入模板存在重复数据时上传表格序号最小的那条数据
            if (!CollectionUtils.isEmpty(saveList)) {
                List<SysDialConfig> list = Lists.newLinkedList();
                saveList.stream().collect(Collectors.groupingBy(t -> {
                    String key = t.uniqueKey();
                    if ((ConfigTypeEnum.TCP_TRACE_7.code() == t.getConfigType()) && (
                            Objects.nonNull(t.getSessionPathTrack()) && t.getSessionPathTrack() == TypeEnum.TYPE1.code())) {
                        key = key + "_" + t.uniqueSessionPathTrackKey();
                    }
                    return key;
                })).forEach((s, sysDialConfigs) -> {
                    // 升序排列取最小的
                    sort(sysDialConfigs);
                    list.add(sysDialConfigs.get(0));

                });
                saveList = list;
            }

            if (!CollectionUtils.isEmpty(updateList)) {
                List<SysDialConfig> list = Lists.newLinkedList();
                updateList.stream().collect(Collectors.groupingBy(SysDialConfig::getId)).forEach((s, sysDialConfigs) -> {
                    // 升序排列取最小的
                    sort(sysDialConfigs);
                    list.add(sysDialConfigs.get(0));
                });
                updateList = list;
            }


            // 返回结果
            SysDialConfigExcelHandleResult handleResult = new SysDialConfigExcelHandleResult();
            handleResult.setSaveList(saveList);
            handleResult.setUpdateList(updateList);
            return handleResult;
        } catch (Exception e) {
            logger.error("excel 解析入库失败, error => ", e);
            throw new RuntimeException(e);
        } finally {
            clearCacheData();
        }
    }


    /***
     * 升序排列
     */
    private void sort(List<SysDialConfig> sysDialConfigs) {
        // 升序排列取最小的
        Collections.sort(sysDialConfigs, new Comparator<SysDialConfig>() {
            @Override
            public int compare(SysDialConfig o1, SysDialConfig o2) {
                Integer serialNumber = o1.getSerialNumber();
                Integer serialNumber2 = o2.getSerialNumber();
                if (serialNumber == null) {
                    serialNumber = 0;
                }
                if (serialNumber2 == null) {
                    serialNumber2 = 0;
                }
                return serialNumber.compareTo(serialNumber2);
            }
        });
    }

    private SysDialConfig buildUpdateModel(SysDialConfig oldConfig) {
        SysDialConfig config = new SysDialConfig();
        BeanUtils.copyProperties(oldConfig, config);
        // 拨测类型、探针、探针端口、目标IP、目标端口、MAC、动态IP、拨测频率、发包个数、包大小，跨NAT监测 这些字段不能更新
        config.setConfigType(null);
        config.setSipPro(null);
        config.setGetherCode(null);
        config.setSourceIp(null);
        config.setShowSourceIp(null);
        config.setSourcePort(null);
        config.setDestIp(null);
        config.setShowDestIp(null);
        config.setDestIpType(null);
        config.setDestPort(null);
        config.setDestMac(null);
        config.setDynamicIp(null);
        config.setDialInterval(null);
        config.setPacketSize(null);
        config.setPacketNum(null);
        config.setIsPaisheng(null);
        config.setNetState(null);
        config.setTosValue(null);
        config.setSessionPathTrack(null);
        return config;
    }

    static class ExcelDataObject {
        private final List<List<Object>> updateDataList;
        private final List<List<Object>> addDataList;

        public ExcelDataObject(List<List<Object>> updateDataList, List<List<Object>> addDataList) {
            this.updateDataList = updateDataList;
            this.addDataList = addDataList;
        }

        public List<List<Object>> getUpdateDataList() {
            return updateDataList;
        }

        public List<List<Object>> getAddDataList() {
            return addDataList;
        }
    }

    static class SerialNumberObject {
        private final Integer rowIndex;
        private final String errorPromptPrefix;


        public SerialNumberObject(Integer rowIndex, String errorPromptPrefix) {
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
}
