package com.wdkj.plugs.snmptask.service;

import com.github.miemiedev.mybatis.paginator.domain.PageList;
import com.wdkj.plugs.core.model.po.CodeTable;
import com.wdkj.plugs.core.model.po.User;
import com.wdkj.plugs.core.model.to.Result;
import com.wdkj.plugs.exception.ServiceException;
import com.wdkj.plugs.model.bo.SnmpDevInfoQuery;
import com.wdkj.plugs.model.po.Group;
import com.wdkj.plugs.model.po.OperatorMessage;
import com.wdkj.plugs.model.po.SnmpDevInfo;
import com.wdkj.plugs.model.po.SysGether;
import com.wdkj.plugs.model.po.device.Device;
import com.wdkj.plugs.model.vo.VExcel;
import com.wdkj.plugs.model.vo.VSnmpDevInfoVo;
import com.wdkj.plugs.utils.enu.OperatorTypeEnumEnum;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;

/**
 * description: snmp任务
 * author: liupan
 * date: 2020-03-18 14:36
 **/
public interface ISnmpDevInfoService {

    /**
     * : 查询列表
     *
     * @return
     */
    PageList<VSnmpDevInfoVo> list(SnmpDevInfoQuery snmpDevInfoQuery, User user, Integer pageNo, Integer pageSize);

    /**
     * : 保存
     *
     * @param gether
     * @return
     */
    String save(SnmpDevInfo snmpDevInfo, SysGether gether);

    String addSnmpDevInfo(SnmpDevInfo snmpDevInfo);

    /**
     * : 更新
     *
     * @return
     */
    void update(SnmpDevInfo snmpDevInfo, SysGether gether, SnmpDevInfo bean);

    /**
     * 删除
     *
     * @param ids
     */
    void delete(String ids);

    List<Group> queryGroups();

    /**
     * 修改状态
     *
     * @param ids
     * @param status
     */
    void updateStatus(String ids, Integer status, String repeatDevIds);


    void sendKafkaMessage(Integer devId);

    /**
     * 根据id查询设备
     *
     * @param id
     * @return
     */
    SnmpDevInfo getById(Integer id);

    /**
     * 验证重复
     *
     * @param snmpDevInfoQuery
     * @return
     */
    List<SnmpDevInfo> verify(SnmpDevInfoQuery snmpDevInfoQuery);

    /**
     * : 查询列表
     *
     * @return
     */
    List<VSnmpDevInfoVo> getList(SnmpDevInfoQuery snmpDevInfoQuery, User user);

    /**
     * 获取导出表头
     *
     * @return
     */
    List<String> getCreateTitleList();

    List<String> getTitleList() throws IOException;

    /**
     * 解析excel数据
     *
     * @param inputStream
     * @return
     */
    List<List<Object>> getExcleList(InputStream inputStream) throws Exception;

    List<List<Object>> makeUp(List<Object> title, List<List<Object>> excelList);

    VExcel checkdataList(List<Object> title, List<List<Object>> excelList, SnmpDevInfo snmpDevInfo, Integer orgParentId);

    List<SnmpDevInfo> getListByDeleteFlag(Integer deleteFlag);

    void excelAdds(List<List<Object>> excleList, SnmpDevInfo snmpDevInfo) throws ServiceException;

    void updateAlarmConfig(Map<String, Object> param);

    SysGether getGetherById(Integer getherId);

    boolean isStartFlag(String ids);

    Result<?> validation(String ids, boolean statusFlag);

    Result<?> validationCheck(SnmpDevInfo snmpDevInfo);

    void checkRepeat(VExcel excelPojo, SnmpDevInfo snmpDevInfo);

    Result<?> lisenceCheck();

    Integer getLisenceNum();

    boolean isDelGroup(List<Integer> groupIds);

    int getDevModelCount(String devModel);

    Device getByDevId(Integer devId);

    int checkTaskCount(Integer devId);

    List<CodeTable> getCodeTableByParentType(String parentType);

    OperatorMessage saveMessage(Integer dataId, Integer dataSource, OperatorTypeEnumEnum operatorType, String info);
}
