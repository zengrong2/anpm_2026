package com.wdkj.plugs.pathrun.dao.mysql;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.LogBrokenEventICBCQuery;
import com.wdkj.plugs.model.vo.VBrokenEventNumber;
import com.wdkj.plugs.model.vo.VLogBrokenEventLink;

import java.util.List;


@Mapper
public interface ILogBrokenEventDao {

	List<VBrokenEventNumber> getBrokenEventLinkNumberIcbc(@Param("orgIds")List<Integer> orgIds,@Param("query")LogBrokenEventICBCQuery brokenEventICBCQuery);

	PageList<VLogBrokenEventLink> getBrokenEventICBCList(@Param("orgIds")List<Integer> orgIds,
			@Param("brokenEventICBCQuery")LogBrokenEventICBCQuery brokenEventICBCQuery, PageBounds pageBounds);
   
}
