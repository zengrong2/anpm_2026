package com.wdkj.plugs.interfacemanager.web;

import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.interfacemanager.service.IInterfaceManagerService;
import com.wdkj.plugs.model.bo.InterfaceManagerQuery;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPCheckUtil;
import com.wdkj.plugs.utils.ip.IpVerify;




import org.apache.commons.lang3.StringUtils;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import java.io.*;
import java.util.*;

/**
 * 接口管理控制器
 *
 * @author mzh
 * @date 2022/02/24
 */
@RestController()
@RequestMapping("/interface")

public class InterfaceManagerController extends MController {
	@Autowired
	private LocaleMessage localeMessage;
    private static final Logger logger = LoggerFactory.getLogger(InterfaceManagerController.class);

    @Autowired
    public IOrgQueryService orgQueryService;
    @Autowired
    private IInterfaceManagerService interfaceManagerService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    /**
     * 获取接口管理信息列表
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2022/2/24
     */
    @PostMapping("/list")
//    
    
    public Result<?> getInterfaceList(InterfaceManagerQuery query, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        List<Integer> orgIds = null;
        if (query.getOrgId() == null) {
            orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        } else {
            orgIds = orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user);
        }
        try {
            PageList<InterfaceManager> list = interfaceManagerService.getList(query, orgIds);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, list, query.getPageSize()));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query getInterfaceList Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping("/add")
//    
    
    public Result<?> addInterface(@Valid InterfaceManager manager, HttpServletRequest request, BindingResult result) throws ServiceException {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        // 复制用户输入的值
        manager.copyAttributeToShow();
        // 转换Ipv6地址
        manager.setDeviceIp(IpVerify.getShortIPv6(manager.getDeviceIp()));
        manager.setInterfaceIp(IpVerify.getShortIPv6(manager.getInterfaceIp()));

        String error = checkMustParams(manager);
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        try {
            manager.setOrgId(user.getOrgId());
            // 检查输入信息是否重复
            Boolean repeat = interfaceManagerService.checkRepeat(manager);
            if (repeat) {
                return new Result<>(MessageEnum.IS_EXIST);
            }
            manager.setCreatorId(user.getId());
            manager.setCreateTime(new Date());
            manager.setOrgId(user.getOrgId());
            interfaceManagerService.addInterface(manager);
            LogContent data = new LogContent();
            data.setId(manager.getId() != null ? String.valueOf(manager.getId()) : "");
//            data.setName(manager.getInterfaceName());
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("addInterface Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    @PostMapping("/update")
//    
    
    public Result<?> updateInterface(@Valid InterfaceManager manager, HttpServletRequest request, BindingResult result) throws ServiceException {
        if (Objects.isNull(manager.getId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("interfaceManager.PleaseEnterDevice"));
        }
        if (manager.getId() < 1) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        InterfaceManager i = interfaceManagerService.getOne(manager.getId());
        if(i == null){
            return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("backup.PETCI"));
        }
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        // 复制用户输入的值
        manager.copyAttributeToShow();
        // 转换Ipv6地址
        manager.setDeviceIp(IpVerify.getShortIPv6(manager.getDeviceIp()));
        manager.setInterfaceIp(IpVerify.getShortIPv6(manager.getInterfaceIp()));

        String error = checkMustParams(manager);
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        manager.setOrgId(user.getOrgId());
        try {
            verifyParams(manager);
            // 检查输入信息是否重复
            Boolean repeat = interfaceManagerService.checkRepeat(manager);
            if (repeat) {
                return new Result<>(MessageEnum.IS_EXIST);
            }
            interfaceManagerService.updateInterface(manager);
            LogContent data = new LogContent();
            data.setId(manager.getId() != null ? String.valueOf(manager.getId()) : "");
//            data.setName(manager.getInterfaceName());
            return new Result<>(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("updateInterface Error =>  ", e);
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }


    private void verifyParams(InterfaceManager manager) throws Exception {
        String deviceName = CheckParamsUtils.checkString2(manager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"));
        if (StringUtils.isNotBlank(deviceName)) {
            throw new ServiceException(deviceName);
        }

        deviceName = CheckParamsUtils.checkStringLength(manager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"), 50);
        if (StringUtils.isNotBlank(deviceName)) {
            throw new ServiceException(deviceName);
        }

        deviceName = CheckParamsUtils.checkStringSpace(manager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"));
        if (StringUtils.isNotBlank(deviceName)) {
            throw new ServiceException(deviceName);
        }
//        String interfaceName = CheckParamsUtils.checkString2(manager.getInterfaceName(), "接口名称");
//        if (StringUtils.isNotBlank(interfaceName)) {
//            throw new ServiceException(deviceName);
//        }
//
//        interfaceName = CheckParamsUtils.checkStringLength(manager.getInterfaceName(), "接口名称", 50);
//        if (StringUtils.isNotBlank(interfaceName)) {
//            throw new ServiceException(deviceName);
//        }
//
//        interfaceName = CheckParamsUtils.checkStringSpace(manager.getInterfaceName(), "接口名称");
//        if (StringUtils.isNotBlank(interfaceName)) {
//            throw new ServiceException(deviceName);
//        }
    }

    @PostMapping("/delete")
//    
    
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        if (StringUtils.isEmpty(ids)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
        }
        String error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        try {
            List<Integer> taskIdAll = ListUtils.StringToList(ids);

            for (Integer id : taskIdAll) {
                if (id < 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
                InterfaceManager manager = interfaceManagerService.getOne(id);
                if (Objects.isNull(manager)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
            }
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        try {
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("interface_manager", "interface_name", "id", ids));
            interfaceManagerService.deleteInterface(ids);
            return new Result<>(MessageEnum.SUCCESS_DETELE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("deleteInterface Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /**
     * 启用接口信息
     */
    @PostMapping("/startUse")
//    
    
    
    public Result<?> startUse(String ids, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        if (StringUtils.isEmpty(ids)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        String error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        try {
            List<Integer> taskIdAll = ListUtils.StringToList(ids);

            for (Integer id : taskIdAll) {
                if (id < 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
                InterfaceManager manager = interfaceManagerService.getOne(id);
                if (Objects.isNull(manager)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
            }
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        try {
            interfaceManagerService.startUseInterface(ids);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("interface_manager", "interface_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("startUse Interface Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
        }
    }

    /**
     * 停用接口信息
     */
    @PostMapping("/stopUse")
//    
    
    
    public Result<?> stopUse(String ids, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        if (StringUtils.isEmpty(ids)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        String error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }
        try {
            List<Integer> taskIdAll = ListUtils.StringToList(ids);

            for (Integer id : taskIdAll) {
                if (id < 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
                InterfaceManager manager = interfaceManagerService.getOne(id);
                if (Objects.isNull(manager)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
                }
            }
        } catch (Exception e) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
        }

        try {
            interfaceManagerService.stopUseInterface(ids);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("interface_manager", "interface_name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("stopUse Interface Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, MessageEnum.SYS_ERROR);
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
            List<String> titleList = interfaceManagerService.titleList();
            excelFile(response, titleList, excelPojo.getExcleList(), "fileTemplate/template.xlsx");
        } catch (Exception e) {
            logger.error("excelExport interfaceManager.xlsx Error={}", e.getMessage());
        }
    }

    /**
     * 导出全部数据
     *
     * @param response
     * @param request
     */
    @PostMapping("/excelExportAll")
//    
    
    public void excelExportAll(InterfaceManagerQuery query, HttpServletResponse response, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            List<Integer> orgIds = null;
            if (query.getOrgId() != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user);
            } else {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            }
            List<InterfaceManager> interfaceList = interfaceManagerService.getAllList(orgIds, query);
            List<List<Object>> excleList = new ArrayList<List<Object>>();
            for (InterfaceManager manager : interfaceList) {
                List<Object> list = new ArrayList<Object>();
                list.add(manager.getDeviceName());
                list.add(manager.getDeviceIp());
//                list.add(manager.getInterfaceName());
//                list.add(manager.getInterfaceStatus() != null ? (manager.getInterfaceStatus() == 1 ? "UP" : "DOWN") : "");
                list.add(manager.getInterfaceIp());
                list.add(StringUtils.isNotBlank(manager.getProbeNames()) ? manager.getProbeNames() : "");
                String status = manager.getStatus();
                if (StringUtils.isNotBlank(status)) {
                    status = "1".equals(status) ? localeMessage.getMessage("interfaceManager.enable") : localeMessage.getMessage("interfaceManager.deactivate");
                }
                list.add(status);
                excleList.add(list);
            }
            List<String> titleList = interfaceManagerService.titleList();
            excelFile(response, titleList, excleList, "fileTemplate/template.xlsx");
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("excelExportAll interfaceManager.xlsx Error={}", e.getMessage());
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

        excelFile(response, null, new ArrayList<>(), interfaceManagerService.getTemplateFileName());

    }

    /**
     * 导入excel
     *
     * @param files
     * @return
     */
    @PostMapping("/readExcel")
//    
    
    public Result<VExcel> readExcel(HttpServletRequest request, MultipartFile files, @RequestParam(value = "probeId", required = false) String probeId) throws ServiceException {
        fileFormatCheck("xlsx", files);
        Result result = new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            if (StringUtils.isBlank(probeId)) {
                result.setCode(MessageEnum.FAIL.code());
                result.setMsg(localeMessage.getMessage("interfaceManager.MDTPCBE"));
                return result;
            }

            //解析excel数据
            List<List<Object>> excleList = interfaceManagerService.getExcleList(files);
            //获取表头
            List<Object> title = excleList.get(1);
            //验证模板
            boolean flag = interfaceManagerService.checkTitleList(title);
            if (!flag) {
                throw new ParamException(localeMessage.getMessage("backup.DNMTTPDTT"));
            }
            //移除表头
            excleList.remove(0);
            excleList.remove(0);
            //补全空数据
            excleList = interfaceManagerService.makeUp(title, excleList);
            //检查数据
            VExcel excelPojo = interfaceManagerService.checkdataList(title, excleList, probeId);

            //检查数据是否存在
            interfaceManagerService.checkRepeat(excelPojo, probeId, user.getOrgId());

            result.setData(excelPojo);
        } catch (ParamException e) {
            result.setCode(MessageEnum.FAIL.code());
            result.setMsg(e.getMessage());
            logger.info("repeat-readExcel,error={}", e.getMessage());

        } catch (IOException e) {
            result.setMsg(MessageEnum.SYS_ERROR.lable());
            result.setCode(MessageEnum.SYS_ERROR.code());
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
            List<String> titleList = interfaceManagerService.getTitleList();
            //添加备注项
            titleList.add(localeMessage.getMessage("interfaceManager.ErrorDetails"));
            List<List<Object>> repeatVoList = new LinkedList<>();
            for (List<Object> list : excelPojo.getRepeatVoList()) {
                if (list.size() > titleList.size()) {
                    list.remove(list.size() - 1);
                }
                repeatVoList.add(list);
            }
            excelFile(response, titleList, repeatVoList, "fileTemplate/template.xlsx");
        } catch (Exception e) {
            logger.error("repeatExcelExport interfaceManager.xlsx Error={}", e.getMessage());
        }
    }

    /**
     * 保存excel数据
     *
     * @param jsonStr
     * @param request
     * @return
     */
    @PostMapping("/readExcelSave")
//    
    
    
    public Result<?> readExcelSave(String jsonStr, String probeId
            , HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            InterfaceManager manager = new InterfaceManager();
            manager.setCreatorId(user.getId());
            manager.setCreateTime(new Date());
            manager.setOrgId(user.getOrgId());
            manager.setProbeId(probeId);
            JSONObject jsonObject = JSON.parseObject(jsonStr);
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            if (Objects.isNull(excelPojo)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("interfaceManager.DataCannotBe"));
            }
            interfaceManagerService.excelAdds(excelPojo.getExcleList(), manager);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("readExcelSave interfaceManager.xlsx Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }

    private void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        response.setContentType("application/vnd.ms-excel;charset=UTF-8");
        response.setHeader("Content-disposition", "attachment;filename=interfaceManager.xlsx");
        OutputStream os = response.getOutputStream();
        File file = null;
        try {
            file = ResourceUtils.getFile(ResourceUtils.CLASSPATH_URL_PREFIX + filename);
        } catch (Exception e) {
            logger.error("GetResource[ClassPathResource] interfaceManager.xlsx  Error={}", e.getMessage());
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

    private String checkMustParams(InterfaceManager interfaceManager) {

        String error = CheckParamsUtils.nullFilter(interfaceManager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

//        error = CheckParamsUtils.checkString2(interfaceManager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"));
//        if (StringUtils.isNotBlank(error)) {
//            return localeMessage.getMessage("interfaceManager.PEDN");
//        }

//        error = CheckParamsUtils.checkStringSpace(interfaceManager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"));
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

        error = CheckParamsUtils.checkStringLength(interfaceManager.getDeviceName(), localeMessage.getMessage("deviceDiscover.DeviceName"), 50);
        if (StringUtils.isNotBlank(error)) {
            return error;
        }


//        error = CheckParamsUtils.nullFilter(interfaceManager.getInterfaceName(), "接口名称");
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }
//        if(StringUtils.isEmpty(interfaceManager.getInterfaceName())){
//            return "请输入接口名称";
//        }
//
//        error = CheckParamsUtils.checkString2(interfaceManager.getInterfaceName(), "接口名称");
//        if (StringUtils.isNotBlank(error)) {
//            return "请输入接口名称";
//        }
//
//        error = CheckParamsUtils.checkStringSpace(interfaceManager.getInterfaceName(), "接口名称");
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }
//
//        error = CheckParamsUtils.checkStringLength(interfaceManager.getInterfaceName(), "接口名称", 50);
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

        error = CheckParamsUtils.nullFilter(interfaceManager.getInterfaceIp(), localeMessage.getMessage("interfaceManager.InterfaceIP"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(interfaceManager.getInterfaceIp(), localeMessage.getMessage("interfaceManager.InterfaceIP"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        if (!IPCheckUtil.isCorrectIp(interfaceManager.getInterfaceIp())) {
            return localeMessage.getMessage("interfaceManager.PETCII");
        }

        if (StringUtils.isNotBlank(interfaceManager.getDeviceIp())) {
            error = CheckParamsUtils.nullFilter(interfaceManager.getInterfaceIp(), localeMessage.getMessage("deviceDiscover.deviceIp"));
            if (StringUtils.isNotBlank(error)) {
                return error;
            }

            error = CheckParamsUtils.sqlOrHtmlFilter(interfaceManager.getInterfaceIp(), localeMessage.getMessage("deviceDiscover.deviceIp"));
            if (StringUtils.isNotBlank(error)) {
                return error;
            }

            if (!IPCheckUtil.isCorrectIp(interfaceManager.getInterfaceIp())) {
                return localeMessage.getMessage("deviceDiscover.PETCDI");
            }
        }

        // ipv6 简写模式
        if(StringUtils.isNotBlank(interfaceManager.getInterfaceIp())){
            interfaceManager.setInterfaceIp(IpVerify.getShortIPv6(interfaceManager.getInterfaceIp()));
        }
        if(StringUtils.isNotBlank(interfaceManager.getDeviceIp())){
            interfaceManager.setDeviceIp(IpVerify.getShortIPv6(interfaceManager.getDeviceIp()));
        }

        error = CheckParamsUtils.nullFilter(interfaceManager.getProbeId(), localeMessage.getMessage("interfaceManager.DialTestProbe"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(interfaceManager.getProbeId(), localeMessage.getMessage("interfaceManager.DialTestProbe"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        List<SysGether> sysGethers = interfaceManagerService.findSysGether();
        if (!CollectionUtils.isEmpty(sysGethers)) {
            SysGether gether = sysGethers.stream().filter(sysGether -> {
                return interfaceManager.getProbeId().contains(sysGether.getCode());
            }).findFirst().orElse(null);

            if (gether == null) {
                return localeMessage.getMessage("interfaceManager.PETCP");
            }
        }
        //验证探针id + 接口ip 是否已存在
        if(interfaceManagerService.verifyUnique(interfaceManager) > 0){
            return localeMessage.getMessage("interfaceManager.TSPAE");
        }

        return "";
    }

}
