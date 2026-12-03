package com.wdkj.plugs.iconManage.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.IconManageVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface BackgroundImageDao {

    PageList<BackgroundImageVo> getPageList(@Param("backgroundImageQuery") BackgroundImageQuery iconManageQuery, PageBounds pageBounds);

    void insert(BackgroundImage backgroundImage);

    BackgroundImageVo getDetailById(Integer id);

    void updateByPrimaryKey(BackgroundImage backgroundImage);

    void deleteByIds(@Param("ids") List<Integer> ids);

    List<BackgroundImageVo> findBackgroundImageVo();

    void deletePhysicTopologyByBackgroundImageId(@Param("ids") List<Integer> ids);

    void deletePathTopologyByBackgroundImageId(@Param("ids") List<Integer> ids);

    int backgroundImageIsExists(@Param("param") BackgroundImage backgroundImage);
}
