package com.wdkj.plugs.rpmanger.service.impl;

import cn.hutool.core.map.MapUtil;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.SnmpRepeatQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DevPort;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.snmp.SnmpRepeatMatchFlowPO;
import com.wdkj.plugs.model.vo.OrgVo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.rpmanger.dao.click.IClickRpMangerDao;
import com.wdkj.plugs.rpmanger.dao.mysql.IRpMangerDao;
import com.wdkj.plugs.rpmanger.dao.mysql.IRpMangerOperatorMessageMapper;
import com.wdkj.plugs.rpmanger.service.IRpMangerOperatorMessageService;
import com.wdkj.plugs.rpmanger.service.IRpMangerService;
import com.wdkj.plugs.rpmanger.service.ISnmpRepeatMatchFlowService;
import com.wdkj.plugs.utils.List.ListUtils;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.*;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.ip.IpVerify;
import com.wdkj.plugs.utils.language.LanguageUnits;
import jakarta.annotation.Resource;
import jakarta.servlet.http.HttpServletRequest;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.*;
import org.springframework.web.client.RestTemplate;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * description:snmp检测业务实现类
 * author: liuxf
 * date: 2020-03-16 18:17
 **/

@Service
public class RpMangerServiceImpl implements IRpMangerService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(RpMangerServiceImpl.class);

    private static final Pattern P3 = Pattern.compile("\\s*|\t|\r|\n");

    @Resource
    private IRpMangerDao rpMangerDao;
    @Resource
    private IClickRpMangerDao clickRpMangerDao;
    @Resource
    private IOrgQueryService orgQueryService;
    @Resource
    private RestTemplate restTemplate;

    @Autowired
    private IRpMangerOperatorMessageService operatorMessageService;

    @Autowired
    private IRpMangerOperatorMessageMapper operatorMessageMapper;


    @Autowired
    private IRpMangerService rpMangerService;

    @Autowired
    private ISnmpRepeatMatchFlowService snmpRepeatMatchFlowService;

    @Autowired
    private SnmpRepeatDeleteEventServerImpl snmpRepeatDeleteEventServer;

    @Value(value = "${anpm.service.address:127.0.0.1}")
    private String serviceUrl;

    public static String replaceBlank(String str) {
        String s = "";
        if (str != null) {
            s = str;
        }
        return s;
    }

    public static boolean isIp(String ip) {
        return IPPoolUtil.isIp(ip);
    }

    @Override
    public Map<String, Object> getRepeatList(SnmpRepeatQuery repeatQuery, List<Integer> orgIds, Integer creatorId, int pageNo, int pageSize) {
        if (StringUtils.isNotBlank(repeatQuery.getFieldName())) {
            if ("srcIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.src_ip");
            } else if ("devIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.dev_ip");
            } else if ("destIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.dest_ip");
            } else if ("peerIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.peer_ip");
            }
        }
        List<Integer> taskIds = new ArrayList<>();
        List<SnmpTaskRunStatePo> snmpTaskRunStatePoList = null;
        if (Objects.nonNull(repeatQuery.getRunState())) {
            snmpTaskRunStatePoList = rpMangerDao.selectSpecialIdByEventState(repeatQuery.getRunState(), null);
            if (CollectionUtils.isEmpty(snmpTaskRunStatePoList)) {
                taskIds.add(BaseConstant.FIGURE_INVALID);
            } else {
                taskIds = snmpTaskRunStatePoList.stream().map(SnmpTaskRunStatePo::getTaskId).collect(Collectors.toList());
            }
        } else {
            snmpTaskRunStatePoList = rpMangerDao.selectSpecialIdByEventState(null, null);
        }
        if (CollectionUtils.isEmpty(snmpTaskRunStatePoList)) {
            snmpTaskRunStatePoList = new ArrayList<>();
        }

        repeatQuery.setTaskIds(taskIds);

        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        PageList<Map<String, Object>> pageList = rpMangerDao.getRepeatListPage(repeatQuery, orgIds, creatorId, pageBounds);
        List<String> peerIpDeviceList = Lists.newLinkedList();
        // 修改对端设备的信息是否存在
        if (!CollectionUtils.isEmpty(pageList)) {
            Set<String> peerIps = pageList.stream().filter(data -> {
                return StringUtils.isNoneBlank(MapUtil.getStr(data, "peerIp", ""));
            }).map(data -> MapUtil.getStr(data, "peerIp", "")).collect(Collectors.toSet());
            if (!CollectionUtils.isEmpty(peerIps)) {
                peerIpDeviceList = rpMangerDao.getDeviceInfoByDeviceIp(Lists.newArrayList(peerIps), orgIds);
            }
        }
//        List<Map<String, String>> obj = rpMangerDao.getDevPortInfo();
//        Map<String, Map<String, String>> map1 = new HashMap<>();
//        for (Map<String, String> map : obj) {
//            if (map.containsKey("destip")) {
//                // 使用"destIp"的值作为新Map的键
//                String destip = map.get("destip");
//                map1.put(destip, map);
//            }
//        }
        List<Integer> dashboardGroupIds = repeatQuery.getDashboardGroupIds();
        //获取所有分组
        Map<String, Object> resPage = new HashMap<>(12);
        resPage.put("total", pageList.getPaginator().getTotalCount());
        resPage.put("size", repeatQuery.getPageSize());
        resPage.put("pages", repeatQuery.getPageNo());
        resPage.put("current", repeatQuery.getPageNo());
        resPage.put("records", new ArrayList<>());
        List<Group> groups = rpMangerDao.queryGroups();
        Map<Integer, Object> groupMap = new HashMap<>(12);
        if (groups != null && groups.size() > 0) {
            for (Group g : groups) {
                groupMap.put(g.getId(), g.getName());
            }
        }
        List<Map<String, Object>> resList = new ArrayList<>();
        for (int i = 0; i < pageList.size(); i++) {

            Map<String, Object> objectMap = pageList.get(i);

            String peerIp = MapUtil.getStr(objectMap, "peerIp", "");
            if (StringUtils.isNoneBlank(peerIp) && !peerIpDeviceList.contains(peerIp)) {
                objectMap.put("peerIp", "");
                objectMap.put("peerName", "");
                objectMap.put("peerPort", "");
                objectMap.put("showPeerIp", "");
            }

            Integer taskId = MapUtil.getInt(objectMap, "id", 0);
            SnmpTaskRunStatePo snmpTaskRunState = snmpTaskRunStatePoList.stream().filter(snmpTaskRunStatePo -> {
                return snmpTaskRunStatePo.getTaskId().equals(taskId);
            }).findFirst().orElse(null);

            Integer runState = StatusEnum.STATUS4.code();
            if (snmpTaskRunState != null) {
                objectMap.put("linkId", snmpTaskRunState.getLinkId());
                //赋值运行状态
                if (Objects.isNull(snmpTaskRunState.getRunState())) {
                    Integer state = MapUtil.getInt(objectMap, "status", 0);
                    if (state != 1) {
                        runState = StatusEnum.STATUS4.code();
                    } else {
                        runState = StatusEnum.STATUS1.code();
                    }
                } else {
                    runState = snmpTaskRunState.getRunState();
                }
            }
            objectMap.put("runState", runState);

            // 替换数据
            objectMap.put("devIp", objectMap.getOrDefault("showDevIp", ""));
            objectMap.put("srcIp", objectMap.getOrDefault("showSrcIp", ""));
            objectMap.put("peerIp", objectMap.getOrDefault("showPeerIp", ""));
            objectMap.put("destIp", objectMap.getOrDefault("showDestIp", ""));

            //根据设备分组ids遍历封装数据给前端显示
            String groupIds = null == pageList.get(i).get("groupIds") ? "" : String.valueOf(pageList.get(i).get("groupIds"));
            String[] groupArr = null;
            if (StringUtils.isNotEmpty(groupIds)) {
                groupArr = groupIds.split(",");
                String groupName = "";
                StringBuilder groupName1 = new StringBuilder();
                for (int j = 0; j < groupArr.length; j++) {
                    String name = (String) groupMap.get(Integer.valueOf(groupArr[j]));
                    if ((groupArr.length - 1) == j) {
                        if (StringUtils.isNotEmpty(name)) {
                            groupName = groupName1.append(name).toString();
                        }
                    } else {
                        if (StringUtils.isNotEmpty(name)) {
                            groupName = groupName1.append(name).append(",").toString();
                        }
                    }
                }
                pageList.get(i).put("groupName", groupName);

//                Map<String, String> v = map1.get(oldDestIp);
//                if (!ObjectUtils.isEmpty(v)) {
//                    pageList.get(i).put("peerIp", v.get("destip"));
//                    pageList.get(i).put("peerName", v.get("destname"));
//                    pageList.get(i).put("peerPort", v.get("destportname"));
//                }

            }

            if (null == repeatQuery.getGroupId()) {
                if (null != dashboardGroupIds && dashboardGroupIds.size() > 0) {
                    if (StringUtils.isNotBlank(groupIds)) {
                        List<String> groupList = Arrays.asList(groupIds.split(","));
                        // 使用Stream将List<String>转换为List<Integer>
                        List<Integer> groupIntegerList = groupList.stream().map(Integer::parseInt).collect(Collectors.toList());
                        boolean hasIntersection = !Collections.disjoint(groupIntegerList, dashboardGroupIds);//俩个list是否有交集判断
                        if (hasIntersection) {
                            resList.add(pageList.get(i));
                        }
                    }
                } else {
                    resList.add(pageList.get(i));
                }
            } else {
                if (null != groupArr) {
                    List<String> groupList = Arrays.asList(groupIds.split(","));
                    if (groupList.contains(String.valueOf(repeatQuery.getGroupId()))) {
                        resList.add(pageList.get(i));
                    }

                }
            }
        }
//        resPage.put("total", resList.size());
//        resPage.put("records", resList.size() == 0 ? Collections.EMPTY_LIST : resList.stream().skip((repeatQuery.getPageNo() - 1) * repeatQuery.getPageSize()).limit(repeatQuery.getPageSize()).collect(Collectors.toList()));
        resPage.put("records", resList);
        return resPage;
    }


    @Override
    public Map<String, Object> getRepeatListTemp(SnmpRepeatQuery repeatQuery, List<Integer> orgIds, Integer creatorId, int pageNo, int pageSize) {
        if (StringUtils.isNotBlank(repeatQuery.getFieldName())) {
            if ("srcIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.src_ip");
            } else if ("devIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.dev_ip");
            } else if ("destIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.dest_ip");
            } else if ("peerIp".equalsIgnoreCase(repeatQuery.getFieldName())) {
                repeatQuery.setFieldName("sr.peer_ip");
            }
        }
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        // 异步执行
        //查询中继信息
        CompletableFuture<PageList<Map<String, Object>>> pageListFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            PageList<Map<String, Object>> result = rpMangerDao.getRepeatPageList(repeatQuery, orgIds, creatorId, pageBounds);
            logger.info("中继列表查询耗时=" + (System.currentTimeMillis() - start));
            return result;
        });
        //异步查询peerIpName信息
        /*CompletableFuture<Map<String, String>> peerIpNameMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> peerIpNames = rpMangerDao.queryPeerIpNames(null);
            logger.info("peerIpName信息查询耗时=" + (System.currentTimeMillis() - start));
            Map<String, String> peerIpNameMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(peerIpNames)) {
                peerIpNames.forEach(item -> {
                    if (null != item.get("peerIp") && null != item.get("peerName")) {
                        peerIpNameMap.put(item.get("peerIp").toString(), item.get("peerName").toString());
                    }
                });
                return peerIpNameMap;
            }
            return Collections.emptyMap();
        });*/

        //异步查询分组信息
        CompletableFuture<Map<Integer, Object>> groupMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Group> groups = rpMangerDao.queryGroups();
            logger.info("分组信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(groups)) {
                return groups.stream().collect(Collectors.toMap(Group::getId, Group::getName));
            }
            return Collections.emptyMap();
        });
        //异步查询组织信息
        CompletableFuture<Map<Integer, String>> orgMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<OrgVo> orgVos = rpMangerDao.findSysOrgByOrgIds(null);
            logger.info("组织信息查询耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(orgVos)) {
                return orgVos.stream().collect(Collectors.toMap(OrgVo::getId, OrgVo::getName));
            }
            return Collections.emptyMap();
        });

        // 等待两个查询完成
        /*CompletableFuture.allOf(pageListFuture, peerIpNameMapFuture, groupMapFuture, orgMapFuture).join();*/
        CompletableFuture.allOf(pageListFuture, groupMapFuture, orgMapFuture).join();
        PageList<Map<String, Object>> pageList;
        Map<Integer, Object> groupMap;
        Map<Integer, String> orgNameMap;
        /*Map<String, String> peerIpNameMap;*/
        try {
            pageList = pageListFuture.get();
            groupMap = groupMapFuture.get();
            orgNameMap = orgMapFuture.get();
            /*peerIpNameMap = peerIpNameMapFuture.get();*/
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        //获取端口信息
//        Map<String, Map<String, String>> map1 = new HashMap<>();
//        if (!CollectionUtils.isEmpty(pageList)) {
//            List<String> destIps = pageList.stream().filter(data -> null != data.get("destIp")).map(data -> data.get("destIp").toString()).distinct().collect(Collectors.toList());
//            if (!CollectionUtils.isEmpty(destIps)) {
//                long start = System.currentTimeMillis();
//                List<Map<String, String>> obj = rpMangerDao.getDevPortInfoTempByDestIps(destIps);
//                logger.info("端口信息查询耗时=" + (System.currentTimeMillis() - start));
//                if (!CollectionUtils.isEmpty(obj)) {
//                    for (Map<String, String> map : obj) {
//                        if (map.containsKey("destip")) {
//                            // 使用"destIp"的值作为新Map的键
//                            String destip = map.get("destip");
//                            map1.put(destip, map);
//                        }
//                    }
//                }
//            }
//        }
        List<String> peerIpDeviceList = Lists.newLinkedList();
        // 修改对端设备的信息是否存在
        if (!CollectionUtils.isEmpty(pageList)) {
            Set<String> peerIps = pageList.stream().filter(data -> {
                return StringUtils.isNoneBlank(MapUtil.getStr(data, "peerIp", ""));
            }).map(data-> MapUtil.getStr(data, "peerIp", "")).collect(Collectors.toSet());
            if (!CollectionUtils.isEmpty(peerIps)) {
                peerIpDeviceList = rpMangerDao.getDeviceInfoByDeviceIp(Lists.newArrayList(peerIps), orgIds);
            }
        }
        //获取所有分组
        Map<String, Object> resPage = new HashMap<>(12);
        resPage.put("total", 0);
        resPage.put("size", repeatQuery.getPageSize());
        resPage.put("pages", repeatQuery.getPageNo());
        resPage.put("current", repeatQuery.getPageNo());
        resPage.put("records", new ArrayList<>());
        List<Map<String, Object>> resList = new LinkedList<>();
        for (int i = 0; i < pageList.size(); i++) {
            Map<String, Object> objectMap = pageList.get(i);

            String peerIp = MapUtil.getStr(objectMap, "peerIp", "");
            if (StringUtils.isNoneBlank(peerIp) && !peerIpDeviceList.contains(peerIp)) {
                objectMap.put("peerIp", "");
                objectMap.put("peerName", "");
                objectMap.put("peerPort", "");
                objectMap.put("showPeerIp", "");
            }
            //组织机构
            if (null != objectMap.get("orgId")) {
                objectMap.put("orgName", orgNameMap.getOrDefault(Integer.parseInt(objectMap.get("orgId").toString()), ""));
            }
            // 替换数据
            objectMap.put("devIp", objectMap.getOrDefault("showDevIp", ""));
            objectMap.put("srcIp", objectMap.getOrDefault("showSrcIp", ""));
            objectMap.put("peerIp", objectMap.getOrDefault("showPeerIp", ""));
            objectMap.put("destIp", objectMap.getOrDefault("showDestIp", ""));

            Integer runState = StatusEnum.STATUS4.code();
            if (null != objectMap.get("runState")) {
                //赋值运行状态
                if (Objects.isNull(objectMap.get("runState"))) {
                    Integer state = MapUtil.getInt(objectMap, "status", 0);
                    if (state != 1) {
                        runState = StatusEnum.STATUS4.code();
                    } else {
                        runState = StatusEnum.STATUS1.code();
                    }
                } else {
                    runState = Integer.parseInt(objectMap.get("runState").toString());
                }
            }
            objectMap.put("runState", runState);

            //根据设备分组ids遍历封装数据给前端显示
            String groupIds = null == pageList.get(i).get("groupIds") ? "" : String.valueOf(pageList.get(i).get("groupIds"));
            String[] groupArr = null;
            if (StringUtils.isNotEmpty(groupIds)) {
                groupArr = groupIds.split(",");
                String groupName = "";
                StringBuilder groupName1 = new StringBuilder();
                for (int j = 0; j < groupArr.length; j++) {
                    String name = (String) groupMap.get(Integer.valueOf(groupArr[j]));
                    if ((groupArr.length - 1) == j) {
                        if (StringUtils.isNotEmpty(name)) {
                            groupName = groupName1.append(name).toString();
                        }
                    } else {
                        if (StringUtils.isNotEmpty(name)) {
                            groupName = groupName1.append(name).append(",").toString();
                        }
                    }
                }
                pageList.get(i).put("groupName", groupName);
//                //获取端口信息
//                Map<String, String> v = map1.get(oldDestIp);
//                if (!ObjectUtils.isEmpty(v)) {
//                    pageList.get(i).put("peerIp", v.get("destip"));
//                    pageList.get(i).put("peerName", v.get("destname"));
//                    pageList.get(i).put("peerPort", v.get("destportname"));
//                }
            }
            resList.add(pageList.get(i));
        }
        resPage.put("total", pageList.getPaginator().getTotalCount());
        resPage.put("records", resList);
        return resPage;
    }

    @Override
    public List<Map<String, Object>> data(List<Integer> orgIds) {
        //获取所有分组
        long start = System.currentTimeMillis();
        List<Map<String, Object>> result = rpMangerDao.data(orgIds);
        logger.info("中继列表查询耗时=" + (System.currentTimeMillis() - start));
        result.forEach(objectMap -> {
            // 替换数据
            objectMap.put("devIp", objectMap.getOrDefault("showDevIp", ""));
            objectMap.put("srcIp", objectMap.getOrDefault("showSrcIp", ""));
            objectMap.put("peerIp", objectMap.getOrDefault("showPeerIp", ""));
            objectMap.put("destIp", objectMap.getOrDefault("showDestIp", ""));
        });
        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer update(SnmpRepeat snmpRepeat) {
        SnmpRepeat repeat = rpMangerDao.selectByPrimaryKey(snmpRepeat.getId());
        if (repeat == null || repeat.getDeleteFlag() == 1) {
            return 0;
        }
        snmpRepeat.setUpdateTime(new Date());
        snmpRepeat.setLastUpdateTs(DateUtil.getTs());
        rpMangerDao.updateByPrimaryKeySelective(snmpRepeat);
        //修改对端信息
        rpMangerDao.updatePeerSnmpRepeat(snmpRepeat);
        String name = rpMangerDao.queryDashboard(Math.toIntExact(snmpRepeat.getId()));
        if (!ObjectUtils.isEmpty(name)) {
            // 仪表盘存在该拨测任务，修改更新名称
            String name1 = ObjectUtils.isEmpty(snmpRepeat.getRepeatName()) ? "--" : snmpRepeat.getRepeatName();
            int endIndex = name.lastIndexOf("(");
            if (endIndex != -1) {
                String resultName = name.substring(endIndex);
                resultName = name1 + resultName;
                rpMangerDao.updateDashboard(resultName, Math.toIntExact(snmpRepeat.getId()));
            }
        }
        // 添加流量取值信息
        rpMangerService.updateMatchFlowData(snmpRepeat);

        //同步增加与更新IP与端口对照信息
        BizIpRPort bizIpRPort = new BizIpRPort();
        bizIpRPort.setIp(snmpRepeat.getDestIp());
        bizIpRPort.setName(snmpRepeat.getPeerName());
        bizIpRPort.setAlias(snmpRepeat.getDestName());
        bizIpRPort.setPort(snmpRepeat.getPeerPort());
        bizIpRPort.setOrgId(repeat.getOrgId());
        sysBizIpPort(bizIpRPort);
        //同步增加与更新IP与端口对照信息
        BizIpRPort srcIpRPort = new BizIpRPort();
        srcIpRPort.setIp(snmpRepeat.getSrcIp());
        srcIpRPort.setName(repeat.getDevName());
        srcIpRPort.setAlias(snmpRepeat.getSrcName());
        srcIpRPort.setPort(repeat.getDevPort());
        srcIpRPort.setOrgId(repeat.getOrgId());
        sysBizIpPort(srcIpRPort);
        return 1;
    }

    @Override
    public void updateMatchFlowData(SnmpRepeat snmpRepeat) {
        if (Objects.isNull(snmpRepeat.getFlowDevId()) && Objects.isNull(snmpRepeat.getFlowPortId())) {
            snmpRepeatMatchFlowService.deleteMatchFlow(Lists.newArrayList(snmpRepeat.getId().intValue()));
        }

        if (Objects.nonNull(snmpRepeat.getFlowDevId()) && Objects.nonNull(snmpRepeat.getFlowPortId())) {

            Device device = snmpRepeatMatchFlowService.queryDeviceInfo(snmpRepeat.getFlowDevId());
            if (Objects.isNull(device)) {
                throw new RuntimeException(localeMessage.getMessage("specialdata.DIHBD"));
            }

            DevPort devPort = snmpRepeatMatchFlowService.queryDevicePorts(snmpRepeat.getFlowPortId());
            if (Objects.isNull(devPort)) {
                throw new RuntimeException(localeMessage.getMessage("specialdata.TIIHBD"));
            }

            SnmpRepeatMatchFlowPO matchFlow = new SnmpRepeatMatchFlowPO();
            matchFlow.setSnmpRepeatId(snmpRepeat.getId().intValue());
            matchFlow.setMatchingType(snmpRepeat.getFlowMatchingType());
            matchFlow.setInterfaceId(snmpRepeat.getFlowPortId());
            matchFlow.setDevId(snmpRepeat.getFlowDevId());
            matchFlow.setDevIp(device.getDeviceIp());
            String ifIp = devPort.getIfIp();
            if (StringUtils.isNotBlank(ifIp)) {
                String[] ips = StringUtils.split(ifIp, SEMICOLON);
                if (ips != null && ips.length > 1) {
                    ifIp = ips[0];
                } else {
                    ifIp = devPort.getIfIp();
                }
            }
            matchFlow.setInterfaceIp(ifIp);

            SnmpRepeatMatchFlowPO snmpRepeatMatchFlowPO = snmpRepeatMatchFlowService.queryMatchFlow(snmpRepeat.getId());
            if (Objects.nonNull(snmpRepeatMatchFlowPO)) {
                // 更新数据
                SnmpRepeatMatchFlowPO updateFlow = new SnmpRepeatMatchFlowPO();
                BeanUtils.copyProperties(matchFlow, updateFlow);
                updateFlow.setId(snmpRepeatMatchFlowPO.getId());
                snmpRepeatMatchFlowService.update(updateFlow);
            } else {
                matchFlow.setCreateTime(LocalDateTime.now());
                snmpRepeatMatchFlowService.add(matchFlow);
            }
        }
    }

    public void sysBizIpPort(BizIpRPort bizIpRPort) {
        //同步增加与更新IP与端口对照信息
        String url = serviceUrl + "/bizIpRPort/saveOrupdate";
        String str = restTemplate.postForObject(url, bizIpRPort, String.class);
        JSONObject resObj = JSONObject.parseObject(str);
        logger.info("/bizIpRPort/saveOrupdate result:" + resObj);
    }

    @Override
    public List<List<Object>> getExcleList(MultipartFile file) throws IOException {
        if (file == null) {
            throw new ParamException(MessageEnum.FILE_NULL.lable());
        }
        InputStream inputStream = file.getInputStream();
        return ExcelUtils.readXlsxFirstSheet(inputStream);
    }

    @Override
    public boolean checkTitleList(List<Object> titleList) throws IOException {
        List<String> titleTemplateList = getTitleList();
        // 增加导出列表表头判断：16 列表头模板（中英文）
        if (titleList != null && titleList.size() > 10) {
            titleList = titleList.subList(0, 16);
            LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
            if (LanguageEnum.CHINESE.equals(localeEnum)) {
                titleTemplateList = Arrays.asList(
                        "中继编码", "中继名称", "机构", "分组", "本端地址", "本端别名", "本端设备ip",
                        "本端设备名", "本端端口号", "对端地址", "对端别名", "对端设备ip", "对端设备名",
                        "对端端口号", "状态", "监测状态"
                );
            } else {
                titleTemplateList = Arrays.asList(
                        "Relay code", "Relay name", "Org", "Group", "Local Address", "Local alias",
                        "Local Device IP", "Local device name", "Local port", "Remote Address",
                        "Remote Alias", "Remote device ip", "Remote device name", "Remote port",
                        "Status", "Monitor status"
                );
            }
        }

        if (titleList == null || titleList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.THINF"));
        }
        if (titleTemplateList == null || titleTemplateList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }
        if (titleList.size() != titleTemplateList.size()) {
            throw new ParamException(localeMessage.getMessage("deviceDiscover.NMTF"));
        }

        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                return false;
            }
        }

        return true;
    }

    @Override
    public List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList) {
        for (int i = 0; i < excelList.size(); i++) {
            List<Object> list = excelList.get(i);
            excelList.set(i, null);
            //补全数组长度
            while (list.size() < title.size()) {
                list.add("");
            }
            //设置为null数据
            for (int j = 0; j < list.size(); j++) {
                Object obj = list.get(j);
                if (obj == null) {
                    list.set(j, "");
                } else {
                    list.set(j, replaceBlank(String.valueOf(obj)));
                }
                if (StringUtils.isNotEmpty(String.valueOf(obj)) && excelList.get(i) == null) {  //清空空数据
                    excelList.set(i, list);
                }
            }
        }
        excelList.removeAll(Collections.singleton(null));
        return excelList;
    }

    @Override
    public List<String> getCreateTitleList() {
        List<String> title = new ArrayList<>();
        title.add(EnumTypeHandleUtils.getMessage("rpManger.relayCode"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.relayName"));
        title.add(EnumTypeHandleUtils.getMessage("alarmDegradationPath.mechanism"));
        title.add(EnumTypeHandleUtils.getMessage("analysis.Group"));
        title.add(EnumTypeHandleUtils.getMessage("analysis.LocalAddress"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.LocalAlias"));
        title.add(EnumTypeHandleUtils.getMessage("rpHealthy.localDeviceIp"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.LocalDeviceName"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.LocalPortNumber"));
        title.add(EnumTypeHandleUtils.getMessage("analysis.PeerAddress"));
        title.add(EnumTypeHandleUtils.getMessage("rpHealthy.PeerAlias"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.peerDeviceIp"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.PeerDeviceName"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.PeerPortNumber"));
        title.add(EnumTypeHandleUtils.getMessage("rpManger.Status"));
        title.add(EnumTypeHandleUtils.getMessage("probeTask.monitoringStatus")); // 检测状态
        return title;
    }

    @Override
    public String getTemplatePath() {
        LanguageEnum localeEnum = LanguageUnits.getDefaultLocaleEnum();
        if (LanguageEnum.ENGLISH.equals(localeEnum)) {
            return "fileTemplate/snmpRepeat_en.xlsx";
        }
        return "fileTemplate/snmpRepeat.xlsx";
    }

    @Override
    public VExcel checkdataList(List<Object> title, List<List<Object>> excleList) {
        title.add(localeMessage.getMessage("deviceDiscover.ErrorMessage"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new LinkedList<>();
        List<List<Object>> completeList = new LinkedList<>();
        for (List<Object> list : excleList) {
            List<Object> checkdata = checkdata(title, list);
            if (checkdata == null) {
                repeatVoList.add(list);
            } else {
                completeList.add(checkdata);
            }
        }
        excelPojo.setExcleList(completeList);
        excelPojo.setRepeatVoList(repeatVoList);
        return excelPojo;
    }

    public List<Object> checkdata(List<Object> title, List<Object> data) {
        // 16 列模板：校验 4本端地址、9对端地址、6本端设备IP
        if (title != null && title.size() > 11) {
            Object obj = data.get(4);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(4) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(4) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
            obj = data.get(9);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(9) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(9) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
            obj = data.get(6);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(6) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(6) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
            return data;
        } else {
            // 原 10 列模板：1本端地址 2对端地址 3本端设备IP
            Object obj = data.get(0);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(0) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            }

            obj = data.get(1);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(1) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }

            obj = data.get(2);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(2) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(2) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }

            obj = data.get(3);
            if (obj == null || "".equals(String.valueOf(obj))) {
                data.add("[" + title.get(3) + localeMessage.getMessage("interfaceManager.ItemCannotBe"));
                return null;
            } else if (!isIp(String.valueOf(obj))) {
                data.add("[" + title.get(3) + localeMessage.getMessage("interfaceManager.TheDataIsIllegal"));
                return null;
            }
        }
        return data;
    }

    @Override
    public Map<String, List<Object>> getExcleMap(VExcel excelPojo, List<Object> title) {
        // 模板：1本端地址 2对端地址 3本端设备IP ；16 列表：4本端地址 9对端地址 6本端设备IP
        Integer[] arr = (title != null && title.size() > 11) ? new Integer[]{4, 9, 6} : new Integer[]{1, 2, 3};

        Map<String, List<Object>> map = new HashMap<>(12);
        List<List<Object>> excleList = new LinkedList<>();

        for (List<Object> list : excelPojo.getExcleList()) {
            String key = "";
            for (Integer index : arr) {
                String value = String.valueOf(list.get(index));
                if (StringUtils.isNotBlank(value)) {
                    value = IpVerify.getShortIPv6(value);
                }
                key += value;
            }
            if (map.get(key) == null || "".equals(String.valueOf(map.get(key)))) {
                map.put(key, list);
                excleList.add(list);
            }
        }

        excelPojo.setExcleList(excleList);
        return map;
    }

    @Override
    public Map<Integer, String> getCode2OperatorMap() {
        Map<Integer, String> map = new HashMap<>(6);
        map.put(OperatorsEnum.OPERATORS_CHINA_MOBILE.code(), OperatorsEnum.OPERATORS_CHINA_MOBILE.lable());
        map.put(OperatorsEnum.OPERATORS_CHINA_UNICOM.code(), OperatorsEnum.OPERATORS_CHINA_UNICOM.lable());
        map.put(OperatorsEnum.OPERATORS_CHINA_TELECOM.code(), OperatorsEnum.OPERATORS_CHINA_TELECOM.lable());
        map.put(OperatorsEnum.OPERATORS_CHINA_NATIONALGRID.code(), OperatorsEnum.OPERATORS_CHINA_NATIONALGRID.lable());
        map.put(OperatorsEnum.OPERATORS_CHINA_OTHER.code(), OperatorsEnum.OPERATORS_CHINA_OTHER.lable());
        return map;
    }


    @Override
    public List<SnmpRepeat> verify(SnmpRepeatQuery snmpRepeatQuery, List<Integer> orgIds, Integer creatorId, Integer orgId) {

        return rpMangerDao.verify(snmpRepeatQuery, orgIds, creatorId, orgId);
    }

    @Override
    public List<SnmpRepeatImportDataVerify> verify(List<Integer> orgIds, Integer creatorId, Integer orgId) {
        return rpMangerDao.importDataVerify(orgIds, creatorId, orgId);
    }

    @Override
    public Map<String, String> getCode2FactoryMap() {
        Map<String, String> map = new HashMap<>(3);
        map.put(String.valueOf(DevFactoryEnum.SNMP_DEV_SIKE.code()), DevFactoryEnum.SNMP_DEV_SIKE.lable());
        map.put(String.valueOf(DevFactoryEnum.SNMP_DEV_HUAWEI.code()), DevFactoryEnum.SNMP_DEV_HUAWEI.lable());
        map.put(String.valueOf(DevFactoryEnum.SNMP_DEV_HUASAN.code()), DevFactoryEnum.SNMP_DEV_HUASAN.lable());
        return map;
    }

    @Override
    public List<String> getTitleList() throws IOException {
        List<List<Object>> excelTemplate = getTemplateList();
        List<String> title = new ArrayList<>();
        for (Object obj : excelTemplate.get(0)) {
            title.add(String.valueOf(obj));
        }
        return title;
    }

    private List<List<Object>> getTemplateList() throws IOException {
        String filename = getTemplatePath();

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
        InputStream is = new FileInputStream(file);
        return ExcelUtils.readXlsxFirstSheet(is);

    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void updateDelete(String ids) {
        List<Integer> idList = ListUtils.StringToList(ids);
        rpMangerDao.updateDeleteStateByIds(idList);
        //任务id写入待清除任务clean_task_excute表中
        rpMangerDao.batchInsertCleanTaskExcute(idList, new Date());
        /***
         *  这里采用异步删除 ，注意 不支持事务操作， 只能使用 编程式事务，注解事务不支持
         *  具体的删除逻辑请参见类：
         *  @see SnmpRepeatDeleteEventServerImpl#handle(com.wdkj.plugs.rpmanger.service.impl.SnmpRepeatDeleteEventServerImpl.SnmpRepeatDeleteEvent)
         */
        snmpRepeatDeleteEventServer.delete(idList);
    }


    @Override
    public Result excelUpdates(List<List<Object>> repeatVoList, Integer orgId) {

        Result<?> resultLisence = lisenceCheck();
        if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
            return resultLisence;
        }
        List<SnmpRepeat> dataLists = Lists.newLinkedList();
        repeatVoList.stream().map(list -> {
            SnmpRepeat snmpRepeat = new SnmpRepeat();
            if (list.size() > 11) {
                // 16 列导入模板
                String obj = String.valueOf(list.get(24));
                snmpRepeat.setId(Long.parseLong(obj));
                snmpRepeat.setSrcIp(String.valueOf(list.get(4)));
                snmpRepeat.setDestIp(String.valueOf(list.get(9)));
                snmpRepeat.setDevIp(String.valueOf(list.get(6)));
                snmpRepeat.setRepeatName(String.valueOf(list.get(1)));
                snmpRepeat.setSrcName(String.valueOf(list.get(5)));
                snmpRepeat.setDestName(String.valueOf(list.get(10)));
                obj = String.valueOf(list.get(11));
                if (isIp(obj)) {
                    snmpRepeat.setPeerIp(obj);
                }
                snmpRepeat.setPeerName(String.valueOf(list.get(12)));
                snmpRepeat.setPeerPort(String.valueOf(list.get(13)));
            } else {
                // 原 10 列导入模板
                String obj = String.valueOf(list.get(10));
                snmpRepeat.setId(Long.parseLong(obj));
                snmpRepeat.setSrcIp(String.valueOf(list.get(1)));
                snmpRepeat.setDestIp(String.valueOf(list.get(2)));
                snmpRepeat.setDevIp(String.valueOf(list.get(3)));
                snmpRepeat.setRepeatName(String.valueOf(list.get(4)));
                snmpRepeat.setSrcName(String.valueOf(list.get(5)));
                snmpRepeat.setDestName(String.valueOf(list.get(6)));
                obj = String.valueOf(list.get(7));
                if (isIp(obj)) {
                    snmpRepeat.setPeerIp(obj);
                }
                snmpRepeat.setPeerName(String.valueOf(list.get(8)));
                snmpRepeat.setPeerPort(String.valueOf(list.get(9)));
            }
            snmpRepeat.setUpdateTime(new Date());
            /*Result<?> resultLisence = lisenceCheck();
            if (resultLisence.getCode() != MessageEnum.SUCCESS.code()) {
                return resultLisence;
            }*/

            //复制值
            snmpRepeat.copyAttributeToShow();
            if (StringUtils.isNotBlank(snmpRepeat.getSrcIp())) {
                snmpRepeat.setSrcIp(IpVerify.getShortIPv6(snmpRepeat.getSrcIp()));
            }
            if (StringUtils.isNotBlank(snmpRepeat.getDestIp())) {
                snmpRepeat.setDestIp(IpVerify.getShortIPv6(snmpRepeat.getDestIp()));
            }
            if (StringUtils.isNotBlank(snmpRepeat.getDevIp())) {
                snmpRepeat.setDevIp(IpVerify.getShortIPv6(snmpRepeat.getDevIp()));
            }
            if (StringUtils.isNotBlank(snmpRepeat.getPeerIp())) {
                snmpRepeat.setPeerIp(IpVerify.getShortIPv6(snmpRepeat.getPeerIp()));
            }
            return snmpRepeat;
        }).collect(Collectors.toList()).forEach(dataLists::add);

        rpMangerService.excelUpdates(dataLists);

//        rpMangerDao.exportUpdateByPrimaryKeySelective(snmpRepeat);
        return new Result(MessageEnum.SUCCESS, MessageEnum.SUCCESS.lable());
    }

    @Transactional(rollbackFor = Exception.class)
    @Override
    public void excelUpdates(List<SnmpRepeat> repeatVoList) {

        for (SnmpRepeat snmpRepeat : repeatVoList) {
            rpMangerDao.updateByPrimaryKeySelective(snmpRepeat);
            //修改对端信息
            rpMangerDao.updatePeerSnmpRepeat(snmpRepeat);
        }
    }

    @Override
    public void excelAdds(List<List<Object>> excleList, Integer orgId) {


        for (List<Object> list : excleList) {
            SnmpRepeat snmpRepeat = new SnmpRepeat();

            snmpRepeat.setSrcIp(String.valueOf(list.get(1)));
            snmpRepeat.setDestIp(String.valueOf(list.get(2)));
            snmpRepeat.setRepeatName(String.valueOf(list.get(3)));
            String clientName = String.valueOf(list.get(4));
            Org org = getOrg(clientName, orgId);
            snmpRepeat.setOrgId(org != null ? org.getId() : null);

            snmpRepeat.setSrcName(String.valueOf(list.get(5)));
            snmpRepeat.setDestName(String.valueOf(list.get(6)));
            String obj = String.valueOf(list.get(7));
            if (isIp(obj)) {
                snmpRepeat.setPeerIp(obj);
            }
            snmpRepeat.setPeerName(String.valueOf(list.get(8)));

            snmpRepeat.setPeerPort(String.valueOf(list.get(9)));
            // 存入用户输入的值
            snmpRepeat.copyAttributeToShow();
            // 本端地址IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getSrcIp())) {
                snmpRepeat.setSrcIp(IpVerify.getShortIPv6(snmpRepeat.getSrcIp()));
            }
            // 对端地址IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getDestIp())) {
                snmpRepeat.setDestIp(IpVerify.getShortIPv6(snmpRepeat.getDestIp()));
            }
            // 对端设备IP缩写ipv6
            if (StringUtils.isNotBlank(snmpRepeat.getDevIp())) {
                snmpRepeat.setDevIp(IpVerify.getShortIPv6(snmpRepeat.getDevIp()));
            }
            if (StringUtils.isNotBlank(snmpRepeat.getPeerIp())) {
                snmpRepeat.setPeerIp(IpVerify.getShortIPv6(snmpRepeat.getPeerIp()));
            }

            snmpRepeat.setCreateTime(new Date());
            snmpRepeat.setUpdateTime(new Date());
            snmpRepeat.setDeleteFlag(0);

            rpMangerDao.insert(snmpRepeat);

        }
    }

    private Org queryOrg(String name) {
        List<Org> list = orgQueryService.queryOrgByName(name);
        if (list.size() > 0) {
            return list.get(0);
        }
        return null;
    }

    private Org getOrg(String name, Integer orgId) {
        Org org = queryOrg(name);
        if (org == null) {
            org = addOrg(name, orgId);
        }
        return org;
    }

    public Org addOrg(String name, Integer orgId) {
        Org org = new Org();
        org.setOrgName(name);
        org.setParentId(orgId);
        org.setOrgCode(name);
        String url = serviceUrl + "/org/add";
        String str = restTemplate.postForObject(url, org, String.class);
        JSONObject resObj = JSONObject.parseObject(str);
        logger.info("add org result:" + resObj);
        if (resObj.getInteger(CODE) == MessageEnum.SUCCESS.code()) {
            org = queryOrg(name);
            return org;
        }
        return null;
    }


    @Override
    public Integer updateAlarmConfig(SnmpRepeatQuery snmpRepeatQuery, List<Integer> orgIds, Integer creatorId) {
        if (ALL.equals(snmpRepeatQuery.getIds())) {
            snmpRepeatQuery.setIds(null);
        } else {
            List<SnmpRepeat> repeats = rpMangerDao.getRepeatState(snmpRepeatQuery.getIds());
            for (SnmpRepeat repeat : repeats) {
                if (repeat.getDeleteFlag() == 1) {
                    return 0;
                }
            }
        }
        snmpRepeatQuery.setLastUpdateTs(DateUtil.getTs());
        rpMangerDao.updateAlarmConfig(snmpRepeatQuery, orgIds, creatorId);
        return 1;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer updateRepeatHide(String ids, Integer hideFlag) {
        if (StringUtils.isNotEmpty(ids)) {
            List<SnmpRepeat> repeats = rpMangerDao.getRepeatState(ids);
            for (SnmpRepeat repeat : repeats) {
                if (repeat.getDeleteFlag() == 1) {
                    return 0;
                }
            }
            rpMangerDao.updateRepeatHide(ids, hideFlag);
            if (hideFlag == 1) {
                //删除所有相关的告警
                List<Integer> tempIds = ListUtils.toListSort(ids);
                rpMangerDao.deleteRepeatAlarm(tempIds);
                rpMangerDao.deleteRepeatAlarmHistory(tempIds);
                rpMangerDao.deleteRepeatAlarmDerive(tempIds);
                rpMangerDao.deleteRepeatAlarmDeriveHistory(tempIds);
                clickRpMangerDao.deleteRepeatRunTime(tempIds);
            }
        }
        return 1;
    }

    @Override
    public PageList<Map<String, Object>> getHideRepeatList(SnmpRepeatQuery snmpRepeatQuery, List<Integer> orgIds, Integer creatorId) {
        PageBounds bounds = new PageBounds(snmpRepeatQuery.getPageNo(), snmpRepeatQuery.getPageSize());
        PageList<Map<String, Object>> list = rpMangerDao.getHideRepeatList(snmpRepeatQuery, orgIds, creatorId, bounds);
        if (!CollectionUtils.isEmpty(list)) {
            // 替换数据
            list.forEach(objectMap -> {
                // 替换数据
                objectMap.put("devIp", objectMap.getOrDefault("showDevIp", ""));
                objectMap.put("srcIp", objectMap.getOrDefault("showSrcIp", ""));
                objectMap.put("peerIp", objectMap.getOrDefault("showPeerIp", ""));
                objectMap.put("destIp", objectMap.getOrDefault("showDestIp", ""));
            });

        }
        return list;
    }

    @Override
    public SnmpRepeat getSnmpRepeatById(Integer id) {
        SnmpRepeat snmpRepeat = rpMangerDao.getSnmpRepeatById(id);
        if (snmpRepeat != null) {
            // snmp_repeat 表中的 dev_id 等于 device 表的ID
            // snmp_task 表中的 dev_id 等于 snmp_dev_info 表中的Id
            // snmp_dev_info 表中的 dev_id 等于 device 表中的 ID

            // 替换数据
            snmpRepeat.copyAttribute();

            SnmpRepeatMatchFlowPO snmpRepeatMatchFlowPO = snmpRepeatMatchFlowService.queryMatchFlow(snmpRepeat.getId());
            if (Objects.nonNull(snmpRepeatMatchFlowPO)) {
                snmpRepeat.setFlowDevId(snmpRepeatMatchFlowPO.getDevId());
                snmpRepeat.setFlowPortId(snmpRepeatMatchFlowPO.getInterfaceId());
                snmpRepeat.setFlowMatchingType(snmpRepeatMatchFlowPO.getMatchingType());
            }
            List<SnmpTask> snmpTask = new LinkedList<>();
//            Integer deviceId = snmpRepeat.getDevId();
//            Integer snmpDevInfoId =  rpMangerDao.querySnmpDevInfoByDeviceId(deviceId);
//            if(Objects.nonNull(snmpDevInfoId)){
//                snmpTask = rpMangerDao.getSnmpTask(snmpDevInfoId);
//                if (CollectionUtils.isEmpty(snmpTask)) {
//                    snmpTask = Collections.EMPTY_LIST;
//                }
//            }
            snmpRepeat.setTaskList(snmpTask);

        }
        return snmpRepeat;
    }

    @Override
    public int selectSpecialDataAllByRepeatIds(List<Integer> ids) {
        return rpMangerDao.selectSpecialDataAllByRepeatIds(ids);
    }

    @Override
    public Result removeBindWithSpecial(HttpServletRequest request, String ids) {
        if (StringUtils.isNotEmpty(ids)) {
            List<String> codeList = rpMangerDao.getRepeatCodeList(ids);
            String codes = codeList.stream().collect(Collectors.joining(","));
            String functionName = "/link/updateAllBySnmpCode";
            HttpHeaders headers = new HttpHeaders();
            headers.add("tokenId", request.getHeader("tokenId"));
            headers.add("Cookie", request.getHeader("Cookie"));
            headers.setContentType(MediaType.APPLICATION_FORM_URLENCODED);
            MultiValueMap<String, String> params = new LinkedMultiValueMap<>();
            params.add("codes", codes);
            HttpEntity<MultiValueMap<String, String>> requestEntity = new HttpEntity<>(params, headers);
            Result result = restTemplate.postForObject(serviceUrl + functionName, requestEntity, Result.class);
            if (result.getCode() == MessageEnum.SUCCESS.code()) {
                return result;
            } else {
                logger.info("解除绑定失败");
                return new Result<>(MessageEnum.FAIL);
            }
//            if (!CollectionUtils.isEmpty(codeList)) {
//                rpMangerDao.removeBindWithSpecial(codeList);
//            }
        }
        return null;
    }

    @Override
    public Integer getRepeatStateById(Integer id) {
        return rpMangerDao.getRepeatStateById(id);
    }

    @Override
    public SnmpRepeat getRepeatById(Integer id) {
        return rpMangerDao.getSnmpRepeatById(id);
    }

    @Override
    public SnmpRepeat selectByById(Integer id) {
        return rpMangerDao.selectByById(id);
    }

    @SuppressWarnings("rawtypes")
    @Override
    public Result<?> lisenceCheck() {
        String url = serviceUrl + "/lisence/check";
        return restTemplate.postForObject(url, null, Result.class);
    }


    @Override
    public String setLisenceLimit(String ids, Object data) {
        Map<String, Object> map = (Map<String, Object>) data;
        Integer addNum = Integer.valueOf(String.valueOf(map.get("addNum")));
        String[] arr = ids.split(",");
        if (arr.length > addNum) {
            String idstr = "";
            for (int i = 0; i < addNum; i++) {
                idstr += arr[i] + ",";
            }
            ids = idstr.substring(0, idstr.length() - 1);
        }
        return ids;
    }

    @Override
    public List<SnmpRepeat> selectByName(Long id, String repeatName) {
        return rpMangerDao.selectByName(id, repeatName);
    }

    @Override
    public List<Device> getSnmpDeviceList(List<Integer> orgIds, Integer id) {
        SnmpRepeat snmpRepeat = rpMangerDao.getSnmpRepeatById(id);
        if (Objects.isNull(snmpRepeat)) {
            return Collections.EMPTY_LIST;
        }
        Integer devId = snmpRepeat.getDevId();
        String code = rpMangerDao.getSysgetherCodeById(devId);
        if (StringUtils.isBlank(code)) {
            return Collections.EMPTY_LIST;
        }
        List<Device> deviceDataList = rpMangerDao.getDeviceDataList(orgIds, code);
        if (!CollectionUtils.isEmpty(deviceDataList)) {
            deviceDataList.forEach(Device::copyAttribute);
        }
        return deviceDataList;
    }
}
