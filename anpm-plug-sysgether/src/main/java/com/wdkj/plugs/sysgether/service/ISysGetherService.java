package com.wdkj.plugs.sysgether.service;



import java.util.List;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.SysGetherQuery;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.vo.VSysGetherVo;


/**
 * description: 采集器
 * author: liupan
 * date: 2021-04.8.21:36
 **/
public interface ISysGetherService{

	PageList<VSysGetherVo> list(User user,SysGetherQuery sysGetherQuery, Integer pageNo, Integer pageSize);

	Result<?> validationParam(SysGether sysGether);

	SysGether save(SysGether sysGether);

	SysGether update(SysGether sysGether,SysGether bean);

	SysGether getById(Integer id);

	void delete(String ids);

	List<VSysGetherVo> getList(List<Integer> orgIds, Integer type);

	List<VSysGetherVo> getAuthorizedOrgList(Integer orgId, Integer type);

	Result<?> isHasTask(String ids);

	List<Integer> getDepartmentOrgIdsByParentId(Integer parentId);


	Integer getDataByCode(String code);
}
