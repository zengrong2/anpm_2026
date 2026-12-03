package com.wdkj.plugs.pathtopo.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.model.bo.PathTopologyCoordinateQuery;
import com.wdkj.plugs.model.po.*;
import com.wdkj.plugs.model.vo.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * @ClassName IPathTopoService
 * @Description TODO
 * @Author Mr.xie
 * @Date 2021/5/18 15:11
 */
public interface IPathTopoService {
    PageList<VPathTopologyVo> getPathTopoList(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize);

    PageList<PathTopoData> getTaskList(PathTopoData pathTopoData);

    void deletePathTopo(String ids);

    void addPathTopo(PathTopology pathTopology);

    void updatePathTopo(PathTopology topologyInfo);

    PageList<VPathTopoTaskVo> getTaskFilterTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize,List<Integer> orgIds,Integer configType);

    PageList<VPathTopoTaskVo> getPathTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize);

    PageList<VPathTopoTaskVo> getTaskPathTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize,List<Integer> orgIds,Integer configType);

    void updateFilterTask(Integer topologyId, String ids);

    void addFilterTask(Integer topologyId, String ids);

    List<Map<String, Object>> getPathTopoPulldown(List<Integer> orgIds, Integer creatorId);

    VPathTopologyVo getPathTopoById(Integer id);


    VNodeTopologyResult getPathTopologyResult(List<Integer> orgIds, Integer creatorId, Integer topologyId, Boolean flag, User user,Double width ,Double height,Integer pathTopoCoorType,Integer pathtopoType) throws IOException, ClassNotFoundException;

    /*VTopoData getPathTopoData(String linkIds, String devIp, List<String> ipList);*/

    void updateTopoDefault(Integer id, Integer userId, Integer type);

    void setFaultPathTopo(Integer id, Integer faultFlag);


    Integer getgroupByid(Integer groupId);

    PathTopology getPathTopoByName(String topologyName);

    List<PathTopology> findPathTopoByNames(String topologyName);

    TopoDefUser getDefTopo(Integer id, Integer type);

    Integer getPathTopoByIds(String[] ids);

    List<VFaultIpVo> getFaultIpList(List<Integer> orgIds, Integer creatorId, Integer topologyId);

    Result<?> getPathFibreTopoResult(List<Integer> orgIds, Integer creatorId, Integer topologyId,Integer pathtopoType);

    void updateLayoutModel(Integer topologyId, String layoutModel);

    void updateConfigShowField(Integer topologyId, String configShowField);

    PageList<VPathTopoTaskVo> getFilterTopoTaskList(String filterTaskId, String groupIds, Integer topologyId, String keywords, Integer pageNo, Integer pageSize);

    PathTopologyCoordinate queryPathTopologyCoordinate(PathTopologyCoordinateQuery query);

    void savePathTopologyCoordinate(List<PathTopologyCoordinate> pathTopologyCoordinate);

    void deleteNodeCoordinates(PathTopologyCoordinate pathTopologyCoordinate);

    void saveTopoHeadEndShowNodeNum(TopoHeadEndShowNodeNum topoHeadEndShowNodeNum);

    TopoHeadEndShowNodeNum getTopoHeadEndShowNodeNumById(Integer id);

    void updateTopoDirectionVerticalTransverse(TopoDirectionVerticalTransverse topoDirectionVerticalTransverse);

    void updateTopoFiberOrRoutine(TopoFiberOrRoutineModel topoFiberOrRoutineModel);

    TopoFiberOrRoutineModel getTopoFiberOrRoutineById(Integer id,List<Integer> orgIds,Integer creatorId);

    void pathTopologyResultHandleAliases(VNodeTopologyResult pathTopologyResult) ;

    Map<String, Object> getPeerToPeerTaskList(List<Integer> orgIds, Integer creatorId, PathTopoData pathTopoData, User user);


    String queryAlarmList(List<Integer> taskIds);

    String queryAlarmListByGroupIds(List<Integer> groupIds);

    List<Integer> queryTaskIdByGroupIds(String groupIds);

    List<Integer> queryTaskIdByTaskIds(String filterTaskId);

    List<Integer> queryTaskIdByPeerToPeerIds(String filterTaskId);
}
