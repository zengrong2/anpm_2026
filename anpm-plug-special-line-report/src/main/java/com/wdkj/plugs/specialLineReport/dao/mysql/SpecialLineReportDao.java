package com.wdkj.plugs.specialLineReport.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SpecialLineReportQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.alarm.EngineAlarmDerivePO;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
@Mapper
public interface SpecialLineReportDao {

    PageList<SpecialLineReportVo> getPageList(@Param("query") SpecialLineReportQuery query, PageBounds pageBounds);

    void insert(SpecialLineReport specialLineReport);

    void deleteByIds(@Param("ids") List<Integer> ids);

    List<Group> findGroupInfo(@Param("orgIds") List<Integer> orgIds);

    void updateSpecialLineReportStatus(@Param("id")Integer id, @Param("status")Integer status, @Param("fileSize")String fileSize,@Param("fileName")String fileName,@Param("generateTime")Date generateTime,@Param("fileTimeStamp")String fileTimeStamp);

    List<SpecialData> findAddSnmpAlarmSpecialData(@Param("orgIds")List<Integer> orgIds, @Param("groupIds")List<Integer> groupIds, @Param("startTime")String startTime, @Param("endTime")String endTime);

    SpecialLineReportVo getSpecialLineReportById(@Param("id")Integer id);

    List<SnmpDevPortVo> findSnmpDevPortVoByOrgIdsAndGroupIds(@Param("orgIds")List<Integer> orgIds, @Param("groupIds")List<Integer> groupIds);

    List<SpeciaInspectionReportVo> findLineAssessmentChecklistSpecialData(@Param("orgIds")List<Integer> orgIds, @Param("groupIds")List<Integer> groupIds);

    SpecialLineReportAlarmStatistics getStatisticsDialConfigAlarmCount(@Param("dialConfigId")Integer dialConfigId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    SpecialLineReportAlarmStatistics getStatisticsDialConfigNoRecoverAlarmCount(@Param("dialConfigId")Integer dialConfigId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);


    SpecialLineReportAlarmStatistics getStatisticsSnmpDevPortAlarmCount(@Param("dialConfigId")Integer dialConfigId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    SpecialLineReportAlarmStatistics getStatisticsSnmpDevPortNoRecoverAlarmCount(@Param("dialConfigId")Integer dialConfigId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);


    RateVo queryDeviceFlowGatherRate(@Param("devId")Integer devId, @Param("rateType")Integer rateType);

    List<EngineAlarmDerivePO> findEngineAlarmDerivePOByCondition(@Param("orgIds")List<Integer> orgIds, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    List<SpeciaInspectionReportVo> findBreakAlarmDetailsSpecialData(@Param("orgIds")List<Integer> orgIds, @Param("groupIds")List<Integer> groupIds);

    SpecialLineReportAlarmStatistics getStatisticsHalfDuplexAlarmCount(@Param("interfaceId")Integer interfaceId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    SpecialLineReportAlarmStatistics getStatisticsDeviceRestartAlarmCount(@Param("devId")Integer devId, @Param("startTime")Long startTime, @Param("endTime")Long endTime);

    String getSysDialConfigLocationById(@Param("dialConfigId")Integer dialConfigId);

    String getSnmpDevBaseInfoById(@Param("devId")Integer devId);

    List<LineMonitoringReportPort> queryPortsByDevId(@Param("devId")Integer devId);

    List<SpecialLineReportVo> findSpecialLineReportByIds(@Param("ids")List<Integer> ids);

    List<SpecialLineReport> findSpecialLineReport();

    List<SpecialLineReportVo> findProgressBarlist(@Param("query") SpecialLineReportQuery specialLineReportQuery);
}
