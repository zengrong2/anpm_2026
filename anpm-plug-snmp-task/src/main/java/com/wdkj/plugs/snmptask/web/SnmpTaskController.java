package com.wdkj.plugs.snmptask.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.ILanguageConfigService;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISecretKeyService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SnmpDevInfoQuery;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.po.SnmpTask;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VSnmpDevInfoVo;
import com.wdkj.plugs.snmptask.service.ISnmpDevInfoService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.*;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.COLON_SEPARATOR_2;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_500;

/**
 * snmp任务管理
 */
@RestController
@RequestMapping("/snmptask")

public class SnmpTaskController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(SnmpTaskController.class);

    @Autowired
    private ISnmpDevInfoService snmpDevInfoService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Resource
    private ILanguageConfigService languageConfigService;


    /**
     * snmp任务查询
     *
     * @return
     */
    @PostMapping("/list")
//    
    
    
    public Result<?> list(Integer pageNo, Integer pageSize,
                          SnmpDevInfoQuery snmpDevInfoQuery, HttpServletRequest request) {

        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (snmpDevInfoQuery.getOrgId() != null && !"".equals(snmpDevInfoQuery.getOrgId())) {
                snmpDevInfoQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(Integer.parseInt(snmpDevInfoQuery.getOrgId()), user));
            }
            PageList<VSnmpDevInfoVo> list = snmpDevInfoService.list(snmpDevInfoQuery, user, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VSnmpDevInfoVo>(list), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query snmp task List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //    
    
    @PostMapping("/add")
    public Result<?> save(@Validated @RequestBody SnmpDevInfo snmpDevInfo, HttpServletRequest request) {
        if (snmpDevInfo == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            snmpDevInfo.setCreatorId(user.getId());
//            snmpDevInfo.setSecurityName(secretKeyService.getRealValueByWeb(snmpDevInfo.getSecurityName()));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getPrivacyPassword()));
//            snmpDevInfo.setEncryptPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getEncryptPassword()));
            //验证参数
            String paramsResult = checkParams(snmpDevInfo);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            if (StringUtils.isEmpty(snmpDevInfo.getDevIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PleaseEnterDevice"));
            }
            String[] devIds = snmpDevInfo.getDevIds().split(",");
            if (devIds.length > 0) {
                for (String devId : devIds) {
                    Integer id = Integer.valueOf(devId);
                    Device dev = snmpDevInfoService.getByDevId(id);
                    if (dev == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCDI"));
                    }
                    if (dev.getFactory() == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.TSDNCSMEFTM"));
                    }
                }
            }
            // 保存用户输入的值
            snmpDevInfo.copyAttributeToShow();
            if(StringUtils.isNotBlank(snmpDevInfo.getDevIp())){
                snmpDevInfo.setDevIp(IpVerify.getShortIPv6(snmpDevInfo.getDevIp()));
            }
            SysGether gether = snmpDevInfoService.getGetherById(snmpDevInfo.getGetherId());
            if (gether == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCCI"));
            }
//            解密加密字段  加密保存
//            snmpDevInfo.setSecurityName(secretKeyService.enAnddeByServer(snmpDevInfo.getSecurityName(),1));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getPrivacyPassword(),1));
//            snmpDevInfo.setEncryptPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getEncryptPassword(),1));


            int taskCount = snmpDevInfoService.checkTaskCount(Integer.valueOf(devIds[0]));
            snmpDevInfoService.save(snmpDevInfo, gether);
            LogContent data = new LogContent();
            data.setId(snmpDevInfo.getId() != null ? String.valueOf(snmpDevInfo.getId()) : "");
            data.setName(snmpDevInfo.getGetherName());

            if (taskCount > 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.SDAATHBCPSA"));
            }
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 验证参数
     *
     * @param snmpDevInfo
     * @return
     */
    private String checkParams(SnmpDevInfo snmpDevInfo) {
        List<String> RATE_TYPE = Arrays.asList(localeMessage.getMessage("snmpTask.RelayInformation"), localeMessage.getMessage("snmpTask.PortIndicators"), localeMessage.getMessage("snmpTask.DeviceInformation"), localeMessage.getMessage("snmpTask.LinkInformation"), localeMessage.getMessage("snmpTask.ARPInformation"), localeMessage.getMessage("snmpTask.MACInformation"), localeMessage.getMessage("snmpTask.PortInformation"));

        if (Objects.isNull(snmpDevInfo.getGetherId())) {
            return localeMessage.getMessage("snmpTask.PETCI");
        }
        if (snmpDevInfo.getGetherId() < 0) {
            return localeMessage.getMessage("snmpTask.PETCCI");
        }
        //验证采集器id
        String getherId = CheckParamsUtils.checkInteger(snmpDevInfo.getGetherId(), localeMessage.getMessage("snmpTask.CollectorID"));
        if (StringUtils.isNotEmpty(getherId)) {
            return getherId;
        }

        //验证机构
        Integer orgId = snmpDevInfo.getOrgId();
        if (Objects.isNull(orgId)) {
            return localeMessage.getMessage("snmpTask.PSAO");
        }

        if (orgId < 0) {
            return localeMessage.getMessage("deviceDiscover.PETCOI");
        }

        Org org = orgQueryService.findOrgById(orgId);
        if (org == null) {
            return localeMessage.getMessage("deviceDiscover.PETCOI");
        }

        List<SnmpTask> sList = snmpDevInfo.getTaskList();
        if (sList != null && sList.size() > 0) {
            for (SnmpTask t : sList) {
                //频率类型
                Integer rateType = t.getRateType();
                String rateName = RATE_TYPE.get(rateType - 1);

                if (Objects.isNull(rateType)) {
                    return rateName + localeMessage.getMessage("snmpTask.PEFT");
                }
                if (rateType < 0 || rateType > 7) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCFT");
                }
                //频率单位
                Integer rateUnit = t.getRateUnit();
                if (Objects.isNull(rateUnit)) {
                    return rateName + localeMessage.getMessage("snmpTask.PEFU");
                }
                if (rateUnit < 0 || rateUnit > 4) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCFU");
                }
                //频率
                Integer rate = t.getRate();
                if (Objects.isNull(rate)) {
                    return rateName + localeMessage.getMessage("snmpTask.PleaseEnterFrequency");
                }

                if (rate < 1) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCF");
                }
                if ((rateUnit == 1 || rateUnit == 2) && rate > 59) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                } else if (rateUnit == 3 && rate > 23) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                } else if (rateUnit == 4 && rate > 7) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                }
                //作业类型 取消验证了
//                Integer operationType = t.getOperationType();
//                if (rateType == 1) {
//                    if (Objects.isNull(operationType)) {
//                        return rateName + localeMessage.getMessage("snmpTask.PleaseEnterJob");
//                    }
//
//                    if (operationType < 0 || operationType > 10) {
//                        return rateName + localeMessage.getMessage("snmpTask.PETCJT");
//                    }
//                }
            }
        }


        //采集器ID
        if (StringUtils.isNotEmpty(snmpDevInfo.getProbeId())) {
            String probeId = CheckParamsUtils.checkString2(snmpDevInfo.getProbeId(), localeMessage.getMessage("snmpTask.CollectorID"));
            if (StringUtils.isNotEmpty(probeId)) {
                return probeId;
            }
            if (StringUtils.isEmpty(snmpDevInfo.getProbeId())) {
                return localeMessage.getMessage("snmpTask.PETCI");
            }
            if (snmpDevInfo.getProbeId().indexOf(COLON_SEPARATOR_2) > -1 || snmpDevInfo.getProbeId().length() > FIGURE_500) {
                return localeMessage.getMessage("snmpTask.PETCCI");
            }
        }
        return "";
    }

    //    
    
    @PostMapping("/update")
    public Result<?> update(@Validated @RequestBody SnmpDevInfo snmpDevInfo) {
        try {
            if (snmpDevInfo == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            if (Objects.isNull(snmpDevInfo.getId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));

            }
            if (snmpDevInfo.getId() < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
//            snmpDevInfo.setSecurityName(secretKeyService.getRealValueByWeb(snmpDevInfo.getSecurityName()));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getPrivacyPassword()));
//            snmpDevInfo.setEncryptPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getEncryptPassword()));
            //验证参数
            String paramsResult = checkParams(snmpDevInfo);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, paramsResult);
            }
            // 保存用户输入的值
            snmpDevInfo.copyAttributeToShow();
            if(StringUtils.isNotBlank(snmpDevInfo.getDevIp())){
                snmpDevInfo.setDevIp(IpVerify.getShortIPv6(snmpDevInfo.getDevIp()));
            }
            SysGether gether = snmpDevInfoService.getGetherById(snmpDevInfo.getGetherId());
            if (gether == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCCI"));
            }
            SnmpDevInfo bean = snmpDevInfoService.getById(snmpDevInfo.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }

            //            解密加密字段  加密保存
//            snmpDevInfo.setSecurityName(secretKeyService.enAnddeByServer(snmpDevInfo.getSecurityName(),1));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getPrivacyPassword(),1));
//            snmpDevInfo.setEncryptPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getEncryptPassword(),1));
            snmpDevInfoService.update(snmpDevInfo, gether, bean);
            LogContent data = new LogContent();
            data.setId(snmpDevInfo.getId() != null ? String.valueOf(snmpDevInfo.getId()) : "");
            data.setName(snmpDevInfo.getGetherName());
            return new Result<>(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")
//    
    
    
    public Result<?> delete(String ids) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            String error = CheckParamsUtils.checkString2(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringHtml(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSpace(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            Result<?> result = snmpDevInfoService.validation(ids, false);//验证数据有效性
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            snmpDevInfoService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/status")
//    
    
    
    public Result<?> status(String ids, Integer status,String repeatDevIds) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            String error = CheckParamsUtils.checkString2(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringHtml(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSpace(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            Result<?> result = snmpDevInfoService.validation(ids, false);//验证数据有效性
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            snmpDevInfoService.updateStatus(ids, status,repeatDevIds);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update snmp task status Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/suspend")
    
    
    public Result<?> suspend(String ids, Integer status,String repeatDevIds) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            String error = CheckParamsUtils.checkString2(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringHtml(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSpace(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            Result<?> result = snmpDevInfoService.validation(ids, false);//验证数据有效性
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            snmpDevInfoService.updateStatus(ids, status,repeatDevIds);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update snmp task status Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/begin")
    
    
    public Result<?> begin(String ids, Integer status,String repeatDevIds) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            String error = CheckParamsUtils.checkString2(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringHtml(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSpace(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            Result<?> result = snmpDevInfoService.validation(ids, false);//验证数据有效性
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            snmpDevInfoService.updateStatus(ids, status,repeatDevIds);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update snmp task status Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/get")
//    
    
    
    public Result<?> get(Integer id) {
        try {
            if (id == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            if (id < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PleaseEnterCorrect"));
            }
            SnmpDevInfo snmpDevInfo = snmpDevInfoService.getById(id);
            if (snmpDevInfo != null) {
                if (StringUtils.isNotEmpty(snmpDevInfo.getGroupId())) {
                    String[] groupArr = snmpDevInfo.getGroupId().split(",");
                    List<Integer> groupList = new ArrayList<>();
                    for (String g : groupArr) {
                        groupList.add(Integer.valueOf(g));
                    }
                    if (groupList.size() > 0) {
                        snmpDevInfo.setGroupIds(groupList);
                    }
                }
            }
            return new Result<>(MessageEnum.SUCCESS, snmpDevInfo);
        } catch (Exception e) {
            logger.error("get snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/updateAlarmConfig")
//    
    
    
    public Result<?> updateAlarmConfig(String ids, Integer be_thr_value, Integer de_thr_value, Integer lr_de_thr_value) {
        try {

            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            String error = CheckParamsUtils.checkString2(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringHtml(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSpace(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            error = CheckParamsUtils.checkStringSql(ids, "ID");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            Map<String, Object> param = new HashMap<>(12);
            param.put("ids", ids);
            param.put("beThrValue", be_thr_value);
            param.put("deThrValue", de_thr_value);
            param.put("lrDeThrValue", lr_de_thr_value);
            param.put("lastUpdateTs", DateUtil.getTs());
            snmpDevInfoService.updateAlarmConfig(param);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("批量修改告警阈值失败：{}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/verify")
    
    
    public Result<?> verify(SnmpDevInfoQuery snmpDevInfoQuery) {
        try {
            snmpDevInfoQuery.setDevIp(IpVerify.getShortIPv6(snmpDevInfoQuery.getDevIp()));
            List<SnmpDevInfo> snmpDevInfo = snmpDevInfoService.verify(snmpDevInfoQuery);
            return new Result<>(MessageEnum.SUCCESS, snmpDevInfo);
        } catch (Exception e) {
            logger.error("verify snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 导入excel
     *
     * @param response
     * @param file
     * @param jsonStr
     * @return
     */
    @PostMapping("/importExcel")
//    
    
    
    public Result<?> readExcel(HttpServletResponse response, MultipartFile file, String jsonStr, HttpServletRequest request) throws ServiceException {
        fileFormatCheck("xlsx", file);

        try {
            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            SnmpDevInfo snmpDevInfo = JSON.parseObject(jsonStr, SnmpDevInfo.class);
            InputStream inputStream = file.getInputStream();
            //解析excel数据
            List<List<Object>> excelList = snmpDevInfoService.getExcleList(inputStream);
            //获取表头
            List<Object> title = excelList.get(1);
            //移除表头
            excelList.remove(0);
            excelList.remove(0);
            //lisence限制
//			Integer lisenceNum = snmpDevInfoService.getLisenceNum();
//            if(lisenceNum<excelList.size()){
//            	excelList = excelList.subList(0, lisenceNum);
//            }
            //补全空数据
            excelList = snmpDevInfoService.makeUp(title, excelList);
            //检查数据
            //		如果组织是部门  则可以采用上级机构的采集器
            Org org = orgQueryService.findOrgById(snmpDevInfo.getOrgId());
            Integer departType = 2;
            Integer orgParentId = null;
            if (org.getOrgType().equals(departType)) {
                orgParentId = org.getParentId();
            }
            VExcel excelPojo = snmpDevInfoService.checkdataList(title, excelList, snmpDevInfo, orgParentId);
            //去重，检查组合采集器是否级联
            snmpDevInfoService.checkRepeat(excelPojo, snmpDevInfo);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("import Excel Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 保存excel数据
     *
     * @param jsonStr
     * @param jsonExcelStr
     * @param type
     * @param request
     * @return
     */
    @PostMapping("/readExcelSave")
//    
    
    
    public Result<?> readExcelSave(String jsonStr, String jsonExcelStr, String type
            , HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            SnmpDevInfo snmpDevInfo = JSON.parseObject(jsonStr, SnmpDevInfo.class);
            snmpDevInfo.setCreatorId(user.getId());
            JSONObject jsonObject = JSON.parseObject(jsonExcelStr);
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            snmpDevInfoService.excelAdds(excelPojo.getExcleList(), snmpDevInfo);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("readExcelSave snmpDevInfo.xlsx Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    /**
     * excel数据导出
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/excelExport")
//    
    
    
    public void excelExport(HttpServletResponse response, String jsonStr) throws Exception {
        try {
            VExcel excelPojo = JSON.parseObject(jsonStr, VExcel.class);
            List<String> titleList = snmpDevInfoService.getCreateTitleList();
            excelFile(response, titleList, excelPojo.getExcleList(), "fileTemplate/template.xlsx");
        } catch (Exception e) {
            logger.error("excelExport snmpDevInfo.xlsx Error={}", e.getMessage());
        }
    }

    /**
     * 重复excel数据导出
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/repeatExcelExport")
//    
    
    
    public void repeatExcelExport(HttpServletResponse response, String jsonStr) throws Exception {

        try {
            VExcel excelPojo = JSON.parseObject(jsonStr, VExcel.class);
            List<String> titleList = snmpDevInfoService.getTitleList();
            titleList.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));//添加备注项
            List<List<Object>> repeatVoList = new ArrayList<>();
            for (List<Object> list : excelPojo.getRepeatVoList()) {
                if (list.size() > titleList.size()) {
                    list.remove(list.size() - 1);
                }
                repeatVoList.add(list);
            }
            excelFile(response, titleList, repeatVoList, "fileTemplate/template.xlsx");
        } catch (Exception e) {
            logger.error("repeatExcelExport snmpDevInfo.xlsx Error={}", e.getMessage());
        }
    }

    /**
     * 导出全部数据
     *
     * @param snmpDevInfoQuery
     * @param response
     * @param request
     */
    @PostMapping("/excelExportAll")
//    
    
    public void excelExportAll(@RequestBody SnmpDevInfoQuery snmpDevInfoQuery, HttpServletResponse response, HttpServletRequest request) {
        List<String> DEVICE_TYPE = Arrays.asList(localeMessage.getMessage("backup.server"), localeMessage.getMessage("snmpTask.switch"), localeMessage.getMessage("snmpTask.router"), localeMessage.getMessage("snmpTask.firewall"), localeMessage.getMessage("probeTask.unknown"));
        try {
            User user = Context.getCurrentUser(request);
            //获得组织id集合
            List<VSnmpDevInfoVo> mapList = snmpDevInfoService.getList(snmpDevInfoQuery, user);
            Map<String, Integer> groupMap = new HashMap<>();
            if (snmpDevInfoQuery.getGroupIds() != null && !snmpDevInfoQuery.getGroupIds().isEmpty()) {
                for (Integer g : snmpDevInfoQuery.getGroupIds()) {
                    groupMap.put(String.valueOf(g), g);
                }
            }
            Map<Integer, String> deviceFactoryMap = new HashMap<>(10);
            List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
            if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
                deviceFactoryMap = deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName));
            }
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            for (VSnmpDevInfoVo snmpDevInfoVo : mapList) {
                List<Object> list = new ArrayList<Object>();
                list.add(snmpDevInfoVo.getTaskCode());
                list.add(snmpDevInfoVo.getGetherName());
                if (snmpDevInfoVo.getMaintainLevel() != null) {
                    if (snmpDevInfoVo.getMaintainLevel() == 1) {
                        list.add(localeMessage.getMessage("snmpTask.Level1"));
                    }
                    if (snmpDevInfoVo.getMaintainLevel() == 2) {
                        list.add(localeMessage.getMessage("snmpTask.Level2"));
                    }
                    if (snmpDevInfoVo.getMaintainLevel() == 3) {
                        list.add(localeMessage.getMessage("snmpTask.Level2"));
                    }
                } else {
                    list.add("");
                }
                String devFactory = "";
                if (snmpDevInfoVo.getDevFactory() != null) {
//                    devFactory = DevFactoryEnum.lable(Integer.parseInt(String.valueOf(devFactory)));
                    devFactory = deviceFactoryMap.getOrDefault(snmpDevInfoVo.getDevFactory(), "");
                }
                list.add(snmpDevInfoVo.getDevName());
                list.add(snmpDevInfoVo.getDevIp());
                list.add(snmpDevInfoVo.getOrgName());
                list.add(snmpDevInfoVo.getGroupNames());
                list.add(devFactory);
                list.add(snmpDevInfoVo.getDevModel());
                if (snmpDevInfoVo.getDevType() != null) {
                    list.add(DEVICE_TYPE.get(snmpDevInfoVo.getDevType() - 1));
                } else {
                    list.add("");
                }
                list.add(snmpDevInfoVo.getLineNum());
                Integer status = snmpDevInfoVo.getStatus();
                list.add(status == StatusEnum.STATUS0.code() ? StatusEnum.IS_START.lable() : status == StatusEnum.STATUS2.code() ? StatusEnum.IS_DELETE.lable() : StatusEnum.IS_STOP.lable());
                excleList.add(list);
            }
            List<String> titleList = snmpDevInfoService.getCreateTitleList();
            excelFile(response, titleList, excleList, "fileTemplate/template.xlsx");
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("excelExportAll snmpDevInfo.xlsx Error={}", e.getMessage());
        }
    }

    /**
     * 模板下载
     *
     * @param response
     */
    @PostMapping("/download")
    
    public void download(HttpServletResponse response) {
        try {
            excelFile(response, null, new ArrayList<>(), "fileTemplate/snmpDevInfo.xlsx");
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("download templeate snmpDevInfo.xlsx  Error={}", e.getMessage());
        }
    }

    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=snmpDevInfo.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] snmpDevInfo.xlsx  Error={}", e.getMessage());
        }
        if (file == null) {
            String path = System.getProperty("user.dir") + File.separator + filename;
            file = new File(path);
        }
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }

    @PostMapping("/saveSnmpDevInfo")
    public Result<?> saveSnmpDevInfo(@Validated @RequestBody SnmpDevInfo snmpDevInfo, HttpServletRequest request) {
        if (snmpDevInfo == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        try {
            //验证参数
            String paramsResult = checkParams(snmpDevInfo);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            if (Objects.isNull(snmpDevInfo.getDevId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PleaseEnterDevice"));
            }
            Device dev = snmpDevInfoService.getByDevId(snmpDevInfo.getDevId());
            if (dev == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCDI"));
            }
            if (dev.getFactory() == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.TSDNCSMEFTM"));
            }
            snmpDevInfo.setDevIds(String.valueOf(snmpDevInfo.getDevId()));
            // 保存用户输入的值
            snmpDevInfo.copyAttributeToShow();
            snmpDevInfo.setDevIp(IpVerify.getShortIPv6(snmpDevInfo.getDevIp()));
            SysGether gether = snmpDevInfoService.getGetherById(snmpDevInfo.getGetherId());
            if (gether == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCCI"));
            }

            String code = snmpDevInfoService.save(snmpDevInfo, gether);
            LogContent data = new LogContent();
            data.setId(snmpDevInfo.getId() != null ? String.valueOf(snmpDevInfo.getId()) : "");
            data.setName(snmpDevInfo.getGetherName());
            data.setCode(code);
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    
    @PostMapping("/addSnmpDevInfo")
    public Result<?> addSnmpDevInfo(@Validated @RequestBody SnmpDevInfo snmpDevInfo, HttpServletRequest request) {
        if (snmpDevInfo == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            snmpDevInfo.setCreatorId(user.getId());
            //验证参数
            String paramsResult = checkParams1(snmpDevInfo);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            if (StringUtils.isEmpty(snmpDevInfo.getDevIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PleaseEnterDevice"));
            }
            String[] devIds = snmpDevInfo.getDevIds().split(",");
            if (devIds.length > 0) {
                for (String devId : devIds) {
                    Integer id = Integer.valueOf(devId);
                    Device dev = snmpDevInfoService.getByDevId(id);
                    if (dev == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCDI"));
                    }
                    if (dev.getFactory() == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.TSDNCSMEFTM"));
                    }
                }
            }
            // 保存用户输入的值
            snmpDevInfo.copyAttributeToShow();
            snmpDevInfo.setDevIp(IpVerify.getShortIPv6(snmpDevInfo.getDevIp()));

            int taskCount = snmpDevInfoService.checkTaskCount(Integer.valueOf(devIds[0]));
            snmpDevInfoService.addSnmpDevInfo(snmpDevInfo);
            LogContent data = new LogContent();
            data.setId(snmpDevInfo.getId() != null ? String.valueOf(snmpDevInfo.getId()) : "");
            data.setName(snmpDevInfo.getGetherName());

            if (taskCount > 0) {
                return new Result<>(MessageEnum.INVALID_DATA, localeMessage.getMessage("snmpTask.SDAATHBCPSA"));
            }
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 验证参数
     *
     * @param snmpDevInfo
     * @return
     */
    private String checkParams1(SnmpDevInfo snmpDevInfo) {
        List<String> RATE_TYPE = Arrays.asList(localeMessage.getMessage("snmpTask.RelayInformation"), localeMessage.getMessage("snmpTask.PortIndicators"), localeMessage.getMessage("snmpTask.DeviceInformation"), localeMessage.getMessage("snmpTask.LinkInformation"), localeMessage.getMessage("snmpTask.ARPInformation"), localeMessage.getMessage("snmpTask.MACInformation"), localeMessage.getMessage("snmpTask.PortInformation"));
        List<SnmpTask> sList = snmpDevInfo.getTaskList();
        if (sList != null && sList.size() > 0) {
            for (SnmpTask t : sList) {
                Integer rateType = t.getRateType();

                String rateName = RATE_TYPE.get(rateType - 1);
                //频率类型

                if (Objects.isNull(rateType)) {
                    return rateName + localeMessage.getMessage("snmpTask.PEFT");
                }
                if (rateType < 0 || rateType > 7) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCFT");
                }
                //频率单位
                Integer rateUnit = t.getRateUnit();
                if (Objects.isNull(rateUnit)) {
                    return rateName + localeMessage.getMessage("snmpTask.PEFU");
                }
                if (rateUnit < 0 || rateUnit > 4) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCFU");
                }
                //频率
                Integer rate = t.getRate();
                if (Objects.isNull(rate)) {
                    return rateName + localeMessage.getMessage("snmpTask.PleaseEnterFrequency");
                }

                if (rate < 1) {
                    return rateName + localeMessage.getMessage("snmpTask.PETCF");
                }
                if ((rateUnit == 1 || rateUnit == 2) && rate > 59) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                } else if (rateUnit == 3 && rate > 23) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                } else if (rateUnit == 4 && rate > 7) {
//                    return "请输入正确的频率";
                    return rateName + localeMessage.getMessage("snmpTask.FOAI1");
                }
                //作业类型
                Integer operationType = t.getOperationType();
                if (rateType == 1) {
                    if (Objects.isNull(operationType)) {
                        return rateName + localeMessage.getMessage("snmpTask.PleaseEnterJob");
                    }

                    if (operationType < 0 || operationType > 10) {
                        return rateName + localeMessage.getMessage("snmpTask.PETCJT");
                    }
                }
            }
        }


        //采集器ID
        if (StringUtils.isNotEmpty(snmpDevInfo.getProbeId())) {
            String probeId = CheckParamsUtils.checkString2(snmpDevInfo.getProbeId(), localeMessage.getMessage("snmpTask.CollectorID"));
            if (StringUtils.isNotEmpty(probeId)) {
                return probeId;
            }
            if (StringUtils.isEmpty(snmpDevInfo.getProbeId())) {
                return localeMessage.getMessage("snmpTask.PETCI");
            }
            if (snmpDevInfo.getProbeId().indexOf(COLON_SEPARATOR_2) > -1 || snmpDevInfo.getProbeId().length() > FIGURE_500) {
                return localeMessage.getMessage("snmpTask.PETCCI");
            }
        }
        return "";
    }

    
    @PostMapping("/addTask")
    public Result<?> addTask(@Validated @RequestBody SnmpDevInfo snmpDevInfo, HttpServletRequest request) {
        if (snmpDevInfo == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            snmpDevInfo.setCreatorId(user.getId());
//            snmpDevInfo.setSecurityName(secretKeyService.getRealValueByWeb(snmpDevInfo.getSecurityName()));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getPrivacyPassword()));
//            snmpDevInfo.setEncryptPassword(secretKeyService.getRealValueByWeb(snmpDevInfo.getEncryptPassword()));
            //验证参数
            String paramsResult = checkParams(snmpDevInfo);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
            if (StringUtils.isEmpty(snmpDevInfo.getDevIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PleaseEnterDevice"));
            }
            String[] devIds = snmpDevInfo.getDevIds().split(",");
            if (devIds.length > 0) {
                for (String devId : devIds) {
                    Integer id = Integer.valueOf(devId);
                    Device dev = snmpDevInfoService.getByDevId(id);
                    if (dev == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCDI"));
                    }
                    if (dev.getFactory() == null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.TSDNCSMEFTM"));
                    }
                }
            }
            SysGether gether = snmpDevInfoService.getGetherById(snmpDevInfo.getGetherId());
            if (gether == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.PETCCI"));
            }
//            解密加密字段  加密保存
//            snmpDevInfo.setSecurityName(secretKeyService.enAnddeByServer(snmpDevInfo.getSecurityName(),1));
//            snmpDevInfo.setPrivacyPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getPrivacyPassword(),1));
//            snmpDevInfo.setEncryptPassword(secretKeyService.enAnddeByServer(snmpDevInfo.getEncryptPassword(),1));

            // 保存用户输入的值
            snmpDevInfo.copyAttributeToShow();
            snmpDevInfo.setDevIp(IpVerify.getShortIPv6(snmpDevInfo.getDevIp()));

            int taskCount = snmpDevInfoService.checkTaskCount(Integer.valueOf(devIds[0]));
            snmpDevInfoService.save(snmpDevInfo, gether);
            LogContent data = new LogContent();
            data.setId(snmpDevInfo.getId() != null ? String.valueOf(snmpDevInfo.getId()) : "");
            data.setName(snmpDevInfo.getGetherName());

            if (taskCount > 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("snmpTask.SDAATHBCPSA"));
            }
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save snmp task Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
