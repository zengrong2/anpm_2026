package com.wdkj.plugs.taskanalysis.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.*;
import com.wdkj.plugs.model.bo.device.BatchNodeIpDeviceNameQuery;
import com.wdkj.plugs.model.bo.device.NodeIpDeviceNameQuery;
import com.wdkj.plugs.model.po.BizIpRPort;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.*;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.utils.enu.PathDedicatedLineMatchRuleType;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.text.ParseException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public interface ITaskAnalysisService {

    VTaskNumStatistic getTaskNumber(List<Integer> orgIds, TaskAnalysisQuery taskAnalysisQuery);

    /**
     * 中断或者劣化top5
     * @param orgIds 机构
     * @param taskAnalysisTopQuery 筛选条件
     * @param eventType 1中断，2劣化
     * @return
     */
    List<VTaskAnalysisTop> getBrokenAndDegradTaskTop(TaskAnalysisTopQuery taskAnalysisTopQuery,Integer eventType) throws ParseException;


    /**
     　* @description: 中断分析列表
     　* @param
     　* @return
     　* @author zoujian
     　* @date 2021/3/31 10:50
     　*/
    Map<String, Object> getTaskAnalysisList(TaskAnalysisListQuery taskAnalysisListQuery) throws ParseException;


    PageList<VTaskEventInfo> getTaskEventList( TaskEventListQuery taskEventListQuery);

    void exportTaskEventList( TaskEventListQuery taskEventListQuery, HttpServletResponse response) throws IOException;

    List<VTaskRouteTopology> getRouteTopology(TaskAnalysisTopologyQuery taskAnalysisTopologyQuery, User user);

    @Deprecated
    Map<String, Map<String, String>> getDevMap();

    //获取节点名称集合
    @Deprecated
    Map<String,BizIpRPort> getNodesNameMap();

    @Deprecated
    String getDeviceName(Integer linkId, String ip, List<Integer> orgIds);

    List<TopoNameIp> getDeviceName(Integer linkId, List<String> ipAll, List<Integer> orgIds);

    TopoNameIp getVirtualNode(Integer linkId, String ip, List<Integer> orgIds);

    PathDedicatedLineMatchRuleType queryPathDedicatedLineMatchRules();

}
