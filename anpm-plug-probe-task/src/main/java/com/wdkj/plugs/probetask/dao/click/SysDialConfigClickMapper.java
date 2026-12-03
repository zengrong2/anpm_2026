package com.wdkj.plugs.probetask.dao.click;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author xiewenjie
 * @date 2022/7/28  10:34
 */
@Mapper
public interface SysDialConfigClickMapper {

    int deleteTaskData(@Param("ids")List<Integer> ids);

    int deleteTaskDataCount(@Param("ids")List<Integer> ids);
}
