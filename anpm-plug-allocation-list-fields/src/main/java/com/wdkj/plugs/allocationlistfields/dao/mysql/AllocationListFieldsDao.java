package com.wdkj.plugs.allocationlistfields.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.BackgroundImageQuery;
import com.wdkj.plugs.model.bo.IconManageQuery;
import com.wdkj.plugs.model.po.BackgroundImage;
import com.wdkj.plugs.model.po.IconManage;
import com.wdkj.plugs.model.vo.BackgroundImageVo;
import com.wdkj.plugs.model.vo.DefaultAllocationListFieldsVo;
import com.wdkj.plugs.model.vo.IconManageVo;
import com.wdkj.plugs.model.vo.UserAllocationListFieldsVo;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface AllocationListFieldsDao {

    DefaultAllocationListFieldsVo getDefaultAllocationListFieldsVoByKey(@Param("key")String key);

    UserAllocationListFieldsVo getUserAllocationListFieldsByUserIdAndDefaultFieldsId(@Param("userId")Integer userId, @Param("defaultAllocationListFieldsId")Integer defaultAllocationListFieldsId);

    void insertUserAllocationListFieldsVo(UserAllocationListFieldsVo newUserAllocationListFields);

    void updateUserAllocationListFieldsVo(UserAllocationListFieldsVo userAllocationListFields);
}
