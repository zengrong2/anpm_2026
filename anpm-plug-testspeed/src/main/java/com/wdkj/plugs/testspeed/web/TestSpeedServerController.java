package com.wdkj.plugs.testspeed.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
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
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.TestSpeedServerConfigureQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.SysLogo;
import com.wdkj.plugs.model.po.TestSpeedServerConfigure;
import com.wdkj.plugs.model.po.TestspeedRecord;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.IconManageVo;
import com.wdkj.plugs.model.vo.TestSpeedServerConfigureVo;
import com.wdkj.plugs.testspeed.service.IPcTestSpeedService;
import com.wdkj.plugs.testspeed.service.ITestSpeedServerService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpSession;
import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;

/**
 * @ClassName TestSpeedController
 * @Description TODO
 * @Author Mr.zr
 * @Date 2024/5/08 15:10
 */
@RestController
@RequestMapping("/testSpeedServer")

public class TestSpeedServerController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(PcTestSpeedController.class);

    @Autowired
    private ITestSpeedServerService testSpeedServerService;

    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    public static final String IMAGE_URL = "/lisence/wifi-report/image/download";

    @PostMapping("/list")
    public Result<?> list(@RequestBody TestSpeedServerConfigureQuery testSpeedServerConfigureQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Integer orgId = testSpeedServerConfigureQuery.getOrgId();
            if (orgId != null){
                testSpeedServerConfigureQuery.setOrgIds(orgQueryService.findChildrenOrgAndDepartById(orgId, user));
            }else{
                if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                    int roleRange = user.getRoleRange().intValue();
                    if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                        testSpeedServerConfigureQuery.setOrgIds(user.getOrg().getChildrenIds());
                    } else if (Role.AUTH_PERM_SELF == roleRange) {
                        testSpeedServerConfigureQuery.setUserId(user.getId());
                    }
                }
            }
            PageList<TestSpeedServerConfigureVo> list = testSpeedServerService.getPageList(testSpeedServerConfigureQuery);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), testSpeedServerConfigureQuery.getPageSize()));
        } catch (Exception e) {
            logger.error("Query legalResourcePool List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/add")
    
    public Result<?> add(@RequestBody TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = testSpeedServerService.checkParam(testSpeedServerConfigure);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return testSpeedServerService.insert(testSpeedServerConfigure,request,user.getId());
        } catch (Exception e) {
            logger.error("insert  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/update")
    
    public Result<?> update(@RequestBody TestSpeedServerConfigure testSpeedServerConfigure, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Result<?> result = testSpeedServerService.checkParam(testSpeedServerConfigure);
            if (result.getCode() != MessageEnum.SUCCESS.code()){
                return result;
            }
            return testSpeedServerService.update(testSpeedServerConfigure,request);
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/delete")
    
    public Result<?> delete(String ids, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(StringUtils.isEmpty(ids)){
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PICBE"));
            }
            return testSpeedServerService.delete(ids);
        } catch (Exception e) {
            logger.error(" delete  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }


    @PostMapping("/getTestSpeedServerConfigureVoById")
    
    
    public Result<?> getTestSpeedServerConfigureVoById(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if(id == null ){
                return new Result<>(MessageEnum.PARAMETER_ERROR,MessageEnum.PARAMETER_ERROR.lable());
            }
            TestSpeedServerConfigureVo testSpeedServerConfigureVo = testSpeedServerService.getTestSpeedServerConfigureVoById(id);
            return new Result<>(MessageEnum.SUCCESS,testSpeedServerConfigureVo);
        } catch (Exception e) {
            logger.error("getDetail  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/disabled")
    
    
    public Result<?> disabled(String ids, Integer status, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
//            Result<?> checkStatusResult = testSpeedServerService.checkTestspeedServerStatus(ids,status);
//            if (checkStatusResult.getCode() != MessageEnum.SUCCESS.code()){
//                return checkStatusResult;
//            }
            testSpeedServerService.updateStatus(ids,status);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("testspeed_server", "name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/startUp")
    
    
    public Result<?> startUp(String ids, Integer status, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
//            Result<?> checkStatusResult = testSpeedServerService.checkTestspeedServerStatus(ids,status);
//            if (checkStatusResult.getCode() != MessageEnum.SUCCESS.code()){
//                return checkStatusResult;
//            }
            testSpeedServerService.updateStatus(ids,status);
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("testspeed_server", "name", "id", ids));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update update  Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL,e.getMessage());
        }
    }

    @PostMapping("/queryLogo")
    
    
    public Result<?> queryLogo(String isFirst) {
        try {
            SysLogo sysLogo = testSpeedServerService.queryLogo(isFirst);
//            如果syslogo中  没有 图片文件  那就把path置null
            if (sysLogo != null) {
                if (Objects.nonNull(sysLogo.getImage())) {
                    sysLogo.setPath(MessageFormat.format(IMAGE_URL, sysLogo.getId()));
                } else {
                    sysLogo.setPath(null);
                }
            }
            return new Result<>(sysLogo);
        } catch (Exception e) {
            logger.error("queryLogo is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("lisence.EIOSL") + e.getMessage());
        }
    }
}
