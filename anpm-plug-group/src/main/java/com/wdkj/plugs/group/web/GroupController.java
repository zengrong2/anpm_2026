package com.wdkj.plugs.group.web;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.github.miemiedev.mybatis.paginator.domain.Paginator;
import com.wdkj.plugs.core.annotate.BusinessLocaleHandle;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.group.service.IGroupService;
import com.wdkj.plugs.model.bo.GroupQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SysDialConfig;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.character.ChineseCharacterUtil;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.enu.BusinessFunctionsLanguageType;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.string.StringUtils;




import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @作者: liuxf
 * @创建时间: 2021/3/17<br>
 */
@RestController
@RequestMapping(value = "/group")

public class GroupController extends MController {
	@Autowired
	private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(GroupController.class);
    @Autowired
    private IGroupService groupService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    private IOrgQueryService orgQueryService;

    /**
     * 列表查询
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/list")
//    
    
    
    public Result<?> list(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request, String isLog) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            String error = CheckParamsUtils.checkStringSql(groupQuery.getKeywords(), null);
            if (org.apache.commons.lang3.StringUtils.isNotBlank(error)) {
                return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
            }

            if (Objects.nonNull(groupQuery.getOrgId())) {
                error = CheckParamsUtils.nullFilter(groupQuery.getOrgId(), null);
                if (org.apache.commons.lang3.StringUtils.isNotBlank(error)) {
                    return new Result<>(MessageEnum.SUCCESS, new PageList(Collections.EMPTY_LIST, new Paginator(pageNo, pageSize, 0)));
                }
            }

            PageList<Map<String, Object>> list = groupService.list(user, groupQuery, pageNo, pageSize);
            Integer queryListState = groupQuery.getQueryListState();
            if (Objects.isNull(queryListState)) {
                for (Map<String, Object> org : list) {
                    String name = StringUtils.defaultIfBlank(org.get("name").toString(), "");
                    org.put("pinyin", ChineseCharacterUtil.getLowerCase(name, true));
                }

                // 使用拼音排序
                Collections.sort(list, new Comparator<Map<String, Object>>() {
                    @Override
                    public int compare(Map<String, Object> o1, Map<String, Object> o2) {
                        try {
                            String pinyin1 = StringUtils.defaultIfBlank(o1.getOrDefault("pinyin", "").toString(), "");
                            String pinyin2 = StringUtils.defaultIfBlank(o2.getOrDefault("pinyin", "").toString(), "");
                            return pinyin1.compareTo(pinyin2);
                        } catch (Exception e) {
                            return 0;
                        }
                    }
                });
            }
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query SpecialData List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //    
    
    @PostMapping("/add")
    public Result<?> save(Group group, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (group == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            //验证参数
            String paramsResult = checkParams(group);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.FAIL, paramsResult);
            }
//            group.setOrgId(user.getOrgId());
            group.setCreatorId(user.getId());
            //验证名称是否重复
            boolean isHasName = groupService.isHasName(group);
            if (isHasName) {
                return new Result<>(MessageEnum.NAME_REPEAT, MessageEnum.NAME_REPEAT.lable());
            }
            groupService.save(group);
            LogContent data = new LogContent();
            data.setId(group.getId() != null ? String.valueOf(group.getId()) : "");
            data.setName(group.getName());
            return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("Save is Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //    
    
    @PostMapping("/update")
    
    public Result<?> update(Group group, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (group == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.PARAMETER_ERROR.lable());
            }
            if (Objects.isNull(group.getId())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PleaseEnterId"));
            }
            if (group.getId() < 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            // 处理多空格名称，将连续多空格合并为一个
            String name = group.getName();
            if (!Objects.isNull(name)) {
                group.setName(name.replaceAll("\\p{Z}+", " "));
            }
            //验证参数
            String paramsResult = checkParams(group);
            if (StringUtils.isNotEmpty(paramsResult)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, paramsResult);
            }
            Group bean = groupService.getById(group.getId());
            if (bean == null) {
                return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
            }
//            group.setOrgId(bean.getOrgId());
            //验证名称是否重复
            boolean isHasName = groupService.isHasName(group);
            if (isHasName) {
                return new Result<>(MessageEnum.NAME_REPEAT, MessageEnum.NAME_REPEAT.lable());
            }
            groupService.update(group);
            LogContent data = new LogContent();
            data.setId(group.getId() != null ? String.valueOf(group.getId()) : "");
            data.setName(group.getName());
            return new Result<>(MessageEnum.SUCCESS_UPDATE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("update is Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 验证参数
     *
     * @param group
     * @return
     */
    private String checkParams(Group group) {

        //验证分组名称
        String error = CheckParamsUtils.nullFilter(group.getName(), localeMessage.getMessage("group.GroupName"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        if (Objects.isNull(group.getOrgId())) {
            return localeMessage.getMessage("VirtHostOrgVerify.NotEmpty");
        }

        /*String pattern = ".*[*?!！&￥$%^#,/@\";；:><\\]\\[}{\\-=+_\\\\|》《【】.。，、'？’‘“”~`）].*$";
        if (Pattern.matches(pattern, group.getName())) {
            return localeMessage.getMessage("group.PETCGN");
        }*/

        error = CheckParamsUtils.sqlOrHtmlFilterContainsSpecialChars(group.getName(), localeMessage.getMessage("group.GroupName"));
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        error = CheckParamsUtils.checkStringLength(group.getName(), localeMessage.getMessage("group.GroupName"), 50);
        if (StringUtils.isNotEmpty(error)) {
            return error;
        }

        if (org.apache.commons.lang3.StringUtils.isNotBlank(group.getRemarks())) {
            error = CheckParamsUtils.sqlOrHtmlFilterContainsSpecialChars(group.getRemarks(), localeMessage.getMessage("group.describe"), 400);
            if (StringUtils.isNotEmpty(error)) {
                return error;
            }
        }

        return "";
    }

    @PostMapping("/delete")
//	
    
    
    public Result<?> delete(String ids) {
        try {

            //验证分组名称
            String error = CheckParamsUtils.nullFilter(ids, "id");
            if (StringUtils.isNotEmpty(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }

            error = CheckParamsUtils.sqlOrHtmlFilter(ids, "id");
            if (StringUtils.isNotEmpty(error)) {
                return new Result<>(MessageEnum.FAIL, error);
            }
            //判断是否能被删除
            Result<?> result = groupService.delValidationGroup(ids);
            if (result.getCode() != MessageEnum.SUCCESS.code()) {
                return result;
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("group_info", "name", "id", ids));
            groupService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS_DETELE, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("delete groupData Error => ", e);
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 分组下的snmp任务列表
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/groupSnmpList")
    
    
    public Result<?> groupSnmpList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.groupSnmpList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 分组下的拨测列表
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/groupDialList")
    
    
    public Result<?> groupDialList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.groupDialList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupDialList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 分组下的专线列表
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/groupSpecList")
    
    
    public Result<?> groupSpecList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<SpecialData> list = groupService.groupSpecList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupDialList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //移除任务
    @PostMapping("/delTask")
    
    
    public Result<?> delTask(String ids, Integer taskType, Integer groupId) {
        try {
            Result<?> result = taskParamValidate(ids, taskType, groupId);
            if (result != null) {
                return result;
            }
            groupService.delTask(ids, taskType, groupId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("delTask Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    //分组中添加任务
    @PostMapping("/addTask")
    
    
    public Result<?> addTask(String ids, Integer taskType, Integer groupId) {
        try {
            Result<?> result = taskParamValidate(ids, taskType, groupId);
            if (result != null) {
                return result;
            }
            //判断中继或者拨测任务是否删除
            boolean isDel = groupService.isDelTaskByIds(ids, taskType);
            if (isDel) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.TASK_OBJ_IS_DELETE.lable());
            }
            groupService.addTask(ids, taskType, groupId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("addTask Error={}", e.getMessage());
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    private Result<?> taskParamValidate(String ids, Integer taskType, Integer groupId) {
        //验证描述
        String error = CheckParamsUtils.nullFilter(ids, localeMessage.getMessage("group.DialTestTask"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = CheckParamsUtils.sqlOrHtmlFilter(ids, localeMessage.getMessage("group.DialTestTask"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = CheckParamsUtils.nullFilter(groupId, localeMessage.getMessage("group.groupId"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = CheckParamsUtils.nullFilter(taskType, localeMessage.getMessage("group.TaskType"));
        if (StringUtils.isNotEmpty(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        if (taskType != FIGURE_2 && taskType != FIGURE_1 && taskType != FIGURE_5 && taskType != FIGURE_6) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.PETCTT"));
        }


        if (taskType == 1) {
            try {
                List<Integer> idList = ListUtils.StringToList(ids);
                for (Integer id : idList) {
                    SnmpDevInfo snmpDevInfo = groupService.getSnmpById(id);
                    if (snmpDevInfo == null) {
                        throw new ServiceException(localeMessage.getMessage("group.PETCRTI"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.PETCRTI"));
            }
        } else if (taskType == 2) {
            try {
                List<Integer> idList = ListUtils.StringToList(ids);
                for (Integer id : idList) {
                    SysDialConfig probeTaskById = groupService.getProbeTaskById(id);
                    if (probeTaskById == null) {
                        throw new ServiceException(localeMessage.getMessage("group.PETCDTTI"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.PETCDTTI"));
            }
        }else if(taskType == 6){
            try {
                List<Integer> idList = ListUtils.StringToList(ids);
                for (Integer id : idList) {
                    Device devInfo = groupService.getDeviceById(id);
                    if (devInfo == null) {
                        throw new ServiceException(localeMessage.getMessage("group.PETCRTI"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.PETCRTI"));
            }
        }else {
            // 专线
            try {
                List<Integer> idList = ListUtils.StringToList(ids);
                for (Integer id : idList) {
                    SpecialData specialData = groupService.getSpecDataById(id);
                    if (specialData == null) {
                        throw new ServiceException(localeMessage.getMessage("group.SPECDATA"));
                    }
                }
            } catch (Exception e) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("group.SPECDATA"));
            }
        }
        return null;
    }


    /**
     * snmp查询
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/snmpList")
    
    
    public Result<?> snmpList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.snmpList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query SpecialData List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    @PostMapping("/deviceList")
//    @ApiOperation(value = "api.snmpQuery", tags = "api.GroupManagement", httpMethod = "POST")
//    @ApiImplicitParams({
//            @ApiImplicitParam(name = "pageNo", paramType = "query", dataType = "int", required = true, value = "当前页数，以1开始", example = "0"),
//            @ApiImplicitParam(name = "pageSize", paramType = "query", dataType = "int", required = true, value = "每页显示记录数", example = "10")
//    })
//    public Result<?> deviceList(@ApiIgnore Integer pageNo, @ApiIgnore Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
    public Result<?> deviceList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.deviceList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query SpecialData List Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 专线任务查询
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/specList")
    
    
    public Result<?> specList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<SpecialData> list = groupService.specList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query dialList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 拨测任务查询
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/dialList")
    
    
    public Result<?> dialList(Integer pageNo, Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.dialList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query dialList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 根据用户所属机构或者选择机构获取下拉分组列表
     */
    @PostMapping("/groupList")
    
    public Result<?> groupList(HttpServletRequest request, Integer orgId) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (orgId == null) {
            // 根据用户的机构获取分组
            orgId = user.getOrgId();
        }
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
        try {
            List<Group> list = groupService.groupListByOrgIdAll(orgIds);
            if (!CollectionUtils.isEmpty(list)) {
                list.forEach(group -> {
                    String name = StringUtils.defaultIfBlank(group.getName(), "");
                    group.setPinyin(ChineseCharacterUtil.getLowerCase(name, true));
                });
                // 使用拼音排序
                Collections.sort(list, new Comparator<Group>() {
                    @Override
                    public int compare(Group o1, Group o2) {
                        try {
                            String pinyin1 = StringUtils.defaultIfBlank(o1.getPinyin(), "");
                            String pinyin2 = StringUtils.defaultIfBlank(o2.getPinyin(), "");
                            return pinyin1.compareTo(pinyin2);
                        } catch (Exception e) {
                            return 0;
                        }
                    }
                });
            }
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query dialGroupList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 根据用户所属机构或者选择机构获取下拉分组列表
     */
    @PostMapping("/groupAllList")
    
    public Result<?> groupAllList(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        try {
            List<Group> list = groupService.groupAllList();
            if (!CollectionUtils.isEmpty(list)) {
                list.forEach(group -> {
                    String name = StringUtils.defaultIfBlank(group.getName(), "");
                    group.setPinyin(ChineseCharacterUtil.getLowerCase(name, true));
                });
                // 使用拼音排序
                Collections.sort(list, new Comparator<Group>() {
                    @Override
                    public int compare(Group o1, Group o2) {
                        try {
                            String pinyin1 = StringUtils.defaultIfBlank(o1.getPinyin(), "");
                            String pinyin2 = StringUtils.defaultIfBlank(o2.getPinyin(), "");
                            return pinyin1.compareTo(pinyin2);
                        } catch (Exception e) {
                            return 0;
                        }
                    }
                });
            }
            return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query dialGroupList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 分组下的设备列表
     *
     * @param pageNo
     * @param pageSize
     * @param groupQuery
     * @param request
     * @return
     */
    @PostMapping("/groupDeviceList")
   /* @ApiOperation(value = "api.snmpQuery", tags = "api.GroupManagement", httpMethod = "POST")
    @ApiImplicitParams({
            @ApiImplicitParam(name = "pageNo", paramType = "query", dataType = "int", required = true, value = "当前页数，以1开始", example = "0"),
            @ApiImplicitParam(name = "pageSize", paramType = "query", dataType = "int", required = true, value = "每页显示记录数", example = "10")
    })*/
//    public Result<?> groupDeviceList(@ApiIgnore Integer pageNo, @ApiIgnore Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
    public Result<?> groupDeviceList(Integer pageNo,Integer pageSize, GroupQuery groupQuery, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, Object>> list = groupService.groupDeviceList(user, groupQuery, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

}
