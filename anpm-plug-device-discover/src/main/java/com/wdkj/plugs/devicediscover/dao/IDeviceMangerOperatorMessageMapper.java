package com.wdkj.plugs.devicediscover.dao;

import com.wdkj.plugs.model.po.OperatorMessage;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface IDeviceMangerOperatorMessageMapper {

    int saveMessage(OperatorMessage message);

    void batchInsertOperatorMessage(@Param("operatorMessages") List<OperatorMessage> operatorMessages);
}