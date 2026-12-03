package com.wdkj.plugs.virt.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.VirtHostCollectDataQuery;
import com.wdkj.plugs.model.po.VirtHostCollectDataPO;
import com.wdkj.plugs.model.vo.VSysGetherVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

/**
 * 虚拟机采集数据 Mapper 持久化接口
 *
 * @author wl
 * @since 2023-12-01
 */
@Mapper
public interface VirtHostCollectDataMapper {

    /**
     * 根据条件查询结果集
     *
     * @param query 查询对象
     * @param pageBounds     分页对象
     * @return 虚拟机采集数据视图对象集合
     */
    PageList<VirtHostCollectDataPO> list(@Param("record") VirtHostCollectDataQuery query, @Param("ids") List<Integer> ids,PageBounds pageBounds);

    VSysGetherVo getGetherById(@Param("getherId")Integer getherId);

    void deleteDataByTaskIds(@Param("taskIds") List<Integer> taskIds);
}
