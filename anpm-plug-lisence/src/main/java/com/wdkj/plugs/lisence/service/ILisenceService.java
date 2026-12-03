package com.wdkj.plugs.lisence.service;

import java.util.List;
import java.util.Map;
import java.util.Properties;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.po.LisencePo;
import com.wdkj.plugs.model.po.SysLogo;
import com.wdkj.plugs.model.vo.VUserInterfaceGuidance;
import org.apache.ibatis.annotations.Param;

public interface ILisenceService {

	Integer getCount();

	void save(LisencePo bean) throws Exception;

	LisencePo getLisence();

	Result<?> getLisenceMap();

	Result<?> check();

	SysLogo queryLogo(Object isFirst);

	void saveLogo(SysLogo sysLogo);

	void updateLogo(SysLogo sysLogo);

	void deleteLogoById(@Param("id") Integer id);

    DataTable querySystemParam(String anpmVersion);

	Result<VUserInterfaceGuidance> queryInterfaceGuidance(User user);
}
