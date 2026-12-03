/*
package com.wdkj.plugs.peertopeertopology.service.impl;

import com.google.common.collect.Lists;
import com.google.common.collect.Maps;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.PeertopeerMontageTopologyQuery;
import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.vo.GongHangIndexDataVo;
import com.wdkj.plugs.model.vo.VFaultIpVo;
import com.wdkj.plugs.model.vo.VNodeTopologyResult;
import com.wdkj.plugs.peertopeertopology.service.IPeertopeerTopologyService;
import com.wdkj.plugs.utils.enu.MessageEnum;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.util.CollectionUtils;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;

import java.io.IOException;
import java.util.*;
import java.util.concurrent.*;
import java.util.stream.Collectors;

*/
/**
 * 这种方式是启动线程后，执行其他代码，到合适的饿位置再
 *//*

public class PeertopeerTopologyThreadQuery {

    private static Logger logger = LoggerFactory.getLogger(PeertopeerTopologyThreadQuery.class);
    */
/**
     * 1定义一个线程池
     *//*

    private ThreadPoolExecutor executor;
    */
/**
     * 命名一个线程名称
     *//*

    private QueryCompletableFuture queryPeerToPeerCompletableFuture;
    */
/**
     * 2返回数据Map
     *//*

    private final ResultObjectMap<GongHangIndexDataVo> linkMap = new ResultObjectMap<>();
    */
/**
     * 2返回数据List
     *//*

    private final ResultObjectList<GongHangIndexDataVo> linkList = new ResultObjectList<>();

    */
/**
     * 注入需要执行的service包
     *//*

    @Autowired
    private IPeertopeerTopologyService peertopeerTopologyService;

    private ExecutorService threadPools = Executors.newFixedThreadPool(10);

    //在controller层或其他地方调用(示例1)
    */
/**
     *
     * 使用方式如下
     * PeertopeerTopologyThreadQuery peertopeerTopologyThreadQuery = new PeertopeerTopologyThreadQuery(peertopeerTopologyService);
     * peertopeerTopologyThreadQuery.handleConcurrentThreadsTwo(idsInt);
     * peertopeerTopologyThreadQuery.handleConcurrentThreadsThree(idsInt);
     *//*

    */
/*@PostMapping("/newGetRouteTopologys")
    
    public Result<List<GongHangIndexDataVo>> newGetRouteTopologys(@RequestBody PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery) {
        String ids = peertopeerMontageTopologyQuery.getIds();
        if(null == ids){
            return new Result<>(MessageEnum.PARAMETER_ERROR, localeMessage.getMessage("peertopeerTopology.IDCannotBeEmpty"));
        }
        long aa = System.currentTimeMillis();
        // 批量查询
        String[] split = ids.split(",");
        PeertopeerTopologyThreadQuery peertopeerTopologyThreadQuery = new PeertopeerTopologyThreadQuery(peertopeerTopologyService);
        List<Integer> idsInt = Arrays.asList(split).stream().map(id->Integer.parseInt(id)).collect(Collectors.toList());
        List<GongHangIndexDataVo> posts =  peertopeerTopologyThreadQuery.handleConcurrentThreadsTwo(idsInt);
        //或List<GongHangIndexDataVo> posts =  peertopeerTopologyThreadQuery.handleConcurrentThreadsThree(idsInt);

        long bb = System.currentTimeMillis();
        logger.info("bb-aa查询多个端对端时长=" + (bb - aa) );
        return new Result<>(MessageEnum.SUCCESS, posts);
    }*//*

    //在controller层或其他地方调用(示例2)
    */
/**
     * 当在一个整体逻辑中，在内部需要执行异步线程进行处理情况
     * 实现整体逻辑
     * 
     * @return
     *//*

    public VNodeTopologyResult getPathTopologyResult(){
        VNodeTopologyResult vNodeTopologyResult = new VNodeTopologyResult();
        //执行其他代码......
        //启动异步线程
        List<Integer> ids = new ArrayList<>();
        ids.add(1);
        PeertopeerTopologyThreadQuery query = new PeertopeerTopologyThreadQuery(peertopeerTopologyService,executor);
        query.handleConcurrentThreadsOne(ids);
        //执行其他代码......
        //调用线程返回结果,当线程还没执行完成时则等待线程执行完成
        Map<String, GongHangIndexDataVo> returnLinkMap = query.getLinkMap();
        //执行其他代码......

        return vNodeTopologyResult;
    }
    */
/**
     * 示例1:启动一个异步线程
     * 完整的调用线程示例如下
     * 这种场景是:整体代码执行很慢，可以把一些代码提取处理异步处理，其他代码执行同步进行，比如:路径拓扑展示，里面逻辑复杂，查询的数据很多
     * @return
     *//*

    public void handleConcurrentThreadsOne(List<Integer> ids) {
        //开启第一个异步任务
        this.queryPeerToPeerCompletableFuture = new QueryCompletableFuture(() -> {
            //1、查询链路参数（时延、丢包）
            List<GongHangIndexDataVo> gongHangIndexDataVos = peertopeerTopologyService.getALlPathLinkPara(ids);
            if (CollectionUtils.isEmpty(gongHangIndexDataVos)) {
                linkMap.setData(Maps.newHashMap());
                return;
            }
            Map<String, GongHangIndexDataVo> map = new HashMap<>(gongHangIndexDataVos.size());
            gongHangIndexDataVos.forEach(gongHangIndexDataVo -> {
                map.put(gongHangIndexDataVo.getPeertopeerTopologyId() + "_" + gongHangIndexDataVo.getDelay(), gongHangIndexDataVo);
            });
            linkMap.setData(map);
        });
    }
    */
/**
     * 调用线程返回结果,当线程还没执行完成时则等待线程执行完成
     * @return
     *//*

    public Map<String, GongHangIndexDataVo> getLinkMap() {
        if (Objects.nonNull(this.queryPeerToPeerCompletableFuture)) {
            try {
                //等待所有的异步任务全部完成
                CompletableFuture.allOf(this.queryPeerToPeerCompletableFuture.getFuture()).get();
            } catch (Exception e) {
                logger.error("线程执行失败, error =>  ", e);
            }
        }
        return linkMap.getData();
    }
    */
/**
     * 示例2:启动一个异步多线程
     * 完整的调用多线程示例如下
     * 这种场景是:单个查询很复杂的情况，并且需要查询多个这种复杂查询，循环单个查询启动异步多线程，比如：查询多个端对端拓扑
     * @param ids
     * @return
     * @throws InterruptedException
     * @throws ExecutionException
     * @throws TimeoutException
     *//*

    public List<GongHangIndexDataVo> handleConcurrentThreadsTwo(List<Integer> ids) {
        List<GongHangIndexDataVo> resultList = new ArrayList<>();
        ExecutorService threadPool = Executors.newFixedThreadPool(10); // 创建线程池
        try {
            // 创建并发任务列表
            List<CompletableFuture<GongHangIndexDataVo>> futures = ids.stream().map(id -> {
                PeertopeerMontageTopologyQuery query = new PeertopeerMontageTopologyQuery();
                query.setId(id);
                // 异步执行任务
                return CompletableFuture.supplyAsync(() -> {
                    try {
                        return peertopeerTopologyService.newGetRouteTopology(query);
                    } catch (Exception e) {
                        logger.error("Error fetching topology for ID: {}, Error: {}", id, e.getMessage(), e);
                        return null;
                    }
                }, threadPool);
            }).collect(Collectors.toList());

            // 等待所有任务完成，设置超时时间为2分钟
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
            allOf.get(2, TimeUnit.MINUTES);

            // 获取所有任务的结果
            resultList = futures.stream()
                    .map(CompletableFuture::join)  // 获取CompletableFuture的结果
                    .filter(Objects::nonNull)  // 过滤掉空结果
                    .collect(Collectors.toList());  // 收集结果为列表
        } catch (Exception e) {
            logger.error("Error fetching topology: {}", e.getMessage(), e);
        } finally {
            threadPool.shutdown(); // 关闭线程池
        }
        return resultList;
    }



    */
/**
     * 示例3:启动一个异步多线程
     * 完整的调用多线程示例如下
     *  这种场景是:ids数据量很大的情况，分批量查询启动异步多线程
     * @param orgIds
     * @return
     * @throws InterruptedException
     * @throws ExecutionException
     * @throws TimeoutException
     *//*

    public List<GongHangIndexDataVo> handleConcurrentThreadsThree(List<Integer> orgIds) {
        List<GongHangIndexDataVo> resultList = new ArrayList<>();
        ExecutorService threadPool = Executors.newFixedThreadPool(10); // 创建线程池
        try {
            // 拆分任务列表
            List<List<Integer>> partitionedLists = partitionList(orgIds, 100);
            // 创建并发任务列表
            List<CompletableFuture<GongHangIndexDataVo>> futures = partitionedLists.stream().map(partitionedList -> {
                PeertopeerMontageTopologyQuery query = new PeertopeerMontageTopologyQuery();
                query.setOrgIds(partitionedList);
                // 异步执行任务
                return CompletableFuture.supplyAsync(() -> {
                    try {
                        return peertopeerTopologyService.newGetRouteTopology(query);
                    } catch (Exception e) {
                        logger.error("Error fetching topology for ID: {}, Error: {}", partitionedList, e.getMessage(), e);
                        return null;
                    }
                }, threadPool);
            }).collect(Collectors.toList());

            // 等待所有任务完成，设置超时时间为2分钟
            CompletableFuture<Void> allOf = CompletableFuture.allOf(futures.toArray(new CompletableFuture[0]));
            allOf.get(2, TimeUnit.MINUTES);

            // 获取所有任务的结果
            resultList = futures.stream()
                    .map(CompletableFuture::join)  // 获取CompletableFuture的结果
                    .filter(Objects::nonNull)  // 过滤掉空结果
                    .collect(Collectors.toList());  // 收集结果为列表
        } catch (Exception e) {
            logger.error("Error fetching topology: {}", e.getMessage(), e);
        } finally {
            threadPool.shutdown(); // 关闭线程池
        }
        return resultList;
    }


*/
/*    *//*
*/
/**
     * 启动线程任务
     *//*
*/
/*
    public void handleConcurrentThreadsOneTemp(PeertopeerMontageTopologyQuery query) {
        // 开启第任务
        this.queryPeerToPeerCompletableFuture = new QueryCompletableFuture(() -> {
            List<GongHangIndexDataVo> linkDatas = peertopeerTopologyService.getALlPathLinkPara(query);
            if (CollectionUtils.isEmpty(linkDatas)) {
                linkMap.setData(Maps.newHashMap());
                return;
            }
            Map<String, GongHangIndexDataVo> map = new HashMap<>(linkDatas.size());
            linkDatas.forEach(linkData -> {
                map.put(linkData.getPeertopeerTopologyId() + "_" + linkData.getDelay(), linkData);
            });
            linkMap.setData(map);
        });
    }*//*



    */
/**
     * 3构造线程池
     *
     *//*

    private class QueryCompletableFuture {
        private final CompletableFuture<Void> future;
        public QueryCompletableFuture(final Runnable runnable) {
            this.future = CompletableFuture.runAsync(runnable, executor);
        }
        public CompletableFuture<Void> getFuture() {
            return future;
        }
    }

    */
/**
     * 创建构造器
     * @param peertopeerTopologyService
     * @param executor
     *//*

    public PeertopeerTopologyThreadQuery(IPeertopeerTopologyService peertopeerTopologyService,ThreadPoolExecutor executor) {
        this.peertopeerTopologyService = peertopeerTopologyService;
        this.executor = executor;
    }

    */
/**
     * 创建构造器
     * 每次都要初始化线程池，因为在结束后线程池关闭了
     * @param peertopeerTopologyService
     *//*

    public PeertopeerTopologyThreadQuery(IPeertopeerTopologyService peertopeerTopologyService) {
        this.peertopeerTopologyService = peertopeerTopologyService;
    }
    */
/**
     * 工具类:返回值Map集合类型，<key,value>
     * @param <T>
     *//*

    private class ResultObjectMap<T> {
        private Map<String, T> data = new HashMap<>();
        public Map<String, T> getData() {
            return data;
        }
        public void setData(Map<String, T> data) {
            this.data = data;
        }
    }

    */
/**
     * 工具类:返回值List集合类型
     * @param <T>
     *//*

    private class ResultObjectList<T> {
        private List<T> data = new ArrayList<>();
        public List<T> getData() {
            return data;
        }
        public void setData(List<T> data) {
            this.data = data;
        }
    }

    */
/**
     * 工具类:将列表按指定大小拆分成子列表
     * @param list
     * @param size
     * @param <T>
     * @return
     *//*

    private static <T> List<List<T>> partitionList(List<T> list, int size) {
        List<List<T>> partitionedList = new ArrayList<>();
        for (int i = 0; i < list.size(); i += size) {
            int end = Math.min(i + size, list.size());
            List<T> sublist = list.subList(i, end);
            partitionedList.add(sublist);
        }
        return partitionedList;
    }
}
*/
