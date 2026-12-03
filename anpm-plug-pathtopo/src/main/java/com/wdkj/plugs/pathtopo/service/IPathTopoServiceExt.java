package com.wdkj.plugs.pathtopo.service;

import com.wdkj.plugs.model.bo.path.RouteFlowPara;
import com.wdkj.plugs.model.bo.path.RouteParaQuery;
import com.wdkj.plugs.model.po.SpecialDataOperatorCache;
import com.wdkj.plugs.model.to.TopoNameIp;
import com.wdkj.plugs.model.vo.VFaultIpVo;
import com.wdkj.plugs.model.vo.device.NodeIpDeviceName;
import com.wdkj.plugs.pathtopo.service.impl.PathTopoServiceExtImpl;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/4/12
 * 描述：
 */
public interface IPathTopoServiceExt {

    List<TopoNameIp> getDeviceName(String getherCode, List<String> ipAll, List<Integer> orgIds);


    List<VFaultIpVo> queryAlarmList(List<Integer> orgIds, List<Integer> linkIds,PathTopoServiceExtImpl.AlarmDescObject alarmDescObject );


    List<Integer> queryAlarmRouteList(List<Integer> orgIds);


    NodeIpDeviceName queryVirtualHostNode(Integer linkId, String ip, List<Integer> orgIds);

    Map<String,NodeIpDeviceName> queryVirtualHostNodes(List<Integer> linkIds, List<String> ips, List<Integer> orgIds);

    String queryAlarmList(List<Integer> taskIds);

    String queryAlarmListByGroupIds(List<Integer> groupIds);

    List<Integer> queryTaskIdByGroupIds(String groupIds);

    List<Integer> queryTaskIdByTaskIds(String filterTaskId);

    List<Integer> queryTaskIdByPeerToPeerIds(String filterTaskId);

    List<Integer> queryDedicatedLine(List<Integer> orgIds);

    Integer queryDedicatedLineCount(List<java.lang.Integer> orgIds);

    List<SpecialDataOperatorCache> querySpecialDataOperators(List<Integer> orgIds);

    Map<String, Integer> queryDeviceTypeMap(List<Integer> orgIds);

    Map<Integer, List<RouteParaQuery>> queryRouteParaLatestDelayLose();

    List<RouteFlowPara> getSnmpFlowsByTables(List<Integer> orgIds);
}
