package com.wdkj.plugs.phystopo.web;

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
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.PhysicTopologyNotesQuery;
import com.wdkj.plugs.model.po.PathTopologyCoordinate;
import com.wdkj.plugs.model.po.PhysTopology;
import com.wdkj.plugs.model.po.TopoDefUser;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.device.DeviceQuery;
import com.wdkj.plugs.model.vo.PhysicTopologyNotesVo;
import com.wdkj.plugs.model.vo.VLLDPVo;
import com.wdkj.plugs.model.vo.topo.PhyTopoCoordinate;
import com.wdkj.plugs.phystopo.service.IPhysTopoService;
import com.wdkj.plugs.phystopo.service.IPhysicTopologyNotesService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.enu.MessageEnum;




import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import java.util.*;

import static com.wdkj.plugs.utils.constant.BaseConstant.COMMA;
import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_200;


/**
 * @ClassName PathTopoController
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/physTopo")

public class PhysTopoController extends MController {

    private static Logger logger = LoggerFactory.getLogger(PhysTopoController.class);

    @Autowired
    private IPhysTopoService physTopoService;
    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;
    @Autowired
    public IOrgQueryService orgQueryService;
    @Resource
    private IPhysicTopologyNotesService physicTopologyNotesService;
    @Autowired
    private LocaleMessage localeMessage;


    /**
     * 获取路径拓扑列表
     *
     * @param request
     * @param pageNo
     * @param pageSize
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/6/24
     */
    @PostMapping("/getPhysTopoListPage")
    
    
    public Result<?> getPhysTopoListPage(HttpServletRequest request, Integer pageNo, Integer pageSize) {
        try {
            String lable = MessageEnum.LOGIN_NO.lable();
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = Arrays.asList(user.getOrgId());
            Integer creatorId = null;
//            Integer roleRange = user.getRoleRange();
//            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
//                if (Role.AUTH_PERM_ALL == roleRange) {
//                    orgIds = user.getOrg().getChildrenIds();
//                } else if (Role.AUTH_PERM_ORG == roleRange) {
//                    orgIds = new ArrayList<>();
//                    orgIds.add(user.getOrgId());
//                } else {
//                    creatorId = user.getId();
//                }
//            }
            PageList<PhysTopology> physTopoList = physTopoService.getPhysTopoListPage(orgIds, creatorId, pageNo, pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(physTopoList, new ArrayList<>(physTopoList), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取所有物理拓扑图
     */
    @PostMapping("/getPhysTopoList")
    
    public Result<?> getPhysTopoList(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
        List<Integer> orgIds = Arrays.asList(user.getOrgId());
        Integer creatorId = null;
//        Integer roleRange = user.getRoleRange();
//        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
//            if (Role.AUTH_PERM_ALL == roleRange) {
//                orgIds = user.getOrg().getChildrenIds();
//            } else if (Role.AUTH_PERM_ORG == roleRange) {
//                orgIds = new ArrayList<>();
//                orgIds.add(user.getOrgId());
//            } else {
//                creatorId = user.getId();
//            }
//        }
        Map<String, Object> map = new HashMap<>(12);
        List<PhysTopology> list = physTopoService.getPhysTopoList(orgIds, creatorId);
        map.put("list", list);
        TopoDefUser def = physTopoService.getDefTopo(user.getId(), 2);
        map.put("def", def);
        return new Result<>(MessageEnum.SUCCESS, map);
    }

    /**
     * 获取所有物理拓扑图
     */
    @PostMapping("/getTopoList")
//    
    
    public Result<?> getTopoList(HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        if (user.getOrgId() == null) {
            return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
        }
//        List<Integer> orgIds = null;
//        Integer creatorId = null;
//        Integer roleRange = user.getRoleRange();
//        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
//            if (Role.AUTH_PERM_ALL == roleRange) {
//                orgIds = user.getOrg().getChildrenIds();
//            } else if (Role.AUTH_PERM_ORG == roleRange) {
//                orgIds = new ArrayList<>();
//                orgIds.add(user.getOrgId());
//            } else {
//                creatorId = user.getId();
//            }
//        }
        Map<String, Object> map = new HashMap<>(12);
        List<Integer> orgIds = Collections.singletonList(user.getOrgId());
        List<PhysTopology> list = physTopoService.getPhysTopoList(orgIds, null);
        map.put("list", list);
        TopoDefUser def = physTopoService.getDefTopo(user.getId(), 2);
        map.put("def", def);
        return new Result<>(MessageEnum.SUCCESS, map);
    }

    /**
     * 修改默认物理拓扑
     *
     * @param request
     * @Return com.wdkj.plugs.core.model.to.Result<?>
     * @date 2021/5/18
     */
    @PostMapping("/updateTopoDefault")
//    
    
    public Result<?> updateTopoDefault(HttpServletRequest request, Integer id, Integer type) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            physTopoService.updateTopoDefault(id, user.getId(), type);
            LogContent data = new LogContent();
            data.setId(id != null ? String.valueOf(id) : "");
            data.setName(sysAuditLogQueryService.queryNameById("physic_topology", "topology_name", "id", id + ""));
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-updatePathTopo Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 获取对应物理拓扑
     *
     * @param topoId id
     */
    @PostMapping("/getPhysTopoById")
//    
    
    public Result<?> getPhysTopoById(Integer topoId) {
        PhysTopology physTopology = physTopoService.getPhysTopoById(topoId);
        return new Result<>(MessageEnum.SUCCESS, physTopology);
    }

    /**
     * 获取设备端口连接的设备
     *
     * @param devId 设备id
     */
    @PostMapping("/getLLDPLinksById")
    
    public Result<?> getLLDPLinksById(Integer devId) {
        List<VLLDPVo> physTopology = physTopoService.getLLDPLinksById(devId);
        return new Result<>(MessageEnum.SUCCESS, physTopology);
    }

    /**
     * 获取中继设备list
     *
     * @param devName
     * @param devIp
     */
    /*@PostMapping("/snmptaskList")
    public Result<?> snmptaskList(HttpServletRequest request, String devName, String devIp, String topoId) {
        try {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = new ArrayList<>();
                orgIds.add(user.getOrgId());
            } else {
                creatorId = user.getId();
            }
        }
        if (orgIds == null) {
            orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        }
        List<Map<String, String>> list = physTopoService.snmptaskList(devName, devIp, topoId, orgIds, creatorId);
        return new Result<>(MessageEnum.SUCCESS, list);
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }*/
    @PostMapping("/snmptaskList")
    public Result<?> snmptaskList(HttpServletRequest request,  @RequestBody DeviceQuery query) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = new ArrayList<>();
                    orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            if (orgIds == null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            }
            PageList<Device> list = physTopoService.snmptaskListTemp(query,orgIds, creatorId);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    @PostMapping("/snmptaskListPage")
    public Result<?> snmptaskListPage(HttpServletRequest request, String devName, String devIp, String topoId, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = new ArrayList<>();
                    orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            if (orgIds == null) {
                orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
            }
            PageList<Map<String, String>> list = physTopoService.snmptaskListPage(devName, devIp, topoId, orgIds, creatorId,pageNo,pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 获取中继设备list
     *
     * @param devName
     * @param devIp
     */
    /*@PostMapping("/snmptaskDelList")
    public Result<?> snmptaskDelList(HttpServletRequest request, String devName, String devIp, String topoId, Integer pageNo, Integer pageSize) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Map<String, String>> list = physTopoService.snmptaskDelListPage(devName, devIp, topoId,pageNo,pageSize);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), pageSize));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }*/

    @PostMapping("/snmptaskDelList")
    public Result<?>  snmptaskDelList(HttpServletRequest request, @RequestBody DeviceQuery query) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PageList<Device> list = physTopoService.snmptaskDelListPageTemp(query);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(list, new ArrayList<>(list), query.getPageSize()));
        } catch (Exception e) {
            logger.error("Query groupSnmpList Error={}", e.getMessage());
            e.printStackTrace();
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }

    /**
     * 更新
     *
     * @param topology 参数
     */
    @PostMapping("/saveOrUpdate")
    public Result<?> saveOrUpdate(@Validated({ValidationOrder.class}) @ModelAttribute PhysTopology topology, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user.getId() != null) topology.setCreatorId(user.getId());
        if (user.getOrgId() != null) topology.setOrgId(user.getOrgId());
        try {
            physTopoService.saveOrUpdate(topology);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        LogContent data = new LogContent();
        data.setId(topology.getId() != null ? String.valueOf(topology.getId()) : "");
        data.setName(topology.getTopologyName());
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 新增
     *
     * @param topology 参数
     */
    @PostMapping("/save")
    public Result<?> save(PhysTopology topology, HttpServletRequest request) throws ServiceException {
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        String error = validateParam(topology);
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        List<PhysTopology> physTopologyAll = physTopoService.getPhysTopoByName(topology.getTopologyName(), user.getOrgId());
        if (!CollectionUtils.isEmpty(physTopologyAll)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.nameExists"));
        }
        try {
            physTopoService.saveOrUpdate(topology);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        LogContent data = new LogContent();
        data.setId(topology.getId() != null ? String.valueOf(topology.getId()) : "");
        data.setName(topology.getTopologyName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }


    /**
     * 新增子图-查询
     *
     * @param topology 参数
     */
    @PostMapping("/queryChildren")
    
    public Result<?> queryChildren(PhysTopology topology, String topologyName, HttpServletRequest request) throws ServiceException {
        // 1、参数校验
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        Integer orgId = user.getOrgId();
        if (user.getOrgId() == null) {
            orgId = user.getOrgId();
        }
        Integer creatorId = topology.getCreatorId();

//        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
        // 2、获取可添加子图（排除已有子图和自己）
        List<PhysTopology> childrenPhysTopologys = physTopoService.getPhysTopoChildById(topology.getId(), topologyName, Arrays.asList(orgId), null);

        return new Result<>(MessageEnum.SUCCESS, childrenPhysTopologys, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }


    @PostMapping("/queryChildrenPage")

    public Result<?> queryChildrenPage(PhysTopology topology, String topologyName, HttpServletRequest request) throws ServiceException {
        // 1、参数校验
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        Integer orgId = user.getOrgId();
        if (user.getOrgId() == null) {
            orgId = user.getOrgId();
        }
        /*Integer creatorId = topology.getCreatorId();*/

//        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(orgId, user);
        // 2、获取可添加子图（排除已有子图和自己）
        PageList<PhysTopology> childrenPhysTopologys = physTopoService.getPhysTopoChildByIdPage(topology.getId(), topologyName, Arrays.asList(orgId), null,topology.getPageNo(),topology.getPageSize());
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(childrenPhysTopologys, new ArrayList<>(childrenPhysTopologys), topology.getPageSize()));
    }

    /**
     * 刪除子图-查询
     *
     * @param topology 参数
     */
    @PostMapping("/queryDelChildren")
    
    public Result<?> queryDelChildren(PhysTopology topology, HttpServletRequest request) throws ServiceException {
        // 1、参数校验
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        List<PhysTopology> childrenPhysTopologys = physTopoService.getPhysTopoChild(topology.getId(), null, topology.getTopologyName());
        return new Result<>(MessageEnum.SUCCESS, childrenPhysTopologys, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @PostMapping("/queryDelChildrenPage")
    public Result<?> queryDelChildrenPage(PhysTopology topology, HttpServletRequest request) throws ServiceException {
        // 1、参数校验
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        PageList<PhysTopology> childrenPhysTopologys = physTopoService.getPhysTopoChildPage(topology.getId(), null, topology.getTopologyName(),topology.getPageNo(),topology.getPageSize());
        return new Result<>(MessageEnum.SUCCESS, super.toMyPage(childrenPhysTopologys, new ArrayList<>(childrenPhysTopologys), topology.getPageSize()));

    }

    /**
     * 新增子图-保存
     *
     * @param topology 拓扑图
     */
    @PostMapping("/saveChildren")
    
    public Result<?> saveChildren(@RequestBody PhysTopology topology, HttpServletRequest request) throws ServiceException {
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }

        if (ObjectUtils.isEmpty(topology.getChildrenId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectSubgraph"));
        }
        PhysTopology physTopoById = physTopoService.getPhysTopoById(topology.getId());
        if (ObjectUtils.isEmpty(physTopoById)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
        }
        try {
            String[] strings = topology.getChildrenId().stream()
                    .map(Object::toString)
                    .toArray(String[]::new);
            Integer physTopoByIds = physTopoService.getPhysTopoByIds(strings);
            if (physTopoByIds != topology.getChildrenId().size()) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NOT_DATA_REFRESH.lable());
            }
            physTopoService.saveChildren(topology, topology.getChildrenId());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        return new Result<>(MessageEnum.SUCCESS, logData(topology, localeMessage.getMessage("phytopo.addSubgraph")), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 重置物理拓扑图页面
     *
     * @param topology 拓扑图
     */
    @PostMapping("/delCoo")
    
    public Result<?> updateCoo(@RequestParam Integer id, @RequestParam Integer topId, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user == null) {
            return new Result<>(MessageEnum.LOGIN_NO);
        }
        PhysTopology physTopology = new PhysTopology();
        physTopology.setId(id);
        physTopology.setTopId(topId);
        physTopoService.delPhyCoo(physTopology,user.getId());
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 删除子图
     *
     * @param topology 父拓扑图
     * @param topology 子图
     */
    @PostMapping("/delChildren")
    
    public Result<?> deleteChildren(@RequestBody PhysTopology topology, HttpServletRequest request) throws ServiceException {
        User user = loginCheck(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }
        if (ObjectUtils.isEmpty(topology.getId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectTopology"));
        }
        if (ObjectUtils.isEmpty(topology.getChildrenId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectMoveTopology"));
        }
        PhysTopology physTopoById = physTopoService.getPhysTopoById(topology.getId());
        if (ObjectUtils.isEmpty(physTopoById)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
        }
        try {
            int i = physTopoService.delChildren(topology, topology.getChildrenId());
            if (i == 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
            }
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        return new Result<>(MessageEnum.SUCCESS, logData(topology, localeMessage.getMessage("phytopo.moveSubgraph")), EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 安全审计日志，移出子图、添加子图封装内容
     *
     * @param topology
     * @param tab
     * @return
     */
    private LogContent logData(PhysTopology topology, String tab) {

        LogContent data = new LogContent();
        String topologyName = sysAuditLogQueryService.queryNameById("physic_topology", "topology_name", "id", topology.getId() + "");
        String topologyChildrenNames = sysAuditLogQueryService.queryNameByIdsList("physic_topology", "topology_name", "id", topology.getChildrenId());
        data.setName(topologyName + tab + topologyChildrenNames);
        return data;
    }

    private String validateParam(PhysTopology topology) {

        String error = CheckParamsUtils.nullFilter(topology.getTopologyName(), localeMessage.getMessage("phytopo.topoName"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(topology.getTopologyName(), localeMessage.getMessage("phytopo.topoName"), 20);
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.checkStringSql(topology.getTopologyName(), localeMessage.getMessage("phytopo.topoName"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }
        error = CheckParamsUtils.checkNewStrContainsSpecialChars(topology.getTopologyName(), localeMessage.getMessage("phytopo.topoName"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }
        if (StringUtils.isNotBlank(topology.getRemark())) {
            if (topology.getRemark().length() > FIGURE_200) {
                return localeMessage.getMessage("phytopo.field200");
            }

        }

        return "";
    }

    /**
     * 新增
     *
     * @param topology 参数
     */
    @PostMapping("/update")
    
    public Result<?> update(PhysTopology topology, HttpServletRequest request) {
        User user = Context.getCurrentUser(request);
        if (user.getId() != null) {
            topology.setCreatorId(user.getId());
        }
        if (user.getOrgId() != null) {
            topology.setOrgId(user.getOrgId());
        }

        String error = CheckParamsUtils.nullFilter(topology.getId(), "id");
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        error = validateParam(topology);
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
        PhysTopology physTopoById = physTopoService.getPhysTopoById(topology.getId());
        if (ObjectUtils.isEmpty(physTopoById)) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
        }
        List<PhysTopology> physTopologyAll = physTopoService.getPhysTopoByName(topology.getTopologyName(), user.getOrgId());
        if (!CollectionUtils.isEmpty(physTopologyAll) && physTopologyAll.size() > 1) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.nameExists"));
        }

        try {
            physTopoService.saveOrUpdate(topology);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
        LogContent data = new LogContent();
        data.setId(topology.getId() != null ? String.valueOf(topology.getId()) : "");
        data.setName(topology.getTopologyName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 逻辑删除
     *
     * @param ids
     */
    @PostMapping("/delTaskById")
//    
    
    public Result<?> delTaskById(HttpServletRequest request, String ids) {
        LogContent data = new LogContent();
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }
            if (!ids.contains(COMMA)) {
                PhysTopology physTopoById = physTopoService.getPhysTopoById(Integer.valueOf(ids));
                if (ObjectUtils.isEmpty(physTopoById)) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
                }
            }
            String[] idss = ids.split(",");
            Integer ent = physTopoService.getPhysTopoByIds(idss);
            if (ent != idss.length) {
                return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("phytopo.tryAgain"));
            }

            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("physic_topology", "topology_name", "id", ids));
            physTopoService.delTaskById(ids);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    /**
     * 增加topo对象
     *
     * @param ids
     */
    @PostMapping("/addTopoDev")
    
    public Result<?> addTopoDev(HttpServletRequest request, String ids, String topoId, Boolean isadd) {
        try {
            User user = Context.getCurrentUser(request);
            List<Integer> orgIds = null;
            Integer creatorId = null;
            Integer roleRange = user.getRoleRange();
            if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
                if (Role.AUTH_PERM_ALL == roleRange) {
                    orgIds = user.getOrg().getChildrenIds();
                } else if (Role.AUTH_PERM_ORG == roleRange) {
                    orgIds = new ArrayList<>();
                    orgIds.add(user.getOrgId());
                } else {
                    creatorId = user.getId();
                }
            }
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectTopology"));
            }
            // 控制添加设备控制在 500个以内
            List<String> deviceIds = ListUtils.StringToListStr(ids);
            if (deviceIds.size() > BaseConstant.FIGURE_5000) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectTopologyDevice"));
            }
            PhysTopology physTopoById = physTopoService.getPhysTopoById(Integer.valueOf(topoId));
            if (ObjectUtils.isEmpty(physTopoById)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
            }
            // 判断已经存在了，加上前端新选择
            int count = physTopoService.getDeviceCountByTopoId(Integer.valueOf(topoId));
            if(count + deviceIds.size() > BaseConstant.FIGURE_5000) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectTopologyDevice"));
            }
            return physTopoService.addTopoDev(ids, topoId, isadd, user, Arrays.asList(user.getOrgId()), creatorId);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 更新物理拓扑图坐标
     *
     * @param phyTopoCoordinate
     */
    @PostMapping("/updateCoos")
    
    public Result<?> updateCoos(HttpServletRequest request, @RequestBody @Validated List<PhyTopoCoordinate> phyTopoCoordinate) {
        User user = Context.getCurrentUser(request);
        List<Integer> orgIds = null;
        Integer creatorId = null;
        Integer roleRange = user.getRoleRange();
        if (!Constants.ADMIN_ACCOUNT.equalsIgnoreCase(user.getUserName())) {
            if (Role.AUTH_PERM_ALL == roleRange) {
                orgIds = user.getOrg().getChildrenIds();
            } else if (Role.AUTH_PERM_ORG == roleRange) {
                orgIds = new ArrayList<>();
                orgIds.add(user.getOrgId());
            } else {
                creatorId = user.getId();
            }
        }
        physTopoService.updateCoo(phyTopoCoordinate, orgIds);
        return new Result<>(MessageEnum.SUCCESS);
    }

//    /**
//     * 更新物理拓扑图坐标
//     *
//     * @param phyTopoCoordinate
//     */
//    @PostMapping("/updateCoo")
//    
//    public Result<?> updateCoo(@RequestBody @Validated PhyTopoCoordinate phyTopoCoordinate) {
//        List<PhyTopoCoordinate> objects = new ArrayList<>();
//        objects.add(phyTopoCoordinate);
//        physTopoService.updateCoo(objects);
//        return new Result<>(MessageEnum.SUCCESS);
//    }

    /**
     * 移出topo对象
     *
     * @param ids
     */
    @PostMapping("/delTopoDev")
    
    public Result<?> delTopoDev(HttpServletRequest request, String ids, String topoId, Boolean isadd) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (StringUtils.isEmpty(ids)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectTopology"));
            }
            PhysTopology physTopoById = physTopoService.getPhysTopoById(Integer.valueOf(topoId));
            if (ObjectUtils.isEmpty(physTopoById)) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.dataDeleted"));
            }
            return physTopoService.addTopoDev(ids, topoId, isadd, user, null, null);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 校验名称唯一性
     *
     * @param id
     * @param name
     */
    @PostMapping("/checkTopologyName")
    
    public Result<?> checkTopologyName(Integer id, String name, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            PhysTopology topology = physTopoService.getPhysTopo(id, name, user);
            if (topology != null) {
                return new Result<>(MessageEnum.FAIL);
            }
        } catch (Exception e) {
            logger.error("pathTopo-checkTopologyName Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询备注
     *
     * @param query
     */
    @PostMapping("/queryNotes")
    
    public Result<?> queryNotes(@RequestBody PhysicTopologyNotesQuery query, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            query.setUserId(user.getId());
            query.setKey(query.getTopId() + "_" + query.getTopoId());
            PhysicTopologyNotesVo topology = physicTopologyNotesService.query(query);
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
     * 保存备注
     *
     * @param notesVo
     */
    @PostMapping("/saveNotes")
    
    public Result<?> saveNotes(@RequestBody @Validated PhysicTopologyNotesVo notesVo, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            notesVo.setKey(notesVo.getTopId() + "_" + notesVo.getTopoId());
            notesVo.setUserId(user.getId());
            notesVo.setNotes(StringUtils.defaultIfBlank(notesVo.getNotes(), ""));
            physicTopologyNotesService.save(notesVo);
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }
}
