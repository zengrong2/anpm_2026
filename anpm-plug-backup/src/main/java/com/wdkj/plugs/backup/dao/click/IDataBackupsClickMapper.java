package com.wdkj.plugs.backup.dao.click;

import org.apache.ibatis.annotations.Mapper;

import java.util.List;
import java.util.Map;


@Mapper
public interface IDataBackupsClickMapper {


	List<Map<String, Object>> getAllClickView();
}
