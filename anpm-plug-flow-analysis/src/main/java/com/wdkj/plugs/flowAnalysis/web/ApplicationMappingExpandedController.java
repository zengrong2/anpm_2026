package com.wdkj.plugs.flowAnalysis.web;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.flowAnalysis.service.IApplicationMappingExpandedServer;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.sflow.ApplicationMappingExpandedQuery;
import com.wdkj.plugs.model.po.sflow.ApplicationMapping;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.ArrayList;
import java.util.List;

/**
 * @class: DeviceController
 * @description: 映射管理
 * @author: lh
 * @create: 2023-02-28 16:57
 **/

@RestController
@RequestMapping("/flowanalysis/applicationMapping")

public class ApplicationMappingExpandedController extends MController {

    @Resource
    private LocaleMessage localeMessage;
    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private IApplicationMappingExpandedServer applicationMappingExpandedServer;

    private static Logger logger = LoggerFactory.getLogger(ApplicationMappingExpandedController.class);


    
    @PostMapping("/list")
    public Result<?> list(@RequestBody ApplicationMappingExpandedQuery query, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
//        Integer orgId = query.getOrgId();
//        if (query.getOrgId() == null) {
//            orgId = user.getOrgId();
//        }
//        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
//        query.setOrgIds(orgIds);
        PageList<ApplicationMapping> list = applicationMappingExpandedServer.page(query);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));

    }

    
    @PostMapping("/add")
    public Result<?> add(@Validated({ValidationOrder.class}) @RequestBody ApplicationMapping mappingExpanded, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            mappingExpanded.checkParam();
            mappingExpanded.setOrgId(user.getOrgId());
            //保存用户输入的值
            applicationMappingExpandedServer.add(mappingExpanded);
        } catch (Exception e) {
            logger.error("操作失败error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    
    @PostMapping("/update")
    public Result<?> update(
            @Validated({ValidationOrder.class, UpdateGroups.class}) @RequestBody ApplicationMapping mappingExpanded,
            HttpServletRequest request) {

        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            mappingExpanded.checkParam();
            mappingExpanded.setOrgId(user.getOrgId());
            applicationMappingExpandedServer.update(mappingExpanded);
        } catch (Exception e) {
            logger.error("操作失败error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }


    
    @GetMapping("/get")
    public Result<?> get(String id, HttpServletRequest request) {

        User user = Context.getCurrentUser(request);

        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (id == null) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
        }
        ApplicationMapping data = applicationMappingExpandedServer.getById(id);
        return new Result<>(MessageEnum.SUCCESS, data);
    }


    
    @PostMapping("/delete")
    public Result<?> delete(@RequestBody ApplicationMappingExpandedQuery query, HttpServletRequest request) {
        try {
            User user = loginCheck(request);
            if (CollectionUtils.isEmpty(query.getIds())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            //数据有效性校验
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            Result<?> result = applicationMappingExpandedServer.checkIsExistData(orgIds,query.getIds());
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            applicationMappingExpandedServer.delete(query.getIds());
        } catch (Exception e) {
            logger.error("操作失败error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

        return new Result<>(MessageEnum.SUCCESS);
    }

    
    @PostMapping("/excelExport")
    public void excelExport(ApplicationMappingExpandedQuery query,
                            HttpServletRequest request,
                            HttpServletResponse response) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new ParamException(localeMessage.getMessage("backup.NotLoggedIn"));
            }
            //校验组织id,不为空，获取所有子集
//            List<Integer> orgIds = getOrgIds(query.getOrgId(), user);
//            query.setOrgIds(orgIds);
            if (CollectionUtils.isEmpty(query.getIds())) {
                applicationMappingExpandedServer.exportAllData(response, query, user);
            } else {
                applicationMappingExpandedServer.exportSelectData(response, query, user);
            }
        } catch (Exception e) {
            logger.error("excelExportAll deviceInfo.xlsx Error=", e);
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
            applicationMappingExpandedServer.download(response);
        } catch (Exception e) {
            logger.error("download templeate deviceInfo.xlsx  Error={}", e.getMessage());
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
            //校验组织id,不为空，获取所有子集
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            VExcel excelPojo = applicationMappingExpandedServer.readExcel(file, user, request,orgIds);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL, StringUtils.isNotBlank(e.getMessage()) ? e.getMessage() : MessageEnum.SYS_ERROR.lable());
        }
    }

    /**
     * 重复excel数据导出
     *
     * @param response
     * @param jsonStr
     * @return
     */
    @PostMapping("/repeatExcelExport")
    
    
    public void repeatExcelExport(HttpServletResponse response, String jsonStr) {
        try {
            if (StringUtils.isBlank(jsonStr)) {
                jsonStr = "{}";
            }
            applicationMappingExpandedServer.repeatExcelExport(response, jsonStr);
        } catch (Exception e) {
            logger.error("download templeate xlsx  Error: ", e);
        }
    }

    /**
     * 保存excel数据
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/readExcelSave")
    
    
    public Result<?> readExcelSave(String jsonStr, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            if (StringUtils.isBlank(jsonStr)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            JSONObject jsonObject = JSON.parseObject(jsonStr);
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            applicationMappingExpandedServer.adds(excelPojo.getExcleList(), request, user);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("readExcelSave Error:", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }
}
