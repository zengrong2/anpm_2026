package com.wdkj.plugs.pathtopo.web;

import cn.hutool.core.util.RandomUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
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
import com.wdkj.plugs.core.service.IUserQueryService;
import com.wdkj.plugs.core.support.Context;
import com.wdkj.plugs.core.web.MController;
import com.wdkj.plugs.groups.DefaultGroups;
import com.wdkj.plugs.groups.UpdateGroups;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.BizIPRPortQuery;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.pathtopo.service.IPathTopoService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.json.JsonUtils;




import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;
import java.util.stream.Collectors;


/**
 * @ClassName PathTopoController
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/pathTopo")

public class PathTopoController extends MController {
    @Autowired
    private LocaleMessage localeMessage;

    private static Logger logger = LoggerFactory.getLogger(PathTopoController.class);

    @Autowired
    private IPathTopoService pathTopoService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Resource
    public IOrgQueryService orgQueryService;

    /**
     * 获取路径自动刷新列表
     */
    @PostMapping("/autoRefresh")
    public Result<?> queryAutoRefresh(@RequestParam(value = "md", required = false, defaultValue = "") String md5,
                                      @RequestParam(value = "topologyId", required = false, defaultValue = "0") Integer topologyId,
                                      HttpServletRequest request) {

        if (Objects.isNull(topologyId) || topologyId <= 0) {
            logger.info("参数路劲拓扑ID不能为空");
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
        // 查询数据中的数据
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (StringUtils.isBlank(md5)) {
            return new Result<>(MessageEnum.SUCCESS, "", DigestUtils.md5Hex(RandomUtil.randomString(10)), 0);
        }
        VPathTopologyVo vo = pathTopoService.getPathTopoById(topologyId);
        if (Objects.isNull(vo)) {
            logger.error("路劲拓扑不存在");
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
        List<Integer> taskIds = Lists.newArrayList();
        // 0 分组， 1 任务 ， 2 端到端
        Integer manageMode = vo.getManageMode();
        String value = "";
        if (0 == manageMode) {
            /*String groupIds = vo.getGroupIds();
            taskIds = pathTopoService.queryTaskIdByGroupIds(groupIds);*/
            List<Integer> groupIds = new ArrayList<>();
            if(StringUtils.isNotBlank(vo.getGroupIds())){
                groupIds = Arrays.stream(vo.getGroupIds().split(",")).map(String::trim).map(Integer::parseInt).collect(Collectors.toList());
            }
            value = pathTopoService.queryAlarmListByGroupIds(groupIds);
        } else if (1 == manageMode) {
            String filterTaskId = vo.getFilterTaskId();
            taskIds = pathTopoService.queryTaskIdByTaskIds(filterTaskId);
            if (CollectionUtils.isEmpty(taskIds)) {
                return new Result<>(MessageEnum.NO_TASK_ERROR);
            }
            value = pathTopoService.queryAlarmList(taskIds);
        } else {
            String filterTaskId = vo.getFilterTaskId();
            taskIds = pathTopoService.queryTaskIdByPeerToPeerIds(filterTaskId);
            if (CollectionUtils.isEmpty(taskIds)) {
                return new Result<>(MessageEnum.NO_TASK_ERROR);
            }
            value = pathTopoService.queryAlarmList(taskIds);
        }
        if(StringUtils.isBlank(value)){
            return new Result<>(MessageEnum.SUCCESS, "", md5, 0);
        }
        String newValue = DigestUtils.md5Hex(value);
        if (StringUtils.equalsIgnoreCase(newValue, md5)) {
            return new Result<>(MessageEnum.SUCCESS, "", md5, 0);
        }
        // 需要自动加载一次数据
        return new Result<>(MessageEnum.FAIL, "", newValue, 0);
    }


    /**
     * 获取路径拓扑列表
     *
     * @param request
     * @param pageNo
     * @param pageSize
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopoList")
//


    public Result<?> getPathTopoList(HttpServletRequest request, Integer pageNo, Integer pageSize) {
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
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            PageList<VPathTopologyVo> pathTopoList = pathTopoService.getPathTopoList(orgIds, creatorId, pageNo, pageSize);

            return new Result(MessageEnum.SUCCESS, super.toMyPage(pathTopoList, new ArrayList<>(pathTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 添加路径拓扑
     *
     * @param request
     * @param pathTopology
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/addPathTopo")
//

    public Result<?> addPathTopo(@Validated({ValidationOrder.class, DefaultGroups.class}) @ModelAttribute PathTopology pathTopology, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isBlank(pathTopology.getTopologyName())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("model.PETTMN"));
            }
            if (pathTopology.getTopologyName().length() > 50) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("model.O1CAAFTTMN"));
            }
            /*Integer g = pathTopoService.getgroupByid(pathTopology.getGroupId());
            if (g == 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCG"));
            }*/
            PathTopology p = pathTopoService.getPathTopoByName(pathTopology.getTopologyName());
            if (p != null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("pathtopo.TSTMNAE"));
            }
            pathTopology.setCreatorId(user.getId());
            pathTopology.setOrgId(user.getOrgId());
            pathTopology.setCreateTime(new Date());
            pathTopology.setUpdateTime(new Date());
            pathTopology.setLayoutModel(BaseConstant.STRING_0);
            pathTopoService.addPathTopo(pathTopology);
            LogContent data = new LogContent();
            data.setId(pathTopology.getId() != null ? String.valueOf(pathTopology.getId()) : "");
            data.setName(pathTopology.getTopologyName());
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-addPathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 修改路径拓扑
     *
     * @param request
     * @param pathTopology
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/updatePathTopo")
//

    public Result<?> updatePathTopo(@Validated({ValidationOrder.class, DefaultGroups.class, UpdateGroups.class}) @ModelAttribute PathTopology pathTopology, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            /*Integer g = pathTopoService.getgroupByid(pathTopology.getGroupId());
            if (g == 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("deviceDiscover.PETCG"));
            }*/
            VPathTopologyVo vo = pathTopoService.getPathTopoById(pathTopology.getId());
            if (vo == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            List<PathTopology> pathTopologys = pathTopoService.findPathTopoByNames(pathTopology.getTopologyName());
            if (null != pathTopologys && pathTopologys.size() > 0) {
                for (PathTopology dbPathTopology : pathTopologys) {
                    if (!dbPathTopology.getId().equals(pathTopology.getId())) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("pathtopo.TSTMNAE"));
                    }
                }
            }
            /*if (p!=null && !p.getId().equals(pathTopology.getId())){
                return new Result<>(MessageEnum.FAIL,localeMessage.getMessage("pathtopo.TTMNAE"));
            }*/
            if(StringUtils.isBlank(vo.getLayoutModel())){
                pathTopology.setLayoutModel(BaseConstant.STRING_0);
            }
            pathTopology.setCreatorId(user.getId());
            pathTopology.setOrgId(user.getOrgId());
            pathTopology.setUpdateTime(new Date());
            pathTopoService.updatePathTopo(pathTopology);
            LogContent data = new LogContent();
            data.setId(pathTopology.getId() != null ? String.valueOf(pathTopology.getId()) : "");
            data.setName(pathTopology.getTopologyName());
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-updatePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 修改路径拓扑
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/updateTopoDefault")

    public Result<?> updateTopoDefault(HttpServletRequest request, Integer id, Integer type) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            pathTopoService.updateTopoDefault(id, user.getId(), type);

            return new Result(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("pathTopo-updatePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 修改路径拓扑
     *
     * @param request
     * @param id
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/setFaultPathTopo")


    public Result<?> setFaultPathTopo(Integer id, Integer faultFlag, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            VPathTopologyVo vo = pathTopoService.getPathTopoById(id);
            if (vo == null) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            if (null == faultFlag) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("pathtopo.PPTVTSTFP0N1Y"));
            }
            pathTopoService.setFaultPathTopo(id, faultFlag);
            LogContent data = new LogContent();
            data.setId(id != null ? String.valueOf(id) : "");
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-updatePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查找topo
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getById")

    public Result<?> getById(HttpServletRequest request, String id) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            String[] arr = {id};
            Integer pathTopoByIds = pathTopoService.getPathTopoByIds(arr);
            return new Result(MessageEnum.SUCCESS, pathTopoByIds);
        } catch (Exception e) {
            logger.error("pathTopo-updatePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 删除路径拓扑
     *
     * @param request
     * @param ids
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/deletePathTopo")
//


    public Result<?> deletePathTopo(HttpServletRequest request, String ids) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            String[] idss = ids.split(",");
            Integer ent = pathTopoService.getPathTopoByIds(idss);
            if (ent != idss.length) {
                return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("messageServemail.TSDCIDPTA"));
            }
            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("path_topology", "topology_name", "id", ids));
            pathTopoService.deletePathTopo(ids);
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-deletePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取过滤路径拓扑列表
     *
     * @param request
     * @param pageNo
     * @param pageSize
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getFilterTopoTaskList")


    public Result<?> getFilterPathTopoList(HttpServletRequest request, String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotEmpty(keywords)) {
                keywords = "%" + keywords + "%";
            }
            PageList<VPathTopoTaskVo> pathTopoList = pathTopoService.getFilterTopoTaskList(filterTaskId, groupIds, topologyId, keywords, pageNo, pageSize);

            return new Result(MessageEnum.SUCCESS, super.toMyPage(pathTopoList, new ArrayList<>(pathTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getFilterTopoTaskList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    @PostMapping("/getTaskFilterTopoTaskList")


    public Result<?> getTaskFilterTopoTaskList(HttpServletRequest request, Integer orgId, String filterTaskId, String groupIds,
                                               Integer topologyId, String keywords, Integer pageNo, Integer pageSize, Integer configType) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotEmpty(keywords)) {
                keywords = "%" + keywords + "%";
            }
            List<Integer> orgIds = new LinkedList<>();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }
            if (orgId != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            }
            PageList<VPathTopoTaskVo> pathTopoList = pathTopoService.getTaskFilterTopoTaskList(filterTaskId, groupIds, topologyId, keywords, pageNo, pageSize, orgIds, configType);

            return new Result(MessageEnum.SUCCESS, super.toMyPage(pathTopoList, new ArrayList<>(pathTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getFilterTopoTaskList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取未过滤路径拓扑列表
     *
     * @param request
     * @param pageNo
     * @param pageSize
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopoTaskList")


    public Result<?> getPathTopoTaskList(HttpServletRequest request, String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotEmpty(keywords)) {
                keywords = "%" + keywords + "%";
            }
            PageList<VPathTopoTaskVo> pathTopoList = pathTopoService.getPathTopoTaskList(filterTaskId, groupIds, topologyId, keywords, pageNo, pageSize);

            return new Result(MessageEnum.SUCCESS, super.toMyPage(pathTopoList, new ArrayList<>(pathTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoTaskList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 获取管理类型是任务的未过滤路径拓扑列表
     *
     * @param request
     * @param pageNo
     * @param pageSize
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getTaskPathTopoTaskList")


    public Result<?> getTaskPathTopoTaskList(HttpServletRequest request, Integer orgId, String filterTaskId, String groupIds,
                                             Integer topologyId, String keywords, Integer pageNo, Integer pageSize, Integer configType) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isNotEmpty(keywords)) {
                keywords = "%" + keywords + "%";
            }
            List<Integer> orgIds = new LinkedList<>();
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                }
            }
            if (orgId != null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
            }
            PageList<VPathTopoTaskVo> pathTopoList = pathTopoService.getTaskPathTopoTaskList(filterTaskId, groupIds, topologyId, keywords, pageNo, pageSize, orgIds, configType);

            return new Result(MessageEnum.SUCCESS, super.toMyPage(pathTopoList, new ArrayList<>(pathTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoTaskList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 解除过滤
     *
     * @param request
     * @param ids
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/updateFilterTask")


    public Result<?> updateFilterTask(HttpServletRequest request, Integer topologyId, String ids) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (topologyId == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            if (ids == null) {
                ids = "";
            }
            pathTopoService.updateFilterTask(topologyId, ids);

            LogContent data = new LogContent();
            data.setId(topologyId != null ? String.valueOf(topologyId) : "");
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-updateFilterTask Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    private String checkNumericString(String input) {
        String error = "";
        // 注意：input.matches 这句代码会有报错 。
        // 如果 input 字符串太长了 ， 就会导致 java.lang.StackOverflowError
        if (!input.matches("(\\d+(,\\d+)*)?")) { // 确保非空且不以逗号开始或结束
            error = localeMessage.getMessage("common.ParameterError");
            return error;
        }

        String[] numbers = input.split(",");
        for (int i = 0; i < numbers.length - 1; i++) { // 遍历数组，检查数字之间是否有连续的逗号
            if (numbers[i].isEmpty()) {
                error = localeMessage.getMessage("common.ParameterError");
                return error;
            }
        }
        return error;
    }

    /**
     * 新增过滤
     *
     * @param request
     * @param ids
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/addFilterTask")


    public Result<?> addFilterTask(HttpServletRequest request, Integer topologyId, String ids) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (topologyId == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            if (StringUtils.isBlank(ids)) {
                ids = "";
            } else {
                try {
                    List<Integer> taskIds = ListUtils.StringToList(ids);
                    if (CollectionUtils.isEmpty(taskIds)) {
                        return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("common.ParameterError"));
                    }

                } catch (Exception e) {
                    logger.error("解析ids错误 error=>", e);
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("common.ParameterError"));
                }

            }
            pathTopoService.addFilterTask(topologyId, ids);
            LogContent data = new LogContent();
            data.setId(topologyId != null ? String.valueOf(topologyId) : "");
            return new Result(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-updateFilterTask Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取路径拓扑下拉
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopoPulldown")

    public Result<?> getPathTopoPulldown(HttpServletRequest request) {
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
            Map<String, Object> map = new HashMap<>(2);
            List<Map<String, Object>> list = pathTopoService.getPathTopoPulldown(orgIds, creatorId);
            map.put("list", list);
            TopoDefUser def = pathTopoService.getDefTopo(user.getId(), 1);
            map.put("def", def);
            return new Result(MessageEnum.SUCCESS, map);
        } catch (Exception e) {
            logger.error("pathTopo-updateFilterTask Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取拓扑信息
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopoById")


    public Result<?> getPathTopoById(HttpServletRequest request, Integer id) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            VPathTopologyVo pathTopologyVo = pathTopoService.getPathTopoById(id);

            return new Result(MessageEnum.SUCCESS, pathTopologyVo);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoById Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 获取路径拓扑图
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopoFault")


    public Result<?> getPathTopoFault(HttpServletRequest request, Integer topologyId) {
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
        //查询故障
        List<VFaultIpVo> faultIpVos = pathTopoService.getFaultIpList(orgIds, creatorId, topologyId);
        return new Result(MessageEnum.SUCCESS, faultIpVos);
    }

    @Autowired
    private IUserQueryService userQueryService;

    /**
     * 获取路径拓扑图
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/getPathTopologyResult")
    public Result<?> getPathTopologyResult(HttpServletRequest request, Integer topologyId, Boolean flag, Double width, Double height, Integer pathTopoCoorType, Integer pathtopoType) {
        try {
            if (width == null) {
                width = 1445d;
            }
            if (height == null) {
                height = 556d;
            }
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO.lable());
            }
//            User user = userQueryService.findByUserId(1);
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                } else if (Role.AUTH_PERM_SELF == roleRange) {
                    creatorId = user.getId();
                }
            }
            pathTopoCoorType = null != pathTopoCoorType ? pathTopoCoorType : 0;
            List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            VNodeTopologyResult pathTopologyResult = pathTopoService.getPathTopologyResult(orgIds, creatorId, topologyId, flag, user, width, height, pathTopoCoorType, pathtopoType);
            pathTopologyResult.getNodeList().forEach(
                    node -> {
                        node.setNodeId(delTtl(node.getNodeId()));
                        node.setProbeIp(delTtl(node.getProbeIp()));
                        node.setValue(delTtl(node.getValue()));
                        Set<String> nextIps = node.getNextIps();
                        if (nextIps != null && !nextIps.isEmpty()) {
                            Set<String> newNextIps = new HashSet<>();
                            for (String nextIp : nextIps) {
                                newNextIps.add(delTtl(nextIp));
                            }
                            node.setNextIps(newNextIps);
                        }
                    }
            );
            pathTopoService.pathTopologyResultHandleAliases(pathTopologyResult);
            return new Result<>(MessageEnum.SUCCESS, pathTopologyResult);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 更新布局方式
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2023/3/27
     */
    @PostMapping("/updateLayoutModel")
    /**/


    public Result<?> updateLayoutModel(HttpServletRequest request, Integer topologyId, String layoutModel) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        pathTopoService.updateLayoutModel(topologyId, layoutModel);
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 更新拓扑图前端展示信息方式
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2023/3/27
     */
    @PostMapping("/updateConfigShowField")
    public Result<?> updateConfigShowField(HttpServletRequest request, Integer topologyId, String configShowField) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        pathTopoService.updateConfigShowField(topologyId, configShowField);
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 获取路径拓扑纤维图
     *
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2023/3/27
     */
    @PostMapping("/getPathFibreTopoResult")
    /* */


    public Result<?> getPathFibreTopoResult(HttpServletRequest request, Integer topologyId, Integer pathtopoType) {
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
            // 组装节点集合和对端节点集合
            return pathTopoService.getPathFibreTopoResult(orgIds, creatorId, topologyId, pathtopoType);
        } catch (Exception e) {
            logger.error("pathTopo-getPathFibreTopoResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取路径拓扑图时延丢包流速
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    /*@PostMapping("/getPathTopoData")


    public Result<?> getPathTopoData(HttpServletRequest request, String devIp, String linkIds, String ipList) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isAllBlank(linkIds, ipList)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            VTopoData vTopoData = pathTopoService.getPathTopoData(linkIds, devIp, Arrays.asList(ipList.split(",")));
            return new Result(MessageEnum.SUCCESS, vTopoData);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }*/

    /**
     * 获取路径拓扑图时延丢包流速
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    /*@PostMapping("/getPhysTopoData")

    public Result<?> getPhysTopoData(HttpServletRequest request, String devIp, String linkIds, String preIp, String curIp) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isAllBlank(linkIds, preIp, curIp)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            String[] links = linkIds.split(",");
            String[] preIps = preIp.split(",");
            String[] curIps = curIp.split(",");
            List<Map<String, Object>> list = new ArrayList<>();
            for (int i = 0; i < links.length; i++) {
                Map<String, Object> map = new HashMap<>(12);
                List<String> ipList = new ArrayList<>();
                String ip = preIps[i] + "-" + curIps[i];
                ipList.add(ip);
                VTopoData vTopoData = pathTopoService.getPathTopoData(links[i], devIp, ipList);
                map.put("delay", vTopoData.getDelay());
                map.put("lossRate", vTopoData.getLossRate());
                map.put("flowIntoSpeed", vTopoData.getFlowIntoSpeed());
                map.put("flowOutSpeed", vTopoData.getFlowOutSpeed());
                map.put("preIp", preIps[i]);
                map.put("curIp", curIps[i]);
                map.put("link", links[i]);
                list.add(map);
            }
            return new Result(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }*/


    //设置节点名称端口信息
    private void setIpName(List<VNodesVo> dataList) {
        String functionName = "/bizIpRPort/query";
        BizIPRPortQuery query = new BizIPRPortQuery();
        List<String> ipList = new ArrayList<String>();
        dataList.forEach(node -> {
            if (node.getValue() != null) {
                ipList.add(node.getValue());
            }
        });
        query.setIpList(ipList);
        Result<?> result = null;
        if (result == null || (result.getCode() != MessageEnum.SUCCESS.code())) {
            logger.warn("请求获取ip名称失败！result:{}", result);
            return;
        }
        Object dataObj = result.getData();
        if (dataObj == null) {
            logger.warn("请求获取ip名称失败！dataObj:{}", dataObj);
            return;
        }
        List<BizIpRPort> bizIpRPorts = JsonUtils.jsonToList(JsonUtils.obj2json(dataObj), BizIpRPort.class);
        Map<String, BizIpRPort> ipNameMap = new HashMap<>(12);//ip别名信息
        if (bizIpRPorts != null && !bizIpRPorts.isEmpty()) {
            bizIpRPorts.forEach(bizIpRPort -> {
                if (bizIpRPort != null) {
                    ipNameMap.put(bizIpRPort.getIp() + "_" + bizIpRPort.getOrgId(), bizIpRPort);
                }
            });
        }
        for (VNodesVo vNodesVo : dataList) {
            if (vNodesVo == null || vNodesVo.getType() == null || vNodesVo.getType() == 1) {
                continue;
            }
            BizIpRPort bizIpRPort = ipNameMap.get(vNodesVo.getValue() + "_" + vNodesVo.getOrgId());
            if (bizIpRPort != null) {
                String name = bizIpRPort.getName();
                if (StringUtils.isNotBlank(name)) {
                    vNodesVo.setAliases(name);
                } else {
                    vNodesVo.setAliases(bizIpRPort.getAlias());
                }
            }
        }
    }


    /**
     * 查询拓扑坐标系数
     *
     * @param query
     */
    @PostMapping("/queryPathTopologyCoordinate")

    public Result<?> queryPathTopologyCoordinate(@RequestBody PathTopologyCoordinateQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            query.setUserId(user.getId());
            PathTopologyCoordinate topology = pathTopoService.queryPathTopologyCoordinate(query);
            if (topology != null) {
                return new Result<>(MessageEnum.SUCCESS, topology);
            }
        } catch (Exception e) {
            logger.error("pathTopo-queryNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }


    /**
     * 修改坐标
     *
     * @param pathTopologyCoordinates
     */
    @PostMapping("/savePathTopologyCoordinates")

    public Result<?> savePathTopologyCoordinates(@RequestBody @Validated List<PathTopologyCoordinate> pathTopologyCoordinates, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            pathTopologyCoordinates.forEach(v -> v.setUserId(user.getId()));
//            pathTopologyCoordinates.setUserId(user.getId());
            pathTopoService.savePathTopologyCoordinate(pathTopologyCoordinates);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 修改坐标 单节点接口 前端不好框选
     *
     * @param pathTopologyCoordinate
     */
    @PostMapping("/savePathTopologyCoordinate")

    public Result<?> savePathTopologyCoordinate(@RequestBody @Validated PathTopologyCoordinate pathTopologyCoordinate, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            pathTopologyCoordinate.setUserId(user.getId());
            List<PathTopologyCoordinate> objects = new ArrayList<>();
            objects.add(pathTopologyCoordinate);
            pathTopoService.savePathTopologyCoordinate(objects);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 删除坐标
     *
     * @param pathTopologyCoordinate
     */
    @PostMapping("/deleteNodeCoordinates")
    /**/

    public Result<?> deleteNodeCoordinates(@RequestBody @Validated PathTopologyCoordinate pathTopologyCoordinate, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            pathTopoService.deleteNodeCoordinates(pathTopologyCoordinate);
        } catch (Exception e) {
            logger.error("pathTopo-deleteNodeCoordinates Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询任务列表
     *
     * @param
     */
    @PostMapping("/getTaskList")

    public Result<?> getTaskList(HttpServletRequest request, @RequestBody PathTopoData pathTopoData) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Integer> orgIds = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange || Role.AUTH_PERM_ORG == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_SELF == roleRange) {
            }
        }
        pathTopoData.setOrgIds(orgIds);
        PageList<PathTopoData> pages = pathTopoService.getTaskList(pathTopoData);
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(pages, (ArrayList<PathTopoData>) pages, pathTopoData.getPageSize()));
    }

    /**
     * 修改展示纤维图还是拓扑图展示方式0常规图，1纤维图
     *
     * @param topoFiberOrRoutineModel
     */
    @PostMapping("/updateTopoFiberOrRoutine")
    /**/

    public Result<?> updateTopoFiberOrRoutine(@RequestBody @Validated TopoFiberOrRoutineModel topoFiberOrRoutineModel, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (topoFiberOrRoutineModel.getId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            pathTopoService.updateTopoFiberOrRoutine(topoFiberOrRoutineModel);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @PostMapping("/getTopoFiberOrRoutineById")

    public Result<?> getTopoFiberOrRoutineById(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (id == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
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
            TopoFiberOrRoutineModel topoFiberOrRoutineModel = pathTopoService.getTopoFiberOrRoutineById(id, orgIds, creatorId);
            if (topoFiberOrRoutineModel != null) {
                return new Result<>(MessageEnum.SUCCESS, topoFiberOrRoutineModel);
            }
        } catch (Exception e) {
            logger.error("pathTopo-queryNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 修改纤维图竖向横向
     *
     * @param topoDirectionVerticalTransverse
     */
    @PostMapping("/updateTopoDirectionVerticalTransverse")
    /**/


    public Result<?> updateTopoDirectionVerticalTransverse(@RequestBody @Validated TopoDirectionVerticalTransverse topoDirectionVerticalTransverse, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (topoDirectionVerticalTransverse.getId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            pathTopoService.updateTopoDirectionVerticalTransverse(topoDirectionVerticalTransverse);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 保存路径拓扑缩放节点
     *
     * @param topoHeadEndShowNodeNum
     */
    @PostMapping("/saveTopoHeadEndShowNodeNum")
    /**/

    public Result<?> saveTopoHeadEndShowNodeNum(@RequestBody @Validated TopoHeadEndShowNodeNum topoHeadEndShowNodeNum, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (topoHeadEndShowNodeNum.getId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            pathTopoService.saveTopoHeadEndShowNodeNum(topoHeadEndShowNodeNum);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @PostMapping("/getTopoHeadEndShowNodeNumById")

    public Result<?> getTopoHeadEndShowNodeNumById(Integer id, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (id == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR);
            }
            TopoHeadEndShowNodeNum topoHeadEndShowNodeNum = pathTopoService.getTopoHeadEndShowNodeNumById(id);
            if (topoHeadEndShowNodeNum != null) {
                return new Result<>(MessageEnum.SUCCESS, topoHeadEndShowNodeNum);
            }
        } catch (Exception e) {
            logger.error("pathTopo-queryNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询任务列表
     *
     * @param
     */
    @PostMapping("/getPeerToPeerTaskList")
    /**/

    public Result<?> getPeerToPeerTaskList(HttpServletRequest request, @RequestBody PathTopoData pathTopoData) {

        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO.lable());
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
            Map<String, Object> pages = pathTopoService.getPeerToPeerTaskList(orgIds, creatorId, pathTopoData, user);
            return new Result<>(MessageEnum.SUCCESS, pages);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopologyResult Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    private String delTtl(String s){
        // 删除 ip 中的 TTL数字 信息
        if (s == null) return null;
        // 使用正则表达式替换：TTL 后跟任意个数字 (\\d+)
        return s.replaceAll("TTL\\d+", "");
    }
}
