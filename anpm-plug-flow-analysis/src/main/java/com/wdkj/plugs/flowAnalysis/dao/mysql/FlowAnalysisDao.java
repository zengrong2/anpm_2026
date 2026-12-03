package com.wdkj.plugs.flowAnalysis.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.FlowAnalysisApplyVo;
import com.wdkj.plugs.model.vo.FlowAnalysisVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface FlowAnalysisDao {


    List<FlowAnalysisVo> getPageList(@Param("flowAnalysisQuery")FlowAnalysisQuery flowAnalysisQuery,@Param("groupIds") String[] groupIds);


    void updateDeviceFlowReport(@Param("devIds")List<Integer> devIds, @Param("flowReport")Integer flowReport);

    SysDataTable getSysDataTableByKey(@Param("key")String key);

    List<SnmpDevPortVo> queryPortsByDeviceId(@Param("deviceId")Integer deviceId);

    List<Integer> findDeviceIds(@Param("orgIds")List<Integer> orgIds);

    List<FlowAnalysisVo> findDeviceList(@Param("flowAnalysisQuery")FlowAnalysisQuery flowAnalysisQuery);

    SnmpDevPortBandwidth querySnmpDevPortBandwidth(@Param("id") Integer queryInterfaceId);
}