package com.wdkj.plugs.alarm.degradation.path.service;



import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.LogDegEventGraphQuery;
import com.wdkj.plugs.model.bo.LogDegEventQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoQuery;
import com.wdkj.plugs.model.vo.VDegEventNumber;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import com.wdkj.plugs.model.vo.VLogDegEventLink;
import java.util.List;
import java.util.Map;

public interface LogDegradationEventService  {

    /**
     * 链路劣化分析列表
     * @param clientids
     * @param logDegEventICBCPojo
     * @param pageNo
     * @param pageSize
     * @return
     */
    PageList<VLogDegEventLink> getDegEventList(List<Integer> clientids, LogDegEventQuery logDegEventICBCPojo, Integer pageNo, Integer pageSize);

    /**
     * 劣化链路统计
     * @param clientids
     * @param logDegEventICBCPojo
     * @return
     */
    List<VDegEventNumber> getDegEventLinkNumber(List<Integer> clientids, LogDegEventQuery logDegEventICBCPojo);

    /**
     * 劣化链路历史列表
     * @param clientids
     * @param logDegEventInfoICBCPojo
     * @param pageNo
     * @param pageSize
     * @return
     */
    PageList<VLogDegEventLinkInfo> getDegEvent(List<Integer> clientids, LogDegEventInfoQuery logDegEventInfoICBCPojo, Integer pageNo, Integer pageSize);

    /**
     * 链路图数据
     * @param logDegEventGraphICBCPojo
     * @return
     */
    List<VLogDegEventLinkGraph> getDegEventLinkGraph(LogDegEventGraphQuery logDegEventGraphICBCPojo);

    VLogDegEventLinkInfo.Delay getDegEventDelayMinMax(LogDegEventInfoQuery logDegEventInfoICBCPojo, VLogDegEventLinkInfo logDegEventLinkInfoVo);

    VLogDegEventLinkInfo.Loss getDegEventLossMinMax(LogDegEventInfoQuery logDegEventInfoICBCPojo, VLogDegEventLinkInfo logDegEventLinkInfoVo);

    List<String> getCrea1teTitleList();

    Map<String, Map<String, String>> getDevMap(User user);

    Map<String, Map<String, String>> getDevMap();
}
