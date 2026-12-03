package com.wdkj.plugs.phystopo.web;

import cn.hutool.core.util.RandomUtil;
import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.constant.Constants;
import com.wdkj.plugs.core.dao.IDataTableQueryDao;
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
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.groups.ValidationOrder;
import com.wdkj.plugs.model.bo.SpecialIndexQuery;
import com.wdkj.plugs.model.po.PathTopologyCoordinate;
import com.wdkj.plugs.model.po.PhysTopoLinks;
import com.wdkj.plugs.model.po.PhysTopology;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VNodesLocs;
import com.wdkj.plugs.phystopo.service.IPhysTopoLinksService;
import com.wdkj.plugs.phystopo.service.IPhysTopoService;
import com.wdkj.plugs.utils.check.CheckParamsUtils;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.topo.PhyTopoResult;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.apache.commons.codec.digest.DigestUtils;
import org.apache.commons.lang3.StringUtils;
import org.apache.poi.hssf.usermodel.HSSFCellStyle;
import org.apache.poi.hssf.util.HSSFColor;
import org.apache.poi.ss.usermodel.HorizontalAlignment;
import org.apache.poi.ss.usermodel.VerticalAlignment;
import org.apache.poi.ss.usermodel.Workbook;
import org.apache.poi.xssf.usermodel.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;
import org.springframework.util.ResourceUtils;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.*;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_200;
import static com.wdkj.plugs.utils.constant.BaseConstant.MSIE_UP;


/**
 * @ClassName PathTopoController
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:10
 */
@RestController
@RequestMapping("/physTopoLinks")

public class PhysTopoLinksController extends MController {

    private static Logger logger = LoggerFactory.getLogger(PhysTopoController.class);

    @Autowired
    private IPhysTopoLinksService physTopoLinksService;

    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Autowired
    private IPhysTopoService physTopoService;

    @Autowired
    public IOrgQueryService orgQueryService;

    @Autowired
    private LocaleMessage localeMessage;


    /**
     * 获取物理路径自动刷新列表
     */
    @PostMapping("/autoRefresh")
    public Result<?> queryAutoRefresh(@RequestParam(value = "md", required = false, defaultValue = "") String md5,
                                      @RequestParam(value = "topologyId", required = false, defaultValue = "0") Integer topologyId,
                                      @RequestParam(value = "childrenLink", required = false, defaultValue = "") String childrenLink) {

        if (Objects.isNull(topologyId) || topologyId <= 0) {
            logger.info("参数拓扑ID不能为空");
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
        // 查询数据中的数据
        if (StringUtils.isBlank(md5)) {
            return new Result<>(MessageEnum.SUCCESS, "", DigestUtils.md5Hex(RandomUtil.randomString(10)), 0);
        }
        PhysTopology vo = physTopoService.getPhysTopoById(topologyId);
        if (Objects.isNull(vo)) {
            logger.error("拓扑不存在");
            return new Result<>(MessageEnum.IS_NOT_EXIST);
        }
        String value = physTopoService.queryPhysTopoList(topologyId , childrenLink);
        if (StringUtils.isBlank(value)) {
            // 如果查询为null ，就设置成默认值
            value = "_topologyId";
        }
        String newValue = DigestUtils.md5Hex(value);
        if (StringUtils.equalsIgnoreCase(newValue, md5)) {
            return new Result<>(MessageEnum.SUCCESS, "", md5, 0);
        }
        // 需要自动加载一次数据
        return new Result<>(MessageEnum.FAIL, "", newValue, 0);
    }

    /**
     * 修改坐标
     *
     * @param pathTopologyCoordinates
     */
    @PostMapping("/savePhysTopologyCoordinates")

    public Result<?> savePhysTopologyCoordinates(@RequestBody @Validated List<PathTopologyCoordinate> pathTopologyCoordinates, HttpServletRequest request) {
        try {

            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            pathTopologyCoordinates.forEach(v -> v.setUserId(user.getId()));
            physTopoService.savePhysTopologyCoordinate(pathTopologyCoordinates, user.getId());
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 修改坐标 单节点接口 前端不好框选
     *
     * @param pathTopologyCoordinates
     */
    @PostMapping("/savePhysTopologyCoordinate")

    public Result<?> savePhysTopologyCoordinate(@RequestBody @Validated List<PathTopologyCoordinate> pathTopologyCoordinates, HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (!CollectionUtils.isEmpty(pathTopologyCoordinates)) {
                for (PathTopologyCoordinate pathTopologyCoordinate : pathTopologyCoordinates) {
                    pathTopologyCoordinate.setUserId(user.getId());
                }
                physTopoService.savePhysTopologyCoordinate(pathTopologyCoordinates, user.getId());
            }
        } catch (Exception e) {
            logger.error("pathTopo-saveNotes Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询拓扑图数据
     *
     * @param request
     */
    @PostMapping("/getPhysTopologyResult")

    public Result<?> getPhysTopologyResult(HttpServletRequest request,
                                           @RequestBody PhyTopoResult phyTopoResult) {

        if (ObjectUtils.isEmpty(phyTopoResult.getTopoId())) {
            return new Result<>(MessageEnum.SUCCESS);
        }
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            Integer topoId = phyTopoResult.getTopoId();
            Integer runDownTopoId = phyTopoResult.getRunDownTopoId();
            String topId = phyTopoResult.getTopId();
            // 当前机构
            List<Integer> orgIds = Arrays.asList(user.getOrgId());
            Integer creatorId = null;
            Map<String, Object> physTopologyResult = physTopoLinksService.getPhysTopologyResult(topId, topoId, orgIds, creatorId, false, runDownTopoId, phyTopoResult.getWidth(), phyTopoResult.getHeight(), user.getId(), phyTopoResult.getPathTopoCoorType());
            return new Result<>(MessageEnum.SUCCESS, physTopologyResult);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error=>", e);
            return new Result<>(MessageEnum.FAIL);
        }
    }

    /**
     * 查询拓扑图数据
     *
     * @param
     */
    @PostMapping("/updateLinks")

    public Result<?> updateLinks(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
//            List<Integer> orgIds = null;
//            Integer creatorId = null;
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
            List<Integer> orgIds = Arrays.asList(user.getOrgId());
            physTopoLinksService.updateLinks(user, orgIds, null);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询设备ip
     *
     * @param devId 设备id
     */
    @PostMapping("/queryDevPort")

    public Result<?> queryDevPort(HttpServletRequest request, Integer devId, Integer type, String portId) {
        List<Map<String, String>> list = physTopoLinksService.queryDevPort(devId, type, portId);
        return new Result<>(MessageEnum.SUCCESS, list, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }


    /**
     * 线路的保存或者修改
     *
     * @param link
     */
    @PostMapping("/saveOrUpdate")
//

    public Result<?> saveOrUpdate(HttpServletRequest request, @Validated({ValidationOrder.class}) @ModelAttribute PhysTopoLinks link) {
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
        try {
            if (link.getId() == null) {
                Integer lin = physTopoLinksService.getLinksByIP(link.getDevIp(), link.getPeerIp(), link.getDevPortId(), link.getPeerPortId(), orgIds, creatorId);
                if (lin > 0) {
                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.lineExists"));
                }
            }

            link.copyAttributeToShow();

            //处理ipv6
            link.setDevIp(IpVerify.getShortIPv6(link.getDevIp()));
            link.setPeerIp(IpVerify.getShortIPv6(link.getPeerIp()));
            link.setManualState(1);


            physTopoLinksService.saveOrUpdate(link, user.getOrgId(), user.getId());
            LogContent data = new LogContent();
            data.setId(link.getId() != null ? String.valueOf(link.getId()) : "");
            data.setName(link.getLinkName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    /**
     * 线路新增
     *
     * @param link
     */
    @PostMapping("/save")

    public Result<?> save(HttpServletRequest request, @RequestBody PhysTopoLinks link) {

//        String error = validateParam(link);
//        if (StringUtils.isNotBlank(error)) {
//            return new Result<>(MessageEnum.FAIL, error);
//        }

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
        if (ObjectUtils.isEmpty(link.getDevPort()) || ObjectUtils.isEmpty(link.getPeerPort())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectPort"));
        }
        if (link.getDevId().equals(link.getPeerId())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.differentDevice"));
        }
        if (ObjectUtils.isEmpty(link.getDevPort()) || ObjectUtils.isEmpty(link.getPeerPort())) {
            return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectPort"));
        }

        try {
            // 允许重复选择
            // 2025年5月16日15:43:46
//            if (link.getId() == null) {
//                Integer lin = physTopoLinksService.getLinksByIP(link.getDevIp(), link.getPeerIp(), link.getDevPort(), link.getPeerPort(), Arrays.asList(user.getOrgId()), creatorId);
//                if (lin > 0) {
//                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.lineExists"));
//                }
//            }
//
//            String s1 = physTopoLinksService.getLinksByPortId(link.getDevId(), link.getPeerId(), link.getDevPort(), link.getPeerPort(), String.valueOf(user.getOrgId()));
//            if (!ObjectUtils.isEmpty(s1)) {
//                String portId = link.getDevPort();
//                String name = physTopoLinksService.getPortInfoById(portId);
//                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.device") + (link.getDevName() == null ? " -- " : link.getDevName()) + localeMessage.getMessage("phytopo.port") + name + localeMessage.getMessage("phytopo.used"));
//            }
//            String s2 = physTopoLinksService.getLinksByPortId(link.getPeerId(), link.getDevId(), link.getPeerPort(), link.getDevPort(), String.valueOf(user.getOrgId()));
//            if (!ObjectUtils.isEmpty(s2)) {
//                String portId = link.getPeerPort();
//                String name = physTopoLinksService.getPortInfoById(portId);
//                return new Result<>(MessageEnum.FAIL, StringUtils.defaultIfBlank(link.getPeerName(),"") + localeMessage.getMessage("phytopo.port") + name + localeMessage.getMessage("phytopo.used"));
//            }


            link.copyAttributeToShow();

            //处理ipv6
            link.setDevIp(IpVerify.getShortIPv6(link.getDevIp()));
            link.setPeerIp(IpVerify.getShortIPv6(link.getPeerIp()));
            link.setManualState(1);

            physTopoLinksService.saveOrUpdate(link, user.getOrgId(), user.getId());
            LogContent data = new LogContent();
            data.setId(link.getId() != null ? String.valueOf(link.getId()) : "");
            data.setName(link.getLinkName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    /**
     * 线路新增
     *
     * @param link
     */
    @PostMapping("/update")

    public Result<?> update(HttpServletRequest request, @RequestBody PhysTopoLinks link) {

        String error = CheckParamsUtils.nullFilter(link.getId(), "id");
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }

        error = validateParam(link);
        if (StringUtils.isNotBlank(error)) {
            return new Result<>(MessageEnum.FAIL, error);
        }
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
        link.copyAttributeToShow();

        //处理ipv6
        link.setDevIp(IpVerify.getShortIPv6(link.getDevIp()));
        link.setPeerIp(IpVerify.getShortIPv6(link.getPeerIp()));
        link.setManualState(null);
        try {
            int count = physTopoLinksService.getPhysTopoLinkById(link.getId());
            if (count == 0) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("backup.PETCI"));
            }
            if (ObjectUtils.isEmpty(link.getDevPort()) || ObjectUtils.isEmpty(link.getPeerPort())) {
                return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.selectPort"));
            }
            Long id = link.getId();
            PhysTopoLinks linkById = physTopoLinksService.getLinkById(id);
            // 原端口
            String devPortId = linkById.getDevPortId();
            String peerPortId = linkById.getPeerPortId();
            // 更新端口
            String devPort = String.valueOf(link.getDevPort());
            String peerPort = String.valueOf(link.getPeerPort());
            // 允许重复选择
            // 2025年5月16日15:43:46

//            if (!devPortId.equals(devPort)) {
//                String s1 = physTopoLinksService.getLinksByPortId(link.getDevId(), link.getPeerId(), link.getDevPort(), link.getPeerPort(), String.valueOf(user.getOrgId()));
//                if (!ObjectUtils.isEmpty(s1)) {
//                    String portId = link.getDevPort();
//                    String name = physTopoLinksService.getPortInfoById(portId);
//                    return new Result<>(MessageEnum.FAIL, localeMessage.getMessage("phytopo.device") + (link.getDevName() == null ? " -- " : link.getDevName()) + localeMessage.getMessage("phytopo.port") + name + localeMessage.getMessage("phytopo.used"));
//                }
//            }
//            if (!peerPortId.equals(peerPort)) {
//                String s2 = physTopoLinksService.getLinksByPortId(link.getPeerId(), link.getDevId(), link.getPeerPort(), link.getDevPort(), String.valueOf(user.getOrgId()));
//                if (!ObjectUtils.isEmpty(s2)) {
//                    String portId = link.getPeerPort();
//                    String name = physTopoLinksService.getPortInfoById(portId);
//                    return new Result<>(MessageEnum.FAIL, link.getPeerName() + localeMessage.getMessage("phytopo.port") + name + localeMessage.getMessage("phytopo.used"));
//                }
//            }


//            if (link.getId() != null) {
//                Integer lin = physTopoLinksService.getLinksByIP(link.getDevIp(), link.getPeerIp(), link.getDevPort(), link.getPeerPort(),orgIds, creatorId);
//                if (lin > 0) {
//                    return new Result<>(MessageEnum.FAIL, "该线路已存在");
//                }
//            }

            physTopoLinksService.saveOrUpdate(link, user.getOrgId(), user.getId());
            LogContent data = new LogContent();
            data.setId(link.getId() != null ? String.valueOf(link.getId()) : "");
            data.setName(link.getLinkName());
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }


    private String validateParam(PhysTopoLinks link) {

//        String error = CheckParamsUtils.nullFilter(link.getLinkName(), "线路名称");
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

        String error = CheckParamsUtils.nullFilter(link.getDevIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }
        error = CheckParamsUtils.sqlOrHtmlFilter(link.getDevIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.ipFilter(link.getDevIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        if (StringUtils.isNotEmpty(link.getLinkName())) {
            error = CheckParamsUtils.sqlOrHtmlFilter(link.getLinkName(), localeMessage.getMessage("phytopo.lineName"), 20);
            if (StringUtils.isNotBlank(error)) {
                return error;
            }
        }

        error = CheckParamsUtils.nullFilter(link.getDevId(), localeMessage.getMessage("phytopo.deviceId"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

//        error = CheckParamsUtils.nullFilter(link.getDevName(), "设备名称");
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }
//
//        error = CheckParamsUtils.sqlOrHtmlFilter(link.getDevName(), "设备名称", 30);
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

        if (StringUtils.isNotBlank(link.getDevPort())) {
            error = CheckParamsUtils.sqlOrHtmlFilter(link.getDevPort(), localeMessage.getMessage("phytopo.port"));
            if (StringUtils.isNotBlank(error)) {
                return error;
            }
            error = CheckParamsUtils.checkStringLength(link.getDevPort(), localeMessage.getMessage("phytopo.port"), 50);
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("phytopo.port50");
            }
        }

        error = CheckParamsUtils.nullFilter(link.getPeerIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.sqlOrHtmlFilter(link.getPeerIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.ipFilter(link.getPeerIp(), localeMessage.getMessage("phytopo.deviceIp"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

        error = CheckParamsUtils.nullFilter(link.getPeerId(), localeMessage.getMessage("phytopo.deviceId"));
        if (StringUtils.isNotBlank(error)) {
            return error;
        }

//        error = CheckParamsUtils.nullFilter(link.getPeerName(), "设备名称");
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

//        error = CheckParamsUtils.sqlOrHtmlFilter(link.getPeerName(), "设备名称", 30);
//        if (StringUtils.isNotBlank(error)) {
//            return error;
//        }

        if (StringUtils.isNotBlank(link.getPeerPort())) {

            error = CheckParamsUtils.sqlOrHtmlFilter(link.getPeerPort(), localeMessage.getMessage("phytopo.port"));
            if (StringUtils.isNotBlank(error)) {
                return error;
            }

            error = CheckParamsUtils.checkStringLength(link.getPeerPort(), localeMessage.getMessage("phytopo.port"), 50);
            if (StringUtils.isNotBlank(error)) {
                return localeMessage.getMessage("phytopo.port50");
            }
        }

        if (StringUtils.isNotBlank(link.getRemark())) {

            if (link.getRemark().length() > FIGURE_200) {
                return localeMessage.getMessage("phytopo.field200");
            }
        }

        if (StringUtils.isNotBlank(link.getNotes())) {

            if (link.getNotes().length() > FIGURE_200) {
                return localeMessage.getMessage("phytopo.field200");
            }
        }


        if (Objects.nonNull(link.getDirecion())) {
            if (link.getDirecion() < 0 || link.getDirecion() > 1) {
                return localeMessage.getMessage("phytopo.correctUplink");
            }
        }

        List<Map<String, String>> maps = physTopoService.snmptaskList(null, null, null, null, null);
        if (!CollectionUtils.isEmpty(maps)) {

            List<Map<String, String>> dataExists = maps.stream().filter(dataMap -> {
                String id = String.valueOf(dataMap.get("id"));
                return String.valueOf(link.getDevId()).equals(id);
            }).collect(Collectors.toList());

            if (CollectionUtils.isEmpty(dataExists)) {
                return localeMessage.getMessage("phytopo.correctId");
            }

            dataExists = maps.stream().filter(dataMap -> {
                String id = String.valueOf(dataMap.get("id"));
                return String.valueOf(link.getPeerId()).equals(id);
            }).collect(Collectors.toList());

            if (CollectionUtils.isEmpty(dataExists)) {
                return localeMessage.getMessage("phytopo.correctId");
            }

            dataExists = maps.stream().filter(dataMap -> {
                String devName = dataMap.get("devName");
                return link.getDevName().equals(devName);
            }).collect(Collectors.toList());

//            if (CollectionUtils.isEmpty(dataExists)) {
//                return "请输入正确的设备名称";
//            }

            dataExists = maps.stream().filter(dataMap -> {
                String devName = dataMap.get("devName");
                return link.getPeerName().equals(devName);
            }).collect(Collectors.toList());

//            if (CollectionUtils.isEmpty(dataExists)) {
//                return "请输入正确的设备名称";
//            }

            dataExists = maps.stream().filter(dataMap -> {
                String devIp = dataMap.get("devIp");
                return link.getDevIp().equals(devIp);
            }).collect(Collectors.toList());

            if (CollectionUtils.isEmpty(dataExists)) {
                return localeMessage.getMessage("phytopo.correctIp");
            }

            dataExists = maps.stream().filter(dataMap -> {
                String devIp = dataMap.get("devIp");
                return link.getPeerIp().equals(devIp);
            }).collect(Collectors.toList());

            if (CollectionUtils.isEmpty(dataExists)) {
                return localeMessage.getMessage("phytopo.correctIp");
            }

        }

        return "";
    }

    /**
     * 删除
     *
     * @param ids
     */
    @PostMapping("/delete")
//

    public Result<?> delete(String ids) {
        try {

            ResultCk resultCk = CheckUtil.checkIds(ids);
            if (!resultCk.isSuccess()) {
                return new Result<>(MessageEnum.FAIL, resultCk.getMsg());
            }

            String[] idss = ids.split(",");
            Integer ent = physTopoLinksService.getPhysLinksByIds(idss);
            if (ent != idss.length) {
                return new Result<>(MessageEnum.IS_NOT_EXIST, localeMessage.getMessage("phytopo.tryAgain"));
            }

            LogContent data = new LogContent();
            data.setId(ids);
            data.setName(sysAuditLogQueryService.queryNameByIdsArr("physic_topo_links", "link_name", "id", ids));
            physTopoLinksService.delete(ids);
            return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }

    }

    /**
     * 保存节点位置信息
     *
     * @param nodeList
     */
    @PostMapping("/saveNodeListLoc")
//

    public Result<?> saveNodeListLoc(@RequestBody VNodesLocs nodeList) {
        try {
            physTopoLinksService.saveNodeListLoc(nodeList);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
            return new Result<>(MessageEnum.FAIL);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 查询物理拓扑线路page
     */
    @PostMapping("/getPhysTopoLinksPage")

    public Result<?> getPhysTopoLinksPage(HttpServletRequest request, Integer pageNo, Integer pageSize, String devName, String devIP) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            List<Integer> orgIds = Arrays.asList(user.getOrgId());
            Integer creatorId = null;
            PageList<PhysTopoLinks> page = physTopoLinksService.getPhysTopoLinksPage(orgIds, creatorId, pageNo, pageSize, devName, devIP);
            return new Result<>(MessageEnum.SUCCESS, super.toMyPage(page, new ArrayList<>(page), pageSize));
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 查询物理拓扑配置
     */
    @PostMapping("/getPhysTopoSetting")

    public Result<?> getPhysTopoSetting(HttpServletRequest request) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            Integer orgId = user.getOrgId();
            Integer setting = physTopoLinksService.getSetting(orgId);
            return new Result<>(MessageEnum.SUCCESS, setting);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }

    /**
     * 修改物理拓扑配置
     */
    @PostMapping("/updatePhysTopoSetting")

    public Result<?> updatePhysTopoSetting(HttpServletRequest request, Integer data) {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) {
                return new Result<>(MessageEnum.LOGIN_NO);
            }
            if (user.getOrgId() == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_PERMISSIONS.lable());
            }
            Integer orgId = user.getOrgId();
            physTopoLinksService.updatePhysTopoSetting(data, orgId);
            return new Result<>(MessageEnum.SUCCESS);
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.FAIL);
    }


    /**
     * 模板文件下载
     *
     * @return
     */
    @PostMapping("/saveExcleList")
//

    public Result<?> download(HttpServletRequest request, String jsonStr) {
        User user = Context.getCurrentUser(request);
        Integer orgId = user.getOrgId();
        if (ObjectUtils.isEmpty(user)) throw new ParamException(MessageEnum.LOGIN_NO.lable());
        VExcel excelPojo = JSON.parseObject(jsonStr, VExcel.class);
        if (excelPojo.getExcleList().size() == 0) throw new ParamException(MessageEnum.IS_NOT_EXIST.lable());
        try {
            physTopoLinksService.excelUpdates(excelPojo.getExcleList(), orgId, user.getId());
        } catch (Exception e) {
            logger.error("pathTopo-getPathTopoList Error={}", e.getMessage(), e);
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    /**
     * 模板文件下载
     *
     * @return
     */
    @PostMapping("/download")

    public void download(HttpServletRequest request, HttpServletResponse response) throws IOException {
        User user = Context.getCurrentUser(request);
        if (user == null) throw new ParamException(MessageEnum.LOGIN_NO.lable());
        excelFile(response, null, new ArrayList<>(), "fileTemplate/physLinksTem.xlsx");
    }


    @PostMapping("/readExcel")
//

    public Result<?> readExcel(HttpServletResponse response, MultipartFile file, String indexs) {
        try {
            if (file == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.NO_FILE.lable());
            }
            //解析excel数据
            InputStream inputStream = file.getInputStream();
            List<List<Object>> excleList = ExcelUtils.readXlsxFirstSheet(inputStream);
            if (excleList == null) {
                return new Result<>(MessageEnum.FAIL, MessageEnum.EXEL_ERROR.lable());
            }
            //获取表头
            List<Object> title = excleList.get(0);
            //验证模板
            boolean flag = physTopoLinksService.checkTitleList(title);
            if (!flag) {

                throw new ParamException(localeMessage.getMessage("phytopo.downloadTemplate"));
            }
            //移除表头
            excleList.remove(0);
            //补全空数据
            excleList = physTopoLinksService.makeUp(title, excleList);
            //检查数据
            VExcel excelPojo = physTopoLinksService.checkdataList(title, excleList);


//            //专线号 去重
//            Map<String, List<Object>> excleMap = specialDataService.getExcleMap(excelPojo,1);
//            //与数据库去重
//            this.checkRepeatSpecialNum(excelPojo,excleMap);
//            //专线号 去重
//            excleMap = specialDataService.getExcleMap(excelPojo,12);
//            //与数据库去重
//            this.checkRepeatReserveSpecialNum(excelPojo,excleMap);
//            //A+Z 去重
//            excleMap = specialDataService.getExcleMap(excelPojo,5,6,7,8);
//            //与数据库去重
//            this.checkRepeatAZ(excelPojo,excleMap);
//            //验证分支机构
//            this.checkOrg(excelPojo);
            return new Result<>(MessageEnum.SUCCESS, excelPojo);
        } catch (Exception e) {
            logger.error("import Excel Error=>", e);
            return new Result<>(MessageEnum.FAIL, e.getMessage());
        }
    }


    /**
     * 重复excel数据导出
     *
     * @param jsonStr
     * @return
     */
    @PostMapping("/physExcelExport")
//


    public void repeatExcelExport(HttpServletRequest request, HttpServletResponse response,
                                  String jsonStr) throws Exception {
        try {
            User user = Context.getCurrentUser(request);
            if (user == null) throw new ParamException(MessageEnum.LOGIN_NO.lable());

            JSONObject jsonObject = JSON.parseObject(jsonStr);
            VExcel excelPojo = JSONObject.toJavaObject(jsonObject, VExcel.class);
            List<String> titleList = physTopoLinksService.getTitleList();
            titleList.add(localeMessage.getMessage("phytopo.remarks"));//添加备注项
            List<List<Object>> repeatVoList = new ArrayList<>();
            for (List<Object> list : excelPojo.getRepeatVoList()) {
                if (list.size() > titleList.size()) {
                    list.remove(list.size() - 1);
                }
                repeatVoList.add(list);
            }

            excelFile(response, titleList, repeatVoList, "fileTemplate/physLinksTem.xlsx");
        } catch (Exception e) {
            logger.error("repeat-repeatExcelExport,error:{}", e.getMessage());
        }

    }

    /**
     * 物理拓扑图线路列表
     *
     * @param data
     * @Return com.cba.core.entity.module.Result
     * @date 2020/1/17
     */
    @PostMapping("/exportPhysLink")

    public void exportPhysLink(String data, SpecialIndexQuery param, HttpServletResponse response, HttpServletRequest request) {
        OutputStream out = null;
        try {
            List<PhysTopoLinks> result = new ArrayList<>();
            if (StringUtils.isNotBlank(data)) {
                List<Object> list = JsonUtils.json2ListRecursion(data);
                for (Object o : list) {
                    result.add(JsonUtils.object2pojo(o, PhysTopoLinks.class));
                }
            }
            //准备导出
            String sheetName = localeMessage.getMessage("phytopo.routes");
            XSSFWorkbook xw = new XSSFWorkbook();
            XSSFSheet xs = xw.createSheet(sheetName);
            XSSFRow rowHead = xs.createRow(0);
            //设置行高
            rowHead.setHeight((short) 400);
            //设置边框
            XSSFCellStyle style = xw.createCellStyle();
            XSSFFont font = xw.createFont();
            //设置粗体字体
            style.setFont(font);
            // 设置背景色
            style.setFillForegroundColor(HSSFColor.GREY_25_PERCENT.index);
            style.setFillPattern(HSSFCellStyle.SOLID_FOREGROUND);
            //设置底边框;
            style.setBorderBottom(HSSFCellStyle.BORDER_THIN);
            //设置底边框颜色;
            style.setBottomBorderColor(HSSFColor.BLACK.index);
            //设置左边框;
            style.setBorderLeft(HSSFCellStyle.BORDER_THIN);
            //设置左边框颜色;
            style.setLeftBorderColor(HSSFColor.BLACK.index);
            //设置右边框;
            style.setBorderRight(HSSFCellStyle.BORDER_THIN);
            //设置右边框颜色;
            style.setRightBorderColor(HSSFColor.BLACK.index);
            //设置顶边框;
            style.setBorderTop(HSSFCellStyle.BORDER_THIN);
            //设置顶边框颜色;
            style.setTopBorderColor(HSSFColor.BLACK.index);
            //水平居中
            style.setAlignment(HorizontalAlignment.CENTER);
            //垂直居中
            style.setVerticalAlignment(VerticalAlignment.CENTER);
            //处理标题行并设置样式
            List<String> headList = getHeadList();
            for (int i = 0; i < headList.size(); i++) {
                XSSFCell cell = rowHead.createCell(i);
                cell.setCellStyle(style);
                cell.setCellValue(headList.get(i));
            }
            //设置行宽
            for (int i = 0; i < headList.size(); i++) {
                xs.setColumnWidth(i, 256 * 20 + 184);
            }

            //处理数据
            int i = 0;
            for (PhysTopoLinks phys : result) {
                int index = 0;
                XSSFRow rowi = xs.createRow(++i);
                rowi.createCell(index++).setCellValue(i);
                rowi.createCell(index++).setCellValue(phys.getLinkName() == null ? "--" : phys.getLinkName());
                rowi.createCell(index++).setCellValue(phys.getDevName() == null ? "--" : phys.getDevName());
                rowi.createCell(index++).setCellValue(phys.getDevIp() == null ? "--" : phys.getDevIp());
                rowi.createCell(index++).setCellValue(phys.getDevPort() == null ? "--" : phys.getDevPort());
                rowi.createCell(index++).setCellValue(phys.getPeerName() == null ? "--" : phys.getPeerName());
                rowi.createCell(index++).setCellValue(phys.getPeerIp() == null ? "--" : phys.getPeerIp());
                rowi.createCell(index++).setCellValue(phys.getPeerPort() == null ? "--" : phys.getPeerPort());
                rowi.createCell(index++).setCellValue(phys.getRemark() == null ? "--" : phys.getRemark());
            }
            SimpleDateFormat formatter = new SimpleDateFormat("yyyy-MM-dd");
            String fileTime = formatter.format(new Date());
            String fileName = localeMessage.getMessage("phytopo.routes") + fileTime + "-" + (int) ((Math.random() * 9 + 1) * 1000) + ".xlsx";
            //解决不同浏览器下载文件名乱码
            String agent = request.getHeader("User-Agent");
            String finalFileName = null;
            if (null != agent && -1 != agent.indexOf(MSIE_UP) || null != agent
                    && -1 != agent.indexOf("Trident") || null != agent && -1 != agent.indexOf("Edge")
            ) {//解决IE/edge浏览器中文乱码
                finalFileName = URLEncoder.encode(fileName, "UTF8");
            } else {//其他浏览器中文乱码
                finalFileName = new String(fileName.getBytes("GBK"), "iso-8859-1");
            }
            //设置头部信息
            response.setHeader("Content-disposition", "attachment;filename=" + finalFileName);
            out = response.getOutputStream();
            xw.write(out);
        } catch (Exception e) {
            logger.info("导出专线列表数据={}", e.getMessage());
        } finally {
            if (out != null) {
                try {
                    out.close();
                } catch (IOException e) {
                    logger.info("os流关闭失败={}", e.getMessage());
                }
            }
        }
    }

    private List<String> getHeadList() {
        List<String> headList = new ArrayList<>();
        headList.add(localeMessage.getMessage("phytopo.serialNumber"));
        headList.add(localeMessage.getMessage("phytopo.lineName"));
        headList.add(localeMessage.getMessage("phytopo.deviceName1"));
        headList.add(localeMessage.getMessage("phytopo.deviceIp1"));
        headList.add(localeMessage.getMessage("phytopo.port1"));
        headList.add(localeMessage.getMessage("phytopo.deviceName2"));
        headList.add(localeMessage.getMessage("phytopo.deviceIp2"));
        headList.add(localeMessage.getMessage("phytopo.port2"));
        headList.add(localeMessage.getMessage("phytopo.remark"));
        return headList;
    }

    public void excelFile(HttpServletResponse response, List<String> title, List<List<Object>> list, String filename) throws IOException {
        OutputStream os = null;
        InputStream is = null;
        try {
            os = response.getOutputStream();
            response.setContentType("application/vnd.ms-excel;charset=UTF-8");
            response.setHeader("Content-disposition", "attachment;filename=specialData.xlsx");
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
            is = new FileInputStream(file);
            Workbook book = new XSSFWorkbook(is);
            ExcelUtils.writeDataToWorkbook(title, list, book, 0);
            ExcelUtils.writeWorkbookToOutputStream(book, os);
        } catch (IOException e) {
            logger.error("excelFile error:{}", e.getMessage());
        } finally {
            if (os != null) {
                os.close();
            }
            if (is != null) {
                is.close();
            }
        }
    }
}
