package com.wdkj.plugs.devicediscover.dao;

import com.wdkj.plugs.model.po.Group;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/17
 * 描述：
 */
@Mapper
public interface DeviceExtendMapper {

    List<Group> queryAllGroup(@Param("orgIds") List<Integer> orgIds);

    void insertGroup(@Param("record") Group group);
}
