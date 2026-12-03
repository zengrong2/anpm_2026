package com.wdkj.plugs.flowAnalysis.dao.click;

import com.wdkj.plugs.model.bo.FlowAnalysisQuery;
import com.wdkj.plugs.model.po.sflow.ApplicationMappingExpanded;
import com.wdkj.plugs.model.vo.ApplicationMappingExpandedVo;
import com.wdkj.plugs.model.vo.FlowAnalysisDevInfo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ApplicationMappingExpandedClickDao {

    List<ApplicationMappingExpandedVo> findApplicationMappingExpandedVo();

    ApplicationMappingExpandedVo getApplicationMappingExpandedById(@Param("appId")String appId);

    List<ApplicationMappingExpandedVo> findApplicationMappingExpandedByIds(@Param("appIds")List<String> appIds);

    List<String> findApplicationMappingByKeyWords(@Param("keyWords")String keyWords);
}
