package com.wdkj.plugs.rpmanger.dao.click;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.SnmpRepeatQuery;
import com.wdkj.plugs.model.po.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;
import java.util.Map;

@Mapper
public interface IClickRpMangerDao {
    int deleteRepeatRunTime(@Param("ids") List<Integer> ids);
}
