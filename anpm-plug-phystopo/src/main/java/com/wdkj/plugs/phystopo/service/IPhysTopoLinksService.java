package com.wdkj.plugs.phystopo.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.po.PhysTopoLinks;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VNodesLocs;


import java.io.IOException;
import java.util.List;
import java.util.Map;

/**
 * @ClassName IPhysTopoService
 * @Description TODO
 * @Author Mr.zmh
 * @Date 2021/5/18 15:11
 */
public interface IPhysTopoLinksService {

    void getInsave(List<SnmpDevInfo> taskList, List<Integer> orgIds);

    void getInsaveManual(List<SnmpDevInfo> taskList, List<Integer> orgIds);

    void getIndel(List<SnmpDevInfo> taskList, String topoId, User user);

    void delByTopoId(String topoId);

    void saveOrUpdate(PhysTopoLinks link, Integer orgId, Integer userId);

    Map<String, Object> getPhysTopologyResult(String topId, Integer topoId, List<Integer> orgIds, Integer creatorId, boolean runDown, Integer runDownTopoId, Double width, Double height, Integer userId, Integer pathTopoCoorType);

    PageList<PhysTopoLinks> getPhysTopoLinksPage(List<Integer> orgIds, Integer creatorId, Integer pageNo, Integer pageSize, String devName, String devIP);

    void delete(String ids);

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excleList);

    VExcel checkdataList(List<Object> title, List<List<Object>> excleList);

    List<String> getTitleList() throws IOException;

    void excelUpdates(List<List<Object>> excleList, Integer orgId, Integer userId);

    void updateSyncLinks(User user, List<Integer> orgIds, Integer creatorId, Integer type);

    void updateLinks(User user, List<Integer> orgIds, Integer creatorId);

    void updateManualLinks(User user, List<Integer> orgIds, Integer creatorId);

    Integer getLinksByIP(String devIp, String peerIp, String devPortId, String peerPortId, List<Integer> orgIds, Integer creatorId);

    String getPortById(String peerPortId);

    Integer getSetting(Integer orgId);

    Integer updatePhysTopoSetting(Integer data, Integer orgId);

    String getLinksByPortId(Integer devId, Integer peerId, String devPortId, String peerPortId, String orgId);

    String getPortInfoById(String portId);

    void saveNodeListLoc(VNodesLocs nodeList);

    boolean checkTitleList(List<Object> title) throws IOException;

    int getPhysTopoLinkById(Long id);

    PhysTopoLinks getLinkById(Long id);

    Integer getPhysLinksByIds(String[] idss);

    List<Map<String, String>> queryDevPort(Integer devId, Integer type, String portId);

}
