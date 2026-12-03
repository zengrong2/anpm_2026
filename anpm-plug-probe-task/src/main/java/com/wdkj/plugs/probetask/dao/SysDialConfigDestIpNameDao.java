package com.wdkj.plugs.probetask.dao;

import com.wdkj.plugs.model.po.SysDialConfigDestIpNamePo;
import com.wdkj.plugs.model.po.TaskDestIpNamePo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2024/9/12
 * 描述：
 */
@Mapper

public interface SysDialConfigDestIpNameDao {

    @Deprecated
    List<TaskDestIpNamePo> queryTaskDestIpName();

    Integer countTaskTotal();

    @Deprecated
    void deleteAll();

    @Deprecated
    void deleteByTaskId(@Param("ids") List<Integer> ids);

    @Deprecated
    void save(@Param("model") SysDialConfigDestIpNamePo namePo);
}
