package com.wdkj.plugs.probetask.service.handler;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.model.to.DialConfigImportExcelResult;
import com.wdkj.plugs.model.to.DialConfigImportExcelTitleRelation;
import com.wdkj.plugs.probetask.dao.SysDialConfigExtendMapper;
import com.wdkj.plugs.probetask.enums.SysDialConfigTemplateImportExcelEnum;
import com.wdkj.plugs.probetask.enums.SysDialConfigVerifyEnum;
import com.wdkj.plugs.probetask.service.IExcelDataVerifyService;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.ConfigTypeEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import org.apache.commons.lang3.StringUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.util.CollectionUtils;

import jakarta.annotation.Resource;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2022/8/17
 * 描述：验证 *拨测类型，*探针IP，探针端口 三列数据
 */
@Component
public class DialTaskTypeDataVerifyServiceImpl implements IExcelDataVerifyService {
    @Autowired
    private LocaleMessage localeMessage;

    private Map<String, Integer> titleNumberRelation = new HashMap<>(2);
    private Map<Integer, Org> orgDataMap = Maps.newLinkedHashMap();
    private Map<Integer, List<String>> orgGetherDataMap = Maps.newLinkedHashMap();

    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private SysDialConfigExtendMapper sysDialConfigExtendMapper;

    private final List<String> configTypeNames = Lists.newArrayList(ConfigTypeEnum.UDP_TRACE_4.lable(),
            ConfigTypeEnum.ICMP_TRACE.lable(),
            ConfigTypeEnum.ICMP_PING.lable(),
            ConfigTypeEnum.TCP_TRACE_7.lable(),
            ConfigTypeEnum.UDP_TRACE_SIP.lable());

    @Override
    public Integer getCellIndex() {
        return SysDialConfigVerifyEnum.DIAL_TASK_TYPE.getCode();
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
        String orgName = SysDialConfigTemplateImportExcelEnum.CELL_1.getName();
        String type = SysDialConfigTemplateImportExcelEnum.CELL_3.getName();
        String ip = SysDialConfigTemplateImportExcelEnum.CELL_4.getName();
        String post = SysDialConfigTemplateImportExcelEnum.CELL_5.getName();
        String destIp = SysDialConfigTemplateImportExcelEnum.CELL_6.getName();
        // 初始化数据
        initData(excelTitleRelations, obj.getUser(), Lists.newArrayList(type, ip, post, orgName, destIp));

        List<Object> excelData = obj.getData();
        StringBuffer errorMsg = new StringBuffer();
        // 拨测类型
        Integer colNumber = titleNumberRelation.getOrDefault(type, -1);
        Object value = excelData.get(colNumber);
        if (Objects.isNull(value) || StringUtils.isBlank(value.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + type + localeMessage.getMessage("probeTask.ItemCannotBe"));
        } else {

            // 验证是否正确
            if (!configTypeNames.contains(value.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + type + localeMessage.getMessage("probeTask.IIEI"));
            }
            String configType = value.toString();
            // 探针端口，基于TCP协议、UDP协议时为选填（未填写时在20000-60000范围内随机生成）；基于其它协议时不需要填写；
            colNumber = titleNumberRelation.getOrDefault(post, -1);
            value = excelData.get(colNumber);
            if ((configType.equals(ConfigTypeEnum.TCP_TRACE_7.lable()) ||
                    configType.equals(ConfigTypeEnum.UDP_TRACE_4.lable()) ||
                    configType.equals(ConfigTypeEnum.UDP_TRACE_SIP.lable()))) {
                String probePort = value.toString();
                if (Objects.nonNull(value) && StringUtils.isNotBlank(probePort)) {
                    if (!IPPoolUtil.isNum(probePort)) {
                        if (errorMsg.length() > 0) {
                            errorMsg.append(SEMICOLON_CN);
                        }
                        errorMsg.append("[" + post + localeMessage.getMessage("probeTask.IIEI"));
                    } else {
                        try {
                            Integer port = Integer.valueOf(probePort);
                            if (port < FIGURE_20 || port > FIGURE_60000) {
                                if (errorMsg.length() > 0) {
                                    errorMsg.append(SEMICOLON_CN);
                                }
                                errorMsg.append("[" + post + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                            }
                        } catch (Exception e) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(SEMICOLON_CN);
                            }
                            errorMsg.append("[" + post + localeMessage.getMessage("probeTask.TheRangeIs2060000"));
                        }
                    }
                }
            }
        }


        // 探针IP
        colNumber = titleNumberRelation.getOrDefault(ip, -1);
        Object ipValue = excelData.get(colNumber);
        if (Objects.isNull(ipValue) || StringUtils.isBlank(ipValue.toString())) {
            if (errorMsg.length() > 0) {
                errorMsg.append(SEMICOLON_CN);
            }
            errorMsg.append("[" + ip + localeMessage.getMessage("probeTask.ItemCannotBe"));
        } else {
            if (!IPPoolUtil.isIp(ipValue.toString())) {
                if (errorMsg.length() > 0) {
                    errorMsg.append(SEMICOLON_CN);
                }
                errorMsg.append("[" + ip + localeMessage.getMessage("probeTask.IIEI"));
            } else {

                // 机构
                colNumber = titleNumberRelation.getOrDefault(orgName, -1);
                Object orgNameValue = excelData.get(colNumber);
                if (Objects.nonNull(orgNameValue) && StringUtils.isNotBlank(orgNameValue.toString())) {
                    Org org = orgDataMap.values().stream().filter(o ->
                            Objects.equals(orgNameValue.toString(), o.getOrgName())).findFirst().orElse(null);
                    if (Objects.nonNull(org)) {
                        //查询组织下的探针ip集合
                        List<String> probeIpList = orgGetherDataMap.get(org.getId());
                        if (CollectionUtils.isEmpty(probeIpList)) {
                            probeIpList = Lists.newLinkedList();
                        }
                        //探针ip ipv6 简写
                        String probeIp = IpVerify.getShortIPv6(ipValue.toString());
                        if (!probeIpList.contains(probeIp)) {
                            if (errorMsg.length() > 0) {
                                errorMsg.append(BaseConstant.SEMICOLON_CN);
                            }
                            errorMsg.append(localeMessage.getMessage("probeTask.TPIDNEUTO") + probeIp + ")");
                        }
                    }
                }

                // 目标IP
                colNumber = titleNumberRelation.getOrDefault(destIp, -1);
                Object destIpValue = excelData.get(colNumber);
                if (Objects.nonNull(destIpValue) && StringUtils.isNotBlank(destIpValue.toString())) {
                    //探针ip
                    String probeIp = IpVerify.getShortIPv6(ipValue.toString());
                    destIpValue = IpVerify.getShortIPv6(destIpValue.toString());
                    // 源ip和目标ip不能相同
                    if (Objects.equals(probeIp, destIpValue)) {
                        errorMsg.append(localeMessage.getMessage("probeTask.SOURCEIPDIFFERENTTARGETIP"));
                    }
                }


            }
        }

        if (errorMsg.length() > 0) {
            return new Result<>(MessageEnum.FAIL, errorMsg.toString());
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    private void initData(List<DialConfigImportExcelTitleRelation> excelTitleRelations,
                          Object user,
                          List<String> colNames) {
        if (CollectionUtils.isEmpty(titleNumberRelation)) {
            excelTitleRelations.stream().filter(dialConfigImportExcelTitleRelation ->
                    colNames.contains(dialConfigImportExcelTitleRelation.getTitle())
            ).forEach(dialConfigImportExcelTitleRelation -> {
                titleNumberRelation.put(dialConfigImportExcelTitleRelation.getTitle(), dialConfigImportExcelTitleRelation.getColNumber());
            });
        }


        if (CollectionUtils.isEmpty(orgDataMap)) {
            User userObj = (User) user;
            List<Org> orgs = null;
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(userObj.getOrgId(), userObj);
            if (CollectionUtils.isEmpty(orgIds)) {
                orgs = orgQueryService.queryAllOrg();
            } else {
                orgs = orgQueryService.queryOrgByIds(orgIds);
            }
            if (!CollectionUtils.isEmpty(orgs)) {
                orgs.forEach(org -> {
                    orgDataMap.put(org.getId(), org);
                });
            }
        }

        if (CollectionUtils.isEmpty(orgGetherDataMap)) {
            // 机构数据
            for (Map.Entry<Integer, Org> entry : orgDataMap.entrySet()) {
                Org org = entry.getValue();
//                if (Objects.nonNull(org.getOrgType()) && BaseConstant.FIGURE_2 == org.getOrgType()) {
//                    org = orgQueryService.findOneParentOrgById(org.getId());
//                }
//                List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(org.getId(), (User) user);
                //查询组织下的探针ip集合
                List<String> probeIpList = sysDialConfigExtendMapper.getProbeIpListByAuthorizedOrgId(org.getId());
                orgGetherDataMap.putIfAbsent(org.getId(), Lists.newLinkedList());
                if (!CollectionUtils.isEmpty(probeIpList)) {
                    orgGetherDataMap.get(org.getId()).addAll(probeIpList);
                }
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
        orgDataMap.clear();
        orgGetherDataMap.clear();
        return true;
    }


}
