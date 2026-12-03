package com.wdkj.plugs.specialdata.service;


import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.model.bo.SpecialDataQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.SnmpRepeat;
import com.wdkj.plugs.model.po.SpecialData;
import com.wdkj.plugs.model.po.SpecialDataSwitchover;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.specialdata.service.impl.SpecialDataServiceImpl;
import org.springframework.web.multipart.MultipartFile;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Set;


public interface ISpecialDataService {

    /**
     * : 获取专线列表
     *
     * @return
     */
    PageList<SpecialData> list(User user, SpecialDataQuery specialDataQuery, Integer pageNo, Integer pageSize);

    PageList<SpecialData> listTemp(User user, SpecialDataQuery specialDataQuery, Integer pageNo, Integer pageSize);

    /**
     * 保存
     *
     * @param specialData
     */
    void save(SpecialData specialData, SpecialData reserveSpecial);

    /**
     * 修改
     *
     * @param specialData
     */
    void update(SpecialData specialData, SpecialData reserveSpecial);

    /**
     * 修改
     *
     * @param specialData
     * @param request
     */
    void update(SpecialData specialData, HttpServletRequest request, List<SpecialData> reserveSpecials, SpecialData bean, Integer type);

    /**
     * 删除
     *
     * @param ids
     */
    void delete(String ids);

    /**
     * 查询任务标识
     *
     * @param specialZIp
     * @param id
     * @param user
     */
    List<Map<String, Object>> getTaskNumByspecialZIp(String specialAIp, String specialZIp, Integer id, User user);

    /**
     * 查询专线号
     *
     * @param specialNum
     */
    List<SpecialData> getBySpecialNum(String specialNum);

    /**
     * 查询关联专线号
     *
     * @param reserveSpecialNum
     */
    List<SpecialData> getByReserveSpecialNum(String reserveSpecialNum);

    /**
     * 查询验证唯一
     *
     * @param specialDataQuery
     */
    List<SpecialData> verify(SpecialDataQuery specialDataQuery);

    /**
     * 查询所有数据
     *
     * @param specialDataQuery
     */
    List<SpecialData> getAllList(User user, SpecialDataQuery specialDataQuery);

    void updateAllBySnmpCode(User user, List<String> codes);

    /**
     * 创建表头
     */
    @Deprecated
    List<String> getCreateTitleList();
    /**
     * 创建表头
     */
    List<String> getCreateTitleListTemp(Boolean shieldAreas);

    String getTemplatePath();


    List<List<Object>> getExcleList(MultipartFile files);

    List<List<Object>> assembleExcleList(String indexs, List<List<Object>> excleList) throws IOException;

    boolean checkTitleList(List<Object> title) throws Exception;

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excleList);

    VExcel checkdataList(List<Object> title, List<List<Object>> excleList,Map<String,Integer> orgIdMap,Map<Integer,List<Group>> orgGroupMap) throws Exception;

    Map<String,Integer> getOrgIdMap(User user);

    Map<Integer,List<Group>> getOrgGroupMap(Map<String, Integer> orgIdMap, User user);

    Map<String, List<Object>> getExcelMap(VExcel excelPojo,Map<String,Integer> orgIdMap, Integer... arr) throws Exception;

    List<String> getTitleList() throws IOException;

    @Deprecated
    void updates(List<List<Object>> repeatVoList, Integer orgId, HttpServletRequest request);


    void adds(List<List<Object>> excleList, User user, HttpServletRequest request,Map<String,Integer> orgIdMap,Map<Integer,List<Group>> orgGroupMap);

    void addSave(Set<String> addGroupName, Object saveData, User user, Integer orgId);

    void addData(List<List<Object>> excleList, User user, Integer orgId, HttpServletRequest request);

    @Deprecated
    List<Map<String, Object>> getSysDialConfig();

    List<Map<String, Object>> getSnmpRepeat();

    @Deprecated
    List<Map<String, Object>> getSnmpTask();

    List<Map<String, Object>> getAllOrg();

    /*
     * 通过specialZIp获取数据
     */
    List<SnmpRepeat> selectListByZip(String specialZIp);

    VExcel checkArea(VExcel excelPojo);

    Integer getOrgByorgId(Integer orgId);

    List<Map<String, String>> getDialConfig();

    List<Map<String, Object>> getSnmpTaskNumByIp(String specialAIp, String specialZIp, String devAIp, String devZIp, Integer id, User user);

    List<SpecialData> getSpecialData(String specialZIp);

    Integer getSnmpEventId(String taskNum);

    void saveSwitchover(SpecialDataSwitchover switchover);

    Integer getProbeEventId(String taskNum);

    @Deprecated
    List<Integer> getOrgIdList(Integer parentId);

    SpecialData getById(Integer id);

    List<Integer> getSpecialEvent(Integer id);

    void updateSpecialMatchFlowData(SpecialData specialData);

    List<Group> selectGroupByOrgId(Integer orgId);

    List<Group> selectGroupByOrgIds(List<Integer> orgIds);

    void saveGroup(SpecialData specialData);

    List<Group> saveGroup(Set<String> groupNameAll, Integer userId, Integer orgId);

    SpecialData getSpecialDataById(Integer id);

    int querySpecialUnrecoveredEvent(Integer id);

    void excelExportTemp(User user, List<Integer> ids, SpecialDataQuery specialDataQuery, HttpServletResponse response,Boolean isExportSelect) throws IOException;

    Integer querySpecialAlarm(Integer id);



    List<SpecialData> data(User user);
}
