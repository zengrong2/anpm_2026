package com.wdkj.plugs.devicediscover.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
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
import com.wdkj.plugs.devicediscover.service.DeviceService;
import com.wdkj.plugs.devicediscover.service.IDevPortService;
import com.wdkj.plugs.devicediscover.service.IDeviceImportDataRecordServer;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.po.SnmpRepeatImportDataRecordPO;
import com.wdkj.plugs.model.po.device.*;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.ip.IpVerify;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.*;

//import springfox.documentation.annotations.ApiIgnore;

/**
 * @class: DeviceController
 * @description: 设备管理
 * @author: lh
 * @create: 2023-02-28 16:57
 **/

@RestController
@RequestMapping("/device")
public class DeviceController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(DeviceController.class);

    @Autowired
    private DeviceService deviceService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private IDevPortService devPortService;
    @Autowired
    private IDeviceImportDataRecordServer deviceImportDataRecordServer;


    @PostMapping("/data")
    public Result<?> data(HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        List<Device> list = deviceService.data(orgIds);
        return new Result<>(MessageEnum.SUCCESS, list);
    }


    @PostMapping("/list")
    public Result<?> list(DeviceQuery query, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        Integer orgId = query.getOrgId();
        if (query.getOrgId() == null) {
            orgId = user.getOrgId();
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
        PageList<Device> list = deviceService.list(query, orgIds);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));

    }


    @PostMapping("/add")
    public Result<?> add(@Validated({ValidationOrder.class}) @RequestBody Device device, HttpServletRequest request) {


        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        device.setCreatorId(user.getId());
        try {
            //保存用户输入的值
            device.copyAttributeToShow();
            if (StringUtils.isNotBlank(device.getDeviceIp())) {
                device.setDeviceIp(IpVerify.getShortIPv6(device.getDeviceIp()));
            }
            int i = deviceService.add(device);

            if (i > 0) {
                LogContent data = new LogContent();
                data.setId(device.getId() != null ? String.valueOf(device.getId()) : "");
                data.setName(device.getDeviceName());
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (ParamException e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }


    //分组中添加任务
    @PostMapping("/addDeviceGroup")
    /*@ApiOperation(value = "api.AddTasksToAGroup", tags = "api.GroupManagement", httpMethod = "POST")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "ids", paramType = "query", dataType = "String", value = "ids", example = "1,2,3,4"),
            @ApiImplicitParam(name = "groupId", paramType = "query", dataType = "Integer", value = "groupId", example = "1")
    })
    public Result<?> addDeviceGroup(@ApiIgnore String ids, Integer groupId) {*/
    public Result<?> addDeviceGroup(String ids, Integer groupId) {
        try {
            Result<?> result = deviceService.devGroupParamValidate(ids, groupId);
            if (result != null) {
                return result;
            }
            deviceService.addDeviceGroup(ids, groupId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("addTask Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //    @ApiOperation(value = "api.New", tags = "api.DeviceManagement", httpMethod = "POST", notes = "api.New")
    @PostMapping("/addDevs")
    public Result<?> addDevs(@Validated({ValidationOrder.class}) @RequestBody String devices, HttpServletRequest request) {


        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (StringUtils.isEmpty(devices)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PEDI"));
        }

        try {
            List<Device> list = JSONObject.parseArray(devices).toJavaList(Device.class);
            String ids = "";
            String name = "";
            StringBuilder ids1 = new StringBuilder();
            StringBuilder name1 = new StringBuilder();
            for (Device dev : list) {
                if (dev.getFactory() != null) {
                    dev.setCreatorId(user.getId());
                    //保存用户输入的值
                    dev.copyAttributeToShow();
                    if (StringUtils.isNotBlank(dev.getDeviceIp())) {
                        dev.setDeviceIp(IpVerify.getShortIPv6(dev.getDeviceIp()));
                    }
                    int i = deviceService.add(dev);
//                    ids = dev.getId() + "," + ids;
//                    name = dev.getDeviceName() + "," + name;
                    ids = ids1.append(dev.getId()).append(",").append(ids).toString();
                    name = name1.append(dev.getDeviceName()).append(",").append(name).toString();
                }

            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(name);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (ParamException e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/update")
    public Result<?> update(@Validated({ValidationOrder.class, UpdateGroups.class}) @RequestBody Device device, HttpServletRequest request) {


        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        device.setCreatorId(user.getId());

        try {
            //保存用户输入的值
            device.copyAttributeToShow();
            if (StringUtils.isNotBlank(device.getDeviceIp())) {
                device.setDeviceIp(IpVerify.getShortIPv6(device.getDeviceIp()));
            }

            int i = deviceService.update(device);

            if (i > 0) {
                return new Result<>(MessageEnum.SUCCESS, new LogContent(device.getDeviceName()), EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (ParamException e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }


    @GetMapping("/get")
    public Result<?> get(Integer id, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);

        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        if (id == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
        }

        return new Result<>(MessageEnum.SUCCESS, deviceService.getById(id));
    }

    @PostMapping("/getByPort")
    public Result<?> findPortByDeviceId(Integer deviceId, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<DevPort> portList = deviceService.findPortByDeviceId(deviceId);
        return new Result<>(MessageEnum.SUCCESS, portList);
    }


    @PostMapping("/delete")
    public Result<?> delete(@RequestBody Integer[] ids, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);

        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        try {

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }
            LogContent data = new LogContent();
            data.setName(sysAuditLogQueryService.queryNameByIdsArr1("device", "device_name", "id", ids));
            int i = deviceService.delete(ids);
            if (i > 0) {
                return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
            }
        } catch (ParamException e) {
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.FAIL);
    }


    @PostMapping("/excelExport")
    public void excelExport(@RequestBody DeviceQuery query, HttpServletRequest request) {

        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(localeMessage.getMessage("backup.NotLoggedIn"));
            }

            //校验组织id,不为空，获取所有子集
            List<Integer> orgIds = getOrgIds(query.getOrgId(), user);

            deviceService.excelExport(query, orgIds);

        } catch (Exception e) {
            logger.error("excelExportAll deviceInfo.xlsx Error=>", e);
        }
    }

    /**
     * 获取组织id集合
     *
     * @param user
     * @return
     */
    private List<Integer> getOrgIds(Integer orgId, User user) {

        List<Integer> orgIds = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            }
        }

        if (orgId != null) {
            orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
        }
        return orgIds;
    }

    /**
     * 模板下载
     */
    @PostMapping("/download")

    public void download(HttpServletResponse response) {
        try {
            deviceService.download(response);
        } catch (Exception e) {
            logger.error("download templeate deviceInfo.xlsx  Error=>", e);
        }
    }


    @PostMapping("/readExcel")

    public Result<?> readExcel(MultipartFile file, HttpServletRequest request) {
        try {

            //文件校验
            fileFormatCheck("xlsx", file);

            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            VExcel excelPojo = deviceService.readExcel(file, request);
            SnmpRepeatImportDataRecordPO saveData = deviceImportDataRecordServer.save(SnmpRepeatImportDataRecordPO.create(excelPojo));
            if (saveData != null) {
                excelPojo.setRecordId(saveData.getId());
            }
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL, StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : MessageEnum.SYS_ERROR.lable());
        }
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
            List<List<Object>> excleList = deviceService.getExcleList(file);
            //获取表头
            List<Object> customizeTitle = excleList.get(0);
            List<String> templateTitle = deviceService.getTitleList();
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
     * 重复excel数据导出
     *
     * @param response
     * @param recordId
     * @return
     */
    @PostMapping("/repeatExcelExport")


    public void repeatExcelExport(HttpServletResponse response, Integer recordId) {
        try {
            SnmpRepeatImportDataRecordPO dataRecordPO = deviceImportDataRecordServer.getById(recordId);
            if (Objects.isNull(dataRecordPO)) {
                throw new ParamException(MessageEnum.PARAMETER_ERROR.lable());
            }
            deviceService.repeatExcelExport(response, dataRecordPO.getContent());
        } catch (Exception e) {
            logger.error("download templeate deviceInfo.xlsx  Error=>", e);
        }
    }

    /**
     * 保存excel数据
     *
     * @param recordId
     * @return
     */
    @PostMapping("/readExcelSave")


    public Result<?> readExcelSave(Integer recordId, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            SnmpRepeatImportDataRecordPO dataRecordPO = deviceImportDataRecordServer.getById(recordId);
            if (Objects.isNull(dataRecordPO)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }
            JSONObject jsonObject = JSON.parseObject(dataRecordPO.getContent());
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            deviceService.adds(excelPojo.getExcleList(), request, user);
            // 删除数据，成功后删除
            deviceImportDataRecordServer.delete(recordId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("readExcelSave Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/queryList")
    public Result<?> queryList(DeviceQuery query, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        //校验组织id,不为空，获取所有子集
        List<Integer> orgIds = getOrgIds(query.getOrgId(), user);

        PageList<Device> list = deviceService.list(query, orgIds);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));

    }


    @PostMapping("/queryDevList")
    public Result<?> queryDevList(DeviceQuery query, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }

        //校验组织id,不为空，获取所有子集
        List<Integer> orgIds = getOrgIds(query.getOrgId(), user);

        List<Device> list = deviceService.queryDevList(query, orgIds);
        return new Result<>(MessageEnum.SUCCESS, list);

    }


    @PostMapping("/queryPortList")
    public Result<?> queryPortList(DevPort devPort, HttpServletRequest request) {
        List<DevPort> list = devPortService.queryList(devPort);
        return new Result<>(MessageEnum.SUCCESS, list);

    }

    /**
     * @param json
     * @return
     */
    @PostMapping("/getCode")
    public Result<?> getCode(@RequestBody String json) {
        JSONObject obj = JSONObject.parseObject(json);
        Integer factory = obj.getInteger("factory");
        Integer deviceType = obj.getInteger("deviceType");
        Device device = new Device();
        device.setFactory(factory);
        device.setDeviceType(deviceType);
        Map<String, Object> result = new HashMap<>(12);
        result.put("devCode", deviceService.getCode(device));
        return new Result<>(MessageEnum.SUCCESS, result);
    }


    @PostMapping("/queryCode")
    public Result<?> queryCode(@RequestBody InterfaceDataTable interfaceDataTable, HttpServletRequest request) {
        try {
            List<InterfaceDataTable> list = deviceService.findListByKey(interfaceDataTable);
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("### interfaceDataTable,error=>", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/restart/log")
    public Result<?> startLog(@RequestBody DeviceRestartLogQuery query, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        PageList<DeviceRestartLog> list = deviceService.queryRestartLog(query);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));

    }
}
