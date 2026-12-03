package com.wdkj.plugs.nodequality.handle;

import cn.hutool.core.map.MapUtil;
import com.google.common.collect.Lists;
import com.wdkj.plugs.model.bo.NodeQualityEventListQuery;
import com.wdkj.plugs.model.bo.NodeQualityListQuery;
import com.wdkj.plugs.model.vo.VNodeQualityEventInfo;
import com.wdkj.plugs.nodequality.dao.mysql.INodeQualityDao;
import com.wdkj.plugs.nodequality.dao.mysql.INodeQualityTargetNumberDao;
import com.wdkj.plugs.utils.constant.BaseConstant;
import com.wdkj.plugs.utils.date.DateUtil;
import jakarta.annotation.Resource;
import org.apache.commons.lang3.StringUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2025/9/9
 * 描述：
 */
@Service
public class NodeQualityServiceHandle {

    private static Logger logger = LoggerFactory.getLogger(NodeQualityServiceHandle.class);
    @Resource
    private INodeQualityDao nodeQualityDao;

    @Resource
    private INodeQualityTargetNumberDao nodeQualityTargetNumberDao;


    public Map<Integer, Object> getLinkAlarmIdList(NodeQualityListQuery query) {

        Map<Integer, Object> dataMap = new LinkedHashMap<>();
        CompletableFuture<List<Map<String, Object>>> linkEngineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> list = nodeQualityDao.getLinkEngineAlarmIdListMap(query);
            logger.info("查询link信息耗时 -- getLinkEngineAlarmIdListMap:{}", (System.currentTimeMillis() - start));
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });

        CompletableFuture<List<Map<String, Object>>> linkEngineHistoryAlarmFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> list = nodeQualityDao.getLinkEngineAlarmHistoryIdListMap(query);
            logger.info("查询link信息耗时 -- getLinkEngineAlarmHistoryIdListMap:{}", (System.currentTimeMillis() - start));
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });

        CompletableFuture.allOf(linkEngineAlarmFuture, linkEngineHistoryAlarmFuture).join();
        try {
            List<Map<String, Object>> result = Lists.newLinkedList();

            List<Map<String, Object>> list = linkEngineAlarmFuture.get();
            List<Map<String, Object>> list2 = linkEngineHistoryAlarmFuture.get();
            result.addAll(list);
            result.addAll(list2);
            //  link_id 进行分组 。
            Map<String, List<Map<String, Object>>> maps = result.stream().collect(Collectors.groupingBy(data -> MapUtil.getStr(data, "linkId", "-1")));
            maps.forEach((key, datas) -> {
                dataMap.put(Integer.valueOf(key), datas.stream().map(data -> MapUtil.getStr(data, "eventIds", "")).collect(Collectors.joining(",")));
            });
            return dataMap;

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    public Map<Integer, Object> getLinkEventIdList(NodeQualityListQuery query) {

        Map<Integer, Object> dataMap = new LinkedHashMap<>();

        CompletableFuture<List<Map<String, Object>>> linkEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> list = nodeQualityDao.getLinkEngineEventIdListMap(query);
            logger.info("查询link信息耗时 -- getLinkEngineEventIdListMap:{}", (System.currentTimeMillis() - start));
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });
        CompletableFuture<List<Map<String, Object>>> linkEngineEventHistoryFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<Map<String, Object>> list = nodeQualityDao.getLinkEngineEventHistoryIdListMap(query);
            logger.info("查询link信息耗时 -- getLinkEngineEventHistoryIdListMap:{}", (System.currentTimeMillis() - start));
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });
        CompletableFuture.allOf(linkEngineEventFuture, linkEngineEventHistoryFuture).join();
        try {
            List<Map<String, Object>> result = Lists.newLinkedList();

            List<Map<String, Object>> list = linkEngineEventFuture.get();
            List<Map<String, Object>> list2 = linkEngineEventHistoryFuture.get();
            result.addAll(list);
            result.addAll(list2);
            //  link_id 进行分组 。
            Map<String, List<Map<String, Object>>> maps = result.stream().collect(Collectors.groupingBy(data -> MapUtil.getStr(data, "linkId", "-1")));
            maps.forEach((key, datas) -> {
                dataMap.put(Integer.valueOf(key), datas.stream().map(data -> MapUtil.getStr(data, "eventIds", "")).collect(Collectors.joining(",")));
            });
            return dataMap;
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }


        // group by link_id ,
//        List<VLinkEventIdsInfo> result = Lists.newLinkedList();
//        long queryStartTimeLong = System.currentTimeMillis();
//        List<VLinkEventIdsInfo> list = nodeQualityDao.getLinkEngineEventIdList(query);
//        logger.error("查询事件数据耗时 LinkEngineEventId --:" + (System.currentTimeMillis() - queryStartTimeLong));
//        if (!CollectionUtils.isEmpty(list)) {
//            result.addAll(list);
//        }
//        queryStartTimeLong = System.currentTimeMillis();
//        list = nodeQualityDao.getLinkEngineEventHistoryIdList(query);
//        logger.error("查询事件数据耗时 LinkEngineHistoryEventId --:" + (System.currentTimeMillis() - queryStartTimeLong));
//        if (!CollectionUtils.isEmpty(list)) {
//            result.addAll(list);
//        }
//        if (CollectionUtils.isEmpty(result)) {
//            return result;
//        }
//        List<VLinkEventIdsInfo> dataMap = Lists.newLinkedList();
//        //  link_id 进行分组 ，
//        result.stream().collect(Collectors.groupingBy(VLinkEventIdsInfo::getLinkId)).forEach((key, datas) -> {
//
//            VLinkEventIdsInfo vLinkEventIdsInfo = new VLinkEventIdsInfo();
//            vLinkEventIdsInfo.setLinkId(key);
//            vLinkEventIdsInfo.setEventIds(datas.stream().map(VLinkEventIdsInfo::getEventIds).collect(Collectors.joining(",")));
//            dataMap.add(vLinkEventIdsInfo);
//        });
//        return dataMap;
    }

    public List<VNodeQualityEventInfo> getTaskEventList(NodeQualityEventListQuery query, Integer type, List<String> eventIds, Integer beokenType, Integer degradationType, Integer loseType) {
        List<VNodeQualityEventInfo> result = Lists.newLinkedList();
        List<VNodeQualityEventInfo> list = nodeQualityDao.getTaskEngineEventList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }
        list = nodeQualityDao.getTaskEngineEventHistoryList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }

        if (CollectionUtils.isEmpty(result)) {
            return result;
        }
        sort(query, result);
        return result;
    }


    public List<VNodeQualityEventInfo> getTaskEventListTemp(NodeQualityEventListQuery query, Integer type, List<String> eventIds, Integer beokenType, Integer degradationType, Integer loseType) {
        List<VNodeQualityEventInfo> result = Lists.newLinkedList();
        // 异步执行
        //查询拨测任务信息
        CompletableFuture<Map<Integer, Integer>> dialTaskConfigTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, Integer> dialTaskConfigTypeMap = new LinkedHashMap<>();
            List<VNodeQualityEventInfo> dialTaskConfigTypes = nodeQualityDao.findDialTaskConfigTypesByTaskId(query.getTaskIds());
            if (!CollectionUtils.isEmpty(dialTaskConfigTypes)) {
                dialTaskConfigTypeMap = dialTaskConfigTypes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getTaskId, VNodeQualityEventInfo::getTaskType));
                logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
                return dialTaskConfigTypeMap;
            }
            return dialTaskConfigTypeMap;
        });
        //查询路径数据信息
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VNodeQualityEventInfo> engineRouteMap = new LinkedHashMap<>();
            List<VNodeQualityEventInfo> engineRoutes = nodeQualityDao.findEngineRouteByTaskId(query.getTaskIds());
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                engineRouteMap = engineRoutes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getLinkId, route -> route));
                logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
                return engineRouteMap;
            }
            return engineRouteMap;
        });
        long startTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getStartTime()) : null;
        long endTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getEndTime()) : null;
        query.setStartTimeLong(startTime);
        query.setEndTimeLong(endTime);
        //查询任务实时表数据信息
        CompletableFuture<List<VNodeQualityEventInfo>> vTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> vTaskEventInfos = new LinkedList<>();
            if (CollectionUtils.isEmpty(eventIds)) {
                return vTaskEventInfos;
            }
            List<VNodeQualityEventInfo> dbVTaskEventInfos = new LinkedList<>();
            if (eventIds.size() > 1000) {
                dbVTaskEventInfos = nodeQualityDao.getTaskEngineEventList(query, type, null, beokenType, degradationType, loseType);
            } else {
                dbVTaskEventInfos = nodeQualityDao.getTaskEngineEventList(query, type, eventIds, beokenType, degradationType, loseType);
            }
            if (!CollectionUtils.isEmpty(dbVTaskEventInfos)) {
                vTaskEventInfos.addAll(dbVTaskEventInfos);
                logger.info("查询任务实时表数据信息耗时=" + (System.currentTimeMillis() - start));
                return vTaskEventInfos;
            }
            return vTaskEventInfos;
        });
        //查询任务历史表数据信息
        CompletableFuture<List<VNodeQualityEventInfo>> historyVTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> historyVTaskEventInfos = new LinkedList<>();
            if (CollectionUtils.isEmpty(eventIds)) {
                return historyVTaskEventInfos;
            }
            List<VNodeQualityEventInfo> dbHistoryVTaskEventInfos = new LinkedList<>();
            if (eventIds.size() > 1000) {
                dbHistoryVTaskEventInfos = nodeQualityDao.getTaskEngineEventHistoryList(query, type, null, beokenType, degradationType, loseType);
            } else {
                dbHistoryVTaskEventInfos = nodeQualityDao.getTaskEngineEventHistoryList(query, type, eventIds, beokenType, degradationType, loseType);
            }
            if (!CollectionUtils.isEmpty(dbHistoryVTaskEventInfos)) {
                historyVTaskEventInfos.addAll(dbHistoryVTaskEventInfos);
                logger.info("查询任务历史表数据信息耗时=" + (System.currentTimeMillis() - start));
                return historyVTaskEventInfos;
            }
            return historyVTaskEventInfos;
        });

        // 等待查询完成
        CompletableFuture.allOf(dialTaskConfigTypeMapFuture, engineRouteMapFuture, vTaskEventInfosFuture, historyVTaskEventInfosFuture).join();
        Map<Integer, Integer> dialTaskConfigTypeMap;
        Map<Integer, VNodeQualityEventInfo> engineRouteMap;
        List<VNodeQualityEventInfo> vTaskEventInfos;
        List<VNodeQualityEventInfo> historyVTaskEventInfos;
        try {
            dialTaskConfigTypeMap = dialTaskConfigTypeMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();
            vTaskEventInfos = vTaskEventInfosFuture.get();
            historyVTaskEventInfos = historyVTaskEventInfosFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if (eventIds.size() > 1000) {
            if (!CollectionUtils.isEmpty(vTaskEventInfos)) {
                List<VNodeQualityEventInfo> vTaskEventInfosNew = vTaskEventInfos.stream().filter(vNodeQualityEventInfo -> {
                    Integer eventId = vNodeQualityEventInfo.getId();
                    if (Objects.nonNull(eventId)) {
                        return eventIds.contains(String.valueOf(eventId));
                    }
                    return false;
                }).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(vTaskEventInfosNew)) {
                    result.addAll(vTaskEventInfosNew);
                }
            }
            if (!CollectionUtils.isEmpty(historyVTaskEventInfos)) {
                List<VNodeQualityEventInfo> historyVTaskEventInfosNew = historyVTaskEventInfos.stream().filter(vNodeQualityEventInfo -> {
                    Integer eventId = vNodeQualityEventInfo.getId();
                    if (Objects.nonNull(eventId)) {
                        return eventIds.contains(String.valueOf(eventId));
                    }
                    return false;
                }).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(historyVTaskEventInfosNew)) {
                    result.addAll(historyVTaskEventInfosNew);
                }
            }
        } else {
            if (!CollectionUtils.isEmpty(vTaskEventInfos)) {
                result.addAll(vTaskEventInfos);
            }
            if (!CollectionUtils.isEmpty(historyVTaskEventInfos)) {
                result.addAll(historyVTaskEventInfos);
            }
        }

        /*List<VNodeQualityEventInfo> list = nodeQualityDao.getTaskEngineEventList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }
        list = nodeQualityDao.getTaskEngineEventHistoryList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }*/

        if (CollectionUtils.isEmpty(result)) {
            return result;
        }
        result.stream().forEach(item -> {
            item.setTaskType(dialTaskConfigTypeMap.getOrDefault(item.getBizDataId(), null));
            VNodeQualityEventInfo engineRoute = engineRouteMap.get(item.getLinkId());
            if (null != engineRoute) {
                item.setDevIp(engineRoute.getDevIp());
                item.setDataSource(engineRoute.getDataSource());
                item.setSourceIp(engineRoute.getSourceIp());
                item.setDestIp(engineRoute.getDestIp());
            }
        });
        sort(query, result);
        return result;
    }

    public List<VNodeQualityEventInfo> getTaskAlarmtList(NodeQualityEventListQuery query, Integer type, List<String> eventIds, Integer beokenType, Integer degradationType, Integer loseType) {
        List<VNodeQualityEventInfo> result = Lists.newLinkedList();
        List<VNodeQualityEventInfo> list = nodeQualityDao.getTaskEngineAlarmtList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }
        list = nodeQualityDao.getTaskEngineAlarmtHistoryList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }

        if (CollectionUtils.isEmpty(result)) {
            return result;
        }

        sort(query, result);
        return result;


    }


    public List<VNodeQualityEventInfo> getTaskAlarmtListTemp(NodeQualityEventListQuery query, Integer type, List<String> eventIdsList, Integer beokenType, Integer degradationType, Integer loseType) {
        List<VNodeQualityEventInfo> result = Lists.newLinkedList();
        List<Integer> eventIds;
        if(!CollectionUtils.isEmpty(eventIdsList)){
            eventIds = eventIdsList.stream().filter(StringUtils::isNotBlank).map(String::trim).map(Integer::valueOf).collect(Collectors.toList());
        } else {
            eventIds = new ArrayList<>();
        }
        // 异步执行
        //查询拨测任务信息
        CompletableFuture<Map<Integer, Integer>> dialTaskConfigTypeMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, Integer> dialTaskConfigTypeMap = new LinkedHashMap<>();
            List<VNodeQualityEventInfo> dialTaskConfigTypes = nodeQualityDao.findDialTaskConfigTypesByTaskId(query.getTaskIds());
            if (!CollectionUtils.isEmpty(dialTaskConfigTypes)) {
                dialTaskConfigTypeMap = dialTaskConfigTypes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getTaskId, VNodeQualityEventInfo::getTaskType));
                logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
                return dialTaskConfigTypeMap;
            }
            logger.info("查询拨测任务信息耗时=" + (System.currentTimeMillis() - start));
            return dialTaskConfigTypeMap;
        });
        //查询路径数据信息
        CompletableFuture<Map<Integer, VNodeQualityEventInfo>> engineRouteMapFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            Map<Integer, VNodeQualityEventInfo> engineRouteMap = new LinkedHashMap<>();
            List<VNodeQualityEventInfo> engineRoutes = nodeQualityDao.findEngineRouteByTaskId(query.getTaskIds());
            if (!CollectionUtils.isEmpty(engineRoutes)) {
                engineRouteMap = engineRoutes.stream().collect(Collectors.toMap(VNodeQualityEventInfo::getLinkId, route -> route));
                logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
                return engineRouteMap;
            }
            logger.info("查询路径数据信息耗时=" + (System.currentTimeMillis() - start));
            return engineRouteMap;
        });
        long startTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getStartTime()) : null;
        long endTime = StringUtils.isNotBlank(query.getStartTime()) ? DateUtil.dateToStampTwo(query.getEndTime()) : null;
        query.setStartTimeLong(startTime);
        query.setEndTimeLong(endTime);
        //查询任务实时表数据信息
        CompletableFuture<List<VNodeQualityEventInfo>> vTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> vTaskEventInfos = new LinkedList<>();
            if (CollectionUtils.isEmpty(eventIds)) {
                return vTaskEventInfos;
            }
            List<VNodeQualityEventInfo> dbVTaskEventInfos = new LinkedList<>();
            if (eventIds.size() > 1000) {
                dbVTaskEventInfos = nodeQualityDao.getTaskEngineAlarmtList(query, type, null, beokenType, degradationType, loseType);
            } else {
                dbVTaskEventInfos = nodeQualityDao.getTaskEngineAlarmtList(query, type, eventIds, beokenType, degradationType, loseType);
            }
            logger.info("查询任务实时表数据信息耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(dbVTaskEventInfos)) {
                vTaskEventInfos.addAll(dbVTaskEventInfos);
                return vTaskEventInfos;
            }
            return vTaskEventInfos;
        });
        //查询任务历史表数据信息
        CompletableFuture<List<VNodeQualityEventInfo>> historyVTaskEventInfosFuture = CompletableFuture.supplyAsync(() -> {
            long start = System.currentTimeMillis();
            List<VNodeQualityEventInfo> historyVTaskEventInfos = new LinkedList<>();
            if (CollectionUtils.isEmpty(eventIds)) {
                return historyVTaskEventInfos;
            }
            List<VNodeQualityEventInfo> dbHistoryVTaskEventInfos = new LinkedList<>();
            if (eventIds.size() > 1000) {
                dbHistoryVTaskEventInfos = nodeQualityDao.getTaskEngineAlarmtHistoryList(query, type, null, beokenType, degradationType, loseType);
            } else {
                dbHistoryVTaskEventInfos = nodeQualityDao.getTaskEngineAlarmtHistoryList(query, type, eventIds, beokenType, degradationType, loseType);
            }
            logger.info("查询任务历史表数据信息耗时=" + (System.currentTimeMillis() - start));
            if (!CollectionUtils.isEmpty(dbHistoryVTaskEventInfos)) {
                historyVTaskEventInfos.addAll(dbHistoryVTaskEventInfos);
                return historyVTaskEventInfos;
            }
            return historyVTaskEventInfos;
        });

        // 等待查询完成
        CompletableFuture.allOf(dialTaskConfigTypeMapFuture, engineRouteMapFuture, vTaskEventInfosFuture, historyVTaskEventInfosFuture).join();
        Map<Integer, Integer> dialTaskConfigTypeMap;
        Map<Integer, VNodeQualityEventInfo> engineRouteMap;
        List<VNodeQualityEventInfo> vTaskEventInfos;
        List<VNodeQualityEventInfo> historyVTaskEventInfos;
        try {
            dialTaskConfigTypeMap = dialTaskConfigTypeMapFuture.get();
            engineRouteMap = engineRouteMapFuture.get();
            vTaskEventInfos = vTaskEventInfosFuture.get();
            historyVTaskEventInfos = historyVTaskEventInfosFuture.get();
        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
        if (CollectionUtils.isEmpty(eventIds)) {
            return result;
        }
        if (eventIds.size() > 1000) {
            if (!CollectionUtils.isEmpty(vTaskEventInfos)) {
                List<VNodeQualityEventInfo> vTaskEventInfosNew = vTaskEventInfos.stream().filter(vNodeQualityEventInfo -> {
                    Integer eventId = vNodeQualityEventInfo.getId();
                    if (Objects.nonNull(eventId)) {
                        return eventIds.contains(String.valueOf(eventId));
                    }
                    return false;
                }).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(vTaskEventInfosNew)) {
                    result.addAll(vTaskEventInfosNew);
                }
            }
            if (!CollectionUtils.isEmpty(historyVTaskEventInfos)) {
                List<VNodeQualityEventInfo> historyVTaskEventInfosNew = historyVTaskEventInfos.stream().filter(vNodeQualityEventInfo -> {
                    Integer eventId = vNodeQualityEventInfo.getId();
                    if (Objects.nonNull(eventId)) {
                        return eventIds.contains(String.valueOf(eventId));
                    }
                    return false;
                }).collect(Collectors.toList());
                if (!CollectionUtils.isEmpty(historyVTaskEventInfosNew)) {
                    result.addAll(historyVTaskEventInfosNew);
                }
            }
        } else {
            if (!CollectionUtils.isEmpty(vTaskEventInfos)) {
                result.addAll(vTaskEventInfos);
            }
            if (!CollectionUtils.isEmpty(historyVTaskEventInfos)) {
                result.addAll(historyVTaskEventInfos);
            }
        }
        /*List<VNodeQualityEventInfo> list = nodeQualityDao.getTaskEngineAlarmtList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }
        list = nodeQualityDao.getTaskEngineAlarmtHistoryList(query, type, null, beokenType, degradationType, loseType);
        if (!CollectionUtils.isEmpty(list)) {
            list = list.stream().filter(vNodeQualityEventInfo -> {
                Integer eventId = vNodeQualityEventInfo.getId();
                if (Objects.nonNull(eventId)) {
                    return eventIds.contains(String.valueOf(eventId));
                }
                return false;
            }).collect(Collectors.toList());
            result.addAll(list);
        }*/

        if (CollectionUtils.isEmpty(result)) {
            return result;
        }
        result.stream().forEach(item -> {
            item.setTaskType(dialTaskConfigTypeMap.getOrDefault(item.getBizDataId(), null));
            VNodeQualityEventInfo engineRoute = engineRouteMap.get(item.getLinkId());
            if (null != engineRoute) {
                item.setDevIp(engineRoute.getDevIp());
                item.setDataSource(engineRoute.getDataSource());
                item.setSourceIp(engineRoute.getSourceIp());
                item.setDestIp(engineRoute.getDestIp());
            }
        });

        sort(query, result);
        return result;


    }

    private void sort(NodeQualityEventListQuery query, List<VNodeQualityEventInfo> result) {
        // 获取排序字段信息
        Comparator<VNodeQualityEventInfo> comparator = null;

        if (StringUtils.isNotBlank(query.getEventDurationOrder()) &&
                StringUtils.equalsAnyIgnoreCase(query.getEventDurationOrder(), "asc", "desc")) {
            boolean ascSort = StringUtils.equalsIgnoreCase("asc", query.getEventDurationOrder());

            comparator = (o1, o2) -> {
                Long startTs1 = Objects.isNull(o1.getDurationOfTime()) ? 0 : o1.getDurationOfTime();
                Long startTs2 = Objects.isNull(o2.getDurationOfTime()) ? 0 : o2.getDurationOfTime();
                if (ascSort) {
                    return startTs1.compareTo(startTs2);
                } else {
                    return startTs2.compareTo(startTs1);
                }
            };
        } else {

            Boolean[] descSort = new Boolean[]{true};
            if (StringUtils.isNotBlank(query.getLastEventTimeOrder())) {
                boolean b = StringUtils.equalsAnyIgnoreCase(query.getLastEventTimeOrder(), "asc", "desc");
                if (b) {
                    descSort[0] = StringUtils.equalsIgnoreCase("desc", query.getLastEventTimeOrder());
                }
            }
            // 默认按照 StartTs desc
            comparator = (o1, o2) -> {
                Long startTs1 = o1.getStartTsLong();
                Long startTs2 = o2.getStartTsLong();
                if (descSort[0]) {
                    return startTs2.compareTo(startTs1);
                } else {
                    return startTs1.compareTo(startTs2);
                }
            };
        }
        if (comparator != null) {
            Collections.sort(result, comparator);
        }
    }


    public Map<String, Map<String, Object>> findAllAlarmEngineEventByIds(List<String> eventIds, Long startTimeLong, Long endTimeLong) {

        Map<Integer, Map<String, Object>> engineEventDataAllMap = new LinkedHashMap<>();

        CompletableFuture<List<Map<String, Object>>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
            long queryStartTimeLong = System.currentTimeMillis();
            List<Map<String, Object>> allEngineEventData = nodeQualityDao.findEngineEventDataMap(startTimeLong, endTimeLong);
            logger.info("查询故障数据-- findEngineEventDataMap 耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
            return allEngineEventData;
        });

        CompletableFuture<List<Map<String, Object>>> historyEngineEventFuture = CompletableFuture.supplyAsync(() -> {
            long queryStartTimeLong = System.currentTimeMillis();
            List<Map<String, Object>> allEngineEventDataHistory = nodeQualityDao.findHistoryEngineEventDataMap(startTimeLong, endTimeLong);
            logger.info("查询故障数据-- findHistoryEngineEventDataMap 耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
            return allEngineEventDataHistory;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineEventFuture, historyEngineEventFuture).join();
        try {
            List<Map<String, Object>> allEngineEventData = engineEventFuture.get();
            List<Map<String, Object>> allEngineEventDataHistory = historyEngineEventFuture.get();

            if (!CollectionUtils.isEmpty(allEngineEventData)) {
                allEngineEventData.forEach(data -> {
                    Integer eventId = MapUtil.getInt(data, "eventId", -1);
                    engineEventDataAllMap.put(eventId, data);
                });
            }
            if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
                allEngineEventDataHistory.forEach(data -> {
                    Integer eventId = MapUtil.getInt(data, "eventId", -1);
                    engineEventDataAllMap.put(eventId, data);
                });
            }

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }


        // 先查询事件
//        List<VNodeQualityEventInfo> allEngineEventData = nodeQualityDao.findEngineEventData(startTimeLong, endTimeLong);
//        List<VNodeQualityEventInfo> allEngineEventDataHistory = nodeQualityDao.findHistoryEngineEventData(startTimeLong, endTimeLong);
//        Map<Integer, VNodeQualityEventInfo> engineEventDataAllMap = new HashMap<>(255);
//        if (!CollectionUtils.isEmpty(allEngineEventData)) {
//            allEngineEventData.forEach(vNodeQualityEventInfo -> {
//                engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
//            });
//        }
//        if (!CollectionUtils.isEmpty(allEngineEventDataHistory)) {
//            allEngineEventDataHistory.forEach(vNodeQualityEventInfo -> {
//                engineEventDataAllMap.put(vNodeQualityEventInfo.getEventId(), vNodeQualityEventInfo);
//            });
//        }

        if (CollectionUtils.isEmpty(engineEventDataAllMap)) {
            return Collections.EMPTY_MAP;
        }
        Function<Integer, Map<String, Object>> function = new Function<Integer, Map<String, Object>>() {
            @Override
            public Map<String, Object> apply(Integer eventId) {
                return engineEventDataAllMap.get(eventId);
            }
        };

        //第二步根据事件类型查询告警故障表engine_alarm_derive ， 分页查询
        List<Integer> eventAll = Lists.newArrayList(engineEventDataAllMap.keySet());
        return queryEngineAlarmDeriveDataByEventIds(eventAll, function);
    }

    private Map<String, Map<String, Object>> queryEngineAlarmDeriveDataByEventIds(List<Integer> eventIdAll,
                                                                                  Function<Integer, Map<String, Object>> function) {

        List<String> eventIdDataMap = new ArrayList<>(50);
        Lists.partition(eventIdAll, BaseConstant.FIGURE_4000).forEach(ids -> {
            String eventIdStr = StringUtils.join(ids, ",");
            eventIdDataMap.add(eventIdStr);
        });
        Map<String, Map<String, Object>> dataMap = new LinkedHashMap<>();
        CompletableFuture<List<Map<String, Object>>> engineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            List<Map<String, Object>> all = new LinkedList<>();
            eventIdDataMap.forEach(eventIdList -> {
                long queryStartTimeLong = System.currentTimeMillis();
                List<Map<String, Object>> allEngineAlarmDeriveData = nodeQualityDao.findEngineAlarmDeriveDataMapByEventIdStr(eventIdList);
                if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                    all.addAll(allEngineAlarmDeriveData);
                }
                logger.info("查询告警数据-- findEngineAlarmDeriveDataMap 耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
            });
            return all;
        });
        CompletableFuture<List<Map<String, Object>>> historyEngineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            List<Map<String, Object>> all = new LinkedList<>();
            eventIdDataMap.forEach(eventIdList -> {
                long queryStartTimeLong = System.currentTimeMillis();
                List<Map<String, Object>> allEngineAlarmDeriveDataHistory = nodeQualityDao.findHistoryEngineAlarmDeriveDataMapByEventIdStr(eventIdList);
                if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
                    all.addAll(allEngineAlarmDeriveDataHistory);
                }
                logger.info("查询告警数据-- findHistoryEngineAlarmDeriveDataMap 耗时:{}", (System.currentTimeMillis() - queryStartTimeLong));
            });

            return all;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineAlarmFuture, historyEngineAlarmFuture).join();
        try {
            List<Map<String, Object>> allEngineAlarmDeriveData = engineAlarmFuture.get();
            List<Map<String, Object>> allEngineAlarmDeriveDataHistory = historyEngineAlarmFuture.get();

            if (!CollectionUtils.isEmpty(allEngineAlarmDeriveData)) {
                allEngineAlarmDeriveData.forEach(data -> {
                    Integer eventId = MapUtil.getInt(data, "eventId", -1);
                    Map<String, Object> eventInfo = function.apply(eventId);
                    if (null != eventInfo) {
                        Integer alarmId = MapUtil.getInt(data, "id", -1);
                        eventInfo.put("id", alarmId);
                        dataMap.put(String.valueOf(alarmId), eventInfo);
                    }
                });

            }

            if (!CollectionUtils.isEmpty(allEngineAlarmDeriveDataHistory)) {
                allEngineAlarmDeriveDataHistory.forEach(data -> {
                    Map<String, Object> eventInfo = function.apply(MapUtil.getInt(data, "eventId", -1));
                    if (null != eventInfo) {
                        Integer alarmId = MapUtil.getInt(data, "id", -1);
                        eventInfo.put("id", alarmId);
                        dataMap.put(String.valueOf(alarmId), eventInfo);
                    }
                });
            }

            return dataMap;

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }

    public List<VNodeQualityEventInfo> getTaskEventListByTarget(NodeQualityEventListQuery query, Integer type, List<String> eventIds) {

        CompletableFuture<List<VNodeQualityEventInfo>> engineEventFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> list = nodeQualityTargetNumberDao.getTaskEngineEventList(query, type, eventIds);
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });
        CompletableFuture<List<VNodeQualityEventInfo>> engineEventHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> list = nodeQualityTargetNumberDao.getTaskEngineEventHistoryList(query, type, eventIds);
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineEventFuture, engineEventHistoryFuture).join();
        List<VNodeQualityEventInfo> engineAlarmList;
        List<VNodeQualityEventInfo> engineAlarmHistoryList;
        try {
            engineAlarmList = engineEventFuture.get();
            engineAlarmHistoryList = engineEventHistoryFuture.get();

            List<VNodeQualityEventInfo> result = Lists.newLinkedList();

            result.addAll(engineAlarmList);
            result.addAll(engineAlarmHistoryList);

            return result;

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }

    }

    public List<VNodeQualityEventInfo> getTaskAlarmtListByTarget(NodeQualityEventListQuery query, Integer type, List<String> eventIds) {

        CompletableFuture<List<VNodeQualityEventInfo>> engineAlarmFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> list = nodeQualityTargetNumberDao.getTaskEngineAlarmtList(query, type, eventIds);
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });
        CompletableFuture<List<VNodeQualityEventInfo>> engineAlarmHistoryFuture = CompletableFuture.supplyAsync(() -> {
            List<VNodeQualityEventInfo> list = nodeQualityTargetNumberDao.getTaskEngineAlarmtHistoryList(query, type, eventIds);
            if (CollectionUtils.isEmpty(list)) {
                return Collections.EMPTY_LIST;
            }
            return list;
        });

        // 等待查询完成
        CompletableFuture.allOf(engineAlarmFuture, engineAlarmHistoryFuture).join();
        List<VNodeQualityEventInfo> engineAlarmList;
        List<VNodeQualityEventInfo> engineAlarmHistoryList;
        try {
            engineAlarmList = engineAlarmFuture.get();
            engineAlarmHistoryList = engineAlarmHistoryFuture.get();

            List<VNodeQualityEventInfo> result = Lists.newLinkedList();

            result.addAll(engineAlarmList);
            result.addAll(engineAlarmHistoryList);
            return result;

        } catch (InterruptedException | ExecutionException e) {
            logger.error("查询执行异常", e);
            throw new RuntimeException("数据查询失败", e);
        }
    }
}
