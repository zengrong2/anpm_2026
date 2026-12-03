package com.wdkj.plugs.pathtopo.dao.mysql;

import com.wdkj.plugs.model.vo.VFaultIpVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/5/6
 * 描述：
 */
@Mapper
public interface PathTopoAlarmMapper {

    List<VFaultIpVo> queryAlarmList(@Param("orgIds") List<Integer> orgIds,@Param("alarmIdAll") List<Integer> alarmIdAll);

    @Deprecated
    int countAlarmList(@Param("orgIds") List<Integer> orgIds,@Param("alarmIdAll") List<Integer> alarmIdAll);

    List<VFaultIpVo> queryAlarmDeriveList(@Param("orgIds") List<Integer> orgIds,@Param("linkIds") List<Integer> linkIds, @Param("alarmIds") List<Integer> alarmIds);

    List<Integer> queryFilterAlarmDeriveList(@Param("orgIds") List<Integer> orgIds);

    @Deprecated
    String queryAlarmIdByStr(@Param("taskIds") List<Integer> taskIds);

    List<String> queryEngineAlarmDeriveIdByStr(@Param("taskIds") List<Integer> taskIds);

    List<String> queryEngineAlarmDeriveIdByStrGroupIds(@Param("groupIds") List<Integer> groupIds);

    List<String> queryEngineAlarmDeriveHistoryAlarmIdByStr(@Param("taskIds") List<Integer> taskIds);

    List<Integer> queryTaskIdByGroupIds(@Param("groupIds")  String groupIds);

    List<Integer> queryTaskIdByTaskIds(@Param("filterTaskId") String filterTaskId);

    List<Integer> queryTaskIdByPeerToPeerIds(@Param("filterTaskId") String filterTaskId);

    List<Integer> queryDedicatedLine(@Param("orgIds")  List<Integer> orgIds);

    Integer queryDedicatedLineCount(@Param("orgIds")  List<Integer> orgIds);
}
