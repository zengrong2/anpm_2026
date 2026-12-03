package com.wdkj.plugs.nodequality.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.model.vo.*;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.text.ParseException;
import java.util.List;
import java.util.Map;

public interface INodeQualityService {

    VNodeQualityStatistic getTaskNumber(List<Integer> orgIds, NodeQualityQuery nodeQualityQuery);

    /**
     * 中断或者劣化top5
     * @param nodeQualityTopQuery 筛选条件
     * @param eventType 1中断，2劣化
     * @return
     */
    List<VNodeQualityTop> getBrokenAndDegradTaskTop(NodeQualityTopQuery nodeQualityTopQuery,Integer eventType);


    /**
     　* @description: 链路统计列表
     　* @param
     　* @return
     　*/
    Map<String, Object> getTaskAnalysisList(NodeQualityListQuery nodeQualityListQuery);

    Map<String, Object> getTaskAnalysisListTemp(NodeQualityListQuery nodeQualityListQuery);


    Map<String, Object> getTaskAnalysisListTempOptimize(NodeQualityListQuery nodeQualityListQuery);


    Map<String, Object> getTaskEventList( NodeQualityEventListQuery nodeQualityEventListQuery);

    void exportTaskEventList( NodeQualityEventListQuery nodeQualityEventListQuery, HttpServletResponse response) throws IOException;

    @Deprecated
    List<VTaskRouteTopology> getRouteTopology(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery);
    @Deprecated
    Map<String, Map<String, String>> getDevMap();

    @Deprecated
    //获取节点名称集合
    Map<String,BizIpRPort> getNodesNameMap();

}
