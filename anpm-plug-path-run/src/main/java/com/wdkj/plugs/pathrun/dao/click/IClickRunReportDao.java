package com.wdkj.plugs.pathrun.dao.click;


import com.wdkj.plugs.model.bo.RunReportQuery;
import com.wdkj.plugs.model.vo.VOrgTarget;
import com.wdkj.plugs.model.vo.VOverviewResult;
import com.wdkj.plugs.model.vo.VReportBrokenResult;
import com.wdkj.plugs.model.vo.VTaskAnalysisTop;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zmh ON 2021/10/12
 */
@Mapper
public interface IClickRunReportDao {

    Integer getLinkBroNum(RunReportQuery param, List<Integer> ids,Integer eventType);
    Integer getBroNumByOrg(RunReportQuery param, List<Integer> ids,Integer eventType);

    VOverviewResult getLinkOverview(RunReportQuery param, List<Integer> ids);

    List<VReportBrokenResult> getrunBrokenAndDegradTaskTop(@Param("ids") List<String> ids,
                                                           @Param("runReportQuery")  RunReportQuery runReportQuery,
                                                           @Param("eventType")  Integer eventType,@Param("isFault")
                                                                   Integer isFault);

    List<VOrgTarget> findDataByOrgs(RunReportQuery runReportQuery);

    List<Map<String, Object>> getDelayLoss(RunReportQuery param, List<Integer> ids);
    Map<String, Object> getLossAndDelay(RunReportQuery param, List<Integer> ids);
    List<Map<String, Object>> getGoodRate(RunReportQuery param, List<Integer> ids);

    Long getTimesByOrg(RunReportQuery param, List<Integer> ids);

    VOrgTarget getBroDragTimeNumByOrg(RunReportQuery param, List<Integer> ids);

    VOverviewResult getTaskOverview(RunReportQuery param, List<Integer> linkNum);



}
