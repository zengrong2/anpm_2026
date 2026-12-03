package com.wdkj.plugs.reachability.dao.mysql;

import com.github.miemiedev.mybatis.paginator.domain.PageBounds;
import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.model.vo.*;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * @ClassName IArriveVerifyDao
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:34
 */
@Mapper
@Repository
public interface IReachabilityDao {

    PageList<VMessageUser> getUserList(@Param("orgIds")List<Integer> orgIds, @Param("creatorId") Integer creatorId, @Param("orgId") Integer orgId, @Param("keywords")String keywords, PageBounds pageBounds);

    Integer getSysGetherByCode(@Param("code") String code);

    Integer getSysGetherByProbeIp(@Param("probeIp")String probeIp);
}
