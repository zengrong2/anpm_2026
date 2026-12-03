package com.wdkj.plugs.snmptask.dao;

import java.util.List;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import com.wdkj.plugs.model.po.SnmpTask;

@Mapper
public interface ISnmpTaskDao {
    int deleteByPrimaryKey(Integer taskId);

    int insert(SnmpTask record);

    int insertSelective(SnmpTask record);

    SnmpTask selectByPrimaryKey(Integer taskId);

    int updateByPrimaryKeySelective(SnmpTask record);

    int updateByPrimaryKey(SnmpTask record);

	void deleteByDevId(@Param("devId")Integer devId);

	List<SnmpTask> getListByDevId(@Param("devId")Integer devId);

	void updateStatusByDevId(@Param("devId")Integer devId,@Param("status") Integer status);
}