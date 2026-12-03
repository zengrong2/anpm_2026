package com.wdkj.plugs.sysgether.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.NotLoginException;
import com.wdkj.plugs.model.bo.SysGetherQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import com.wdkj.plugs.sysgether.service.ISysGetherService;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 采集器管理
 */
@RestController
@RequestMapping("/sys/gether")

public class SysGetherController extends MController {
    private static Logger logger = LoggerFactory.getLogger(SysGetherController.class);

    @Autowired
    private ISysGetherService sysGetherService;

    @Autowired
    private IOrgQueryService orgQueryService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @PostMapping("/list")
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_GETHER_QUERY)
    public Result<?> list(Integer pageNo, Integer pageSize,
                          SysGetherQuery sysGetherQuery, HttpServletRequest request, String isLog) {
        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (sysGetherQuery.getOrgId() != null) {
                sysGetherQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(sysGetherQuery.getOrgId(), user));
            } else {
                sysGetherQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user));
            }
            PageList<VSysGetherVo> list = sysGetherService.list(user, sysGetherQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VSysGetherVo>(list), pageSize));
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("Query sysGether List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/listByDepart")
//    
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_GETHER_QUERY)
    public Result<?> listByDepart(Integer pageNo, Integer pageSize,
                                  SysGetherQuery sysGetherQuery, HttpServletRequest request) {
        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            Integer orgId = sysGetherQuery.getOrgId();
            if (orgId == null) {
                orgId = user.getOrgId();
            }
            sysGetherQuery.setAuthorizedOrgId(orgId);
//            if (sysGetherQuery.getOrgId() != null) {
//                sysGetherQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(sysGetherQuery.getOrgId(), user));
//            } else {
//                if (user.getOrg().getOrgType() == TypeEnum.TYPE2.code()) {
//                    List<Integer> orgIds = new LinkedList<>();
//                    orgIds.add(user.getOrg().getParentId());
//                    orgIds.add(user.getOrgId());
//                    sysGetherQuery.setOrgs(orgIds);
//                } else {
//                    sysGetherQuery.setOrgs(orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user));
//                }
//            }
            PageList<VSysGetherVo> list = sysGetherService.list(user, sysGetherQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VSysGetherVo>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query sysGether List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    //    
    
    @PostMapping("/add")
//    
    public Result<?> save(SysGether sysGether, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            // 保存用户输入的值
            sysGether.copyAttributeToShow();
            Result<?> result = sysGetherService.validationParam(sysGether);//验证参数
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            sysGether.setCreatorId(user.getId());
            SysGether item = sysGetherService.save(sysGether);
            LogContent data = new LogContent();
            data.setId(item.getId() != null ? String.valueOf(item.getId()) : "");
            data.setName(item.getName());
//            data.setCode(item.getCode());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("save sysGether Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    //    
    
    @PostMapping("/update")
    
    public Result<?> update(SysGether sysGether) {
        try {
            if (sysGether.getId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.ID_NOT_NULL.lable());
            }
            SysGether bean = sysGetherService.getById(sysGether.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }
            // 保存用户输入的值
            sysGether.copyAttributeToShow();
            Result<?> result = sysGetherService.validationParam(sysGether);//验证参数
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            SysGether item = sysGetherService.update(sysGether, bean);
            LogContent data = new LogContent();
            data.setId(item.getId() != null ? String.valueOf(item.getId()) : "");
            data.setName(item.getName());
//            data.setCode(item.getCode());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("update sysGether Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    //    
    
    @PostMapping("/delete")
    
    public Result<?> delete(String ids) {
        try {
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //判断采集器下有任务不能进行删除
            Result<?> result = sysGetherService.isHasTask(ids);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("sys_gether", "name", "id", ids));
            sysGetherService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            e.printStackTrace();
            logger.error("delete sysGether Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/getList")
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_GETHER_QUERY)
    public Result<?> getList(HttpServletRequest request, Integer type, Integer orgId) {
        try {
            loginCheck(request);
            //获得组织id集合
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new NotLoginException(MessageEnum.LOGIN_NO);
            }
            if (orgId == null) {
                orgId = user.getOrgId();
            }
//            Org org = orgQueryService.findOrgById(orgId);
////           如果是部门 type=2  则查询上级机构的采集器
//            if (Objects.nonNull(org) && org.getOrgType().equals(FIGURE_2)) {
//                orgId = org.getParentId();
//            }
//            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
//            List<VSysGetherVo> list = sysGetherService.getList(orgIds, type);
            List<VSysGetherVo> list = sysGetherService.getAuthorizedOrgList(orgId, type);
            for (VSysGetherVo gether : list) {
                // 替换用户输入的值
                gether.copyAttribute();
                gether.setLabelName(gether.toLabelName());
                // snmp 采集器
                if (gether.getType() == StatusEnum.STATUS2.code()) {
                    // 默认为空，就为 离线状态
                    if (Objects.isNull(gether.getSflowStatus())) {
                        gether.setSflowStatus(StatusEnum.STATUS2.code());
                    }
                    // 处理活跃时间（lastActiveTs，SflowLastActiveTs 那个时间大，就取那个）
                    Integer lastActiveTsLong = gether.getLastActiveTsLong();
                    if (Objects.isNull(lastActiveTsLong)) {
                        lastActiveTsLong = 0;
                    }
                    Integer sflowLastActiveTsLong = gether.getSflowLastActiveTsLong();
                    if (Objects.isNull(sflowLastActiveTsLong)) {
                        sflowLastActiveTsLong = 0;
                    }
                    if (sflowLastActiveTsLong > lastActiveTsLong) {
                        gether.setLastActiveTs(gether.getSflowLastActiveTs());
                    }
                    // 处理状态
                    if (gether.getStatus() == StatusEnum.STATUS1.code() && gether.getSflowStatus() == StatusEnum.STATUS1.code()) {
                        gether.setStatusName(MessageEnum.NORMAL.lable());
                        gether.setStatus(StatusEnum.STATUS1.code());
                    } else {
                        // 最后赋值
                        gether.setStatusName(MessageEnum.OFF_LINE.lable());
                        gether.setStatus(StatusEnum.STATUS2.code());
                    }
                } else {
                    if (gether.getStatus() == StatusEnum.STATUS1.code()) {
                        gether.setStatusName(MessageEnum.NORMAL.lable());
                        gether.setName(gether.getName() + "(" + MessageEnum.NORMAL.lable() + ")");
                    } else {
                        gether.setStatusName(MessageEnum.OFF_LINE.lable());
                        gether.setName(gether.getName() + "(" + MessageEnum.OFF_LINE.lable() + ")");
                    }
                }


//                if (gether.getStatus() == StatusEnum.STATUS1.code()) {
//                    gether.setName(gether.getName() + "(" + MessageEnum.NORMAL.lable() + ")");
//                    gether.setStatusName(MessageEnum.NORMAL.lable());
//                    //gether.setIp(gether.getIp()+"("+MessageEnum.NORMAL.lable()+")");
//                } else {
//                    gether.setName(gether.getName() + "(" + MessageEnum.OFF_LINE.lable() + ")");
//                    gether.setStatusName(MessageEnum.OFF_LINE.lable());
//                    //gether.setIp(gether.getIp()+"("+MessageEnum.OFF_LINE.lable()+")");
//                }
            }
            list = list.stream()
                    .sorted(Comparator.comparing(VSysGetherVo::getId))
                    .collect(Collectors.toList());
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query sysGether List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/findSysGetherVo")
    
    /**/
    public Result<?> findSysGetherVo(HttpServletRequest request, @RequestBody SysGetherQuery sysGetherQuery) {
        try {
            Integer type = sysGetherQuery.getType();
            Integer orgId = sysGetherQuery.getOrgId();
            loginCheck(request);
            //获得组织id集合
            User user = Context.getCurrentUser(request);
            if (user == null) {
                throw new NotLoginException(MessageEnum.LOGIN_NO);
            }
            if (orgId == null) {
                orgId = user.getOrgId();
            }
//            Org org = orgQueryService.findOrgById(orgId);
////           如果是部门 type=2  则查询上级机构的采集器
//            if (Objects.nonNull(org) && org.getOrgType().equals(FIGURE_2)) {
//                orgId = org.getParentId();
//            }
//            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
//            List<VSysGetherVo> list = sysGetherService.getList(orgIds, type);
            List<VSysGetherVo> list = sysGetherService.getAuthorizedOrgList(orgId, type);
            for (VSysGetherVo gether : list) {
                // 替换用户输入的值
                gether.copyAttribute();
                gether.setLabelName(gether.toLabelName());

                // snmp 采集器
                if (gether.getType() == StatusEnum.STATUS2.code()) {
                    // 默认为空，就为 离线状态
                    if (Objects.isNull(gether.getSflowStatus())) {
                        gether.setSflowStatus(StatusEnum.STATUS2.code());
                    }
                    // 处理活跃时间（lastActiveTs，SflowLastActiveTs 那个时间大，就取那个）
                    Integer lastActiveTsLong = gether.getLastActiveTsLong();
                    if (Objects.isNull(lastActiveTsLong)) {
                        lastActiveTsLong = 0;
                    }
                    Integer sflowLastActiveTsLong = gether.getSflowLastActiveTsLong();
                    if (Objects.isNull(sflowLastActiveTsLong)) {
                        sflowLastActiveTsLong = 0;
                    }
                    if (sflowLastActiveTsLong > lastActiveTsLong) {
                        gether.setLastActiveTs(gether.getSflowLastActiveTs());
                    }
                    // 处理状态
                    if (gether.getStatus() == StatusEnum.STATUS1.code() && gether.getSflowStatus() == StatusEnum.STATUS1.code()) {
                        gether.setStatusName(MessageEnum.NORMAL.lable());
                        gether.setStatus(StatusEnum.STATUS1.code());
                    } else {
                        // 最后赋值
                        gether.setStatusName(MessageEnum.OFF_LINE.lable());
                        gether.setStatus(StatusEnum.STATUS2.code());
                    }
                } else {
                    if (gether.getStatus() == StatusEnum.STATUS1.code()) {
                        gether.setStatusName(MessageEnum.NORMAL.lable());
                        gether.setName(gether.getName() + "(" + MessageEnum.NORMAL.lable() + ")");
                    } else {
                        gether.setStatusName(MessageEnum.OFF_LINE.lable());
                        gether.setName(gether.getName() + "(" + MessageEnum.OFF_LINE.lable() + ")");
                    }
                }
//                if (gether.getStatus() == StatusEnum.STATUS1.code()) {
//                    gether.setName(gether.getName() + "(" + MessageEnum.NORMAL.lable() + ")");
//                    gether.setStatusName(MessageEnum.NORMAL.lable());
//                    //gether.setIp(gether.getIp()+"("+MessageEnum.NORMAL.lable()+")");
//                } else {
//                    gether.setName(gether.getName() + "(" + MessageEnum.OFF_LINE.lable() + ")");
//                    gether.setStatusName(MessageEnum.OFF_LINE.lable());
//                    //gether.setIp(gether.getIp()+"("+MessageEnum.OFF_LINE.lable()+")");
//                }
            }
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query sysGether List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }

    @PostMapping("/discoverList")
    
    
    @BusinessLocaleHandle(function = BusinessFunctionsLanguageType.SYS_GETHER_QUERY)
    public Result<?> discoverList(Integer pageNo, Integer pageSize,
                                  SysGetherQuery sysGetherQuery, HttpServletRequest request) {
        try {
            if (pageNo == null || pageSize == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (sysGetherQuery.getOrgId() != null) {
                //获得组织id集合
//                List<Integer> orgIds = new ArrayList<Integer>();
//                Org org = orgQueryService.findOrgById(sysGetherQuery.getOrgId());
//                if (org.getOrgType() == TypeEnum.TYPE1.code()) {//如果是组织，还要查询当前组织下的采集器
//                    orgIds = sysGetherService.getDepartmentOrgIdsByParentId(sysGetherQuery.getOrgId());
//                    orgIds.add(sysGetherQuery.getOrgId());
//                } else {//如果是部门，只查询当前部门的采集器
//                    orgIds = sysGetherService.getDepartmentOrgIdsByParentId(org.getParentId());
//                    orgIds.add(org.getParentId());
//                }
//                sysGetherQuery.setOrgs(orgIds);
                sysGetherQuery.setAuthorizedOrgId(sysGetherQuery.getOrgId());
                PageList<VSysGetherVo> list = sysGetherService.list(user, sysGetherQuery, pageNo, pageSize);
                return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<VSysGetherVo>(list), pageSize));
            } else {
                return new Result<>(MessageEnum.SUCCESS);
            }
        } catch (Exception e) {
            logger.error("Query sysGether List Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL);
        }
    }
}
