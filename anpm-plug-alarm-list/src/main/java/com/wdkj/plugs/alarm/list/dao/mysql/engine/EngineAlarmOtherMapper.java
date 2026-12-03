package com.wdkj.plugs.alarm.list.dao.mysql.engine;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmExtQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmQuery;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Mapper 持久化接口
 *
 * @author zhengxingquan
 * @since 2023-03-03
 */
@Mapper
public interface EngineAlarmOtherMapper {


    PageList<Integer> findAlarmDeriveIdByAlarmIds(@Param("record")
                                                        EngineAlarmQuery queryCondition,
                                                    @Param("query")
                                                        EngineAlarmExtQuery extQuery,
                                                    PageBounds pageBounds);

    PageList<Integer> findAlarmDeriveHistoryIdByAlarmIds(@Param("record")
                                                               EngineAlarmQuery queryCondition,
                                                       @Param("query")
                                                               EngineAlarmExtQuery extQuery,
                                                       PageBounds pageBounds);
}
