package com.wdkj.plugs.probetask.dao;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.model.bo.SysDialAlarmQuery;
import com.wdkj.plugs.model.bo.SysDialConfigQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.Date;
import java.util.List;
import java.util.Map;

@Mapper
public interface OperatorMessageMapper {

	int saveMessage(OperatorMessage message) ;

	void batchInsertOperatorMessage(@Param("operatorMessages")List<OperatorMessage> operatorMessages);
}