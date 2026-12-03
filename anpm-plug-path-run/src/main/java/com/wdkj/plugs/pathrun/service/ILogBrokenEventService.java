package com.wdkj.plugs.pathrun.service;

import java.util.List;
import java.util.Map;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.LogBrokenEventICBCQuery;
import com.wdkj.plugs.model.vo.VBrokenEventNumber;
import com.wdkj.plugs.model.vo.VLogBrokenEventLink;

public interface ILogBrokenEventService{

	List<VBrokenEventNumber> getBrokenEventLinkNumberIcbc(List<Integer> orgIds,
			LogBrokenEventICBCQuery brokenEventICBCQuery);

	PageList<VLogBrokenEventLink> getBrokenEventICBCList(List<Integer> orgIds,
			LogBrokenEventICBCQuery brokenEventICBCQuery, Integer pageNo, Integer pageSize);

	List<String> getCreateTitleList();

	Map<String, Map<String, String>> getDevMap();


  
}
