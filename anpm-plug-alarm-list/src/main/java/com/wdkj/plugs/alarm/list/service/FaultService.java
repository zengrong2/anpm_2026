package com.wdkj.plugs.alarm.list.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.FaultBigVersionQuery;
import com.wdkj.plugs.model.bo.FaultLinkRouteQuery;
import com.wdkj.plugs.model.bo.MessagePromptQuery;
import com.wdkj.plugs.model.bo.TecentHistorySubmit;
import com.wdkj.plugs.model.bo.alarm.EngineAlarmEventQuery;
import com.wdkj.plugs.model.po.ReportVoiceDefPo;
import com.wdkj.plugs.model.to.FaultDealRecordResult;
import com.wdkj.plugs.model.to.FaultLinkResult;
import com.wdkj.plugs.model.to.FaultLinkRouteResult;
import com.wdkj.plugs.model.to.LinkRoutePath;
import com.wdkj.plugs.model.vo.AlarmBackVo;
import com.wdkj.plugs.model.vo.VNodeTopologyResult;
import com.wdkj.plugs.model.vo.alarm.EngineAlarmCleanVo;
import com.wdkj.plugs.model.vo.alarm.EngineRouteAlarmCleanVo;
import org.apache.ibatis.annotations.Param;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * @作者: luosh
 * @创建时间: 2021/03/22
 * @描述:
 * @备注:
 */
public interface FaultService {

    /**
     * 获取大版本故障清单列表
     *
     * @param orgIdList 组织机构ID列表
     * @param query     大版本故障清单查询参数
     * @return 返回大版本故障清单数据列表
     */
    @Deprecated
    PageList<Map<String, Object>> getFaultListForBigVersion(User user, FaultBigVersionQuery query, Integer pageNo, Integer pageSize);

    /**
     * 获取故障链路列表
     *
     * @param query 故障链路列表查询参数
     * @return 返回故障链路分页数据列表
     */
    PageList<FaultLinkResult> getFaultLinkList(EngineAlarmEventQuery query);

    PageList<FaultLinkResult> getBatchFaultLinkList(EngineAlarmEventQuery query);

    void exportFaultLinkList(EngineAlarmEventQuery query, HttpServletResponse response) throws IOException;

    @Deprecated
    Map<Integer, List<FaultLinkResult>> getFaultLinkListByIds(String reportIds);


    /**
     * 获取故障链路路由（拓扑图）
     *
     * @param query 故障路由（拓扑图）查询参数
     * @param user
     * @return 返回获取故障链路路由（拓扑图）数据列表
     */
    List<FaultLinkRouteResult> getFaultLinkRoute(FaultLinkRouteQuery query, User user);

    /**
     * 添加故障信息历史
     *
     * @param user   认证用户信息
     * @param submit 故障信息历史提交参数
     */
    void inertTecentHistory(User user, TecentHistorySubmit submit);

    /**
     * 导出故障清单Xlsx
     *
     * @param user      认证用户信息
     * @param userAgent 用户代理信息
     * @param response  响应对象
     * @param export    导出参数
     */
    void exportFaultXlsx(User user, String userAgent, HttpServletResponse response, FaultBigVersionQuery export) throws Exception;

    void exportFaultLinkList(User user, String userAgent, HttpServletResponse response, FaultBigVersionQuery export) throws Exception;

    PageList<FaultDealRecordResult> getDealReportList(Integer reportId, Integer pageNo, Integer pageSize);

    void shieldRecoverById(String ids, Integer type);

    void routeShieldRecoverById(EngineRouteAlarmCleanVo alarmCleanVo);

    void shieldRecover(EngineAlarmCleanVo alarmCleanVo);

    ReportVoiceDefPo getVoiceDef(Integer userId);

    void saveOrupdateVoiceDef(ReportVoiceDefPo defPo);

    Map<String, Object> getPrompt(Integer id);

    void setPrompt(Integer id, MessagePromptQuery prompt);

    AlarmBackVo getAlarmByReportId(@Param("id") Integer reportId);

    VNodeTopologyResult fluctuationsTopo(List<LinkRoutePath> routePath, User user) throws IOException, ClassNotFoundException;

    List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, Integer id, Integer brominId, Integer degminId, List<Integer> faults, int state);

    @Deprecated
    List<Map<String, Object>> getAlarmPro(Integer userId, List<Integer> orgIds, List<Integer> faults);


}
