package com.wdkj.plugs.rpmanger.web;

import cn.hutool.core.lang.TypeReference;
import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.dingtalk.api.response.OapiSmartdeviceFacegroupDeviceListResponse;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SnmpRepeatQuery;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataVerify;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.DevFlowVo;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
import com.wdkj.plugs.model.po.SpecialImportDataRecordPO;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.rpmanger.service.IRpMangerService;
import com.wdkj.plugs.rpmanger.service.RpManageImportDataRecordServer;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.lang.reflect.Type;
import java.util.*;
import java.util.stream.Collectors;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 中继信息管理
 */
@RestController
@RequestMapping("/rpmanger")

public class RpMangerController extends MController {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(RpMangerController.class);
    @Autowired
    private IRpMangerService snmpRepeatService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Autowired
    private RpManageImportDataRecordServer rpManageImportDataRecordServer;

    /**
     * 中继信息分页列表
     *
     * @param request
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/listJson")

    public Result<?> queryJson(HttpServletRequest request, @RequestBody SnmpRepeatQuery snmpRepeatQuery) {
        return query(snmpRepeatQuery.getPageNo(), snmpRepeatQuery.getPageSize(), request, snmpRepeatQuery);
    }


    /**
     * 中继信息分页列表
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @return
     */
    @PostMapping("/data")
    public Result<?> data(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<Map<String, Object>> list = snmpRepeatService.data(orgIds);
            return new Result(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("repeat-query,error=>", e);
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 中继信息分页列表
     *
     * @param pageNo
     * @param pageSize
     * @param request
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/list")


    public Result<?> query(Integer pageNo, Integer pageSize,
                           HttpServletRequest request, SnmpRepeatQuery snmpRepeatQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (Objects.isNull(pageNo)) {
                pageNo = 1;
            }
            if (Objects.isNull(pageSize)) {
                pageSize = 10;
            }
            if (StringUtils.isNotBlank(snmpRepeatQuery.getDatas())) {
                snmpRepeatQuery.setData(snmpRepeatQuery.getDatas());
            }
            if (snmpRepeatQuery.getOrgId() != null) {
                snmpRepeatQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(snmpRepeatQuery.getOrgId(), user));
            }
            if(CollectionUtils.isEmpty(snmpRepeatQuery.getDashboardGroupIds())){
                snmpRepeatQuery.setDashboardGroupIds(null);
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }

            Map<String, Object> list = snmpRepeatService.getRepeatListTemp(snmpRepeatQuery, orgIds, creatorId, pageNo, pageSize);
            return new Result(MessageEnum.SUCCESS, list);
        } catch (ParamException e) {
            logger.error("repeat-query,error={}", e.getMessage());
        } catch (Exception e) {
            logger.error("repeat-query,error={}", e.getMessage());
        }
        return new Result(MessageEnum.FAIL);
    }


    /**
     * 删除中继信息
     *
     * @param ids
     * @return
     */
    @PostMapping("/delete")
    public Result<?> delete(HttpServletRequest request, String ids) {
        try {

            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            String error = sqlOrHtmlFilter(ids, "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            List<Integer> idSplits = ListUtils.StringToList(ids);
            for (Integer id : idSplits) {
                if (id <= 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PleaseEnterCorrect"));
                }
                SnmpRepeat manager = snmpRepeatService.selectByById(id);
                if (Objects.isNull(manager)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("common.DataDoesNotExist"));
                }
            }


            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", ids));
            snmpRepeatService.updateDelete(ids);
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            logger.error("repeat-delete,error=>", e);
        } catch (Exception e) {
            logger.error("repeat-delete,error=>", e);
        }
        return new Result(MessageEnum.FAIL);
    }

    private Result check(SnmpRepeat snmpRepeat) {
        if (Objects.nonNull(snmpRepeat.getFlowDevId()) ||
                Objects.nonNull(snmpRepeat.getFlowPortId()) ||
                Objects.nonNull(snmpRepeat.getFlowMatchingType())) {

            if (Objects.isNull(snmpRepeat.getFlowDevId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("SpecialData.deviceNotNull"));
            }

            if (Objects.isNull(snmpRepeat.getFlowPortId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("SpecialData.deviceIpNotNull"));
            }

            if (Objects.isNull(snmpRepeat.getFlowMatchingType())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("SpecialData.deviceValNotNull"));
            }
        }
        return null;
    }

    /**
     * 更新中继信息
     *
     * @param snmpRepeat
     * @return
     */
    @PostMapping("/update")
//

    public Result<?> update(HttpServletRequest request, SnmpRepeat snmpRepeat) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // 验证流量取值数据
            Result result =  check(snmpRepeat);
            if (result != null) {
                return result;
            }
            result = this.updateCheck(snmpRepeat, user);
            if (result != null) {
                return result;
            }
            // 保存用户输入的数据
            snmpRepeat.copyAttributeToShow();
            // 本端地址IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getSrcIp())) {
                snmpRepeat.setSrcIp(IpVerify.getShortIPv6(snmpRepeat.getSrcIp()));
            }
            // 对端地址IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getDestIp())) {
                snmpRepeat.setDestIp(IpVerify.getShortIPv6(snmpRepeat.getDestIp()));
            }
            // 对端设备IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getDevIp())) {
                snmpRepeat.setDevIp(IpVerify.getShortIPv6(snmpRepeat.getDevIp()));
            }
            if (StringUtils.isNotBlank(snmpRepeat.getPeerIp())) {
                snmpRepeat.setPeerIp(IpVerify.getShortIPv6(snmpRepeat.getPeerIp()));
            }

            Integer update = snmpRepeatService.update(snmpRepeat);
            if (update == 0) {
                return new Result(MessageEnum.FAIL.code(), MessageEnum.DATA_IS_DELETE.lable());
            }
            LogContent data = new LogContent();
            data.setId(snmpRepeat.getId() != null ? String.valueOf(snmpRepeat.getId()) : "");
            data.setName(snmpRepeat.getRepeatName());
            return new Result(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            logger.error("repeat-update,error=>", e);
        } catch (Exception e) {
            logger.error("repeat-update,error=>", e);
            return new Result(MessageEnum.FAIL);
        }
        return new Result(MessageEnum.FAIL);
    }

    private String sqlOrHtmlFilter(String value, String fieldName) {
        return CheckParamsUtils.sqlOrHtmlFilter(value, fieldName);
    }

    private Result updateCheck(SnmpRepeat snmpRepeat, User user) {
        if (snmpRepeat.getId() == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
        }
        if (snmpRepeat.getId() != null && snmpRepeat.getId() < 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        if (StringUtils.isBlank(snmpRepeat.getSrcIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PEYLA"));
        } else if (!IPCheckUtil.isCorrectIp(snmpRepeat.getSrcIp())) {
            String error = sqlOrHtmlFilter(snmpRepeat.getSrcIp(), localeMessage.getMessage("analysis.LocalAddress"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCLA"));
        }
        if (StringUtils.isBlank(snmpRepeat.getDestIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPA"));
        } else if (!IPCheckUtil.isCorrectIp(snmpRepeat.getDestIp())) {
            String error = sqlOrHtmlFilter(snmpRepeat.getDestIp(), localeMessage.getMessage("analysis.PeerAddress"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPA"));
        }
        if (StringUtils.isBlank(snmpRepeat.getDevIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCLDI"));
        } else if (!IPCheckUtil.isCorrectIp(snmpRepeat.getDevIp())) {
            String error = sqlOrHtmlFilter(snmpRepeat.getDevIp(), localeMessage.getMessage("rpHealthy.localDeviceIp"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCLDI"));
        }
        if (Objects.isNull(snmpRepeat.getOrgId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PleaseEnterOrgId"));
        } else if (snmpRepeat.getOrgId() < 0) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCO"));
        }
        if (StringUtils.isNotBlank(snmpRepeat.getRepeatName()) && snmpRepeat.getRepeatName().length() > BaseConstant.FIGURE_30) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O0CAAFTTN"));
        } else {
            String error = sqlOrHtmlFilter(snmpRepeat.getRepeatName(), localeMessage.getMessage("analysis.TrunkName"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            List<SnmpRepeat> repeatList = snmpRepeatService.selectByName(snmpRepeat.getId(), snmpRepeat.getRepeatName());
            if (repeatList != null && repeatList.size() > 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.TSRNAE"));
            }
        }
        if (StringUtils.isNotBlank(snmpRepeat.getSrcName()) && snmpRepeat.getSrcName().length() > BaseConstant.FIGURE_128) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.TLAOA1CTBE"));
        } else {
            String error = sqlOrHtmlFilter(snmpRepeat.getSrcName(), localeMessage.getMessage("rpManger.LocalAlias"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
        }
        if (StringUtils.isNotBlank(snmpRepeat.getDestName()) && snmpRepeat.getDestName().length() > BaseConstant.FIGURE_128) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.TPAOA1CTBE"));
        } else {
            String error = sqlOrHtmlFilter(snmpRepeat.getDestName(), localeMessage.getMessage("rpHealthy.PeerAlias"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
        }
        if (StringUtils.isNotBlank(snmpRepeat.getPeerName()) && snmpRepeat.getPeerName().length() > BaseConstant.FIGURE_128) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1CAAFTPDN"));
        } else {
            String error = sqlOrHtmlFilter(snmpRepeat.getPeerName(), localeMessage.getMessage("rpManger.PeerDeviceName"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
        }
//        if (StringUtils.isNotBlank(snmpRepeat.getPeerPort()) && snmpRepeat.getPeerPort().length() > 128) {
//            return new Result<>(MessageEnum.FAIL, "对端端口号只允许输入1-128个字符");
//        } else {
//            String error = sqlOrHtmlFilter(snmpRepeat.getPeerPort(), "对端端口号");
//            if (StringUtils.isNotBlank(error)) {
//                return new Result<>(MessageEnum.FAIL, error);
//            }
//
//        }
        if (StringUtils.isNotBlank(snmpRepeat.getPeerPort())) {
            if (snmpRepeat.getPeerPort().length() > BaseConstant.FIGURE_128) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1CAAFTPPN"));
            }
            if (BaseConstant.STRING_0.equals(snmpRepeat.getPeerPort())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPPN"));
            }
            // 因为 端口号 是采集上来了， 客户环境可能会有特殊的字符。
            /*String pattern = ".*[*?!&￥$%^#,./@\";:><\\]\\[}{\\-=+_\\\\|》《。，、？’‘“”~`）].*$";*/
//            String pattern = ".*[*?!&￥$%^#,.@\";:><\\]\\[}{=+\\\\|》《。，、？’‘“”~`）].*$";
//            if (Pattern.matches(pattern, snmpRepeat.getPeerPort())) {
//                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPPN"));
//            }
        }
        if (StringUtils.isNotBlank(snmpRepeat.getPeerIp()) && !IPCheckUtil.isCorrectIp(snmpRepeat.getPeerIp())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPDI"));
        } else {
            String error = sqlOrHtmlFilter(snmpRepeat.getPeerIp(), localeMessage.getMessage("rpManger.peerDeviceIp"));
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
        }
        if (Objects.isNull(snmpRepeat.getBeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PEAIGT"));
        } else if (snmpRepeat.getBeThrValue() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TIGTOAIO0"));
        } else if (BaseConstant.FIGURE_0 > snmpRepeat.getBeThrValue()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCIGT"));
        }
        if (Objects.isNull(snmpRepeat.getDeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETDDGT"));
        } else if (snmpRepeat.getDeThrValue() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.TDDGTOAIO0"));
        } else if (BaseConstant.FIGURE_0 > snmpRepeat.getDeThrValue()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCLDGT"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (snmpRepeat.getLrDeThrValue() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1IAFTPLADGT"));
        } else if (BaseConstant.FIGURE_1 > snmpRepeat.getLrDeThrValue()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPLDGT"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeContinueNum())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (snmpRepeat.getLrDeContinueNum() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1IAFTPLADGT"));
        } else if (BaseConstant.FIGURE_1 >= snmpRepeat.getLrDeContinueNum()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPLDGT"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeReachPer())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (snmpRepeat.getLrDeReachPer() > BaseConstant.FIGURE_100) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1IAFTPLADGT"));
        } else if (BaseConstant.FIGURE_1 > snmpRepeat.getLrDeReachPer()) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCPLDGT"));
        }

        return null;
    }


    /**
     * 根据id获取状态
     *
     * @return
     */
    @PostMapping("/getRepeatStateById")

    public Result<?> getRepeatStateById(Integer id, HttpServletRequest request) {
        try {
            if (Objects.isNull(id) || id < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETCDI"));
            }
            Integer state = snmpRepeatService.getRepeatStateById(id);
            return new Result(MessageEnum.SUCCESS, state, "");
        } catch (ParamException e) {
            logger.info("repeat-getRepeatStateById,error={}", e.getMessage());
        } catch (Exception e) {
            logger.info("repeat-getRepeatStateById,error={}", e.getMessage());
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 导入excel
     *
     * @param files
     * @return
     */
    @PostMapping("/readExcel")
    public Result<VExcel> readExcel(HttpServletRequest request, MultipartFile files) throws ServiceException {
        fileFormatCheck("xlsx", files);

        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            //解析excel数据
            List<List<Object>> excleList = snmpRepeatService.getExcleList(files);
            //获取表头
            List<Object> title = excleList.get(0);
            //验证模板
            boolean flag = snmpRepeatService.checkTitleList(title);
            if (!flag) {
                throw new ParamException(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
            //移除表头
            excleList.remove(0);
            //补全空数据
            excleList = snmpRepeatService.makeUp(title, excleList);
            //检查数据
            VExcel excelPojo = snmpRepeatService.checkdataList(title, excleList);
            //专线号 去重
            Map<String, List<Object>> excleMap = snmpRepeatService.getExcleMap(excelPojo, title);
            //与数据库去重
//            checkRepeat(excelPojo,excleMap);
            //检查数据是否存在
            checkRepeat(excelPojo, excleMap, orgIds, creatorId, null);

            SnmpRepeatImportDataRecordPO saveData = rpManageImportDataRecordServer.save(SnmpRepeatImportDataRecordPO.create(excelPojo));
            if (saveData != null) {
                excelPojo.setRecordId(saveData.getId());
            }
            result.setData(excelPojo);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (IOException e) {
            result.setMsg(localeMessage.getMessage("rpManger.ReadFailedFile"));
            result.setCode(MessageEnum.FAIL.code());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (Exception e) {
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.SYS_ERROR.code());
            logger.info("repeat-readExcel,error={}", e.getMessage());
            e.printStackTrace();

        }
        return result;
    }


    /**
     * 保存excel数据
     *
     * @param recordId
     * @return
     */
    @PostMapping("/readExcelSave")
    public Result<VExcel> readExcelSave(HttpServletRequest request,
                                        Integer recordId) {

        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            Integer orgId = user.getOrgId();
            SnmpRepeatImportDataRecordPO snmpRepeatImportDataRecordPO = rpManageImportDataRecordServer.getById(recordId);
            if (Objects.isNull(snmpRepeatImportDataRecordPO)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }
            VExcel excelPojo = JSON.parseObject(snmpRepeatImportDataRecordPO.getContent(), VExcel.class);
            return snmpRepeatService.excelUpdates(excelPojo.getExcleList(), orgId);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcelSave,error={}", e.getMessage());

        } catch (Exception e) {
            result.setCode(MessageEnum.SYS_ERROR.code());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            logger.info("repeat-readExcelSave,error={}", e.getMessage());
            e.printStackTrace();

        }
        return result;
    }


    /**
     * excel数据导出
     *
     * @param ids
     * @return
     */
    @PostMapping("/excelExport")
    public void excelExport(HttpServletRequest request, HttpServletResponse response,
                            String ids) throws IOException {


        SnmpRepeatQuery snmpRepeatQuery = new SnmpRepeatQuery();
        if (StringUtils.isNotBlank(ids)) {
            snmpRepeatQuery.setTaskIds(ListUtils.StringToList(ids));
        }
        excelExportAll(request, response, snmpRepeatQuery);
    }

    /**
     * 重复excel数据导出
     *
     * @param recordId
     * @return
     */
    @PostMapping("/rpmangerExcelExport")
    public void repeatExcelExport(HttpServletRequest request, HttpServletResponse response,
                                  Integer recordId) throws Exception {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(MessageEnum.LOGIN_NO.lable());
            }

            SnmpRepeatImportDataRecordPO snmpRepeatImportDataRecordPO = rpManageImportDataRecordServer.getById(recordId);
            if (Objects.isNull(snmpRepeatImportDataRecordPO)) {
                throw new ParamException(MessageEnum.PARAMETER_ERROR.lable());
            }

            JSONObject jsonObject = JSON.parseObject(snmpRepeatImportDataRecordPO.getContent());
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            List<List<Object>> repeatVoList = excelPojo.getRepeatVoList();
            boolean useLongTemplate = repeatVoList != null && !repeatVoList.isEmpty()
                    && repeatVoList.stream().anyMatch(list -> list != null && list.size() > 11);
            List<String> titleList = useLongTemplate
                    ? new ArrayList<>(snmpRepeatService.getCreateTitleList())
                    : new ArrayList<>(snmpRepeatService.getTitleList());
            List<List<Object>> exportList = new ArrayList<>();
            for (List<Object> list : repeatVoList) {
                if (list == null) {
                    continue;
                }
                if (list.size() > titleList.size()) {
                    list.remove(list.size() - 1);
                }
                exportList.add(list);
            }

            excelFile(response, titleList, exportList, snmpRepeatService.getTemplatePath());
        } catch (Exception e) {
            logger.error("repeat-repeatExcelExport,error:{}", e.getMessage());
        }

    }

    /**
     * 导出全部excel数据
     *
     * @param repeatQuery
     * @return
     */
    @PostMapping("/excelExportAll")
    public void excelExportAll(HttpServletRequest request, HttpServletResponse response,
                               SnmpRepeatQuery repeatQuery) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            throw new ParamException(MessageEnum.LOGIN_NO.lable());
        }

        Integer creatorId = null;
        List<Integer> orgIds = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
                creatorId = user.getId();
            }
        }

        long start = System.currentTimeMillis();
        repeatQuery.setPageSize(100000);
        Map<String, Object> resMapList = snmpRepeatService.getRepeatListTemp(repeatQuery, orgIds, creatorId, 1, 1000000);
        logger.info("查询列表数据;{}", System.currentTimeMillis() - start);
        if(CollectionUtils.isEmpty(resMapList)){
            resMapList = new LinkedHashMap<>();
        }
        List<Map<String, Object>> mapList = (List<Map<String, Object>>) resMapList.getOrDefault("records" ,Lists.newArrayList());
//        List<Map<String, Object>> mapList = castList(resMapList.get("records"), Map.class);
        if(CollectionUtils.isEmpty(mapList)){
            mapList = new LinkedList<>();
        }
        List<List<Object>> excleList = new LinkedList<>();


        start = System.currentTimeMillis();
        String started = localeMessage.getMessage("rpManger.Started");
        String paused = localeMessage.getMessage("rpManger.Paused");
        String deleting = localeMessage.getMessage("probeTask.deleting");
        String normal = localeMessage.getMessage("backup.normal");
        String deterioration = localeMessage.getMessage("alarmList.Deterioration");
        String interrupt = localeMessage.getMessage("alarmList.interrupt");
        String unknown = localeMessage.getMessage("probeTask.unknown");

        mapList.parallelStream().map(map -> {
            List<Object> list = new LinkedList<>();
            list.add(map.getOrDefault("taskCode", ""));
            list.add(map.getOrDefault("repeatName", ""));
            list.add(map.getOrDefault("orgName", ""));
            list.add(map.getOrDefault("groupName", ""));
            list.add(map.getOrDefault("srcIp", ""));
            list.add(map.getOrDefault("srcName", ""));
            list.add(map.getOrDefault("devIp", ""));
            list.add(map.getOrDefault("devName", ""));
            list.add(map.getOrDefault("devPort", ""));
            list.add(map.getOrDefault("destIp", ""));
            list.add(map.getOrDefault("destName", ""));
            list.add(map.getOrDefault("peerIp", ""));
            list.add(map.getOrDefault("peerName", ""));
            list.add(map.getOrDefault("peerPort", ""));

            Object status = map.getOrDefault("status", "");
            if (null != status) {
                if ("1".equals(String.valueOf(status))) {
                    list.add(started);
                } else if ("2".equals(String.valueOf(status))) {
                    list.add(paused);
                } else {
                    list.add(deleting);
                }
            } else {
                list.add("");
            }
            // 检测状态
            Integer runState = MapUtil.getInt(map, "runState", 4);
            if (runState != null) {
                list.add(runState == 1 ? normal :
                        (runState == 2 ? deterioration :
                                runState == 3 ? interrupt :
                                        unknown));
            } else {
                list.add(unknown);
            }
            return list;
        }).collect(Collectors.toList())
                .forEach(excleList::add);

        logger.info("组装数据;{}", System.currentTimeMillis() - start);
        try {
            start = System.currentTimeMillis();
            List<String> titleList = snmpRepeatService.getCreateTitleList();
            logger.info("得到 Excel 标题行 数据;{}", System.currentTimeMillis() - start);
            start = System.currentTimeMillis();
            excelFile(response, titleList, excleList, "fileTemplate/template.xlsx");
            logger.info("写入 Excel数据;{}", System.currentTimeMillis() - start);

        } catch (Exception e) {
            logger.error("repeat-excelExportAll,error=>", e);
        }

    }


    /**
     * 模板文件下载
     *
     * @return
     */
    @PostMapping("/download")


    public void download(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            throw new ParamException(MessageEnum.LOGIN_NO.lable());
        }

        // "fileTemplate/snmpRepeat.xlsx"
        excelFile(response, null, new ArrayList<>(), snmpRepeatService.getTemplatePath());

    }


    /**
     * 唯一验证
     *
     * @param repeatPojo
     * @return
     */
    @PostMapping("/verify")


    public Result<SnmpRepeat> verify(HttpServletRequest request, SnmpRepeatQuery repeatPojo) {

        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }


            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }

            // 本端地址IP缩写ipv6
            if (StringUtils.isNotBlank(repeatPojo.getSrcIp())) {
                repeatPojo.setSrcIp(IpVerify.getShortIPv6(repeatPojo.getSrcIp()));
            }
            // 对端地址IP缩写ipv6
            if (StringUtils.isNotBlank(repeatPojo.getDestIp())) {
                repeatPojo.setDestIp(IpVerify.getShortIPv6(repeatPojo.getDestIp()));
            }
            // 对端设备IP缩写ipv6
            if (StringUtils.isNotBlank(repeatPojo.getDevIp())) {
                repeatPojo.setDevIp(IpVerify.getShortIPv6(repeatPojo.getDevIp()));
            }

            List<SnmpRepeat> list = snmpRepeatService.verify(repeatPojo, orgIds, creatorId, user.getOrgId());
            result.setData(list);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-verify,error={}", e.getMessage());

        } catch (Exception e) {
            result.setCode(MessageEnum.SYS_ERROR.code());
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            logger.info("repeat-verify,error={}", e.getMessage());
        }
        return result;
    }


    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        OutputStream os = null;
        InputStream is = null;
        try {
            os = response.getOutputStream();
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
            File file = null;
            try {
                file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
            } catch (Exception e) {
                logger.error("GetResource[ClassPathResource] specialData.xlsx  Error={}", e.getMessage());
            }
            if (file == null) {
                String path = System.getProperty("user.dir") + File.separator + filename;
                file = new File(path);
            }
            is = new FileInputStream(file);
            Workbook book = new XSSFWorkbook(is);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
            book.close();
            os.flush();
            os.close();
        } catch (Exception e) {
            logger.error("excelFile error:", e);
        } finally {
            if (os != null) {
                os.close();
            }
            if (is != null) {
                is.close();
            }
        }
    }


    private void checkRepeat(VExcel excelPojo, Map<String, List<Object>> excleMap, List<Integer> orgIds, Integer creatorId, Integer orgId) {

        List<SnmpRepeatImportDataVerify> repeatVoList = snmpRepeatService.verify(orgIds, creatorId, orgId);
        List<List<Object>> excleList = new LinkedList<>();
        for (SnmpRepeatImportDataVerify sd : repeatVoList) {

            // 简写判重复
            if (StringUtils.isNotBlank(sd.getSrcIp())) {
                sd.setSrcIp(IpVerify.getShortIPv6(sd.getSrcIp()));
            }
            if (StringUtils.isNotBlank(sd.getDestIp())) {
                sd.setDestIp(IpVerify.getShortIPv6(sd.getDestIp()));
            }
            if (StringUtils.isNotBlank(sd.getDevIp())) {
                sd.setDevIp(IpVerify.getShortIPv6(sd.getDevIp()));
            }
            if (StringUtils.isNotBlank(sd.getPeerIp())) {
                sd.setPeerIp(IpVerify.getShortIPv6(sd.getPeerIp()));
            }
            // 地址IP缩写ipv6
            String key = sd.getSrcIp() + sd.getDestIp() + sd.getDevIp();
            List<Object> objects = excleMap.get(key);
            if (objects != null) {
                objects.add(sd.getId());
                excleList.add(objects);
                excleMap.remove(key, objects);
                excelPojo.getExcleList().remove(objects);
            }
        }

        for (List<Object> list : excelPojo.getExcleList()) {
            list.add(localeMessage.getMessage("backup.DataDoesNotExist"));
        }

        excelPojo.getRepeatVoList().addAll(excelPojo.getExcleList());
        excelPojo.setExcleList(excleList);
    }

    /**
     * 告警批量修改
     *
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/updateAlarmConfig")
//

    public Result<?> updateAlarmConfig(HttpServletRequest request, SnmpRepeatQuery snmpRepeatQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result result = this.alarmConfigCheck(snmpRepeatQuery);
            if (result != null) {
                return result;
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            Integer flag = snmpRepeatService.updateAlarmConfig(snmpRepeatQuery, orgIds, creatorId);
            if (flag == 0) {
                return new Result(MessageEnum.INVALID_DATA);
            }
            LogContent data = new LogContent();
            if (snmpRepeatQuery.getId() != null) {
                data.setId(String.valueOf(snmpRepeatQuery.getId()));
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getId()));
            } else {
                data.setId(snmpRepeatQuery.getIds());
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getIds()));
            }
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("repeat-updateAlarmConfig,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result(MessageEnum.FAIL);
    }

    private Result alarmConfigCheck(SnmpRepeatQuery snmpRepeat) {
        if (snmpRepeat.getIds() == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("messageTemplate.PETCDI"));
        }
        if (Objects.isNull(snmpRepeat.getBeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PEAIGT"));
        } else if (BaseConstant.FIGURE_0 > snmpRepeat.getBeThrValue() || snmpRepeat.getBeThrValue() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TIGTOAIO0"));
        }
        if (Objects.isNull(snmpRepeat.getDeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETDDGT"));
        } else if (BaseConstant.FIGURE_0 > snmpRepeat.getDeThrValue() || snmpRepeat.getDeThrValue() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.TDDGTOAIO0"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeThrValue())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (BaseConstant.FIGURE_1 > snmpRepeat.getLrDeThrValue() || snmpRepeat.getLrDeThrValue() > BaseConstant.FIGURE_100) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TPLDGTIOATE1"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeContinueNum())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (BaseConstant.FIGURE_1 > snmpRepeat.getLrDeContinueNum() || snmpRepeat.getLrDeContinueNum() > BaseConstant.FIGURE_1000) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.O1IAFTPLADGT"));
        }
        if (Objects.isNull(snmpRepeat.getLrDeReachPer())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PETPLDGT"));
        } else if (BaseConstant.FIGURE_1 > snmpRepeat.getLrDeReachPer() || snmpRepeat.getLrDeReachPer() > BaseConstant.FIGURE_100) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("probeTask.TPLDGTIOATE1"));
        }

        return null;
    }

    /**
     * 屏蔽中继信息
     *
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/updateRepeatHide")
//

    public Result<?> updateRepeatHide(HttpServletRequest request, SnmpRepeatQuery snmpRepeatQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isBlank(snmpRepeatQuery.getIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("rpManger.PleaseEnterCorrect"));
            }

            if (snmpRepeatQuery.getHideFlag() == null || !(snmpRepeatQuery.getHideFlag() == 0 || snmpRepeatQuery.getHideFlag() == 1)) {
                return new Result<>(MessageEnum.FAIL);
            }

            String error = sqlOrHtmlFilter(snmpRepeatQuery.getIds(), "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            //验证lisence
            if (snmpRepeatQuery.getHideFlag() == 0) {
                Result<?> resultLisence = snmpRepeatService.lisenceCheck();
                if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
                    return resultLisence;
                }
                String ids = snmpRepeatService.setLisenceLimit(snmpRepeatQuery.getIds(), resultLisence.getData());
                snmpRepeatQuery.setIds(ids);
            }

            if (snmpRepeatQuery.getHideFlag() == 1) {
                String ids = snmpRepeatQuery.getIds();
                if (StringUtils.isNotBlank(ids)) {
                    List<Integer> idAll = ListUtils.StringToList(ids);
                    int count = snmpRepeatService.selectSpecialDataAllByRepeatIds(idAll);
                    if (count > 0) {
                        // 当前中继有专线关联，不能直接屏蔽
                        return new Result(MessageEnum.FAIL, localeMessage.getMessage("rpManger.ShieldedDedicatedLine"));
                    }
                }
            }

            Integer flag = snmpRepeatService.updateRepeatHide(snmpRepeatQuery.getIds(), snmpRepeatQuery.getHideFlag());
            //fix bug 2110 【专线管理】【专线资料管理】专线已关联中继，对中继已屏蔽后，此专线应与该中继取消关联状态。
            //此时专线应该取消与中继的绑定

            if (flag == 0) {
                return new Result(MessageEnum.INVALID_DATA);
            }
            //如果开始屏蔽操作,此时专线应该取消与中继的绑定,并且判断是否存在拨测，如果也绑定了拨测，应该将biz_link_id设置为该拨测的link_id
            if (snmpRepeatQuery.getHideFlag() == 1) {
                snmpRepeatService.removeBindWithSpecial(request, snmpRepeatQuery.getIds());
            }
            LogContent data = new LogContent();
            if (snmpRepeatQuery.getId() != null) {
                data.setId(String.valueOf(snmpRepeatQuery.getId()));
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getId()));
            } else {
                data.setId(snmpRepeatQuery.getIds());
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getIds()));
            }
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("repeat-hideRepeat,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 解除屏蔽中继信息
     *
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/relieveRepeatHide")
//

    public Result<?> relieveRepeatHide(HttpServletRequest request, SnmpRepeatQuery snmpRepeatQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (snmpRepeatQuery.getIds() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }

            if (snmpRepeatQuery.getHideFlag() == null || !(snmpRepeatQuery.getHideFlag() == 0 || snmpRepeatQuery.getHideFlag() == 1)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }

            String error = sqlOrHtmlFilter(snmpRepeatQuery.getIds(), "id");
            if (StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            //验证lisence
            if (snmpRepeatQuery.getHideFlag() == 0) {
                Result<?> resultLisence = snmpRepeatService.lisenceCheck();
                if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
                    return resultLisence;
                }
                String ids = snmpRepeatService.setLisenceLimit(snmpRepeatQuery.getIds(), resultLisence.getData());
                snmpRepeatQuery.setIds(ids);
            }

            if (snmpRepeatQuery.getHideFlag() == 1) {
                String ids = snmpRepeatQuery.getIds();
                if (StringUtils.isNotBlank(ids)) {
                    List<Integer> idAll = ListUtils.StringToList(ids);
                    int count = snmpRepeatService.selectSpecialDataAllByRepeatIds(idAll);
                    if (count > 0) {
                        // 当前中继有专线关联，不能直接屏蔽
                        return new Result(MessageEnum.FAIL, localeMessage.getMessage("rpManger.ShieldedDedicatedLine"));
                    }
                }
            }

            Integer flag = snmpRepeatService.updateRepeatHide(snmpRepeatQuery.getIds(), snmpRepeatQuery.getHideFlag());
            //fix bug 2110 【专线管理】【专线资料管理】专线已关联中继，对中继已屏蔽后，此专线应与该中继取消关联状态。
            //此时专线应该取消与中继的绑定

            if (flag == 0) {
                return new Result(MessageEnum.INVALID_DATA);
            }
            //如果开始屏蔽操作,此时专线应该取消与中继的绑定,并且判断是否存在拨测，如果也绑定了拨测，应该将biz_link_id设置为该拨测的link_id
            if (snmpRepeatQuery.getHideFlag() == 1) {
                snmpRepeatService.removeBindWithSpecial(request, snmpRepeatQuery.getIds());
            }
            LogContent data = new LogContent();
            if (snmpRepeatQuery.getId() != null) {
                data.setId(String.valueOf(snmpRepeatQuery.getId()));
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getId()));
            } else {
                data.setId(snmpRepeatQuery.getIds());
                data.setName(sysAuditLogQueryService.queryNameByIdsArr("snmp_repeat", "repeat_name", "id", snmpRepeatQuery.getIds()));
            }
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("repeat-hideRepeat,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 获取屏蔽中继列表
     *
     * @param snmpRepeatQuery
     * @return
     */
    @PostMapping("/getHideRepeatList")
//

    public Result<?> getHideRepeatList(HttpServletRequest request, SnmpRepeatQuery snmpRepeatQuery) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<Map<String, Object>> list = snmpRepeatService.getHideRepeatList(snmpRepeatQuery, orgIds, creatorId);
            return new Result(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), snmpRepeatQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("repeat-getHideRepeatList,error={}", e.getMessage());
            e.printStackTrace();
        }
        return new Result(MessageEnum.FAIL);
    }

    /**
     * 根据id获取中继信息
     *
     * @param id
     * @return
     */
    @PostMapping("/getSnmpRepeatById")
//

    public Result<?> getSnmpRepeatById(HttpServletRequest request, Integer id) {
        try {
            User user = Context.getCurrentUser(request);
            if (Objects.isNull(user)) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (Objects.isNull(user.getOrgId())) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (Objects.isNull(id) || id < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }

            SnmpRepeat snmpRepeat = snmpRepeatService.getSnmpRepeatById(id);
            return new Result(MessageEnum.SUCCESS, snmpRepeat);
        } catch (Exception e) {
            logger.error("repeat-getSnmpRepeatById,error={}", e.getMessage());
        }
        return new Result(MessageEnum.FAIL);
    }


    /**
     * 根据id获取中继信息
     *
     * @param id
     * @return
     */
    @PostMapping("/getSnmpDeviceList")
    public Result<?> getSnmpDeviceList(HttpServletRequest request,Integer id) {
        try {
            User user = Context.getCurrentUser(request);
            if (Objects.isNull(user)) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<Device> data = snmpRepeatService.getSnmpDeviceList(orgIds , id);
            return new Result(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            logger.error("repeat-getSnmpDeviceList,error=>", e);
        }
        return new Result(MessageEnum.FAIL);
    }



    /**
     * object转list
     *
     * @param <T>
     * @param obj
     * @param clazz
     * @return
     */
    public static <T> List<T> castList(Object obj, Class<Map> clazz) {
        List<T> result = new ArrayList<T>();
        if (obj instanceof List<?>) {
            for (Object o : (List<?>) obj) {
                result.add((T) clazz.cast(o));
            }
            return result;
        }
        return null;
    }

}
