package com.wdkj.plugs.iconManage.dao.mysql;


import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.CheckoutReportQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.bo.LegalResourcePoolQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.po.device.DeviceType;
import com.wdkj.plugs.model.vo.IconManageConfigureVo;
import com.wdkj.plugs.model.vo.IconManageVo;
import com.wdkj.plugs.model.vo.LegalResourcePoolVo;
import com.wdkj.plugs.model.vo.SnmpDevPortVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface IconManageDao {


    PageList<IconManageVo> getPageList(@Param("iconManageQuery")IconManageQuery iconManageQuery, PageBounds pageBounds);

    void insert(IconManage iconManage);

    IconManageVo getIconManageVoDetailById(Integer id);

    void updateByPrimaryKey(IconManage iconManage);

    void deleteByIds(@Param("ids")List<Integer> ids);

    List<IconManageVo> findIconManageVoByType(@Param("type")Integer type,@Param("currentSkin")Integer currentSkin);

    IconManageVo getUseStatusIconManageVoByType(@Param("type")Integer type,@Param("currentSkin")Integer currentSkin);

    List<IconManageConfigure> findIconManageConfigureByIconManageId(@Param("iconManageId")Integer iconManageId);

    IconManageConfigure getIconManageConfigureByIconManageIdAndDeviceIdAndStatus(@Param("iconManageConfigure")IconManageConfigure iconManageConfigure);

    void insertIconManageConfigure(IconManageConfigure iconManageConfigure);

    void updateIconManageConfigure(IconManageConfigure iconManageConfigure);

    List<DeviceType> findDeviceType(@Param("keywords")String keywords);

    void deleteIconManageConfigureByIconManageIds(@Param("iconManageIds")List<Integer> iconManageIds);

    List<IconManageFixedType> findIconManageFixedType(@Param("type")Integer type,@Param("keywords")String keywords);

    void updateIconManageUseStatusByType(@Param("type")Integer type, @Param("useStatus")Integer useStatus);

    void updateIconManageUseStatusById(@Param("id")Integer id, @Param("useStatus")Integer useStatus);

    void deleteIconManageConfigureByIconManageConfigureId(@Param("iconManageConfigureId")Integer iconManageConfigureId);

    IconManageVo getDefaultStatusIconManageVoByType(@Param("type")Integer type,@Param("currentSkin")Integer currentSkin);

    List<IconManageConfigure> findIconManageConfigureByIconManageIdAndDeviceTypeIdAndNodeType(@Param("iconManageId")Integer iconManageId, @Param("deviceTypeId")Integer deviceTypeId, @Param("dodeType")Integer dodeType);

    List<Integer> findIconManagIdeByName(@Param("name")String name,@Param("type")Integer type);
}