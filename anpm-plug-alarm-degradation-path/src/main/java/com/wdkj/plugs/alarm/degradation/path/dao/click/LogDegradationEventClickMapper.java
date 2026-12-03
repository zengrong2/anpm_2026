package com.wdkj.plugs.alarm.degradation.path.dao.click;

import com.wdkj.plugs.model.vo.VLogDegEventDelayLoss;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;


@Mapper
public interface LogDegradationEventClickMapper {

    /**
     * 获取链路平均时延
     * @param param
     * @return
     */
    VLogDegEventLinkGraph getDegEventLinkGraphDelayOrLoss(Map<String, Object> param);

    /**
     * 丢包率和时延
     * @param param
     * @return
     */
    List<VLogDegEventDelayLoss> getDegEventTraceDelayOrLossTrend(Map<String, Object> param);


    /**
     * 获取最大最小丢包率
     * @param param
     * @return
     */
    VLogDegEventLinkInfo.Delay getDegEventDelayMinMax(Map<String, Object> param);

    /**
     * 获取最大最小丢包率
     * @param param
     * @return
     */
    VLogDegEventLinkInfo.Loss getDegEventLossMinMax(Map<String, Object> param);

    /**
     * 获取ping时延
     * @param param
     * @return
     */
    List<VLogDegEventDelayLoss> getDegEventPingDelayTrend(Map<String, Object> param);


}
