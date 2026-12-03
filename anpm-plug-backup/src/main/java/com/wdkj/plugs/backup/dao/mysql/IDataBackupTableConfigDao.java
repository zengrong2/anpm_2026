package com.wdkj.plugs.backup.dao.mysql;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;

import com.wdkj.plugs.model.po.BackupTableConfig;

@Mapper
public interface IDataBackupTableConfigDao
{

	List<BackupTableConfig> list();

}