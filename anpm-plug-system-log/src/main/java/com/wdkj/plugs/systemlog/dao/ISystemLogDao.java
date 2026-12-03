package com.wdkj.plugs.systemlog.dao;


import org.apache.ibatis.annotations.Mapper;
import com.wdkj.plugs.model.po.SystemLogPo;

@Mapper
public interface ISystemLogDao
{

	public void save(SystemLogPo log);
}
