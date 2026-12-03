package com.wdkj.plugs.pathrun.service;

import java.util.List;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.LogDegEventGraphICBCQuery;
import com.wdkj.plugs.model.bo.LogDegEventICBCQuery;
import com.wdkj.plugs.model.bo.LogDegEventInfoICBCQuery;
import com.wdkj.plugs.model.vo.VDegEventNumber;
import com.wdkj.plugs.model.vo.VLogDegEventLink;
import com.wdkj.plugs.model.vo.VLogDegEventLinkGraph;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Delay;
import com.wdkj.plugs.model.vo.VLogDegEventLinkInfo.Loss;

public interface ILogDegradateEventService {

	List<VDegEventNumber> getDegEventLinkICBCNumber(List<Integer> orgIds, LogDegEventICBCQuery logDegEventICBCQuery);

	PageList<VLogDegEventLink> getDegEventICBCList(List<Integer> orgIds, LogDegEventICBCQuery logDegEventICBCQuery,
			Integer pageNo, Integer pageSize);

	PageList<VLogDegEventLinkInfo> getDegEventICBC(List<Integer> orgIds, LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,Integer pageNo, Integer pageSize);

	Delay getDegEventDelayMinMaxICBC(LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,
			VLogDegEventLinkInfo logDegEventLinkInfoVo);

	Loss getDegEventLossMinMaxICBC(LogDegEventInfoICBCQuery logDegEventInfoICBCQuery,
			VLogDegEventLinkInfo logDegEventLinkInfoVo);

	List<VLogDegEventLinkGraph> getDegEventLinkGraphICBC(LogDegEventGraphICBCQuery logDegEventGraphICBCQuery);
    
}
