package com.wdkj.plugs.peertopeertopology.dao.click;

import com.wdkj.plugs.model.bo.GongHangIndexBo;
import com.wdkj.plugs.model.vo.VData;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

/**
 * Description:
 * Created by zengrong ON 2023/06/15.
 */
@Mapper
public interface IPeertopeerTopologyClickDao {

    VData selectIndexLink(@Param("gongHangIndexBo")GongHangIndexBo gongHangIndexBo);

    List<VData> selectIndexLinkList(@Param("gongHangIndexBo")GongHangIndexBo gongHangIndexBo,@Param("limitNum")Integer limitNum,@Param("startTime")Long startTime,@Param("endTime")Long endTime);
}
