package com.wdkj.plugs.alarm.degradation.path.dao.mysql;

import com.wdkj.plugs.model.bo.GenerateReportQuery;
import com.wdkj.plugs.model.bo.analysis.SpecialTaskInfoExtendData;
import com.wdkj.plugs.model.po.SpecialAlarmData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/8/15
 * 描述：
 */
@Mapper
public interface GenerateReportSpecialMapper {


    List<SpecialTaskInfoExtendData> getSpecialTaskInfo(@Param("orgIds") List<Integer> orgIds, @Param("taskIds") List<Integer> ids);

    List<SpecialTaskInfoExtendData> getSpecialTaskInfoEn(@Param("orgIds") List<Integer> orgIds, @Param("taskIds") List<Integer> ids);

    List<SpecialAlarmData> querySpecialAlarm(@Param("query") GenerateReportQuery query,
                                             @Param("orgIds") List<Integer> orgIds,
                                             @Param("taskIds") List<Integer> taskIds);
}
