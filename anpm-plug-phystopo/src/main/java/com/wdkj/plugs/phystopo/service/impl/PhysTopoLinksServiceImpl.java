package com.wdkj.plugs.phystopo.service.impl;

import cn.hutool.core.map.MapUtil;
import cn.hutool.core.util.ObjectUtil;
import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.google.common.collect.Sets;
import com.wdkj.plugs.bean.phyTopo.Device;
import com.wdkj.plugs.bean.phyTopo.PhyTopo;
import com.wdkj.plugs.bean.phyTopo.PhyTopoInfo;
import com.wdkj.plugs.core.dao.IDataTableQueryDao;
import com.wdkj.plugs.core.i18n.LocaleMessage;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.util.RedisUtil;
import com.wdkj.plugs.exception.ParamException;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.topo.PhySetting;
import com.wdkj.plugs.model.vo.topo.PhyTopoCoordinate;
import com.wdkj.plugs.model.vo.topo.PhysTopoTask;
import com.wdkj.plugs.phystopo.dao.click.IClickPhysTopoDao;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoDao;
import com.wdkj.plugs.phystopo.dao.mysql.IPhysTopoLinksDao;
import com.wdkj.plugs.phystopo.service.IPhysTopoLinksService;
import com.wdkj.plugs.phystopo.service.IPhysTopoService;
import com.wdkj.plugs.utils.cache.CacheKeyGenerator;
import com.wdkj.plugs.phystopo.web.PhysTopoController;
import com.wdkj.plugs.utils.date.DateUtil;
import com.wdkj.plugs.utils.enu.TypeEnum;
import com.wdkj.plugs.utils.excel.ExcelUtils;
import com.wdkj.plugs.utils.ip.IPPoolUtil;
import com.wdkj.plugs.utils.object.ObjectConvertToVarietyUtil;
import com.wdkj.plugs.utils.json.JsonUtils;
import com.wdkj.plugs.utils.topo.topology.PhysicalTopGraphVersion2Util;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.CollectionUtils;
import org.springframework.util.ObjectUtils;
import org.springframework.util.ResourceUtils;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.text.DecimalFormat;
import java.util.*;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.wdkj.plugs.utils.constant.BaseConstant.*;

/**
 * @ClassName PhysTopoServiceImpl
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
@Service
public class PhysTopoLinksServiceImpl implements IPhysTopoLinksService {

    private static Logger logger = LoggerFactory.getLogger(PhysTopoLinksServiceImpl.class);

    private static final Pattern P3 = Pattern.compile("\\s*|\t|\r|\n");

    @Autowired
    private IPhysTopoLinksDao physTopolinksDao;
    @Autowired
    private IPhysTopoService physTopoService;

    @Autowired
    private IPhysTopoDao physTopoDao;
    @Autowired
    private IPhysTopoLinksService physTopoLinksService;
    @Autowired
    private LocaleMessage localeMessage;

    @Autowired
    private RedisUtil redisUtil;

    @Autowired
    private IClickPhysTopoDao clickPhysTopoDao;
    @Autowired
    private IDataTableQueryDao dataTableQueryDao;

    /***
     * 位置信息最大高度与节点之间的比率
     */
    private final Integer coordinateRatio = 150;


    @Override
    public void getInsave(List<SnmpDevInfo> list, List<Integer> orgIds) {

        Integer creatorId = null;
        long startTime = System.currentTimeMillis();
        //获取已有线路
        List<Map<String, Object>> maps = physTopolinksDao.finLinkBydevIpAndPeerIp(orgIds, creatorId);
        logger.info("查询 physTopolinksDao.finLinkBydevIpAndPeerIp 时间：{}", System.currentTimeMillis() - startTime);
        Map<Object, Object> linkMap = new LinkedHashMap<>();
        for (Map<String, Object> map : maps) {
            String devId = String.valueOf(map.get("devid"));
            String peerId = String.valueOf(map.get("peerid"));
            linkMap.put(devId + "_" + peerId, map.get("devid"));
        }

        startTime = System.currentTimeMillis();
        Map<Integer, SnmpDevInfo> dataMap = Maps.newLinkedHashMap();
        for (SnmpDevInfo snmpDevInfo : list) {
            dataMap.put(snmpDevInfo.getId(), snmpDevInfo);
        }
        logger.info("查询 physTopolinksDao.dataMap 时间：{}", System.currentTimeMillis() - startTime);
        logger.info("list size:{}", list.size());
        startTime = System.currentTimeMillis();

        Map<String, Map<String, Object>> snmpLLDPDataMap = findSnmpLLDP();

        List<PhysTopoLinks> lldps = new ArrayList<>(list.size());

        Set<Map.Entry<Integer, SnmpDevInfo>> dataMapEntrySet = dataMap.entrySet();
        for (Map.Entry<Integer, SnmpDevInfo> entry : dataMapEntrySet) {

            Integer key = entry.getKey();
            SnmpDevInfo devInfo1 = entry.getValue();
            String devId = String.valueOf(devInfo1.getId());

            for (Map.Entry<Integer, SnmpDevInfo> entry2 : dataMapEntrySet) {
                Integer key1 = entry2.getKey();
                if (Objects.equals(key, key1)) {
                    // 排除本身，减少查询次数
                    continue;
                }
                SnmpDevInfo devInfo2 = entry2.getValue();
                String peerId = String.valueOf(devInfo2.getId());

                // Create unique key for devId and peerId
                String linkKey = devId + "_" + peerId;

                if (Objects.nonNull(linkMap.get(linkKey))) {
                    continue;
                }

//                    String devId = String.valueOf(devInfo1.getId());
//                    String peerId = String.valueOf(devInfo2.getId());
                Map<String, Object> match = snmpLLDPDataMap.get(devId + UNDERLINE + peerId);
                if (null != match) {
                    String[] devports = ((String) match.get("devport")).split(COMMA);
                    String[] peerports = ((String) match.get("peerport")).split(COMMA);
                    for (int i = 0; i < devports.length; i++) {
                        PhysTopoLinks physTopoLinks1 = new PhysTopoLinks();
                        physTopoLinks1.setManualState(0);
                        physTopoLinks1.setDevPort(devports[i]);
                        physTopoLinks1.setPeerPort(peerports[i]);
                        physTopoLinks1.setDevId((Integer) match.get("devid"));
                        physTopoLinks1.setPeerId((Integer) match.get("peerid"));
                        physTopoLinks1.setDevIp((String) match.get("devip"));
                        physTopoLinks1.setPeerIp((String) match.get("peerip"));
                        physTopoLinks1.setDevName((String) match.get("devname"));
                        physTopoLinks1.setPeerName((String) match.get("peername"));

                        physTopoLinks1.setShowDevIp((String) match.get("showdevip"));
                        physTopoLinks1.setShowPeerIp((String) match.get("showpeerip"));

                        lldps.add(physTopoLinks1);
                    }
                }
            }
        }

//
//        for (int i = 0; i < list.size(); i++) {
//            for (int j = 0; j < list.size(); j++) {
//                if (list.get(i).getId().equals(list.get(j).getId())) {
//                    // 排除本身，减少查询次数
//                    continue;
//                }
//
//                String devIp = list.get(i).getDevIp();
//                String showDevIp = list.get(i).getShowDevIp();
//                String peerIp = list.get(j).getDevIp();
//                String showPeerIp = list.get(j).getShowDevIp();
//                String devId = String.valueOf(list.get(i).getId());
//                String peerId = String.valueOf(list.get(j).getId());
//
//                PhysTopoLinks link = new PhysTopoLinks();
//                link.setDevIp(devIp);
//                link.setShowDevIp(showDevIp);
//                link.setDevId(list.get(i).getId());
//                link.setPeerIp(peerIp);
//                link.setShowPeerIp(showPeerIp);
//                link.setPeerId(list.get(j).getId());
////                link.setPeerPort(list.get(j).getId());
////                link.setDevPort(list.get(j).getId());
//                // 查询没有配对连接的设备
////                if (linkMap.get(devIp+peerIp) != null)
////                List<PhysTopoLinks> l = physTopolinksDao.finLinkBydevIpAndPeerIp(link.getDevIp(), link.getPeerIp(), orgIds, creatorId);
//                if (linkMap.get(devId + "_" + peerId) == null) {
//                    links.add(link);
//                }
//            }
//        }
        logger.info("查询 for 双循环 时间：{}", System.currentTimeMillis() - startTime);
        logger.info("查询 双循环 List size ：{}", lldps.size());
        //获取有连接的LLDPip
        if (!CollectionUtils.isEmpty(lldps)) {
            // 遍历设备存在的lldp线路
            // 遍历时会有重复添加的风险
            List<PhysTopoLinks> LLDPs = new LinkedList<>();
            startTime = System.currentTimeMillis();
            // 查询所有的线路
            List<PhysTopoLinks> physTopoLinks = physTopolinksDao.getLinkAll(orgIds, creatorId);
            // 已经存在的 lldp 网络邻居
            List<SnmpPortRel> snmpPortRelList = physTopolinksDao.getLLDPAll();
            // 所有的端口信息
            List<Integer> snmpDevPortIdAll = physTopolinksDao.getDevPortIdAll();

            for (PhysTopoLinks link : lldps) {
//                    Integer lin = physTopoLinksService.getLinksByIP(link.getDevIp(), link.getPeerIp(), link.getDevPort(), link.getPeerPort(), orgIds, creatorId);
                Integer lin = existsPhysTopoLinks(physTopoLinks, link);
                // 待添加的lldp线路 验证
//                    String topolinksDaoLLDP = physTopolinksDao.findLLDP(link.getDevId(), link.getDevPort(), link.getPeerId(), link.getPeerPort());
                String topolinksDaoLLDP = existsSnmpPortRel(snmpPortRelList, link);

                if (lin == 0 && !ObjectUtils.isEmpty(topolinksDaoLLDP)) {
                    int flag = 0;
                    //遍历待添加的lldp，排除存在端口本端和对端相同的
                    for (PhysTopoLinks lldp : LLDPs) {
                        String s1 = lldp.getDevId() + lldp.getDevPort() + lldp.getPeerId() + lldp.getPeerPort();
                        String s2 = link.getDevId() + link.getDevPort() + link.getPeerId() + link.getPeerPort();
                        if (s1.equals(s2)) {
                            flag = 1;
                        }
                        String s11 = lldp.getPeerId() + lldp.getPeerPort() + lldp.getDevId() + lldp.getDevPort();
                        String s22 = link.getDevId() + link.getDevPort() + link.getPeerId() + link.getPeerPort();
                        if (s11.equals(s22)) {
                            flag = 1;
                        }
                    }
                    if (flag == 0) {
                        // 有端口信息的网络邻居
                        if (snmpDevPortIdAll.contains(Integer.valueOf(link.getDevPort())) &&
                                snmpDevPortIdAll.contains(Integer.valueOf(link.getPeerPort()))) {
                            link.setUpdateTime(new Date());
                            link.setCreateTime(new Date());
                            link.setRemark("1"); // LLDP标志
                            link.setManualState(0);
                            LLDPs.add(link);
                        }
                        // 有端口信息的网络邻居
//                            if (!ObjectUtils.isEmpty(physTopoLinksService.getPortById(link.getDevPort())) &&
//                                    !ObjectUtils.isEmpty(physTopoLinksService.getPortById(link.getPeerPort()))) {
//                                link.setUpdateTime(new Date());
//                                link.setCreateTime(new Date());
//                                link.setRemark("1"); // LLDP标志
//                                LLDPs.add(link);
//                            }
                    }
                }
            }
            logger.info("查询 遍历设备存在的lldp线路 时间：{}", System.currentTimeMillis() - startTime);

            //将有连接的LLDP添加到物理拓扑图连线表中
            startTime = System.currentTimeMillis();
            if (!ObjectUtils.isEmpty(LLDPs)) {
                physTopolinksDao.save(LLDPs, orgIds.get(0), orgIds.get(0));
                // 添加成功 删除设备对应的所有拓扑图坐标
//                HashSet<Integer> deviceIds = new HashSet<>();
//                LLDPs.forEach(v -> {
//                    deviceIds.add(v.getDevId());
//                    deviceIds.add(v.getPeerId());
//                });
//                physTopolinksDao.delTopoCooByDevIds(deviceIds);
            }
            logger.info("查询 physTopolinksDao.save 时间：{}", System.currentTimeMillis() - startTime);

            // 查询原有lldp线路
//            List<PhysTopoLinks> lldPLinks = physTopolinksDao.getLLDPs("1");
            List<PhysTopoLinks> lldPLinks = physTopolinksDao.getLLDPsAll();
            logger.info("查询 physTopolinksDao.lldps  为空：{}", CollectionUtils.isEmpty(lldps));

            // 查询设备周期内，是否上报了数据
//            Map<Integer, Boolean> deviceRateMap = queryDeviceRate(lldPLinks);

            // 找到原lldPLinks中存在但LLDP不存在的线路，批量删除
            List<Long> deleteResult = new LinkedList<>();
            List<Long> updateDisableStateResult = new LinkedList<>();
            // 查询所有即时lldp信息
            List<SnmpPortRel> newSnmpPortRelList = physTopolinksDao.getLLDPAll();
            for (PhysTopoLinks physTopoLinks1 : lldPLinks) {
//                if(Objects.equals(2284L ,physTopoLinks1.getId())){
//                    logger.info("测试数据-----");
//                }
//                // 没有上报数据,就直接标红
//                    String lldp = physTopolinksDao.findLLDP(physTopoLinks1.getDevId(), physTopoLinks1.getDevPort(), physTopoLinks1.getPeerId(), physTopoLinks1.getPeerPort());
                String lldp = existsSnmpPortRel2(newSnmpPortRelList, physTopoLinks1);
                if (ObjectUtils.isEmpty(lldp)) {
                    // 没有新上报数据的设备不做处理。
//                    boolean existsLastTime = getExistsLastTime(deviceRateMap, physTopoLinks1);
//                    if (!existsLastTime) {
//                        continue;
//                    }
                    // 不存在则删除
                    deleteResult.add(physTopoLinks1.getId());
                } else {
                    // 已存在，判断 是否标红叉了，如果标了，就要修改成 0
                    if (Objects.nonNull(physTopoLinks1.getDisableState()) &&
                            TypeEnum.TYPE1.code() == physTopoLinks1.getDisableState()) {
                        updateDisableStateResult.add(physTopoLinks1.getId());
                    }
                }

            }

            if (!CollectionUtils.isEmpty(updateDisableStateResult)) {
                physTopolinksDao.updateEnableState(updateDisableStateResult);
            }

            if (!ObjectUtils.isEmpty(deleteResult)) {
                physTopolinksDao.updateDisableState(deleteResult);
            }
        }
    }

    private Boolean getExistsLastTime(Map<Integer, Boolean> deviceRateMap, PhysTopoLinks physTopoLinks1) {
        Integer devId = physTopoLinks1.getDevId();
        Integer peerId = physTopoLinks1.getPeerId();
        Boolean devExists = deviceRateMap.get(devId);
        Boolean peerExists = deviceRateMap.get(peerId);
        if (devExists == null || peerExists == null) {
            return false;
        }
        if (!devExists || !peerExists) {
            return false;
        }
        return true;
    }

    /***
     * 查询最小周期内，是否有数据上报
     */
    private Map<Integer, Boolean> queryDeviceRate(List<PhysTopoLinks> lldPLinks) {
        if (CollectionUtils.isEmpty(lldPLinks)) {
            return Collections.EMPTY_MAP;
        }

        // 接口上报的最后一次时间
        Set<Integer> devIds = new HashSet<>();
        lldPLinks.forEach(physTopoLinks -> {
            devIds.add(Integer.valueOf(physTopoLinks.getDevId()));
            devIds.add(Integer.valueOf(physTopoLinks.getPeerId()));
        });
        // deviceLastTime : ，
        Map<Integer, Integer> deviceLastTime = new HashMap<>(50);
        List<Map<String, Object>> deviceFlowSpeed = clickPhysTopoDao.getDeviceFlowSpeed(Lists.newArrayList(devIds));
        if (!CollectionUtils.isEmpty(deviceFlowSpeed)) {
            deviceFlowSpeed.forEach(data -> {
                Integer devId = MapUtil.getInt(data, "devId", -1);
                Integer createTs = MapUtil.getInt(data, "createTs", -1);
                deviceLastTime.put(devId, createTs);
            });

            Map<Integer, Boolean> deviceExistsMap = new HashMap<>();
            // 采集周期
            List<Map<String, Object>> maps = physTopolinksDao.queryGetherRate();
            if (!CollectionUtils.isEmpty(maps)) {
                maps.forEach(data -> {
                    Integer devId = MapUtil.getInt(data, "devId", -1);
                    Integer rateUnit = MapUtil.getInt(data, "rateUnit", -1);
                    Integer rate = MapUtil.getInt(data, "rate", -1);
                    Integer minRate = getMinRate(rateUnit, rate);
                    deviceExistsMap.putIfAbsent(devId, false);
                    if (minRate != null) {
                        // 最后一条的数据的上报时间
                        Integer lastTime = deviceLastTime.get(devId);
                        if (Objects.nonNull(lastTime) && lastTime >= minRate) {
                            deviceExistsMap.putIfAbsent(devId, true);
                        }
                    }
                });
            }
            return deviceExistsMap;
        }
        return Collections.EMPTY_MAP;
    }

    private Integer getMinRate(Integer rateUnit, Integer rateRate) {
        // 3周期的时间
        Date endDateTime = new Date();
        try {
            Integer taskDialInterval = null;
            if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_MINUTE)) {
                // 分钟
                taskDialInterval = rateRate * TASK_INTERVAL;
            } else if (Objects.equals(rateUnit, SNMP_TASK_RATE_UNIT_HOUR)) {
                // 小时
                taskDialInterval = rateRate * TASK_INTERVAL * TASK_INTERVAL;
            }
            taskDialInterval += taskDialInterval * 1;
            // 最小周期
            String addOfSubDateHMS = DateUtil.getAddOfSubDateHMS(DateUtil.formatTime(endDateTime, DateUtil.YYYYMMDDHHMMSS), 6, -taskDialInterval);
//            endDateTime = DateUtil.formatTime(addOfSubDateHMS, DateUtil.YYYYMMDDHHMMSS);
            return DateUtil.getTime(addOfSubDateHMS);
        } catch (Exception e) {
        }
        return null;
    }

    @Override
    public void getInsaveManual(List<SnmpDevInfo> list, List<Integer> orgIds) {


        Integer creatorId = null;
        long startTime = System.currentTimeMillis();
        //获取已有线路
        List<Map<String, Object>> maps = physTopolinksDao.finLinkBydevIpAndPeerIp(orgIds, creatorId);
        logger.info("查询 physTopolinksDao.finLinkBydevIpAndPeerIp 时间：{}", System.currentTimeMillis() - startTime);
        Map<Object, Object> linkMap = new LinkedHashMap<>();
        for (Map<String, Object> map : maps) {
            String devId = String.valueOf(map.get("devid"));
            String peerId = String.valueOf(map.get("peerid"));
            linkMap.put(devId + "_" + peerId, map.get("devid"));
        }

        startTime = System.currentTimeMillis();
        Map<Integer, SnmpDevInfo> dataMap = Maps.newLinkedHashMap();
        for (SnmpDevInfo snmpDevInfo : list) {
            dataMap.put(snmpDevInfo.getId(), snmpDevInfo);
        }
        logger.info("查询 physTopolinksDao.dataMap 时间：{}", System.currentTimeMillis() - startTime);
        logger.info("list size:{}", list.size());
        startTime = System.currentTimeMillis();

        Map<String, Map<String, Object>> snmpLLDPDataMap = findSnmpLLDP();

        List<PhysTopoLinks> lldps = new ArrayList<>(list.size());

        Set<Map.Entry<Integer, SnmpDevInfo>> dataMapEntrySet = dataMap.entrySet();
        for (Map.Entry<Integer, SnmpDevInfo> entry : dataMapEntrySet) {

            Integer key = entry.getKey();
            SnmpDevInfo devInfo1 = entry.getValue();
            String devId = String.valueOf(devInfo1.getId());

            for (Map.Entry<Integer, SnmpDevInfo> entry2 : dataMapEntrySet) {
                Integer key1 = entry2.getKey();
                if (Objects.equals(key, key1)) {
                    // 排除本身，减少查询次数
                    continue;
                }
                SnmpDevInfo devInfo2 = entry2.getValue();
                String peerId = String.valueOf(devInfo2.getId());

                // Create unique key for devId and peerId
                String linkKey = devId + "_" + peerId;

                if (Objects.nonNull(linkMap.get(linkKey))) {
                    continue;
                }

//                    String devId = String.valueOf(devInfo1.getId());
//                    String peerId = String.valueOf(devInfo2.getId());
                Map<String, Object> match = snmpLLDPDataMap.get(devId + UNDERLINE + peerId);
                if (null != match) {
                    String[] devports = ((String) match.get("devport")).split(COMMA);
                    String[] peerports = ((String) match.get("peerport")).split(COMMA);
                    for (int i = 0; i < devports.length; i++) {
                        PhysTopoLinks physTopoLinks1 = new PhysTopoLinks();
                        physTopoLinks1.setManualState(0);
                        physTopoLinks1.setDevPort(devports[i]);
                        physTopoLinks1.setPeerPort(peerports[i]);
                        physTopoLinks1.setDevId((Integer) match.get("devid"));
                        physTopoLinks1.setPeerId((Integer) match.get("peerid"));
                        physTopoLinks1.setDevIp((String) match.get("devip"));
                        physTopoLinks1.setPeerIp((String) match.get("peerip"));
                        physTopoLinks1.setDevName((String) match.get("devname"));
                        physTopoLinks1.setPeerName((String) match.get("peername"));

                        physTopoLinks1.setShowDevIp((String) match.get("showdevip"));
                        physTopoLinks1.setShowPeerIp((String) match.get("showpeerip"));

                        lldps.add(physTopoLinks1);
                    }
                }
            }
        }

        logger.info("查询 for 双循环 时间：{}", System.currentTimeMillis() - startTime);
        logger.info("查询 双循环 List size ：{}", lldps.size());
        //获取有连接的LLDPip
        if (!CollectionUtils.isEmpty(lldps)) {
            // 遍历设备存在的lldp线路
            // 遍历时会有重复添加的风险
            List<PhysTopoLinks> LLDPs = new LinkedList<>();
            // 查询所有的信息
            List<PhysTopoLinks> physTopoLinks = physTopolinksDao.getLinkAll(orgIds, creatorId);
            List<SnmpPortRel> snmpPortRelList = physTopolinksDao.getLLDPAll();
            List<Integer> snmpDevPortIdAll = physTopolinksDao.getDevPortIdAll();

            for (PhysTopoLinks link : lldps) {
//                    Integer lin = physTopoLinksService.getLinksByIP(link.getDevIp(), link.getPeerIp(), link.getDevPort(), link.getPeerPort(), orgIds, creatorId);
                Integer lin = existsPhysTopoLinks(physTopoLinks, link);
                // 待添加的lldp线路 验证
//                    String topolinksDaoLLDP = physTopolinksDao.findLLDP(link.getDevId(), link.getDevPort(), link.getPeerId(), link.getPeerPort());
                String topolinksDaoLLDP = existsSnmpPortRel(snmpPortRelList, link);

                if (lin == 0 && !ObjectUtils.isEmpty(topolinksDaoLLDP)) {
                    int flag = 0;
                    //遍历待添加的lldp，排除存在端口本端和对端相同的
                    for (PhysTopoLinks lldp : LLDPs) {
                        String s1 = lldp.getDevId() + lldp.getDevPort() + lldp.getPeerId() + lldp.getPeerPort();
                        String s2 = link.getDevId() + link.getDevPort() + link.getPeerId() + link.getPeerPort();
                        if (s1.equals(s2)) {
                            flag = 1;
                        }
                        String s11 = lldp.getPeerId() + lldp.getPeerPort() + lldp.getDevId() + lldp.getDevPort();
                        String s22 = link.getDevId() + link.getDevPort() + link.getPeerId() + link.getPeerPort();
                        if (s11.equals(s22)) {
                            flag = 1;
                        }
                    }
                    if (flag == 0) {
                        // 有端口信息的网络邻居
                        if (snmpDevPortIdAll.contains(Integer.valueOf(link.getDevPort())) &&
                                snmpDevPortIdAll.contains(Integer.valueOf(link.getPeerPort()))) {
                            link.setUpdateTime(new Date());
                            link.setCreateTime(new Date());
                            link.setRemark("1"); // LLDP标志
                            link.setManualState(0);
                            LLDPs.add(link);
                        }
                        // 有端口信息的网络邻居
//                            if (!ObjectUtils.isEmpty(physTopoLinksService.getPortById(link.getDevPort())) &&
//                                    !ObjectUtils.isEmpty(physTopoLinksService.getPortById(link.getPeerPort()))) {
//                                link.setUpdateTime(new Date());
//                                link.setCreateTime(new Date());
//                                link.setRemark("1"); // LLDP标志
//                                LLDPs.add(link);
//                            }
                    }
                }
            }
            // 查询原有lldp线路
//            List<PhysTopoLinks> lldPLinks = physTopolinksDao.getLLDPs("1");
            List<PhysTopoLinks> lldPLinks = physTopolinksDao.getLLDPsAll();
            logger.info("查询 physTopolinksDao.lldps  为空：{}", CollectionUtils.isEmpty(lldps));

            // 查询设备周期内，是否上报了数据
//            Map<Integer, Boolean> deviceRateMap = queryDeviceRate(lldPLinks);

            // 找到原lldPLinks中存在但LLDP不存在的线路，批量删除
//                List<PhysTopoLinks> result = new LinkedList<>();
            List<Long> deleteResult = new LinkedList<>();
            List<Long> updateDisableStateResult = new LinkedList<>();
            // 查询所有即时lldp信息
            List<SnmpPortRel> newSnmpPortRelList = physTopolinksDao.getLLDPAll();
            for (PhysTopoLinks physTopoLinks1 : lldPLinks) {
                String lldp = existsSnmpPortRel2(newSnmpPortRelList, physTopoLinks1);
                if (ObjectUtils.isEmpty(lldp)) {
//                    boolean existsLastTime = getExistsLastTime(deviceRateMap, physTopoLinks1);
//                    if (!existsLastTime) {
//                        continue;
//                    }
                    // 不存在则删除
                    deleteResult.add(physTopoLinks1.getId());
                } else {
                    // 已存在，判断 是否标红叉了，如果标了，就要修改成 0
                    if (Objects.nonNull(physTopoLinks1.getDisableState()) &&
                            TypeEnum.TYPE1.code() == physTopoLinks1.getDisableState()) {
                        updateDisableStateResult.add(physTopoLinks1.getId());
                    }
                }
            }

            if (!CollectionUtils.isEmpty(updateDisableStateResult)) {
                physTopolinksDao.updateEnableState(updateDisableStateResult);
            }

            if (!ObjectUtils.isEmpty(deleteResult)) {
                physTopolinksDao.updateDisableState(deleteResult);
            }
        }
    }

    private Map<String, Map<String, Object>> findSnmpLLDP() {
        // 查询所有网络邻居
        long startTime = System.currentTimeMillis();
        List<Map<String, Object>> snmpLLDP = physTopolinksDao.findSnmpLLDP();
        logger.info("查询 physTopolinksDao.findSnmpLLDP 时间：{}", System.currentTimeMillis() - startTime);
        Map<String, Map<String, Object>> map = new HashMap<>(50);
        for (Map<String, Object> snmpMap : snmpLLDP) {

            Map<String, Object> obj = new HashMap<>(12);

            String devid = String.valueOf(snmpMap.get("devid"));
            String peerid = String.valueOf(snmpMap.get("peerid"));
            String devPort = String.valueOf(snmpMap.get("devport"));
            String peerPort = String.valueOf(snmpMap.get("peerport"));

            Map<String, Object> stringObjectMap = map.get(devid + "_" + peerid);
            if (!ObjectUtils.isEmpty(stringObjectMap)) {
                // 存在该设备链路，添加不同端口
                devPort = stringObjectMap.get("devport").toString() + "," + snmpMap.get("devport");
                peerPort = stringObjectMap.get("peerport").toString() + "," + snmpMap.get("peerport");
            }
            obj.put("devid", snmpMap.get("devid"));
            obj.put("peerid", snmpMap.get("peerid"));
            obj.put("devip", snmpMap.get("devip"));
            obj.put("peerip", snmpMap.get("peerip"));
            obj.put("showdevip", snmpMap.get("showdevip"));
            obj.put("showpeerip", snmpMap.get("showpeerip"));
            obj.put("devname", snmpMap.get("devname"));
            obj.put("peername", snmpMap.get("peername"));
            obj.put("devport", devPort);
            obj.put("peerport", peerPort);

            map.put(devid + UNDERLINE + peerid, obj);
            map.put(peerid + UNDERLINE + devid, obj);
        }
        return map;
    }

    // link.getDevId(), link.getDevPort(), link.getPeerId(), link.getPeerPort()
    private String existsSnmpPortRel(List<SnmpPortRel> snmpPortRelList, PhysTopoLinks link) {
        Integer devId = link.getDevId();
        String devPort = link.getDevPort();
        Integer peerId = link.getPeerId();
        String peerPort = link.getPeerPort();
        // @Param("devId") Integer devId, @Param("devPort") String devPort, @Param("peerId") Integer peerId,@Param("peerPort") String peerPort

        //  dev_id = #{devId} and dev_inter_id = #{devPort} and to_dev_id = #{peerId} and to_dev_inter_id = #{peerPort}
        String result = null;
        for (SnmpPortRel portRel : snmpPortRelList) {

            boolean b = Objects.equals(devId, portRel.getDevId()) &&
                    StringUtils.equals(devPort, String.valueOf(portRel.getDevInterId())) &&
                    Objects.equals(peerId, portRel.getToDevId()) &&
                    StringUtils.equals(peerPort, String.valueOf(portRel.getToDevInterId()));
            if (b) {
                result = "1";
                break;
            }
        }
        return result;
    }


    /***
     * （1）在最新上报的邻居关系数据理里，只要有任意一端的邻居关系数据变成不存在，就认为这条网络邻居断开，连线变红且标记红叉。
     * 只要有任意一端的邻居关系数据变成存在，就认为这条网络邻居恢复，连线恢复并去掉红叉
     */
    // link.getDevId(), link.getDevPort(), link.getPeerId(), link.getPeerPort()
    private String existsSnmpPortRel2(List<SnmpPortRel> snmpPortRelList, PhysTopoLinks link) {
        Integer devId = link.getDevId();
        String devPort = link.getDevPort();
        Integer peerId = link.getPeerId();
        String peerPort = link.getPeerPort();
        // @Param("devId") Integer devId, @Param("devPort") String devPort, @Param("peerId") Integer peerId,@Param("peerPort") String peerPort

        //  dev_id = #{devId} and dev_inter_id = #{devPort} and to_dev_id = #{peerId} and to_dev_inter_id = #{peerPort}
        String result = null;
        for (SnmpPortRel portRel : snmpPortRelList) {

            boolean b = (Objects.equals(devId, portRel.getDevId()) &&
                    StringUtils.equals(devPort, String.valueOf(portRel.getDevInterId()))) ||
                    (Objects.equals(peerId, portRel.getToDevId()) &&
                            StringUtils.equals(peerPort, String.valueOf(portRel.getToDevInterId())));
            if (b) {
                result = "1";
                break;
            }
        }
        return result;
    }

    private Integer existsPhysTopoLinks(List<PhysTopoLinks> physTopoLinks, PhysTopoLinks link) {
//        devip, peerip, devPortId, peerPortId, orgIds, creatorId
//        @Param("obj2") String obj2, @Param("obj4") String obj4, @Param("devPortId") String devPortId,@Param("peerPortId") String peerPortId
        String devIp = link.getDevIp();
        String peerIp = link.getPeerIp();
        String devPort = link.getDevPort();
        String peerPort = link.getPeerPort();
//        ((dev_ip = #{obj2} and peer_ip = #{obj4} and dev_port_id = #{devPortId} and peer_port_id = #{peerPortId})
//        or
//                (dev_ip = #{obj4} and peer_ip = #{obj2} and dev_port_id = #{peerPortId} and peer_port_id = #{devPortId}))

        int result = 0;
        for (PhysTopoLinks physTopoLink : physTopoLinks) {

            boolean b1 = StringUtils.equals(devIp, physTopoLink.getDevIp()) &&
                    StringUtils.equals(peerIp, physTopoLink.getPeerIp()) &&
                    StringUtils.equals(devPort, physTopoLink.getDevPortId()) &&
                    StringUtils.equals(peerPort, physTopoLink.getPeerPortId());

            boolean b2 = (StringUtils.equals(devIp, physTopoLink.getPeerIp()) &&
                    StringUtils.equals(peerIp, physTopoLink.getDevIp()) &&
                    StringUtils.equals(devPort, physTopoLink.getPeerPortId()) &&
                    StringUtils.equals(peerPort, physTopoLink.getDevPortId()));

            if (b1 || b2) {
                result = 1;
                break;
            }
        }

        return result;
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void getIndel(List<SnmpDevInfo> list, String topoId, User user) {
        //获取中继的两个ip参数
        List<PhysTopoLinks> links = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            List<PhysTopoLinks> l = physTopolinksDao.finLinkBydevIpOrPeerIp(list.get(i).getDevIp());
            if (l.size() > 0) {
                links.addAll(l);
            }
        }
        if (links.size() > 0) {
            //将有连接的中继添加到物理拓扑图连线表中
            physTopolinksDao.delete(links);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delByTopoId(String topoId) {
        physTopolinksDao.delByTopoId(topoId);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void saveOrUpdate(PhysTopoLinks link, Integer orgId, Integer userId) {
        link.setUpdateTime(new Date());
        if (link.getId() == null) {
            link.setCreateTime(new Date());
            List<PhysTopoLinks> list = new ArrayList<>();
            list.add(link);
            physTopolinksDao.save(list, orgId, userId);
//            // 添加成功 删除设备对应的所有拓扑图坐标
//            HashSet<Integer> deviceIds = new HashSet<>();
//            list.forEach(v -> {
//                deviceIds.add(v.getDevId());
//                deviceIds.add(v.getPeerId());
//            });
//            physTopolinksDao.delTopoCooByDevIds(deviceIds);

        } else {
            PhysTopoLinks physTopolink = physTopolinksDao.getDataById(link.getId());
            if (physTopolink != null) {
                physTopolinksDao.update(link);
            } else {
                List<PhysTopoLinks> list = new LinkedList<>();
                list.add(link);
                physTopolinksDao.save(list, orgId, userId);
//                // 添加成功 删除设备对应的所有拓扑图坐标
//                HashSet<Integer> deviceIds = new HashSet<>();
//                list.forEach(v -> {
//                    deviceIds.add(v.getDevId());
//                    deviceIds.add(v.getPeerId());
//                });
//                physTopolinksDao.delTopoCooByDevIds(deviceIds);

            }

        }
    }

    @Override
    public Map<String, Object> getPhysTopologyResult(String topId, Integer topoId, List<Integer> orgIds, Integer creatorId, boolean runDown, Integer runDownTopoId, Double width, Double height, Integer userId, Integer pathTopoCoorType) {
        if (StringUtils.equals(topId, STRING_INVALID)) {
            // 无效的数据
            return Collections.EMPTY_MAP;
        }
        Map<String, Object> map = new HashMap<>(12);

        // 拓扑图展示节点列表
        List<List<VNodesVo>> topoNodeList = new LinkedList<>();
        //获取物理topo对象信息
        long a = System.currentTimeMillis();
        List<VNodesVo> nodeList = physTopolinksDao.findTopoListByTopoId(topoId, orgIds, creatorId);
        logger.info("findTopoListByTopoId - 方法耗时：{}", System.currentTimeMillis() - a);
        if (!CollectionUtils.isEmpty(nodeList)) {
            topoNodeList.add(nodeList);
        }
        // 查询拓扑图-设备关联表信息
        a = System.currentTimeMillis();
        Map<String, List<PhysTopoTask>> physTopoTaskMap = queryPhysTopoTask();
        logger.info("queryPhysTopoTask =方法耗时：{}", System.currentTimeMillis() - a);
        // 获取关联子图
        a = System.currentTimeMillis();
        List<PhysTopology> childNodeList = physTopoDao.getPhysTopoChildByTopoId(topoId, runDownTopoId);
        List<Integer> allTopoId = childNodeList.stream().map(PhysTopology::getId).collect(Collectors.toList());
        logger.info("getPhysTopoChildByTopoId =方法耗时：{}", System.currentTimeMillis() - a);
        if (runDownTopoId != null) {
            allTopoId.add(runDownTopoId);
        }
        allTopoId.add(topoId);

        // 该物理拓扑图所有设备节点信息
        a = System.currentTimeMillis();
        Map<String, VNodesVo> nodeInfos = getPhysTopoNode(allTopoId, orgIds);
        logger.info("getPhysTopoNode =方法耗时：{}", System.currentTimeMillis() - a);

        // 封装参数，动态获取设备坐标
        PhysTopology physTopoById = physTopoDao.getPhysTopoById(topoId); //核心区拓扑图
        PhyTopoInfo phyTopoInfo = new PhyTopoInfo();
        // 封装子图参数
        List<List<Object>> subAreaNode = new LinkedList<>();
        Map<String, Device> nodeMap = new LinkedHashMap<>();
        List<VNodesVo> fatherDev = new LinkedList<>();
        long a1 = System.currentTimeMillis();
        // 下钻子图时，需要额外添加父图作为其子图
        if (runDown) {
            // 查询其父图
            PhysTopology physTopology = physTopoDao.getPhysTopoFatherByTopoId(runDownTopoId);
            // 获取该子图和父图有链接的设备
            fatherDev = deviceNode(topoId, orgIds, creatorId, topoNodeList, physTopoById, subAreaNode, nodeMap, physTopology, true, runDownTopoId, allTopoId);
        }

        logger.info("getPhysTopoFatherByTopoId 获取物理拓扑数据准备耗时：" + (System.currentTimeMillis() - a1));

        long a2 = System.currentTimeMillis();
        for (PhysTopology physTopology : childNodeList) {
            // 该子图的设备id
            List<PhysTopoTask> taskIds = physTopoTaskMap.getOrDefault(physTopology.getId() + "", Lists.newArrayList());
            List<VNodesVo> childList = new LinkedList<>();
            if (runDown) {
                // 获取该子图和父图有链接的设备
                // runDownTopoId，
                // 父图设备id
                List<Integer> devIds = physTopolinksDao.findFatherTopoListByTopoId1(runDownTopoId, physTopology.getId(), orgIds, creatorId);
                // 获取与该子图有连接的设备父图设备
                if (!ObjectUtils.isEmpty(devIds)) {
                    childList = physTopolinksDao.findFatherTopoListByTopoId2(topoId, physTopology.getId(), orgIds, devIds, creatorId);
                    if (CollectionUtils.isEmpty(childList)) {
                        childList = new LinkedList<>();
                    }
                    List<VNodesVo> fatherTopoListByTopoId3 = physTopolinksDao.findFatherTopoListByTopoId3(topoId, physTopology.getId(), orgIds, devIds, creatorId);
                    if (!CollectionUtils.isEmpty(fatherTopoListByTopoId3)) {
                        childList.addAll(fatherTopoListByTopoId3);
                    }
                    childList = childList.stream().distinct().collect(Collectors.toList());
                }
            } else {
                // 通过设备id拿到节点信息
                for (PhysTopoTask taskId : taskIds) {
                    VNodesVo stringMap = nodeInfos.get(taskId.getTaskId());
                    if (!ObjectUtils.isEmpty(stringMap)) {
                        childList.add(stringMap);
                    }
                }
            }

            // 添加到展示节点
            topoNodeList.add(childList);
            String childName = physTopology.getTopologyName();
            // 封装子图参数
            List<Object> child = new LinkedList<>();
            // 设备数量
            child.add(childList.size());
//            child.add(0);
            // 子图区域名称
            child.add(childName);
            subAreaNode.add(child);
            for (VNodesVo vNodesVo : childList) {
                // 获取子区设备ip
                String devName = vNodesVo.getName(); //设备名称
                Integer devId = vNodesVo.getDevId(); //设备id
                String aliases = vNodesVo.getAliases();
                // 优先展示别名
                String name = !ObjectUtils.isEmpty(aliases) ? aliases : ObjectUtils.isEmpty(vNodesVo.getName()) ? "--" : vNodesVo.getName();

                // 查询对端（核心区）设备id
                List<PhysTopologyNode> peerIds = querySnmpTaskByIp(runDown, topoId, devName, devId, allTopoId, orgIds);
//                // 查询对端（核心区）设备id
//                if (runDown) {
//                    // 下钻，查询对端（该子图）设备id
//                    peerIds = physTopoDao.snmptaskByIp1(devId, topoId, orgIds);
//                } else {
//                    peerIds = physTopoDao.snmptaskByIp(devName, devId, allTopoId, orgIds);
//                }

                Set<String> remoteNode = new LinkedHashSet<>();
                // 拼装对端节点 对端ip_核心区name
                for (PhysTopologyNode peerId : peerIds) {
                    String remoteName = peerId.getPeerId() + "_" + peerId.getTopologyName();
                    remoteNode.add(remoteName);
                }

                Device device = new Device();
                String nodeId = devId + "_" + childName;
                device.setNodeId(nodeId);
                device.setNodeName(name);
                device.setName(vNodesVo.getNodeId());
                device.setArea(childName);
                device.setAreaList(Sets.newHashSet(childName));
                if (device.getNodeId().equals("3_2")) {
                    System.out.println(1);
                }
                device.setRemoteNode(remoteNode);
                device.setType(vNodesVo.getType());
                device.setDevId(vNodesVo.getDevId());
                device.setTopoId(physTopology.getId());
                nodeMap.put(nodeId, device);

                vNodesVo.setName(childName);
            }
            // 放到上面的 for 循环里面
//            for (VNodesVo vNodesVo : childList) {
//                vNodesVo.setName(childName);
//            }
        }
        logger.info("childNodeList 获取物理拓扑-加载子图节点耗时：" + (System.currentTimeMillis() - a2));
        long a3 = System.currentTimeMillis();
        List<Map<String, Object>> maps1 = physTopoDao.snmptaskIp(null, null, topoId, orgIds);
        Map<String, List<Map<String, Object>>> maps2 = maps1.stream().collect(Collectors.groupingBy(
                v -> MapUtil.getStr(v, "devip", "-1") + MapUtil.getStr(v, "devname", "-1")
        ));
        // 连接关系
//        List<Map<String, String>> topoLink = physTopoDao.getTopoLink();
        logger.info("snmptaskIp 获取物理拓扑-核心区连线关系耗时：" + (System.currentTimeMillis() - a3));
        // 核心区设备node
        long a555 = System.currentTimeMillis();
        handleCoreAreaDeviceNode(orgIds, runDownTopoId, nodeList, fatherDev, maps2, physTopoById, nodeMap);
        logger.info("handleCoreAreaDeviceNode 获取物理拓扑-下钻耗时：" + (System.currentTimeMillis() - a555));
        //过滤掉只有本图连线的设备
        //先整理出所有被外部图连线的节点
        List<String> keySetList = new LinkedList<>();
        List<String> remoteKeyList = new LinkedList<>();
        Map<String, Integer> sizeMap = new LinkedHashMap<>();
        long a4 = System.currentTimeMillis();
        //初始化sizeMap
        for (PhysTopology physTopology : childNodeList) {
            sizeMap.put(physTopology.getTopologyName(), 0);
        }
        for (String key : nodeMap.keySet()) {
            keySetList.add(key);
            Device device = nodeMap.get(key);
            String[] keyArr = key.split("_");
            String topoName = keyArr[1];
            if (!sizeMap.containsKey(topoName)) {
                sizeMap.put(topoName, 0);
            }
            sizeMap.put(topoName, sizeMap.get(topoName) + 1);
            for (String remoteKey : device.getRemoteNode()) {
                String[] remoteArr = remoteKey.split("_");
                String remoteName = remoteArr[1];
                if (!remoteName.equals(topoName)) {
                    remoteKeyList.add(remoteKey);
                }
            }
        }
        //过滤掉没有连接外部，并且也没有被外部链接的设备
        for (String key : keySetList) {
            boolean external = false;
            Device device = nodeMap.get(key);
            String[] keyArr = key.split("_");
            String topoName = keyArr[1];
            for (String remoteKey : device.getRemoteNode()) {
                String[] remoteArr = remoteKey.split("_");
                String remoteName = remoteArr[1];
                if (!remoteName.equals(topoName)) {
                    external = true;
                    break;
                }
            }
            if (!external && !remoteKeyList.contains(key) && !topoName.equals(physTopoById.getTopologyName())) {
                sizeMap.put(topoName, sizeMap.get(topoName) - 1);
                nodeMap.remove(key);
            }
        }
        //过滤掉对端不在当前图的连线
        for (String key : keySetList) {
            Device device = nodeMap.get(key);
            if (device == null) {
                continue;
            }
            Set<String> remoteNodeList = new LinkedHashSet<>();
            if (device.getRemoteNode() != null) {
                for (String s : device.getRemoteNode()) {
                    if (nodeMap.containsKey(s)) {
                        remoteNodeList.add(s);
                    }
                }
            }
            device.setRemoteNode(remoteNodeList);
        }
        List<List<Object>> subNewAreaNode = new LinkedList<>();
        for (String s : sizeMap.keySet()) {
            List<Object> child = new LinkedList<>();
            // 设备数量
            child.add(sizeMap.get(s));
            // 子图区域名称
            child.add(s);
            if (!s.equals(physTopoById.getTopologyName())) {
                subNewAreaNode.add(child);
            }
        }
        phyTopoInfo.setNodeMap(nodeMap);
        phyTopoInfo.setSubAreaNode(subNewAreaNode);
        phyTopoInfo.setCenterArea(physTopoById.getTopologyName());
        logger.info("获取物理拓扑-加载核心区节点耗时：" + (System.currentTimeMillis() - a4));
        // 获取坐标信息
        // 之前的老版本算法
//        PhyTopo phyTopo = PhysicalTopGraphUtil.initPhysicalGraph(phyTopoInfo);
        // 新版本的写法（算法的调整）
        long a5 = System.currentTimeMillis();
        PhyTopo phyTopo = PhysicalTopGraphVersion2Util.initPhysicalGraph(phyTopoInfo);
        logger.info("获取物理拓扑-坐标算法耗时：" + (System.currentTimeMillis() - a5));
        // 封装参数
        // 子图节点数据
        List<VRegionsVo> groupList = new LinkedList<>();
        // 父图节点数据
        List<VNodesVo> dataList = new LinkedList<>();
        Map<String, Device> nodeMap1 = phyTopo.getNodeMap();
        long a6 = System.currentTimeMillis();
        // 封装节点坐标
//        groupList = setPhyCoo(topId, topoId, groupList, dataList, centerArea, areaBoundary, devNodes, orgIds,userId,pathTopoCoorType);
        groupList = setPhyCoo(topId, topoId, groupList, dataList, phyTopo.getCenterArea(), phyTopo.getAreaBoundary(), nodeMap1.entrySet(), orgIds, userId, width, height, 1);
        logger.info("setPhyCoo 获取物理拓扑-历史坐标查询耗时 -----：" + (System.currentTimeMillis() - a6));
        if (!CollectionUtils.isEmpty(dataList)) {
            dataList = dataList.stream()
                    .collect(Collectors.toMap(VNodesVo::getId, v -> v, (v1, v2) -> v1))
                    .values()
                    .stream()
                    .collect(Collectors.toList());
        }
        if (!CollectionUtils.isEmpty(groupList)) {
            groupList = groupList.stream()
                    .collect(Collectors.toMap(VRegionsVo::getId, v -> v, (v1, v2) -> v1))
                    .values()
                    .stream()
                    .collect(Collectors.toList());
        }
        logger.info("setPhyCoo 获取物理拓扑-历史坐标查询耗时-----：" + (System.currentTimeMillis() - a6));
        long a7 = System.currentTimeMillis();
//        String cacheKey = CacheKeyGenerator.generateFaultListKey("getPhysTopologyResult", "getAllPorts", null);//缓存key值
//        Map<String, String> portMap = (Map<String, String>) redisUtil.getCompressed(cacheKey);//映射缓存数据
//        if (CollectionUtils.isEmpty(portMap)) {
//            List<VLinkRouteVo> allPorts = physTopolinksDao.getAllPorts();
//            Map<String, String> dbPortMap = allPorts.stream()
//                    .collect(Collectors.toMap(
//                            VLinkRouteVo::getDevPortId,
//                            vo -> Optional.ofNullable(vo.getBandwidth()).orElse("0"),
//                            (oldValue, newValue) -> oldValue
//                    ));
//            portMap = dbPortMap;
//        }
        /*List<VLinkRouteVo> allPorts = physTopolinksDao.getAllPorts();
        Map<String, String> portMap = allPorts.stream()
                .collect(Collectors.toMap(
                        VLinkRouteVo::getDevPortId,
                        vo -> Optional.ofNullable(vo.getBandwidth()).orElse("0"),
                        (oldValue, newValue) -> oldValue
                ));*/
        //获取物理topo的线路信息

        a7 = System.currentTimeMillis();
        //获取物理topo的线路信息
        List<VLinkRouteVo> childrenLink = physTopolinksDao.findTopoLinksListByTopoId(allTopoId, orgIds, creatorId);
        // 封装连线参数
        List<VLinkRouteVo> dealChildrenLink = new LinkedList<>();
        for (VLinkRouteVo vLinkRouteVo : childrenLink) {
            String source = null; // 连线源头
            String target = null; // 连线目标
            List<String> targets = null;
            String targetName = vLinkRouteVo.getTargetName() == null ? " --" : vLinkRouteVo.getTargetName();
            String sourceName = vLinkRouteVo.getSourceName() == null ? " --" : vLinkRouteVo.getSourceName();
            String linkId = vLinkRouteVo.getId(); // 连线id
            String sourceIp = vLinkRouteVo.getSourceIp(); // 本端 IP
            String targetIp = vLinkRouteVo.getTargetIp(); // 对端 IP
            Integer devType = vLinkRouteVo.getDevType();
            String devId = vLinkRouteVo.getSource(); // 本端设备id
            String peerId = vLinkRouteVo.getTarget(); // 对端设备id
            String devPortId = vLinkRouteVo.getDevPortId(); // 本端端口id
            String peerPortId = vLinkRouteVo.getPeerPortId(); // 对端端口id
            Integer disableState = vLinkRouteVo.getDisableState(); // 是否删除（用于前端在线上标红叉）
            Integer manualState = vLinkRouteVo.getManualState(); // 标识线路是否手动添加（0：不是，1：是）
            // 遍历展示设备，筛选设备关联线路，进行唯一id拼接，再去重
            for (Device device : nodeMap.values()) {
                if (!(device.getDevId() + "").contains(devId) && !(device.getDevId() + "").contains(peerId)) {
                    continue;
                }
                if (device.getName().equals(sourceIp)) {
                    // 核心区为本端
                    if (peerId != null && Objects.equals(device.getDevId() + "", devId)) {
                        source = device.getDevId() + "_" + device.getArea();
                        // 新版本的写法
//                        source = device.getDevId() + "_" + StringUtils.join(Lists.newArrayList(device.getAreaList(), ","));
                        // 查询对端 name
                        targets = nodeMap1.values().stream()
                                .filter(value -> (value.getDevId() + "").equals(peerId))
                                .map(Device::getNodeId)
                                .collect(Collectors.toList());
                        for (String target1 : targets) {
                            VLinkRouteVo vLinkRouteVo1 = new VLinkRouteVo();
                            vLinkRouteVo1.setSource(source);
                            vLinkRouteVo1.setSourceName(sourceName);
                            vLinkRouteVo1.setTarget(target1);
                            vLinkRouteVo1.setTargetName(targetName);
                            vLinkRouteVo1.setDevType(devType);
                            vLinkRouteVo1.setId(linkId);
                            vLinkRouteVo1.setSourceIp(sourceIp);
                            vLinkRouteVo1.setTargetIp(targetIp);
                            vLinkRouteVo1.setDevPortId(devPortId);
                            vLinkRouteVo1.setPeerPortId(peerPortId);
                            vLinkRouteVo1.setDisableState(disableState);
                            vLinkRouteVo1.setManualState(manualState);
                            dealChildrenLink.add(vLinkRouteVo1);
                        }
                    }
                } else if (device.getName().equals(targetIp)) {
                    // 子区为本端
                    if (devId != null && Objects.equals(device.getDevId() + "", devId)) {
                        target = device.getDevId() + "_" + device.getArea();
                        // 新版本的写法
//                        target = device.getDevId() + "_" + StringUtils.join(Lists.newArrayList(device.getAreaList(), ","));
                        // 查询对端 name
                        List<String> sources = nodeMap1.values().stream()
                                .filter(value -> (value.getDevId() + "").equals(sourceIp))
                                .map(Device::getNodeId)
                                .collect(Collectors.toList());
                        for (String source1 : sources) {
                            VLinkRouteVo vLinkRouteVo1 = new VLinkRouteVo();
                            vLinkRouteVo1.setSource(source1);
                            vLinkRouteVo1.setSourceName(sourceName);
                            vLinkRouteVo1.setTarget(target);
                            vLinkRouteVo1.setTargetName(targetName);
                            vLinkRouteVo1.setDevType(devType);
                            vLinkRouteVo1.setId(linkId);
                            vLinkRouteVo1.setSourceIp(sourceIp);
                            vLinkRouteVo1.setTargetIp(targetIp);
                            vLinkRouteVo1.setDevPortId(devPortId);
                            vLinkRouteVo1.setPeerPortId(peerPortId);
                            vLinkRouteVo1.setDisableState(disableState);
                            vLinkRouteVo1.setManualState(manualState);
                            dealChildrenLink.add(vLinkRouteVo1);
                        }
                    }
                }
            }
        }
        // 过滤，只保留和父图设备相关的连线
//        List<VLinkRouteVo> objects = dealChildrenLink.stream()
//                .filter(vLinkRouteVo -> dataList.stream()
//                        .anyMatch(vNodesVo -> vLinkRouteVo.getSource().equals(vNodesVo.getId())
//                                || vLinkRouteVo.getTarget().equals(vNodesVo.getId())))
//                .collect(Collectors.toList());
        logger.info("findTopoLinksListByTopoId 获取物理拓扑-查询线路信息耗时：" + (System.currentTimeMillis() - a7));
        List<VLinkRouteVo> objects = Lists.newArrayList();
        if (!CollectionUtils.isEmpty(dealChildrenLink)) {
            objects.addAll(dealChildrenLink);
        }
//        List<String> keyList = new ArrayList<>();
//        for (VLinkRouteVo vLinkRouteVo : dealChildrenLink) {
        // 这里注释掉去重的代码逻辑，是为了解决BUG：24517 【v4.6.0】【拓扑管理-物理拓扑】主图与子图之间设备有多条线路，界面只呈现了一条线路
//            String key = vLinkRouteVo.getSourceIp() + vLinkRouteVo.getTargetIp();
//            if (keyList.contains(key)) {
//                continue;
//            }
//            keyList.add(key);
//            objects.add(vLinkRouteVo);
//        }

        // 筛选出子图内部连线
        for (VLinkRouteVo vLinkRouteVo : dealChildrenLink) {
            String source = vLinkRouteVo.getSource();
            String sourceSubstring = source.substring(source.indexOf("_") + 2);
            String target = vLinkRouteVo.getTarget();
            String targetSubstring = target.substring(target.indexOf("_") + 2);
            if (sourceSubstring.equals(targetSubstring)) {
                // 在同一区域
                objects.add(vLinkRouteVo);
            }
        }
        // 去重
        List<VLinkRouteVo> finalChildrenLink = objects.stream().distinct().collect(Collectors.toList());

        a7 = System.currentTimeMillis();
        String cacheKey = CacheKeyGenerator.generateFaultListKey("getPhysTopologyResult", "getAllPorts", null);//缓存key值
        Object  redisData = redisUtil.getCompressed(cacheKey);
        Map<String, String> portMap = ObjectConvertToVarietyUtil.toMap(redisData,String.class);//映射缓存数据
        if (CollectionUtils.isEmpty(portMap)) {
            Set<String> ids = new HashSet<>();
            finalChildrenLink.forEach(vLinkRouteVo -> {
                String devPortId = vLinkRouteVo.getDevPortId();
                String peerPortId = vLinkRouteVo.getPeerPortId();
                if (StringUtils.isNotBlank(devPortId)) {
                    ids.add(devPortId);
                }
                if (StringUtils.isNotBlank(devPortId)) {
                    ids.add(peerPortId);
                }
            });
            if(!CollectionUtils.isEmpty(ids)){
                String idStr = StringUtils.join(ids, ",");
                List<Map<String, Object>> allPorts = physTopolinksDao.getAllPortsByIds(idStr);
                Map<String, String> dbPortMap = allPorts.stream()
                        .collect(Collectors.toMap(data->
                                        MapUtil.getStr(data , "devPortId" , "-1"),
                                vo -> MapUtil.getStr(vo , "bandwidth" , "0"),
                                (oldValue, newValue) -> oldValue
                        ));
                portMap = dbPortMap;
            }

        }
        a7 = System.currentTimeMillis();

        logger.info("getAllPortsByIds --获取物理拓扑-查询线路信息耗时：" + (System.currentTimeMillis() - a7));
        // 加载线路信息,查询流量数据
        finalChildrenLink = loadLineData(finalChildrenLink, portMap);

        logger.info("loadLineData 获取物理拓扑-查询线路信息耗时：" + (System.currentTimeMillis() - a7));

        a7 = System.currentTimeMillis();
        // 相同节点对多条线路位置分配
        Map<String, List<VLinkRouteVo>> map1 = new LinkedHashMap<>();
        List<VLinkRouteVo> objects1 = null;
        for (VLinkRouteVo vLinkRouteVo : finalChildrenLink) {
            String source1 = vLinkRouteVo.getSource();
            String target1 = vLinkRouteVo.getTarget();
            if (map1.containsKey(source1 + target1)) {
                objects1 = map1.get(source1 + target1);
            } else if (map1.containsKey(target1 + source1)) {
                objects1 = map1.get(target1 + source1);
            } else {
                objects1 = new ArrayList<>();
            }
            objects1.add(vLinkRouteVo);

            if (map1.containsKey(source1 + target1)) {
                map1.put(source1 + target1, objects1);
            } else if (map1.containsKey(target1 + source1)) {
                map1.put(target1 + source1, objects1);
            } else {
                map1.put(source1 + target1, objects1);
            }
        }

        for (Map.Entry<String, List<VLinkRouteVo>> stringListEntry : map1.entrySet()) {
            String key = stringListEntry.getKey();
            int n = map1.get(key).size();
            int j = 0 - (n / 2) - 1;
            for (VLinkRouteVo vLinkRouteVo : map1.get(key)) {
                j = j + 1;
                vLinkRouteVo.setSameFlag(j);
            }
        }

        // 组装子图告警数量
        setChildAlarmCount(groupList, finalChildrenLink);

        // 节点颜色
        List<String> degradationNode = new LinkedList<>(); //劣化节点
        List<String> breakNode = new LinkedList<>(); //中断节点
        for (VLinkRouteVo vLinkRouteVo : finalChildrenLink) {
            String linkId = vLinkRouteVo.getId();
            String sourceIp = vLinkRouteVo.getSourceIp();
            String targetIp = vLinkRouteVo.getTargetIp();
            String source = vLinkRouteVo.getSource();
            String devId = source.substring(0, source.indexOf("_"));
            String target = vLinkRouteVo.getTarget();
            String peerId = target.substring(0, target.indexOf("_"));
            Integer devType = vLinkRouteVo.getDevType();
            Integer routeId = vLinkRouteVo.getRouteId();
            String routeType = vLinkRouteVo.getRouteType();
            if (!ObjectUtils.isEmpty(devType)) {
                if (devType == 0) {
                    //中断
                    breakNode = getNode(breakNode, sourceIp, targetIp, source, target, routeId, routeType, devId, peerId);
                } else if (devType == 1) {
                    //劣化
                    degradationNode = getNode(degradationNode, sourceIp, targetIp, source, target, routeId, routeType, devId, peerId);
                }
            }
        }
        // 子图框颜色
        groupList = setDevColor(groupList, dataList, degradationNode, breakNode);

        logger.info("setDevColor 获取物理拓扑-查询线路信息耗时：" + (System.currentTimeMillis() - a7));

//        long e = System.currentTimeMillis();
//        logger.info("获取物理拓扑数据准备耗时：" + (a1 - a));
//        logger.info("获取物理拓扑-加载子图节点耗时：" + (a2 - a1));
//        logger.info("获取物理拓扑-核心区连线关系耗时：" + (a3 - a2));
//        logger.info("获取物理拓扑-加载核心区节点耗时：" + (a4 - a3));
//        logger.info("获取物理拓扑-坐标算法耗时：" + (a5 - a4));
//        logger.info("获取物理拓扑-历史坐标查询耗时：" + (a6 - a5));
//        logger.info("获取物理拓扑-查询线路信息耗时：" + (a7 - a6));
//        logger.info("获取物理拓扑-总耗时：" + (e - a));

        // 处理IP显示问题，直接替换成 showDeviceIp
        Map<Integer, String> deviceShowIpDataMap = new LinkedHashMap<>();
        topoNodeList.forEach(vNodesVos -> {
            vNodesVos.forEach(vNodesVo -> {
                deviceShowIpDataMap.put(vNodesVo.getDevId(), vNodesVo.getShowNodeIp());
            });
        });

        PathtopoLabelShortConfig labelShortConfig = queryPhytopoLabelShortConfig();
        // 名称简写
        dataList.forEach(vNodesVo -> {
            vNodesVo.setValue(deviceShowIpDataMap.getOrDefault(vNodesVo.getDevId(), vNodesVo.getValue()));
//            vNodesVo.setDevName(vNodesVo.getDevNameText());
//            vNodesVo.setAliases(vNodesVo.getAliasesText());
            vNodesVo.aliasesTextShort(labelShortConfig);
        });
        groupList.forEach(vRegionsVo -> {
            List<VNodesVo> nodeList1 = vRegionsVo.getNodeList();
            if (!CollectionUtils.isEmpty(nodeList1)) {
                nodeList1.forEach(vNodesVo -> {
                    vNodesVo.setValue(deviceShowIpDataMap.getOrDefault(vNodesVo.getDevId(), vNodesVo.getValue()));
//                    vNodesVo.setDevName(vNodesVo.getDevNameText());
//                    vNodesVo.setAliases(vNodesVo.getAliasesText());
                    vNodesVo.aliasesTextShort(labelShortConfig);
                });
            }
        });

        // 名称简写
//        dataList.forEach(vNodesVo -> {
//            vNodesVo.setValue(deviceShowIpDataMap.getOrDefault(vNodesVo.getDevId(), vNodesVo.getValue()));
//            vNodesVo.setDevName(vNodesVo.getDevNameText());
//            vNodesVo.setAliases(vNodesVo.getAliasesText());
//        });
//        groupList.forEach(vRegionsVo -> {
//            List<VNodesVo> nodeList1 = vRegionsVo.getNodeList();
//            if (!CollectionUtils.isEmpty(nodeList1)) {
//                nodeList1.forEach(vNodesVo -> {
//                    vNodesVo.setValue(deviceShowIpDataMap.getOrDefault(vNodesVo.getDevId(), vNodesVo.getValue()));
//                    vNodesVo.setDevName(vNodesVo.getDevNameText());
//                    vNodesVo.setAliases(vNodesVo.getAliasesText());
//                });
//            }
//        });
        map.put("groupeList", groupList.stream().distinct().collect(Collectors.toList()));
        map.put("dataList", dataList.stream().distinct().collect(Collectors.toList()));
        map.put("childrenLink", finalChildrenLink.stream().distinct().collect(Collectors.toList()));
        //算出xy的最小最大值
        Double minLocX = null;
        Double maxLocX = null;
        Double minLocY = null;
        Double maxLocY = null;
        //计算节点的
        for (VNodesVo vNodesVo : dataList) {
            if (minLocX == null || minLocX > vNodesVo.getLocX()) {
                minLocX = vNodesVo.getLocX();
            }
            if (maxLocX == null || maxLocX < vNodesVo.getLocX()) {
                maxLocX = vNodesVo.getLocX();
            }
            if (minLocY == null || minLocY > vNodesVo.getLocY()) {
                minLocY = vNodesVo.getLocY();
            }
            if (maxLocY == null || maxLocY < vNodesVo.getLocY()) {
                maxLocY = vNodesVo.getLocY();
            }
        }
        //子图
        for (VRegionsVo vRegionsVo : groupList) {
            if (minLocX == null || minLocX > vRegionsVo.getLocX()) {
                minLocX = vRegionsVo.getLocX();
            }
            if (maxLocX == null || maxLocX < vRegionsVo.getLocX()) {
                maxLocX = vRegionsVo.getLocX();
            }
            if (minLocY == null || minLocY > vRegionsVo.getLocY()) {
                minLocY = vRegionsVo.getLocY();
            }
            if (maxLocY == null || maxLocY < vRegionsVo.getLocY()) {
                maxLocY = vRegionsVo.getLocY();
            }
        }
        if (width != null && height != null) {
//            handlePathTopologyLocXLocYMinMax(width, height, maxLocX, maxLocY, minLocX, minLocY);
            PathTopologyCoordinate oldCoor = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(topoId, userId, pathTopoCoorType);
            PathTopologyLocXLocYMinMax coor = new PathTopologyLocXLocYMinMax();
            if (oldCoor == null) {
                // 一般情况下不可能同时为空，除非 没有设备节点的情况下
                if (maxLocX != null && maxLocX != null && maxLocY != null && minLocY != null) {
                    coor = handlePathTopologyLocXLocYMinMax(width, height, maxLocX, maxLocY, minLocX, minLocY);
                }
            } else {
                coor.setZoomXMultiple(oldCoor.getZoomXMultiple());
                coor.setZoomYMultiple(oldCoor.getZoomYMultiple());
                coor.setDefaultLocX(oldCoor.getCoordinateX());
                coor.setDefaultLocY(oldCoor.getCoordinateY());
            }
            map.put("coor", coor);
        }
        if (null != physTopoById.getBackgroundImage()) {
            map.put("backgroundImage", physTopoById.getBackgroundImage());
        } else {
            BackgroundImage defaultBackgroundImage = physTopolinksDao.getDefaultBackgroundImage();
            if (null != defaultBackgroundImage) {
                map.put("backgroundImage", defaultBackgroundImage.getImage());
            }
        }
        return map;
    }

    private Map<String, VNodesVo> getPhysTopoNode(List<Integer> allTopoId, List<Integer> orgIds) {
        List<VNodesVo> physTopoNodeInfo = physTopoDao.getPhysTopoNode(allTopoId, orgIds);
        if (!CollectionUtils.isEmpty(physTopoNodeInfo)) {
            Map<String, VNodesVo> nodesVoMap = new LinkedHashMap<>();
            // 查询所有链路信息
            physTopoNodeInfo.forEach(vNodesVo -> {
                nodesVoMap.put(String.valueOf(vNodesVo.getDevId()), vNodesVo);
            });
            return nodesVoMap;
        }
        return Collections.EMPTY_MAP;

    }

    private Map<String, List<PhysTopoTask>> queryPhysTopoTask() {
        List<PhysTopoTask> physTopoTask1 = physTopoDao.getPhysTopoTask();
        if (!CollectionUtils.isEmpty(physTopoTask1)) {
            return physTopoTask1.stream().collect(Collectors.groupingBy(v -> String.valueOf(v.getTopoId())));
        }
        return Collections.EMPTY_MAP;
    }

    private void handleCoreAreaDeviceNode(List<Integer> orgIds, Integer runDownTopoId, List<VNodesVo> nodeList, List<VNodesVo> fatherDev, Map<String, List<Map<String, Object>>> maps2, PhysTopology physTopoById, Map<String, Device> nodeMap) {
        long a1 = System.currentTimeMillis();
        List<Map<String, String>> topoLink = physTopoDao.getTopoLink();
        // 1. 批量预查询：提前获取所有需要的对端设备信息
        Set<Integer> devIds = nodeList.stream().map(VNodesVo::getDevId).collect(Collectors.toSet());
        // 批量查询对端设备信息（减少数据库查询次数）
        Map<Integer, List<Map<String, Object>>> runDownMapBatch = new LinkedHashMap<>();
        if (runDownTopoId != null) {
            List<Map<String, Object>> snmptaskIp1BatchTask = physTopoDao.snmptaskIp1BatchTask(runDownTopoId);
            if (!CollectionUtils.isEmpty(snmptaskIp1BatchTask)) {
                List<Map<String, Object>> snmptaskIp1BatchLink = physTopoDao.snmptaskIp1BatchLink(orgIds);
                if (!CollectionUtils.isEmpty(snmptaskIp1BatchLink)) {
                    snmptaskIp1BatchLink.stream().filter(link -> devIds.contains(Integer.parseInt(String.valueOf(link.get("devid")))) || devIds.contains(Integer.parseInt(String.valueOf(link.get("peerid")))))
                            .forEach(link_ -> {
                                Integer peerid = Integer.parseInt(String.valueOf(link_.get("peerid")));
                                if (!devIds.contains(peerid)) {
                                    peerid = Integer.parseInt(String.valueOf(link_.get("devid")));
                                }
                                Integer finalPeerid = peerid;
                                List<Map<String, Object>> collect = snmptaskIp1BatchTask.stream()
                                        .filter(task -> finalPeerid.equals(Integer.parseInt(String.valueOf(task.get("peerid")))))
                                        .collect(Collectors.toList());
                                if (!CollectionUtils.isEmpty(collect)) {
                                    if (runDownMapBatch.containsKey(peerid)) {
                                        runDownMapBatch.get(peerid).addAll(collect);
                                    } else {
                                        runDownMapBatch.put(peerid, collect);
                                    }
                                }
                            });
                }
            }
        }

        // 2. 预构建连接关系索引
        Map<String, Boolean> connectionIndex = new LinkedHashMap<>();
        for (Map<String, String> stringMap : topoLink) {
            String devid = String.valueOf(stringMap.get("devid"));
            String peerId = String.valueOf(stringMap.get("peerid"));
            connectionIndex.put(devid + "_" + peerId, true);
            connectionIndex.put(peerId + "_" + devid, true);
        }

        // 3. 预构建设备ID到节点的映射，用于快速查找
        Map<Integer, VNodesVo> nodeMapById = nodeList.stream().collect(Collectors.toMap(VNodesVo::getDevId, Function.identity()));

        Map<Integer, VNodesVo> fatherDevMap = fatherDev.stream().collect(Collectors.toMap(VNodesVo::getDevId, Function.identity()));

        // 4. 为每个设备预计算对端节点
        Map<Integer, Set<String>> deviceRemoteNodes = new LinkedHashMap<>();

        // 批量处理连接关系
        for (Integer devId : devIds) {
            Set<String> remoteNode = new HashSet<>();
            // 处理从maps2获取的对端信息
            VNodesVo currentNode = nodeMapById.get(devId);
            List<Map<String, Object>> maps3 = maps2.get(currentNode.getNodeId() + currentNode.getName());
            if (!ObjectUtils.isEmpty(maps3)) {
                for (Map<String, Object> stringMap : maps3) {
                    String remoteName = stringMap.get("peerid") + "_" + stringMap.get("childname");
                    remoteNode.add(remoteName);
                }
            }
            // 处理批量查询的对端信息
            List<Map<String, Object>> runDownMap = runDownMapBatch.get(devId);
            if (!ObjectUtils.isEmpty(runDownMap)) {
                for (Map<String, Object> stringMap : runDownMap) {
                    String remoteName = stringMap.get("peerid") + "_" + stringMap.get("childname");
                    remoteNode.add(remoteName);
                }
            }

            deviceRemoteNodes.put(devId, remoteNode);
        }
        long a4 = System.currentTimeMillis();
        // 5. 批量添加连接关系
        Map<Integer, Set<Integer>> devConnections = new LinkedHashMap<>();
        for (Map<String, String> link : topoLink) {
            Integer devId = Integer.valueOf(String.valueOf(link.get("devid")));
            Integer peerId = Integer.valueOf(String.valueOf(link.get("peerid")));

            devConnections.computeIfAbsent(devId, k -> new HashSet<>()).add(peerId);
            devConnections.computeIfAbsent(peerId, k -> new HashSet<>()).add(devId);
        }
        // 优化处理逻辑
        String topologyName = physTopoById.getTopologyName();
        for (Integer devId : devIds) {
            Set<String> remoteNode = deviceRemoteNodes.get(devId);
            Set<Integer> connections = devConnections.get(devId);

            if (connections != null) {
                // 一次性处理所有连接
                for (Integer peerId : connections) {
                    if (devId.equals(peerId)) {
                        continue;
                    }

                    if (devIds.contains(peerId)) {
                        // 本区域连接
                        remoteNode.add(peerId + "_" + topologyName);
                    } else if (fatherDevMap.containsKey(peerId)) {
                        // 父图连接
                        VNodesVo peerNode = fatherDevMap.get(peerId);
                        remoteNode.add(peerId + "_" + peerNode.getName());
                    }
                }
            }
        }
//        for (Integer devId : devIds) {
//            Set<String> remoteNode = deviceRemoteNodes.get(devId);
//            // 处理本区域节点连接
//            for (Integer peerId : devIds) {
//                if (!devId.equals(peerId) && (connectionIndex.containsKey(devId + "_" + peerId) || connectionIndex.containsKey(peerId + "_" + devId))) {
//                    String remoteName = peerId + "_" + physTopoById.getTopologyName();
//                    remoteNode.add(remoteName);
//                }
//            }
//
//            // 处理父图设备连接
//            for (Integer peerId : fatherDevMap.keySet()) {
//                if (!devId.equals(peerId) && (connectionIndex.containsKey(devId + "_" + peerId) || connectionIndex.containsKey(peerId + "_" + devId))) {
//                    VNodesVo peerNode = fatherDevMap.get(peerId);
//                    String remoteName = peerId + "_" + peerNode.getName();
//                    remoteNode.add(remoteName);
//                }
//            }
//        }
        long a3 = System.currentTimeMillis();
        logger.info("3333获取物理拓扑-核心区连线关系耗时====：" + (a4 - a3));
        // 6. 最终组装设备信息
        for (VNodesVo vNodesVo : nodeList) {
            Integer devId = vNodesVo.getDevId();
            String aliases = vNodesVo.getAliases();
            String name = !ObjectUtils.isEmpty(aliases) ? aliases :
                    ObjectUtils.isEmpty(vNodesVo.getName()) ? "--" : vNodesVo.getName();
            String nodeId = devId + "_" + physTopoById.getTopologyName();

            Device device = new Device();
            device.setNodeId(nodeId);
            device.setNodeName(name);
            device.setAliases(aliases);
            device.setName(vNodesVo.getNodeId());
            device.setArea(physTopoById.getTopologyName());
            device.setAreaList(Sets.newHashSet(physTopoById.getTopologyName()));
            device.setAreaId(physTopoById.getId());
            device.setRemoteNode(deviceRemoteNodes.get(devId));
            device.setType(vNodesVo.getType());
            device.setDevId(Integer.parseInt(vNodesVo.getId()));
            nodeMap.put(nodeId, device);
        }
        long a2 = System.currentTimeMillis();
        logger.info("2222获取物理拓扑-核心区连线关系耗时====：" + (a3 - a2));
        logger.info("获取物理拓扑-核心区连线关系耗时====：" + (a2 - a1));
    }



    private PathtopoLabelShortConfig queryPhytopoLabelShortConfig() {

        DataTable phytopoLabelShortConfig = dataTableQueryDao.findDataByKey("phytopoLabelShortConfig");
        if (Objects.isNull(phytopoLabelShortConfig)) {
            return PathtopoLabelShortConfig.defaultConfig();
        }
        PathtopoLabelShortConfig labelShortConfig = null;
        try {
            labelShortConfig = JsonUtils.json2pojo(phytopoLabelShortConfig.getValue(), PathtopoLabelShortConfig.class);
        } catch (Exception e) {
            logger.error("查询配置信息失败, error = >", e);
            labelShortConfig = PathtopoLabelShortConfig.defaultConfig();
        }
        return labelShortConfig;
    }


    private PathTopologyLocXLocYMinMax handlePathTopologyLocXLocYMinMax(Double width, Double height, Double maxLocX, Double maxLocY, Double minLocX, Double minLocY) {
        long aa = System.currentTimeMillis();
        //设置放大缩小比例
        double zoomMaxMultiple = 1.5d;
        double zoomMinMultiple = 1.5d;
        double graphWidth = maxLocX - minLocX;
        double graphHeight = maxLocY - minLocY;
        double xMultiple = width / graphWidth;
        double yMultiple = height / graphHeight;
        double multiple = Math.min(xMultiple, yMultiple);
        List<SysDataTable> sysDataTables = physTopoDao.findSysDataTableByKey("physTopoScaleScaleCoordinates");
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            for (SysDataTable sysDataTable : sysDataTables) {
                if (("zoomMaxMultiple").equals(sysDataTable.getLable())) {
                    zoomMaxMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("zoomMinMultiple").equals(sysDataTable.getLable())) {
                    zoomMinMultiple = Double.parseDouble(sysDataTable.getValue());
                }
            }
        }
        if (multiple > zoomMaxMultiple) {
            multiple = zoomMaxMultiple;
        }
        if (multiple < zoomMinMultiple) {
            multiple = zoomMinMultiple;
        }
        //开始计算位置
        //从左上的坐标开始，计算x位置
        double moveX = (-(minLocX) + 50);
        double moveY = (-(minLocY) + 50);
        return new PathTopologyLocXLocYMinMax(multiple, multiple, moveX, moveY);
    }

    /*private List<VRegionsVo> setPhyCoo(String topId, Integer topoId, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Map<String, List<Double>> areaBoundary, Set<Map.Entry<String, Device>> devNodes, List<Integer> orgIds,Integer userId,Integer pathTopoCoorType) {
        List<PhyTopoCoordinate> phyTopoCoordinates = new ArrayList<>();
        int flag = 0;
        PathTopologyCoordinateQuery query = new PathTopologyCoordinateQuery();
        query.setUserId(userId);
        query.setPathTopologyId(topoId);
        query.setPathTopoCoorType(pathTopoCoorType);
        List<PathTopologyCoordinate> coordinates = physTopolinksDao.queryPathTopologyCoordinates(query);
        Map<String, PathTopologyCoordinate> coordinateMap = new HashMap<>(12);
        for (PathTopologyCoordinate phyTopoCoordinate : coordinates) {
            coordinateMap.put(topoId+ "_" + phyTopoCoordinate.getNodeId(),phyTopoCoordinate);
        }
        Double nodeRouteZoomXMultiple = 100d;
        Double nodeRouteZoomYMultiple = 100d;
        List<SysDataTable> sysDataTables = physTopolinksDao.findSysDataTableByKey("phyNodeRouteZoomMultiple");
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            for (SysDataTable sysDataTable : sysDataTables) {
                if (("phyNodeRouteZoomXMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomXMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("phyNodeRouteZoomYMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomYMultiple = Double.parseDouble(sysDataTable.getValue());
                }
            }
        }
        Set<String> areaNameList = areaBoundary.keypSet();
        try {
            for (Map.Entry<String, List<Double>> areaInfo : areaBoundary.entrySet()) {
                if (ObjectUtils.isEmpty(coordinates)) {
                    // 历史坐标为空，通过算法重新设置坐标信息
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple);
                } else {
                    flag = 1;
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple);
                    Boolean refresh = setCoordinateByHis(topId, areaNameList, groupList, dataList, centerArea, devNodes, areaInfo, coordinateMap, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple);
                    if (!refresh) {
                        // 子图存在新设备需要展示，刷新坐标
                        flag = 2;
                        throw new RuntimeException();
                    }
                }
            }
        } catch (Exception e) {
        }
        // 保存坐标
        if (flag == FIGURE_0 || flag == FIGURE_2) {
            // 历史坐标为空，通过算法重新设置坐标信息
            for (Map.Entry<String, List<Double>> areaInfo : areaBoundary.entrySet()) {
                if (flag == FIGURE_2) {
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple);
                }
            }
        }

        for (VRegionsVo vRegionsVo : groupList) {
            if ("0".equals(vRegionsVo.getId())) {
                String id = physTopoDao.getInfoByName(vRegionsVo.getName(), orgIds);
                vRegionsVo.setId(id);
            }
        }
        return groupList;
    }*/
    private List<VRegionsVo> setPhyCoo(String topId, Integer topoId, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Map<String, List<Double>> areaBoundary, Set<Map.Entry<String, Device>> devNodes, List<Integer> orgIds, Integer userId, Double screenWidth, Double screenHeight, Integer pathTopoCoorType) {
        List<PhyTopoCoordinate> phyTopoCoordinates = new LinkedList<>();
        int flag = 0;
        PathTopologyCoordinateQuery query = new PathTopologyCoordinateQuery();
        query.setUserId(userId);
        query.setPathTopologyId(topoId);
        query.setPathTopoCoorType(pathTopoCoorType);
        List<PathTopologyCoordinate> allNodeCoordinates = physTopolinksDao.queryPathTopologyCoordinates(query);
        Map<String, PathTopologyCoordinate> coordinateMap = new LinkedHashMap<>();
        List<PathTopologyCoordinate> coordinates = new LinkedList<>();
        Map<String, PathTopologyCoordinate> subgraphCoordinatesMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(allNodeCoordinates)) {
            coordinates = allNodeCoordinates.stream().filter(coor -> null != coor.getZoomXMultiple() && null != coor.getZoomYMultiple() && null != coor.getCoordinateX() && null != coor.getCoordinateY()).collect(Collectors.toList());
            List<PathTopologyCoordinate> subgraphCoordinates = allNodeCoordinates.stream().filter(coor -> null == coor.getZoomXMultiple() && null == coor.getZoomYMultiple() && null == coor.getCoordinateX() && null == coor.getCoordinateY()).collect(Collectors.toList());
            if (coordinates.size() > 1) {
                for (PathTopologyCoordinate phyTopoCoordinate : coordinates) {
                    coordinateMap.put(topoId + "_" + phyTopoCoordinate.getNodeId(), phyTopoCoordinate);
                }
            } else {
                coordinates.clear();
            }
            if (!CollectionUtils.isEmpty(subgraphCoordinates)) {
                for (PathTopologyCoordinate phyTopoCoordinate : subgraphCoordinates) {
                    subgraphCoordinatesMap.put(phyTopoCoordinate.getNodeId(), phyTopoCoordinate);
                }
            }
        }
        Double nodeRouteZoomXMultiple = 100d;
        Double nodeRouteZoomYMultiple = 100d;
        List<SysDataTable> sysDataTables = physTopolinksDao.findSysDataTableByKey("phyNodeRouteZoomMultiple");
        if (!CollectionUtils.isEmpty(sysDataTables)) {
            for (SysDataTable sysDataTable : sysDataTables) {
                if (("phyNodeRouteZoomXMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomXMultiple = Double.parseDouble(sysDataTable.getValue());
                } else if (("phyNodeRouteZoomYMultiple").equals(sysDataTable.getLable())) {
                    nodeRouteZoomYMultiple = Double.parseDouble(sysDataTable.getValue());
                }
            }
        }
        Set<String> areaNameList = areaBoundary.keySet();
        try {
            long a = System.currentTimeMillis();
            for (Map.Entry<String, List<Double>> areaInfo : areaBoundary.entrySet()) {
                if (ObjectUtils.isEmpty(coordinates)) {
                    // 历史坐标为空，通过算法重新设置坐标信息
                    long c = System.currentTimeMillis();
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, screenWidth, screenHeight, false, userId, null, pathTopoCoorType);
                    long d = System.currentTimeMillis();
                    logger.info("获取物理拓扑-历史坐标查询耗时 历史坐标为空，通过算法重新设置坐标信息-----：{}", d - c);
                } else {
                    flag = 1;
                    long c = System.currentTimeMillis();
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, screenWidth, screenHeight, true, userId, subgraphCoordinatesMap, pathTopoCoorType);
                    Boolean refresh = setCoordinateByHis(topId, areaNameList, groupList, dataList, centerArea, devNodes, areaInfo, coordinateMap, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, screenWidth, screenHeight, userId, pathTopoCoorType);
                    long d = System.currentTimeMillis();
                    logger.info("获取物理拓扑-历史坐标查询耗时 坐标不为空，刷新坐标-----：{}", d - c);
                    if (!refresh) {
                        // 子图存在新设备需要展示，刷新坐标
                        flag = 2;
                        throw new RuntimeException("子图存在新设备需要展示，刷新坐标");
                    }
                }
            }
            long b = System.currentTimeMillis();
            logger.info("获取物理拓扑-历史坐标查询耗时 for 循环-----：{}", b - a);
        } catch (Exception e) {

        }
        long a = System.currentTimeMillis();
        // 保存坐标
        if (flag == FIGURE_0 || flag == FIGURE_2) {
            // 历史坐标为空，通过算法重新设置坐标信息
            for (Map.Entry<String, List<Double>> areaInfo : areaBoundary.entrySet()) {
                if (flag == FIGURE_2) {
                    setCoordinate(topId, phyTopoCoordinates, topoId, groupList, dataList, centerArea, devNodes, areaInfo, orgIds, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, screenWidth, screenHeight, false, userId, subgraphCoordinatesMap, pathTopoCoorType);
                    List<PathTopologyCoordinate> pathTopologyCoordinates = new LinkedList<>();
                    if (!CollectionUtils.isEmpty(dataList)) {
                        if (!CollectionUtils.isEmpty(coordinateMap)) {
                            for (VNodesVo vNodesVo : dataList) {
                                vNodesVo.setExistCoordinate(false);
                                PathTopologyCoordinate queryPathTopologyCoordinate = coordinateMap.get(topId + "_" + vNodesVo.getName());
                                if (null != queryPathTopologyCoordinate) {
                                    vNodesVo.setLocX(queryPathTopologyCoordinate.getNodeX());
                                    vNodesVo.setLocY(queryPathTopologyCoordinate.getNodeY());
                                    vNodesVo.setExistCoordinate(true);
                                    PathTopologyCoordinate dbPathTopologyCoordinate = new PathTopologyCoordinate();
                                    dbPathTopologyCoordinate.setCoordinateHeight(screenWidth);
                                    dbPathTopologyCoordinate.setCoordinateWidth(screenHeight);
                                    dbPathTopologyCoordinate.setNodeId(vNodesVo.getName());
                                    dbPathTopologyCoordinate.setUserId(userId);
                                    dbPathTopologyCoordinate.setNodeX(vNodesVo.getLocX());
                                    dbPathTopologyCoordinate.setNodeY(vNodesVo.getLocY());
                                    dbPathTopologyCoordinate.setPathTopologyId(Integer.parseInt(topId));
                                    dbPathTopologyCoordinate.setZoomXMultiple(nodeRouteZoomXMultiple / 100);
                                    dbPathTopologyCoordinate.setZoomYMultiple(nodeRouteZoomYMultiple / 100);
                                    dbPathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                                    pathTopologyCoordinates.add(dbPathTopologyCoordinate);
                                }
                            }
                            handleNotExistCoordinateData(dataList, screenWidth, screenHeight, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, topId, userId, false, pathTopoCoorType);
                        }
                    }
                    if (!CollectionUtils.isEmpty(pathTopologyCoordinates)) {
                        //保存所有坐标
                        PathTopologyCoordinate queryDbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(Integer.parseInt(topId), userId, pathTopoCoorType);
                        if (null != queryDbPathTopologyCoordinate) {
                            for (PathTopologyCoordinate pathTopologyCoordinate : pathTopologyCoordinates) {
                                pathTopologyCoordinate.setZoomXMultiple(queryDbPathTopologyCoordinate.getZoomXMultiple());
                                pathTopologyCoordinate.setZoomYMultiple(queryDbPathTopologyCoordinate.getZoomYMultiple());
                                pathTopologyCoordinate.setCoordinateX(queryDbPathTopologyCoordinate.getCoordinateX());
                                pathTopologyCoordinate.setCoordinateY(queryDbPathTopologyCoordinate.getCoordinateY());
                                pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                            }
                            /*physTopoService.savePhysTopologyCoordinate(pathTopologyCoordinates, userId);*/
                        }
                    }
                }
            }
        }
        long b = System.currentTimeMillis();
        logger.info("获取物理拓扑-历史坐标查询耗时-- 保存坐标 循环-----：{}", b - a);
        for (VRegionsVo vRegionsVo : groupList) {
            if ("0".equals(vRegionsVo.getId())) {
                String id = physTopoDao.getInfoByName(vRegionsVo.getName(), orgIds);
                vRegionsVo.setId(id);
            }
        }
        return groupList;
    }

    /*private void setCoordinate(String topId, List<PhyTopoCoordinate> phyTopoCoordinates, Integer topoId, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Set<Map.Entry<String, Device>> devNodes,
                               Map.Entry<String, List<Double>> areaInfo, List<Integer> orgIds, Double nodeRouteZoomXMultiple, Double nodeRouteZoomYMultiple) {
        String areaName = areaInfo.getKey(); //区域名称
        Integer topoId2 = 0; // 区域id
        List<Double> value = areaInfo.getValue(); //区域坐标
        PhyTopoCoordinate childCoordinate = new PhyTopoCoordinate();
        // 取左下坐标点
        Double cLocX = value.get(0) * nodeRouteZoomXMultiple;
        Double cLocY = value.get(3) * nodeRouteZoomYMultiple;


        Double width = Math.abs((value.get(1) - value.get(0)) * nodeRouteZoomXMultiple) - 50;
        Double height = Math.abs((value.get(3) - value.get(2)) * nodeRouteZoomYMultiple) - 50;

        Integer childId = 0;
        if (!centerArea.equals(areaName)) {
            childId = physTopolinksDao.getTopoByName(areaName, orgIds);
            childCoordinate.setChildTopoId(childId);
            childCoordinate.setChildName(areaName);
        } else {
            childCoordinate.setChildTopoId(0);
        }
        childCoordinate.setTopoId(topoId);
        childCoordinate.setLocX(cLocX);
        childCoordinate.setLocY(cLocY);
        childCoordinate.setWidth(width);
        childCoordinate.setHeight(height);
        childCoordinate.setDevId(0);
        childCoordinate.setTopId(Integer.valueOf(topId));
        List<VNodesVo> childNodes = new ArrayList<>();
        for (Map.Entry<String, Device> nodeEntry : devNodes) {
            VNodesVo vNodesVo = new VNodesVo();
            PhyTopoCoordinate nodeCoordinate = new PhyTopoCoordinate();
            Device devNode = nodeEntry.getValue(); // 设备节点
            // 新版本的写法
            if (devNode.getAreaList().contains(areaName)) {
                // 处理该区域设备node坐标
                topoId2 = devNode.getTopoId(); // 区域id
                vNodesVo.setId(devNode.getNodeId());
                vNodesVo.setDevId(devNode.getDevId());
                vNodesVo.setName(devNode.getNodeId());
                vNodesVo.setType(devNode.getType());
                vNodesVo.setValue(devNode.getName());
                vNodesVo.setAliases(devNode.getAliases());
                vNodesVo.setDevName(devNode.getNodeName());
                nodeCoordinate.setDevId(devNode.getDevId()); //节点设备id
                nodeCoordinate.setTopoId(topoId); //父图id
                if (centerArea.equals(areaName)) {

                    // 之前的写法
                    Double x = devNode.getX() * nodeRouteZoomXMultiple - 30;
                    Double y = devNode.getY() * nodeRouteZoomYMultiple - 30;

                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    dataList.add(vNodesVo);
                    nodeCoordinate.setChildTopoId(0);
                    nodeCoordinate.setLocX(x);
                    nodeCoordinate.setLocY(y);
                    nodeCoordinate.setTopId(Integer.valueOf(topId));
                    phyTopoCoordinates.add(nodeCoordinate);
                } else {
                    // 之前的写法
                    Double x = devNode.getX() * nodeRouteZoomXMultiple - 30;
                    Double y = devNode.getY() * nodeRouteZoomYMultiple - 30;

                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    childNodes.add(vNodesVo);
                    nodeCoordinate.setChildTopoId(childId);
                    nodeCoordinate.setLocX(x);
                    nodeCoordinate.setLocY(y);
                    nodeCoordinate.setChildName(areaName);
                    nodeCoordinate.setTopId(Integer.valueOf(topId));
                    phyTopoCoordinates.add(nodeCoordinate);
                }
            }
        }
        phyTopoCoordinates.add(childCoordinate);

        // 处理坐标
        // 处理子图
        // 查询子图坐标数据
        if (!centerArea.equals(areaName)) {
            // 只有子图才加入group
            VRegionsVo vRegionsVo = new VRegionsVo(topoId2 + "", areaName, cLocX, cLocY, width, height, childNodes);
            groupList.add(vRegionsVo);
        }
    }*/
    private void setCoordinate(String topId, List<PhyTopoCoordinate> phyTopoCoordinates, Integer topoId, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Set<Map.Entry<String, Device>> devNodes,
                               Map.Entry<String, List<Double>> areaInfo, List<Integer> orgIds, Double nodeRouteZoomXMultiple, Double nodeRouteZoomYMultiple, Double screenWidth, Double screenHeight, Boolean initializeSetCoordinate, Integer userId,
                               Map<String, PathTopologyCoordinate> subgraphCoordinatesMap, Integer pathTopoCoorType) {
        long c = System.currentTimeMillis();
        String areaName = areaInfo.getKey(); //区域名称
        Integer topoId2 = 0; // 区域id
        List<Double> value = areaInfo.getValue(); //区域坐标
        PhyTopoCoordinate childCoordinate = new PhyTopoCoordinate();
        // 取左下坐标点
        Double cLocX = value.get(0) * nodeRouteZoomXMultiple;
        Double cLocY = value.get(2) * nodeRouteZoomYMultiple;

        Double width = Math.abs((value.get(1) - value.get(0)) * nodeRouteZoomXMultiple) - 50;
        Double height = Math.abs((value.get(3) - value.get(2)) * nodeRouteZoomYMultiple) - 50;

        Integer childId = 0;
        if (!centerArea.equals(areaName)) {
            childId = physTopolinksDao.getTopoByName(areaName, orgIds);
            childCoordinate.setChildTopoId(childId);
            childCoordinate.setChildName(areaName);
            if (null != childId && 0 != childId && !CollectionUtils.isEmpty(subgraphCoordinatesMap)) {
                PathTopologyCoordinate pathTopologyCoordinate = subgraphCoordinatesMap.get(topId + "_" + childId);
                if (null != pathTopologyCoordinate) {
                    cLocX = pathTopologyCoordinate.getNodeX();
                    cLocY = pathTopologyCoordinate.getNodeY();
                }
            }
        } else {
            childCoordinate.setChildTopoId(0);
        }
        childCoordinate.setTopoId(topoId);
        childCoordinate.setLocX(cLocX);
        childCoordinate.setLocY(cLocY);
        childCoordinate.setWidth(width);
        childCoordinate.setHeight(height);
        childCoordinate.setDevId(0);
        childCoordinate.setTopId(Integer.valueOf(topId));
        List<VNodesVo> childNodes = new LinkedList<>();
        for (Map.Entry<String, Device> nodeEntry : devNodes) {
            VNodesVo vNodesVo = new VNodesVo();
            PhyTopoCoordinate nodeCoordinate = new PhyTopoCoordinate();
            Device devNode = nodeEntry.getValue(); // 设备节点
            // 新版本的写法
            if (devNode.getAreaList().contains(areaName)) {
                // 处理该区域设备node坐标
                topoId2 = devNode.getTopoId(); // 区域id
                vNodesVo.setId(devNode.getNodeId());
                vNodesVo.setName(devNode.getNodeId());
                vNodesVo.setType(devNode.getType());
                vNodesVo.setValue(devNode.getName());
                vNodesVo.setAliases(devNode.getAliases());
                vNodesVo.setDevName(devNode.getNodeName());
                nodeCoordinate.setDevId(devNode.getDevId()); //节点设备id
                nodeCoordinate.setTopoId(topoId); //父图id
                if (centerArea.equals(areaName)) {

                    // 之前的写法
                    Double x = devNode.getX() * nodeRouteZoomXMultiple - 30;
                    Double y = devNode.getY() * nodeRouteZoomYMultiple - 30;

                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    dataList.add(vNodesVo);
                    nodeCoordinate.setChildTopoId(0);
                    nodeCoordinate.setLocX(x);
                    nodeCoordinate.setLocY(y);
                    nodeCoordinate.setTopId(Integer.valueOf(topId));
                    phyTopoCoordinates.add(nodeCoordinate);
                } else {
                    // 之前的写法
                    Double x = devNode.getX() * nodeRouteZoomXMultiple - 30;
                    Double y = devNode.getY() * nodeRouteZoomYMultiple - 30;

                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    childNodes.add(vNodesVo);
                    nodeCoordinate.setChildTopoId(childId);
                    nodeCoordinate.setLocX(x);
                    nodeCoordinate.setLocY(y);
                    nodeCoordinate.setChildName(areaName);
                    nodeCoordinate.setTopId(Integer.valueOf(topId));
                    phyTopoCoordinates.add(nodeCoordinate);
                }
            }
        }
        phyTopoCoordinates.add(childCoordinate);

        // 处理坐标
//            dealNodeList(childNodes);
        // 处理子图
        // 查询子图坐标数据
        if (!centerArea.equals(areaName)) {
            // 只有子图才加入group
            VRegionsVo vRegionsVo = new VRegionsVo(topoId2 + "", areaName, cLocX, cLocY, width, height, childNodes);
            groupList.add(vRegionsVo);
        }
        long d = System.currentTimeMillis();
        logger.info("获取物理拓扑-历史坐标查询耗时 设置算法for循环 -----：{}", d - c);
        //是初始化时，设置设备节点坐标，从上到下开始，一行一行有序排满
        if (initializeSetCoordinate) {
            if (!CollectionUtils.isEmpty(dataList)) {
                for (VNodesVo vNodesVo : dataList) {
                    vNodesVo.setExistCoordinate(false);
                    vNodesVo.setLocX(null);
                    vNodesVo.setLocY(null);
                }
                long a = System.currentTimeMillis();
                handleNotExistCoordinateData(dataList, screenWidth, screenHeight, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, topId, userId, false, pathTopoCoorType);
                long b = System.currentTimeMillis();
                logger.info("获取物理拓扑-历史坐标查询耗时 handleNotExistCoordinateData  -----：{}", b - a);
            }
        } else {
            long a = System.currentTimeMillis();
            if (!CollectionUtils.isEmpty(dataList)) {
                List<PathTopologyCoordinate> pathTopologyCoordinates = new LinkedList<>();
                long e = System.currentTimeMillis();
                PathTopologyCoordinate queryDbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(Integer.parseInt(topId), userId, pathTopoCoorType);
                long b = System.currentTimeMillis();
                logger.info("queryPhysTopologyCoordinateByTopoIdAndUserId 获取物理拓扑-历史坐标查询耗时 handleNotExistCoordinateData2  -----：{}", b - e);
                for (VNodesVo vNodesVo : dataList) {
                    PathTopologyCoordinate dbPathTopologyCoordinate = new PathTopologyCoordinate();
                    dbPathTopologyCoordinate.setCoordinateHeight(screenHeight);
                    dbPathTopologyCoordinate.setCoordinateWidth(screenWidth);
                    if (null != queryDbPathTopologyCoordinate) {
                        dbPathTopologyCoordinate.setCoordinateX(queryDbPathTopologyCoordinate.getCoordinateX());
                        dbPathTopologyCoordinate.setCoordinateY(queryDbPathTopologyCoordinate.getCoordinateY());
                        dbPathTopologyCoordinate.setZoomXMultiple(queryDbPathTopologyCoordinate.getZoomXMultiple());
                        dbPathTopologyCoordinate.setZoomYMultiple(queryDbPathTopologyCoordinate.getZoomYMultiple());
                    } else {
                        dbPathTopologyCoordinate.setCoordinateX(-20d);
                        dbPathTopologyCoordinate.setCoordinateY(-20d);
                        dbPathTopologyCoordinate.setZoomXMultiple(nodeRouteZoomXMultiple / 100);
                        dbPathTopologyCoordinate.setZoomYMultiple(nodeRouteZoomYMultiple / 100);
                    }
                    dbPathTopologyCoordinate.setNodeId(vNodesVo.getName());
                    dbPathTopologyCoordinate.setNodeX(vNodesVo.getLocX());
                    dbPathTopologyCoordinate.setNodeY(vNodesVo.getLocY());
                    dbPathTopologyCoordinate.setPathTopologyId(topoId);
                    dbPathTopologyCoordinate.setUserId(userId);
                    dbPathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                    pathTopologyCoordinates.add(dbPathTopologyCoordinate);
                }
                // 这里需要保存一遍坐标
                physTopoService.savePhysTopologyCoordinate(pathTopologyCoordinates, userId);
            }
            long b = System.currentTimeMillis();
            logger.info("获取物理拓扑-历史坐标查询耗时 handleNotExistCoordinateData3  -----：{}" , b -a);
        }
    }

    /**
     * 处理没有坐标点的数据,设置设备节点坐标，从上到下开始，一行一行有序排满
     *
     * @param dataList
     * @param screenWidth
     * @param screenHeight
     */
    private void handleNotExistCoordinateData(List<VNodesVo> dataList, Double screenWidth, Double screenHeight, Double nodeRouteZoomXMultiple, Double nodeRouteZoomYMultiple, String topId, Integer userId, Boolean isInsertCoor, Integer pathTopoCoorType) {
        double finalScreenWidth = screenWidth;
        double finalcreenHeight = screenHeight;
        double iconWidth = 64 * (nodeRouteZoomXMultiple / 100);
        double iconHeight = 64 * (nodeRouteZoomYMultiple / 100);
        /*double maxLocx = 0.0d;
        double maxLocY = 0.0d;
        if(!CollectionUtils.isEmpty(dataList)){
            maxLocx = dataList.stream().filter(data->null != data.getExistCoordinate() && data.getExistCoordinate()).mapToDouble(VNodesVo::getLocX).max().orElse(0.0);
            maxLocY = dataList.stream().filter(data->null != data.getExistCoordinate() && data.getExistCoordinate()).mapToDouble(VNodesVo::getLocY).max().orElse(0.0);
        }*/
        double startCoordinatesWidth = 32 * (nodeRouteZoomXMultiple / 100);
        /*if(maxLocx>0.0d){
            startCoordinatesWidth = startCoordinatesWidth+maxLocx;
        }*/
        double startCoordinatesHeight = 64 * (nodeRouteZoomYMultiple / 100);
        /*if(maxLocY>startCoordinatesHeight){
            startCoordinatesHeight = maxLocY;
        }*/
        final double[] currentX = {startCoordinatesWidth};
        screenHeight = startCoordinatesHeight;
        final double[] currentY = {screenHeight};
        double finalStartCoordinatesWidth = startCoordinatesWidth;
        double finalIconHeight = iconHeight;
        double finalIconWidth = iconWidth;
        List<PathTopologyCoordinate> pathTopologyCoordinates = new LinkedList<>();
        dataList.forEach(v -> {
            if (!v.getExistCoordinate()) {
                v.setLocX(currentX[0]);
                v.setLocY(currentY[0]);
                currentX[0] += finalIconWidth;
                if (currentX[0] >= screenWidth) {
                    currentX[0] = finalStartCoordinatesWidth;
                    currentY[0] += finalIconHeight;
                }
                PathTopologyCoordinate dbPathTopologyCoordinate = new PathTopologyCoordinate();
                dbPathTopologyCoordinate.setCoordinateHeight(finalScreenWidth);
                dbPathTopologyCoordinate.setCoordinateWidth(finalcreenHeight);
                /*dbPathTopologyCoordinate.setCoordinateX();
                dbPathTopologyCoordinate.setCoordinateY();*/
                dbPathTopologyCoordinate.setNodeId(v.getName());
                dbPathTopologyCoordinate.setUserId(userId);
                dbPathTopologyCoordinate.setNodeX(v.getLocX());
                dbPathTopologyCoordinate.setNodeY(v.getLocY());
                dbPathTopologyCoordinate.setPathTopologyId(Integer.parseInt(topId));
                dbPathTopologyCoordinate.setZoomXMultiple(nodeRouteZoomXMultiple / 100);
                dbPathTopologyCoordinate.setZoomYMultiple(nodeRouteZoomYMultiple / 100);
                dbPathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                pathTopologyCoordinates.add(dbPathTopologyCoordinate);
            }
        });
        if (isInsertCoor) {
            if (!CollectionUtils.isEmpty(pathTopologyCoordinates)) {
                //保存所有坐标
                PathTopologyCoordinate queryDbPathTopologyCoordinate = physTopoDao.queryPhysTopologyCoordinateByTopoIdAndUserId(Integer.parseInt(topId), userId, pathTopoCoorType);
                if (null != queryDbPathTopologyCoordinate) {
                    for (PathTopologyCoordinate pathTopologyCoordinate : pathTopologyCoordinates) {
                        pathTopologyCoordinate.setZoomXMultiple(queryDbPathTopologyCoordinate.getZoomXMultiple());
                        pathTopologyCoordinate.setZoomYMultiple(queryDbPathTopologyCoordinate.getZoomYMultiple());
                        pathTopologyCoordinate.setCoordinateX(queryDbPathTopologyCoordinate.getCoordinateX());
                        pathTopologyCoordinate.setCoordinateY(queryDbPathTopologyCoordinate.getCoordinateY());
                        pathTopologyCoordinate.setPathTopoCoorType(pathTopoCoorType);
                    }
                    /*physTopoService.savePhysTopologyCoordinate(pathTopologyCoordinates, userId);*/
                }
            }
        }
    }


    /*private Boolean setCoordinateByHis(String topId, Set<String> areaNameList, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Set<Map.Entry<String, Device>> devNodes, Map.Entry<String, List<Double>> areaInfo, Map<String,
            PathTopologyCoordinate> coordinateMap, Double nodeRouteZoomXMultiple, Double nodeRouteZoomYMultiple) {
        Map<String,VNodesVo> dataListMap = new HashMap<>();
        if(!CollectionUtils.isEmpty(dataList)){
            for (VNodesVo vNodesVo:dataList) {
                dataListMap.put(vNodesVo.getId()+"_"+vNodesVo.getNodeId(),vNodesVo);
            }
        }
        String areaName = areaInfo.getKey(); //区域名称
        Integer topoId2 = 0; // 区域id
        List<Double> value = areaInfo.getValue(); //区域坐标
        Double cLocX = null;
        Double cLocY = null;
        Double width = null;
        Double height = null;
        String childName = areaInfo.getKey();
        // put时，devId为空，所有有两条下划线
        PathTopologyCoordinate area = coordinateMap.get(topId + "__" + childName);
        if (null != area) {
            // 子图区域
            cLocX = area.getNodeX();
            cLocY = area.getNodeY();
            width = Math.abs((value.get(1) - value.get(0)) * nodeRouteZoomXMultiple) - 50;
            height = Math.abs((value.get(3) - value.get(2)) * nodeRouteZoomYMultiple) - 50;
        }
        List<VNodesVo> childNodes = new ArrayList<>();
        // 判断是否有新增子图需要展示的设备，如果有，则刷新坐标
        if (!centerArea.equals(areaName)) {
            for (Map.Entry<String, Device> nodeEntry : devNodes) {
                Device devNode = nodeEntry.getValue(); // 设备节点
                String nodeId = devNode.getNodeId();
                String devAreaName = devNode.getNodeId().substring(devNode.getNodeId().indexOf("_") + 1);
                if (devAreaName.equals(centerArea)) {
                    // 核心区设备
                    continue;
                }
                boolean exist = false;
                for (String name : areaNameList) {
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + nodeId);
                    if (!ObjectUtils.isEmpty(phyTopoCoordinate)) {
                        exist = true;
                        break;
                    }
                }
                if (!exist) {
                    // 说明子图有新增连线设备，需要刷新坐标
                    return false;
                }
            }
        }
        for (Map.Entry<String, Device> nodeEntry : devNodes) {
            VNodesVo vNodesVo = new VNodesVo();
            Device devNode = nodeEntry.getValue(); // 设备节点
            // 新版本的写法
            if (devNode.getAreaList().contains(areaName)) {
                // 获取该设备历史坐标
                vNodesVo.setId(devNode.getNodeId());
                vNodesVo.setName(devNode.getNodeId());
                vNodesVo.setDevId(devNode.getDevId());
                vNodesVo.setType(devNode.getType());
                vNodesVo.setValue(devNode.getName());
                vNodesVo.setAliases(devNode.getAliases());
                vNodesVo.setDevName(devNode.getNodeName());
                if (centerArea.equals(areaName)) {
                    // 父图
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + vNodesVo.getName());
                    if (ObjectUtils.isEmpty(phyTopoCoordinate)) {
                        continue;
                    }
                    Double x = phyTopoCoordinate.getNodeX();
                    Double y = phyTopoCoordinate.getNodeY();
                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    if(null != dataListMap.get(vNodesVo.getId()+"_"+vNodesVo.getNodeId())){
                        dataListMap.put(vNodesVo.getId()+"_"+vNodesVo.getNodeId(),vNodesVo);
                    }
                } else {
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + vNodesVo.getName());
                    if (ObjectUtils.isEmpty(phyTopoCoordinate)) {
//                        return false;
                        continue;
                    }
                    Double x = phyTopoCoordinate.getNodeX();
                    Double y = phyTopoCoordinate.getNodeX();
                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    childNodes.add(vNodesVo);
                }
            }
        }
        // 遍历dataListMap中的所有键值对
        if(!CollectionUtils.isEmpty(dataListMap)){
            // 清空dataList中的数据
            dataList.clear();
            for (Map.Entry<String, VNodesVo> entry : dataListMap.entrySet()) {
                // 获取每个值，并添加到dataList中
                dataList.add(entry.getValue());
            }
        }
        // 处理坐标
        // 处理子图
        // 查询子图坐标数据
        if (!centerArea.equals(areaName)) {
            // 只有子图才加入group
            if (ObjectUtils.isEmpty(cLocX)) {
                // 第一次形成环形时此子图没有坐标信息，需要计算一次
                return false;
            }
            VRegionsVo vRegionsVo = new VRegionsVo(topoId2 + "", areaName, cLocX, cLocY, width, height, childNodes);
            groupList.add(vRegionsVo);
        }
        return true;
    }*/

    private Boolean setCoordinateByHis(String topId, Set<String> areaNameList, List<VRegionsVo> groupList, List<VNodesVo> dataList, String centerArea, Set<Map.Entry<String, Device>> devNodes, Map.Entry<String, List<Double>> areaInfo, Map<String,
            PathTopologyCoordinate> coordinateMap, Double nodeRouteZoomXMultiple, Double nodeRouteZoomYMultiple, Double screenWidth, Double screenHeight, Integer userId, Integer pathTopoCoorType) {
        Map<String, VNodesVo> dataListMap = new LinkedHashMap<>();
        if (!CollectionUtils.isEmpty(dataList)) {
            for (VNodesVo vNodesVo : dataList) {
                dataListMap.put(vNodesVo.getId() + "_" + vNodesVo.getNodeId(), vNodesVo);
            }
        }
        String areaName = areaInfo.getKey(); //区域名称
        Integer topoId2 = 0; // 区域id
        List<Double> value = areaInfo.getValue(); //区域坐标
        Double cLocX = null;
        Double cLocY = null;
        Double width = null;
        Double height = null;
        String childName = areaInfo.getKey();
        // put时，devId为空，所有有两条下划线
        PathTopologyCoordinate area = coordinateMap.get(topId + "__" + childName);
        if (null != area) {
            // 子图区域
            cLocX = area.getNodeX();
            cLocY = area.getNodeY();
            width = Math.abs((value.get(1) - value.get(0)) * nodeRouteZoomXMultiple) - 50;
            height = Math.abs((value.get(3) - value.get(2)) * nodeRouteZoomYMultiple) - 50;
        }
        List<VNodesVo> childNodes = new LinkedList<>();
        // 判断是否有新增子图需要展示的设备，如果有，则刷新坐标
        if (!centerArea.equals(areaName)) {
            for (Map.Entry<String, Device> nodeEntry : devNodes) {
                Device devNode = nodeEntry.getValue(); // 设备节点
                String nodeId = devNode.getNodeId();
                String devAreaName = devNode.getNodeId().substring(devNode.getNodeId().indexOf("_") + 1);
                if (devAreaName.equals(centerArea)) {
                    // 核心区设备
                    continue;
                }
                boolean exist = false;
                for (String name : areaNameList) {
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + nodeId);
                    if (!ObjectUtils.isEmpty(phyTopoCoordinate)) {
                        exist = true;
                        break;
                    }
                }
                if (!exist) {
                    // 说明子图有新增连线设备，需要刷新坐标
                    return false;
                }
            }
        }
        for (Map.Entry<String, Device> nodeEntry : devNodes) {
            VNodesVo vNodesVo = new VNodesVo();
            Device devNode = nodeEntry.getValue(); // 设备节点
            // 新版本的写法
            if (devNode.getAreaList().contains(areaName)) {
                // 获取该设备历史坐标
                vNodesVo.setId(devNode.getNodeId());
                vNodesVo.setName(devNode.getNodeId());
                vNodesVo.setDevId(devNode.getDevId());
                vNodesVo.setType(devNode.getType());
                vNodesVo.setValue(devNode.getName());
                vNodesVo.setAliases(devNode.getAliases());
                vNodesVo.setDevName(devNode.getNodeName());
                if (centerArea.equals(areaName)) {
                    // 父图
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + vNodesVo.getName());
                    if (ObjectUtils.isEmpty(phyTopoCoordinate)) {
                        continue;
                    }
                    Double x = phyTopoCoordinate.getNodeX();
                    Double y = phyTopoCoordinate.getNodeY();
                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    if (null != dataListMap.get(vNodesVo.getId() + "_" + vNodesVo.getNodeId())) {
                        vNodesVo.setExistCoordinate(true);
                        dataListMap.put(vNodesVo.getId() + "_" + vNodesVo.getNodeId(), vNodesVo);
                    }
                } else {
                    PathTopologyCoordinate phyTopoCoordinate = coordinateMap.get(topId + "_" + vNodesVo.getName());
                    if (ObjectUtils.isEmpty(phyTopoCoordinate)) {
                        continue;
                    }
                    Double x = phyTopoCoordinate.getNodeX();
                    Double y = phyTopoCoordinate.getNodeX();
                    vNodesVo.setLocX(x);
                    vNodesVo.setLocY(y);
                    childNodes.add(vNodesVo);
                }
            }
        }
        // 遍历dataListMap中的所有键值对
        if (!CollectionUtils.isEmpty(dataListMap)) {
            // 清空dataList中的数据
            dataList.clear();
            for (Map.Entry<String, VNodesVo> entry : dataListMap.entrySet()) {
                // 获取每个值，并添加到dataList中
                dataList.add(entry.getValue());
            }
        }

        //处理没有坐标的节点坐标
        if (!CollectionUtils.isEmpty(dataList)) {
            handleNotExistCoordinateData(dataList, screenWidth, screenHeight, nodeRouteZoomXMultiple, nodeRouteZoomYMultiple, topId, userId, true, pathTopoCoorType);
        }
        // 处理坐标
//            dealNodeList(childNodes);
        // 处理子图
        // 查询子图坐标数据
        if (!centerArea.equals(areaName)) {
            // 只有子图才加入group
            if (ObjectUtils.isEmpty(cLocX)) {
                // 第一次形成环形时此子图没有坐标信息，需要计算一次
                return false;
            }
            VRegionsVo vRegionsVo = new VRegionsVo(topoId2 + "", areaName, cLocX, cLocY, width, height, childNodes);
            groupList.add(vRegionsVo);
        }

        return true;
    }

    private List<VRegionsVo> setDevColor(List<VRegionsVo> groupList, List<VNodesVo> dataList, List<String> degradationNode, List<String> breakNode) {
        for (VRegionsVo vRegionsVo : groupList) {
            // 子图所有设备
            for (VNodesVo vNodesVo : vRegionsVo.getNodeList()) {
                String id = vNodesVo.getId();
                Integer type = vNodesVo.getType();
                if (ObjectUtils.isEmpty(type)) {
                    type = 5; //未知
                }
                if (breakNode.contains(id)) {
                    vNodesVo.setDevType(type + ",1"); // 中断
                } else if (degradationNode.contains(id)) {
                    vNodesVo.setDevType(type + ",2"); // 劣化
                }
                if (ObjectUtils.isEmpty(vNodesVo.getDevType())) {
                    vNodesVo.setDevType(type + ",0");
                }
            }
        }

        for (VNodesVo vNodesVo : dataList) {
            String id = vNodesVo.getId();
            Integer type = vNodesVo.getType();
            if (ObjectUtils.isEmpty(type)) {
                type = 5; //未知
            }
            if (breakNode.contains(id)) {
                vNodesVo.setDevType(type + ",1"); // 中断
            } else if (degradationNode.contains(id)) {
                vNodesVo.setDevType(type + ",2"); // 劣化
            }
            if (ObjectUtils.isEmpty(vNodesVo.getDevType())) {
                vNodesVo.setDevType(type + ",0");
            }
        }

        try {
            for (VRegionsVo vRegionsVo : groupList) {
                for (VNodesVo vNodesVo : vRegionsVo.getNodeList()) {
                    String devType = vNodesVo.getDevType();
                    String substring = null;
                    if (!ObjectUtils.isEmpty(devType)) {
                        substring = devType.substring(devType.indexOf(",") + 1);
                    }
                    if ("1".equals(substring)) {
                        vRegionsVo.setColorType(0);
                        throw new RuntimeException();
                    } else if ("2".equals(substring)) {
                        vRegionsVo.setColorType(1);
                        throw new RuntimeException();
                    } else {
                        vRegionsVo.setColorType(-1);
                    }
                }
                vRegionsVo.setColorType(-1);
            }
        } catch (RuntimeException e) {
            //结束循环
        }
        return groupList;
    }

    private List<String> getNode(List<String> node, String sourceIp, String targetIp, String source, String target, Integer routeId, String routeType, String sourceId, String targetId) {
        //中继
        if (ObjectUtil.equal(routeType, STRING_1)) {
//            String devId = physTopolinksDao.getDevIdBySnmp(routeId);
//            if (source.contains(devId)) {
//                //拿到中继任务设备
//                node.add(source);
//            } else if (target.contains(devId)) {
//                node.add(target);
//            }

            Map<String, Object> snmp = physTopolinksDao.getSnmp(routeId);
            if (snmp != null) {
                String devId = MapUtil.getStr(snmp, "devId", "-1");
                String peerIp = MapUtil.getStr(snmp, "peerIp", "-1");
                if (source.contains(devId) || target.contains(devId)) {
                    if (peerIp.equals(targetIp)) {
                        node.add(target);
                    } else if (peerIp.contains(sourceIp)) {
                        node.add(source);
                    }
                }
            }

        } else if (ObjectUtil.equal(routeType, STRING_0)) {
            // 查询设备下所有ip
            List<String> odevIps = physTopolinksDao.getDevIps(sourceId);
            List<String> opeerIps = physTopolinksDao.getDevIps(targetId);
            List<Map<String, String>> devIdBySpeculate = physTopolinksDao.getDevIdBySpeculate(routeId);
            Map<String, Object> map = new LinkedHashMap<>();
            for (Map<String, String> stringMap : devIdBySpeculate) {
                String currentnodeip = stringMap.get("currentnodeip");
                String nextnodeip = stringMap.get("nextnodeip");
                map.put(currentnodeip + nextnodeip, stringMap);
            }
            List<String> devIpList = new ArrayList<>();
            if (odevIps != null) {
                for (String odevIp : odevIps) {
                    devIpList.addAll(Arrays.asList(odevIp.split(";")));
                }
            }

            List<String> peerIpList = new ArrayList<>();
            if (opeerIps != null) {
                for (String odevIp : opeerIps) {
                    peerIpList.addAll(Arrays.asList(odevIp.split(";")));
                }
            }
            try {
                for (String devIp : devIpList) {
                    for (String peerIp : peerIpList) {
                        Object o = map.get(devIp + peerIp);
                        if (!ObjectUtils.isEmpty(o)) {
                            throw new Exception();
                        }
                    }
                }
            } catch (Exception e) {
                // 下一个设备标红
                node.add(target);
            }

            try {
                for (String devIp : peerIpList) {
                    for (String peerIp : devIpList) {
                        Object o = map.get(devIp + peerIp);
                        if (!ObjectUtils.isEmpty(o)) {
                            throw new Exception();
                        }
                    }
                }
            } catch (Exception e) {
                node.add(source);
            }

//            if (!ObjectUtils.isEmpty(devIdBySpeculate)) {
//                String currentNodeIp = devIdBySpeculate.get("currentnodeip");
//                String nextNodeIp = devIdBySpeculate.get("nextnodeip");
//                if (sourceIp.equals(currentNodeIp)) {
//                    //拿到中继任务设备
//                    node.add(source);
//                } else if (sourceIp.equals(nextNodeIp)) {
//                    node.add(target);
//                }
//            }
        }
        return node;
    }

    private List<VLinkRouteVo> loadLineData(List<VLinkRouteVo> finalChildrenLink, Map<String, String> portMap) {
        List<VLinkDataVo> linkDatas = physTopolinksDao.getLinkData(null);
        Map<String, VLinkDataVo> linkMap = new LinkedHashMap<>();
        for (VLinkDataVo linkDatum : linkDatas) {
            linkMap.put(linkDatum.getLinkId() + "", linkDatum);
        }

        for (VLinkRouteVo object : finalChildrenLink) {
            VLinkDataVo linkData = linkMap.get(object.getId());
            if (!ObjectUtils.isEmpty(linkData)) {
                String devPortId = object.getDevPortId();
                String peerPortId = object.getPeerPortId();
                Long devW = portMap.get(devPortId) == null ? 0 : Long.valueOf(portMap.get(devPortId));
                Long peerW = portMap.get(peerPortId) == null ? 0 : Long.valueOf(portMap.get(peerPortId));
                Long maxBandwidth = Math.min(devW, peerW);
                object.setBandwidth(maxBandwidth + "");
                String flowIntoSpeed = linkData.getFlowIntoSpeed(); //流入流速
                String flowOutSpeed = linkData.getFlowOutSpeed(); //流出流速
                String flowDirection = linkData.getFlowDirection(); //流向
                String delay = linkData.getDelay(); //时延
                String loseRate = linkData.getLoseRate(); //丢包
                Integer isSpecial = linkData.getIsSpecial(); //专线
                Integer routeId = linkData.getRouteId();
                String routeType = linkData.getRouteType();
                object.setFlowIntoSpeed(flowIntoSpeed); //流入流量
                object.setFlowOutSpeed(flowOutSpeed); //流出流量
                object.setFlowDirection(flowDirection); //流向
                object.setDelay(delay); //时延
                object.setLoseRate(loseRate); //丢包
                object.setIsSpecial(isSpecial); //专线
                object.setRouteId(routeId);
                object.setRouteType(routeType);
                // 组装 text: '[专线]<100M/106M> \n 50ms/0%'
                StringBuilder stringBuilder = new StringBuilder();
                if (isSpecial == 1) {
                    stringBuilder.append("[").append(localeMessage.getMessage("phytopo.specialLine")).append("]");
                }

                // 只要有不为空的，就显示
                if (!"--".equals(flowIntoSpeed) || !"--".equals(flowIntoSpeed)) {

                    if (!"--".equals(flowIntoSpeed)) {
                        flowIntoSpeed = Gpd(Double.valueOf(flowIntoSpeed));
                    }

                    if (!"--".equals(flowOutSpeed)) {
                        flowOutSpeed = Gpd(Double.valueOf(flowOutSpeed));
                    }
                    if ("0".equals(flowDirection)) {
                        stringBuilder.append("<").append(flowIntoSpeed).append("/").append(flowOutSpeed).append(">");
                    } else if ("1".equals(flowDirection)) {
                        stringBuilder.append("<").append(flowOutSpeed).append("/").append(flowIntoSpeed).append(">");
                    } else {
                        stringBuilder.append("<").append(flowIntoSpeed).append("/").append(flowOutSpeed).append(">");
                    }
                }


                if (!"--".equals(loseRate) || !"--".equals(delay)) {
                    stringBuilder.append(" \n ");
                    if (!"--".equals(loseRate)) {
                        if (Double.parseDouble(loseRate) < 0) {
                            loseRate = "--";
                        } else {
                            loseRate = (Double.parseDouble(loseRate) / 100) + "%";
                        }
                    }
                    if (!"--".equals(delay)) {
                        if (Double.parseDouble(delay) < 0) {
                            delay = "--";
                        }
                    }

                    if ("--".equals(delay)) {
                        stringBuilder.append(delay).append("/").append(loseRate);
                    } else {
                        stringBuilder.append(delay).append("ms/").append(loseRate);
                    }

                }

//                if (!ObjectUtils.isEmpty(flowIntoSpeed)) {
//                    if (!"--".equals(flowIntoSpeed)) {
//                        flowIntoSpeed = Gpd(Double.valueOf(flowIntoSpeed));
//                    }
//                    if (!"--".equals(flowOutSpeed)) {
//                        flowOutSpeed = Gpd(Double.valueOf(flowOutSpeed));
//                    }
//                    if ("0".equals(flowDirection)) {
//                        stringBuilder.append("<").append(flowIntoSpeed).append("/").append(flowOutSpeed).append(">");
//                    } else if ("1".equals(flowDirection)) {
//                        stringBuilder.append("<").append(flowOutSpeed).append("/").append(flowIntoSpeed).append(">");
//                    }
//                }
//                if (!ObjectUtils.isEmpty(loseRate)) {
//                    stringBuilder.append(" \n ");
//                    if (Double.parseDouble(loseRate) < 0) {
//                        loseRate = "--";
//                    } else {
//                        loseRate = (Double.parseDouble(loseRate) / 100) + "%";
//                    }
//                    if (!"--".equals(delay)) {
//                        stringBuilder.append(delay).append("ms/").append(loseRate);
//                    } else {
//                        stringBuilder.append(delay).append("/").append(loseRate);
//                    }
//                }


                object.setText(stringBuilder.toString());
                if (linkData.getNextNodeIp() != null && linkData.getCurrentNodeIp().equals("10.20.1.254")) {
                    System.out.println(1);
                }
                // 告警级别
                if (!ObjectUtils.isEmpty(routeId)) {

                    Integer alarmType = null;
                    if ("1".equals(routeType)) {
                        // 物理拓扑图线路优先匹配中继，使用线路的设备IP（设备1IP-设备2IP）匹配中继的设备IP（本端设备IP-对端的设备IP）（对端的设备IP-本端设备IP），
                        // 不分先后；匹配上中继取中继的数据；当中继故障时，线路标对应的颜色，中继对端IP所在的设备标对应颜色

                        // 这里直接取中继的故障信息
                        alarmType = physTopolinksDao.getSnmpWaring(routeId);
                    } else {
                        // 拨测
                        alarmType = physTopolinksDao.getWaring(routeId, linkData.getCurrentNodeIp(), linkData.getNextNodeIp());
                    }
                    if (!ObjectUtils.isEmpty(alarmType)) {
                        if (alarmType == 1) {
                            //中断-0
                            object.setDevType(0);
                        } else if (alarmType == 2 || alarmType == 3 || alarmType == 4) {
                            //劣化-1
                            object.setDevType(1);
                        }
                    } else {
                        object.setDevType(-1);
                    }
                }

                // 处理删除的线路的数据
                if (isClearData(object)) {
                    // 这里定死前端值，用于前端进行处理
//                    object.setDevType(0);
                    object.setText("");
                    object.setFlowIntoSpeed(""); //流入流量
                    object.setFlowOutSpeed(""); //流出流量
                    object.setDelay(""); //时延
                    object.setLoseRate(""); //丢包
                    object.setBandwidth("");

                }
            }
        }
        return finalChildrenLink;
    }

    /***
     *   清空数据
     */
    private boolean isClearData(VLinkRouteVo object) {
        return (Objects.nonNull(object.getDisableState()) &&
                TypeEnum.TYPE1.code() == object.getDisableState()) &&
                (Objects.nonNull(object.getManualState()) &&
                        TypeEnum.TYPE0.code() == object.getManualState());

    }


    private void setChildAlarmCount(List<VRegionsVo> groupList, List<VLinkRouteVo> uniqueFinalChildrenLink) {
        for (VRegionsVo vRegionsVo : groupList) {
            String name = vRegionsVo.getName(); //子图名称
            int breakCount = 0; //中断次数
            int degradationCount = 0; //劣化次数
            String areaFlag = null;
            for (VLinkRouteVo vLinkRouteVo : uniqueFinalChildrenLink) {
                String source = vLinkRouteVo.getSource();
                String target = vLinkRouteVo.getTarget();
                String s1 = source + target;
                if (s1.contains(name)) {
                    //找到该子图的链路
                    Integer devType = -1;
                    if (!ObjectUtils.isEmpty(vLinkRouteVo.getDevType())) {
                        devType = vLinkRouteVo.getDevType();
                    }
                    if (devType == 0) {
                        // 中断
                        breakCount = breakCount + 1;
                    } else if (devType == 1) {
                        // 劣化
                        degradationCount = degradationCount + 1;
                    }
                }
            }
            vRegionsVo.setBreakCount(breakCount);
            vRegionsVo.setDegradationCount(degradationCount);
            if (breakCount > 0) {
                vRegionsVo.setColorType(0); // 中断
            } else if (degradationCount > 0) {
                vRegionsVo.setColorType(1); // 劣化
            } else {
                vRegionsVo.setColorType(-1); // 正常
            }
        }
    }

    private String Gpd(Double flowSpeed) {
        return flowSpeed < 1000 ?
                String.format("%.2f", flowSpeed).concat("bps") : flowSpeed / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000).concat("K") : flowSpeed / 1000 / 1000 < 1000 ?
                String.format("%.2f", flowSpeed / 1000 / 1000).concat("M") : String.format("%.2f", flowSpeed / 1000 / 1000 / 1000).concat("G");
    }


    private List<VNodesVo> deviceNode(Integer topoId, List<Integer> orgIds, Integer creatorId, List<List<VNodesVo>> topoNodeList, PhysTopology physTopoById, List<List<Object>> subAreaNode, Map<String, Device> nodeMap, PhysTopology physTopology, boolean runDown, Integer runDownTopoId, List<Integer> allTopoId) {
        // 获取该子图和父图有链接的设备
        List<VNodesVo> childList = new LinkedList<>();
        List<Integer> devIds = new LinkedList<>();
        if (runDown) {
            // runDownTopoId，
            // 父图设备id
            devIds = physTopolinksDao.findFatherTopoListByTopoId1(runDownTopoId, physTopology.getId(), orgIds, creatorId);
            // 获取与该子图有连接的设备父图设备
            if (!ObjectUtils.isEmpty(devIds)) {
                childList = physTopolinksDao.findFatherTopoListByTopoId2(topoId, physTopology.getId(), orgIds, devIds, creatorId);
                if (CollectionUtils.isEmpty(childList)) {
                    childList = Lists.newLinkedList();
                }
                List<VNodesVo> fatherTopoListByTopoId3 = physTopolinksDao.findFatherTopoListByTopoId3(topoId, physTopology.getId(), orgIds, devIds, creatorId);
                if (!CollectionUtils.isEmpty(fatherTopoListByTopoId3)) {
                    childList.addAll(fatherTopoListByTopoId3);
                }
                childList = childList.stream().distinct().collect(Collectors.toList());
            }
        } else {
            childList = physTopolinksDao.findChildTopoListByTopoId(topoId, physTopology.getId(), orgIds, creatorId);
        }
        // 这段代码不知道干啥子，注释掉
//        for (VNodesVo vNodesVo : childList) {
//            String name = vNodesVo.getName();
//            if (name == null) {
//                // 查询别名
//            }
//        }
//        if (ObjectUtils.isEmpty(childList)) {
//            // 为空则不展示该子图
//            return;
//        }
        // 添加到展示节点
        topoNodeList.add(childList);
        String childName = physTopology.getTopologyName();
        // 封装子图参数
        List<Object> child = Lists.newLinkedList();
        // 设备数量
        child.add(childList.size());
        // 子图区域名称
        child.add(childName);
        subAreaNode.add(child);
        for (VNodesVo vNodesVo : childList) {
            // 获取子区设备ip
            String devName = vNodesVo.getName(); //设备名称
            Integer devId = vNodesVo.getDevId(); //设备id
            String name = ObjectUtils.isEmpty(vNodesVo.getName()) ? "--" : vNodesVo.getName();

            List<PhysTopologyNode> peerIds = querySnmpTaskByIp(runDown, topoId, devName, devId, allTopoId, orgIds);
            Set<String> remoteNode = new LinkedHashSet<>();
            // 拼装对端节点 对端ip_核心区name
            for (PhysTopologyNode peerId : peerIds) {
                String remoteName = peerId.getPeerId() + "_" + peerId.getTopologyName();
                remoteNode.add(remoteName);
            }

            Device device = new Device();
            String nodeId = devId + "_" + childName;
            device.setNodeId(nodeId);
            device.setNodeName(name);
            device.setName(vNodesVo.getNodeId());
            device.setArea(childName);
            device.setAreaList(Sets.newHashSet(childName));
            device.setRemoteNode(remoteNode);
            device.setType(vNodesVo.getType());
            device.setDevId(vNodesVo.getDevId());
            device.setTopoId(physTopology.getId());
            nodeMap.put(nodeId, device);

            // 这里重新设置 name
            vNodesVo.setName(childName);
        }
        // 这里注释掉，放到上面的for循环里面处理
//        for (VNodesVo vNodesVo : childList) {
//            vNodesVo.setName(childName);
//        }
        return childList;
    }

    private List<PhysTopologyNode> querySnmpTaskByIp(boolean runDown, Integer topoId, String devName, Integer devId, List<Integer> allTopoId, List<Integer> orgIds) {
        List<PhysTopologyNode> peerIds = Lists.newArrayList();
        // 查询对端（核心区）设备id
        if (runDown) {
            // 下钻，查询对端（该子图）设备id
            peerIds = physTopoDao.snmptaskByIp1(devId, topoId, orgIds);
        } else {
            peerIds = physTopoDao.snmptaskByIp(devName, devId, allTopoId, orgIds);
        }

        return peerIds;
    }

    @Override
    public PageList<PhysTopoLinks> getPhysTopoLinksPage(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize, String devName, String devIP) {
        PageBounds pageBounds = new PageBounds(pageNo, pageSize);
        /*physTopolinksDao.getPhysTopoLinksPage(orgIds, creatorId, devName, devIP, pageBounds);*/
        return physTopolinksDao.getPhysTopoLinksPage(orgIds, creatorId, devName, devIP, pageBounds);
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void delete(String ids) {
        String[] idarr = ids.split(",");
        physTopolinksDao.deleteByids(idarr);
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
    @Transactional(rollbackFor = Exception.class)
    public void excelUpdates(List<List<Object>> repeatVoList, Integer orgId, Integer userId) {
        List<PhysTopoLinks> list = new ArrayList<>();
        for (List<Object> r : repeatVoList) {
            PhysTopoLinks links = new PhysTopoLinks();
            links.setDevName(String.valueOf(r.get(1)));
            links.setDevIp(String.valueOf(r.get(2)));
            links.setPeerName(String.valueOf(r.get(3)));
            links.setPeerIp(String.valueOf(r.get(4)));
            list.add(links);
        }
        physTopolinksDao.save(list, orgId, userId);
    }

    @Override
    public void updateLinks(User user, List<Integer> orgIds, Integer creatorId) {
        // 同步链路数据
        physTopoLinksService.updateSyncLinks(user, orgIds, creatorId, 1);
    }

    @Override
    public void updateManualLinks(User user, List<Integer> orgIds, Integer creatorId) {
        physTopoLinksService.updateSyncLinks(user, orgIds, creatorId, 2);
    }

    @Override
    public void updateSyncLinks(User user, List<Integer> orgIds, Integer creatorId, Integer type) {
        // 获取所有物理拓扑图
        List<PhysTopology> physTopoList = physTopoService.getPhysTopoList(orgIds, creatorId);
        if (CollectionUtils.isEmpty(physTopoList)) {
            physTopoList = Lists.newArrayList();
        }
        // 查询物理拓扑线路中，LLDP存在的链路
        long startTime = System.currentTimeMillis();
        List<SnmpDevInfo> objects = new LinkedList<>();
        List<Integer> physTopoIds = physTopoList.stream().map(PhysTopology::getId).collect(Collectors.toList());
        if (!CollectionUtils.isEmpty(physTopoIds)) {
            // 获取拓扑图中所有对象
            objects = physTopoService.queryDevByTopoId(physTopoIds);
        }
        List<SnmpDevInfo> distinctList = objects.stream()
                .distinct()
                .collect(Collectors.toList());
        logger.info("查询 updateLinks 时间：{}", System.currentTimeMillis() - startTime);
        if (Objects.isNull(type)) {
            type = 1;
        }
        // 同步链路数据
        if (type == 1) {
            physTopoLinksService.getInsave(distinctList, orgIds);
        } else if (type == 2) {
            physTopoLinksService.getInsaveManual(distinctList, orgIds);
        }
    }


    @Override
    public Integer getLinksByIP(String devip, String peerip, String devPortId, String peerPortId, List<Integer> orgIds, Integer creatorId) {
        return physTopolinksDao.getLinksByIPAndPort(devip, peerip, devPortId, peerPortId, orgIds, creatorId);
    }

    @Override
    public String getPortById(String peerPortId) {
        return physTopolinksDao.getPortById(peerPortId);
    }

    @Override
    public Integer getSetting(Integer orgId) {
        return (physTopolinksDao.getSetting(orgId) == null) ? null : physTopolinksDao.getSetting(orgId).getSetting();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Integer updatePhysTopoSetting(Integer data, Integer orgId) {
        PhySetting setting = physTopolinksDao.getSetting(orgId);
        if (ObjectUtils.isEmpty(setting)) {
            if (ObjectUtils.isEmpty(data)) {
                // 默认自动同步
                data = 0;
            }
            return physTopolinksDao.insertSetting(data, orgId);
        } else {
            if (setting.getSetting() == null) {
                // 默认自动同步
                data = 0;
            }
            return physTopolinksDao.updateSetting(data, orgId);
        }
    }

    @Override
    public String getLinksByPortId(Integer devId, Integer peerId, String devPortId, String peerPortId, String orgId) {
        return physTopolinksDao.getLinksByPortId(devId, peerId, devPortId, peerPortId, orgId);
    }

    @Override
    public String getPortInfoById(String portId) {
        return physTopolinksDao.getPortInfoById(portId);
    }

    @Override
    public void saveNodeListLoc(VNodesLocs nodeList) {
        List<VNodesVo> nodesVos = nodeList.getNodesVos();
        DecimalFormat df = new DecimalFormat("######0.00");
        List<PhysicTopoTask> list = physTopolinksDao.findTopoTaskBytopoId(nodeList.getTopoId(), null);
        List<PhysicTopoTask> tasks = new ArrayList<>();
        for (int i = 0; i < list.size(); i++) {
            for (int j = 0; j < nodesVos.size(); j++) {
                if (list.get(i).getTaskId() == Integer.parseInt(nodesVos.get(j).getId())) {
                    PhysicTopoTask task = new PhysicTopoTask();
                    task.setId(list.get(i).getId());
                    task.setTaskId(list.get(i).getTaskId());
                    task.setTopoId(list.get(i).getTopoId());
                    task.setLocX(Double.parseDouble(df.format(nodesVos.get(j).getLocX())));
                    task.setLocY(Double.parseDouble(df.format(nodesVos.get(j).getLocY())));
                    tasks.add(task);
                }
            }
        }
        for (PhysicTopoTask task : tasks) {
            List<PhysicTopoTask> taskList = physTopolinksDao.findTopoTaskBytopoId(String.valueOf(task.getTopoId()), task.getTaskId());
            if (taskList.size() > 0) {
                Integer locx = task.getLocX() != null ? task.getLocX().intValue() : null;
                Integer locy = task.getLocY() != null ? task.getLocY().intValue() : null;
                physTopolinksDao.updateTopoTask(task.getTopoId(), task.getTaskId(), locx, locy);
            }
        }
        // physTopolinksDao.replaceNodeListLoc(tasks);
        if (nodesVos != null && nodesVos.size() > 0 && nodesVos.get(0).getDefLoc() == 0) {
            physTopolinksDao.updateTopoTaskLoc(nodeList.getTopoId());
        }
    }

    @Override
    public VExcel checkdataList(List<Object> title, List<List<Object>> excleList) {
        title.add(localeMessage.getMessage("phytopo.error"));
        VExcel excelPojo = new VExcel();
        List<List<Object>> repeatVoList = new ArrayList<>();
        List<List<Object>> completeList = new ArrayList<>();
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

    public static String replaceBlank(String str) {
        String s = "";
        if (str != null) {
            Matcher m = P3.matcher(str);
            s = m.replaceAll("");
        }
        return s;
    }

    public List<Object> checkdata(List<Object> title, List<Object> data) {

        Object obj = data.get(0);

        Object obj1 = data.get(1);
        if (obj1 == null || "".equals(String.valueOf(obj1))) {
            data.add("[" + title.get(1) + "]" + localeMessage.getMessage("phytopo.notEmpty"));
            return null;
        } else if (String.valueOf(obj1).length() > FIGURE_128) {
            data.add("[" + title.get(1) + "]" + localeMessage.getMessage("phytopo.notEmpty"));
            return null;
        }

        Object obj2 = data.get(2);
        if (obj2 == null || "".equals(String.valueOf(obj2))) {
            data.add("[" + title.get(2) + "]" + localeMessage.getMessage("phytopo.notEmpty"));
            return null;
        } else if (!isIp(String.valueOf(obj2))) {
            data.add("[" + title.get(2) + "]" + localeMessage.getMessage("phytopo.length128"));
            return null;
        }
        Object obj3 = data.get(3);
        if (obj3 == null || "".equals(String.valueOf(obj3))) {
            data.add("[" + title.get(3) + "]" + localeMessage.getMessage("phytopo.notEmpty"));
            return null;
        } else if (String.valueOf(obj3).length() > FIGURE_128) {
            data.add("[" + title.get(1) + "]" + localeMessage.getMessage("phytopo.length128"));
            return null;
        }


        Object obj4 = data.get(4);
        if (obj4 == null || "".equals(String.valueOf(obj4))) {
            data.add("[" + title.get(4) + "]" + localeMessage.getMessage("phytopo.notEmpty"));
            return null;
        } else if (!isIp(String.valueOf(obj4))) {
            data.add("[" + title.get(4) + "]" + localeMessage.getMessage("phytopo.dataIllegal"));
            return null;
        }
        Integer links = physTopolinksDao.getLinksByIP(obj2.toString(), obj4.toString(), null, null);
        if (links > 0) {
            data.add(localeMessage.getMessage("phytopo.deviceExist"));
            return null;
        }

        return data;
    }

    public static boolean isIp(String ip) {
        return IPPoolUtil.isIp(ip);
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
        String filename = "fileTemplate/physLinksTem.xlsx";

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
    public boolean checkTitleList(List<Object> titleList) throws IOException {
        List<String> titleTemplateList = getTitleList();

        if (titleList == null || titleList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("phytopo.templateNotFound"));
        }
        if (titleTemplateList == null || titleTemplateList.size() == 0) {
            throw new ParamException(localeMessage.getMessage("phytopo.uploadedIncorrect"));
        }
        if (titleList.size() != titleTemplateList.size()) {
            throw new ParamException(localeMessage.getMessage("phytopo.uploadedIncorrect"));
        }

        for (int i = 0; i < titleTemplateList.size(); i++) {
            if (titleList.get(i) == null || !titleTemplateList.get(i).equals(String.valueOf(titleList.get(i)))) {
                return false;
            }
        }

        return true;
    }


    @Override
    public int getPhysTopoLinkById(Long id) {

        return physTopolinksDao.getById(id);
    }

    @Override
    public PhysTopoLinks getLinkById(Long id) {

        return physTopolinksDao.getLinkById(id);
    }

    @Override
    public Integer getPhysLinksByIds(String[] idss) {

        return physTopolinksDao.getPhysLinksByIds(idss);
    }

    @Override
    public List<Map<String, String>> queryDevPort(Integer devId, Integer type, String portId) {
        List<Map<String, String>> devPortList = physTopolinksDao.queryDevPort(devId);

        /*if(null != type){
            if(1 == type){
                linksPort = physTopolinksDao.findLinksPortIdByDevId(devId);
            }else if(2 == type){
                linksPort = physTopolinksDao.findLinksPortIdByPeerId(devId);
            }
        }*/
        return devPortList;
        // 2025年5月16日15:30:34 修改BUG 24532 【v4.7.3】【拓扑管理-物理拓扑】新建和修改线路时，选择设备的端口应该支持被重复选择。
        // 取消下面的代码。允许重复的添加与选择
//        List<String> linksPort = new ArrayList<>();
//        List<String> linksPortOne = physTopolinksDao.findLinksPortIdByDevId(devId + "");
//        List<String> linksPortTwo = physTopolinksDao.findLinksPortIdByPeerId(devId + "");
//        if (null != linksPortOne && linksPortOne.size() > 0) {
//            linksPort.addAll(linksPortOne);
//        }
//        if (null != linksPortTwo && linksPortTwo.size() > 0) {
//            linksPort.addAll(linksPortTwo);
//        }
//        List<Map<String, String>> resDevPortList = new ArrayList<>();
//        for (Map<String, String> devPort : devPortList) {
//            if (null != devPort.get("portid")) {
//                if (linksPort.contains(String.valueOf(devPort.get("portid")))) {
//                    if (StringUtils.isNotBlank(portId) && String.valueOf(devPort.get("portid")).equals(portId)) {
//                        resDevPortList.add(devPort);
//                    }
//                    continue;
//                }
//            }
//            resDevPortList.add(devPort);
//        }
//        return resDevPortList;

    }


}
