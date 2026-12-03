package com.wdkj.plugs.alarm.list.dao.mysql.engine;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmExtQuery;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmQuery;
import com.wdkj.plugs.model.po.alarm.EngineAlarmErrorIpExtPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmExtPO;
import com.wdkj.plugs.model.po.alarm.EngineAlarmPO;
import com.wdkj.plugs.model.po.alarm.ProbeSysDialTaskConfigTypePo;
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
public interface EngineAlarmMapper {

    /**
     * 新增记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    @Deprecated
    int insert(@Param("record") EngineAlarmPO domainEntity);

    /**
     * 删除记录
     *
     * @param ids 主键集合
     * @return 操作成功记录数
     */
    @Deprecated
    int deleteByPrimaryKey(@Param("ids") List<Integer> ids);

    /**
     * 更新记录
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    @Deprecated
    int updateByPrimaryKey(@Param("record") EngineAlarmPO domainEntity);

    /**
     * 更新记录,不为空就更新
     *
     * @param domainEntity
     * @return 操作成功记录数
     */
    @Deprecated
    int updateByPrimaryKeyBySelective(@Param("record") EngineAlarmPO domainEntity);

    /**
     * 查询单个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    @Deprecated
    EngineAlarmPO selectByPrimaryKey(@Param("id") Integer id);

    EngineAlarmPO selectEngineAlarmByPrimaryKey(@Param("id") Integer id);
    EngineAlarmPO selectEngineAlarmHistoryByPrimaryKey(@Param("id") Integer id);

    @Deprecated
    List<EngineAlarmPO> queryByPrimaryKey(@Param("ids") List<Integer> ids);

    List<EngineAlarmPO> queryEngineAlarmByPrimaryKey(@Param("ids") List<Integer> ids);
    List<EngineAlarmPO> queryEngineAlarmHistoryByPrimaryKey(@Param("ids") List<Integer> ids);

    /**
     * 查询多个记录
     *
     * @param id 主键
     * @return 消息模板持久化对象
     */
    @Deprecated
    List<EngineAlarmPO> selectByPrimaryKeys(@Param("ids") List<Integer> ids);


    /**
     * 统计符合条件的数据结果集
     *
     * @param queryCondition 查询对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    int countBySelective(@Param("record") EngineAlarmQuery queryCondition,
                         @Param("query") EngineAlarmExtQuery extQuery);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param extQuery
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmPO> selectBySelective(@Param("record")
                                                      EngineAlarmQuery queryCondition,
                                              @Param("query")
                                                      EngineAlarmExtQuery extQuery,
                                              PageBounds pageBounds);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param extQuery
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmPO> selectEngineAlarmBySelective(@Param("record")
                                                      EngineAlarmQuery queryCondition,
                                              @Param("query")
                                                      EngineAlarmExtQuery extQuery,
                                                     PageBounds pageBounds);

    List<EngineAlarmPO> findEngineAlarmBySelective(@Param("record")
                                                         EngineAlarmQuery queryCondition,
                                                         @Param("query")
                                                         EngineAlarmExtQuery extQuery,
                                                   @Param("pageSize")Integer pageSize,
                                                   @Param("pageStart")Integer pageStart);
    Integer findEngineAlarmBySelectiveCount(@Param("record")
                                                   EngineAlarmQuery queryCondition,
                                                   @Param("query")
                                                   EngineAlarmExtQuery extQuery);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param extQuery
     * @return 消息模板视图对象集合
     */
    PageList<EngineAlarmPO> selectEngineAlarmHistoryBySelective(@Param("record")
                                                      EngineAlarmQuery queryCondition,
                                              @Param("query")
                                                      EngineAlarmExtQuery extQuery,
                                                            PageBounds pageBounds);


    List<EngineAlarmPO> findEngineAlarmHistoryBySelective(@Param("record")
                                                                EngineAlarmQuery queryCondition,
                                                                @Param("query")
                                                                EngineAlarmExtQuery extQuery,
                                                          @Param("pageSize")Integer pageSize,
                                                          @Param("pageStart")Integer pageStart);

    List<EngineAlarmPO> findEngineAlarmHistoryAndRealTimeBySelective(@Param("record")
                                                          EngineAlarmQuery queryCondition,
                                                          @Param("query")
                                                          EngineAlarmExtQuery extQuery,
                                                          @Param("pageSize")Integer pageSize,
                                                          @Param("pageStart")Integer pageStart);

    Integer findEngineAlarmHistoryBySelectiveCount(@Param("record")
                                                          EngineAlarmQuery queryCondition,
                                                          @Param("query")
                                                          EngineAlarmExtQuery extQuery);

    Integer findEngineAlarmHistoryRealTimeAndBySelectiveCount(@Param("record")
                                                   EngineAlarmQuery queryCondition,
                                                   @Param("query")
                                                   EngineAlarmExtQuery extQuery);


    /**
     * 根据紧急通知条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param extQuery
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmPO> selectUrgentPageBySelective(@Param("record")
                                                      EngineAlarmQuery queryCondition,
                                              @Param("query")
                                                      EngineAlarmExtQuery extQuery,
                                              PageBounds pageBounds);


    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param extQuery
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmExtPO> selectAllBySelective(@Param("record")
                                                            EngineAlarmQuery queryCondition,
                                                    @Param("query")
                                                            EngineAlarmExtQuery extQuery,
                                                    PageBounds pageBounds);


    @Deprecated
    PageList<EngineAlarmExtPO> selectEngineAlarmAllBySelective(@Param("record")
                                                            EngineAlarmQuery queryCondition,
                                                    @Param("query")
                                                            EngineAlarmExtQuery extQuery,
                                                    PageBounds pageBounds);

    @Deprecated
    PageList<EngineAlarmExtPO> selectEngineAlarmHistoryAllBySelective(@Param("record")
                                                            EngineAlarmQuery queryCondition,
                                                    @Param("query")
                                                            EngineAlarmExtQuery extQuery,
                                                    PageBounds pageBounds);


    @Deprecated
    List<EngineAlarmExtPO> selectAllBySelectiveList(@Param("record")
                                                            EngineAlarmQuery queryCondition,
                                                    @Param("query")
                                                            EngineAlarmExtQuery extQuery,
                                                    @Param("pageSize")Integer pageSize,
                                                    @Param("pageStart")Integer pageStart);

    /**
     * 根据条件查询结果集
     *
     * @param queryCondition 查询对象
     * @param pageBounds     分页对象
     * @return 消息模板视图对象集合
     */
    @Deprecated
    PageList<EngineAlarmExtPO> selectClearPageBySelective(@Param("record") EngineAlarmQuery queryCondition,
                                                          @Param("query") EngineAlarmExtQuery extQuery,
                                                          PageBounds pageBounds);

    List<EngineAlarmExtPO> selectClearPageBySelectiveList(@Param("record") EngineAlarmQuery queryCondition,
                                                          @Param("query") EngineAlarmExtQuery extQuery,
                                                          @Param("pageSize")Integer pageSize,
                                                          @Param("pageStart")Integer pageStart);




    List<EngineAlarmErrorIpExtPO> findAlarmDeriveInfoByAlarmIds(@Param("record")
                                                                 EngineAlarmQuery queryCondition,
                                                                 @Param("query")
                                                                 EngineAlarmExtQuery extQuery);

    List<EngineAlarmErrorIpExtPO> findAlarmDeriveHistoryInfoByAlarmIds(@Param("record")
                                                                        EngineAlarmQuery queryCondition,
                                                                @Param("query")
                                                                        EngineAlarmExtQuery extQuery);

}
