package com.wdkj.plugs.specialdata.web;

import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.*;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceFactory;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.specialdata.service.ISpecialDataImportDataRecordServer;
import com.wdkj.plugs.specialdata.service.ISpecialDataImportTemplateService;
import com.wdkj.plugs.specialdata.service.ISpecialDataService;
import com.wdkj.plugs.specialdata.service.ISpecialImportDataRecordServer;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.ParamVerifyUtils;
import com.wdkj.plugs.utils.enu.EquipmentRelatEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.OperatorsEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
/*import io.swagger.annotations.Api;
import io.swagger.annotations.ApiImplicitParam;
import io.swagger.annotations.ApiImplicitParams;
import io.swagger.annotations.ApiOperation;*/
import com.wdkj.plugs.utils.language.LanguageUnits;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.math.BigDecimal;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @作者: liupan
 * @创建时间: 2021/3/17<br>
 */
@RestController
@RequestMapping(value = "/link")

public class SpecialDataController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(SpecialDataController.class);
    @Autowired
    private ISpecialDataService specialDataService;

    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Autowired
    private AreaService areaService;

    @Autowired
    private InternationalizationControlService internationalizationControlService;

    @Resource
    private ISpecialDataImportTemplateService specialDataImportTemplateService;
    @Resource
    private ILanguageConfigService languageConfigService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private ISpecialDataImportDataRecordServer specialDataImportDataRecordServer;

    @Autowired
    ISpecialImportDataRecordServer specialImportDataRecordServer;


    /**
     * 获得专线管理列表
     *
     * @param specialDataQuery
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
            List<SpecialData> list = specialDataService.data(user);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query SpecialData List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获得专线管理列表
     *
     * @param pageNo
     * @param pageSize
     * @param specialDataQuery
     * @param request
     * @return
     */
    @PostMapping("/list")


    public Result<?> list(Integer pageNo, Integer pageSize,
                          SpecialDataQuery specialDataQuery
            , HttpServletRequest request) {
        try {

            if (pageNo == null) {
                pageNo = 1;
            }
            if (pageSize == null) {
                pageSize = 10;
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            PageList<SpecialData> list = specialDataService.listTemp(user, specialDataQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, list, pageSize));
        } catch (Exception e) {
            logger.error("Query SpecialData List Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/add")
    public Result<?> save(@Valid SpecialData specialData, HttpServletRequest request, BindingResult result) throws ServiceException {
        // 赋值属性值
        specialData.copyAttributeToShow();
        ParamVerifyUtils.verifyParams(result);
        try {
            check(specialData);
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // A端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevAIp())) {
                specialData.setDevAIp(IpVerify.getShortIPv6(specialData.getDevAIp()));
            }
            // z端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevZIp())) {
                specialData.setDevZIp(IpVerify.getShortIPv6(specialData.getDevZIp()));
            }
            // A端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialAIp())) {
                specialData.setSpecialAIp(IpVerify.getShortIPv6(specialData.getSpecialAIp()));
            }
            // Z端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialZIp())) {
                specialData.setSpecialZIp(IpVerify.getShortIPv6(specialData.getSpecialZIp()));
            }
            if (!internationalizationControlService.isShieldAreas()) {
                specialData.setAddAreasState(true);
                areaService.checkAreas(specialData.getProvinceA(), specialData.getCityA(), specialData.getAreaA());
                areaService.checkAreas(specialData.getProvinceZ(), specialData.getCityZ(), specialData.getAreaZ());
            }
            //			查看机构是否存在
            if (specialData.getOrgId() != null) {
                Integer org = specialDataService.getOrgByorgId(specialData.getOrgId());
                if (org == 0) {
                    return new Result<>(MessageEnum.FAIL.code(), MessageEnum.ORG_NOT_EXIST.lable());
                }
                List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(specialData.getOrgId(), user);
                // 验证分组
                checkGroup(specialData,orgIds);
            }
            // 先判断a+z是否与已有a+z或z+a重复，不重复允许添加，若重复提示：系统已存在互联IP相同的专线，请填写设备ip。
            // 保存时判断A+a+z与已有A+a+z或Z+z+a是否重复
            List<SpecialData> list = specialDataService.getSpecialData(specialData.getSpecialZIp());
            HashMap<String, SpecialData> map = new HashMap<>(16);
            for (SpecialData data : list) {
                String specialAIp = data.getSpecialAIp();
                String specialZIp = data.getSpecialZIp();
                String devAIp = data.getDevAIp();
                String devZIp = data.getDevZIp();
                Integer orgId = data.getOrgId();
                map.put(specialAIp + "_" + specialZIp + "_" + orgId, data);
                map.put(specialZIp + "_" + specialAIp + "_" + orgId, data);
                if (StringUtils.isNotBlank(devAIp)) {
                    map.put(devAIp + "_" + specialAIp + "_" + specialZIp + "_" + orgId, data);
                }
                if (StringUtils.isNotBlank(devZIp)) {
                    map.put(devZIp + "_" + specialZIp + "_" + specialAIp + "_" + orgId, data);
                }
            }
            String specialAIp = specialData.getSpecialAIp();
            String specialZIp = specialData.getSpecialZIp();
            String devAIp = specialData.getDevAIp();
            String devZIp = specialData.getDevZIp();
            Integer orgId = specialData.getOrgId();
            if (map.containsKey(specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId) || map.containsKey(specialZIp + UNDERLINE + specialAIp + UNDERLINE + orgId)) {
                if (StringUtils.isBlank(devAIp)) {
                    if (StringUtils.isBlank(devZIp)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAADLWTSIIITSPFITDI"));
                    } else {
                        //Z+z+a
                        if (map.containsKey(devZIp + UNDERLINE + specialZIp + UNDERLINE + specialAIp + UNDERLINE + orgId)) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLAEITS"));
                        }
                    }
                } else {
                    //A+a+z
                    if (map.containsKey(devAIp + UNDERLINE + specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLAEITS"));
                    }
                }
            }
            //根据专线的主备关系关联专线编号逻辑，2021-11-09
            //1：创建专线主备关系为主用时：那么只能关联为无用专线的编号，关联的专线改为备用
            //2：创建专线主备关系为备用时：那么只能关联为无用专线的编号，关联的专线改为主用
            //3：创建专线主备关系为负载均衡时：那么只能关联为无用专线的编号，关联的专线为负载均衡
            //4：创建专线主备关系为无时：那么关联的编号填充自己的编号
            //equipmentRelat=1：主用2：备用3：负载均衡 4：无
//            校验专线编号 要么不输入 不要只能12
            if (StringUtils.isNotEmpty(specialData.getSpecialNum()) && specialData.getSpecialNum().length() > FIGURE_30) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.O3CAAFTDLN"));
            }
//           校验专线编号是否存在
            if (StringUtils.isNotBlank(specialData.getSpecialNum())) {
                List<SpecialData> bySpecialNum = specialDataService.getBySpecialNum(specialData.getSpecialNum());
                if (bySpecialNum.size() != 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLNAE"));
                }
            }
            SpecialData reserveSpecial = null;
//            主备关系不等于无时
            if (specialData.getEquipmentRelat() != FIGURE_4) {
                if (StringUtils.isNotEmpty(specialData.getReserveSpecialNum())) {
                    List<SpecialData> reserveSpecialList = specialDataService.getBySpecialNum(specialData.getReserveSpecialNum());
                    if (reserveSpecialList.size() == 0) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.PETCALN"));
                    }
                    reserveSpecial = reserveSpecialList.get(0);
                    if (StringUtils.isNotEmpty(specialData.getSpecialNum()) && specialData.getReserveSpecialNum().equals(specialData.getSpecialNum())) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.CAIODLN"));
                    }
                    if (reserveSpecial.getEquipmentRelat() != FIGURE_4) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TMROTDLAWTDLNMBNTBA"));
                    }
                    if (specialData.getEquipmentRelat() == FIGURE_1) {
                        reserveSpecial.setEquipmentRelat(2);//备用
                    } else if (specialData.getEquipmentRelat() == FIGURE_2) {
                        reserveSpecial.setEquipmentRelat(1);//主用
                    } else if (specialData.getEquipmentRelat() == FIGURE_3) {
                        reserveSpecial.setEquipmentRelat(3);//负载均衡
                    }
                } else {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.PETCALN"));
                }
            }
            logger.info("save specdata userId=" + user.getId());
            specialData.setCreatorId(user.getId());
            specialDataService.save(specialData, reserveSpecial);
            LogContent data = new LogContent();
            data.setId(specialData.getId() != null ? String.valueOf(specialData.getId()) : "");
            data.setName(specialData.getName());
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save specialData Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    private void check(SpecialData specialData) {
        if (Objects.nonNull(specialData.getFlowDeviceId()) ||
                Objects.nonNull(specialData.getFlowInterfaceId()) ||
                Objects.nonNull(specialData.getMatchingType())) {
            if (Objects.isNull(specialData.getFlowDeviceId())) {
                throw new RuntimeException(localeMessage.getMessage("SpecialData.deviceNotNull"));
            }

            if (Objects.isNull(specialData.getFlowInterfaceId())) {
                throw new RuntimeException(localeMessage.getMessage("SpecialData.deviceIpNotNull"));
            }

            if (Objects.isNull(specialData.getMatchingType())) {
                throw new RuntimeException(localeMessage.getMessage("SpecialData.deviceValNotNull"));
            }
        }
    }

    private void specialFlowCheck(SpecialData specialData) {
        if (Objects.isNull(specialData.getFlowDeviceId()) &&
                Objects.isNull(specialData.getFlowInterfaceId()) &&
                Objects.isNull(specialData.getMatchingType())) {
            // 判断之前是否存在的专线拥塞的告警
            Integer alarmCount = specialDataService.querySpecialAlarm(specialData.getId());
            if (alarmCount > 0) {
                // 已经产生的告警，不能清空专线的流量匹配
                throw new RuntimeException(localeMessage.getMessage("SpecialData.deviceClearInfoError"));
            }
        }
    }

    private void checkGroup(SpecialData specialData, List<Integer> orgIds) {

        if (!CollectionUtils.isEmpty(specialData.getGroupIds())) {
            List<Group> groups = specialDataService.selectGroupByOrgIds(orgIds);
            if (CollectionUtils.isEmpty(groups)) {
                throw new RuntimeException(localeMessage.getMessage("specialdata.GROUP.ERROR"));
            }
            List<Integer> groupIds = specialData.getGroupIds();
            for (Integer groupId : groupIds) {
                Group group = groups.stream().filter(g -> groupId.equals(g.getId())).findAny().orElse(null);
                if (group == null) {
                    throw new RuntimeException(localeMessage.getMessage("specialdata.GROUP.ERROR"));
                }
            }
        }
    }


    @PostMapping("/update")
    public Result<?> update(@Valid SpecialData specialData, HttpServletRequest request, BindingResult result) throws ServiceException {
        // 赋值属性值
        specialData.copyAttributeToShow();
        ParamVerifyUtils.verifyParams(result);
        try {
            check(specialData);
            specialFlowCheck(specialData);
            // A端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevAIp())) {
                specialData.setDevAIp(IpVerify.getShortIPv6(specialData.getDevAIp()));
            }
            // z端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevZIp())) {
                specialData.setDevZIp(IpVerify.getShortIPv6(specialData.getDevZIp()));
            }
            // A端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialAIp())) {
                specialData.setSpecialAIp(IpVerify.getShortIPv6(specialData.getSpecialAIp()));
            }
            // Z端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialZIp())) {
                specialData.setSpecialZIp(IpVerify.getShortIPv6(specialData.getSpecialZIp()));
            }
            if (!internationalizationControlService.isShieldAreas()) {
                areaService.checkAreas(specialData.getProvinceA(), specialData.getCityA(), specialData.getAreaA());
                areaService.checkAreas(specialData.getProvinceZ(), specialData.getCityZ(), specialData.getAreaZ());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            SpecialData bean = specialDataService.getById(specialData.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TDLDHBDATDF"));
            }
            //需求变更，禅道bug编号：2352
            //A端互联IP、A端设备ip、Z端设备ip在修改的时候，判断专线是否有事件持续，有则不允许修改
            int type = 0;
            if (!StringUtils.defaultIfBlank(bean.getSpecialAIp(), "").equals(StringUtils.defaultIfBlank(specialData.getSpecialAIp(), ""))
                    || !StringUtils.defaultIfBlank(bean.getDevAIp(), "").equals(StringUtils.defaultIfBlank(specialData.getDevAIp(), ""))
                    || !StringUtils.defaultIfBlank(bean.getDevZIp(), "").equals(StringUtils.defaultIfBlank(specialData.getDevZIp(), ""))
            ) {
                List<Integer> eventIds = specialDataService.getSpecialEvent(specialData.getId());
                if (eventIds != null && eventIds.size() > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTDLATAIIADIAZDICBM"));
                }
                type = 1;
            }

            if (StringUtils.isAllBlank(specialData.getSpecialZIp())) {
                logger.error("specialZip:" + specialData.getSpecialZIp());
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //查看机构是否存在
            if (specialData.getOrgId() != null) {
                Integer org = specialDataService.getOrgByorgId(specialData.getOrgId());
                if (org == 0) {
                    return new Result<>(MessageEnum.FAIL, MessageEnum.ORG_NOT_EXIST.lable());
                }
                List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(specialData.getOrgId(), user);
                // 验证分组
                checkGroup(specialData, orgIds);
            }
            // 校验专线标号
            if (StringUtils.isNotEmpty(specialData.getSpecialNum()) && specialData.getSpecialNum().length() > FIGURE_30) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.O3CAAFTDLN"));
            }
            if (StringUtils.isNotBlank(specialData.getSpecialNum())) {
                // 校验专线编号是否重复
                List<SpecialData> bySpecialNum = specialDataService.getBySpecialNum(specialData.getSpecialNum());
                if (bySpecialNum.size() != 0) {
                    for (SpecialData s : bySpecialNum) {
                        if (!s.getId().equals(specialData.getId())) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLNAE"));
                        }
                    }
                }
            }

            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(specialData.getModifySnmpCode())) {
                // 查看专线是否有事件
                int eventId = specialDataService.querySpecialUnrecoveredEvent(specialData.getId());
                if (eventId > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTCDLOTTTWIISASINA"));
                }
                String[] split = specialData.getModifySnmpCode().split("->");
                if (split.length == FIGURE_2) {
                    Integer id = specialDataService.getSnmpEventId(split[0]);
                    if (id != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTCDLOTTTWIISASINA"));
                    } else {
                        id = specialDataService.getSnmpEventId(split[1]);
                        if (id != null) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTCDLOTTTWIISASINA"));
                        }
                    }
                    if (!split[0].equals(split[1])) {
                        SpecialDataSwitchover switchover = new SpecialDataSwitchover();
                        switchover.setSwitchoverTime(new Date());
                        switchover.setSwitchoverText(specialData.getModifySnmpCode());
                        switchover.setType(1);
                        switchover.setSpecialDataId(specialData.getId());
                        specialDataService.saveSwitchover(switchover);
                    }
                }
            } else {
                if (StringUtils.isNotBlank(specialData.getSnmpRepeatCode()) && !Objects.equals(bean.getSnmpRepeatCode(), specialData.getSnmpRepeatCode())) {
                    // 查看专线是否有事件
                    int eventId = specialDataService.querySpecialUnrecoveredEvent(specialData.getId());
                    if (eventId > 0) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTCDLOTTTWIISASINA"));
                    }
                    // 判断当前选择的中继是否有事件
                    Integer id = specialDataService.getSnmpEventId(specialData.getSnmpRepeatCode());
                    if (id != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAOEOTCDLOTTTWIISASINA"));
                    }
                }
            }
            if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(specialData.getModifyDialCode())) {
                // 查看专线是否有事件
                int eventId = specialDataService.querySpecialUnrecoveredEvent(specialData.getId());
                if (eventId > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TCDLOTTBSTHOEASINA"));
                }
                String[] split = specialData.getModifyDialCode().split("->");
                if (split.length == FIGURE_2) {
                    Integer id = specialDataService.getProbeEventId(split[0]);
                    if (id != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TCDLOTTBSTHOEASINA"));
                    } else {
                        id = specialDataService.getProbeEventId(split[1]);
                        if (id != null) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TCDLOTTBSTHOEASINA"));
                        }
                    }
                    if (!split[0].equals(split[1])) {
                        SpecialDataSwitchover switchover = new SpecialDataSwitchover();
                        switchover.setSwitchoverTime(new Date());
                        switchover.setSwitchoverText(specialData.getModifyDialCode());
                        switchover.setType(0);
                        switchover.setSpecialDataId(specialData.getId());
                        specialDataService.saveSwitchover(switchover);
                    }
                }
            } else {
                if (StringUtils.isNotBlank(specialData.getDisplayId()) &&
                        !Objects.equals(bean.getDisplayId(), specialData.getDisplayId())) {
                    // 查看专线是否有事件
                    int eventId = specialDataService.querySpecialUnrecoveredEvent(specialData.getId());
                    if (eventId > 0) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TCDLOTTBSTHOEASINA"));
                    }
                    // 判断当前选择任务是否有事件
                    Integer id = specialDataService.getProbeEventId(specialData.getDisplayId());
                    if (id != null) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TCDLOTTBSTHOEASINA"));
                    }
                }
            }
            // 先判断a+z是否与已有a+z或z+a重复，不重复允许添加，若重复提示：系统已存在互联IP相同的专线，请填写设备ip。
            // 保存时判断A+a+z与已有A+a+z或Z+z+a是否重复
            List<SpecialData> list = specialDataService.getSpecialData(specialData.getSpecialZIp());
            HashMap<String, SpecialData> map = new HashMap<>(16);
            for (SpecialData data : list) {
                String specialAIp = data.getSpecialAIp();
                String specialZIp = data.getSpecialZIp();
                String devAIp = data.getDevAIp();
                String devZIp = data.getDevZIp();
                Integer orgId = data.getOrgId();
                map.put(specialAIp + "_" + specialZIp + "_" + orgId, data);
                map.put(specialZIp + "_" + specialAIp + "_" + orgId, data);
                if (StringUtils.isNotBlank(devAIp)) {
                    map.put(devAIp + "_" + specialAIp + "_" + specialZIp + "_" + orgId, data);
                }
                if (StringUtils.isNotBlank(devZIp)) {
                    map.put(devZIp + "_" + specialZIp + "_" + specialAIp + "_" + orgId, data);
                }
            }
            String specialAIp = specialData.getSpecialAIp();
            String specialZIp = specialData.getSpecialZIp();
            String devAIp = specialData.getDevAIp();
            String devZIp = specialData.getDevZIp();
            Integer orgId = specialData.getOrgId();
            int id = specialData.getId();
            SpecialData current = specialDataService.getById(id);
            if (map.containsKey(specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId) || map.containsKey(specialZIp + UNDERLINE + specialAIp + UNDERLINE + orgId)) {
                if (StringUtils.isBlank(devAIp)) {
                    if (StringUtils.isBlank(devZIp)) {
                        if (!(current.getSpecialAIp() + UNDERLINE + current.getSpecialZIp() + UNDERLINE + current.getOrgId()).equals(specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId)) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TIAADLWTSIIITSPFITDI"));
                        }

                    } else {
                        //Z+z+a
                        if (map.containsKey(devZIp + UNDERLINE + specialZIp + UNDERLINE + specialAIp + UNDERLINE + orgId)) {
                            if (!(current.getSpecialAIp() + UNDERLINE + current.getSpecialZIp() + UNDERLINE + current.getOrgId()).equals(specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId)) {
                                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLAEITS"));
                            }

                        }
                    }
                } else {
                    //A+a+z
                    if (map.containsKey(devAIp + UNDERLINE + specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId)) {
                        if (!(current.getSpecialAIp() + UNDERLINE + current.getSpecialZIp() + UNDERLINE + current.getOrgId()).equals(specialAIp + UNDERLINE + specialZIp + UNDERLINE + orgId)) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TSDLAEITS"));
                        }
                    }
                }
            }
            //根据专线的主备关系关联专线编号逻辑，2021-11-09
            //1：创建专线主备关系为主用时：那么只能关联为无用专线的编号，关联的专线改为备用
            //2：创建专线主备关系为备用时：那么只能关联为无用专线的编号，关联的专线改为主用
            //3：创建专线主备关系为负载均衡时：那么只能关联为无用专线的编号，关联的专线为负载均衡
            //4：创建专线主备关系为无时：那么关联的编号填充自己的编号
            //equipmentRelat=1：主用2：备用3：负载均衡 4：无
            List<SpecialData> reserveSpecials = new ArrayList<>();
            if (specialData.getEquipmentRelat() != FIGURE_4) {
                if (StringUtils.isNotEmpty(specialData.getReserveSpecialNum())) {
                    List<SpecialData> reserveSpecialList = specialDataService.getBySpecialNum(specialData.getReserveSpecialNum());
                    if (reserveSpecialList.size() == 0) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TADLNDNEPRI"));
                    }
                    /*reserveSpecial = reserveSpecialList.get(0);
                    if (StringUtils.isNotEmpty(specialData.getSpecialNum()) && specialData.getReserveSpecialNum().equals(specialData.getSpecialNum())) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.CAIODLN"));
                    }
                    if (!specialData.getReserveSpecialNum().equals(bean.getReserveSpecialNum()) && reserveSpecial.getEquipmentRelat() != FIGURE_4) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TMROTDLAWTDLNMBNTBA"));
                    }
                    if (specialData.getEquipmentRelat() == FIGURE_1) {
                        reserveSpecial.setEquipmentRelat(2);//备用
                    } else if (specialData.getEquipmentRelat() == FIGURE_2) {
                        reserveSpecial.setEquipmentRelat(1);//主用
                    } else if (specialData.getEquipmentRelat() == FIGURE_3) {
                        reserveSpecial.setEquipmentRelat(3);//负载均衡
                    }*/
                    for (SpecialData reserveSpecial : reserveSpecialList) {
                        if (StringUtils.isNotEmpty(specialData.getSpecialNum()) && specialData.getReserveSpecialNum().equals(specialData.getSpecialNum())) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.CAIODLN"));
                        }
                        if (!specialData.getReserveSpecialNum().equals(bean.getReserveSpecialNum()) && reserveSpecial.getEquipmentRelat() != FIGURE_4) {
                            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.TMROTDLAWTDLNMBNTBA"));
                        }
                        if (specialData.getEquipmentRelat() == FIGURE_1) {
                            reserveSpecial.setEquipmentRelat(2);//备用
                        } else if (specialData.getEquipmentRelat() == FIGURE_2) {
                            reserveSpecial.setEquipmentRelat(1);//主用
                        } else if (specialData.getEquipmentRelat() == FIGURE_3) {
                            reserveSpecial.setEquipmentRelat(3);//负载均衡
                        }
                        reserveSpecials.add(reserveSpecial);
                    }
                } else {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.PETCALN"));
                }
            }
            specialData.setCreatorId(user.getId());
            specialDataService.update(specialData, request, reserveSpecials, bean, type);
            LogContent data = new LogContent();
            data.setId(specialData.getId() != null ? String.valueOf(specialData.getId()) : "");
            data.setName(specialData.getName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update specialData Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    //

    @PostMapping("/updateAllBySnmpCode")
    public Result<?> updateAllBySnmpCode(String codes, HttpServletRequest request) {
        try {
            HttpSession session = request.getSession();
            String tokenId = request.getHeader("tokenId");
            User user = (User) session.getAttribute(tokenId);
            if (StringUtils.isEmpty(codes)) {
                return new Result<>(localeMessage.getMessage("specialdata.PPTRC"));
            }
            List<String> codeList = Arrays.asList(codes.split(","));
            if (!CollectionUtils.isEmpty(codeList)) {
                specialDataService.updateAllBySnmpCode(user, codeList);
            }
            LogContent data = new LogContent();
            data.setCode(codes);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update specialData Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/delete")


    public Result<?> delete(String ids) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("special_data", "name", "id", ids));
            specialDataService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete specialData Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
    }

    @PostMapping("/getTaskNumByspecialZIp")


    public Result<?> getListByspecialZIp(HttpServletRequest request, Integer id, Integer orgId, String specialAIp, String specialZIp) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotBlank(specialZIp)) {
                specialZIp = IpVerify.getShortIPv6(specialZIp);
            }
            if (StringUtils.isNotBlank(specialAIp)) {
                specialAIp = IpVerify.getShortIPv6(specialAIp);
            }
            List<Map<String, Object>> list = specialDataService.getTaskNumByspecialZIp(specialAIp, specialZIp, id, user);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getTaskNumByspecialZIp Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getSnmpTaskNumByIp")


    public Result<?> getSnmpTaskNumByIp(HttpServletRequest request, Integer id, String specialAIp, String specialZIp, String devAIp, String devZIp) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotBlank(specialZIp)) {
                specialZIp = IpVerify.getShortIPv6(specialZIp);
            }
            if (StringUtils.isNotBlank(specialAIp)) {
                specialAIp = IpVerify.getShortIPv6(specialAIp);
            }
            List<Map<String, Object>> list = specialDataService.getSnmpTaskNumByIp(specialAIp, specialZIp, devAIp, devZIp, id, user);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getSnmpTaskNumByIp Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getBySpecialNum")


    public Result<?> getBySpecialNum(String specialNum) {
        try {
            List<SpecialData> list = specialDataService.getBySpecialNum(specialNum);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getBySpecialNum Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getByReserveSpecialNum")


    public Result<?> getByReserveSpecialNum(String reserveSpecialNum) {
        try {
            List<SpecialData> list = specialDataService.getByReserveSpecialNum(reserveSpecialNum);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getByReserveSpecialNum Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getByZIp")


    public Result<?> getByZIp(String specialZIp) {
        try {
            // 设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialZIp)) {
                specialZIp = IpVerify.getShortIPv6(specialZIp);
            }
            List<SnmpRepeat> list = specialDataService.selectListByZip(specialZIp);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getByZIp Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/getSpecialDataById")
    public Result<?> getSpecialDataById(HttpServletRequest request, Integer id) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            SpecialData specialData = specialDataService.getSpecialDataById(id);
            return new Result<>(MessageEnum.SUCCESS, specialData);
        } catch (Exception e) {
            logger.error("getSnmpTaskNumByIp Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/verify")


    public Result<?> verify(SpecialDataQuery specialData) {
        try {
            specialData.copyAttributeShow();
            // A端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevAIp())) {
                specialData.setDevAIp(IpVerify.getShortIPv6(specialData.getDevAIp()));
            }
            // z端设备IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getDevZIp())) {
                specialData.setDevZIp(IpVerify.getShortIPv6(specialData.getDevZIp()));
            }
            // A端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialAIp())) {
                specialData.setSpecialAIp(IpVerify.getShortIPv6(specialData.getSpecialAIp()));
            }
            // Z端互联IP缩写ipv6
            if (StringUtils.isNotBlank(specialData.getSpecialZIp())) {
                specialData.setSpecialZIp(IpVerify.getShortIPv6(specialData.getSpecialZIp()));
            }
            List<SpecialData> list = specialDataService.verify(specialData);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("getByReserveSpecialNum Error=>", e);
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/readExcel")

    public Result<?> readExcel(HttpServletRequest request, HttpServletResponse response,
                               MultipartFile file,
                               String indexs, Integer orgId) throws ServiceException {
        fileFormatCheck("xlsx", file);
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            //解析excel数据
            List<List<Object>> excleList = specialDataService.getExcleList(file);
            if (excleList == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_ERROR.lable());
            }
            //装配自定义Excel数据
            if (indexs != null) {
                excleList = specialDataService.assembleExcleList(indexs, excleList);
            }
            //获取表头
            Set<String> titleIndicators = new HashSet<>(Arrays.asList("序号", "* 序号", "* No.", "No", "No.", "serial number", "* serial number"));
            String firstCell = excleList.get(0).get(0).toString();
            Integer titleIndex = titleIndicators.contains(firstCell) ? 0 : 1;
            List<Object> title = excleList.get(titleIndex);
            /*List<Object> title = excleList.get(0);*/
            //验证模板
            boolean flag = specialDataService.checkTitleList(title);
            if (!flag) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_FAIL.lable());
            }
            //移除表头
            /*excleList.remove(0);*/
            if (titleIndex == 1) {
                excleList.remove(0);
                excleList.remove(0);
            } else {
                excleList.remove(0);
            }
            //补全空数据
            excleList = specialDataService.makeUp(title, excleList);
            //查询组织id
            Map<String, Integer> orgIdMap = specialDataService.getOrgIdMap(user);
            if (CollectionUtils.isEmpty(orgIdMap)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.specialOrgNameNotExist"));
            }
            Map<Integer, List<Group>> orgGroupMap = specialDataService.getOrgGroupMap(orgIdMap,user);
            //检查数据
            VExcel excelPojo = specialDataService.checkdataList(title, excleList, orgIdMap, orgGroupMap);
            //验证省市区
            if (!internationalizationControlService.isShieldAreas()) {
                excelPojo = specialDataService.checkArea(excelPojo);
            }
            // 去重数据
            checkRepeatSpecial(user, excelPojo, orgIdMap);
            // 重新为 excelPojo 赋值，排除掉重复的数据，根据序号判断重复
            List<List<Object>> repeatVoList = excelPojo.getRepeatVoList();
            if (!CollectionUtils.isEmpty(repeatVoList)) {
                List<String> deleteDataKey = new ArrayList<>(50);
                for (List<Object> objects : repeatVoList) {
                    // 序号
                    Object o = objects.get(0);
                    if (o == null || StringUtils.isBlank(o.toString())) {
                        continue;
                    }
                    deleteDataKey.add(o.toString());
                }
                //排序
                repeatVoList = repeatVoList.stream().filter(list -> list != null && !list.isEmpty() && list.get(0) != null).
                        sorted(Comparator.comparing(list -> {
                            try {
                                return new BigDecimal(list.get(0).toString());
                            } catch (NumberFormatException e) {
                                // 对于非数字值，可以返回一个极大或极小值来统一处理
                                return BigDecimal.valueOf(Long.MAX_VALUE);
                            }
                        })).collect(Collectors.toList());
                excelPojo.setRepeatVoList(repeatVoList);
                List<List<Object>> excleListData = excelPojo.getExcleList().stream().filter(objects -> {
                    Object o = objects.get(0);
                    if (o == null || StringUtils.isBlank(o.toString())) {
                        return true;
                    }
                    return !deleteDataKey.contains(o.toString());
                }).collect(Collectors.toList());

                excelPojo.setExcleList(excleListData);
            }
            SpecialImportDataRecordPO save = specialImportDataRecordServer.save(SpecialImportDataRecordPO.create(excelPojo));
            if (save != null) {
                excelPojo.setRecordId(save.getId());
            }
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("import Excel Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    private void checkRepeatSpecial(User user, VExcel excelPojo, Map<String, Integer> orgIdMap) throws Exception {
        List<List<Object>> excleList = excelPojo.getExcleList();
        //排序序号从大到小
        if (!CollectionUtils.isEmpty(excleList)) {
            excleList = excleList.stream().filter(list -> list != null && !list.isEmpty() && list.get(0) != null).
                    sorted(Comparator.comparing(list -> {
                        try {
                            return new BigDecimal(list.get(0).toString());
                        } catch (NumberFormatException e) {
                            // 对于非数字值，可以返回一个极大或极小值来统一处理
                            return BigDecimal.valueOf(Long.MAX_VALUE);
                        }
                    })).collect(Collectors.toList());
            Collections.reverse(excleList);
            excelPojo.setExcleList(excleList);
        }
        List<SpecialData> repeatVoList = specialDataService.getAllList(user, null);
        if (CollectionUtils.isEmpty(repeatVoList)) {
            repeatVoList = new ArrayList<>();
        }
        //专线号 去重
        Map<String, List<Object>> excleMap = specialDataService.getExcelMap(excelPojo, orgIdMap, 1);
        //与数据库去重
        this.checkRepeatSpecialNum(excelPojo, excleMap, repeatVoList, orgIdMap);
        //专线号 去重 Assoc LL NO
        excleMap = specialDataService.getExcelMap(excelPojo, orgIdMap, 12);
        //与数据库去重
        this.checkRepeatReserveSpecialNum(excelPojo, excleMap, repeatVoList, orgIdMap);
        //机构+A端设备IP+A端互联IP+Z端设备IP+Z端互联IP 去重
        excleMap = specialDataService.getExcelMap(excelPojo, orgIdMap, 5, 6, 7, 8);
        //与数据库去重
        /*this.checkRepeatAZ(excelPojo, excleMap,repeatVoList,orgIdMap);*/
    }

    /**
     * 解析excel表头
     *
     * @param file
     * @return
     */
    @PostMapping("/readExcelTitle")

    public Result<?> readExcelTitle(MultipartFile file) {
        try {
            //解析excel数据
            List<List<Object>> excleList = specialDataService.getExcleList(file);
            //获取表头
            Set<String> titleIndicators = new HashSet<>(Arrays.asList("序号", "* 序号", "* No.", "No", "No."));
            String firstCell = excleList.get(0).get(0).toString();
            Integer titleIndex = titleIndicators.contains(firstCell) ? 0 : 1;
            //获取表头
            List<Object> customizeTitle = excleList.get(titleIndex);
            List<String> templateTitle = specialDataService.getTitleList();
            Map<String, Object> data = new HashMap<>(12);
            data.put("customizeTitle", customizeTitle);
            data.put("templateTitle", templateTitle);
            return new Result<>(MessageEnum.SUCCESS, data);
        } catch (Exception e) {
            logger.error("readExcelTitle Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 保存excel数据
     *
     * @param orgId
     * @param recordId
     * @param recordId
     * @return
     */
    @PostMapping("/readExcelSave")
    /*@ApiOperation(value = "api.SaveExcelData", tags = "api.PLDM", httpMethod = "POST")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "type", paramType = "query", dataType = "String", required = true, value = "0=覆盖，1=不覆盖", example = "10"),
            @ApiImplicitParam(name = "jsonStr", paramType = "query", dataType = "String", required = true, value = "保存excel数据", example = "10"),
            @ApiImplicitParam(name = "orgId", paramType = "query", dataType = "int", required = true, value = "机构id", example = "10")
    })*/
    public Result<?> readExcelSave(Integer recordId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            SysDialConfigImportDataRecordPO dataRecord = specialDataImportDataRecordServer.getById(recordId);
            if (Objects.isNull(dataRecord)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            JSONObject jsonObject = JSON.parseObject(dataRecord.getContent());
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            //查询组织id
            Map<String, Integer> orgIdMap = specialDataService.getOrgIdMap(user);
            if (CollectionUtils.isEmpty(orgIdMap)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("specialdata.specialOrgNameNotExist"));
            }
            Map<Integer, List<Group>> orgGroupMap = specialDataService.getOrgGroupMap(orgIdMap, user);
            specialDataService.adds(excelPojo.getExcleList(), user, request, orgIdMap, orgGroupMap);
            specialDataImportDataRecordServer.delete(recordId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("readExcelSave Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/excelExport")


    public void excelExport(@RequestParam("ids") List<Integer> ids, SpecialDataQuery specialDataQuery, HttpServletRequest request, HttpServletResponse response) {
        if (!CollectionUtils.isEmpty(ids)) {
            specialDataQuery.setSpecialIds(ids);
        }
        excelExportAll(specialDataQuery, response, request);
    }

    /**
     * 重复excel数据导出
     *
     * @param response
     * @param recordId
     * @return
     */
    @PostMapping("/repeatExcelExport")


    public void repeatExcelExport(HttpServletResponse response, Integer recordId) throws Exception {
        // 判断是否存在
        SpecialImportDataRecordPO specialImportDataRecordPO = specialImportDataRecordServer.getById(recordId);
        if (Objects.isNull(specialImportDataRecordPO)) {
            throw new RuntimeException(MessageEnum.PARAMETER_ERROR.lable());
        }
        JSONObject jsonObject = JSON.parseObject(specialImportDataRecordPO.getContent());
        VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
        List<String> titleList = specialDataService.getTitleList();
        titleList.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));//添加备注项
        List<List<Object>> repeatVoList = new ArrayList<>();
        for (List<Object> list : excelPojo.getRepeatVoList()) {
            if (list.size() > titleList.size()) {
                list.remove(list.size() - 1);
            }
            repeatVoList.add(list);
        }
        if (!CollectionUtils.isEmpty(repeatVoList)) {
            repeatVoList = repeatVoList.stream().filter(list -> list != null && !list.isEmpty() && list.get(0) != null).
                    sorted(Comparator.comparing(list -> {
                        try {
                            return new BigDecimal(list.get(0).toString());
                        } catch (NumberFormatException e) {
                            // 对于非数字值，可以返回一个极大或极小值来统一处理
                            return BigDecimal.valueOf(Long.MAX_VALUE);
                        }
                    })).collect(Collectors.toList());
        }
        specialDataImportTemplateService.excelFile(response, titleList, repeatVoList, "fileTemplate/specialDataError.xlsx");
    }
    /*
    @PostMapping("/excelExportAll")

    public void excelExportAll(SpecialDataQuery specialDataQuery, HttpServletResponse response, HttpServletRequest request) {
        try {
            String groupIdStr = specialDataQuery.getGroupIdStr();
            if (StringUtils.isNotBlank(groupIdStr)) {
                specialDataQuery.setGroupIds(ListUtils.StringToList(groupIdStr));
            }
            User user = Context.getCurrentUser(request);

            //查询专线信息
            CompletableFuture<List<SpecialData>> listFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<SpecialData> specialDataList = specialDataService.getAllList(user, specialDataQuery);
                logger.info(" getAllList -- 信息查询耗时=" + (System.currentTimeMillis() - start));
                return specialDataList;
            });

            CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<Map<String, Object>> orgList = specialDataService.getAllOrg();
                logger.info("组织信息查询耗时=" + (System.currentTimeMillis() - start));
                if (!CollectionUtils.isEmpty(orgList)) {
                    return orgList.stream().collect(Collectors.toMap(t -> {
                        return MapUtil.getInt(t, "id", -1);
                    }, t -> {
                        return MapUtil.getStr(t, "org_name", "");
                    }));
                }
                return Collections.EMPTY_MAP;
            });


            CompletableFuture<Map<String, Map<String, String>>> devMapFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                Map<String, Map<String, String>> devMap = getDevMap();
                logger.info("getDevMap -- 信息查询耗时=" + (System.currentTimeMillis() - start));
                return devMap;
            });

            CompletableFuture<Map<String, String>> internationOperatorFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                Map<String, String> operatorMap = new HashMap<>(10);
                operatorMap.put("0", "");
                List<DataTable> internationOperatorList = internationalizationControlService.getInternationOperatorList();
                if (!CollectionUtils.isEmpty(internationOperatorList)) {
                    for (DataTable dataTable : internationOperatorList) {
                        operatorMap.put(dataTable.getValue(), dataTable.getLable());
                    }
                }
                logger.info("getInternationOperatorList -- 信息查询耗时=" + (System.currentTimeMillis() - start));
                return operatorMap;
            });

            CompletableFuture<Map<Integer, String>> deviceFactoryFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                Map<Integer, String> deviceFactoryMap = new HashMap<>(10);
                List<DeviceFactory> deviceFactoryMessage = languageConfigService.getDeviceFactoryMessage(LanguageUnits.getDefaultLocaleEnum());
                if (!CollectionUtils.isEmpty(deviceFactoryMessage)) {
                    deviceFactoryMap = deviceFactoryMessage.stream().collect(Collectors.toMap(DeviceFactory::getId, DeviceFactory::getName));
                }
                logger.info("getDeviceFactoryMessage -- 信息查询耗时=" + (System.currentTimeMillis() - start));
                return deviceFactoryMap;
            });


            CompletableFuture<List<String>> titleListFuture = CompletableFuture.supplyAsync(() -> {
                long start = System.currentTimeMillis();
                List<String> titleList = specialDataService.getCreateTitleList();
                logger.info("getCreateTitleList -- 信息查询耗时=" + (System.currentTimeMillis() - start));
                return titleList;
            });

            List<SpecialData> specialDataList;
            List<String> titleList;
            Map<Integer, String> orgDataMap;
            Map<String, Map<String, String>> devMap;
            Map<String, String> operatorMap;
            Map<Integer, String> deviceFactoryMap;

            // 等待查询完成
            CompletableFuture.allOf(listFuture, orgMapFuture, devMapFuture, internationOperatorFuture, deviceFactoryFuture, titleListFuture).join();
            try {
                specialDataList = listFuture.get();
                orgDataMap = orgMapFuture.get();
                devMap = devMapFuture.get();
                operatorMap = internationOperatorFuture.get();
                deviceFactoryMap = deviceFactoryFuture.get();
                titleList = titleListFuture.get();
            } catch (InterruptedException | ExecutionException e) {
                logger.error("查询执行异常", e);
                throw new RuntimeException("数据查询失败", e);
            }

            String normal = localeMessage.getMessage("backup.normal");
            String deterioration = localeMessage.getMessage("alarmList.Deterioration");
            String interrupt = localeMessage.getMessage("alarmList.interrupt");
            String unknown = localeMessage.getMessage("probeTask.unknown");
            String relay = localeMessage.getMessage("specialdata.relay");
            String dialTest = localeMessage.getMessage("specialdata.DialTest");


            List<List<Object>> excleList = new LinkedList<>();
            specialDataList.parallelStream().map(specialData -> {
                List<Object> list = new LinkedList<>();
                list.add(specialData.getName());
                list.add(specialData.getSpecialAIp());
                list.add(specialData.getSpecialZIp());
                String orgName = orgDataMap.getOrDefault(specialData.getOrgId(), "");
                list.add(orgName);
                if (Objects.isNull(specialData.getOperator())) {
                    list.add("");
                } else {
                    String defaultOperator = operatorMap.getOrDefault(String.valueOf(OperatorsEnum.OPERATORS_CHINA_OTHER.code()), "");
                    list.add(operatorMap.getOrDefault(String.valueOf(specialData.getOperator()), defaultOperator));
                }
                Map<String, String> aMap = devMap.get(specialData.getSpecialAIp());
                Map<String, String> zMap = devMap.get(specialData.getSpecialZIp());
                // A端设备ip
                list.add(aMap == null ? "" : aMap.get("dev_ip"));
                // Z端设备ip
                list.add(zMap == null ? "" : zMap.get("dev_ip"));
                // A端设备名
                list.add(aMap == null ? "" : aMap.get("dev"));
                // Z端设备名
                list.add(zMap == null ? "" : zMap.get("dev"));
                // A端设备厂商
                list.add(aMap == null ? "" : StringUtils.isBlank(aMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(aMap.get("factory")), ""));
                // Z端设备厂商
                list.add(zMap == null ? "" : StringUtils.isBlank(zMap.get("factory")) ? "" : deviceFactoryMap.getOrDefault(Integer.parseInt(zMap.get("factory")), ""));
                // A端端口号
                list.add(aMap == null ? "" : aMap.get("port"));
                // Z端端口号
                list.add(zMap == null ? "" : zMap.get("port"));
                list.add(specialData.getUpstreamBandwidth());
                list.add(specialData.getDownstreamBandwidth());
                list.add(specialData.getQos());
                list.add(StringUtils.isNotBlank(specialData.getCircuitType()) ? specialData.getCircuitType() : "");
                list.add(specialData.getEquipmentRelat() != null ? EquipmentRelatEnum.lable(specialData.getEquipmentRelat()) : "");
                if (StringUtils.isNotEmpty(specialData.getSnmpRepeatCode()) || StringUtils.isNotEmpty(specialData.getDisplayId())) {
                    String code = StringUtils.isNotEmpty(specialData.getSnmpRepeatCode()) ? specialData.getSnmpRepeatCode() + relay : specialData.getDisplayId() + dialTest;
                    list.add(code);
                } else {
                    list.add("");
                }
                // 分组
                list.add(specialData.getGroupNames());
                // 备注
                list.add(specialData.getRemarks());
                // 检测状态
                if (specialData.getRunState() != null) {
                    list.add(specialData.getRunState() == 1 ? normal : (specialData.getRunState() == 2 ? deterioration : specialData.getRunState() == 3 ? interrupt : ""));
                } else {
                    if (specialData.getState() == 1) {
                        list.add(normal);
                    } else {
                        list.add(unknown);
                    }
                }

                return list;
            }).collect(Collectors.toList())
                    .forEach(excleList::add);

            excelFile(response, titleList, excleList, "fileTemplate/template.xlsx");
        } catch (Exception e) {
            logger.error("excelExportAll download Error={}", e.getMessage());
            e.printStackTrace();
        }
    }*/
    @PostMapping("/excelExportAll")
//    @ApiOperation(value = "api.Export", tags = "api.PLDM", httpMethod = "POST", notes = "api.Export")
    public void excelExportAll(SpecialDataQuery specialDataQuery, HttpServletResponse response, HttpServletRequest request) {
        try {
            String groupIdStr = specialDataQuery.getGroupIdStr();
            if (StringUtils.isNotBlank(groupIdStr)) {
                specialDataQuery.setGroupIds(ListUtils.StringToList(groupIdStr));
            }
            //获得组织id集合
            User user = Context.getCurrentUser(request);
            specialDataService.excelExportTemp(user, null, specialDataQuery, response, false);

        } catch (Exception e) {
            logger.error("excelExportAll download Error=>", e);
        }

    }

    @PostMapping("/download")

    public void download(HttpServletResponse response) {
        try {
            specialDataImportTemplateService.downloadTemplate(response, specialDataService.getTemplatePath());
        } catch (Exception e) {
            logger.error("templeate download Error->", e);
        }
    }

    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
        OutputStream os = response.getOutputStream();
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
        InputStream is = new FileInputStream(file);
        Workbook book = new XSSFWorkbook(is);
        ExcelUtils.writeDataToWorkbook(title, list, book, 0);
        ExcelUtils.writeWorkbookToOutputStream(book, os);
    }

    private void oldcheckRepeatAZ(VExcel excelPojo, Map<String, List<Object>> excleMap, Integer orgId, List<SpecialData> repeatVoList) {

        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }
        List<List<Object>> excleList = new ArrayList<>(50);
        // repeatVoList 数据库已存在的数据
        for (SpecialData sd : repeatVoList) {

            if (StringUtils.isNotBlank(sd.getDevAIp())) {
                sd.setDevAIp(IpVerify.getShortIPv6(sd.getDevAIp()));
            }
            if (StringUtils.isNotBlank(sd.getSpecialAIp())) {
                sd.setSpecialAIp(IpVerify.getShortIPv6(sd.getSpecialAIp()));
            }
            if (StringUtils.isNotBlank(sd.getDevZIp())) {
                sd.setDevZIp(IpVerify.getShortIPv6(sd.getDevZIp()));
            }
            if (StringUtils.isNotBlank(sd.getSpecialZIp())) {
                sd.setSpecialZIp(IpVerify.getShortIPv6(sd.getSpecialZIp()));
            }

            String key = sd.getSpecialAIp() + sd.getSpecialZIp() + sd.getOrgId();
            List<Object> objects = excleMap.get(key);
            if (objects != null) {
//                objects.add(sd.getId());
                List<Object> obj = (List<Object>) objects.get(0);
                obj.add(MessageEnum.DATA_REPEAT.lable());
                excelPojo.getRepeatVoList().add(obj);
                excleMap.remove(key, objects);
                excelPojo.getExcleList().remove(objects);
            }
        }
    }

    private void checkRepeatAZ(VExcel excelPojo, Map<String, List<Object>> excleMap, List<SpecialData> repeatVoList, Map<String, Integer> orgIdMap) {

        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }

        // repeatVoList 数据库已存在的数据
        Set<String> existsKeys = repeatVoList.stream().map(sd -> {
            List<String> keys = new ArrayList<>(5);
            if (StringUtils.isNotBlank(sd.getDevAIp())) {
                sd.setDevAIp(IpVerify.getShortIPv6(sd.getDevAIp()));
                keys.add(sd.getDevAIp());
            }
            if (StringUtils.isNotBlank(sd.getSpecialAIp())) {
                sd.setSpecialAIp(IpVerify.getShortIPv6(sd.getSpecialAIp()));
                keys.add(sd.getSpecialAIp());
            }
            if (StringUtils.isNotBlank(sd.getDevZIp())) {
                sd.setDevZIp(IpVerify.getShortIPv6(sd.getDevZIp()));
                keys.add(sd.getDevZIp());
            }
            if (StringUtils.isNotBlank(sd.getSpecialZIp())) {
                sd.setSpecialZIp(IpVerify.getShortIPv6(sd.getSpecialZIp()));
                keys.add(sd.getSpecialZIp());
            }
            keys.add(String.valueOf(sd.getOrgId()));
            return StringUtils.join(keys, SEPARATOR_1);
        }).collect(Collectors.toSet());


        for (Map.Entry<String, List<Object>> entry : excleMap.entrySet()) {
            String key = entry.getKey();
            List<Object> objects = entry.getValue();
            if (existsKeys.contains(key)) {
                // 存在
                List<Object> obj = (List<Object>) objects.get(0);

                excelPojo.getExcleList().remove(obj);
                obj.add(MessageEnum.DATA_REPEAT.lable());
                excelPojo.getRepeatVoList().add(obj);
//                List<Object> obj = (List<Object>) objects.get(0);
//                obj.add(MessageEnum.DATA_REPEAT.lable());
//                excleMap.remove(key, objects);


            }
        }
    }

    private void checkRepeatReserveSpecialNum(VExcel excelPojo, Map<String, List<Object>> excleMap, List<SpecialData> repeatVoList, Map<String, Integer> orgIdMap) {
        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }
        Map<String, SpecialData> specialNumKeyMap = new HashMap<>();
        for (SpecialData sd : repeatVoList) {
            specialNumKeyMap.put(sd.getSpecialNum(), sd);
        }
        for (SpecialData sd : repeatVoList) {
            String reserveSpecialNum = sd.getReserveSpecialNum();
            if (StringUtils.isBlank(reserveSpecialNum)) {
                continue;
            }
            String key = reserveSpecialNum;
            /*String key = reserveSpecialNum+SEPARATOR_1+sd.getOrgId();*/
            List<Object> objects = excleMap.get(key);
            if (objects != null) {
                List<Object> newObjects = (List<Object>) objects.get(0);
                SpecialData dbreserveSpecial = specialNumKeyMap.getOrDefault(reserveSpecialNum, null);
                if (null != dbreserveSpecial && StringUtils.isNotBlank(dbreserveSpecial.getReserveSpecialNum()) && dbreserveSpecial.getReserveSpecialNum().equals(sd.getSpecialNum())) {
                    continue;
                }
                excelPojo.getExcleList().remove(newObjects);
                newObjects.add(localeMessage.getMessage("specialdata.LNAE"));
                excelPojo.getRepeatVoList().add(newObjects);
//                excleMap.remove(key, objects);

            }
        }
        excelPojo.getRepeatVoList().stream().distinct();
    }

    private void checkRepeatSpecialNum(VExcel excelPojo, Map<String, List<Object>> excleMap, List<SpecialData> repeatVoList, Map<String, Integer> orgIdMap) {
        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }
        for (SpecialData sd : repeatVoList) {
            String specialNum = sd.getSpecialNum();
            if (StringUtils.isBlank(specialNum)) {
                continue;
            }
            String key = specialNum;
            /*String key = specialNum+SEPARATOR_1+sd.getOrgId();*/
            List<Object> objects = excleMap.get(key);
            if (objects != null) {
                List<Object> newObjects = (List<Object>) objects.get(0);
                Integer orgId = orgIdMap.getOrDefault(newObjects.get(3).toString(), null);
                //根据“机构+A端设备IP+A端互联IP+Z端设备IP+Z端互联IP”作为唯一标识作为key,如果存在则修改，不存在则新增
                String devAIp = null != newObjects.get(5) ? newObjects.get(5).toString() : "";
                String specialAIp = null != newObjects.get(6) ? newObjects.get(6).toString() : "";
                String devZIp = null != newObjects.get(7) ? newObjects.get(7).toString() : "";
                String specialZIp = null != newObjects.get(8) ? newObjects.get(8).toString() : "";
                //对比导入key值和数据库中的key数据存在
                String orgIdAZIpAndIdKey = orgId + "_" + devAIp + "_" + specialAIp + "_" + devZIp + "_" + specialZIp;
                String dbDevAIp = StringUtils.isNotBlank(sd.getDevAIp()) ? sd.getDevAIp() : "";
                String dbSpecialAIp = StringUtils.isNotBlank(sd.getSpecialAIp()) ? sd.getSpecialAIp() : "";
                String dbDevZIp = StringUtils.isNotBlank(sd.getDevZIp()) ? sd.getDevZIp() : "";
                String dbSpecialZIp = StringUtils.isNotBlank(sd.getSpecialZIp()) ? sd.getSpecialZIp() : "";
                String dbOrgIdAZIpAndIdKey = sd.getOrgId() + "_" + dbDevAIp + "_" + dbSpecialAIp + "_" + dbDevZIp + "_" + dbSpecialZIp;
                if (!orgIdAZIpAndIdKey.equals(dbOrgIdAZIpAndIdKey)) {
                    excelPojo.getExcleList().remove(newObjects);
                    newObjects.add(localeMessage.getMessage("specialdata.LNAE"));
                    excelPojo.getRepeatVoList().add(newObjects);
                }
            }
        }
        excelPojo.getRepeatVoList().stream().distinct();
    }
    /*private void checkRepeatSpecialNum(VExcel excelPojo, Map<String, List<Object>> excleMap, List<SpecialData> repeatVoList) {
        if (CollectionUtils.isEmpty(repeatVoList)) {
            return;
        }
        List<List<Object>> excleList = excelPojo.getExcleList();
        List<List<Object>> repeatVoListResult = excelPojo.getRepeatVoList();
        // 收集需要移除的项
        List<List<Object>> itemsToRemove = new ArrayList<>();
        List<List<Object>> itemsToAdd = new ArrayList<>();
        for (SpecialData sd : repeatVoList) {
            String specialNum = sd.getSpecialNum();
            if (StringUtils.isBlank(specialNum)) {
                continue;
            }
            String key = specialNum + SEPARATOR_1 + sd.getOrgId();
            List<Object> mapObjects = excleMap.get(key);
            if (mapObjects != null) {
                List<Object> newMapObjects = (List<Object>) mapObjects.get(0);
                // 在 excleList 中查找内容相同的项
                for (List<Object> currentItem : excleList) {
                    if (isSameContent(currentItem, newMapObjects)) {
                        itemsToRemove.add(currentItem);
                        // 创建新的列表对象
                        List<Object> repeatItem = new ArrayList<>(newMapObjects);
                        repeatItem.add(localeMessage.getMessage("specialdata.LNAE"));
                        itemsToAdd.add(repeatItem);
                        break;
                    }
                }
            }
        }
        // 批量移除
        excleList.removeAll(itemsToRemove);
        // 批量添加
        repeatVoListResult.addAll(itemsToAdd);
    }
    // 比较两个列表内容是否相同
    private boolean isSameContent(List<Object> list1, List<Object> list2) {
        if (list1 == list2) return true;
        if (list1 == null || list2 == null) return false;
        if (list1.size() != list2.size()) return false;

        System.out.println("开始比较两个列表:");
        System.out.println("list1: " + list1);
        System.out.println("list2: " + list2);

        for (int i = 0; i < list1.size(); i++) {
            Object obj1 = list1.get(i);
            Object obj2 = list2.get(i);

            boolean equal = Objects.equals(obj1, obj2);

            System.out.println("位置 " + i + ":");
            System.out.println("  list1[" + i + "] = '" + obj1 + "' (类型: " + (obj1 != null ? obj1.getClass().getSimpleName() : "null") + ")");
            System.out.println("  list2[" + i + "] = '" + obj2 + "' (类型: " + (obj2 != null ? obj2.getClass().getSimpleName() : "null") + ")");
            System.out.println("  是否相等: " + equal);

            if (!equal) {
                System.out.println("!!! 在位置 " + i + " 发现差异 !!!");
                return false;
            }
        }

        System.out.println("所有位置都匹配");
        return true;
    }*/


    public Map<String, Map<String, String>> getDevMap() {
        List<Map<String, Object>> snmpRepeatList = specialDataService.getSnmpRepeat();
        Map<String, Map<String, String>> map = new LinkedHashMap<>();
        for (Map<String, Object> snmpRepeat : snmpRepeatList) {
            Map<String, String> devInfo = new HashMap<>(12);
            devInfo.put("ip", objectCastString(snmpRepeat, "src_ip"));
            devInfo.put("dev_ip", objectCastString(snmpRepeat, "dev_ip"));
            devInfo.put("dev", objectCastString(snmpRepeat, "dev_name"));
            devInfo.put("name", objectCastString(snmpRepeat, "src_name"));
            devInfo.put("factory", objectCastString(snmpRepeat, "dev_factory"));
            devInfo.put("port", objectCastString(snmpRepeat, "dev_port"));
            this.setDevMap(map, devInfo);

            Map<String, String> peerInfo = new HashMap<>(12);
            peerInfo.put("ip", objectCastString(snmpRepeat, "dest_ip"));
            peerInfo.put("dev_ip", objectCastString(snmpRepeat, "peer_ip"));
            peerInfo.put("dev", objectCastString(snmpRepeat, "peer_name"));
            peerInfo.put("name", objectCastString(snmpRepeat, "dest_name"));
            peerInfo.put("factory", objectCastString(snmpRepeat, "peer_factory"));
            peerInfo.put("port", objectCastString(snmpRepeat, "peer_port"));
            this.setDevMap(map, peerInfo);
        }
        List<Map<String, String>> dialconfigList = specialDataService.getDialConfig();
        for (Map<String, String> sysDialConfig : dialconfigList) {
            if (Objects.isNull(sysDialConfig)) {
                continue;
            }
            this.setDevMap(map, sysDialConfig);
        }
        return map;
    }

    private void setDevMap(Map<String, Map<String, String>> devMap, Map<String, String> devInfo) {
        Map<String, String> dev = null;
        if (CollectionUtils.isEmpty(devMap)) {
            dev = new HashMap<>(12);
        } else {
            dev = devMap.get(StringUtils.defaultIfBlank(devInfo.get("ip"), ""));
        }
        if (dev == null) {
            dev = new HashMap<>(12);
        }
        if (StringUtils.isEmpty(dev.get(DEV_IP2))) {
            dev.put(DEV_IP2, StringUtils.isEmpty(devInfo.get(DEV_IP2)) ? "" : devInfo.get(DEV_IP2));
        }
        if (StringUtils.isEmpty(dev.get(DEV))) {
            dev.put(DEV, StringUtils.isEmpty(devInfo.get(DEV)) ? "" : devInfo.get(DEV));
        }
        if (StringUtils.isEmpty(dev.get(NAME))) {
            dev.put(NAME, StringUtils.isEmpty(devInfo.get(NAME)) ? "" : devInfo.get(NAME));
        }
        if (StringUtils.isEmpty(dev.get(FACTORY))) {
            dev.put(FACTORY, StringUtils.isEmpty(devInfo.get(FACTORY)) ? "" : devInfo.get(FACTORY));
        }
        if (StringUtils.isEmpty(dev.get(PORT1))) {
            dev.put(PORT1, StringUtils.isEmpty(devInfo.get(PORT1)) ? "" : devInfo.get(PORT1));
        }
        devMap.put(devInfo.get("ip"), dev);
    }

    private String objectCastString(Map<String, Object> source, String key) {
        if (source == null) {
            return "";
        }
        return source.get(key) == null ? "" : source.get(key).toString();
    }
}
