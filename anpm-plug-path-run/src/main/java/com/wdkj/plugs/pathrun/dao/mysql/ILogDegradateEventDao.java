package com.wdkj.plugs.pathrun.dao.mysql;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.LogDegEventICBCQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoICBCQuery;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.vo.VDegEventNumber;
import com.wdkj.plugs.model.vo.VLogDegEventLink;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Delay;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Loss;

import java.util.List;
import java.util.Map;

@Mapper
@Repository
public interface ILogDegradateEventDao {

	List<VDegEventNumber> getDegEventLinkICBCNumber(@Param("orgIds")List<Integer> orgIds, @Param("logDegEventICBCQuery")LogDegEventICBCQuery logDegEventICBCQuery);

	List<VDegEventNumber> getDegEventLinkDegICBCNumber(@Param("orgIds")List<Integer> orgIds, @Param("logDegEventICBCQuery")LogDegEventICBCQuery logDegEventICBCQuery);

	PageList<VLogDegEventLink> getBrokenEventICBCList(@Param("orgIds")List<Integer> orgIds, @Param("logDegEventICBCQuery")LogDegEventICBCQuery logDegEventICBCQuery,
			PageBounds pageBounds);

	List<VLogDegEventLinkInfo> getDegEventICBC(@Param("orgIds")List<Integer> orgIds, @Param("logDegEventInfoICBCQuery")LogDegEventInfoICBCQuery logDegEventInfoICBCQuery, PageBounds pageBounds);

	Delay getDegEventDelayMinMaxICBC(Map<String, Object> param);

	Loss getDegEventLossMinMaxICBC(Map<String, Object> param);

	List<SpecialData> getAllSpecialList();

	String getTraceDataById(@Param("tracertId")Long tracertId);

	VLogDegEventLinkGraph getDegEventLinkGraphDelayOrLossICBC(Map<String, Object> param);


   
}
