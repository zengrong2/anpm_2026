package com.wdkj.plugs.pathrun.dao.mysql;

import com.wdkj.plugs.core.model.po.Org;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import com.wdkj.plugs.model.bo.RunReportQuery;
import com.wdkj.plugs.model.vo.VOrgTarget;
import com.wdkj.plugs.model.vo.VOverviewResult;
import com.wdkj.plugs.model.vo.VReportBrokenResult;
import com.wdkj.plugs.model.vo.VReportDegrResult;

import java.util.List;
import java.util.Map;

/**
 * @ClassName RunReportMapper
 * @Description TODO
 * @Author liupan
 * @Date 2021/3/30 14:59
 */
@Mapper
@Repository
public interface IRunReportDao {

	List<Integer> getLinkNum(RunReportQuery param);

	List<Map<String, Object>> getGoodRateDay(RunReportQuery param);

	List<Map<String, Object>> getGoodRateHour(RunReportQuery param);

	List<VReportBrokenResult> getLinkBrokenList(RunReportQuery param);

	List<VOrgTarget> getLinkDetailList(RunReportQuery param);

	List<VReportDegrResult> getLinkDegrList(RunReportQuery param);

	List<Integer> getProbeTaskNum(RunReportQuery param);

	List<Map<String, Object>> getProbeTaskGoodRateDay(RunReportQuery param);

	List<Map<String, Object>> getProbeTaskGoodRateHour(RunReportQuery param);

	List<VReportBrokenResult> getProbeTaskBrokenList(RunReportQuery param);

	List<VReportDegrResult> getProbeTaskDegrList(RunReportQuery param);

	List<Map<String, Object>> getrunTaskIdAndLink(@Param("runReportQuery") RunReportQuery runReportQuery,@Param("ids")List<Integer> ids);

    List<Integer> getProbeTaskNumAll(RunReportQuery param);

	List<Integer> getLinkNumAll(RunReportQuery param);
	List<Integer> getlinkAll(RunReportQuery param);
	List<Integer> getTaskAll(RunReportQuery param);
	List<VOrgTarget> findOrgChildrenByOrgId(Integer org,int role);

    List<Integer> getIdByGroupId(@Param("groupId")Integer groupId);
}
