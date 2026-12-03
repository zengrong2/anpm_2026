package com.wdkj.plugs.interfacemanager.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.InterfaceManagerQuery;
import com.wdkj.plugs.model.po.InterfaceManager;
import com.wdkj.plugs.model.po.SysGether;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * 接口管理持久化接口
 *
 * @author mzh
 * @date 2022/02/24
 */
@Mapper
public interface InterfaceManagerMapper {

    PageList<InterfaceManager> getList(@Param("query") InterfaceManagerQuery query,PageBounds bounds,@Param("orgIds")List<Integer> orgIds);

    List<InterfaceManager> getAllList(@Param("orgIds") List<Integer> orgIds ,@Param("query")InterfaceManagerQuery query);

    Integer addInterface(InterfaceManager manager);

    Integer checkRepeat(InterfaceManager manager);

    Integer updateInterface(InterfaceManager manager);

    Integer deleteInterface(@Param("ids") List<String> ids);

    Integer startUseInterface(@Param("ids") List<String> ids);

    Integer stoptUseInterface(@Param("ids") List<String> ids);

    InterfaceManager getById(@Param("id") Integer id);

    List<SysGether> findSysGether();
    Integer verifyUnique(@Param("probeIds") String[] probeIds,@Param("interfaceIp") String interfaceIp,@Param("id") Integer id);
}