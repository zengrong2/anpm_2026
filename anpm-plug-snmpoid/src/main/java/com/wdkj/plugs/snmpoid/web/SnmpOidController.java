package com.wdkj.plugs.snmpoid.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.DeviceModelQuery;
import com.wdkj.plugs.model.bo.SnmpOidQuery;
import com.wdkj.plugs.model.po.SnmpOid;
import com.wdkj.plugs.model.po.device.DeviceModel;
import com.wdkj.plugs.snmpoid.service.ISnmpOidService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;


@RestController
@RequestMapping(value = "/snmpoid")
public class SnmpOidController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SnmpOidController.class);

    @Autowired
    private ISnmpOidService snmpOidService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @PostMapping("/list")
//	
    
    
    public Result<?> list(Integer pageNo, Integer pageSize,
                          SnmpOidQuery snmpOidQuery) {
        try {
            PageList<SnmpOid> pageList = snmpOidService.list(snmpOidQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(pageList, new ArrayList<SnmpOid>(pageList), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query snmpOid List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //	
    
    @PostMapping("/add")
    public Result<?> save(SnmpOid snmpOid, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (snmpOid == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //验证参数
            String paramsResult = checkParams(snmpOid);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, paramsResult);
            }
            //相同名称、厂商、型号不允许添加
            Result<?> result = snmpOidService.validation(snmpOid);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            snmpOid.setOrgId(user.getOrgId());
            snmpOidService.save(snmpOid);
            LogContent data = new LogContent();
            data.setId(snmpOid.getId() != null ? String.valueOf(snmpOid.getId()) : "");
            data.setName(snmpOid.getOidNameCn());
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Save SnmpOid Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 验证参数
     *
     * @param snmpOid
     * @return
     */
    private String checkParams(SnmpOid snmpOid) {

        String error = CheckParamsUtils.nullFilter(snmpOid.getOidNameCn(), localeMessage.getMessage("snmpoid.OIDName"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        //验证oid中文名称
        error = CheckParamsUtils.sqlOrHtmlFilter(snmpOid.getOidNameCn(), localeMessage.getMessage("snmpoid.OIDName"), 50);
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        error = CheckParamsUtils.nullFilter(snmpOid.getOid(), "OID");
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        String pattern = ".*[*?!！&￥$%^#,/@\";；:><\\]\\[}{\\-=+_\\\\|》《【】。，、'？’‘“”~`）].*$";
        if (Pattern.matches(pattern, snmpOid.getOid())) {
            return localeMessage.getMessage("snmpoid.PETCO");
        }

        // 验证oid
        error = CheckParamsUtils.sqlOrHtmlFilter(snmpOid.getOid(), "OID", 64);
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        error = CheckParamsUtils.nullFilter(snmpOid.getFactory(), localeMessage.getMessage("deviceDiscover.EM"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        //验证设备厂商
        error = CheckParamsUtils.sqlOrHtmlFilter(snmpOid.getFactory(), localeMessage.getMessage("deviceDiscover.EM"), 64);
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }
        try {
            int factory = Integer.valueOf(snmpOid.getFactory());
            if (factory <= 0 || factory > FIGURE_999) {
                return localeMessage.getMessage("snmpoid.PETCEM");
            }
        } catch (Exception e) {
            return localeMessage.getMessage("snmpoid.PETCEM");
        }

        error = CheckParamsUtils.nullFilter(snmpOid.getModel(), localeMessage.getMessage("deviceDiscover.DeviceModel"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        //验证设备型号
        error = CheckParamsUtils.sqlOrHtmlFilter(snmpOid.getModel(), localeMessage.getMessage("deviceDiscover.DeviceModel"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        DeviceModelQuery deviceModelQuery = new DeviceModelQuery();
        deviceModelQuery.setDeviceFactory(Integer.valueOf(snmpOid.getFactory()));
        List<DeviceModel> deviceModels = snmpOidService.queryDevModelList(deviceModelQuery);
        if(CollectionUtils.isEmpty(deviceModels)){
            return localeMessage.getMessage("snmpoid.PETCDM");
        }
//        List<String> modelList = snmpOidService.getDevModelList(null, null);
        Set<String> dataSet = deviceModels.stream().map(DeviceModel::getShowCode).collect(Collectors.toSet());

        String[] models = snmpOid.getModel().split(",");
        for (String model : models) {
            if (!dataSet.contains(model)) {
                return localeMessage.getMessage("snmpoid.PETCDM");
            }
        }

        //验证指标类型
        error = CheckParamsUtils.checkInteger1(snmpOid.getType(), localeMessage.getMessage("snmpoid.type"));
        if (StringUtils.isNotEmpty(error)) {
            return localeMessage.getMessage("snmpoid.PETCIT");
        }

        if (snmpOid.getType() != null && (snmpOid.getType() <= 0 || snmpOid.getType() > FIGURE_4)) {
            return localeMessage.getMessage("snmpoid.PETCT");
        }

        // 特殊字符
        error = CheckParamsUtils.checkStringLength(snmpOid.getRemarks(), localeMessage.getMessage("checkoutReport.Remark"), 200);
        if (StringUtils.isNotBlank(error)) {
            return error;
        }
//        error = CheckParamsUtils.sqlOrHtmlFilter(snmpOid.getRemarks(), localeMessage.getMessage("checkoutReport.Remark"), 200);
//        if (StringUtils.isNotEmpty(error)) {
//            return error;
//        }
        return "";
    }

    //	
    
    @PostMapping("/update")
    public Result<?> update(SnmpOid snmpOid) {
        try {

            if (Objects.isNull(snmpOid.getId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }

            if (snmpOid.getId() < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }

            //验证参数
            String paramsResult = checkParams(snmpOid);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, paramsResult);
            }
            SnmpOid bean = snmpOidService.getById(snmpOid.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
            }
            if (Objects.nonNull(bean.getSystemState()) && bean.getSystemState() == 1) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.SNMP_OID_SYSTEM_ERROR.lable());
            }
            //相同名称、厂商、型号不允许添加
            Result<?> result = snmpOidService.validation(snmpOid);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            snmpOid.setModelId(snmpOid.getModelIds());
            snmpOidService.update(snmpOid);
            LogContent data = new LogContent();
            data.setId(snmpOid.getId() != null ? String.valueOf(snmpOid.getId()) : "");
            data.setName(snmpOid.getOidNameCn());
            return new Result<>(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update SnmpOid Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
//	
    
    
    public Result<?> delete(String ids) {
        try {

            if (com.wdkj.plugs.utils.string.StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            // 过滤 html
            String error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(error)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }

            List<Integer> idsInteger = new LinkedList<>();
            try {
                List<Integer> idList = ListUtils.StringToList(ids);
                for (Integer id : idList) {
                    SnmpOid bean = snmpOidService.getById(id);
                    if (bean == null) {
                        return new Result<>(MessageEnum.FAIL, MessageEnum.DATA_IS_DELETE.lable());
                    } else {
                        if (Objects.nonNull(bean.getSystemState()) && bean.getSystemState() == 1) {
                            return new Result<>(MessageEnum.FAIL, MessageEnum.SNMP_OID_SYSTEM_ERROR.lable());
                        }
                        idsInteger.add(id);
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_oid", "oid_name_cn", "id", ids));
            snmpOidService.delete(idsInteger);
            return new Result<>(MessageEnum.SUCCESS_DETELE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete SnmpOid Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getOidNameList")
    
    public Result<?> getOidNameList() {
        try {
            List<String> oidNameList = snmpOidService.getOidNameList();
            return new Result<>(MessageEnum.SUCCESS, oidNameList);
        } catch (Exception e) {
            logger.error("getOidNameList Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getDevModel")
    
    
    public Result<?> getDevModel(String model, Integer factory) {
        try {
            List<String> modelList = snmpOidService.getDevModelList(model, factory);
            Set<String> dataSet = new HashSet<String>();
            //2023-07-11 17:28:05 penglei 临时修改 只有设备厂商是华三的时候，才有7506E-S，新增和修改同步
            for (String models : modelList) {
                if (models.contains(COMMA)) {
                    String[] modesArray = models.split(",");
                    for (String modelSingle : modesArray) {
                        if (factory != null && factory != 3) {
                            if (!"7506E-S".equals(modelSingle)) {
                                dataSet.add(modelSingle);
                            }
                        } else {
                            dataSet.add(modelSingle);
                        }

                    }
                } else {
                    if (factory != null && factory != 3) {
                        if (!"7506E-S".equals(models)) {
                            dataSet.add(models);
                        }
                    } else {
                        dataSet.add(models);
                    }
                }
            }
            ;
            return new Result<>(MessageEnum.SUCCESS, dataSet);
        } catch (Exception e) {
            logger.error("getDevModel Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
