package com.wdkj.plugs.virt.web;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.model.po.Role;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.model.bo.VirtHostConfigDeleteVo;
import com.wdkj.plugs.model.bo.VirtHostConfigQuery;
import com.wdkj.plugs.model.bo.VirtHostConfigUpdateStateVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigCreateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigUpdateVo;
import com.wdkj.plugs.model.vo.virt.VirtHostConfigVo;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.enu.EnumTypeHandleUtils;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.virt.service.IVirtHostConfigExcelService;
import com.wdkj.plugs.virt.service.IVirtHostConfigService;
import com.wdkj.plugs.virt.service.impl.VirtHostConfigUploadFileServiceImpl;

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
import java.util.Objects;

/**
 * <p>
 * 虚拟机配置 前端控制器
 * </p>
 *
 * @author zhengxingquan
 * @since 2023-11-28
 */
@RestController
@RequestMapping("/virt/hostConfig")

@Validated
public class VirtHostConfigController extends MController {

    private static final Logger logger = LoggerFactory.getLogger(VirtHostConfigController.class);

    @Resource
    private IVirtHostConfigService virtHostConfigService;

    @Resource
    private IVirtHostConfigExcelService virtHostConfigExcelService;

    @Resource
    private IOrgQueryService orgQueryService;


    @PostMapping("/page/list")
    
    public Result<?> page(@RequestBody VirtHostConfigQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (query.getOrgId() != null) {
                query.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user));
                query.setOrgId(null);
            } else {
                List<Integer> orgIds = null;
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    }
                }
                query.setOrgIds(orgIds);
            }
            PageList<VirtHostConfigVo> page = virtHostConfigService.page(user, query);
            return new Result<>(MessageEnum.SUCCESS,
                    super.toMyPage(page, new ArrayList<>(page), query.getPageSize()));
        } catch (Exception e) {
            logger.error("VirtHostConfigController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/list")
    
    public Result<?> list( HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            List<VirtHostConfigVo> dataList = virtHostConfigService.list(orgIds);
            return new Result<>(MessageEnum.SUCCESS, dataList);
        } catch (Exception e) {
            logger.error("VirtHostConfigController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }


    }

    
    @GetMapping("/info/{id}")
    public Result<VirtHostConfigVo> getInfoById(@PathVariable("id") Integer id) {
        VirtHostConfigVo data = virtHostConfigService.getInfoById(id);
        return new Result<>(MessageEnum.SUCCESS, data);
    }


    @PostMapping("/add")
    
    public Result<Integer> add(@Validated VirtHostConfigCreateVo vo, HttpServletRequest request,
                               @RequestParam(value = "serverPublicKeyFile", required = false) MultipartFile serverPublicKeyFile,
                               @RequestParam(value = "clientPublicKeyFile", required = false) MultipartFile clientPublicKeyFile,
                               @RequestParam(value = "clientPrivateKeyFile", required = false) MultipartFile clientPrivateKeyFile) {
        try {
            vo.checkParam();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VirtHostConfigUploadFileServiceImpl.ServerFile file = new VirtHostConfigUploadFileServiceImpl.ServerFile();
            file.setClientPrivateKeyFile(clientPrivateKeyFile);
            file.setServerPublicKeyFile(serverPublicKeyFile);
            file.setClientPublicKeyFile(clientPublicKeyFile);
            virtHostConfigService.add(user, vo, file);
            return new Result<>(MessageEnum.SUCCESS_OPEARATION);
        } catch (Exception e) {
            logger.error("VirtHostConfigController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }

    }


    @PostMapping("/update")
    
    public Result<Integer> update(@Validated VirtHostConfigUpdateVo vo, HttpServletRequest request,
                                  @RequestParam(value = "serverPublicKeyFile", required = false) MultipartFile serverPublicKeyFile,
                                  @RequestParam(value = "clientPublicKeyFile", required = false) MultipartFile clientPublicKeyFile,
                                  @RequestParam(value = "clientPrivateKeyFile", required = false) MultipartFile clientPrivateKeyFile) {
        try {
            vo.checkParam();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VirtHostConfigUploadFileServiceImpl.ServerFile file = new VirtHostConfigUploadFileServiceImpl.ServerFile();
            file.setClientPrivateKeyFile(clientPrivateKeyFile);
            file.setServerPublicKeyFile(serverPublicKeyFile);
            file.setClientPublicKeyFile(clientPublicKeyFile);
            virtHostConfigService.update(user, vo,file);
            return new Result<>(MessageEnum.SUCCESS_OPEARATION);
        } catch (Exception e) {
            logger.error("VirtHostConfigController List Error : ", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    
    @PostMapping("/delete")
    
    public Result<Integer> delete(@RequestBody @Validated VirtHostConfigDeleteVo vo) {
        vo.checkParam();
        virtHostConfigService.delete(vo.getIds());
        return new Result<>(MessageEnum.SUCCESS);
    }

    
    @PostMapping("/enable")
    
    public Result<Integer> enable(@RequestBody @Validated VirtHostConfigUpdateStateVo vo) {
        vo.checkParam();
        virtHostConfigService.getInfoByIds(vo.getIds());
        virtHostConfigService.updateState(vo);
        return new Result<>(MessageEnum.SUCCESS);
    }


    
    @PostMapping("/disabled")
    
    public Result<Integer> disabled(@RequestBody @Validated VirtHostConfigUpdateStateVo vo) {
        vo.checkParam();
        virtHostConfigService.updateState(vo);
        virtHostConfigService.getInfoByIds(vo.getIds());
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 模板下载
     */
    @PostMapping("/uploadFile")
    
    public void downloadFile(@RequestParam("file") MultipartFile file) {
        try {
            virtHostConfigService.uploadile(file);
        } catch (Exception e) {
            logger.error("download templeate sysDialConfig.xlsx  Error=>", e);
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
            virtHostConfigExcelService.downloadImportTemplateFile(response);
        } catch (Exception e) {
            logger.error("download templeate sysDialConfig.xlsx  Error=>", e);
        }
    }

    /**
     * excel数据导出
     *
     * @return
     */
    @PostMapping("/excelExport")
    
    public void excelExport(HttpServletRequest request, HttpServletResponse response, String ids) throws Exception {
        User user = Context.getCurrentUser(request);
        try {
            VirtHostConfigQuery query = new VirtHostConfigQuery();
            if (StringUtils.isNotBlank(ids)) {
                query.setIds(ListUtils.StringToList(ids));
            }
            if (query.getOrgId() != null) {
                query.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(query.getOrgId(), user));
                query.setOrgId(null);
            } else {
                List<Integer> orgIds = null;
                Integer roleRange = user.getRoleRange();
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        orgIds = user.getOrg().getChildrenIds();
                    }
                }
                query.setOrgIds(orgIds);
            }
            virtHostConfigExcelService.exportSelectData(response, user, query);
        } catch (Exception e) {
            logger.error("导出excel异常：error=>", e);
        }
    }

    /**
     * 导入excel
     *
     * @param files
     * @return
     */
    @PostMapping("/readExcel")
    
    public Result<?> readExcel(MultipartFile files, HttpServletRequest request) {
        try {
            fileFormatCheck("xlsx", files);
            if (Objects.isNull(files)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VExcel excelPojo = virtHostConfigExcelService.readExcel(files, user);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("readExcel Error：", e);
            return new Result<>(MessageEnum.FAIL, EnumTypeHandleUtils.getMessage("probeTask.ERTPCTTF"));
        }
    }

    /**
     * 重复excel数据导出
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/repeatExcelExport")
    
    @Deprecated
    public void repeatExcelExport(HttpServletResponse response,
                                  String jsonStr) throws Exception {

        try {
            VExcel excelPojo = JsonUtils.json2pojo(jsonStr, VExcel.class);
            virtHostConfigExcelService.exportRepeatExcel(response, excelPojo);
        } catch (Exception e) {
            logger.error("导出excel异常：error=>", e);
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

            if (StringUtils.isBlank(jsonStr)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, MessageEnum.PARAMETER_ERROR.lable());
            }

            VExcel excelPojo = JsonUtils.json2pojo(jsonStr, VExcel.class);
            if (Objects.isNull(excelPojo) || CollectionUtils.isEmpty(excelPojo.getExcleList())) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_SUCCESS_ENPTY_ERROR.lable());
            }

            virtHostConfigExcelService.adds(excelPojo, user);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("probe readExcelSave Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


}
