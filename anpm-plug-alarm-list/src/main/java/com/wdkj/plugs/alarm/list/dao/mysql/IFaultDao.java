package com.wdkj.plugs.alarm.list.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.MessagePromptQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmSpecialDataIpVo;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.to.FaultDealRecordResult;
import com.wdkj.plugs.model.to.FaultLinkResult;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.to.TencentBigVersionReportResult;
import com.wdkj.plugs.model.vo.AlarmBackVo;
import com.wdkj.plugs.model.vo.DialData;
import com.wdkj.plugs.model.vo.VPathTopoInterfaceVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * @作者: luosh
 * @创建时间: 2021/03/22
 * @描述:
 * @备注:
 */
@Mapper
public interface IFaultDao {


    /**
     * 获取大版本故障清单列表
     *
     * @param orgIdList 组织机构ID列表
     * @param query     大版本故障清单查询参数
     * @return 返回大版本故障清单数据列表
     */
    @Deprecated
    PageList<Map<String, Object>> getBigVersionForFaultList(@Param("userId") Integer userId, @Param("orgIdList") List<Integer> orgIdList, @Param("query") FaultBigVersionQuery query,
                                                            PageBounds pageBounds);

    /**
     * 获取故障处理记录
     *
     * @param query 故障处理记录查询参数
     * @return 返回故障处理记录分页列表
     */
    PageList<FaultDealRecordResult> getDealReportList(@Param("reportId") Integer reportId, PageBounds pageBounds);

    /**
     * 获取腾讯故障信息
     *
     * @param id 故障ID
     * @return 返回故障信息
     */
    @Deprecated
    TencentReport selectTencentReportById(@Param("id") Integer id);

    /**
     * 获取影响链路最近一次事件的恢复时间
     *
     * @param eventIds 故障的事件ID
     * @return 返回影响链路最近一次事件的恢复时间列表
     */
    List<FaultLinkResult> getRecentEventRecoveryTimeList(@Param("eventIds") List<Integer> eventIds);

    /**
     * 获取故障链路列表
     *
     * @param reportId 故障链路列表查询参数
     * @return 返回故障链路分页数据列表
     */
    PageList<FaultLinkResult> getFaultLinkList(@Param("reportId") Integer reportId, @Param("eventIds") List<Integer> eventIds, PageBounds pageBounds);

    List<FaultLinkResult> getFaultLinkListByIds(@Param("reportId") Integer reportId, @Param("eventIds") List<Integer> eventIds);

    /**
     * 获取所有专线数据列表
     *
     * @return 返回所有专线数据
     */
    @Deprecated
    List<SpecialData> getAllSpecialDataList();

    /**
     * 获取路由故障事件信息
     *
     * @param faultType 故障类型
     * @param eventId   事件ID
     * @return 返回路由事件信息
     */
    @Deprecated
    LogEventRoute getRouteEventLog(@Param("eventType") Integer eventType, @Param("eventId") Integer eventId);

    @Deprecated
    LogEventRoute getRouteEngineEventLog(@Param("eventType") Integer eventType, @Param("eventId") Integer eventId);
    @Deprecated
    LogEventRoute getRouteEngineEventHistoryLog(@Param("eventType") Integer eventType, @Param("eventId") Integer eventId);


    String getRouteEngineEventLogEventRoute(@Param("id") Integer id );

    LogEventRoute getRouteEngineEvent(@Param("eventType") Integer eventType, @Param("eventId") Integer eventId);
    LogEventRoute getRouteEngineEventHistory(@Param("eventType") Integer eventType, @Param("eventId") Integer eventId);


    /**
     * 获取路由故障事件信息
     *
     * @param faultType 故障类型
     * @param eventId   事件ID
     * @return 返回路由事件信息
     */
    @Deprecated
    LogEventRoute getRouteEventLog2(@Param("faultType") Integer faultType, @Param("eventId") Integer eventId);

    /**
     * 获取链路信息
     *
     * @param linkId 链路ID
     * @return 返回链路ID信息
     */
    Link getLinkById(@Param("linkId") Integer linkId);

    /**
     * 获取节点拨测数据
     *
     * @param params 条件查询参数
     * @return 返回对应节点第一个拨测数据
     */
    @Deprecated
    DialData getNodeDialData(Map<String, Object> params);

    /**
     * 获取重复历史工单列表
     *
     * @param dealStatus 处理状态
     * @param reportId   故障ID
     * @return 返回历史工单列表
     */
    List<TencentReportTrackMsg> getRepeatHistoryTrack(@Param("dealStatus") Integer dealStatus, @Param("reportId") Integer reportId);

    /**
     * 修改腾讯故障类型数据
     *
     * @param report 腾讯故障信息对象
     * @return 返回数据更新行数
     */
    int updateTencentReportType(TencentReport report);

    /**
     * 修改腾讯故障类型数据
     *
     * @param report 腾讯故障信息对象
     * @return 返回数据更新行数
     */
    int updateHisTencentReportType(TencentReport report);

    /**
     * 新增腾讯-故障历史
     *
     * @param reportTrack 腾讯-故障历史信息对象
     * @return 返回新增数据主键ID
     */
    int saveTecentReportTrack(TencentReportTrackMsg reportTrack);

    @Deprecated
    SnmpRepeat getRepeatBy(@Param("report") TencentBigVersionReportResult report);

    @Deprecated
    void shieldRecoverById(@Param("ids") String[] ids, @Param("type") Integer type);

    ReportVoiceDefPo getVoiceDef(Integer userId);

    void updateVoiceDef(@Param("defPo") ReportVoiceDefPo defPo);

    void saveVoiceDef(@Param("defPo") ReportVoiceDefPo defPo);

    Map<String, Object> getPrompt(@Param("userId") Integer userId);

    void updatePrompt(@Param("userId") Integer userId, @Param("prompt") MessagePromptQuery prompt);

    void insertPrompt(@Param("userId") Integer userId, @Param("prompt") MessagePromptQuery prompt);


    AlarmBackVo selectAlarmByPrimaryKeyByReportId(@Param("id") Integer reportId);

    @Deprecated
    List<String> getSpecialZipList();

    List<EngineAlarmSpecialDataIpVo> getSpecialDataIpList(@Param("orgIds") List<Integer> orgIds);

    List<Integer> getProByGroupId(@Param("groupId") Integer groupId);

    List<Integer> getSnmpGroupId(@Param("groupId") Integer groupId);

    List<SnmpRepeat> getSnmpReatList(@Param("snmpRepeatIds") List<Integer> snmpRepeatIds);

    List<VPathTopoInterfaceVo> getInterfaceDeviceName(@Param("probeIp") String probeIp, @Param("orgIds") List<Integer> orgIds);

    SysGether getProbeName(@Param("probeIp") String ip, @Param("orgIds") List<Integer> orgIds);

    @Deprecated
    String getDeviceName(@Param("sourceIp") String sourceIp, @Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    @Deprecated
    String getDestName(@Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    String getDevName(@Param("ip") String ip, @Param("orgIds") List<Integer> orgIds);

    @Deprecated
    List<Map<String, String>> getAlarmPro(@Param("userId") Integer userId,
                                          @Param("orgIds") List<Integer> orgIds,
                                          @Param("id") Integer id,
                                          @Param("brominId") Integer brominId,
                                          @Param("degminId") Integer degminId,
                                          @Param("startTime") Long startTime,
                                          @Param("endTime") Long endTime,
                                          @Param("faults") List<Integer> faults);

    List<Device> findDevicesByIds(@Param("devIds")List<Integer> devIds);

    @Deprecated
    SnmpLinkCompletionData getSnmpLinkCompletionDataById(@Param("routeId")Integer routeId);

	String getDestIpByRoute(Integer routeId);

    List<LinkRoutePath> findTaskDestTypeByRouteIds(@Param("routeIds")List<Integer> routeIds);

    List<Device> finAllDeviceByOrgIds(@Param("orgIds")List<Integer> orgIds);

    List<Device> finAllDeviceByDevIds(@Param("devIds")List<Integer> devIds);

    String getPathDedicatedLineMatchRules();
}
