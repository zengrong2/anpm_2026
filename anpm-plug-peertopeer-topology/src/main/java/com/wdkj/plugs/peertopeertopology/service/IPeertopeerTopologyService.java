package com.wdkj.plugs.peertopeertopology.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.PeertopeerMontageTopologyQuery;
import com.wdkj.plugs.model.bo.PeertopeerTaskQuery;
import com.wdkj.plugs.model.bo.PeertopeerTopologyQuery;
import com.wdkj.plugs.model.po.NewPeertopeerTopology;
import com.wdkj.plugs.model.po.PeertopeerTopology;
import com.wdkj.plugs.model.vo.*;

import jakarta.servlet.http.HttpServletRequest;
import java.util.List;
import java.util.Map;

/**
 * Description:
 * Created by zengrong ON 2023/06/15.
 */
public interface IPeertopeerTopologyService {


    Map<String, Object> getPageList(User user, PeertopeerTopologyQuery peertopeerTopologyQuery, Integer pageNo, Integer pageSize,HttpServletRequest request);

    Map<String, Object> getNewPageList(User user, PeertopeerTopologyQuery peertopeerTopologyQuery, Integer pageNo, Integer pageSize,HttpServletRequest request);

    Result<?> checkParam(PeertopeerTopology peertopeerTopology);

    Result<?> newCheckParam(NewPeertopeerTopology peertopeerTopology,Boolean isAdd);

    Result<?> insert(PeertopeerTopology peertopeerTopology);

    Result<?> newInsert(NewPeertopeerTopology peertopeerTopology);

    Result<?> update(PeertopeerTopology peertopeerTopology);

    Result<?> newUpdate(NewPeertopeerTopology peertopeerTopology);

    Result<?> delete(List<Integer> ids, User user);

    Result<?> newDelete(List<Integer> ids, User user);

    List<PeertopeerTopologyVo> findPeertopeerTopologyVoByIds(List<Integer> peertopeerTopologyIds);

    GongHangIndexDataVo getRouteTopology(User user,PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery);

    GongHangIndexDataVo newGetRouteTopology(PeertopeerMontageTopologyQuery peertopeerMontageTopologyQuery);

    List<PeertopeerSysDialConfigVo> findSysDialConfigVo(List<Integer> orgIds, Integer probeId);

    PageList<PeertopeerTaskVo> findSysDialConfigVoPage(PeertopeerTaskQuery query);

    NewPeertopeerTopologyVo getUpdateRouteTopology(Integer id);

    List<NewPeertopeerTopologyVo> findPeertopeerTopologyByIds(PeertopeerTopologyQuery peertopeerTopologyQuery);
}
