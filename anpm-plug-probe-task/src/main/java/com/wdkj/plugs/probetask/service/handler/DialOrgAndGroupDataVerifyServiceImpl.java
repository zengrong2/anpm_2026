package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.SEMICOLON_CN;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：机构与分组验证
 */
@Component
public class DialOrgAndGroupDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;


    private Map<String, Integer> titleNumberRelation = new HashMap<>(2);
    private Map<Integer, String> orgDataMap = Maps.newLinkedHashMap();
//    private Map<Integer, List<String>> groupNameDataMap = Maps.newLinkedHashMap();

    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;
    @Resource
    private ILanguageConfigService languageConfigService;


    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_ORG_GROUP_PARAM.getCode();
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
        // 机构
        String orgTitleName = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        // 分组
        String groupNameTitleName = SysDialConfigTemplateImportExcelEnum.CELL_2.getName();
        // 初始化数据
        initData(excelTitleRelations, obj.getUser(), orgTitleName, groupNameTitleName);

        // 机构
        Integer colNumber = titleNumberRelation.getOrDefault(orgTitleName, -1);
        List<Object> excelData = obj.getData();
        Object value = excelData.get(colNumber);
        Integer orgId = 0;
        String orgName = "";
        StringBuffer errorMsg = new StringBuffer();

        boolean orgExists = true;
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + orgTitleName + localeMessage.getMessage("probeTask.ItemCannotBe"));
        } else {
            Collection<String> orgNames = orgDataMap.values();
            if (CollectionUtils.isEmpty(orgNames)) {
                orgNames = Lists.newArrayList();
            }
            if (!orgNames.contains(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + orgTitleName + localeMessage.getMessage("probeTask.IIEI"));
                orgExists = false;
            }
            for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
                if (Objects.equals(entry.getValue(), value.toString())) {
                    orgId = entry.getKey();
                    break;
                }
            }
            orgName = value.toString();
        }
        // 2023年11月13日 分组支持自定义输入，所以不再验证分组名称了。
        // 机构存在才验证 分组
        if (orgExists) {
            // 分组,非必填项，填写的才验证
            colNumber = titleNumberRelation.getOrDefault(groupNameTitleName, -1);
            Object groupValue = excelData.get(colNumber);
            if (Objects.nonNull(groupValue) && StringUtils.isNotBlank(groupValue.toString())) {
                // 分组数据
                String[] groupNames = StringUtils.split(groupValue.toString(), ",");
                for (String groupName : groupNames) {
                    // 目前只判断长度限制
                    if (groupName.length() > BaseConstant.FIGURE_50) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append(String.format(MessageEnum.COMMON_PROMPT_PLACEHOLDER_LENGTH.lable(), groupName, 1, 50));
                    }
                }

                // 分组数据
//                String[] groupNames = StringUtils.split(groupValue.toString(), ",");
//                List<String> orgNames = groupNameDataMap.get(orgId);
//                if (CollectionUtils.isEmpty(orgNames)) {
//                    orgNames = Lists.newArrayList();
//                }
//                for (String groupName : groupNames) {
//                    if (!orgNames.contains(groupName)) {
//                        if (errorMsg.length() > 0) {
//                            errorMsg.append(SEMICOLON_CN);
//                        }
//                        errorMsg.append("[" + orgName + localeMessage.getMessage("probeTask.UTO") + groupName + localeMessage.getMessage("probeTask.doesNotExist"));
//                    }
//                }
            }
        }


        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);

    }


    @Override
    public Object convertValue(Object data) {
        return data;
    }


    @Override
    public boolean clearCache() {
        titleNumberRelation.clear();
        orgDataMap.clear();
//        groupNameDataMap.clear();
        return true;
    }


    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations,
                          Object userObj,
                          String orgTitleName, String groupNameTitleName) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    orgTitleName.equalsIgnoreCase(dialConfigImportExcelTitleRelation.getTitle()) ||
                            groupNameTitleName.equalsIgnoreCase(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }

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

//        if (CollectionUtils.isEmpty(groupNameDataMap)) {
//            for (Map.Entry<Integer, String> entry : orgDataMap.entrySet()) {
//                List<Group> groupList = sysDialConfigExtendMapper.queryAllGroup(Lists.newArrayList(entry.getKey()));
//                if (!CollectionUtils.isEmpty(groupList)) {
//                    for (Group group : groupList) {
//                        groupNameDataMap.putIfAbsent(group.getOrgId(), Lists.newLinkedList());
//                        String groupName = group.getName();
//                        String groupMessage = languageConfigService.getGroupMessage(group.getId(), LanguageUnits.getDefaultLocaleEnum());
//                        if(StringUtils.isNotBlank(groupMessage)){
//                            groupName = groupMessage;
//                        }
//                        groupNameDataMap.get(group.getOrgId()).add(groupName);
//                    }
//                }
//            }
//
//        }
    }
}
