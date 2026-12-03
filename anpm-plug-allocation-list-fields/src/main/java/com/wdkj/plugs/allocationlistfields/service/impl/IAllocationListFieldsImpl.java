package com.wdkj.plugs.allocationlistfields.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wdkj.plugs.allocationlistfields.dao.mysql.AllocationListFieldsDao;
import com.wdkj.plugs.allocationlistfields.service.IAllocationListFieldsService;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.AllocationList;
import com.wdkj.plugs.model.po.AllocationListFields;
import com.wdkj.plugs.model.vo.AllocationListFieldsVo;
import com.wdkj.plugs.model.vo.AllocationListVo;
import com.wdkj.plugs.model.vo.DefaultAllocationListFieldsVo;
import com.wdkj.plugs.model.vo.UserAllocationListFieldsVo;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;

/**
 * @author xiewenjie
 * @date 2022/5/25
 */
@Service
public class IAllocationListFieldsImpl implements IAllocationListFieldsService {

    @Resource
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(IAllocationListFieldsImpl.class);

    @Resource
    private AllocationListFieldsDao allocationListFieldsDao;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(AllocationList allocationList, Integer userId) throws JsonProcessingException {
        DefaultAllocationListFieldsVo defaultAllocationListFieldsVo = allocationListFieldsDao.getDefaultAllocationListFieldsVoByKey(allocationList.getKey());
        if (null == defaultAllocationListFieldsVo) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("allocationlistfields.dataIsNotExist"));
        }
        UserAllocationListFieldsVo userAllocationListFields = allocationListFieldsDao.getUserAllocationListFieldsByUserIdAndDefaultFieldsId(userId, defaultAllocationListFieldsVo.getId());
        Map<String, AllocationFieldObject> jsonMap = new LinkedHashMap<>();
        for (AllocationListFields field : allocationList.getAllocationListFields()) {
            jsonMap.put(field.getParameterName(), new AllocationFieldObject(field.getShowField(), field.getFixedField()));
        }
        ObjectMapper mapper = new ObjectMapper();
        String userFieldsJson = mapper.writeValueAsString(jsonMap);
        UserAllocationListFieldsVo newUserAllocationListFields = new UserAllocationListFieldsVo();
        if (null != userAllocationListFields) {
            newUserAllocationListFields.setId(userAllocationListFields.getId());
            newUserAllocationListFields.setUserFieldsJson(userFieldsJson);
            allocationListFieldsDao.updateUserAllocationListFieldsVo(newUserAllocationListFields);
        } else {
            newUserAllocationListFields.setUserFieldsJson(userFieldsJson);
            newUserAllocationListFields.setDefaultAllocationListFieldsId(defaultAllocationListFieldsVo.getId());
            newUserAllocationListFields.setUserId(userId);
            newUserAllocationListFields.setCreateTime(new Date());
            allocationListFieldsDao.insertUserAllocationListFieldsVo(newUserAllocationListFields);
        }
        LogContent data = new LogContent();
        data.setId(newUserAllocationListFields.getId() != null ? String.valueOf(newUserAllocationListFields.getId()) : "");
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public AllocationListVo getAllocationListFieldsByKey(String key, Integer userId) throws JsonProcessingException {
        AllocationListVo allocationListVo = new AllocationListVo();
        DefaultAllocationListFieldsVo defaultAllocationListFieldsVo = allocationListFieldsDao.getDefaultAllocationListFieldsVoByKey(key);
        Map<String, AllocationListFieldsVo> fixedFieldMap = new HashMap<>();
        List<AllocationListFieldsVo> defaultAllocationListFieldsList = new ArrayList<>();
        List<AllocationListFieldsVo> userAllocationListFieldsList = new ArrayList<>();
        if (null != defaultAllocationListFieldsVo) {
            //处理默认列表配置项参数
            handleDefaultAllocationListFieldsVo(defaultAllocationListFieldsVo, fixedFieldMap, defaultAllocationListFieldsList);
            //处理用户列表配置项参数
            UserAllocationListFieldsVo userAllocationListFields = handleUserAllocationListFieldsVo(userId, defaultAllocationListFieldsVo, fixedFieldMap, userAllocationListFieldsList);
            //如果用户配置了列表自定义项则使用用户自定义列表项，如果没有则使用默认自定义列表项
            if (!CollectionUtils.isEmpty(userAllocationListFieldsList)) {
                allocationListVo.setDefaultAllocationListFieldsId(defaultAllocationListFieldsVo.getId());
                allocationListVo.setKey(defaultAllocationListFieldsVo.getKey());
                allocationListVo.setUserAllocationListFieldsId(userAllocationListFields.getId());
                allocationListVo.setAllocationListFields(userAllocationListFieldsList);
                return allocationListVo;
            } else {
                if (!CollectionUtils.isEmpty(defaultAllocationListFieldsList)) {
                    allocationListVo.setDefaultAllocationListFieldsId(defaultAllocationListFieldsVo.getId());
                    allocationListVo.setKey(defaultAllocationListFieldsVo.getKey());
                    allocationListVo.setUserAllocationListFieldsId(null);
                    allocationListVo.setAllocationListFields(defaultAllocationListFieldsList);
                    return allocationListVo;
                }
            }
        }
        return allocationListVo;
    }

    /**
     * 处理用户列表配置项参数
     *
     * @param user
     * @param defaultAllocationListFieldsVo
     * @param fixedFieldMap
     * @param userAllocationListFieldsList
     * @return
     * @throws JsonProcessingException
     */
    private UserAllocationListFieldsVo handleUserAllocationListFieldsVo(Integer userId, DefaultAllocationListFieldsVo defaultAllocationListFieldsVo, Map<String, AllocationListFieldsVo> fixedFieldMap, List<AllocationListFieldsVo> userAllocationListFieldsList) throws JsonProcessingException {
        UserAllocationListFieldsVo userAllocationListFields = allocationListFieldsDao.getUserAllocationListFieldsByUserIdAndDefaultFieldsId(userId, defaultAllocationListFieldsVo.getId());
        if (null != userAllocationListFields) {
            ObjectMapper userObjectMapper = new ObjectMapper();
            JsonNode userJsonNode = userObjectMapper.readTree(userAllocationListFields.getUserFieldsJson());
            if (userJsonNode.isObject()) {
                Iterator<String> fieldNames = userJsonNode.fieldNames();
                while (fieldNames.hasNext()) {
                    String propertyName = fieldNames.next();
                    boolean showField = false;
                    boolean fixedField = false;
                    JsonNode userJsonNodeObject = userJsonNode.get(propertyName);
                    if (userJsonNodeObject != null) {
                        // 是否默认显示
                        showField = userJsonNodeObject.get("showField").asBoolean();
                        // 是否固定
                        fixedField = userJsonNodeObject.get("fixedField").asBoolean();
                    }
                    AllocationListFieldsVo allocationListFieldsVo = new AllocationListFieldsVo();
                    allocationListFieldsVo.setParameterName(propertyName);
                    allocationListFieldsVo.setShowField(showField);
                    allocationListFieldsVo.setFixedField(fixedField);
                    userAllocationListFieldsList.add(allocationListFieldsVo);
                }
            }
        }
        return userAllocationListFields;
    }

    /**
     * 处理默认列表配置项参数
     *
     * @param defaultAllocationListFieldsVo
     * @param fixedFieldMap
     * @param defaultAllocationListFieldsList
     * @throws JsonProcessingException
     */
    private void handleDefaultAllocationListFieldsVo(DefaultAllocationListFieldsVo defaultAllocationListFieldsVo, Map<String, AllocationListFieldsVo> fixedFieldMap, List<AllocationListFieldsVo> defaultAllocationListFieldsList) throws JsonProcessingException {

        ObjectMapper defaultObjectMapper = new ObjectMapper();
        JsonNode defaultJsonNode = defaultObjectMapper.readTree(defaultAllocationListFieldsVo.getFieldsJson());
        if (defaultJsonNode.isObject()) {
            Iterator<String> fieldNames = defaultJsonNode.fieldNames();
            while (fieldNames.hasNext()) {
                boolean showField = false;
                boolean fixedField = false;
                String propertyName = fieldNames.next();
                JsonNode jsonNode = defaultJsonNode.get(propertyName);
                if (jsonNode != null) {
                    // 是否默认显示
                    showField = jsonNode.get("showField").asBoolean();
                    // 是否固定
                    fixedField = jsonNode.get("fixedField").asBoolean();
                }
                // 进行后续操作
                AllocationListFieldsVo allocationListFieldsVo = new AllocationListFieldsVo();
                allocationListFieldsVo.setParameterName(propertyName);
                allocationListFieldsVo.setShowField(showField);
                allocationListFieldsVo.setFixedField(fixedField);
                if (fixedField) {
                    fixedFieldMap.put(propertyName, allocationListFieldsVo);
                }
                defaultAllocationListFieldsList.add(allocationListFieldsVo);
            }
        }
    }


    @Override
    public Result<?> checkParam(AllocationList allocationList) {
        if (StringUtils.isBlank(allocationList.getKey())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("allocationlistfields.keyIsEmpty"));
        }
        List<AllocationListFields> allocationListFields = allocationList.getAllocationListFields();
        if (CollectionUtils.isEmpty(allocationListFields)) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("allocationlistfields.paramNameIsEmpty"));
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    private static class AllocationFieldObject {
        /**
         * 是否展示字段，true 展示，false 不展示
         */
        private final Boolean showField;
        /**
         * 是否是固定字段，true 固定不能修改，false 不是固定可修改
         */
        private final Boolean fixedField;

        public AllocationFieldObject(Boolean showField, Boolean fixedField) {
            this.showField = showField;
            this.fixedField = fixedField;
        }

        public Boolean getShowField() {
            return showField;
        }

        public Boolean getFixedField() {
            return fixedField;
        }
    }

}
