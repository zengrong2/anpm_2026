package com.wdkj.plugs.pathrun.service;


import java.util.List;
import java.util.Map;

import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.RunReportQuery;
import com.wdkj.plugs.model.bo.TaskAnalysisTopQuery;
import com.wdkj.plugs.model.vo.*;

/**
 * 
 * @author lp
 *
 */
public interface IRunReportService {

	VOverviewResult getLinkOverview(RunReportQuery param) throws Exception;

	Map<String, Object> getLinkPercent(RunReportQuery param);

	List<Map<String, Object>> getDelayLossTrend(RunReportQuery param);

	List<Map<String, Object>> getGoodRateTrend(RunReportQuery param);

	List<VOrgTarget> getLinkDetailList(RunReportQuery param, User user);

	List<VReportBrokenResult> getBrokenAndDegradTaskTop(RunReportQuery runReportQuery, Integer eventType);
}
