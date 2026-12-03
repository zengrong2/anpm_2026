package com.wdkj.plugs.probetask.service.handler;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.dao.SysDialConfigMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：拨测频率，发包个数,包大小 验证
 */
@Component
public class DialParamDataVerifyServiceImpl implements IExcelDataVerifyService {

	@Autowired
	private LocaleMessage localeMessage;
	@Resource
    private ILanguageConfigService languageConfigService;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(8);
    private List<DialIntervalObj> dialIntervalDataMap = Lists.newArrayList();

    @Resource
    private SysDialConfigMapper sysDialConfigMapper;

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_PARAM_PARAM.getCode();
    }

    @Override
    public boolean verifyBefore(Object data) {
        if (Objects.isNull(data)) {
            return false;
        }
        return data instanceof DialConfigImportExcelResult;
    }

    @Override
    public Result<String> verifyHandler(Object data) {

        DialConfigImportExcelResult obj = (DialConfigImportExcelResult) data;

        List<DialConfigImportExcelTitleRelation> excelTitleRelations = obj.getExcelTitleRelations();
        if (CollectionUtils.isEmpty(excelTitleRelations)) {
            return new Result<>(MessageEnum.FAIL);
        }
        String dialInterval = SysDialConfigTemplateImportExcelEnum.CELL_15.getName();
        String packetNum = SysDialConfigTemplateImportExcelEnum.CELL_16.getName();
        String packetSize = SysDialConfigTemplateImportExcelEnum.CELL_17.getName();
        // 初始化数据
        initData(excelTitleRelations, Lists.newArrayList(dialInterval, packetNum, packetSize));
        StringBuffer errorMsg = new StringBuffer();
        List<Object> excelData = obj.getData();


        // 防止多次提醒
        boolean packetNumState = false, packetSizeState = false, dialIntervalState = false;
        DialIntervalObj interval = null;
        String dialIntervalObject = null;
        // 拨测频率
        Integer colNumber = titleNumberRelation.getOrDefault(dialInterval, -1);
        Object value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            dialIntervalObject = value.toString();
            String dialIntervalValue = dialIntervalObject;
            interval = dialIntervalDataMap.stream().filter(intervalObj -> {
                return Objects.equals(dialIntervalValue, intervalObj.getLabel());
            }).findFirst().orElse(null);
            if (Objects.isNull(interval)) {
                dialIntervalState = true;
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + dialInterval + localeMessage.getMessage("probeTask.IncorrectInput"));
            }
        }


        String packetNumObject = null;
        // 发包个数
        colNumber = titleNumberRelation.getOrDefault(packetNum, -1);
        value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            packetNumObject = value.toString();
            if (Objects.isNull(interval)) {
                if (StringUtils.isNotBlank(packetNumObject)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    packetNumState = true;
                    errorMsg.append("[" + packetNum + localeMessage.getMessage("probeTask.IncorrectInput"));
                }
            } else {
                String packetNumValue = packetNumObject;
                String packetNumResult = interval.getNum().stream().filter(num -> Objects.equals(packetNumValue, num))
                        .findFirst().orElse(null);
                if (StringUtils.isBlank(packetNumResult)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    packetNumState = true;
                    errorMsg.append("[" + packetNum + localeMessage.getMessage("probeTask.IncorrectInput"));
                }
            }
        }
        String packetSizeObject = null;
        //包大小
        colNumber = titleNumberRelation.getOrDefault(packetSize, -1);
        value = excelData.get(colNumber);
        if (Objects.nonNull(value) && StringUtils.isNotBlank(value.toString())) {
            String packetSizeValue = value.toString();
            if (StringUtils.isNotBlank(packetSizeValue) &&
                    localeMessage.getMessage("probeTask.MinimumBytes").equals(packetSizeValue)) {
                packetSizeValue = "-1";
            }
            packetSizeObject = packetSizeValue;
            String packetSizeValueStr = packetSizeValue;
            if (Objects.isNull(interval)) {
                if (StringUtils.isNotBlank(packetSizeValue)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    packetSizeState = true;
                    errorMsg.append("[" + packetSize + localeMessage.getMessage("probeTask.IncorrectInput"));
                }
            } else {
                String packetSizeResult =
                        interval.getSize()
                                .stream()
                                .filter(num -> Objects.equals(packetSizeValueStr, num))
                                .findFirst().orElse(null);
                if (StringUtils.isBlank(packetSizeResult)) {
                    if (errorMsg.length() > 0) {
                        errorMsg.append(BaseConstant.SEMICOLON_CN);
                    }
                    packetSizeState = true;
                    errorMsg.append("[" + packetSize + localeMessage.getMessage("probeTask.IncorrectInput"));
                }
            }
        }

        if (StringUtils.isNotBlank(dialIntervalObject)) {
            if (StringUtils.isBlank(packetSizeObject) && !packetSizeState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + packetSize + localeMessage.getMessage("probeTask.Required"));
            }
            if (StringUtils.isBlank(packetNumObject) && !packetNumState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + packetNum + localeMessage.getMessage("probeTask.Required"));
            }
        }
        if (StringUtils.isNotBlank(packetSizeObject)) {
            if (StringUtils.isBlank(dialIntervalObject) && !dialIntervalState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + dialInterval + localeMessage.getMessage("probeTask.Required"));
            }
            if (StringUtils.isBlank(packetNumObject) && !packetNumState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + packetNum + localeMessage.getMessage("probeTask.Required"));
            }
        }
        if (StringUtils.isNotBlank(packetNumObject)) {
            if (StringUtils.isBlank(packetSizeObject) && !packetSizeState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + packetSize + localeMessage.getMessage("probeTask.Required"));
            }
            if (StringUtils.isBlank(dialIntervalObject) && !dialIntervalState) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(BaseConstant.SEMICOLON_CN);
                }
                errorMsg.append("[" + dialInterval + localeMessage.getMessage("probeTask.Required"));
            }
        }

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations, List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }
        if (CollectionUtils.isEmpty(dialIntervalDataMap)) {
            List<JSONObject> frequencys = sysDialConfigMapper.getDict("probe_task_frequency");
            if (!CollectionUtils.isEmpty(frequencys)) {
                frequencys.forEach(jsonObject -> {
                    String lable = jsonObject.getString("lable");
                    if(LanguageEnum.ENGLISH.equals(LanguageUnits.getDefaultLocaleEnum())){
                        String fnkey = jsonObject.getString("fn_key");
                        if(StringUtils.isNotBlank(fnkey)){
                            String message = languageConfigService.getMessage(fnkey, LanguageUnits.getDefaultLocaleEnum());
                            if(StringUtils.isNotBlank(message)){
                                lable = message;
                            }
                        }
                    }
                    JSONObject remarkJSON = JSON.parseObject(jsonObject.getString("remarks"));
                    String num = remarkJSON.getString("num");
                    String size = remarkJSON.getString("size");
                    List<String> nums = Lists.newLinkedList(), sizes = Lists.newLinkedList();
                    if (StringUtils.isNotBlank(num)) {
                        nums = JsonUtils.jsonToList(num, String.class);
                    }
                    if (StringUtils.isNotBlank(size)) {
                        sizes = JsonUtils.jsonToList(size, String.class);
                    }
                    dialIntervalDataMap.add(new DialIntervalObj(
                            jsonObject.getString("value"),
                            lable,
                            nums,
                            sizes));
                });
            }
        }

    }

    @Override
    public Object convertValue(Object data) {
        return data;
    }

    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        dialIntervalDataMap.clear();
        return true;
    }

    static class DialIntervalObj {

        private final String value;
        private final String label;
        private final List<String> num;
        private final List<String> size;

        public DialIntervalObj(String value, String label, List<String> num, List<String> size) {
            this.value = value;
            this.label = label;
            this.num = num;
            this.size = size;
        }

        public String getValue() {
            return value;
        }

        public String getLabel() {
            return label;
        }

        public List<String> getNum() {
            return num;
        }

        public List<String> getSize() {
            return size;
        }
    }


}
