package com.wdkj.plugs.rppath.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.bo.SnmpQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;


@Mapper
@Component
public interface IPhysTopoLinkDao {

    VLinkDataVo getLinkData(@Param("linkId") Integer linkId);

    Integer getSnmpDataByRouteId(@Param("routeId") Integer routeId);

    Map<String, String> getLinkDataByRouteId(@Param("linkId") String linkId);

    Map<String, String> getSpeculateData(@Param("devIp")  String devIp, @Param("peerIp")  String peerIp, @Param("routeId")  Integer routeId);

    Integer findTopoLink(@Param("linkId") Integer linkId);
}