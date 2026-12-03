package com.wdkj.plugs.peertopeertopology.service.impl;

import com.alibaba.fastjson.JSONArray;
import com.alibaba.fastjson.JSONObject;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.wdkj.plugs.bean.ResultCk;
import com.wdkj.plugs.core.enu.EventTypeEnum;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.LogContent;
import com.wdkj.plugs.core.model.po.Org;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.core.service.IOrgQueryService;
import com.wdkj.plugs.core.service.ISysAuditLogQueryService;
import com.wdkj.plugs.core.support.DynamicTableContext;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.bo.device.BatchNodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.DestIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.NodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.VirtualHostNodeQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.po.route.EngineLinkRouteResultPo;
import com.wdkj.plugs.model.po.route.EngineRouteTaskLinkNumPo;
import com.wdkj.plugs.model.to.TraceRouteData;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.peertopeertopology.dao.click.IPeertopeerTopologyClickDao;
import com.wdkj.plugs.peertopeertopology.dao.mysql.IPeertopeerTopologyDao;
import com.wdkj.plugs.peertopeertopology.service.IPeertopeerTopologyService;
import com.wdkj.plugs.utils.check.CheckUtil;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.LanguageEnum;
import com.wdkj.plugs.utils.enu.MessageEnum;
import com.wdkj.plugs.utils.enu.StatusEnum;
import com.wdkj.plugs.utils.language.LanguageUnits;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.web.client.RestTemplate;

import jakarta.servlet.http.HttpServletRequest;
import java.text.DecimalFormat;
import java.util.*;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.FIGURE_2;

/**
 * Description:
 * Created by zengrong ON 2023/06/15.
 */
@Service("peertopeerTopologyService")
public class PeertopeerTopologyServiceImpl implements IPeertopeerTopologyService {
    @Autowired
    private LocaleMessage localeMessage;
    private static Logger logger = LoggerFactory.getLogger(PeertopeerTopologyServiceImpl.class);
    //是否是科来接口
    @Value("${kelai.enable:false}")
    boolean isKelai;

    @Autowired
    private IPeertopeerTopologyDao peertopeerTopologyMapper;

    @Autowired
    private IPeertopeerTopologyClickDao peertopeerTopologyClickMapper;


    @Value("${anpm.service.address}")
    private String serverAddress;

    @Autowired
    private RestTemplate restTemplateUtil;

    @Autowired
    private ISysAuditLogQueryService sysAuditLogQueryService;

    @Autowired
    private IOrgQueryService orgQueryService;

    @Autowired
    private PeerToPeerRestTemplateAware peerToPeerRestTemplateAware;

    @Value("${delayPacketLossFlowQueryHour:8}")
    private Integer delayPacketLossFlowQueryHour;

    @Override
    public Map<String, Object> getPageList(User user, PeertopeerTopologyQuery peertopeerTopologyQuery, Integer pageNo, Integer pageSize, HttpServletRequest request) {
        Map<String, Object> listPages = new HashMap<>();
        listPages.put("total", 0);
        listPages.put("size", pageSize);
        listPages.put("pages", pageNo);
        listPages.put("current", pageNo);
        listPages.put("records", new ArrayList<>());
        String keyWord = peertopeerTopologyQuery.getKeyWord();
        List<PeertopeerTopologyVo> pageList = peertopeerTopologyMapper.getPageList(peertopeerTopologyQuery);
        Map<Integer, VSysDialConfigVo> taskMap = new HashMap<>();
        Map<Integer, Link> engineRouteMap = new HashMap<>();
        Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap = new HashMap<>();
        if (null != pageList && pageList.size() > 0) {
            List<Integer> startTaskIds = pageList.stream().map(pt -> pt.getStartTaskId()).collect(Collectors.toList());
            List<Integer> endTaskIds = pageList.stream().map(pt -> pt.getEndTaskId()).collect(Collectors.toList());
            List<Integer> allTaskIds = new ArrayList<>();
            allTaskIds.addAll(startTaskIds);
            allTaskIds.addAll(endTaskIds);
            allTaskIds = allTaskIds.stream().distinct().collect(Collectors.toList());
            //获取任务ip和任务名称
            List<VSysDialConfigVo> vSysDialConfigVos = peertopeerTopologyMapper.findVSysDialConfigVosByTaskIds(allTaskIds);
            if (null != vSysDialConfigVos && vSysDialConfigVos.size() > 0) {
                Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(allTaskIds);
                for (VSysDialConfigVo task : vSysDialConfigVos) {
                    task.setDestIpName(destIpNameDataMap.getOrDefault(task.getTaskId(), ""));
                    taskMap.put(task.getId(), task);
                }
            }
            //处理开始任务和目标任务最新活跃路径节点信息存放在map集合中
            handleRoutesTopologyInfo(engineRouteMap, gongHangLinkFigureBoMap, allTaskIds, peertopeerTopologyQuery);
        }
        List<PeertopeerTopologyVo> resPageList = new ArrayList<>();
        for (PeertopeerTopologyVo peertopeerTopologyVo : pageList) {

            VSysDialConfigVo startVSysDialConfigVo = taskMap.get(peertopeerTopologyVo.getStartTaskId());
            if (null != startVSysDialConfigVo) {
                peertopeerTopologyVo.setStartTaskIp(null != startVSysDialConfigVo ? startVSysDialConfigVo.getDestIp() : "");
                peertopeerTopologyVo.setStartTaskName(null != startVSysDialConfigVo ? startVSysDialConfigVo.getDestIpName() : "");
            }
            peertopeerTopologyVo.setStartEngineRouteId(null != engineRouteMap.get(peertopeerTopologyVo.getStartTaskId()) ? engineRouteMap.get(peertopeerTopologyVo.getStartTaskId()).getId() : null);

            VSysDialConfigVo endVSysDialConfigVo = taskMap.get(peertopeerTopologyVo.getEndTaskId());
            if (null != endVSysDialConfigVo) {
                peertopeerTopologyVo.setEndTaskIp(null != endVSysDialConfigVo ? endVSysDialConfigVo.getDestIp() : "");
                peertopeerTopologyVo.setEndTaskName(null != endVSysDialConfigVo ? endVSysDialConfigVo.getDestIpName() : "");
            }
            peertopeerTopologyVo.setEndEngineRouteId(null != engineRouteMap.get(peertopeerTopologyVo.getEndTaskId()) ? engineRouteMap.get(peertopeerTopologyVo.getEndTaskId()).getId() : null);
            //关键词过滤
            if (matchKeyWord(keyWord, peertopeerTopologyVo)) {
                continue;
            }
            //处理监测状态
            handleMonitorStatus(gongHangLinkFigureBoMap, peertopeerTopologyVo);
            //监测状态过滤
            if (null != peertopeerTopologyQuery.getMonitorStatus()) {
                if (!peertopeerTopologyVo.getMonitorStatus().equals(peertopeerTopologyQuery.getMonitorStatus())) {
                    continue;
                }
            }
            resPageList.add(peertopeerTopologyVo);
        }
        listPages.put("total", resPageList.size());
        listPages.put("records", resPageList.size() == 0 ? Collections.EMPTY_LIST : resPageList.stream().skip((pageNo - 1) * pageSize).limit(pageSize).collect(Collectors.toList()));
        return listPages;
    }

    @Override
    public Map<String, Object> getNewPageList(User user, PeertopeerTopologyQuery peertopeerTopologyQuery, Integer pageNo, Integer pageSize, HttpServletRequest request) {
        Map<String, Object> listPages = new HashMap<>();
        listPages.put("total", 0);
        listPages.put("size", pageSize);
        listPages.put("pages", pageNo);
        listPages.put("current", pageNo);
        listPages.put("records", new ArrayList<>());
        String keyWord = peertopeerTopologyQuery.getKeyWord();
        // 路径拓扑过滤
        List<NewPeertopeerTopologyVo> resPageList = handlefindNewPageList(peertopeerTopologyQuery, keyWord);
        listPages.put("total", resPageList.size());
        listPages.put("records", resPageList.size() == 0 ? Collections.EMPTY_LIST : resPageList.stream().skip((pageNo - 1) * pageSize).limit(pageSize).collect(Collectors.toList()));
        return listPages;
    }

    /**
     * 处理拨测任务目标ip名称
     *
     * @param taskIds
     */
    public Map<Integer, String> queryDialConfigVoDestIpName(List<Integer> taskIds) {
        DestIpDeviceNameQuery query = new DestIpDeviceNameQuery();
        query.setTaskIds(taskIds);
        List<NodeIpDeviceName> dataList = peerToPeerRestTemplateAware.findTaskDestIpNameByTaskId(query);
        if (CollectionUtils.isEmpty(dataList)) {
            return Collections.EMPTY_MAP;
        }
        return dataList.stream().filter(t -> StringUtils.isNotBlank(t.getDeviceName())).collect(Collectors.toMap(NodeIpDeviceName::getTaskId, NodeIpDeviceName::getDeviceName));
    }


    @Override
    public List<NewPeertopeerTopologyVo> findPeertopeerTopologyByIds(PeertopeerTopologyQuery peertopeerTopologyQuery) {
        List<NewPeertopeerTopologyVo> list = new ArrayList<>();
        String keyWord = peertopeerTopologyQuery.getKeyWord();
        List<NewPeertopeerTopologyVo> resPageList = handlefindNewPageList(peertopeerTopologyQuery, keyWord);
        list = resPageList.size() == 0 ? Collections.EMPTY_LIST : resPageList.stream().skip((peertopeerTopologyQuery.getPageNo() - 1) * peertopeerTopologyQuery.getPageSize()).limit(peertopeerTopologyQuery.getPageSize()).collect(Collectors.toList());
        return list;
    }

    private List<NewPeertopeerTopologyVo> handlefindNewPageList(PeertopeerTopologyQuery peertopeerTopologyQuery, String keyWord) {
        // 路径拓扑过滤
        List<Integer> filterTaskIds = new ArrayList<>(5);
        if (StringUtils.isNotEmpty(peertopeerTopologyQuery.getFilterTaskId())) {
            String[] split = peertopeerTopologyQuery.getFilterTaskId().split(",");
            for (int i = 0; i < split.length; i++) {
                try {
                    filterTaskIds.add(Integer.parseInt(split[i]));
                } catch (NumberFormatException e) {

                }
            }
        } else {
            //需要一个默认值，否则删除列表会查询出全表
            filterTaskIds.add(-1);
        }
        List<NewPeertopeerTopologyVo> pageList = peertopeerTopologyMapper.getNewPageList(peertopeerTopologyQuery, filterTaskIds);
        Map<Integer, List<PeerToPeerTopologySubtaskVo>> peerToPeerTopologySubtaskVoVoMap = new HashMap<>();
        Map<Integer, VSysDialConfigVo> taskMap = new HashMap<>();
        Map<Integer, Link> engineRouteMap = new HashMap<>();
        Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap = new HashMap<>();
        Map<Integer, VSysGetherVo> sysGetherVoMap = new HashMap<>();
        List<NewPeertopeerTopologyVo> resPageList = new ArrayList<>();
        /*Map<String, NodeIpDeviceName> destIpDeviceNamesMap = new HashMap<>();*/
        if (!CollectionUtils.isEmpty(pageList)) {
            //通过端对端拓扑图id查询子任务信息集合
            List<Integer> peertopeerTopologyIds = pageList.stream().map(pt -> pt.getId()).collect(Collectors.toList());
            List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtasks = peertopeerTopologyMapper.findPeerToPeerTopologySubtaskIdsByPeertopeerTopologyIds(peertopeerTopologyIds);
            if (!CollectionUtils.isEmpty(peerToPeerTopologySubtasks)) {
                //获取端对端拓扑图子任务分组根据端对端拓扑图id设置map的key值
                peerToPeerTopologySubtaskVoVoMap = peerToPeerTopologySubtasks.stream().collect(Collectors.groupingBy(PeerToPeerTopologySubtaskVo::getPeerToPeerTopologyId));
                //获取任务ids并去重
                List<Integer> peerToPeerTopologySubtaskIds = peerToPeerTopologySubtasks.stream().map(ps -> ps.getSysDialConfigId()).collect(Collectors.toList());
                peerToPeerTopologySubtaskIds = peerToPeerTopologySubtaskIds.stream().distinct().collect(Collectors.toList());

                //获取任务并根据任务id设置map的key值
                List<VSysDialConfigVo> vSysDialConfigVos = peertopeerTopologyMapper.findVSysDialConfigVosByTaskIds(peerToPeerTopologySubtaskIds);
                if (!CollectionUtils.isEmpty(vSysDialConfigVos)) {
                    Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(peerToPeerTopologySubtaskIds);
                    taskMap = vSysDialConfigVos.stream().filter(sysDialConfigVo -> {
                        sysDialConfigVo.setDestIpName(destIpNameDataMap.getOrDefault(sysDialConfigVo.getId(), ""));
                        return true;
                    }).collect(Collectors.toMap(VSysDialConfigVo::getId, task -> task));
                }
                //处理所有任务最新活跃路径节点信息存放在map集合中
                handleNewRoutesTopologyInfo(engineRouteMap, gongHangLinkFigureBoMap, peerToPeerTopologySubtaskIds, peertopeerTopologyQuery);
                //获取探针信息
                List<VSysGetherVo> sysGetherList = peertopeerTopologyMapper.findSysGetherListByOrgIds(peertopeerTopologyQuery.getOrgIds());
                if (!CollectionUtils.isEmpty(sysGetherList)) {
                    sysGetherVoMap = sysGetherList.stream().collect(Collectors.toMap(VSysGetherVo::getId, gether -> gether));
                }

                //处理拨测任务目标ip名称
                /*List<Integer> taskIds = new ArrayList<>程序异常();
                List<String> destIps = new ArrayList<>();
                for (VSysDialConfigVo vSysDialConfigVo:vSysDialConfigVos) {
                    taskIds.add(vSysDialConfigVo.getId());
                    destIps.add(vSysDialConfigVo.getDestIp());
                }
                List<Integer> orgIds = new ArrayList<>();
                if(!CollectionUtils.isEmpty(peertopeerTopologyQuery.getOrgIds())){
                    orgIds.addAll(peertopeerTopologyQuery.getOrgIds());
                }
                destIpDeviceNamesMap = handleVSysDialConfigVoDestIpName(orgIds, resPageList, taskIds, destIps);*/
            }
            for (NewPeertopeerTopologyVo peertopeerTopologyVo : pageList) {
                List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtaskVos = peerToPeerTopologySubtaskVoVoMap.get(peertopeerTopologyVo.getId());
                if (CollectionUtils.isEmpty(peerToPeerTopologySubtaskVos)) {
                    continue;
                }
                //拼接探针名称
                List<String> probeIds = peerToPeerTopologySubtaskVos.stream().map(p -> p.getProbeId()).distinct().collect(Collectors.toList());
                List<String> probeNames = new ArrayList<>();
                List<String> probeIps = new ArrayList<>();
                if (!CollectionUtils.isEmpty(probeIds)) {
                    for (String probeId : probeIds) {
                        if (null != sysGetherVoMap.get(Integer.parseInt(probeId))) {
                            probeNames.add(sysGetherVoMap.get(Integer.parseInt(probeId)).getName());
                            probeIps.add(sysGetherVoMap.get(Integer.parseInt(probeId)).getIp());
                        }
                    }
                }
                peertopeerTopologyVo.setProbeName(probeNames.stream().collect(Collectors.joining(",")));
                peertopeerTopologyVo.setProbeIp(probeIps.stream().collect(Collectors.joining(",")));
                //开始任务信息和目标任务信息
                if (null != taskMap.get(peerToPeerTopologySubtaskVos.get(0).getSysDialConfigId())) {
                    VSysDialConfigVo startTask = taskMap.get(peerToPeerTopologySubtaskVos.get(0).getSysDialConfigId());
                    peertopeerTopologyVo.setStartTaskIp(startTask.getDestIp());
                    peertopeerTopologyVo.setStartTaskName(startTask.getDestIpName());
                    peertopeerTopologyVo.setStartTaskId(startTask.getId());
                    /*if(null != destIpDeviceNamesMap.get(startTask.getDestIp())){
                        peertopeerTopologyVo.setStartTaskName(destIpDeviceNamesMap.get(startTask.getDestIp()).getDeviceName());
                    }*/
                }
                if (null != taskMap.get(peerToPeerTopologySubtaskVos.get(peerToPeerTopologySubtaskVos.size() - 1).getSysDialConfigId())) {
                    VSysDialConfigVo endTask = taskMap.get(peerToPeerTopologySubtaskVos.get(peerToPeerTopologySubtaskVos.size() - 1).getSysDialConfigId());
                    peertopeerTopologyVo.setEndTaskIp(endTask.getDestIp());
                    peertopeerTopologyVo.setEndTaskId(endTask.getId());
                    /*if(null != destIpDeviceNamesMap.get(endTask.getDestIp())){
                        peertopeerTopologyVo.setEndTaskName(destIpDeviceNamesMap.get(endTask.getDestIp()).getDeviceName());
                    }*/
                    peertopeerTopologyVo.setEndTaskName(endTask.getDestIpName());
                }
                //关键词过滤
                if (newMatchKeyWord(keyWord, peertopeerTopologyVo)) {
                    continue;
                }
                peerToPeerTopologySubtaskVos = peerToPeerTopologySubtaskVos.stream().sorted(Comparator.comparing(PeerToPeerTopologySubtaskVo::getOrderNum)).collect(Collectors.toList());
                //拼接任务并处理监测状态
                handleManyTaskMontage(peerToPeerTopologySubtaskVos, gongHangLinkFigureBoMap, peertopeerTopologyVo);
                //监测状态过滤
                if (null != peertopeerTopologyQuery.getMonitorStatus()) {
                    if (!peertopeerTopologyVo.getMonitorStatus().equals(peertopeerTopologyQuery.getMonitorStatus())) {
                        continue;
                    }
                }
                resPageList.add(peertopeerTopologyVo);
            }
        }
        return resPageList;
    }

    /**
     * 多个任务最新活跃路径进行拼接路径
     *
     * @param
     */
    private void handleManyTaskMontage(List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtasks, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap, NewPeertopeerTopologyVo peertopeerTopologyVo) {
        // 复制Map集合
        Map<Integer, List<GongHangLinkFigureBo>> copiedMap = new HashMap<>();
        for (Map.Entry<Integer, List<GongHangLinkFigureBo>> entry : gongHangLinkFigureBoMap.entrySet()) {
            Integer key = entry.getKey();
            List<GongHangLinkFigureBo> value = entry.getValue();
            List<GongHangLinkFigureBo> copiedValue = new ArrayList<>();
            for (GongHangLinkFigureBo bo : value) {
                try {
                    GongHangLinkFigureBo newGongHangLinkFigureBo = (GongHangLinkFigureBo) bo.clone();
                    copiedValue.add(newGongHangLinkFigureBo);
                } catch (Exception e) {

                }
            }
            copiedMap.put(key, copiedValue);
        }
        List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList = newHandleManyRouteMontageGongHangLinkFigureBos(peerToPeerTopologySubtasks, copiedMap);
        if (CollectionUtils.isEmpty(montageGongHangLinkFigureBoList)) {
            peertopeerTopologyVo.setMonitorStatus(4);
        } else {
            boolean isBroken = false;
            boolean isDegradation = false;
            peertopeerTopologyVo.setMonitorStatus(1);
            for (GongHangLinkFigureBo gongHangLinkFigureBo : montageGongHangLinkFigureBoList) {
                if (Objects.isNull(gongHangLinkFigureBo.getIsBroken())) {
                    continue;
                }
                if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                    isBroken = true;
                } else if (2 == gongHangLinkFigureBo.getIsBroken()) {
                    isDegradation = true;
                }
            }
            if (isDegradation) {
                peertopeerTopologyVo.setMonitorStatus(2);
            }
            if (isBroken) {
                peertopeerTopologyVo.setMonitorStatus(3);
            }
        }
    }

    /**
     * 处理多个路径拼接
     *
     * @param peerToPeerTopologySubtasks
     * @param gongHangLinkFigureBoMap
     * @return
     */
    private List<GongHangLinkFigureBo> newHandleManyRouteMontageGongHangLinkFigureBos(List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtasks, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap) {
        List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList = new ArrayList<>();
        try {
            for (int i = 0; i < peerToPeerTopologySubtasks.size() - 1; i++) {
                PeerToPeerTopologySubtaskVo startPeerToPeerTopologySubtaskVo = peerToPeerTopologySubtasks.get(i);
                PeerToPeerTopologySubtaskVo nextPeerToPeerTopologySubtaskVo = peerToPeerTopologySubtasks.get(i + 1);
                //1获取开始拓扑路径信息和下一个拓扑路径信息
                List<GongHangLinkFigureBo> startGongHangLinkFigureBoList = new ArrayList<>();
                List<GongHangLinkFigureBo> nextGongHangLinkFigureBoList = new ArrayList<>();
                //上一个任务活跃路径根据方向换向
                startGongHangLinkFigureBoList = gongHangLinkFigureBoMap.get(startPeerToPeerTopologySubtaskVo.getSysDialConfigId());
                for (int j = 0; j < startGongHangLinkFigureBoList.size(); j++) {
                    startGongHangLinkFigureBoList.get(j).setDirection(startPeerToPeerTopologySubtaskVo.getDirection());
                }
                if (1 == startPeerToPeerTopologySubtaskVo.getDirection()) {
                    Collections.reverse(startGongHangLinkFigureBoList);
                    //反向之后再把前一个节点状态(和颜色)复制给后一个节点状态(和颜色)
                    List<GongHangLinkFigureBo> newStartGongHangLinkFigureBoList = new ArrayList<>();
                    for (int j = 0; j < startGongHangLinkFigureBoList.size(); j++) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = (GongHangLinkFigureBo) startGongHangLinkFigureBoList.get(j).clone();
                        if (j > 0) {
                            newGongHangLinkFigureBo.setIsBroken(startGongHangLinkFigureBoList.get(j - 1).getIsBroken());
                            newGongHangLinkFigureBo.setNodeColor(startGongHangLinkFigureBoList.get(j - 1).getNodeColor());
                            newGongHangLinkFigureBo.setLineColor(startGongHangLinkFigureBoList.get(j - 1).getLineColor());
                            newGongHangLinkFigureBo.setLastIp(startGongHangLinkFigureBoList.get(j - 1).getIP1());
                        } else {
                            //处理反向的第一个节点，1当最后一个节点为劣化，反向的时候第一个节点变正常，2当最后节点为中断，反向后第一个节点变灰色，3当最后一个节点是灰色，反向第一个节点也是灰色
                            if (null != newGongHangLinkFigureBo.getIsBroken()) {
                                if (2 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor(null);
                                    newGongHangLinkFigureBo.setLineColor(null);
                                } else if (1 == newGongHangLinkFigureBo.getIsBroken() || 3 == newGongHangLinkFigureBo.getIsBroken() || 7 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor("g");
                                    newGongHangLinkFigureBo.setLineColor("g");
                                }
                            }
                        }
                        newStartGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                    }
                    startGongHangLinkFigureBoList = newStartGongHangLinkFigureBoList;
                }
                //下一个任务活跃路径根据方向换向
                nextGongHangLinkFigureBoList = gongHangLinkFigureBoMap.get(nextPeerToPeerTopologySubtaskVo.getSysDialConfigId());
                for (int j = 0; j < nextGongHangLinkFigureBoList.size(); j++) {
                    nextGongHangLinkFigureBoList.get(j).setDirection(nextPeerToPeerTopologySubtaskVo.getDirection());
                    if (j > 0) {
                        nextGongHangLinkFigureBoList.get(j).setLastIp(nextGongHangLinkFigureBoList.get(j - 1).getIP1());
                    }
                }
                if (1 == nextPeerToPeerTopologySubtaskVo.getDirection()) {
                    //反向之后再把前一个节点状态(和颜色)复制给后一个节点状态(和颜色)
                    Collections.reverse(nextGongHangLinkFigureBoList);
                    List<GongHangLinkFigureBo> newNextGongHangLinkFigureBoList = new ArrayList<>();
                    for (int j = 0; j < nextGongHangLinkFigureBoList.size(); j++) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = (GongHangLinkFigureBo) nextGongHangLinkFigureBoList.get(j).clone();
                        if (j > 0) {
                            newGongHangLinkFigureBo.setIsBroken(nextGongHangLinkFigureBoList.get(j - 1).getIsBroken());
                            newGongHangLinkFigureBo.setNodeColor(nextGongHangLinkFigureBoList.get(j - 1).getNodeColor());
                            newGongHangLinkFigureBo.setLineColor(nextGongHangLinkFigureBoList.get(j - 1).getLineColor());
                            newGongHangLinkFigureBo.setLastIp(nextGongHangLinkFigureBoList.get(j - 1).getIP1());
                        } else {
                            //处理反向的第一个节点，1当最后一个节点为劣化，反向的时候第一个节点变正常，2当最后节点为中断，反向后第一个节点变灰色，3当最后一个节点是灰色，反向第一个节点也是灰色
                            if (null != newGongHangLinkFigureBo.getIsBroken()) {
                                if (2 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor(null);
                                    newGongHangLinkFigureBo.setLineColor(null);
                                } else if (1 == newGongHangLinkFigureBo.getIsBroken() || 3 == newGongHangLinkFigureBo.getIsBroken() || 7 == newGongHangLinkFigureBo.getIsBroken()) {
                                    newGongHangLinkFigureBo.setIsBroken(0);
                                    newGongHangLinkFigureBo.setNodeColor("g");
                                    newGongHangLinkFigureBo.setLineColor("g");
                                }
                            }

                        }
                        newNextGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                    }
                    nextGongHangLinkFigureBoList = newNextGongHangLinkFigureBoList;
                }
                //2实现节点拼接
                //如果已拼接过了，使用已经拼接的拓扑跟下一个路径进行拼接
                //如果没有拼接过则，使用第一个路径跟第二个路径进行拼接
                if (!CollectionUtils.isEmpty(montageGongHangLinkFigureBoList)) {
                    montageGongHangLinkFigureBoList = startMontage(montageGongHangLinkFigureBoList, nextGongHangLinkFigureBoList);
                } else {
                    montageGongHangLinkFigureBoList = startMontage(startGongHangLinkFigureBoList, nextGongHangLinkFigureBoList);
                }
            }
        } catch (Exception e) {

        }
        return montageGongHangLinkFigureBoList;
    }

    /**
     * 开始拼接
     *
     * @param startGongHangLinkFigureBoList
     * @param nextGongHangLinkFigureBoList
     * @return
     */
    private List<GongHangLinkFigureBo> startMontage(List<GongHangLinkFigureBo> startGongHangLinkFigureBoList, List<GongHangLinkFigureBo> nextGongHangLinkFigureBoList) {
        List<GongHangLinkFigureBo> finalGongHangLinkFigureBoList = new ArrayList<>();
        boolean isExistSameIp = false;
        /**
         * 1当一个路径的探针ip跟一个路径的中间节点ip相同时，这个重合ip显示成*号还是那个ip ？答显示具体的ip
         * 2当最后的节点是探针ip是显示具体的ip
         */
        List<GongHangLinkFigureBo> tempNextFinalGongHangLinkFigureBoList = new ArrayList<>();
        Collections.reverse(nextGongHangLinkFigureBoList);
        c:
        for (int m = 0; m < startGongHangLinkFigureBoList.size(); m++) {
            finalGongHangLinkFigureBoList.add(startGongHangLinkFigureBoList.get(m));
            for (int i = 0; i < nextGongHangLinkFigureBoList.size(); i++) {
                if (!("*").equals(startGongHangLinkFigureBoList.get(m).getIP1()) && startGongHangLinkFigureBoList.get(m).getIP1().equals(nextGongHangLinkFigureBoList.get(i).getIP1())) {
                    for (int j = 0; j < i; j++) {
                        tempNextFinalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(j));
                    }
                    if (startGongHangLinkFigureBoList.get(m).getProbeIp() || nextGongHangLinkFigureBoList.get(i).getProbeIp()) {
                        if (!CollectionUtils.isEmpty(tempNextFinalGongHangLinkFigureBoList) && tempNextFinalGongHangLinkFigureBoList.size() >= 1 && !CollectionUtils.isEmpty(finalGongHangLinkFigureBoList) && finalGongHangLinkFigureBoList.size() >= 2) {
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            tempNextFinalGongHangLinkFigureBoList.get(tempNextFinalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                        }
                    }
                    isExistSameIp = true;
                    break c;
                }
            }
        }


        /**
         * 俩条路径没有重合点拼接得所有可能性
         * 示例1：
         * 任务一：探针1-A-B-C-D（探针→目标）
         * 注意:探针→目标不用反向
         * 任务二：探针2-E-F-G-J（探针→目标）
         * 注意:探针→目标不用反向
         * 拼接后：探针1-A-B-C-D-*-E-F-G-J
         * 注意：-*-E是灰色
         * 示例2：
         * 任务一：探针1-A-B-C-D（目标→探针）
         * 注意:目标→探针反向:D-C-B-A-探针1
         * 任务二：探针2-E-F-G-J（目标→探针）
         * 注意:目标→探针反向:J-G-F-E-探针2
         * 拼接后：:D-C-B-A-*-J-G-F-E-探针2
         * 注意：-*-J都是灰色
         * 示例3：
         * 任务一：探针1-A-B-C-D（目标→探针）
         * 注意:目标→探针反向:D-C-B-A-探针1
         * 任务二：探针2-E-F-G-J（探针→目标）
         * 注意:探针-》目标不反向
         * 拼接后：:D-C-B-A-*-E-F-G-J
         * 注意：-*-E变成灰色
         * 示例4：
         * 任务一：探针1-A-B-C-D（探针→目标）
         * 注意:探针→目标不反向
         * 任务二：探针2-E-F-G-J（目标→探针）
         * 注意:目标→探针反向:J-G-F-E-探针2
         * 拼接后：探针1-A-B-C-D-*-J-G-F-E-探针2
         * 注意：-*-J变成灰色
         */
        if (!isExistSameIp) {
            Collections.reverse(nextGongHangLinkFigureBoList);
            for (int i = 0; i < nextGongHangLinkFigureBoList.size(); i++) {
                if (0 == i) {
                    //第一条路径最后一个节点是探针并且第二条路径第一个节点是探针的情况，俩个探针ip去掉，拼一个灰色*号，并且下一个节点变成灰色
                    if (nextGongHangLinkFigureBoList.get(i).getProbeIp() && finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                        finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                        if (nextGongHangLinkFigureBoList.size() > 1) {
                            nextGongHangLinkFigureBoList.get(i + 1).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i + 1).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i + 1).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i + 1).setShowDelayAndLossVal(false);
                        }
                        continue;
                    }//第一条路径最后一个节点跟第二条路径第一个节点，都不是探针的情况，俩个拼接节点ip不去掉，中间加一个灰色*号拼接，并且下一个节点变成灰色
                    else if (!nextGongHangLinkFigureBoList.get(i).getProbeIp() && !finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                        GongHangLinkFigureBo newGongHangLinkFigureBo = new GongHangLinkFigureBo();
                        newGongHangLinkFigureBo.setIP1("*");
                        newGongHangLinkFigureBo.setIsBroken(0);
                        newGongHangLinkFigureBo.setNodeColor("g");
                        newGongHangLinkFigureBo.setLineColor("g");
                        newGongHangLinkFigureBo.setShowDelayAndLossVal(false);
                        newGongHangLinkFigureBo.setIsStarNodeMontage(1);
                        newGongHangLinkFigureBo.setBizDataId(nextGongHangLinkFigureBoList.get(i).getBizDataId());
                        newGongHangLinkFigureBo.setLinkId(nextGongHangLinkFigureBoList.get(i).getLinkId());
                        finalGongHangLinkFigureBoList.add(newGongHangLinkFigureBo);
                        nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                        nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                        nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                        nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                        finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                        continue;
                    } else {//第一条路径最后一个节点是探针跟第二条路径第一个节点不是探针的情况，第一条路径最后一个节点，该探针节点变成灰色*，第二条路径第一个节点变成灰色
                        if (finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).getProbeIp()) {
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIP1("*");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setLineColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setNodeColor("g");
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsBroken(0);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.get(finalGongHangLinkFigureBoList.size() - 1).setIsStarNodeMontage(1);
                            nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                            finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                            continue;
                        }
                        //第一条路径最后一个节点不是探针跟第二条路径第一个节点是探针的情况，第二条路径第一个节点，该探针节点变成灰色*，第二条路径第二个节点变成灰色
                        if (nextGongHangLinkFigureBoList.get(i).getProbeIp()) {
                            nextGongHangLinkFigureBoList.get(i).setIP1("*");
                            nextGongHangLinkFigureBoList.get(i).setNodeColor("g");
                            nextGongHangLinkFigureBoList.get(i).setLineColor("g");
                            nextGongHangLinkFigureBoList.get(i).setIsBroken(0);
                            nextGongHangLinkFigureBoList.get(i).setShowDelayAndLossVal(false);
                            nextGongHangLinkFigureBoList.get(i).setIsStarNodeMontage(1);
                            if (nextGongHangLinkFigureBoList.size() > 1) {
                                nextGongHangLinkFigureBoList.get(i + 1).setNodeColor("g");
                                nextGongHangLinkFigureBoList.get(i + 1).setLineColor("g");
                                nextGongHangLinkFigureBoList.get(i + 1).setIsBroken(0);
                                nextGongHangLinkFigureBoList.get(i + 1).setShowDelayAndLossVal(false);
                            }
                            finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));
                            continue;
                        }
                    }
                }
                finalGongHangLinkFigureBoList.add(nextGongHangLinkFigureBoList.get(i));

            }
        } else {
            if (!CollectionUtils.isEmpty(finalGongHangLinkFigureBoList)) {
                Collections.reverse(tempNextFinalGongHangLinkFigureBoList);
                finalGongHangLinkFigureBoList.addAll(tempNextFinalGongHangLinkFigureBoList);
            }
        }
        return finalGongHangLinkFigureBoList;
    }

    /**
     * 模糊搜索
     *
     * @param keyWord
     * @param peertopeerTopologyVo
     * @return
     */
    private boolean matchKeyWord(String keyWord, PeertopeerTopologyVo peertopeerTopologyVo) {
        if (StringUtils.isNotBlank(keyWord)) {
            List<String> searchKeyWords = new ArrayList<>();
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getName())) {
                searchKeyWords.add(peertopeerTopologyVo.getName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getStartTaskIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getStartTaskIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getStartTaskName())) {
                searchKeyWords.add(peertopeerTopologyVo.getStartTaskName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getEndTaskIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getEndTaskIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getEndTaskName())) {
                searchKeyWords.add(peertopeerTopologyVo.getEndTaskName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getProbeIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getProbeIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getProbeName())) {
                searchKeyWords.add(peertopeerTopologyVo.getProbeName());
            }
            boolean isExist = searchKeyWords.contains(keyWord);
            if (isExist) {
                return false;
            } else {
                return true;
            }
        }
        return false;
    }

    /**
     * 模糊搜索
     *
     * @param keyWord
     * @param peertopeerTopologyVo
     * @return
     */
    private boolean newMatchKeyWord(String keyWord, NewPeertopeerTopologyVo peertopeerTopologyVo) {
        if (StringUtils.isNotBlank(keyWord)) {
            List<String> searchKeyWords = new ArrayList<>();
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getProbeIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getProbeIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getProbeName())) {
                searchKeyWords.add(peertopeerTopologyVo.getProbeName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getName())) {
                searchKeyWords.add(peertopeerTopologyVo.getName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getStartTaskIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getStartTaskIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getStartTaskName())) {
                searchKeyWords.add(peertopeerTopologyVo.getStartTaskName());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getEndTaskIp())) {
                searchKeyWords.add(peertopeerTopologyVo.getEndTaskIp());
            }
            if (StringUtils.isNotBlank(peertopeerTopologyVo.getEndTaskName())) {
                searchKeyWords.add(peertopeerTopologyVo.getEndTaskName());
            }
            boolean isExist = searchKeyWords.stream().collect(Collectors.joining(",")).contains(keyWord);
            if (isExist) {
                return false;
            } else {
                return true;
            }
        }
        return false;
    }

    /**
     * 处理开始任务和目标任务最新活跃路径节点信息存放在map集合中
     *
     * @param engineRouteMap
     * @param gongHangLinkFigureBoMap
     * @param allTaskIds
     * @param
     */
    private void handleRoutesTopologyInfo(Map<Integer, Link> engineRouteMap, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap, List<Integer> allTaskIds, PeertopeerTopologyQuery query) {
        List<Link> engineRoutes = peertopeerTopologyMapper.findEngineRouteByTaskIds(allTaskIds);//获取任务的最新活跃路径
        if (null != engineRoutes && engineRoutes.size() > 0) {
            List<Integer> routeIds = engineRoutes.stream().map(er -> er.getId()).collect(Collectors.toList());
            Map<Integer, LogBrokenEvent> logBrokenEventsMap = new HashMap<>();
            Map<Integer, String> degrIpsMap = new HashMap<>();
            Map<Integer, String> loseIpsMap = new HashMap<>();
            Map<Integer, LogEventRoute> eventRoutesMap = new HashMap<>();
            List<LogBrokenEvent> logBrokenEvents = peertopeerTopologyMapper.findBrokenByRouteIds(routeIds);//查询中断事件
            List<LogBrokenEvent> degrIps = peertopeerTopologyMapper.findDegradationIpByRouteIds(routeIds);//查询劣化事件
            List<LogBrokenEvent> loseIps = peertopeerTopologyMapper.findLoseDeEventIpByRouteIds(routeIds);//查询丢包事件
            if (null != logBrokenEvents && logBrokenEvents.size() > 0) {
                List<Integer> logTracertIds = new ArrayList<>();
                for (LogBrokenEvent logBrokenEvent : logBrokenEvents) {
                    logBrokenEventsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent);
                    logTracertIds.add(logBrokenEvent.getLogTracertId());
                }
                //查询路径节点的事件状态
                List<LogEventRoute> eventRoutes = peertopeerTopologyMapper.findRouteEventLogByLogTracertIds(logTracertIds);
                if (null != eventRoutes && eventRoutes.size() > 0) {
                    for (LogEventRoute logEventRoute : eventRoutes) {
                        eventRoutesMap.put(Integer.parseInt(String.valueOf(logEventRoute.getId())), logEventRoute);
                    }
                }
            }
            if (null != degrIps && degrIps.size() > 0) {
                for (LogBrokenEvent logBrokenEvent : degrIps) {
                    degrIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent.getIp());
                }
            }
            if (null != loseIps && loseIps.size() > 0) {
                for (LogBrokenEvent logBrokenEvent : loseIps) {
                    loseIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent.getIp());
                }
            }
            for (Link link : engineRoutes) {
                LogBrokenEvent logBrokenEvent = logBrokenEventsMap.get(link.getId());
                String degrIp = degrIpsMap.get(link.getId());
                String loseIp = loseIpsMap.get(link.getId());
                LogEventRoute logEventRoute = null != logBrokenEvent ? eventRoutesMap.get(logBrokenEvent.getLogTracertId()) : null;
                List<GongHangLinkFigureBo> list2 = handleMonitorStatusRouteNodeList(link.getDestIp(), link, link.getId(), logBrokenEvent, degrIp, loseIp, logEventRoute, query);
                engineRouteMap.put(link.getBizDataId(), link);
                gongHangLinkFigureBoMap.put(link.getBizDataId(), list2);
            }
        }
    }


    /**
     * 处理开始任务和目标任务最新活跃路径节点信息存放在map集合中
     *
     * @param engineRouteMap
     * @param gongHangLinkFigureBoMap
     * @param allTaskIds
     * @param
     */
    private void handleNewRoutesTopologyInfo(Map<Integer, Link> engineRouteMap, Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap, List<Integer> allTaskIds, PeertopeerTopologyQuery query) {
        List<Link> engineRoutes = peertopeerTopologyMapper.findEngineRouteByTaskIds(allTaskIds);//获取任务的最新活跃路径
        if (null != engineRoutes && engineRoutes.size() > 0) {
            List<Integer> routeIds = engineRoutes.stream().map(er -> er.getId()).collect(Collectors.toList());
            List<String> destIps = engineRoutes.stream().map(er -> er.getDestIp()).collect(Collectors.toList());
            Map<Integer, LogBrokenEvent> logBrokenEventsMap = new HashMap<>();
            Map<Integer, LogBrokenEvent> degrIpsMap = new HashMap<>();
            Map<Integer, LogBrokenEvent> loseIpsMap = new HashMap<>();
            Map<Integer, LogEventRoute> eventRoutesMap = new HashMap<>();
            List<LogBrokenEvent> logBrokenEvents = peertopeerTopologyMapper.findBrokenByRouteIds(routeIds);//查询中断事件
            List<LogBrokenEvent> degrIps = peertopeerTopologyMapper.findDegradationIpByRouteIds(routeIds);//查询劣化事件
            List<LogBrokenEvent> loseIps = peertopeerTopologyMapper.findLoseDeEventIpByRouteIds(routeIds);//查询丢包事件
            Map<String, NodeIpDeviceName> lastNodeIpDeviceNameMap = this.batchGetVirtualNode(routeIds, destIps, query.getOrgIds());
            //处理设备类型
            Map<String, Integer> deviceTypeMap = handleDeviceTypeMap(query.getOrgIds());
            if (null != logBrokenEvents && logBrokenEvents.size() > 0) {
                List<Integer> logTracertIds = new ArrayList<>();
                for (LogBrokenEvent logBrokenEvent : logBrokenEvents) {
                    logBrokenEventsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent);
                    logTracertIds.add(logBrokenEvent.getLogTracertId());
                }
                //查询路径节点的事件状态
                List<LogEventRoute> eventRoutes = peertopeerTopologyMapper.findRouteEventLogByLogTracertIds(logTracertIds);
                if (null != eventRoutes && eventRoutes.size() > 0) {
                    for (LogEventRoute logEventRoute : eventRoutes) {
                        eventRoutesMap.put(Integer.parseInt(String.valueOf(logEventRoute.getId())), logEventRoute);
                    }
                }
            }
            if (null != degrIps && degrIps.size() > 0) {
                for (LogBrokenEvent logBrokenEvent : degrIps) {
                    degrIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent);
                }
            }
            if (null != loseIps && loseIps.size() > 0) {
                for (LogBrokenEvent logBrokenEvent : loseIps) {
                    loseIpsMap.put(logBrokenEvent.getLinkId(), logBrokenEvent);
                }
            }
            for (Link link : engineRoutes) {
                LogBrokenEvent logBrokenEvent = logBrokenEventsMap.get(link.getId());
                LogBrokenEvent degrIp = degrIpsMap.get(link.getId());
                LogBrokenEvent loseIp = loseIpsMap.get(link.getId());
                LogEventRoute logEventRoute = null != logBrokenEvent ? eventRoutesMap.get(logBrokenEvent.getLogTracertId()) : null;
                NodeIpDeviceName nodeIpDeviceName = null;
                if (null != lastNodeIpDeviceNameMap && null != lastNodeIpDeviceNameMap.get(String.valueOf(link.getId()))) {
                    nodeIpDeviceName = lastNodeIpDeviceNameMap.get(String.valueOf(link.getId()));
                }
                List<GongHangLinkFigureBo> list2 = handleNewMonitorStatusRouteNodeList(link.getDestIp(), link, link.getId(), logBrokenEvent, degrIp, loseIp, logEventRoute, query, nodeIpDeviceName, deviceTypeMap);
                engineRouteMap.put(link.getBizDataId(), link);
                gongHangLinkFigureBoMap.put(link.getBizDataId(), list2);
            }
        }
    }

    /**
     * 处理获取设备类型
     *
     * @param orgIds
     * @return
     */
    private Map<String, Integer> handleDeviceTypeMap(List<Integer> orgIds) {
        Map<String, Integer> deviceTypeMap = new HashMap<>();
        List<Device> allDevice = peertopeerTopologyMapper.finAllDeviceByOrgIds(orgIds);
        if (!CollectionUtils.isEmpty(allDevice)) {
//            deviceTypeMap = allDevice.stream().collect(Collectors.toMap(Device::getDeviceIp, Device::getDeviceType));
            for (Device device : allDevice) {
                deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
            }
            List<Integer> devIds = allDevice.stream().map(d -> d.getId()).collect(Collectors.toList());
            List<Device> snmpDevPortVos = peertopeerTopologyMapper.finAllDeviceByDevIds(devIds);
            if (!CollectionUtils.isEmpty(snmpDevPortVos)) {
                for (Device device : snmpDevPortVos) {
                    if (null == deviceTypeMap.get(device.getDeviceIp())) {
                        deviceTypeMap.put(device.getDeviceIp(), device.getDeviceType());
                    }
                }
            }
        }
        return deviceTypeMap;
    }

    /**
     * 处理监测状态
     *
     * @param gongHangLinkFigureBoMap
     * @param peertopeerTopologyVo
     */
    private void handleMonitorStatus(Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap, PeertopeerTopologyVo peertopeerTopologyVo) {
        List<GongHangLinkFigureBo> startGongHangLinkFigureBo = null != gongHangLinkFigureBoMap.get(peertopeerTopologyVo.getStartTaskId()) ? gongHangLinkFigureBoMap.get(peertopeerTopologyVo.getStartTaskId()) : null;
        List<GongHangLinkFigureBo> endGongHangLinkFigureBo = null != gongHangLinkFigureBoMap.get(peertopeerTopologyVo.getEndTaskId()) ? gongHangLinkFigureBoMap.get(peertopeerTopologyVo.getEndTaskId()) : null;
        peertopeerTopologyVo.setMonitorStatus(4);
        if (null != startGongHangLinkFigureBo && null != endGongHangLinkFigureBo) {
            //目标ip相同时不做拼接
            String startTargetIp = "";
            String endTargetIp = "";
            if (!CollectionUtils.isEmpty(startGongHangLinkFigureBo)) {
                startTargetIp = startGongHangLinkFigureBo.get(startGongHangLinkFigureBo.size() - 1).getIP1();
            }
            if (!CollectionUtils.isEmpty(endGongHangLinkFigureBo)) {
                endTargetIp = endGongHangLinkFigureBo.get(endGongHangLinkFigureBo.size() - 1).getIP1();
            }
            if (startTargetIp.equals(endTargetIp)) {
                peertopeerTopologyVo.setMonitorStatus(4);
            } else {
                List<GongHangLinkFigureBo> resGongHangLinkFigureBo = handleMontageTopology(startGongHangLinkFigureBo, endGongHangLinkFigureBo, peertopeerTopologyVo);
                boolean isBroken = false;
                boolean isDegradation = false;
                peertopeerTopologyVo.setMonitorStatus(1);
                //设置源ip
                GongHangLinkFigureBo sourceGongHangLinkFigureBo = new GongHangLinkFigureBo();
                sourceGongHangLinkFigureBo.setIP1(peertopeerTopologyVo.getSourceIp());
                sourceGongHangLinkFigureBo.setIsBroken(peertopeerTopologyVo.getSourceIpIsBroken());
                resGongHangLinkFigureBo.add(sourceGongHangLinkFigureBo);
                for (GongHangLinkFigureBo gongHangLinkFigureBo : resGongHangLinkFigureBo) {
                    if (Objects.isNull(gongHangLinkFigureBo.getIsBroken())) {
                        continue;
                    }
                    if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                        isBroken = true;
                    } else if (2 == gongHangLinkFigureBo.getIsBroken()) {
                        isDegradation = true;
                    }
                }
                if (isDegradation) {
                    peertopeerTopologyVo.setMonitorStatus(2);
                }
                if (isBroken) {
                    peertopeerTopologyVo.setMonitorStatus(3);
                }
                for (GongHangLinkFigureBo gongHangLinkFigureBo : startGongHangLinkFigureBo) {
                    gongHangLinkFigureBo.setIsBroken(gongHangLinkFigureBo.getIsBrokenTemp());
                }
                for (GongHangLinkFigureBo gongHangLinkFigureBo : endGongHangLinkFigureBo) {
                    gongHangLinkFigureBo.setIsBroken(gongHangLinkFigureBo.getIsBrokenTemp());
                }
            }

        }
    }


    @Override
    public Result<?> checkParam(PeertopeerTopology peertopeerTopology) {
        boolean isEnglish = false;
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        if (languageEnum.getCode() == 2) {
            isEnglish = true;
        }

        if (peertopeerTopology.getOrgId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.EICBE"));
        }
        Org org = peertopeerTopologyMapper.getOrgById(peertopeerTopology.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PETCO"));
        }

        String name = peertopeerTopology.getName();
        if (StringUtils.isBlank(name)) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.PNCBE"));
        }
        if (!isEnglish) {
            if (!CheckUtil.checkName(name)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.PCCSC"));
            }
        }
        if (peertopeerTopology.getProbeId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.ProbeCannotBe"));
        }
        SysGether gether = peertopeerTopologyMapper.getSysGetherById(peertopeerTopology.getProbeId());
        if (gether == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("interfaceManager.PETCP"));
        }
        if (peertopeerTopology.getStartTaskId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.STCBE"));
        }
        if (peertopeerTopology.getEndTaskId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.EndTaskCannot"));
        }
        if (peertopeerTopology.getStartTaskId().equals(peertopeerTopology.getEndTaskId())) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.TTSIRPMI"));
        }
        List<Integer> taskIds = new ArrayList<>();
        taskIds.add(peertopeerTopology.getStartTaskId());
        taskIds.add(peertopeerTopology.getEndTaskId());
        List<VSysDialConfigVo> task = peertopeerTopologyMapper.getSysDialConfigVoCountByIds(taskIds);
        if (FIGURE_2 != task.size()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.TTDNEPMI"));
        }
        String taskOneDespIp = task.get(0).getDestIp();
        String taskTwoDespIp = task.get(1).getDestIp();
        if (taskOneDespIp.equals(taskTwoDespIp)) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.TSATTIATSPMTST"));
        }
        if (StringUtils.isNotBlank(peertopeerTopology.getMarks())) {
            ResultCk result = CheckUtil.checkStringLength(peertopeerTopology.getMarks(), 200);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("group.describe").concat(result.getMsg()));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    public Result<?> newCheckParam(NewPeertopeerTopology peertopeerTopology, Boolean isAdd) {
        boolean isEnglish = false;
        LanguageEnum languageEnum = LanguageUnits.getDefaultLocaleEnum();
        if (languageEnum.getCode() == 2) {
            isEnglish = true;
        }
        if (!isAdd) {
            NewPeertopeerTopologyVo beforeNewPeertopeerTopology = peertopeerTopologyMapper.getNewPeertopeerTopologyVoById(peertopeerTopology.getId());
            if (null == beforeNewPeertopeerTopology) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.dataNotExist"));
            }
        }
        if (peertopeerTopology.getOrgId() == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.EICBE"));
        }
        Org org = peertopeerTopologyMapper.getOrgById(peertopeerTopology.getOrgId());
        if (org == null) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("checkoutReport.PETCO"));
        }

        String name = peertopeerTopology.getName();
        if (StringUtils.isBlank(name)) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.PNCBE"));
        }
        if (!isEnglish) {
            if (!CheckUtil.checkName(name)) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.PCCSC"));
            }
        }
        List<Integer> taskIds = new ArrayList<>();
        List<PeerToPeerTopologySubtask> peerToPeerTopologySubtasks = peertopeerTopology.getPeerToPeerTopologySubtasks();
        if (CollectionUtils.isEmpty(peerToPeerTopologySubtasks)) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.taskIsEmpty"));
        }
        for (PeerToPeerTopologySubtask peerToPeerTopologySubtask : peerToPeerTopologySubtasks) {
            if (peerToPeerTopologySubtask.getProbeId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.ProbeCannotBe"));
            }
            SysGether gether = peertopeerTopologyMapper.getSysGetherById(String.valueOf(peerToPeerTopologySubtask.getProbeId()));
            if (gether == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("interfaceManager.PETCP"));
            }
            if (peerToPeerTopologySubtask.getSysDialConfigId() == null) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.taskIsEmpty"));
            }
            taskIds.add(peerToPeerTopologySubtask.getSysDialConfigId());
        }
        List<VSysDialConfigVo> task = peertopeerTopologyMapper.getSysDialConfigVoCountByIds(taskIds);
        if (peerToPeerTopologySubtasks.size() != task.size()) {
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.taskIsEmptyAndSame"));
        }
        if (StringUtils.isNotBlank(peertopeerTopology.getMarks())) {
            ResultCk result = CheckUtil.checkStringLength(peertopeerTopology.getMarks(), 200);
            if (!result.isSuccess()) {
                return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("group.describe").concat(result.getMsg()));
            }
        }
        return new Result<>(MessageEnum.SUCCESS);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> insert(PeertopeerTopology peertopeerTopology) {
        PeertopeerTopologyVo beferePeertopeerTopology = peertopeerTopologyMapper.getPeertopeerTopologyByStartTaskIdAndEndTaskId(null, peertopeerTopology.getStartTaskId(), peertopeerTopology.getEndTaskId());
        if (null != beferePeertopeerTopology) {
            return new Result<>(MessageEnum.IS_EXIST, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }
        peertopeerTopologyMapper.insert(peertopeerTopology);
        LogContent data = new LogContent();
        data.setId(peertopeerTopology.getId() != null ? String.valueOf(peertopeerTopology.getId()) : "");
        data.setName(peertopeerTopology.getName());
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> newInsert(NewPeertopeerTopology peertopeerTopology) {
        peertopeerTopologyMapper.newInsert(peertopeerTopology);
        List<PeerToPeerTopologySubtask> peerToPeerTopologySubtasks = peertopeerTopology.getPeerToPeerTopologySubtasks();
        if (!CollectionUtils.isEmpty(peerToPeerTopologySubtasks)) {
            for (int i = 0; i < peerToPeerTopologySubtasks.size(); i++) {
                peerToPeerTopologySubtasks.get(i).setPeerToPeerTopologyId(peertopeerTopology.getId());
                peerToPeerTopologySubtasks.get(i).setCreateTime(new Date());
                peerToPeerTopologySubtasks.get(i).setOrderNum(i);
            }
            peertopeerTopologyMapper.batchInsertPeerToPeerTopologySubtask(peerToPeerTopologySubtasks);
        }
        LogContent data = new LogContent();
        data.setId(peertopeerTopology.getId() != null ? String.valueOf(peertopeerTopology.getId()) : "");
        data.setName(peertopeerTopology.getName());
        return new Result<>(MessageEnum.SUCCESS_ADD, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> update(PeertopeerTopology peertopeerTopology) {
        PeertopeerTopologyVo beferePeertopeerTopology = peertopeerTopologyMapper.getPeertopeerTopologyByStartTaskIdAndEndTaskId(peertopeerTopology.getId(), peertopeerTopology.getStartTaskId(), peertopeerTopology.getEndTaskId());
        if (null != beferePeertopeerTopology) {
            return new Result<>(MessageEnum.IS_EXIST, EventTypeEnum.EVENT_TYPE_SEVEN.code());
        }
        peertopeerTopologyMapper.update(peertopeerTopology);
        LogContent data = new LogContent();
        data.setId(peertopeerTopology.getId() != null ? String.valueOf(peertopeerTopology.getId()) : "");
        data.setName(peertopeerTopology.getName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> newUpdate(NewPeertopeerTopology peertopeerTopology) {
        peertopeerTopologyMapper.newUpdate(peertopeerTopology);
        List<PeerToPeerTopologySubtask> peerToPeerTopologySubtasks = peertopeerTopology.getPeerToPeerTopologySubtasks();
        if (!CollectionUtils.isEmpty(peerToPeerTopologySubtasks)) {
            peertopeerTopologyMapper.deletePeerToPeerTopologySubtaskByPeertopeerTopologyId(peertopeerTopology.getId());
            for (int i = 0; i < peerToPeerTopologySubtasks.size(); i++) {
                peerToPeerTopologySubtasks.get(i).setPeerToPeerTopologyId(peertopeerTopology.getId());
                peerToPeerTopologySubtasks.get(i).setCreateTime(new Date());
                peerToPeerTopologySubtasks.get(i).setOrderNum(i);
            }
            peertopeerTopologyMapper.batchInsertPeerToPeerTopologySubtask(peerToPeerTopologySubtasks);
        }
        LogContent data = new LogContent();
        data.setId(peertopeerTopology.getId() != null ? String.valueOf(peertopeerTopology.getId()) : "");
        data.setName(peertopeerTopology.getName());
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> delete(List<Integer> ids, User user) {
        LogContent data = new LogContent();
        data.setName(sysAuditLogQueryService.queryNameByIdsList("peer_to_peer_topology", "name", "id", ids));
        peertopeerTopologyMapper.deleteByIds(ids);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Result<?> newDelete(List<Integer> ids, User user) {
        List<NewPeertopeerTopologyVo> peertopeerTopologys = peertopeerTopologyMapper.findNewPeertopeerTopologyVoByIds(ids);
        if (CollectionUtils.isEmpty(peertopeerTopologys) || peertopeerTopologys.size() != ids.size()) {
            return new Result<>(MessageEnum.DATA_IS_DELETE, MessageEnum.DATA_IS_DELETE.lable());
        }
        LogContent data = new LogContent();
        data.setName(sysAuditLogQueryService.queryNameByIdsList("peer_to_peer_topology", "name", "id", ids));
        peertopeerTopologyMapper.deleteByIds(ids);
        peertopeerTopologyMapper.deletePeerToPeerTopologySubtaskByPeertopeerTopologyIds(ids);
        return new Result<>(MessageEnum.SUCCESS, data, EventTypeEnum.EVENT_TYPE_SEVEN.code());
    }

    @Override
    public List<PeertopeerTopologyVo> findPeertopeerTopologyVoByIds(List<Integer> ids) {
        List<PeertopeerTopologyVo> list = peertopeerTopologyMapper.findPeertopeerTopologyVoByIds(ids);
        return list;
    }

    @Override
    public GongHangIndexDataVo getRouteTopology(User user, PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {
        GongHangIndexDataVo gongHangIndexDataVo = new GongHangIndexDataVo();
        List<GongHangLinkFigureBo> listl = handleGongHangIndexData(user, peertopeerMontageTopologyQuery, gongHangIndexDataVo);
        gongHangIndexDataVo.setListl(listl);
        return gongHangIndexDataVo;
    }

    @Override
    public NewPeertopeerTopologyVo getUpdateRouteTopology(Integer id) {
        NewPeertopeerTopologyVo newPeertopeerTopologyVo = peertopeerTopologyMapper.getUpdateRouteTopology(id);
        List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtaskVos = peertopeerTopologyMapper.findPeerToPeerTopologySubtaskVoByPeerToPeerTopologyId(id);
        if (!CollectionUtils.isEmpty(peerToPeerTopologySubtaskVos)) {
            newPeertopeerTopologyVo.setPeerToPeerTopologySubtasks(peerToPeerTopologySubtaskVos);
        }
        return newPeertopeerTopologyVo;
    }

    @Override
    public GongHangIndexDataVo newGetRouteTopology(PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {
        GongHangIndexDataVo gongHangIndexDataVo = new GongHangIndexDataVo();
        PeertopeerTopologyQuery peertopeerTopologyQuery = new PeertopeerTopologyQuery();
        peertopeerTopologyQuery.setOrgIds(peertopeerMontageTopologyQuery.getOrgIds());
        //通过端对端拓扑图id查询子任务信息集合
        List<PeerToPeerTopologySubtaskVo> peerToPeerTopologySubtasks = peertopeerTopologyMapper.findPeerToPeerTopologySubtaskVoByPeerToPeerTopologyId(peertopeerMontageTopologyQuery.getId());
        Map<Integer, Link> engineRouteMap = new HashMap<>();
        Map<Integer, List<GongHangLinkFigureBo>> gongHangLinkFigureBoMap = new HashMap<>();
        if (!CollectionUtils.isEmpty(peerToPeerTopologySubtasks)) {
            //获取任务ids并去重
            List<Integer> peerToPeerTopologySubtaskIds = peerToPeerTopologySubtasks.stream().map(ps -> ps.getSysDialConfigId()).collect(Collectors.toList());
            peerToPeerTopologySubtaskIds = peerToPeerTopologySubtaskIds.stream().distinct().collect(Collectors.toList());
            //处理所有任务最新活跃路径节点信息存放在map集合中
            handleNewRoutesTopologyInfo(engineRouteMap, gongHangLinkFigureBoMap, peerToPeerTopologySubtaskIds, peertopeerTopologyQuery);
            peerToPeerTopologySubtasks = peerToPeerTopologySubtasks.stream().sorted(Comparator.comparing(PeerToPeerTopologySubtaskVo::getOrderNum)).collect(Collectors.toList());
            //拼接任务并处理
            List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList = newHandleManyRouteMontageGongHangLinkFigureBos(peerToPeerTopologySubtasks, gongHangLinkFigureBoMap);
            //处理拼接后的节点的时延丢包+设备名称+设备类型
            handleTopoloyNodeGetDelayLossDataAndDeviceInfo(peertopeerMontageTopologyQuery, gongHangIndexDataVo, engineRouteMap, montageGongHangLinkFigureBoList);
        }
        gongHangIndexDataVo.setPeertopeerTopologyId(peertopeerMontageTopologyQuery.getId());
        return gongHangIndexDataVo;
    }

    /**
     * 处理拼接后的节点的时延丢包+设备名称+设备类型
     *
     * @param peertopeerMontageTopologyQuery
     * @param gongHangIndexDataVo
     * @param engineRouteMap
     * @param montageGongHangLinkFigureBoList
     */
    private void handleTopoloyNodeGetDelayLossDataAndDeviceInfo(PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery, GongHangIndexDataVo gongHangIndexDataVo, Map<Integer, Link> engineRouteMap, List<GongHangLinkFigureBo> montageGongHangLinkFigureBoList) {
        if (!CollectionUtils.isEmpty(montageGongHangLinkFigureBoList)) {
            long a = System.currentTimeMillis();
            GongHangIndexBo queryParam = new GongHangIndexBo();
            DecimalFormat df = new DecimalFormat("0.00");
            int index = 0;
            List<Integer> alreadyQueryTaskId = new ArrayList<>();
            //所有设备名称
            Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
            //所有设备类型
            Map<String, Integer> linkDeviceTypeMapAll = new HashMap<>();
            //路径对应的所有节点的时延丢包
            Map<Integer, Map<String, VData>> routeIdDelayLossMap = new LinkedHashMap<>();
            Set<Integer> allLinkIdList = new HashSet<>();
            Set<String> allRoutePaths = new HashSet<>();
            Set<Integer> allOrgIds = new HashSet<>();
            gongHangIndexDataVo.setFaultFlag(false);
            for (GongHangLinkFigureBo gongHangLinkFigureBo : montageGongHangLinkFigureBoList) {
                if (0 != gongHangLinkFigureBo.getIsBroken() && !gongHangIndexDataVo.getFaultFlag()) {
                    gongHangIndexDataVo.setFaultFlag(true);
                }
                Link link = engineRouteMap.get(gongHangLinkFigureBo.getBizDataId());
                allLinkIdList.add(gongHangLinkFigureBo.getLinkId());
                if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
                    String[] routePaths = link.getRoutePathLayer().split(",");
                    allRoutePaths.addAll(Arrays.asList(routePaths));
                } else {
                    allRoutePaths.add(link.getDestIp());
                }
                if (peertopeerMontageTopologyQuery.getOrgIds() != null)
                    allOrgIds.addAll(peertopeerMontageTopologyQuery.getOrgIds());
            }
            Map<String, List<NodeIpDeviceName>> resultMap = new HashMap<>();
            if (!CollectionUtils.isEmpty(allRoutePaths)) {
                resultMap = getDeviceName2(new ArrayList<>(allLinkIdList), new ArrayList<>(allRoutePaths), new ArrayList<>(allOrgIds));
            }
            List<ProbeAndTask> pList = peertopeerTopologyMapper.queryProbeCodesByTask(new ArrayList<>(allLinkIdList));
            Long startTimeLong = null;
            Long endTimeLong = null;
            if (null != delayPacketLossFlowQueryHour) {
                Date now = new Date();
                String endTime = DateUtil.getTimeStr(now);
                String startTime = DateUtil.currDataAddReduceHMSNum(now, 1, -delayPacketLossFlowQueryHour);
                startTimeLong = DateUtil.dateToStampTwo(startTime);
                endTimeLong = DateUtil.dateToStampTwo(endTime);
            }
            for (GongHangLinkFigureBo gongHangLinkFigureBo : montageGongHangLinkFigureBoList) {
                Link link = engineRouteMap.get(gongHangLinkFigureBo.getBizDataId());
                if (!alreadyQueryTaskId.contains(gongHangLinkFigureBo.getBizDataId())) {
                    if (null != link && StringUtils.isNotBlank(link.getRoutePathLayer())) {
//                    String[] routePaths = link.getRoutePathLayer().split(",");
//                    List<NodeIpDeviceName> nodeIpDeviceNames = this.getDeviceName(gongHangLinkFigureBo.getLinkId(), Arrays.asList(routePaths), peertopeerMontageTopologyQuery.getOrgIds());
                        List<NodeIpDeviceName> nodeIpDeviceNames = findIpDeviceNames(pList, gongHangLinkFigureBo.getLinkId(), resultMap);
                        if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
                            for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
                                nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp() + gongHangLinkFigureBo.getLinkId(), nodeIpDeviceName.getDeviceName());
                            }
                        }
                    }
                    //查询TraceRouteData表解析数据
                    linkDeviceTypeMapAll = handleLinkDeviceTypeMapAll(linkDeviceTypeMapAll, gongHangLinkFigureBo.getLinkId());
                    alreadyQueryTaskId.add(gongHangLinkFigureBo.getBizDataId());
                }
                // 获取IP对应设备名称
                if (null == gongHangLinkFigureBo.getVirtualNode() || StatusEnum.STATUS1.code() != gongHangLinkFigureBo.getVirtualNode()) {
                    gongHangLinkFigureBo.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(gongHangLinkFigureBo.getIP1() + gongHangLinkFigureBo.getLinkId(), ""));
                }
                if (null != linkDeviceTypeMapAll && null != linkDeviceTypeMapAll.get(gongHangLinkFigureBo.getIP1() + gongHangLinkFigureBo.getLinkId())) {
                    gongHangLinkFigureBo.setDeviceType(linkDeviceTypeMapAll.get(gongHangLinkFigureBo.getIP1() + gongHangLinkFigureBo.getLinkId()));
                    if (null != gongHangLinkFigureBo.getDeviceType()) {
                        gongHangLinkFigureBo.setTwoDeviceType(gongHangLinkFigureBo.getDeviceType());
                    }
                }
                //目标到探针时，时延丢包使用上一节点ip查询时延丢包
                if (null != gongHangLinkFigureBo.getDirection() && 1 == gongHangLinkFigureBo.getDirection()) {
                    if (StringUtils.isNotBlank(gongHangLinkFigureBo.getLastIp()) && !("*").equals(gongHangLinkFigureBo.getLastIp()) && gongHangLinkFigureBo.getShowDelayAndLossVal()) {
                        handleGongHangLinkFigureBoDelayAndLossData(link, queryParam, df, routeIdDelayLossMap, gongHangLinkFigureBo, gongHangLinkFigureBo.getLastIp(), startTimeLong, endTimeLong);
                    }
                } else {
                    if (StringUtils.isNotBlank(gongHangLinkFigureBo.getIP1()) && !("*").equals(gongHangLinkFigureBo.getIP1()) && gongHangLinkFigureBo.getShowDelayAndLossVal()) {
                        //查询条件获取
                        handleGongHangLinkFigureBoDelayAndLossData(link, queryParam, df, routeIdDelayLossMap, gongHangLinkFigureBo, gongHangLinkFigureBo.getIP1(), startTimeLong, endTimeLong);
                    }
                }
                if (index <= (montageGongHangLinkFigureBoList.size() - 2)) {
                    String nextIp = "";
                    for (int i = index + 1; i < montageGongHangLinkFigureBoList.size(); i++) {
                        if (!("*").equals(montageGongHangLinkFigureBoList.get(i).getIP1())) {
                            nextIp = montageGongHangLinkFigureBoList.get(i).getIP1();
                            break;
                        }
                    }
                    montageGongHangLinkFigureBoList.get(index).setNextIp(nextIp);
                }
                index++;
            }
            gongHangIndexDataVo.setListl(montageGongHangLinkFigureBoList);
            long b = System.currentTimeMillis();
            logger.info("端对端耗时" + (b - a));
        }
    }

    private List<NodeIpDeviceName> findIpDeviceNames(List<ProbeAndTask> pList, Integer linkId, Map<String, List<NodeIpDeviceName>> resultMap) {
        ProbeAndTask task = pList.stream().filter(it -> it.getRouteId().equals(linkId)).findFirst().get();
        return resultMap.get(task.getGetherCode());
    }

    private void handleGongHangLinkFigureBoDelayAndLossData(Link link, GongHangIndexBo queryParam, DecimalFormat df, Map<Integer, Map<String, VData>> routeIdDelayLossMap, GongHangLinkFigureBo gongHangLinkFigureBo, String ip, Long startTimeLong, Long endTimeLong) {
        if (null == routeIdDelayLossMap.get(gongHangLinkFigureBo.getLinkId())) {
            if (null != link) {
                if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
                    String[] routePaths = link.getRoutePathLayer().split(",");
                    //查询条件获取
                    String tableName = DynamicTableContext.genTraceDataTableName(gongHangLinkFigureBo.getBizDataId(), gongHangLinkFigureBo.getLinkId(), gongHangLinkFigureBo.getDataSource());
                    queryParam.setLink_id(gongHangLinkFigureBo.getLinkId());
                    queryParam.setTable(tableName);
                    List<String> routePathsList = Arrays.asList(routePaths);
                    queryParam.setCurIpList(routePathsList);
                    List<VData> datas = peertopeerTopologyClickMapper.selectIndexLinkList(queryParam, routePathsList.size(), startTimeLong, endTimeLong);
                    Map<String, VData> delayLossMap = new LinkedHashMap<>();
                    if (!CollectionUtils.isEmpty(datas)) {
                        for (VData vData : datas) {
                            delayLossMap.put(vData.getCur_ip(), vData);
                        }
                    }
                    VData data = delayLossMap.get(ip);
                    if (data != null) {
                        //判断是否中断，补全
                        if (data.getDelay() != null) {
                            gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
                        }
                        gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
                    }
                    routeIdDelayLossMap.put(gongHangLinkFigureBo.getLinkId(), delayLossMap);
                }
            }
        } else {
            Map<String, VData> delayLossMap = routeIdDelayLossMap.get(gongHangLinkFigureBo.getLinkId());
            VData data = delayLossMap.get(ip);
            if (data != null) {
                //判断是否中断，补全
                if (data.getDelay() != null) {
                    gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
                }
                gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
            }
        }
    }

    @Override
    public List<PeertopeerSysDialConfigVo> findSysDialConfigVo(List<Integer> orgIds, Integer probeId) {
        List<PeertopeerSysDialConfigVo> list = peertopeerTopologyMapper.findSysDialConfigVoByOrgIdsAndProbeId(orgIds, probeId);
        List<PeertopeerSysDialConfigVo> resList = new ArrayList<>();
        if (!CollectionUtils.isEmpty(list)) {
            List<Integer> ids = list.stream().map(PeertopeerSysDialConfigVo::getId).collect(Collectors.toList());

            // 查询任务的目标名称
            Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(ids);
            // 查询路径数
            Map<Integer, Integer> taskNumLink = new LinkedHashMap<>();
            List<EngineRouteTaskLinkNumPo> engineRouteCountAll = peertopeerTopologyMapper.getEngineRouteCount(ids);
            if (!CollectionUtils.isEmpty(engineRouteCountAll)) {
                taskNumLink = engineRouteCountAll.stream().collect(Collectors.toMap(EngineRouteTaskLinkNumPo::getTaskId, EngineRouteTaskLinkNumPo::getNumLink));
            }
            for (PeertopeerSysDialConfigVo peertopeerSysDialConfigVo : list) {
                // 重新设置任务的目标名称
                peertopeerSysDialConfigVo.setDestIpName(destIpNameDataMap.getOrDefault(peertopeerSysDialConfigVo.getId(), ""));
                //  获取路径数
                Integer numLink = taskNumLink.getOrDefault(peertopeerSysDialConfigVo.getId(), 0);
                if (numLink > 0) {
                    String destPort = peertopeerSysDialConfigVo.getDestPort();
                    String routePath = peertopeerSysDialConfigVo.getRoutePath();
                    Integer configType = peertopeerSysDialConfigVo.getConfigType();
                    String routePathType = "";
                    if (StringUtils.isNotBlank(routePath)) {
                        routePathType = routePath.contains("-") ? routePath.split("-")[1] : "";
                    }
                    String newDestPort = "";
                    if (StringUtils.isBlank(destPort)) {
                        newDestPort = "--";
                    } else if (configType == 1 || configType == 2 || configType == 5
                    ) {
                        newDestPort = "--";
                    } else if (configType == 3 && ("2").equals(routePathType)) {
                        newDestPort = "--";
                    } else if (configType == 8 && ("2").equals(routePathType)) {
                        newDestPort = "--";
                    } else {
                        newDestPort = destPort;
                    }
                    peertopeerSysDialConfigVo.setDestPort(newDestPort);
                    resList.add(peertopeerSysDialConfigVo);
                }
            }
        }
        return resList;
    }

    @Override
    public PageList<PeertopeerTaskVo> findSysDialConfigVoPage(PeertopeerTaskQuery query) {
        String[] groupIds = null;
        if (com.wdkj.plugs.utils.string.StringUtils.isNotEmpty(query.getGroupIds())) {
            groupIds = query.getGroupIds().split(",");
        }
        PageBounds pageBounds = new PageBounds(query.getPageNo(), query.getPageSize());
        PageList<PeertopeerTaskVo> list = peertopeerTopologyMapper.findSysDialConfigVoByOrgIdsAndProbeIdPage(query,groupIds,pageBounds);
        if (!CollectionUtils.isEmpty(list)) {
            List<Org> orgList = orgQueryService.queryAllOrg();
            Map<Integer, String> orgNameMap = new HashMap<>();
            Map<Integer, String> groupNameMap = new HashMap<>();
            // 查询机构
            if (!CollectionUtils.isEmpty(orgList)) {
                orgNameMap.putAll(orgList.stream().collect(Collectors.toMap(Org::getId, Org::getOrgName)));
            }
            //查询分组
            List<Group> groupList = peertopeerTopologyMapper.queryGroups();
            if (!CollectionUtils.isEmpty(groupList)) {
                groupNameMap =  groupList.stream().collect(Collectors.toMap(Group::getId, Group::getName));
            }
            List<Integer> ids = list.stream().map(PeertopeerTaskVo::getId).collect(Collectors.toList());
            // 查询任务的目标名称
            Map<Integer, String> destIpNameDataMap = queryDialConfigVoDestIpName(ids);
            for (PeertopeerTaskVo peertopeerTaskVo : list) {

                // 重新设置任务的数据
                peertopeerTaskVo.setDestIpName(destIpNameDataMap.getOrDefault(peertopeerTaskVo.getId(), "--"));
                peertopeerTaskVo.setOrgName(orgNameMap.getOrDefault(peertopeerTaskVo.getOrgId(), ""));
                peertopeerTaskVo.setGroupNames("--");
                if (StringUtils.isNotBlank(peertopeerTaskVo.getGroupIdsStr())) {
                    List<Integer> validGroupIds = Arrays.stream(peertopeerTaskVo.getGroupIdsStr().split(",")).map(String::trim).
                            filter(StringUtils::isNotBlank).map(Integer::parseInt).filter(groupNameMap::containsKey).collect(Collectors.toList());
                    // 如果有有效的组ID，则更新配置
                    if (!validGroupIds.isEmpty()) {
                        peertopeerTaskVo.setGroupIds(validGroupIds);
                        // 获取对应的组名称
                        String groupNames = validGroupIds.stream().map(groupNameMap::get).collect(Collectors.joining(","));
                        peertopeerTaskVo.setGroupNames(groupNames);
                    }
                }
            }
        }
        return list;
    }

    private List<GongHangLinkFigureBo> handleGongHangIndexData(User user, PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery, GongHangIndexDataVo gongHangIndexDataVo) {
        //查询开始链路信息
        List<GongHangLinkFigureBo> startListl = handleRouteNodeList(user, peertopeerMontageTopologyQuery.getStartTaskIp(), peertopeerMontageTopologyQuery.getStartEngineRouteId());
        //查询结束链路信息
        List<GongHangLinkFigureBo> endListl = handleRouteNodeList(user, peertopeerMontageTopologyQuery.getEndTaskIp(), peertopeerMontageTopologyQuery.getEndEngineRouteId());
        //处理拼接俩个路径拓扑
        if (null != startListl && startListl.size() > 0) {
            gongHangIndexDataVo.setSourceIpDeviceName(startListl.get(startListl.size() - 1).getDeviceName());
        }
        //目标ip相同时不做拼接
        String startTargetIp = "";
        String endTargetIp = "";
        if (!CollectionUtils.isEmpty(startListl)) {
            startTargetIp = startListl.get(startListl.size() - 1).getIP1();
        }
        if (!CollectionUtils.isEmpty(endListl)) {
            endTargetIp = endListl.get(endListl.size() - 1).getIP1();
        }
        if (startTargetIp.equals(endTargetIp)) {
            return null;
        }
        return handleMontageTopology(startListl, endListl, null);
    }

    /**
     * 处理拼接俩个路径拓扑
     * 星号和探针节点不视为相同节点，不作为拼接点
     * 1如果不存在重复,则开始任务路径节点倒序+探针节点变成星号节点+目标任务路径节点顺序
     * 2如果存在重复，则俩条路径目标至探针的第一个相同节点作为拼接点，开始任务路径节点倒序+重复节点+目标任务路径节点顺序
     *
     * @param startListl
     * @param endListl
     * @return
     */
    private List<GongHangLinkFigureBo> handleMontageTopology(List<GongHangLinkFigureBo> startListl, List<GongHangLinkFigureBo> endListl, PeertopeerTopologyVo peertopeerTopologyVo) {
        List<GongHangLinkFigureBo> newStartTaskIpList = new ArrayList<>();
        List<GongHangLinkFigureBo> newEndTaskIpList = new ArrayList<>();
        List<GongHangLinkFigureBo> resTaskIpList = new ArrayList<>();
        boolean isExistRepeat = false;//是否存在重复节点
        Integer isMontageBroken = 0;//拼接点得状态俩条路径中存在 中断>劣化>正常
        Integer endRouteBroken = 0;//目标路径的故障状态
        int routeMontageIndex = -1;
        //开始和目标任务俩条完整路径中存在中断的下标地址
        int startRouteBrokenFirst = -1;//开始路径的完整路径的存在中断的下标地址
        int endRouteBrokenFirst = -1;//目标路径的完整路径的存在中断的下标地址
        for (int i = startListl.size() - 1; i >= 0; i--) {
            GongHangLinkFigureBo gongHangLinkFigureBo = startListl.get(i);
            gongHangLinkFigureBo.setPeertopeerShowDelayLoss(false);
            if (null != gongHangLinkFigureBo.getIsBroken()) {
                if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                    startRouteBrokenFirst = (startListl.size() - 1) - i;
                }
            } else {
                gongHangLinkFigureBo.setIsBroken(0);
            }
            gongHangLinkFigureBo.setIsBrokenTemp(gongHangLinkFigureBo.getIsBroken());
        }
        for (int i = 0; i < endListl.size(); i++) {
            GongHangLinkFigureBo gongHangLinkFigureBo = endListl.get(i);
            gongHangLinkFigureBo.setPeertopeerShowDelayLoss(false);
            if (null != gongHangLinkFigureBo.getIsBroken()) {
                if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                    endRouteBrokenFirst = i;
                }
            } else {
                gongHangLinkFigureBo.setIsBroken(0);
            }
            gongHangLinkFigureBo.setIsBrokenTemp(gongHangLinkFigureBo.getIsBroken());
        }
        int endRouteBrokenLast = -1;
        int startRouteBrokenLast = -1;
        int startMontageIpIndex = -1;
        GongHangLinkFigureBo endGongHangLinkFigureBosFirst = new GongHangLinkFigureBo();
        c:
        for (int i = startListl.size() - 1; i > 0; i--) {
            routeMontageIndex = routeMontageIndex + 1;
            startMontageIpIndex = startMontageIpIndex + 1;
            startListl.get(i).setPeertopeerType(0);
            startListl.get(i).setPeertopeerLineType(0);
            Integer isStartBroken = startListl.get(i).getIsBroken();
            isMontageBroken = isStartBroken;
            startListl.get(i).setBeforeAvgDelay(startListl.get(i).getAvgDelay());
            startListl.get(i).setBeforeAvgLossValue(startListl.get(i).getAvgLossValue());
            newStartTaskIpList.add(startListl.get(i));
            //星号和探针节点不视为相同节点，不作为拼接点
            if (("*").equals(startListl.get(i).getIP1())) {
                continue;
            }
            for (int j = 0; j < endListl.size(); j++) {
                //找到俩条路径得相同拼接点，以拼接点开始获取目标路径节点得数据
                if (startListl.get(i).getIP1().equals(endListl.get(j).getIP1())) {
                    startRouteBrokenLast = startListl.get(i).getIsBroken();
                    endRouteBrokenLast = j;
                    endGongHangLinkFigureBosFirst = endListl.get(j);
                    for (int k = j + 1; k < endListl.size(); k++) {
                        endListl.get(k).setPeertopeerType(1);
                        endListl.get(k).setPeertopeerLineType(1);
                        newEndTaskIpList.add(endListl.get(k));
                    }
                    Integer isEndBroken = endListl.get(j).getIsBroken();
                    endRouteBroken = isEndBroken;
                    if (1 == isStartBroken || 1 == isEndBroken) {
                        isMontageBroken = 1;
                    } else if ((1 != isStartBroken && 1 != isEndBroken) && isEndBroken > isStartBroken) {
                        isMontageBroken = isEndBroken;
                    } else if ((isEndBroken == isStartBroken) && (isEndBroken == 0)) {
                        isMontageBroken = 0;
                    }
                    //设置拼接节点ip
                    if (null != peertopeerTopologyVo) {
                        peertopeerTopologyVo.setRouteMontageIp(startListl.get(i).getIP1());
                        peertopeerTopologyVo.setRouteMontageIndex(routeMontageIndex);
                    }
                    isExistRepeat = true;
                    break c;
                }
            }
        }
        //是否存在重复拼接点
        if (isExistRepeat) {
            int startRouteBrokenIndex = -1;//开始路径中断下标位置
            int endRouteBrokenIndex = -1;//结束路径中断下标位置
            boolean isStartTaskDespIpMontage = false;////是否以开始任务路径目标ip作为拼接点
            boolean isStartTaskDespIpMontageDegradation = false;////是否以开始任务路径目标ip作为拼接点
            if (null != newStartTaskIpList && newStartTaskIpList.size() == 1) {
                GongHangLinkFigureBo gongHangLinkFigureBo = newStartTaskIpList.get(0);
                if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                    isStartTaskDespIpMontage = true;
                }
                if (2 == gongHangLinkFigureBo.getIsBroken()) {
                    isStartTaskDespIpMontageDegradation = true;
                }
                if (null != peertopeerTopologyVo) {
                    peertopeerTopologyVo.setStartTaskDespIpIsMontage(true);
                }
            }
            //如果存在重复，则俩条路径目标至探针的第一个相同节点作为拼接点，开始任务路径节点倒序+重复节点+目标任务路径节点顺序
            for (int i = 0; i < newStartTaskIpList.size(); i++) {
                if (i == 0) {
                    if (null != newStartTaskIpList.get(i).getIsBroken()) {
                        if (1 == newStartTaskIpList.get(i).getIsBroken() || 3 == newStartTaskIpList.get(i).getIsBroken() || 7 == newStartTaskIpList.get(i).getIsBroken()) {
                            newStartTaskIpList.get(i).setAvgDelay(null);
                            newStartTaskIpList.get(i).setAvgLossValue("");
                            newStartTaskIpList.get(i).setBeforeAvgDelay(null);
                            newStartTaskIpList.get(i).setBeforeAvgLossValue("");
                        }
                    }
                    continue;
                }
                GongHangLinkFigureBo gongHangLinkFigureBo = newStartTaskIpList.get(i);
                GongHangLinkFigureBo nextGongHangLinkFigureBo = newStartTaskIpList.get(i - 1);
                if (!("*").equals(nextGongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setAvgDelay(nextGongHangLinkFigureBo.getBeforeAvgDelay());
                    gongHangLinkFigureBo.setAvgLossValue(nextGongHangLinkFigureBo.getBeforeAvgLossValue());
                }
                if (i == (newStartTaskIpList.size() - 1)) {//设置那个ip为拼接点
                    gongHangLinkFigureBo.setIsStarNodeMontage(1);
                }
                if (1 == gongHangLinkFigureBo.getIsBroken() || 3 == gongHangLinkFigureBo.getIsBroken() || 7 == gongHangLinkFigureBo.getIsBroken()) {
                    startRouteBrokenIndex = i;
                    if ((i + 1) >= newStartTaskIpList.size()) {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                } else if (2 == gongHangLinkFigureBo.getIsBroken()) {
                    if (routeMontageIndex > -1 && i == routeMontageIndex) {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                    if ((i - 1) < 0) {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                }
                resTaskIpList.add(gongHangLinkFigureBo);
            }

            if (null != resTaskIpList && resTaskIpList.size() > 0) {
                if ((startRouteBrokenIndex - 1) > -1) {
                    if (resTaskIpList.size() > (startRouteBrokenIndex - 1) && (startRouteBrokenIndex - 1) >= 0) {
                        resTaskIpList.get(startRouteBrokenIndex - 1).setAvgDelay(null);
                        resTaskIpList.get(startRouteBrokenIndex - 1).setAvgLossValue("");
                        if ((startRouteBrokenIndex - 1) > -1) {
                            if (resTaskIpList.size() > (startRouteBrokenIndex - 1) && (startRouteBrokenIndex - 1) >= 0) {
                                resTaskIpList.get(startRouteBrokenIndex - 1).setAvgDelay(null);
                                resTaskIpList.get(startRouteBrokenIndex - 1).setAvgLossValue("");
                            }
                        }
                    }
                }
            }
            //设置探针作为星号节点得上一个节点为1，目的是展示点击连线展示查询ip顺序
            for (int i = resTaskIpList.size() - 1; i >= 0; i--) {
                if (("*").equals(resTaskIpList.get(i).getIP1())) {
                    continue;
                }
                resTaskIpList.get(i).setPeertopeerType(1);
                break;
            }
            /** 使用完整的目标任务路径节点，计算目标任务路径的中断下标**/
            List<GongHangLinkFigureBo> allNewEndTaskIpList = new ArrayList<>();
            if (null != resTaskIpList && resTaskIpList.size() > 0) {
                allNewEndTaskIpList.add(resTaskIpList.get(resTaskIpList.size() - 1));
            } else {
                if (null != endGongHangLinkFigureBosFirst) {
                    if (2 == endGongHangLinkFigureBosFirst.getIsBroken()) {
                        endGongHangLinkFigureBosFirst.setIsBroken(0);
                    }
                    allNewEndTaskIpList.add(endGongHangLinkFigureBosFirst);
                }
            }
            allNewEndTaskIpList.addAll(newEndTaskIpList);
            boolean isEndTaskDespIpMontage = false;////是否以开始任务路径目标ip作为拼接点
            if (newEndTaskIpList.size() == 0) {
                isEndTaskDespIpMontage = true;
            }
            for (int i = 0; i < allNewEndTaskIpList.size(); i++) {
                if (0 == i) {
                    endRouteBrokenIndex = handleLastNodeIsBroken(resTaskIpList, endRouteBroken, endRouteBrokenIndex, i);
                } else {
                    Integer endGongHangLinkFigureBoIsBroken = allNewEndTaskIpList.get(i).getIsBroken();
                    endRouteBrokenIndex = handleLastNodeIsBroken(resTaskIpList, endGongHangLinkFigureBoIsBroken, endRouteBrokenIndex, i);

                }
            }
            resTaskIpList.addAll(newEndTaskIpList);
            //开始和目标任务俩条完整路径中存在中断的下标地址，如果拼接点
            if (startRouteBrokenFirst >= routeMontageIndex && routeMontageIndex > -1) {
                startRouteBrokenIndex = routeMontageIndex + 1;
            }
//            if(startRouteBrokenFirst == routeMontageIndex && routeMontageIndex > -1){
//                startRouteBrokenIndex = startRouteBrokenIndex+1;
//            }
            if (endRouteBrokenFirst < endRouteBrokenLast && endRouteBrokenFirst > -1) {
                endRouteBrokenIndex = routeMontageIndex + 1;
            }
            //以结束任务路径目标ip作为拼接点,并且该拼接点上一节点为中断
            if (isEndTaskDespIpMontage && startRouteBrokenFirst >= startMontageIpIndex && startMontageIpIndex > -1) {
                startRouteBrokenIndex = resTaskIpList.size() + 1;
            }
            //以开始任务路径目标ip作为拼接点,并且该拼接点上一节点为中断
            if (isStartTaskDespIpMontage && endRouteBrokenFirst <= endRouteBrokenLast) {
                endRouteBrokenIndex = 0;
                if (null != endGongHangLinkFigureBosFirst) {
                    endGongHangLinkFigureBosFirst.setIsBroken(0);
                }
            }
            if (isStartTaskDespIpMontageDegradation && null != newStartTaskIpList) {
                if (2 == newStartTaskIpList.get(0).getIsBroken()) {
                    newStartTaskIpList.get(0).setIsBroken(0);
                }
            }
            if (null != peertopeerTopologyVo) {
                peertopeerTopologyVo.setSourceIp(newStartTaskIpList.get(0).getIP1());
                int sourceIpIsBroken = null == endGongHangLinkFigureBosFirst ? 0 : endGongHangLinkFigureBosFirst.getIsBroken();
                peertopeerTopologyVo.setSourceIpIsBroken(isStartTaskDespIpMontage ? sourceIpIsBroken : newStartTaskIpList.get(0).getIsBroken());
                peertopeerTopologyVo.setStartEngineRouteDespIp(startListl.get(0).getIP1());
                peertopeerTopologyVo.setEndRouteBrokenIndex(endRouteBrokenIndex);
                peertopeerTopologyVo.setStartRouteBrokenIndex(startRouteBrokenIndex);
                peertopeerTopologyVo.setSourceIpIsMontage(false);
                //默认详情加载时延丢包第一个链路节点
                peertopeerTopologyVo.setShowFirstNodeIp(newStartTaskIpList.get(0).getIP1());
                peertopeerTopologyVo.setShowEngineRouteId(peertopeerTopologyVo.getStartEngineRouteId());
                for (GongHangLinkFigureBo firstGongHangLinkFigureBo : resTaskIpList) {
                    if (("*").equals(firstGongHangLinkFigureBo.getIP1())) {
                        continue;
                    }
                    if (1 == firstGongHangLinkFigureBo.getPeertopeerLineType()) {
                        peertopeerTopologyVo.setShowFirstNodeIp(firstGongHangLinkFigureBo.getIP1());
                        peertopeerTopologyVo.setShowSecondNodeIp(endListl.get(0).getIP1());
                        peertopeerTopologyVo.setShowEngineRouteId(peertopeerTopologyVo.getEndEngineRouteId());
                    } else {
                        peertopeerTopologyVo.setShowSecondNodeIp(firstGongHangLinkFigureBo.getIP1());
                    }
                    break;
                }
            }
        } else {
            int startRouteBrokenIndex = -1;//开始路径中断下标
            int endRouteBrokenIndex = -1;//结束路径中断下标
            //如果不存在重复,则开始任务路径节点倒序+探针节点变成星号节点+目标任务路径节点顺序
            for (int i = 0; i < newStartTaskIpList.size(); i++) {
                if (i == 0) {
                    if (null != newStartTaskIpList.get(i).getIsBroken()) {
                        if (1 == newStartTaskIpList.get(i).getIsBroken() || 3 == newStartTaskIpList.get(i).getIsBroken() || 7 == newStartTaskIpList.get(i).getIsBroken()) {
                            newStartTaskIpList.get(i).setAvgDelay(null);
                            newStartTaskIpList.get(i).setAvgLossValue("");
                            newStartTaskIpList.get(i).setBeforeAvgDelay(null);
                            newStartTaskIpList.get(i).setBeforeAvgLossValue("");
                        }
                    }
                    continue;
                }
                GongHangLinkFigureBo startGongHangLinkFigureBo = newStartTaskIpList.get(i);
                GongHangLinkFigureBo nextGongHangLinkFigureBo = newStartTaskIpList.get(i - 1);
                if (!("*").equals(nextGongHangLinkFigureBo.getIP1())) {
                    startGongHangLinkFigureBo.setAvgDelay(nextGongHangLinkFigureBo.getBeforeAvgDelay());
                    startGongHangLinkFigureBo.setAvgLossValue(nextGongHangLinkFigureBo.getBeforeAvgLossValue());
                }
                if (1 == startGongHangLinkFigureBo.getIsBroken() || 3 == startGongHangLinkFigureBo.getIsBroken() || 7 == startGongHangLinkFigureBo.getIsBroken()) {
                    startRouteBrokenIndex = i;
                }
                resTaskIpList.add(startGongHangLinkFigureBo);
            }
            if (null != resTaskIpList && resTaskIpList.size() > 0) {
                if ((startRouteBrokenIndex - 1) > -1) {
                    if (resTaskIpList.size() > (startRouteBrokenIndex - 1)) {
                        resTaskIpList.get(startRouteBrokenIndex - 1).setAvgDelay(null);
                        resTaskIpList.get(startRouteBrokenIndex - 1).setAvgLossValue("");
                        if ((startRouteBrokenIndex) > -1) {
                            if (resTaskIpList.size() > (startRouteBrokenIndex)) {
                                /*resTaskIpList.get(startRouteBrokenIndex).setSuspect(true);*/
                                resTaskIpList.get(startRouteBrokenIndex).setAvgDelay(null);
                                resTaskIpList.get(startRouteBrokenIndex).setAvgLossValue("");
                            }
                        }
                    }
                }
                //设置探针作为星号节点得上一个节点为1，目的是展示点击连线展示查询ip顺序
                for (int i = resTaskIpList.size() - 1; i >= 0; i--) {
                    if (("*").equals(resTaskIpList.get(i).getIP1())) {
                        continue;
                    }
                    resTaskIpList.get(i).setPeertopeerType(1);
                    break;
                }
            }
            /** 手动设置星号节点**/
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsBroken(0);
            gongHangLinkFigureBo.setIsBuquan(0);
            gongHangLinkFigureBo.setIsSpecial(0);
            gongHangLinkFigureBo.setSuspect(false);
            gongHangLinkFigureBo.setPeertopeerType(1);
            gongHangLinkFigureBo.setPeertopeerLineType(1);
            gongHangLinkFigureBo.setLinkId(endListl.get(0).getLinkId());
            gongHangLinkFigureBo.setIsStarNodeMontage(1);////设置那个ip为拼接点
            resTaskIpList.add(gongHangLinkFigureBo);
            if (null != peertopeerTopologyVo) {
                peertopeerTopologyVo.setRouteMontageIndex(resTaskIpList.size());
                peertopeerTopologyVo.setSourceIpIsMontage(true);
            }
            /** 去掉俩个路径拼接多余的源ip节点**/
            for (int i = 1; i < endListl.size(); i++) {
                endListl.get(i).setPeertopeerType(1);
                endListl.get(i).setPeertopeerLineType(1);
                newEndTaskIpList.add(endListl.get(i));
            }
            /** 计算目标路径的中断下标位置**/
            for (int i = 0; i < newEndTaskIpList.size(); i++) {
                GongHangLinkFigureBo endGongHangLinkFigureBo = newEndTaskIpList.get(i);
                if (1 == endGongHangLinkFigureBo.getIsBroken() || 3 == endGongHangLinkFigureBo.getIsBroken() || 7 == endGongHangLinkFigureBo.getIsBroken()) {
                    endRouteBrokenIndex = (resTaskIpList.size() + 2) + i;
                }
            }
            resTaskIpList.addAll(newEndTaskIpList);
            /**设置拼接节点ip和源ip**/
            if (null != peertopeerTopologyVo) {
                peertopeerTopologyVo.setRouteMontageIp(endListl.get(0).getIP1());
                // newStartTaskIpList 可能为空
                if (!CollectionUtils.isEmpty(newStartTaskIpList)) {
                    peertopeerTopologyVo.setSourceIp(newStartTaskIpList.get(0).getIP1());
                    peertopeerTopologyVo.setSourceIpIsBroken(newStartTaskIpList.get(0).getIsBroken());
                    peertopeerTopologyVo.setShowFirstNodeIp(newStartTaskIpList.get(0).getIP1());
                }
                //默认详情加载时延丢包第一个链路节点
                peertopeerTopologyVo.setShowEngineRouteId(peertopeerTopologyVo.getStartEngineRouteId());
                for (GongHangLinkFigureBo firstGongHangLinkFigureBo : resTaskIpList) {
                    if (("*").equals(firstGongHangLinkFigureBo.getIP1())) {
                        continue;
                    }
                    if (1 == firstGongHangLinkFigureBo.getPeertopeerLineType()) {
                        peertopeerTopologyVo.setShowFirstNodeIp(firstGongHangLinkFigureBo.getIP1());
                        peertopeerTopologyVo.setShowSecondNodeIp(endListl.get(0).getIP1());
                        peertopeerTopologyVo.setShowEngineRouteId(peertopeerTopologyVo.getEndEngineRouteId());
                        if (2 == resTaskIpList.size()) {
                            peertopeerTopologyVo.setShowDefaultOrderNodeIp(firstGongHangLinkFigureBo.getIP1());
                        }
                    } else {
                        peertopeerTopologyVo.setShowSecondNodeIp(firstGongHangLinkFigureBo.getIP1());
                    }

                    break;
                }
                peertopeerTopologyVo.setStartEngineRouteDespIp(startListl.get(0).getIP1());
                peertopeerTopologyVo.setEndRouteBrokenIndex(endRouteBrokenIndex);
                peertopeerTopologyVo.setStartRouteBrokenIndex(startRouteBrokenIndex);
            }
        }
        return resTaskIpList;
    }

    /**
     * 1处理拼接节点是中断或者劣化情况下，因为没有上一个节点，则判断为正常 IsBroken = 0
     * 2获取中断位置下标，因为页面上中断以后的节点会置灰
     *
     * @param resTaskIpList
     * @param endRouteBroken
     * @param endRouteBrokenIndex
     * @param i
     * @return
     */
    private int handleLastNodeIsBroken(List<GongHangLinkFigureBo> resTaskIpList, Integer endRouteBroken, int endRouteBrokenIndex, int i) {
        if (null != endRouteBroken) {
            if (1 == endRouteBroken || 3 == endRouteBroken || 7 == endRouteBroken) {
                if (0 == i && resTaskIpList.size() == 0) {
                    endRouteBrokenIndex = 0;
                } else {
                    endRouteBrokenIndex = (resTaskIpList.size() + 1) + i;
                }
                if ((i - 1) < 0) {
                    if ((resTaskIpList.size() - 1) >= 0) {
                        resTaskIpList.get(resTaskIpList.size() - 1).setIsBroken(0);
                    }
                }
            } else if (2 == endRouteBroken) {
                if ((i - 1) < 0) {
                    if ((resTaskIpList.size() - 1) >= 0) {
                        resTaskIpList.get(resTaskIpList.size() - 1).setIsBroken(0);
                    }
                }
            }
        }
        return endRouteBrokenIndex;
    }


    /*public static void main(String[] args) {
        //System.out.println(montageRoute("探针,A,B,C,D","探针,A,E,F,G"));
        List<GongHangLinkFigureBo> startListl = new ArrayList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        startListl.add(gongHangLinkFigureBo1);
        GongHangLinkFigureBo gongHangLinkFigureBo2 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo2.setIP1("A");
        startListl.add(gongHangLinkFigureBo2);
        GongHangLinkFigureBo gongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo3.setIP1("B");
        startListl.add(gongHangLinkFigureBo3);
        GongHangLinkFigureBo gongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo4.setIP1("C");
        startListl.add(gongHangLinkFigureBo4);
        GongHangLinkFigureBo gongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo5.setIP1("D");
        startListl.add(gongHangLinkFigureBo5);

        List<GongHangLinkFigureBo> endListl = new ArrayList<>();
        GongHangLinkFigureBo endgongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        endListl.add(endgongHangLinkFigureBo1);
        GongHangLinkFigureBo endgongHangLinkFigureBo2 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo2.setIP1("A");
        endListl.add(endgongHangLinkFigureBo2);
        GongHangLinkFigureBo endgongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo3.setIP1("E");
        endListl.add(endgongHangLinkFigureBo3);
        GongHangLinkFigureBo endgongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo4.setIP1("F");
        endListl.add(endgongHangLinkFigureBo4);
        GongHangLinkFigureBo endgongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo5.setIP1("G");
        endListl.add(endgongHangLinkFigureBo5);

        //System.out.println(montageRoute("探针,A,B,C,*,D","探针,E,F,G"));
        *//*List<GongHangLinkFigureBo> startListl = new ArrayList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        startListl.add(gongHangLinkFigureBo1);
        GongHangLinkFigureBo gongHangLinkFigureBo2 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo2.setIP1("A");
        startListl.add(gongHangLinkFigureBo2);
        GongHangLinkFigureBo gongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo3.setIP1("B");
        startListl.add(gongHangLinkFigureBo3);
        GongHangLinkFigureBo gongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo4.setIP1("C");
        startListl.add(gongHangLinkFigureBo4);
        GongHangLinkFigureBo gongHangLinkFigureBo6 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo6.setIP1("*");
        startListl.add(gongHangLinkFigureBo6);
        GongHangLinkFigureBo gongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo5.setIP1("D");
        startListl.add(gongHangLinkFigureBo5);

        List<GongHangLinkFigureBo> endListl = new ArrayList<>();
        GongHangLinkFigureBo endgongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        endListl.add(endgongHangLinkFigureBo1);
        GongHangLinkFigureBo endgongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo3.setIP1("E");
        endListl.add(endgongHangLinkFigureBo3);
        GongHangLinkFigureBo endgongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo4.setIP1("F");
        endListl.add(endgongHangLinkFigureBo4);
        GongHangLinkFigureBo endgongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo5.setIP1("G");
        endListl.add(endgongHangLinkFigureBo5);*//*

        //System.out.println(montageRoute("探针,A,B,C,D","探针,A,E,C,F,G"));
        *//*List<GongHangLinkFigureBo> startListl = new ArrayList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        startListl.add(gongHangLinkFigureBo1);
        GongHangLinkFigureBo gongHangLinkFigureBo2 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo2.setIP1("A");
        startListl.add(gongHangLinkFigureBo2);
        GongHangLinkFigureBo gongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo3.setIP1("B");
        startListl.add(gongHangLinkFigureBo3);
        GongHangLinkFigureBo gongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo4.setIP1("C");
        startListl.add(gongHangLinkFigureBo4);
        GongHangLinkFigureBo gongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        gongHangLinkFigureBo5.setIP1("D");
        startListl.add(gongHangLinkFigureBo5);

        List<GongHangLinkFigureBo> endListl = new ArrayList<>();
        GongHangLinkFigureBo endgongHangLinkFigureBo1 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo1.setIP1(localeMessage.getMessage("analysis.probe"));
        endListl.add(endgongHangLinkFigureBo1);
        GongHangLinkFigureBo endgongHangLinkFigureBo2 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo2.setIP1("A");
        endListl.add(endgongHangLinkFigureBo2);
        GongHangLinkFigureBo endgongHangLinkFigureBo3 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo3.setIP1("E");
        endListl.add(endgongHangLinkFigureBo3);
        GongHangLinkFigureBo endgongHangLinkFigureBo6 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo6.setIP1("C");
        endListl.add(endgongHangLinkFigureBo6);

        GongHangLinkFigureBo endgongHangLinkFigureBo4 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo4.setIP1("F");
        endListl.add(endgongHangLinkFigureBo4);
        GongHangLinkFigureBo endgongHangLinkFigureBo5 = new GongHangLinkFigureBo();
        endgongHangLinkFigureBo5.setIP1("G");
        endListl.add(endgongHangLinkFigureBo5);*//*
        List<GongHangLinkFigureBo>  list = handleMontageTopology( startListl, endListl);
        for (GongHangLinkFigureBo gongHangLinkFigureBo:list) {
            System.out.print(gongHangLinkFigureBo.getIP1()+",");
        }
    }*/
    //设置节点名称端口信息
    /*private List<GongHangLinkFigureBo> handleRouteNodeList(HttpServletRequest request,  String destIp, Integer linkId) {
        try {
            String functionName = "/trendData/selectGongHangIndexPing";
            HttpHeaders headers = new HttpHeaders();
            headers.add("tokenId", request.getHeader("tokenId"));
            PeertopeerRouteTopologyQuery peertopeerRouteTopologyQuery = new PeertopeerRouteTopologyQuery();
            peertopeerRouteTopologyQuery.setDestIp(destIp);
            peertopeerRouteTopologyQuery.setSysLinkId(linkId);
            *//*restTemplate.headForHeaders(serverAddress + functionName,headers);*//*
            Result result = restTemplate.postForObject(serverAddress + functionName, peertopeerRouteTopologyQuery, Result.class);
            if (result == null || !(result.getCode() == MessageEnum.SUCCESS.code())) {
                return null;
            }
            Map<String, Object> dataObj = (Map<String, Object>) result.getData();
            if (Objects.isNull(dataObj)) {
                return null;
            }
            List<GongHangLinkFigureBo> gongHangLinkFigureBos = JsonUtils.jsonToList(JsonUtils.obj2json(dataObj.get("listl")), GongHangLinkFigureBo.class);
            if (CollectionUtils.isEmpty(gongHangLinkFigureBos)) {
                return null;
            }
            return gongHangLinkFigureBos;

        } catch (Exception ee) {
            return null;
        }
    }*/

    /**
     * 详情处理监测状态，获取路径节点状态（包含时延丢包）
     *
     * @param user
     * @param destIp
     * @param sysLinkId
     * @return
     */
    private List<GongHangLinkFigureBo> handleRouteNodeList(User user, String destIp, Integer sysLinkId) {
        /*List<Integer> orgIds = new LinkedList<>();
        orgIds.add(user.getOrgId());*/
        List<Integer> orgIds = orgQueryService.findChildrenOrgAndDepartById(user.getOrgId(), user);
        //根据链路ID获得相应的链路
        Link link = peertopeerTopologyMapper.getLinkById(sysLinkId);
        if (link == null) {
            return null;
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>();
        if (link.getUntrustNodes() != null) {
            String[] nodes = link.getUntrustNodes().split(",");
            for (String nodeIp : nodes) {
                untrustNodes.put(nodeIp, true);
            }
        }
        DecimalFormat df = new DecimalFormat("0.00");
        String[] routePaths = {};
        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
            routePaths = link.getRoutePathLayer().split(",");
        }
        GongHangIndexBo queryParam = new GongHangIndexBo();
        //获得指标链路图数据
        List<GongHangLinkFigureBo> listl = new LinkedList<>();
        //判断是否中断
        LogBrokenEvent logBrokenEvent = peertopeerTopologyMapper.getBroken(sysLinkId);
        //查询劣化
        String degrIp = peertopeerTopologyMapper.getDegradationIp(sysLinkId);
        //查询丢包
        String loseIp = peertopeerTopologyMapper.getLoseDeEventIp(sysLinkId);

        // 查出所有的专线
        List<SpecialData> specialDataList = peertopeerTopologyMapper.getSpecialData(orgIds);
        List<String> specialAllList = Lists.newLinkedList();
        if (!CollectionUtils.isEmpty(specialDataList)) {
            specialDataList.forEach(specialData -> {
                specialAllList.add(specialData.getSpecialZIp());
            });
        }
        Boolean isBroken = false;
        boolean isLastIpError = false;
        NodeIpDeviceName lastNodeIpDeviceName = null;
        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {
            Map<String, String> nodeIpDeviceNameCacheMap = new LinkedHashMap<>();
            if (CollectionUtils.isEmpty(nodeIpDeviceNameCacheMap)) {
                List<NodeIpDeviceName> nodeIpDeviceNames = this.getDeviceName(sysLinkId, Arrays.asList(routePaths), orgIds);
                if (!CollectionUtils.isEmpty(nodeIpDeviceNames)) {
                    for (NodeIpDeviceName nodeIpDeviceName : nodeIpDeviceNames) {
                        nodeIpDeviceNameCacheMap.putIfAbsent(nodeIpDeviceName.getIp(), nodeIpDeviceName.getDeviceName());
                    }
                }
            }
            lastNodeIpDeviceName = this.getVirtualNode(sysLinkId, link.getDestIp(), orgIds);
            //查询TraceRouteData表解析数据
            Map<String, Integer> linkDeviceTypeMap = handleLinkDeviceTypeMap(sysLinkId);
            for (int i = 0; i < routePaths.length; i++) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                gongHangLinkFigureBo.setLinkId(sysLinkId);
                if ("*".equals(routePaths[i])) {
                    gongHangLinkFigureBo.setIP1("*");
                    gongHangLinkFigureBo.setIsBuquan(0);
                    gongHangLinkFigureBo.setIsBroken(0);
                    gongHangLinkFigureBo.setIsSpecial(0);
                } else {
                    //判断是否是专线
                    // 这里修改为 只匹配 专线的Z端Ip
                    gongHangLinkFigureBo.setIsSpecial(specialAllList.contains(routePaths[i]) ? 1 : 0);

//                    List<SpecialData> listSpecil = peertopeerTopologyMapper.getSpecialDataListByZip(routePaths[i]);
//                    if (listSpecil != null && listSpecil.size() > 0) {
//                        gongHangLinkFigureBo.setIsSpecial(1);
//                    } else {
//                        List<SpecialData> listSpecil2 = peertopeerTopologyMapper.getSpecialDataListByAip(routePaths[i]);
//                        if (listSpecil2 != null && listSpecil2.size() > 0) {
//                            gongHangLinkFigureBo.setIsSpecial(1);
//                        } else {
//                            gongHangLinkFigureBo.setIsSpecial(0);
//                        }
//                    }
                    gongHangLinkFigureBo.setIP1(routePaths[i]);
                    // 获取IP对应设备名称
                    gongHangLinkFigureBo.setDeviceName(nodeIpDeviceNameCacheMap.getOrDefault(routePaths[i], ""));
                    //查询条件获取
                    String tableName = DynamicTableContext.genTraceDataTableName(link.getBizDataId(), sysLinkId, link.getDataSource());
                    queryParam.setLink_id(sysLinkId);
                    queryParam.setTable(tableName);
                    queryParam.setCur_ip(routePaths[i]);
                    VData data = peertopeerTopologyClickMapper.selectIndexLink(queryParam);
                    if (data != null) {
                        //判断是否中断，补全
                        if (data.getDelay() != null) {
                            gongHangLinkFigureBo.setAvgDelay(data.getDelay() < 0 ? null : data.getDelay());
                        }
                        gongHangLinkFigureBo.setAvgLossValue(data.getLose_rate() < 0 ? null : df.format((float) (data.getLose_rate() / 100)));
                    }
                }
                if (null != linkDeviceTypeMap && null != linkDeviceTypeMap.get(routePaths[i])) {
                    gongHangLinkFigureBo.setDeviceType(linkDeviceTypeMap.get(routePaths[i]));
                }
                gongHangLinkFigureBo.setIsBroken(0);
                gongHangLinkFigureBo.setIsBuquan(0);
                if (StringUtils.isNotBlank(degrIp) && degrIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                if (StringUtils.isNotBlank(loseIp) && loseIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                //2022-06-28判断是否中断或最远可达
                if (logBrokenEvent != null && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1())) {
                    LogEventRoute eventRoute = peertopeerTopologyMapper.getRouteEventLog(logBrokenEvent.getLogTracertId());
                    if (eventRoute != null) {
                        String traceDataText = eventRoute.getTraceData();
                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {
                            JSONArray traceData = JSONArray.parseArray(traceDataText);
                            TraceRouteData traceRoute;
                            for (int index = 0, size = traceData.size(); index < size; index++) {
                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
                                switch (traceRoute.getType()) {
                                    case 3:
                                        if (index > 0) {
                                            TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(index - 1), TraceRouteData.class);
                                            if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                                                gongHangLinkFigureBo.setIsBroken(3);
                                                isBroken = true;
                                            } else {
                                                //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                                                gongHangLinkFigureBo.setIsBroken(1);
                                                isBroken = true;
                                            }
                                        } else {
                                            gongHangLinkFigureBo.setIsBroken(1);
                                            isBroken = true;
                                        }
                                        break;
                                    case 7:
                                        //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                                        gongHangLinkFigureBo.setIsBroken(7);
                                        isBroken = true;
                                        break;
                                    case 8:
                                        // 中断 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(4);
                                        isBroken = true;
                                        break;
                                    case 9:
                                        // 劣化的 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(2);
                                        isBroken = true;
                                        break;
                                    case 10:
                                        // 中断是最后一个节点
                                        gongHangLinkFigureBo.setIsBroken(0);
                                        isLastIpError = true;
                                        break;
                                    default:
                                        break;
                                }
                            }
                        }
                    }
                }
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(routePaths[i]) == null ? false : true);
                listl.add(gongHangLinkFigureBo);
            }
        }

        if (1 != link.getReachead()) {
            if (routePaths.length == 0 || !destIp.equals(routePaths[routePaths.length - 1])) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                // 获取IP对应设备名称
                String deviceName = this.getDeviceName(sysLinkId, destIp, orgIds);
                gongHangLinkFigureBo.setDeviceName(deviceName);
                gongHangLinkFigureBo.setIP1(destIp);
                int i = logBrokenEvent != null ? (StringUtils.isNotBlank(logBrokenEvent.getPreFurthestIp()) ? 4 : 1) : 0;
                if (1 != link.getReachead()) {
                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
                    if (logBrokenEvent != null && !isBroken) {
                        gongHangLinkFigureBo.setIsBroken(7);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                } else if (1 == link.getReachead()) {
                    if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
                        gongHangLinkFigureBo.setIsBroken(1);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                }
                gongHangLinkFigureBo.setIsBuquan(1);
                gongHangLinkFigureBo.setAvgDelay(null);
                gongHangLinkFigureBo.setAvgLossValue(null);
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
                gongHangLinkFigureBo.setLinkId(sysLinkId);
                listl.add(gongHangLinkFigureBo);
            }
        }
        // 拼接上虚拟ip
        if (lastNodeIpDeviceName != null) {
            // 拼接上虚拟i
            GongHangLinkFigureBo destIpTaskRouteTopology = listl.get(listl.size() - 1);
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            if (Objects.nonNull(destIpTaskRouteTopology)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpTaskRouteTopology, gongHangLinkFigureBo);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpTaskRouteTopology.getIsBroken()) && destIpTaskRouteTopology.getIsBroken() == 1) {
                    destIpTaskRouteTopology.setIsBroken(3);
                    destIpTaskRouteTopology.setIsBrokenTemp(3);
                    gongHangLinkFigureBo.setIsBroken(3);
                    gongHangLinkFigureBo.setIsBrokenTemp(3);
                }
            }
            gongHangLinkFigureBo.setDeviceName(org.apache.commons.lang3.StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsSpecial(0);
            listl.add(listl.size() - 1, gongHangLinkFigureBo);
        }

        List<GongHangLinkFigureBo> resListl = new LinkedList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
        gongHangLinkFigureBo.setIP1(link.getSourceIp());
        gongHangLinkFigureBo.setIsBroken(0);
        gongHangLinkFigureBo.setIsBuquan(0);
        gongHangLinkFigureBo.setIsSpecial(0);
        gongHangLinkFigureBo.setSuspect(false);
        gongHangLinkFigureBo.setLinkId(sysLinkId);
        resListl.add(gongHangLinkFigureBo);
        resListl.addAll(listl);
        return resListl;
    }


    /**
     * 列表分页处理监测状态，获取路径节点状态（不包含时延丢包）
     *
     * @param destIp
     * @param link
     * @param sysLinkId
     * @param query
     * @return
     */
    private List<GongHangLinkFigureBo> handleMonitorStatusRouteNodeList(String destIp, Link link, Integer sysLinkId, LogBrokenEvent logBrokenEvent, String degrIp, String loseIp, LogEventRoute eventRoute, PeertopeerTopologyQuery query) {
        //根据链路ID获得相应的链路
        /*Link link = peertopeerTopologyMapper.getLinkById(sysLinkId);*/
        if (link == null) {
            return null;
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>();
        if (link.getUntrustNodes() != null) {
            String[] nodes = link.getUntrustNodes().split(",");
            for (String nodeIp : nodes) {
                untrustNodes.put(nodeIp, true);
            }
        }
        String[] routePaths = {};
        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
            routePaths = link.getRoutePathLayer().split(",");
        }
        NodeIpDeviceName lastNodeIpDeviceName = this.getVirtualNode(sysLinkId, destIp, query.getOrgIds());
        //获得指标链路图数据
        List<GongHangLinkFigureBo> listl = new LinkedList<>();
        //判断是否中断
        /*LogBrokenEvent logBrokenEvent = peertopeerTopologyMapper.getBroken(sysLinkId);
        //查询劣化
        String degrIp = peertopeerTopologyMapper.getDegradationIp(sysLinkId);
        //查询丢包
        String loseIp = peertopeerTopologyMapper.getLoseDeEventIp(sysLinkId);*/
        Boolean isBroken = false;
        boolean isLastIpError = false;
        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {
            for (int i = 0; i < routePaths.length; i++) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                if ("*".equals(routePaths[i])) {
                    gongHangLinkFigureBo.setIP1("*");
                    gongHangLinkFigureBo.setIsBuquan(0);
                    gongHangLinkFigureBo.setIsBroken(0);
                    gongHangLinkFigureBo.setIsSpecial(0);
                } else {
                    gongHangLinkFigureBo.setIP1(routePaths[i]);
                }
                gongHangLinkFigureBo.setIsBroken(0);
                gongHangLinkFigureBo.setIsBuquan(0);
                if (StringUtils.isNotBlank(degrIp) && degrIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                if (StringUtils.isNotBlank(loseIp) && loseIp.equals(gongHangLinkFigureBo.getIP1())) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                //2022-06-28判断是否中断或最远可达
                if (logBrokenEvent != null && null != logBrokenEvent && StringUtils.isNotBlank(logBrokenEvent.getIp()) && StringUtils.isNotBlank(gongHangLinkFigureBo.getIP1()) && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1())) {
                    /*LogEventRoute eventRoute = peertopeerTopologyMapper.getRouteEventLog(logBrokenEvent.getLogTracertId());*/
                    if (eventRoute != null) {
                        String traceDataText = eventRoute.getTraceData();
                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {
                            JSONArray traceData = JSONArray.parseArray(traceDataText);
                            TraceRouteData traceRoute;
                            for (int index = 0, size = traceData.size(); index < size; index++) {
                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
                                switch (traceRoute.getType()) {
                                    case 3:
                                        if (index > 0) {
                                            TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(index - 1), TraceRouteData.class);
                                            if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                                                gongHangLinkFigureBo.setIsBroken(3);
                                                isBroken = true;
                                            } else {
                                                //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                                                gongHangLinkFigureBo.setIsBroken(1);
                                                isBroken = true;
                                            }
                                        } else {
                                            gongHangLinkFigureBo.setIsBroken(1);
                                            isBroken = true;
                                        }
                                        break;
                                    case 7:
                                        //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                                        gongHangLinkFigureBo.setIsBroken(7);
                                        isBroken = true;
                                        break;
                                    case 8:
                                        // 中断 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(4);
                                        isBroken = true;
                                        break;
                                    case 9:
                                        // 劣化的 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(2);
                                        isBroken = true;
                                        break;
                                    case 10:
                                        // 中断是最后一个节点
                                        gongHangLinkFigureBo.setIsBroken(0);
                                        isLastIpError = true;
                                        break;
                                    default:
                                        break;
                                }
                            }
                        }
                    }
                }
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(routePaths[i]) == null ? false : true);
                listl.add(gongHangLinkFigureBo);
            }
        }
        if (1 != link.getReachead()) {
            if (routePaths.length == 0 || !destIp.equals(routePaths[routePaths.length - 1])) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                gongHangLinkFigureBo.setIP1(destIp);
                int i = logBrokenEvent != null ? (StringUtils.isNotBlank(logBrokenEvent.getPreFurthestIp()) ? 4 : 1) : 0;
                if (1 != link.getReachead()) {
                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
                    if (logBrokenEvent != null && !isBroken) {
                        gongHangLinkFigureBo.setIsBroken(7);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                } else if (1 == link.getReachead()) {
                    if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
                        gongHangLinkFigureBo.setIsBroken(1);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                }
                gongHangLinkFigureBo.setIsBuquan(1);
                gongHangLinkFigureBo.setAvgDelay(null);
                gongHangLinkFigureBo.setAvgLossValue(null);
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
                listl.add(gongHangLinkFigureBo);
            }
        }

        // 拼接上虚拟ip
        if (lastNodeIpDeviceName != null) {
            // 拼接上虚拟i
            GongHangLinkFigureBo destIpTaskRouteTopology = listl.get(listl.size() - 1);
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            if (Objects.nonNull(destIpTaskRouteTopology)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpTaskRouteTopology, gongHangLinkFigureBo);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpTaskRouteTopology.getIsBroken()) && destIpTaskRouteTopology.getIsBroken() == 1) {
                    destIpTaskRouteTopology.setIsBroken(3);
                    destIpTaskRouteTopology.setIsBrokenTemp(3);
                    gongHangLinkFigureBo.setIsBroken(3);
                    gongHangLinkFigureBo.setIsBrokenTemp(3);
                }
            }
            gongHangLinkFigureBo.setDeviceName(org.apache.commons.lang3.StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsSpecial(0);
            listl.add(listl.size() - 1, gongHangLinkFigureBo);
        }


        List<GongHangLinkFigureBo> resListl = new LinkedList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
        gongHangLinkFigureBo.setIP1(link.getSourceIp());
        gongHangLinkFigureBo.setIsBroken(0);
        gongHangLinkFigureBo.setIsBuquan(0);
        gongHangLinkFigureBo.setIsSpecial(0);
        gongHangLinkFigureBo.setSuspect(false);
        resListl.add(gongHangLinkFigureBo);
        resListl.addAll(listl);
        return resListl;
    }

    /**
     * 列表分页处理监测状态，获取路径节点状态（不包含时延丢包）
     *
     * @param destIp
     * @param link
     * @param sysLinkId
     * @param query
     * @return
     */
    private List<GongHangLinkFigureBo> handleNewMonitorStatusRouteNodeList(String destIp, Link link, Integer sysLinkId, LogBrokenEvent logBrokenEvent, LogBrokenEvent degrEvent, LogBrokenEvent loseEvent, LogEventRoute eventRoute, PeertopeerTopologyQuery query, NodeIpDeviceName lastNodeIpDeviceName, Map<String, Integer> deviceTypeMap) {
        //根据链路ID获得相应的链路
        /*Link link = peertopeerTopologyMapper.getLinkById(sysLinkId);*/
        if (link == null) {
            return null;
        }
//
        String degrIp = "";
        String preDegrIp = "";
        String loseIp = "";
        String preLoseIp = "";
        if (degrEvent != null) {
            degrIp = degrEvent.getIp();
            preDegrIp = degrEvent.getPreFurthestIp();
        }
        if (loseEvent != null) {
            loseIp = loseEvent.getIp();
            preLoseIp = loseEvent.getPreFurthestIp();
        }
        //不可信节点
        Map<String, Boolean> untrustNodes = new HashMap<>();
        if (link.getUntrustNodes() != null) {
            String[] nodes = link.getUntrustNodes().split(",");
            for (String nodeIp : nodes) {
                untrustNodes.put(nodeIp, true);
            }
        }
        String[] routePaths = {};
        if (StringUtils.isNotBlank(link.getRoutePathLayer())) {
            routePaths = link.getRoutePathLayer().split(",");
        }
//        NodeIpDeviceName lastNodeIpDeviceName = this.getVirtualNode(sysLinkId, destIp, query.getOrgIds());
        //获得指标链路图数据
        List<GongHangLinkFigureBo> listl = new LinkedList<>();
//        //设置源ip
//        GongHangLinkFigureBo sourceGongHangLinkFigureBo = new GongHangLinkFigureBo();
//        sourceGongHangLinkFigureBo.setIP1(link.getSourceIp());
//        sourceGongHangLinkFigureBo.setIsBroken(0);
//        sourceGongHangLinkFigureBo.setLinkId(link.getId());
//        sourceGongHangLinkFigureBo.setProbeIp(true);
//        listl.add(sourceGongHangLinkFigureBo);
        //判断是否中断
        /*LogBrokenEvent logBrokenEvent = peertopeerTopologyMapper.getBroken(sysLinkId);
        //查询劣化
        String degrIp = peertopeerTopologyMapper.getDegradationIp(sysLinkId);
        //查询丢包
        String loseIp = peertopeerTopologyMapper.getLoseDeEventIp(sysLinkId);*/
        Boolean isBroken = false;
        boolean isLastIpError = false;
        String preNodeIp = "";
        if (link.getRoutePathLayer() != null && !"".equals(link.getRoutePathLayer())) {
            for (int i = 0; i < routePaths.length; i++) {

                if (i > 0) {
                    preNodeIp = getPreNodeIp(routePaths, i);
//                    routePaths[i - 1];
                } else if (i == 0) {
                    // 第一条为探针（核心一般不写入route_path 里面）
                    preNodeIp = link.getSourceIp();
                }

                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                if ("*".equals(routePaths[i])) {
                    gongHangLinkFigureBo.setIP1("*");
                    gongHangLinkFigureBo.setIsBuquan(0);
                    gongHangLinkFigureBo.setIsBroken(0);
                    gongHangLinkFigureBo.setIsSpecial(0);
                } else {
                    gongHangLinkFigureBo.setIP1(routePaths[i]);
                }
                gongHangLinkFigureBo.setIsBroken(0);
                gongHangLinkFigureBo.setIsBuquan(0);
                gongHangLinkFigureBo.setProbeIp(false);
                gongHangLinkFigureBo.setLinkId(link.getId());
                gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
                gongHangLinkFigureBo.setDataSource(link.getDataSource());
                if (StringUtils.isNotBlank(degrIp) && (degrIp.equals(gongHangLinkFigureBo.getIP1()) && StringUtils.equals(preNodeIp, preDegrIp))) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                if (StringUtils.isNotBlank(loseIp) && (loseIp.equals(gongHangLinkFigureBo.getIP1()) && StringUtils.equals(preNodeIp, preLoseIp))) {
                    gongHangLinkFigureBo.setIsBroken(2);
                }
                //2022-06-28判断是否中断或最远可达
                if (logBrokenEvent != null && null != logBrokenEvent && StringUtils.isNotBlank(logBrokenEvent.getIp()) && StringUtils.isNotBlank(gongHangLinkFigureBo.getIP1()) && logBrokenEvent.getIp().equals(gongHangLinkFigureBo.getIP1())) {
                    /*LogEventRoute eventRoute = peertopeerTopologyMapper.getRouteEventLog(logBrokenEvent.getLogTracertId());*/
                    if (eventRoute != null) {
                        String traceDataText = eventRoute.getTraceData();
                        if (StringUtils.isNotBlank(traceDataText) && traceDataText.startsWith("[") && traceDataText.endsWith("]")) {
                            JSONArray traceData = JSONArray.parseArray(traceDataText);
                            TraceRouteData traceRoute;
                            for (int index = 0, size = traceData.size(); index < size; index++) {
                                traceRoute = JSONObject.toJavaObject(traceData.getJSONObject(index), TraceRouteData.class);
                                switch (traceRoute.getType()) {
                                    case 3:
                                        if (index > 0) {
                                            TraceRouteData routeData = JSONObject.toJavaObject(traceData.getJSONObject(index - 1), TraceRouteData.class);
                                            if ("*".equals(routeData.getIp()) || routeData.getType() == 12) {
                                                gongHangLinkFigureBo.setIsBroken(3);
                                                isBroken = true;
                                            } else {
                                                //精准定位（B-C中断）：-C标红色，-上标X；type=3 &&（ttl=1）
                                                gongHangLinkFigureBo.setIsBroken(1);
                                                isBroken = true;
                                            }
                                        } else {
                                            gongHangLinkFigureBo.setIsBroken(1);
                                            isBroken = true;
                                        }
                                        break;
                                    case 7:
                                        //非精准定位（刚开始不通，最远可达B，B-E中断）：路径拓扑显示A-B……E，则……E标红色；type = 7
                                        gongHangLinkFigureBo.setIsBroken(7);
                                        isBroken = true;
                                        break;
                                    case 8:
                                        // 中断 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(4);
                                        isBroken = true;
                                        break;
                                    case 9:
                                        // 劣化的 '*' 的标志
                                        gongHangLinkFigureBo.setIsBroken(2);
                                        isBroken = true;
                                        break;
                                    case 10:
                                        // 中断是最后一个节点
                                        gongHangLinkFigureBo.setIsBroken(0);
                                        isLastIpError = true;
                                        break;
                                    default:
                                        break;
                                }
                            }
                        }
                    }
                }
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(routePaths[i]) == null ? false : true);
                if (null == gongHangLinkFigureBo.getDeviceType()) {
                    if (null != deviceTypeMap.get(gongHangLinkFigureBo.getIP1())) {
                        gongHangLinkFigureBo.setDeviceType(deviceTypeMap.get(gongHangLinkFigureBo.getIP1()));
                    }
                }
                listl.add(gongHangLinkFigureBo);
            }
        }
        if (1 != link.getReachead()) {
            if (routePaths.length == 0 || !destIp.equals(routePaths[routePaths.length - 1])) {
                GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
                gongHangLinkFigureBo.setIP1(destIp);
                int i = logBrokenEvent != null ? (StringUtils.isNotBlank(logBrokenEvent.getPreFurthestIp()) ? 4 : 1) : 0;
                if (1 != link.getReachead()) {
                    // 这里必须要判断 logBrokenEvent 变量，有可能没得活跃的事件，因此要加个非空的判断
                    if (logBrokenEvent != null && !isBroken) {
                        gongHangLinkFigureBo.setIsBroken(7);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                } else if (1 == link.getReachead()) {
                    if ((logBrokenEvent != null && !isBroken) && isLastIpError) {
                        gongHangLinkFigureBo.setIsBroken(1);
                    } else {
                        gongHangLinkFigureBo.setIsBroken(0);
                    }
                }
                gongHangLinkFigureBo.setIsBuquan(1);
                gongHangLinkFigureBo.setAvgDelay(null);
                gongHangLinkFigureBo.setAvgLossValue(null);
                gongHangLinkFigureBo.setLinkId(link.getId());
                gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
                gongHangLinkFigureBo.setDataSource(link.getDataSource());
                gongHangLinkFigureBo.setProbeIp(false);
                gongHangLinkFigureBo.setSuspect(untrustNodes.get(destIp) == null ? false : true);
                listl.add(gongHangLinkFigureBo);
            }
        }

        // 拼接上虚拟ip
        if (lastNodeIpDeviceName != null) {
            // 拼接上虚拟i
            GongHangLinkFigureBo destIpTaskRouteTopology = listl.get(listl.size() - 1);
            GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
            if (Objects.nonNull(destIpTaskRouteTopology)) {
                // 复制最后一个节点的数据
                BeanUtils.copyProperties(destIpTaskRouteTopology, gongHangLinkFigureBo);
                // 最后一条是否中断,IsBroken 等于1 并且 是虚拟节点的话 ，就取消显示 红线上面的 X 图标
                if (Objects.nonNull(destIpTaskRouteTopology.getIsBroken()) && destIpTaskRouteTopology.getIsBroken() == 1) {
                    destIpTaskRouteTopology.setIsBroken(3);
                    destIpTaskRouteTopology.setIsBrokenTemp(3);
                    gongHangLinkFigureBo.setIsBroken(3);
                    gongHangLinkFigureBo.setIsBrokenTemp(3);
                }
            }
            gongHangLinkFigureBo.setDeviceName(org.apache.commons.lang3.StringUtils.defaultIfBlank(lastNodeIpDeviceName.getDeviceName(), ""));
            gongHangLinkFigureBo.setVirtualNode(StatusEnum.STATUS1.code());
            // 重置IP为 *
            gongHangLinkFigureBo.setIP1("*");
            gongHangLinkFigureBo.setIsSpecial(0);
            gongHangLinkFigureBo.setLinkId(link.getId());
            gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
            gongHangLinkFigureBo.setDataSource(link.getDataSource());
            gongHangLinkFigureBo.setProbeIp(false);
            listl.add(listl.size() - 1, gongHangLinkFigureBo);
        }
        List<GongHangLinkFigureBo> resListl = new LinkedList<>();
        GongHangLinkFigureBo gongHangLinkFigureBo = new GongHangLinkFigureBo();
        gongHangLinkFigureBo.setIP1(link.getSourceIp());
        gongHangLinkFigureBo.setIsBroken(0);
        gongHangLinkFigureBo.setIsBuquan(0);
        gongHangLinkFigureBo.setIsSpecial(0);
        gongHangLinkFigureBo.setSuspect(false);
        gongHangLinkFigureBo.setLinkId(link.getId());
        gongHangLinkFigureBo.setBizDataId(link.getBizDataId());
        gongHangLinkFigureBo.setDataSource(link.getDataSource());
        gongHangLinkFigureBo.setProbeIp(true);
        resListl.add(gongHangLinkFigureBo);
        resListl.addAll(listl);
        //处理颜色
        handleNodeColor(resListl);
        //给目标节点设置任务的目标类型
        resListl.get(resListl.size() - 1).setDeviceType(link.getDeviceType());
        return resListl;
    }

    private String getPreNodeIp(String[] routePaths, int curIndex) {
        String ip = "";
        for (int i = curIndex - 1; i >= 0; i--) {
            String routePath = routePaths[i];
            if (!"*".equals(routePath)) {
                ip = routePath;
                break;
            }
        }
        return ip;
    }

    /**
     * 处理节点颜色
     *
     * @param resListl
     */
    private void handleNodeColor(List<GongHangLinkFigureBo> resListl) {
        for (int i = 0; i < resListl.size(); i++) {
            if (null != resListl.get(i).getIsBroken()) {
                if (2 == resListl.get(i).getIsBroken()) {
                    for (int j = i - 1; j > 0; j--) {
                        if (("*").equals(resListl.get(j).getIP1())) {
                            resListl.get(j).setNodeColor("y");
                            resListl.get(j).setLineColor("y");
                        } else {
                            break;
                        }
                    }
                    resListl.get(i).setNodeColor("y");
                    resListl.get(i).setLineColor("y");
                } else if (1 == resListl.get(i).getIsBroken() || 3 == resListl.get(i).getIsBroken() || 7 == resListl.get(i).getIsBroken()) {
                    resListl.get(i).setNodeColor("r");
                    resListl.get(i).setLineColor("r");
                    for (int j = i - 1; j > 0; j--) {
                        if (("*").equals(resListl.get(j).getIP1())) {
                            resListl.get(j).setNodeColor("r");
                            resListl.get(j).setLineColor("r");
                        } else {
                            break;
                        }
                    }
                    for (int j = i + 1; j < resListl.size(); j++) {
                        resListl.get(j).setNodeColor("g");
                        resListl.get(j).setLineColor("g");
                        resListl.get(j).setIsBroken(0);
                    }
                    break;
                }
            }
        }
    }

    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMap(Integer routeId) {

        List<EngineLinkRouteResultPo> linkRoutePos = peertopeerTopologyMapper.queryEngineLinkRouteResultDataByRouteId(routeId);
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return Collections.EMPTY_MAP;
        }

        // 链路linkId 和 设备ID 对应关系
        Map<String, Integer> linkRouteIpMap = new LinkedHashMap<>();
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            linkRouteIpMap.putIfAbsent(linkRoutePo.getIp(), linkRoutePo.getDevId());
        }

        List<Device> devices = peertopeerTopologyMapper.findDevicesByIds(linkRouteIpMap.values().stream().distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return Collections.EMPTY_MAP;
        }

        Map<String, Integer> linkDeviceTypeMap = new HashMap<>();

        Map<Integer, Integer> deviceDataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        for (Map.Entry<String, Integer> entry : linkRouteIpMap.entrySet()) {
            Integer deviceType = deviceDataCacheMap.get(entry.getValue());
            if (Objects.nonNull(deviceType)) {
                linkDeviceTypeMap.put(entry.getKey(), deviceType);
            }
        }

        return linkDeviceTypeMap;
    }

    /**
     * 路径拓扑图处理二层补全设备类型
     *
     * @param routeId
     * @return
     */
    private Map<String, Integer> handleLinkDeviceTypeMapAll(Map<String, Integer> linkDeviceTypeMapAll, Integer routeId) {
        List<EngineLinkRouteResultPo> linkRoutePos = peertopeerTopologyMapper.queryEngineLinkRouteResultDataByRouteId(routeId);
        if (CollectionUtils.isEmpty(linkRoutePos)) {
            return linkDeviceTypeMapAll;
        }

        // 链路linkId 和 设备ID 对应关系
        Map<String, Integer> linkRouteIpMap = new LinkedHashMap<>();
        for (EngineLinkRouteResultPo linkRoutePo : linkRoutePos) {
            linkRouteIpMap.putIfAbsent(linkRoutePo.getIp(), linkRoutePo.getDevId());
        }

        List<Device> devices = peertopeerTopologyMapper.findDevicesByIds(linkRouteIpMap.values().stream().distinct().collect(Collectors.toList()));
        if (CollectionUtils.isEmpty(devices)) {
            return linkDeviceTypeMapAll;
        }

        Map<Integer, Integer> deviceDataCacheMap = new LinkedHashMap<>();
        devices.forEach(device -> {
            deviceDataCacheMap.put(device.getId(), device.getDeviceType());
        });

        for (Map.Entry<String, Integer> entry : linkRouteIpMap.entrySet()) {
            Integer deviceType = deviceDataCacheMap.get(entry.getValue());
            if (Objects.nonNull(deviceType)) {
                String key = String.valueOf(entry.getKey()) + String.valueOf(routeId);
                Integer value = deviceType;
                linkDeviceTypeMapAll.put(String.valueOf(entry.getKey()) + String.valueOf(routeId), deviceType);
            }
        }

        return linkDeviceTypeMapAll;
    }

    public String getDeviceName(Integer linkId, String ip, List<Integer> orgIds) {
        NodeIpDeviceNameQuery query = new NodeIpDeviceNameQuery();
        query.setOrgIds(orgIds);
        query.setLinkId(linkId);
        query.setIp(ip);
        NodeIpDeviceName nodeIpDeviceName = peerToPeerRestTemplateAware.postOne(query);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName.getDeviceName();
        }
        return "";
    }

    private List<NodeIpDeviceName> getTargetDeviceName(List<Integer> orgIds, List<String> ipList, List<String> getherCode) {
        List<NodeIpDeviceName> nodeIpDeviceNameList = peertopeerTopologyMapper.queryDialTaskDestName(orgIds, ipList, getherCode);
        if (Objects.nonNull(nodeIpDeviceNameList)) {
            return nodeIpDeviceNameList;
        }
        return null;
    }

    private List<NodeIpDeviceName> getRelDevName(List<Integer> orgIds, List<String> ipList, List<String> probeId) {
        List<NodeIpDeviceName> nodeIpDeviceName = peertopeerTopologyMapper.queryInterfaceManager(orgIds, ipList, probeId);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName;
        }
        return null;
    }

    private List<NodeIpDeviceName> getDevName(List<String> ipList, List<Integer> probeId) {
        List<NodeIpDeviceName> nodeIpDeviceName = peertopeerTopologyMapper.queryDevicePort(ipList, probeId);
        if (Objects.nonNull(nodeIpDeviceName)) {
            return nodeIpDeviceName;
        }
        return null;
    }

    public Map<String, List<NodeIpDeviceName>> getDeviceName2(List<Integer> routeIdList, List<String> ipAll, List<Integer> orgIds) {
        Map<String, List<NodeIpDeviceName>> resultMap = new HashMap<>();
        if (CollectionUtils.isEmpty(routeIdList)) {
            return resultMap;
        }
        List<Integer> probeIdList = peertopeerTopologyMapper.queryProbeIds(routeIdList);
        List<String> probeCodeList = peertopeerTopologyMapper.queryProbeCodes(routeIdList);
        List<NodeIpDeviceName> relDevNameList = getRelDevName(orgIds, ipAll, probeCodeList);
        List<NodeIpDeviceName> targetDeviceNameList = getTargetDeviceName(orgIds, ipAll, probeCodeList);
        List<NodeIpDeviceName> devNameList = getDevName(ipAll, probeIdList);
        Map<String, Map<String, NodeIpDeviceName>> allMap = new HashMap<>();
        if (relDevNameList != null) {
            handleName(relDevNameList, allMap);
        }
        if (targetDeviceNameList != null) {
            handleName(targetDeviceNameList, allMap);
        }

        if (devNameList != null) {
            handleName(devNameList, allMap);
        }
        for (String getherCode : allMap.keySet()) {
            resultMap.put(getherCode, new ArrayList<>(allMap.get(getherCode).values()));
        }
        return resultMap;
    }

    private void handleName(List<NodeIpDeviceName> relDevNameList, Map<String, Map<String, NodeIpDeviceName>> allMap) {
        for (NodeIpDeviceName nodeIpDeviceName : relDevNameList) {
            if (!allMap.containsKey(nodeIpDeviceName.getGetherCode())) {
                allMap.put(nodeIpDeviceName.getGetherCode(), new HashMap<>());
            }
            allMap.get(nodeIpDeviceName.getGetherCode()).putIfAbsent(nodeIpDeviceName.getIp(), nodeIpDeviceName);
        }
    }

    public List<NodeIpDeviceName> getDeviceName(Integer linkId, List<String> ipAll, List<Integer> orgIds) {
        // 查询设备名称
        BatchNodeIpDeviceNameQuery deviceNameQuery = new BatchNodeIpDeviceNameQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIpAll(ipAll);
        return peerToPeerRestTemplateAware.postBatch(deviceNameQuery);
    }

    public NodeIpDeviceName getVirtualNode(Integer linkId, String ip, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery deviceNameQuery = new VirtualHostNodeQuery();
        deviceNameQuery.setLinkId(linkId);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIps(Lists.newArrayList(ip));
        return peerToPeerRestTemplateAware.postVirtualNode(deviceNameQuery);
    }

    public Map<String, NodeIpDeviceName> batchGetVirtualNode(List<Integer> linkIds, List<String> ips, List<Integer> orgIds) {
        // 查询设备名称
        VirtualHostNodeQuery deviceNameQuery = new VirtualHostNodeQuery();
        deviceNameQuery.setLinkIds(linkIds);
        deviceNameQuery.setOrgIds(orgIds);
        deviceNameQuery.setIps(ips);
        return peerToPeerRestTemplateAware.postVirtualNodeMap(deviceNameQuery);
    }

}
