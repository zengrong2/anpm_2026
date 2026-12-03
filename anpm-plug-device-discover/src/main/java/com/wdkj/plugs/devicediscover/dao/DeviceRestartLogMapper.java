package com.wdkj.plugs.devicediscover.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.po.device.DeviceRestartLog;
import com.wdkj.plugs.model.po.device.DeviceRestartLogQuery;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

/**
 * @author 郑兴泉 956607644@qq.com
 * @data 2023/11/17
 * 描述：
 */
@Mapper
public interface DeviceRestartLogMapper {

    PageList<DeviceRestartLog> page(@Param("query") DeviceRestartLogQuery query, PageBounds pageBounds);
}
