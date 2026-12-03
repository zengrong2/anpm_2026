package com.wdkj.plugs.lisence.dao;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.DataTable;
import com.wdkj.plugs.model.po.SysLogo;
import org.apache.ibatis.annotations.Mapper;

import com.wdkj.plugs.model.po.LisencePo;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;


@Mapper
public interface LisenceMapper {

	List<Map<String,Object>> getCountDialConfig();

	List<Map<String,Object>> getCountSNMP();

	LisencePo getLicense();

	void save(LisencePo license);

	void update(LisencePo bean);

	SysLogo queryLogo();

	void saveLogo(SysLogo sysLogo);

	void updateLogo(SysLogo sysLogo);

	DataTable querySystemParam(@Param("key") String key);

	Integer getLisenceDay(@Param("buyDate") String buyDate);

	void deleteLogoById(@Param("id")  Integer id);
}